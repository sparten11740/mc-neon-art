#!/usr/bin/env node
// node tools/boot.mjs [node...]
// node tools/boot.mjs --matrix
// Each build runs on every Minecraft release its jar supports, with the matching loader and Fabric API.
// --matrix keeps all boots of the same jar in one GitHub Actions job.

import { loadedOn, runBoot } from "mod-tooling/boot";
import { bootServers, LOADED_ON, LOADER_NAMES, project } from "./nodes.mjs";

process.exitCode = await runBoot(
  { project, servers: bootServers,
    expect: [loadedOn(LOADED_ON, LOADER_NAMES)] },
  process.argv.slice(2),
);
