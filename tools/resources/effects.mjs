// The effects' resources (docs/backlog/09-effects.md): flicker's buzz and a sign going out, their sound events heard
// only within a few blocks, their sounds, made by tools/resources/sounds/buzz.mjs and out.mjs and copied from beside
// them, and their subtitles.
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { inLanguages } from "./lang.mjs";

const SOUNDS = join(dirname(fileURLToPath(import.meta.url)), "sounds");
// Each sign sound by its name, and its subtitle in English and German.
const SIGN_SOUNDS = {
  buzz: ["Neon sign buzzes", "Neonschild surrt"],
  out: ["Neon sign goes out", "Neonschild erlischt"],
};
// How far off the buzz is heard at all, in blocks, falling away to nothing there.
const HEARD = 8;

/** Writes the signs' sounds: each one's sound event, its sound and its subtitle. */
export function effectsResources(out) {
  const subtitle = (name) => `subtitles.${out.modId}.sign.${name}`;
  const names = Object.keys(SIGN_SOUNDS);
  out.json("main", `assets/${out.modId}/sounds.json`, Object.fromEntries(names.map((name) => [`sign.${name}`,
    { sounds: [{ name: `${out.modId}:sign/${name}`, attenuation_distance: HEARD }], subtitle: subtitle(name) }])));
  for (const name of names) {
    out.write("main", `assets/${out.modId}/sounds/sign/${name}.ogg`, readFileSync(join(SOUNDS, `${name}.ogg`)));
  }
  inLanguages(out, Object.fromEntries(names.map((name) => [subtitle(name), SIGN_SOUNDS[name]])));
}
