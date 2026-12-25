#!/usr/bin/env node
// node tools/audit.mjs
// Checks each node's jar in build/libs: its loader's metadata pins the node's Minecraft range, it holds neither the
// other loader's metadata nor its half of dev/neonart/platform, nor anything in NEVER, it holds the icon and the
// resource pack its loader looks for, and no jar of this version is left over from a node that is gone.

import { LOADER_METADATA, runAudit } from "mod-tooling/audit";
import { PACKAGE, project } from "./nodes.mjs";

// What no jar may hold: the GameTests, which stay in development, Blockpilot, which only plays them, and Luminel's
// classes, which Luminel's own jar brings.
const NEVER = [/^dev\/neonart\/gametest\//, /NeonArtGameTests/, /\/structures?\/empty\.nbt$/, /gametest_site\.json$/,
  /blockpilot/i, /^dev\/luminel\//];

// NeoForge 26.2 and later warn on startup if the square icon still uses logoFile.
function checkIcon(jar, node) {
  const loader = project.loaderOf(node);
  if (loader === "fabric") {
    return [];
  }
  const key = loader === "neoforge" && project.minecraftAtLeast(node, "26.2") ? "iconFile" : "logoFile";
  const icon = "assets/neonart/icon.png";
  const toml = jar.text(LOADER_METADATA[loader].file);
  const fields = [...toml.matchAll(/^\s*(logoFile|iconFile)\s*=\s*"([^"]+)"/gm)];
  return fields.length === 1 && fields[0][1] === key && fields[0][2] === icon && jar.entries().includes(icon)
    ? [] : [`expected ${key} to point to the packaged ${icon}`];
}

// The resource pack for signs in pixels, which each loader offers from the jar: without it Fabric offers none without a
// word, and Forge and NeoForge crash as they start.
function checkPixelPack(jar) {
  const entries = jar.entries();
  return ["pack.mcmeta", "pack.png", "assets/neonart/pixel_signs.json"].map((file) => `resourcepacks/pixels/${file}`)
    .filter((file) => !entries.includes(file)).map((file) => `${file} is missing`);
}

process.exitCode = runAudit({
  project,
  packagePath: PACKAGE,
  never: NEVER,
  metadata: LOADER_METADATA,
  checks: [checkIcon, checkPixelPack],
});
