#!/usr/bin/env node
// node tools/boot.mjs [node...]
// node tools/boot.mjs --matrix
// Boots each node's jar (every node's by default) on a real dedicated server of its loader: Fabric on the oldest
// loader the jar accepts with the node's Fabric API, NeoForge on the node's version. A boot holds when the server logs
// Neon Art's line naming the loader it is on, comes up, and stops cleanly. --matrix prints the nodes and the Java each
// runs on as a GitHub Actions matrix.

import { loadedOn, runBoot, servers } from "mod-tooling/boot";
import { LOADED_ON, LOADER_NAMES, project } from "./nodes.mjs";

process.exitCode = await runBoot(
  { project, servers: servers.ownLoader, expect: [loadedOn(LOADED_ON, LOADER_NAMES)] },
  process.argv.slice(2),
);
