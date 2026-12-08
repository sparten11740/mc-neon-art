// The effects' resources (docs/backlog/09-effects.md): flicker's buzz, its sound event heard only within a few
// blocks, its sound, made by tools/resources/sounds/buzz.mjs and copied from beside it, and its subtitle.
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const BUZZ = readFileSync(join(dirname(fileURLToPath(import.meta.url)), "sounds", "buzz.ogg"));
// How far off the buzz is heard at all, in blocks, falling away to nothing there.
const HEARD = 8;

/** Writes flicker's buzz: its sound event, its sound and its subtitle. */
export function effectsResources(out) {
  const subtitle = `subtitles.${out.modId}.sign.buzz`;
  out.json("main", `assets/${out.modId}/sounds.json`, {
    "sign.buzz": { sounds: [{ name: `${out.modId}:sign/buzz`, attenuation_distance: HEARD }], subtitle },
  });
  out.write("main", `assets/${out.modId}/sounds/sign/buzz.ogg`, BUZZ);
  out.lang({ [subtitle]: "Neon sign buzzes" });
}
