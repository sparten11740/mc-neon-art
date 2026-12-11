// The smoke plays: the game starts with Neon Art loaded on its loader, and a fresh flat world is made and joined.

import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { must } from "../../blockpilot.mjs";
import { LOADED_ON, LOADER_NAMES, loaderOf, nodeDir } from "../../nodes.mjs";
import { expect } from "../harness.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  loads: { run: checkLoads, smoke: true, about: "the game starts with Neon Art loaded on the node's loader" },
  "in-world": { run: checkInWorld, smoke: true, about: "a fresh flat world is made and joined" },
};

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
