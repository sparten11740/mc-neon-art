#!/usr/bin/env node
// node tools/audit.mjs
// Checks each node's jar in build/libs: its loader's metadata pins the node's Minecraft range, it holds neither the
// other loader's metadata nor its half of dev/neonart/platform, nor anything in NEVER, and no jar of this version is
// left over from a node that is gone.

import { LOADER_METADATA, runAudit } from "mod-tooling/audit";
import { PACKAGE, project } from "./nodes.mjs";

// What no jar may hold: the GameTests, which stay in development, Blockpilot, which only plays them, and Luminel's
// classes, which Luminel's own jar brings.
const NEVER = [/^dev\/neonart\/gametest\//, /NeonArtGameTests/, /\/structures?\/empty\.nbt$/, /gametest_site\.json$/,
  /blockpilot/i, /^dev\/luminel\//];

process.exitCode = runAudit({
  project,
  packagePath: PACKAGE,
  never: NEVER,
  metadata: { fabric: LOADER_METADATA.fabric, neoforge: LOADER_METADATA.neoforge },
});
