#!/usr/bin/env node
// node tools/branding.mjs
// Renders Neon Art's icon from mod-tooling: the icon the jar carries, and the animated logo, a large still and the
// banner for its pages. The animation needs ffmpeg.

import { join, relative } from "node:path";
import { writeBrandAssets } from "mod-tooling/branding";
import { iconById } from "mod-tooling/icons";
import { ROOT } from "./nodes.mjs";

const written = writeBrandAssets({ ...iconById("neon-art"), badge: undefined }, {
  stills: [
    { path: join(ROOT, "neonart/src/main/resources/assets/neonart/icon.png"), scale: 1 },
    { path: join(ROOT, "docs/branding/icon-512.png"), scale: 4 },
  ],
  animation: join(ROOT, "docs/branding/icon.gif"),
  banner: join(ROOT, "docs/branding/banner.png"),
});
written.forEach((file) => console.log(relative(ROOT, file)));
