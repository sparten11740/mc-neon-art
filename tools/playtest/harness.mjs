// The harness the plays run in: a node's dev client started with Blockpilot and closed again, the fresh flat world
// they play in, the start every play begins from, and expect, which records what held.

import { spawn, spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { answers, GameGone, launcher, must, REPLY_SECONDS, send } from "../blockpilot.mjs";
import { nodeDir, nodeProperties, nodes, ROOT } from "../nodes.mjs";

// The Blockpilot release the dev clients run, from its GitHub releases (see neonart/blockpilot.gradle.kts).
export const BLOCKPILOT_VERSION = "1.10.1";
// The test world the checks play in, made afresh for each run.
export const WORLD = "neonart-test";
// How long a client may take to start, and a world to be made or left, in seconds.
const START_SECONDS = 600;
export const WORLD_SECONDS = 120;

export const failures = [];

/** Records a check's outcome and prints it, with what was seen. */
export function expect(held, what, seen = "") {
  console.log(`  ${held ? "ok  " : "FAIL"} ${what}${seen ? `: ${seen}` : ""}`);
  if (!held) {
    failures.push(what);
  }
}

/** The nodes Blockpilot has a jar for: those marked `blockpilot=true` in their gradle.properties. */
export function blockpilotNodes() {
  return nodes().filter((node) => nodeProperties(node).blockpilot === "true");
}

/**
 * Whether Blockpilot's tick freeze stops the client's clock on a node, as the plays that step it to an effect's phase
 * need (phases.mjs): not on 1.20.1, which has no tick rate manager, where Blockpilot's port of it freezes the server
 * alone.
 */
export function clockSteps(node) {
  return nodeProperties(node).minecraft_version !== "1.20.1";
}

/**
 * Whether a child process still runs. This script blocks Node's event loop, so a child that has exited is never reaped:
 * it stays a zombie, which still answers a signal, and only ps tells the two apart.
 */
function alive(pid) {
  const { stdout } = spawnSync("ps", ["-o", "stat=", "-p", String(pid)], { encoding: "utf8" });
  return stdout === null || (stdout.trim() !== "" && !stdout.trim().startsWith("Z"));
}

/**
 * Marks the game's tutorial done in a node's dev client options, keeping the rest, so its hints ("Move with W, A, S and
 * D") cover no corner of a screenshot. The game reads the options when it starts.
 */
function tutorialDone(node) {
  const file = join(nodeDir(node), "run", "options.txt");
  const lines = existsSync(file) ? readFileSync(file, "utf8").split("\n").filter((line) => line
    && !line.startsWith("tutorialStep:")) : [];
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, [...lines, "tutorialStep:none", ""].join("\n"));
}

/**
 * Starts a node's dev client with Blockpilot and whatever else the client's Gradle properties ask for, unless one
 * answers; whether it did.
 */
export function reachGame(node, clientProperties) {
  if (answers(node)) {
    return false;
  }
  console.log(`  starting ${node}'s dev client`);
  tutorialDone(node);
  if (process.platform === "darwin") {
    // With the display asleep a window cannot open, so keep it awake while the client runs.
    spawn("caffeinate", ["-u", "-t", "3600"], { detached: true, stdio: "ignore" }).unref();
  }
  const gradle = spawn("./gradlew", [`:neonart:${node}:runClient`, ...clientProperties, "--console=plain"],
    { cwd: ROOT, detached: true, stdio: "ignore" });
  gradle.unref();
  const deadline = Date.now() + START_SECONDS * 1000;
  while (Date.now() < deadline) {
    spawnSync("sleep", ["5"]);
    if (!alive(gradle.pid)) {
      throw new GameGone(`${node}'s dev client closed as it started: `
        + `run ./gradlew :neonart:${node}:runClient to see why`);
    }
    const ready = existsSync(launcher(node))
      && spawnSync(launcher(node), ["--json", "--wait-ready", "5", "status"], { encoding: "utf8" }).status === 0;
    if (ready) {
      return true;
    }
  }
  throw new GameGone(`${node}'s dev client did not come up within ${START_SECONDS} s`);
}

// The game rules the test world is made with, by the names 1.21.11 gave them, which Blockpilot maps to the old ones on
// older versions: the day and the weather stand still, no animal spawns, none grazes, and nothing grows by random
// ticks, so the world changes only where a check changes it. The animals a flat world is made with are taken away once
// it is, so none wanders through a check's scene: killed, then what they dropped.
const WORLD_RULES = "rule:advance_time=false rule:advance_weather=false rule:spawn_mobs=false rule:mob_griefing=false"
  + " rule:random_tick_speed=0";

/**
 * A fresh flat world, the player standing in it, with the chunks in view arrived and drawn, so the first check finds
 * the ground where it clicks; a world already open is saved and left first. Where the player stands in it: where every
 * check starts.
 */
export function freshWorld(node) {
  send(node, "?leave", WORLD_SECONDS);
  send(node, `?delete world ${WORLD}`);
  must(node, `create world ${WORLD} flat peaceful ${WORLD_RULES}`, WORLD_SECONDS);
  const { pos } = must(node, `wait 40t; settle timeout=${WORLD_SECONDS}s; status`, WORLD_SECONDS + REPLY_SECONDS);
  send(node, "?server kill @e[type=!minecraft:player]; wait 2t; ?server kill @e[type=!minecraft:player]");
  return pos;
}

/**
 * Puts the player back where every check starts, whatever the check before left: on the spot they joined the world on,
 * standing on the ground in creative mode, not flying, with nothing in their inventory, the camera their own, the
 * game's ticks running, the clock at noon and the HUD hidden, so what a check reads is never covered by the chat, the
 * crosshair or the hand. A check that stops halfway leaves the clock where it set it, and from 26.3 on setting the
 * clock to the time it is at already fails.
 */
export function backToStart(node, [x, y, z]) {
  send(node, "?server clear @p; ?fly off; ?camera reset; ?tick unfreeze; ?server time set noon");
  must(node, `option hud off; server gamemode creative @p; server tp @p ${x} ${y} ${z} 0 0; wait 5t`);
}

/** Leaves the test world, and deletes it when every check on the node held. */
export function leaveWorld(node, held) {
  send(node, "?leave", WORLD_SECONDS);
  if (held) {
    send(node, `?delete world ${WORLD}`);
  }
}

/** Quits a node's client, which saves the world and waits for the game to exit. */
export function closeGame(node) {
  try {
    send(node, "quit");
  } catch (error) {
    if (!(error instanceof GameGone)) {
      throw error;
    }
  }
}
