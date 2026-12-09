// The sign's resources (docs/backlog/03-sign-block-and-item.md): the block's model, which draws nothing (the tubes are
// the renderer's) but the bits its breaking throws; the item, drawn as a pink neon wave on a dark board; its recipe;
// the anchor-only loot table copying the design onto the item; and the names and the reasons a sign may not hang.
import { png } from "./encoding.mjs";
import { inLanguages } from "./lang.mjs";

const NAME = "neon_sign";
// The item's size in pixels, and how many points across each pixel is worked out from, so its edges blend.
const SIZE = 16;
const POINTS = 4;
// The board: its corners, in pixels from the top left, its color and its rim's.
const BOARD = [1, 3, 15, 13];
const BOARD_COLOR = [0x1b, 0x1d, 0x24];
const RIM_COLOR = [0x3a, 0x3e, 0x48];
// The tube: a wave across the board, so far either side of its middle, so many waves across; its core, its glass and
// its glow, each so far out from its middle line in pixels, and their colors.
const WAVE_MIDDLE = 8;
const WAVE_HEIGHT = 2;
const WAVE_FROM = 3.5;
const WAVE_TO = 12.5;
const WAVES = 1.25;
const CORE = 0.45;
const GLASS = 1.05;
const GLOW = 2.6;
const CORE_COLOR = [0xff, 0xd6, 0xec];
const PINK = [0xff, 0x2d, 0x95];

/** How far a point is from the tube's middle line, in pixels. */
function fromTube(x, y) {
  let nearest = Infinity;
  for (let step = 0; step <= 200; step++) {
    const tx = WAVE_FROM + ((WAVE_TO - WAVE_FROM) * step) / 200;
    const ty = WAVE_MIDDLE + WAVE_HEIGHT * Math.sin(((tx - WAVE_FROM) / (WAVE_TO - WAVE_FROM)) * WAVES * 2 * Math.PI);
    nearest = Math.min(nearest, Math.hypot(x - tx, y - ty));
  }
  return nearest;
}

/** The color at a point of the item, as [red, green, blue, alpha]. */
function colorAt(x, y) {
  const [left, top, right, bottom] = BOARD;
  if (x < left || x >= right || y < top || y >= bottom) {
    return [0, 0, 0, 0];
  }
  const rim = x < left + 1 || x >= right - 1 || y < top + 1 || y >= bottom - 1;
  const board = rim ? RIM_COLOR : BOARD_COLOR;
  const off = fromTube(x, y);
  if (off <= CORE) {
    return [...CORE_COLOR, 255];
  }
  if (off <= GLASS) {
    return [...PINK, 255];
  }
  const glow = off <= GLOW ? (1 - (off - GLASS) / (GLOW - GLASS)) * 0.7 : 0;
  return [...board.map((value, at) => Math.round(value * (1 - glow) + PINK[at] * glow)), 255];
}

/** The item's texture, each pixel the average of its points. */
function texture() {
  return png(SIZE, SIZE, (px, py) => {
    const sum = [0, 0, 0, 0];
    for (let sx = 0; sx < POINTS; sx++) {
      for (let sy = 0; sy < POINTS; sy++) {
        const color = colorAt(px + (sx + 0.5) / POINTS, py + (sy + 0.5) / POINTS);
        color.forEach((value, at) => { sum[at] += value; });
      }
    }
    return sum.map((value) => Math.round(value / (POINTS * POINTS)));
  });
}

/** The game's sixteen dyes, by name, as its stained glass is named after them. */
const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
  "purple", "blue", "brown", "green", "red", "black"];

/** Writes the sign's resources for one format. */
export function signResources(out) {
  const id = `${out.modId}:${NAME}`;
  out.json("main", `assets/${out.modId}/blockstates/${NAME}.json`,
    { variants: { "": { model: `${out.modId}:block/${NAME}` } } });
  out.json("main", `assets/${out.modId}/models/block/${NAME}.json`,
    { textures: { particle: "minecraft:block/black_stained_glass" } });
  out.item(NAME, texture());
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
  out.json("main", `data/${out.modId}/tags/block/sign_glass.json`, {
    values: ["minecraft:glass", "minecraft:tinted_glass", ...DYES.map((dye) => `minecraft:${dye}_stained_glass`),
      { id: "#c:glass_blocks", required: false }],
  });
  inLanguages(out, {
    [`block.${out.modId}.${NAME}`]: ["Neon Sign", "Neonschild"],
    [`item.${out.modId}.${NAME}`]: ["Neon Sign", "Neonschild"],
    [`item.${out.modId}.${NAME}.blank`]: ["Blank", "Leer"],
    [`item.${out.modId}.${NAME}.size`]: ["%s × %s blocks", "%s × %s Blöcke"],
    [`${out.modId}.sign.refused.not_on_a_wall`]: ["A neon sign hangs on a wall", "Neonschilder hängen an Wänden"],
    [`${out.modId}.sign.refused.outside_world`]: ["The sign would reach past the edge of the world",
      "Das Schild würde über den Rand der Welt hinausragen"],
    [`${out.modId}.sign.refused.not_allowed`]: ["You can't build here", "Hier darfst du nicht bauen"],
    [`${out.modId}.sign.refused.no_room`]: ["There's no room for the sign here", "Hier ist kein Platz für das Schild"],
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
