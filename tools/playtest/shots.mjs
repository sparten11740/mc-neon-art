// The plays' screenshots, kept as build/playtest/<node>/<name>.png until the next run.

import { copyFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { must } from "../blockpilot.mjs";
import { ROOT } from "../nodes.mjs";

// Where a run keeps the checks' screenshots, a folder for each node, each named for its check, until the next run.
export const SHOTS = join(ROOT, "build", "playtest");
export const shotsKept = [];

/** Keeps the frame the game draws next as a check's screenshot, build/playtest/<node>/<name>.png. */
export function screenshot(node, name) {
  keepShot(node, name, must(node, "wait 5t; screenshot 1280").file);
}

/** Keeps a screenshot Blockpilot took as build/playtest/<node>/<name>.png; where it is kept. */
export function keepShot(node, name, file) {
  const kept = join(SHOTS, node, `${name}.png`);
  mkdirSync(dirname(kept), { recursive: true });
  copyFileSync(file, kept);
  shotsKept.push(kept);
  return kept;
}
