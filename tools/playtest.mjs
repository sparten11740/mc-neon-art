#!/usr/bin/env node
// Plays Neon Art in its dev client through Blockpilot (github.com/sparten11740/mc-blockpilot), a client mod that lets
// a script drive the game with real keys and clicks and read back what happened, and says what held.
//
//   node tools/playtest.mjs [--node <node> | --nodes all] [--smoke] [--keep] [--blockpilot-jar <jar>]
//     [--mods <Modrinth project>:<version> or <jar>,...] [--list] [check...]
//
// --node names the node to play (default the checked-in 1.21.1-neoforge); --nodes all plays every node Blockpilot has a
// jar for, one after another. --smoke plays only the smoke checks, which say a node starts and the mod works at all;
// naming checks plays only those. With no dev client of the node running, one is started (./gradlew
// :neonart:<node>:runClient with Blockpilot's release, or with the jar --blockpilot-jar names, to try one built
// locally), with the mods --mods names beside Neon Art, from Modrinth (Sodium and Iris for a look under shaders, say)
// or as jars built locally (Luminel's for the node, say), and closed again at the end, unless --keep. The checks play
// in a fresh flat world, made for them and deleted again once every check held; a failed run leaves it to be looked at.
// The exit code is 0 when every check held, 1 when one failed, and 2 when a game could not be started or reached.
import { spawn, spawnSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { basename, join, resolve } from "node:path";
import { answers, GameGone, launcher, must, REPLY_SECONDS, send } from "./blockpilot.mjs";
import { checkedIn, LOADED_ON, LOADER_NAMES, loaderOf, nodeDir, nodeProperties, nodes, ROOT } from "./nodes.mjs";

// The Blockpilot release the dev clients run, from its GitHub releases (see neonart/blockpilot.gradle.kts).
const BLOCKPILOT_VERSION = "1.5.0";
// The test world the checks play in, made afresh for each run.
const WORLD = "neonart-test";
// How long a client may take to start, and a world to be made or left, in seconds.
const START_SECONDS = 600;
const WORLD_SECONDS = 120;

const failures = [];

/** Records a check's outcome and prints it, with what was seen. */
function expect(held, what, seen = "") {
  console.log(`  ${held ? "ok  " : "FAIL"} ${what}${seen ? `: ${seen}` : ""}`);
  if (!held) {
    failures.push(what);
  }
}

/** The nodes Blockpilot has a jar for: those marked `blockpilot=true` in their gradle.properties. */
function blockpilotNodes() {
  return nodes().filter((node) => nodeProperties(node).blockpilot === "true");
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
 * Starts a node's dev client with Blockpilot and whatever else the client's Gradle properties ask for, unless one
 * answers; whether it did.
 */
function reachGame(node, clientProperties) {
  if (answers(node)) {
    return false;
  }
  console.log(`  starting ${node}'s dev client`);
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
function freshWorld(node) {
  send(node, "?leave", WORLD_SECONDS);
  send(node, `?delete world ${WORLD}`);
  must(node, `create world ${WORLD} flat peaceful ${WORLD_RULES}`, WORLD_SECONDS);
  const { pos } = must(node, `wait 40t; settle timeout=${WORLD_SECONDS}s; status`, WORLD_SECONDS + REPLY_SECONDS);
  send(node, "?server kill @e[type=!minecraft:player]; wait 2t; ?server kill @e[type=!minecraft:player]");
  return pos;
}

/**
 * Puts the player back where every check starts, whatever the check before left: on the spot they joined the world on,
 * standing on the ground in creative mode, not flying, with nothing in their inventory, the camera their own and the
 * HUD hidden, so what a check reads is never covered by the chat, the crosshair or the hand.
 */
function backToStart(node, [x, y, z]) {
  send(node, "?server clear @p; ?fly off; ?camera reset");
  must(node, `option hud off; server gamemode creative @p; server tp @p ${x} ${y} ${z} 0 0; wait 5t`);
}

/** Leaves the test world, and deletes it when every check on the node held. */
function leaveWorld(node, held) {
  send(node, "?leave", WORLD_SECONDS);
  if (held) {
    send(node, `?delete world ${WORLD}`);
  }
}

/** Plays a check from where every check starts: one that throws has failed, but the others still play. */
function runCheck(name, node, start) {
  try {
    backToStart(node, start);
    CHECKS[name].run(node);
  } catch (error) {
    if (error instanceof GameGone) {
      throw error;
    }
    expect(false, `${name} could not finish`, error.message);
  }
}

/** Quits a node's client, which saves the world and waits for the game to exit. */
function closeGame(node) {
  try {
    send(node, "quit");
  } catch (error) {
    if (!(error instanceof GameGone)) {
      throw error;
    }
  }
}

// --- Checks ----------------------------------------------------------------------------------------------------------

// The game starts with Neon Art in it: its log says Neon Art loaded on the node's own loader.
function checkLoads(node) {
  const log = join(nodeDir(node), "run", "logs", "latest.log");
  const loader = LOADER_NAMES[loaderOf(node)];
  const lines = existsSync(log) ? readFileSync(log, "utf8").split("\n") : [];
  const line = lines.find((entry) => entry.includes(LOADED_ON));
  expect(Boolean(line) && line.includes(`${LOADED_ON} ${loader}`),
    "the game starts with Neon Art loaded on its loader",
    line ? line.slice(line.indexOf(LOADED_ON)) : "no line in the log");
}

// A world can be made and played: the player stands in it, alive.
function checkInWorld(node) {
  const status = must(node, "status");
  expect(Array.isArray(status.pos) && status.hp > 0, "a fresh world is joined, the player standing in it",
    status.pos ? status.pos.join(", ") : "");
}

const CHECKS = {
  loads: { run: checkLoads, smoke: true, about: "the game starts with Neon Art loaded on the node's loader" },
  "in-world": { run: checkInWorld, smoke: true, about: "a fresh flat world is made and joined" },
};

// --- Running ---------------------------------------------------------------------------------------------------------

/** Plays the checks chosen on one node, starting its client if need be and closing it again unless kept. */
function playNode(node, chosen, clientProperties, keep) {
  console.log(`\n${node}`);
  let started = false;
  let reached = true;
  const failedBefore = failures.length;
  try {
    started = reachGame(node, clientProperties);
    const start = freshWorld(node);
    chosen.forEach((name) => runCheck(name, node, start));
    leaveWorld(node, failures.length === failedBefore);
  } catch (error) {
    if (!(error instanceof GameGone)) {
      throw error;
    }
    console.error(`  ${error.message}`);
    reached = false;
  }
  for (let failed = failedBefore; failed < failures.length; failed++) {
    failures[failed] = `${node}: ${failures[failed]}`;
  }
  if (started && !keep) {
    closeGame(node);
  }
  return reached;
}

function main() {
  const args = process.argv.slice(2);
  if (args.includes("--list")) {
    Object.entries(CHECKS).forEach(([name, check]) => console.log(
      `${name.padEnd(20)}${check.smoke ? "smoke " : "      "}${check.about}`));
    return 0;
  }
  const valueOf = (option) => (args.includes(option) ? args[args.indexOf(option) + 1] : undefined);
  if (args.includes("--nodes") && valueOf("--nodes") !== "all") {
    console.error("--nodes takes only all, to play every Blockpilot node; --node <node> plays one");
    return 2;
  }
  const playing = args.includes("--nodes") ? blockpilotNodes() : [valueOf("--node") ?? checkedIn()];
  // A jar is built for one Minecraft version and loader, named for it (blockpilot-<version>+<node>.jar), so it plays
  // that one node; Gradle would read a relative path from the node's folder, so it goes on whole.
  const blockpilotJar = valueOf("--blockpilot-jar") && resolve(valueOf("--blockpilot-jar"));
  const forNode = blockpilotJar && playing.length === 1 && basename(blockpilotJar).endsWith(`+${playing[0]}.jar`);
  if (blockpilotJar && (!existsSync(blockpilotJar) || !forNode)) {
    console.error("--blockpilot-jar takes one node and a jar there for it, blockpilot-<version>+<node>.jar: "
      + blockpilotJar);
    return 2;
  }
  const takesValue = ["--node", "--nodes", "--blockpilot-jar", "--mods"];
  const named = args.filter((arg, i) => !arg.startsWith("--") && !takesValue.includes(args[i - 1]));
  const unknown = named.filter((name) => !CHECKS[name]);
  if (unknown.length) {
    console.error(`No such check: ${unknown.join(", ")}. See --list.`);
    return 2;
  }
  const wanted = (name) => (named.length ? named.includes(name) : !args.includes("--smoke") || CHECKS[name].smoke);
  const chosen = Object.keys(CHECKS).filter(wanted);
  const clientProperties = [blockpilotJar ? `-Pneonart.blockpilotJar=${blockpilotJar}`
    : `-Pneonart.blockpilot=${BLOCKPILOT_VERSION}`];
  // A jar is named by its whole path, as Gradle would read a relative one from the node's folder.
  const mods = (valueOf("--mods") ?? "").split(",").filter(Boolean)
    .map((mod) => (mod.endsWith(".jar") ? resolve(mod) : mod));
  if (mods.length) {
    clientProperties.push(`-Pneonart.runMods=${mods.join(",")}`);
  }
  const unreached = playing.filter((node) => !playNode(node, chosen, clientProperties, args.includes("--keep")));
  if (failures.length) {
    console.log(`\n${failures.length} failed:\n  ${failures.join("\n  ")}`);
  }
  if (unreached.length) {
    console.log(`\nNot played, the game not reached: ${unreached.join(", ")}.`);
    return 2;
  }
  if (failures.length === 0) {
    console.log("\nEvery check held.");
  }
  return failures.length === 0 ? 0 : 1;
}

process.exit(main());
