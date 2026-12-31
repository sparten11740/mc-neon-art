// The sign's resources (docs/backlog/03-sign-block-and-item.md): the block's model, which draws nothing (the tubes are
// the renderer's) but the bits its breaking throws; the item, blank or lit as it carries a design; its recipe;
// the anchor-only loot table copying the design onto the item; and the names and the reasons a sign may not hang.
import { readFileSync } from "node:fs";
import { png } from "./encoding.mjs";
import { inLanguages } from "./lang.mjs";

const NAME = "neon_sign";
// The item's icons, drawn by Identity in the designer's colors: a wave tube on the dark board with dark iron
// electrodes at its ends, unlit pale glass while blank and lit, glowing on the board, once it carries a design, as an
// empty map turns into a map.
const ICON = new URL("./textures/neon_sign.png", import.meta.url);
const BLANK_ICON = new URL("./textures/neon_sign_blank.png", import.meta.url);
const BLANK = `${NAME}_blank`;

const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
  "purple", "blue", "brown", "green", "red", "black"];

/**
 * The sign's item, its blank icon while its stack carries no design and its lit one once it does: from 1.21.4 its item
 * definition asks for the design component; before, its model switches on {@code neonart:designed}, which the client
 * gives it (NeonArtClient.DESIGNED).
 */
function signItem(out) {
  const model = (icon) => ({ parent: "minecraft:item/generated", textures: { layer0: `${out.modId}:item/${icon}` } });
  const at = (path) => `assets/${out.modId}/${path}`;
  out.write("main", at(`textures/item/${NAME}.png`), readFileSync(ICON));
  out.write("main", at(`textures/item/${BLANK}.png`), readFileSync(BLANK_ICON));
  out.json("main", at(`models/item/${BLANK}.json`), model(BLANK));
  if (out.format.itemDefinitions) {
    out.json("main", at(`models/item/${NAME}.json`), model(NAME));
    out.json("main", at(`items/${NAME}.json`), { model: {
      type: "minecraft:condition", property: "minecraft:has_component", component: `${out.modId}:design`,
      on_true: { type: "minecraft:model", model: `${out.modId}:item/${NAME}` },
      on_false: { type: "minecraft:model", model: `${out.modId}:item/${BLANK}` },
    } });
    return;
  }
  out.json("main", at(`models/item/${NAME}_designed.json`), model(NAME));
  out.json("main", at(`models/item/${NAME}.json`), { ...model(BLANK),
    overrides: [{ predicate: { [`${out.modId}:designed`]: 1 }, model: `${out.modId}:item/${NAME}_designed` }] });
}

/** Writes the sign's resources for one format. */
export function signResources(out) {
  const id = `${out.modId}:${NAME}`;
  out.json("main", `assets/${out.modId}/blockstates/${NAME}.json`,
    { variants: { "": { model: `${out.modId}:block/${NAME}` } } });
  out.json("main", `assets/${out.modId}/models/block/${NAME}.json`,
    { textures: { particle: "minecraft:block/black_stained_glass" } });
  signItem(out);
  // The plain white texture a sign's tubes are drawn over at run time, every quad tinted by its corners' colors.
  out.write("main", `assets/${out.modId}/textures/misc/white.png`, png(16, 16, () => [255, 255, 255, 255]));
  out.shaped(NAME, ["PPP", "CRG"], {
    P: "minecraft:glass_pane", C: "minecraft:copper_ingot", R: "minecraft:redstone", G: "minecraft:glowstone_dust",
  }, id, 1, ["minecraft:copper_ingot", "minecraft:redstone", "minecraft:glowstone_dust"]);
  out.json("main", `data/${out.modId}/${out.format.lootTables}/blocks/${NAME}.json`, {
    type: "minecraft:block",
    pools: [{
      rolls: 1,
      ...out.format.when([["blockState", id, { col: "0", row: "0" }]]),
      entries: [{
        type: "minecraft:item", name: id, ...out.format.doing([["copyFromBlockEntity", [`${out.modId}:design`]]]),
      }],
    }],
    random_sequence: `${out.modId}:blocks/${NAME}`,
  });
  // The glass a sign placed on takes the place of (docs/backlog/15-mounts.md): the game's own, and the loaders' common
  // tag where a mod adds its glass to it.
  out.json("main", `data/${out.modId}/${out.format.blockTags}/sign_glass.json`, {
    values: ["minecraft:glass", "minecraft:tinted_glass", ...DYES.map((dye) => `minecraft:${dye}_stained_glass`),
      { id: out.format.glassBlocks, required: false }],
  });
  inLanguages(out, {
    [`block.${out.modId}.${NAME}`]: ["Neon Sign", "Neonschild"],
    [`item.${out.modId}.${NAME}`]: ["Neon Sign", "Neonschild"],
    [`item.${out.modId}.${NAME}.empty`]: ["Blank Neon Sign", "Leeres Neonschild"],
    [`item.${out.modId}.${NAME}.blank`]: ["Use to open the Neon Sign Designer",
      "Benutzen öffnet den Neonschild-Designer"],
    [`item.${out.modId}.${NAME}.size`]: ["%s × %s blocks", "%s × %s Blöcke"],
    [`${out.modId}.sign.refused.not_on_a_wall`]: ["A neon sign hangs on a wall", "Neonschilder hängen an Wänden"],
    [`${out.modId}.sign.refused.outside_world`]: ["The sign would reach past the edge of the world",
      "Das Schild würde über den Rand der Welt hinausragen"],
    [`${out.modId}.sign.refused.not_allowed`]: ["You can't build here", "Hier darfst du nicht bauen"],
    [`${out.modId}.sign.refused.no_room`]: ["There's no room for the sign here", "Hier ist kein Platz für das Schild"],
    [`${out.modId}.sign.refused.in_the_way`]: ["Someone is standing where the sign would go",
      "Jemand steht, wo das Schild hinkäme"],
    [`${out.modId}.sign.refused.no_wall`]: ["Every block of the sign needs a solid wall behind it",
      "Jeder Block des Schilds braucht eine feste Wand dahinter"],
    [`${out.modId}.sign.refused.no_floor`]: ["A sign lying on a floor needs solid ground under every block of it",
      "Ein liegendes Schild braucht unter jedem seiner Blöcke festen Boden"],
    [`${out.modId}.sign.refused.no_ceiling_over`]: [
      "A sign under a ceiling needs a solid ceiling over every block of it",
      "Ein Schild unter der Decke braucht über jedem seiner Blöcke eine feste Decke"],
    [`${out.modId}.sign.refused.no_bracket_wall`]: ["A sign on a bracket needs a solid wall along its edge",
      "Ein Schild am Ausleger braucht eine feste Wand an seiner Kante"],
    [`${out.modId}.sign.refused.no_ceiling`]: ["A hanging sign needs a block above each of its top corners",
      "Ein hängendes Schild braucht einen Block über jeder oberen Ecke"],
    [`${out.modId}.sign.refused.no_footing`]: ["A standing sign needs something solid under its middle",
      "Ein stehendes Schild braucht unter seiner Mitte etwas Festes"],
    [`${out.modId}.sign.refused.no_glass`]: ["A sign placed in glass needs glass at every block it takes",
      "Ein Schild im Glas braucht Glas an jedem Block, den es einnimmt"],
    [`${out.modId}.sign.refused.no_pane`]: ["Every block of the sign needs a pane or bars running across it",
      "Jeder Block des Schilds braucht durchgehende Scheiben oder Gitter"],
    [`${out.modId}.sign.refused.chunk_full`]: ["This chunk holds too many neon signs already",
      "In diesem Chunk sind schon zu viele Neonschilder"],
    [`${out.modId}.sign.copied`]: ["Design copied into your sign", "Design in dein Schild kopiert"],
    [`${out.modId}.sign.refused.lacking`]: ["Missing %s", "Es fehlt: %s"],
    [`${out.modId}.sign.lacking_item`]: ["%s × %s", "%s × %s"],
    // What stands between two items missing.
    [`${out.modId}.sign.lacking_between`]: [", ", ", "],
    // The game rule, as 1.21.1 names its rules (in full) and as 1.21.11 on name them (by their id's parts).
    ...gameRule(`gamerule.${out.modId}:free_signs`),
    ...gameRule(`gamerule.${out.modId}.free_signs`),
    [`${out.modId}.sign.edit_refused.gone`]: ["The sign is gone; your edit wasn't saved",
      "Das Schild ist weg; Änderung nicht gespeichert"],
    [`${out.modId}.sign.edit_refused.changed`]: ["The sign changed while you edited it; your edit wasn't saved",
      "Das Schild hat sich geändert; Änderung nicht gespeichert"],
    [`${out.modId}.sign.edit_refused.too_far`]: ["You're too far from the sign; your edit wasn't saved",
      "Du bist zu weit vom Schild weg; Änderung nicht gespeichert"],
  });
}

/** The free signs game rule's name and description, under a key as one version or another names its rules. */
function gameRule(key) {
  return {
    [key]: ["Free Neon Signs", "Kostenlose Neonschilder"],
    [`${key}.description`]: ["Neon Signs take nothing from players' inventories",
      "Neonschilder verbrauchen nichts aus dem Inventar der Spieler"],
  };
}
