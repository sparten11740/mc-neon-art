#!/usr/bin/env node
// node tools/boot.mjs [node...]
// node tools/boot.mjs --matrix
// Boots each node's jar (every node's by default) on a real dedicated server of its loader: Fabric on the oldest
// loader the jar accepts with the node's Fabric API, Forge and NeoForge on the node's version, and 1.20.1's Forge jar
// also on NeoForge 47.1. A boot holds when the server logs Neon Art's line naming the loader it is on, comes up, and
// stops cleanly. --matrix prints the nodes and the Java each runs on as a GitHub Actions matrix.

import { combine, loadedOn, runBoot, servers } from "mod-tooling/boot";
import { LOADED_ON, LOADER_NAMES, project } from "./nodes.mjs";

process.exitCode = await runBoot(
  { project, servers: combine(servers.ownLoader, servers.withLegacyNeoforge),
    expect: [loadedOn(LOADED_ON, LOADER_NAMES)] },
  process.argv.slice(2),
);
