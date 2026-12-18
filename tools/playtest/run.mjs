// Plays the chosen plays on a node, each from where every play starts, one that throws failing alone.

import { GameGone } from "../blockpilot.mjs";
import { backToStart, clockSteps, closeGame, expect, failures, freshWorld, leaveWorld, reachGame } from "./harness.mjs";
import { CHECKS } from "./plays/index.mjs";

/** Plays a check from where every check starts: one that throws has failed, but the others still play. */
function runCheck(name, node, start) {
  if (CHECKS[name].stepsClock && !clockSteps(node)) {
    console.log(`  skipping ${name}: it steps the frozen game's clock, which Blockpilot's tick freeze on this version `
      + "stops on the server alone, the client's clock running on");
    return;
  }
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

/** Plays the checks chosen on one node, starting its client if need be and closing it again unless kept. */
export function playNode(node, chosen, clientProperties, keep) {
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
