// The resource pack the jar offers for signs in the game's own pixels (PixelPack.java), off until a player picks it:
// its one file that asks for them, its description and its icon, the lit sign's own.
import { readFileSync } from "node:fs";
import { inLanguages } from "./lang.mjs";

const FOLDER = "resourcepacks/pixels";
const TITLE = "pack.neonart.pixels";
const ICON = new URL("./textures/neon_sign.png", import.meta.url);

/** Writes the pack for one format. */
export function pixelPack(out) {
  out.json("main", `${FOLDER}/pack.mcmeta`,
    { pack: { description: { translate: `${TITLE}.description` }, ...out.format.packFormat } });
  out.write("main", `${FOLDER}/pack.png`, readFileSync(ICON));
  out.json("main", `${FOLDER}/assets/${out.modId}/pixel_signs.json`,
    { about: "Neon signs are drawn in Minecraft's own pixels while a resource pack in use holds this file." });
  inLanguages(out, {
    [TITLE]: ["Neon Art: Pixel Signs", "Neon Art: Pixel-Schilder"],
    [`${TITLE}.description`]: ["Draws neon signs in square pixels", "Zeichnet Neonschilder in eckigen Pixeln"],
  });
}
