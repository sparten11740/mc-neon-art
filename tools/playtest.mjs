#!/usr/bin/env node
// Plays Neon Art in its dev client through Blockpilot (github.com/sparten11740/mc-blockpilot), a client mod that lets
// a script drive the game with real keys and clicks and read back what happened, and says what held.
//
//   node tools/playtest.mjs [--node <node> | --nodes all] [--smoke] [--keep] [--blockpilot-jar <jar>]
//     [--mods <Modrinth project>:<version> or <jar>,...] [--list] [check...]
//   node tools/playtest.mjs --costs <costs.json> <costs.json>...
//
// --node names the node to play (default the checked-in 1.21.1-neoforge); --nodes all plays every node Blockpilot has a
// jar for, one after another. --smoke plays only the smoke checks, which say a node starts and the mod works at all;
// naming checks plays only those. With no dev client of the node running, one is started (./gradlew
// :neonart:<node>:runClient with Blockpilot's release, or with the jar --blockpilot-jar names, to try one built
// locally), with the mods --mods names beside Neon Art, from Modrinth (Sodium and Iris for a look under shaders, say)
// or as jars built locally (Luminel's for the node, say, {node} in a jar's path standing for the node's name, so one
// --mods serves --nodes all), and closed again at the end, unless --keep. A check that needs a mod plays only where
// --mods brings it, and one that reads what is drawn without a mod only where it does not. The checks play
// in a fresh flat world, made for them and deleted again once every check held; a failed run leaves it to be looked at.
// The exit code is 0 when every check held, 1 when one failed, and 2 when a game could not be started or reached.
//
// A check that measures what a scene costs the frames (sceneCost, as wall-cost does) keeps its readings, with the
// tree's commit, as build/playtest/<node>/<scene>.json, and each round as build/playtest/<node>/rounds/<scene>-<time>
// .json. --costs sets such files side by side, the first as the base, each reading's change from it in percent: the
// same scene played on two builds, say, from two worktrees, for a change's cost; or on one, twice, for how far
// readings wander alone. Given 3 rounds or more of each build, it judges each reading by its median: a change holds
// where neither build's rounds lie more than 5% apart, or where every round of one lies past every round of the other
// by more than either's spread ("rounds apart"); it is inconclusive otherwise.
//
// The plays live in tools/playtest/plays, a file for each family, registered in run order by plays/index.mjs; what
// they share, the harness among it, lives in tools/playtest.
import { existsSync } from "node:fs";
import { basename, resolve } from "node:path";
import { GameGone } from "./blockpilot.mjs";
import { checkedIn } from "./nodes.mjs";
import {
  backToStart, BLOCKPILOT_VERSION, blockpilotNodes, closeGame, expect, failures, freshWorld, leaveWorld, reachGame,
} from "./playtest/harness.mjs";
import { shotsKept } from "./playtest/shots.mjs";
import { treeCommit } from "./playtest/costs.mjs";
import { compareCosts } from "./playtest/compare.mjs";
import { CHECKS } from "./playtest/plays/index.mjs";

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

// --- Running ---------------------------------------------------------------------------------------------------------

/** Plays the checks chosen on one node, starting its client if need be and closing it again unless kept. */
function playNode(node, chosen, clientProperties, keep) {
  console.log(`\n${node}`);
  let started = false;
  let reached = true;
  const failedBefore = failures.length;
  try {
    started = reachGame(node, clientProperties.map((property) => property.replaceAll("{node}", node)));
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

/**
 * The ids of the mods --mods brings: a Modrinth project's, before its version; a jar's, its name up to the first dash
 * (luminel-1.1.0+1.21.1-neoforge.jar brings luminel).
 */
function broughtMods(mods) {
  return (mods ?? "").split(",").filter(Boolean)
    .map((mod) => (mod.endsWith(".jar") ? basename(mod).split("-")[0] : mod.split(":")[0]).toLowerCase());
}

/** Why a check does not play beside the mods brought, or nothing where it does. */
function whyNot({ needs, without }, brought) {
  if (needs && !brought.includes(needs)) {
    return `it needs ${needs}, which --mods does not bring`;
  }
  if (without && brought.includes(without)) {
    return `it reads what is drawn without ${without}, which --mods brings`;
  }
  return null;
}

function main() {
  const args = process.argv.slice(2);
  if (args.includes("--costs")) {
    compareCosts(args.slice(args.indexOf("--costs") + 1));
    return 0;
  }
  if (!args.includes("--list")) {
    treeCommit();
  }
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
  const brought = broughtMods(valueOf("--mods"));
  const chosen = Object.keys(CHECKS).filter(wanted).filter((name) => {
    const why = whyNot(CHECKS[name], brought);
    if (why) {
      console.log(`skipping ${name}: ${why}`);
    }
    return !why;
  });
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
  if (shotsKept.length) {
    console.log(`\nScreenshots:\n  ${shotsKept.join("\n  ")}`);
  }
  if (failures.length === 0) {
    console.log("\nEvery check held.");
  }
  return failures.length === 0 ? 0 : 1;
}

process.exit(main());
