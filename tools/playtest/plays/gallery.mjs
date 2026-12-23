// The pictures of the mod for its pages: a street of neon at night, a bar, a room, the backings and the designer.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { standBefore } from "../sign.mjs";
import { cellMiddle, clickButtons, clickOption, clickPixels, clickSwatch, designer, openDesigner, sizeTo }
  from "../designer-ui.mjs";
import { TEMPLATES, templateSign } from "../template-signs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "gallery-designer": { run: shootDesigner, needs: "luminel",
    about: "with Luminel, the designer's pictures for the mod's pages: a sign lettered, a template open, the library" },
  "gallery-street": { run: shootStreet, needs: "luminel",
    about: "with Luminel, a street of neon at midnight, shot along it and shop by shop, for the mod's pages" },
  "gallery-rooms": { run: shootRooms, needs: "luminel",
    about: "with Luminel, a room, the three backings side by side and every template, shot for the mod's pages" },
};

// How far north of where every play starts each scene is built, clear of the others' sight.
const DESIGNER_ROW = 700;
const STREET_ROW = 800;
const ROOMS_ROW = 1000;
// The palette's swatches by their place in it.
const COLORS = { white: 0, red: 1, orange: 2, amber: 3, lemon: 4, lime: 5, green: 6, turquoise: 7, cyan: 8, blue: 9,
  blacklight: 10, purple: 11, magenta: 12, pink: 13, rose: 14 };
// The backings' names in the designer's menu.
const BACKING_NAMES = { board: "Board", acrylic: "Clear acrylic", none: "No backing" };
// A sign's viewer by the way it faces: a step to their right, a step out from its wall, and the face they click.
const FACINGS = {
  south: { right: [1, 0], out: [0, 1], hit: "0.5,0.5,0.99" },
  east: { right: [0, -1], out: [1, 0], hit: "0.99,0.5,0.5" },
  west: { right: [0, 1], out: [-1, 0], hit: "0.01,0.5,0.5" },
};

// The player is in every world a camera looks at: unseen while the pictures are taken.
const UNSEEN = "server effect give @p minecraft:invisibility infinite 0 true";
const SEEN = "server effect clear @p minecraft:invisibility";

// The street's own shop signs, lettered in the designer as a player would: their size in blocks, their frame, and
// each line with its place from the grid's bottom left, its capitals' height, its color and its effect.
const RAMEN = { size: [6, 2], backing: "board", frame: ["Rounded", "amber"],
  lines: [{ text: "RAMEN", at: [12, 24], letters: 16, color: "red" }] };
const HOTEL = { size: [2, 6], backing: "board", frame: ["Rounded", "cyan"],
  lines: [{ text: "H|O|T|E|L", at: [12, 86], letters: 12, color: "pink" }] };
const ARCADE = { size: [6, 2], backing: "acrylic", frame: ["Straight", "cyan", "Chase"],
  lines: [{ text: "ARCADE", at: [9, 24], letters: 16, color: "magenta" }] };
const BOOKS = { size: [5, 2], backing: "none",
  lines: [{ text: "BOOKS", at: [8, 24], letters: 16, color: "turquoise" }] };

/** Puts one item in the player's first slot, everything else taken. */
function give(node, item) {
  send(node, "?server clear @p");
  must(node, `server give @p ${item} 1; wait 5t; select 0`);
}

/** Picks an option of one of the designer's menus, unless its button shows it already. */
function choose(node, from, option, shown = option) {
  if (from !== shown) {
    clickButtons(node, from);
    clickOption(node, option);
  }
}

/** The designer's letters made so many pixels high, by its two buttons. */
function lettersAt(node, height) {
  for (let step = 0; step < 14; step++) {
    const now = designer(node).letters;
    if (now === height) {
      return;
    }
    clickButtons(node, now < height ? "Larger letters" : "Smaller letters");
  }
  throw new Error(`letters never came to ${height} pixels`);
}

/**
 * A sign lettered in the designer and left in the player's hand, `shot` naming the screenshots taken with its last
 * line being typed and once it is set.
 */
function lettered(node, { size, backing, frame, lines }, shot) {
  give(node, SIGN);
  openDesigner(node, ...lettered.at);
  let report = sizeTo(node, "2 × 1", size);
  choose(node, BACKING_NAMES[report.backing], BACKING_NAMES[backing]);
  if (frame) {
    const [style, color, effect = "Steady"] = frame;
    clickSwatch(node, report, COLORS[color]);
    choose(node, "Effect: Steady", `Effect: ${effect}`);
    choose(node, "Frame: none", style);
    choose(node, `Effect: ${effect}`, "Effect: Steady");
  }
  clickButtons(node, "Text");
  for (const { text, at, letters, color } of lines) {
    clickSwatch(node, report, COLORS[color]);
    lettersAt(node, letters);
    clickPixels(node, [at]);
    must(node, `${text.split("|").map((part) => `type ${part}`).join("; key press enter; ")}; wait 3t`);
    report = designer(node);
    if (!report.lettering.endsWith(",set")) {
      throw new Error(`${text} does not fit: ${report.lettering}, "${report.said}"`);
    }
    if (shot) {
      screenshot(node, `${shot}-typing`);
    }
    must(node, "key press escape; wait 3t");
  }
  if (shot) {
    clickButtons(node, "Edit");
    screenshot(node, shot);
  }
  clickButtons(node, "Done");
  must(node, "wait 10t");
}

/** Whether a sign's anchor stands at a block, or an error saying which sign is missing. */
function mustStand(node, name, [x, y, z]) {
  const { id } = must(node, `block ${x},${y},${z}`);
  if (id !== SIGN) {
    throw new Error(`${name} did not hang: ${id} at ${x} ${y} ${z}`);
  }
}

/** The sign in hand hung flat on a wall, by the wall block behind its lower left cell and the way it faces. */
function flat(node, name, [across, up], [x, y, z], facing) {
  const { right, out, hit } = FACINGS[facing];
  const col = Math.floor((across - 1) / 2);
  const row = Math.floor((up - 1) / 2);
  const [cx, cy, cz] = [x + right[0] * col, y + row, z + right[1] * col];
  must(node, `server tp @p ${cx + 0.5 + out[0] * 3.5} ${cy - 1} ${cz + 0.5 + out[1] * 3.5}; wait 5t; `
    + `use ${cx},${cy},${cz} at ${hit}; wait 5t`);
  mustStand(node, name, [x + out[0], y, z + out[1]]);
}

/** The sign in hand on a bracket, facing south, out from a wall at its left or right, its lowest cells at y. */
function bracket(node, name, [across, up], [x, y, z], side) {
  const row = y + Math.floor((up - 1) / 2);
  const left = side === "left";
  must(node, `server tp @p ${left ? x + 1.3 : x - 0.3} ${row - 1} ${z + 4.5}; wait 5t; `
    + `use ${x},${row},${z} at ${left ? 0.99 : 0.01},0.5,0.5; wait 5t`);
  mustStand(node, name, [left ? x + 1 : x - across, y, z]);
}

/** The sign in hand hanging, facing south, under the block over its top row's middle. */
function hanging(node, name, [across, up], [x, y, z]) {
  must(node, `server tp @p ${x + 0.5} ${y - 3} ${z + 3.5}; wait 5t; use ${x},${y},${z} at 0.5,0,0.5; wait 5t`);
  mustStand(node, name, [x - Math.floor((across - 1) / 2), y - up, z]);
}

/** A template's sign put in the player's hand, on a backing; its size. */
function hold(node, name, backing) {
  const { item, size } = templateSign(node, name, backing);
  give(node, item);
  return size;
}

/** A shot from a camera at a place looking at another, once the lights have settled. */
function shoot(node, name, from, to, fov = 60) {
  must(node, `camera at ${from.join(",")} look ${to.join(",")} fov=${fov}; wait 60t`);
  screenshot(node, `gallery-${name}`);
}

// The designer over the night sky: ARCADE typed inside its frame and then set; Cocktails open from the templates; and
// the templates themselves.
function shootDesigner(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - DESIGNER_ROW;
  standBefore(node, x, y, row);
  must(node, "server time set midnight; server weather clear; option guiScale 4; wait 5t");
  lettered.at = [x, y, row];
  try {
    lettered(node, ARCADE, "gallery-designer-arcade");
    give(node, SIGN);
    openDesigner(node, x, y, row);
    clickButtons(node, "Open", "Templates");
    const listed = designer(node);
    const index = listed.library.split("|").indexOf("Cocktails*");
    must(node, `cursor ${cellMiddle(listed, index)}; wait 5t`);
    screenshot(node, "gallery-designer-templates");
    must(node, `click ${cellMiddle(listed, index)}; wait 5t`);
    screenshot(node, "gallery-designer-cocktails");
    clickButtons(node, "Cancel");
  } finally {
    must(node, "option guiScale 0; wait 5t");
  }
  expect(true, "the designer's pictures are taken");
}

// A building's front along the street: its wall from one place to another, a row of windows on the floor above, a few
// of them lit, and a shop window and a door at the street.
function building(node, [wall, y, from], { block, height, side, lit = [] }) {
  const inward = side === "left" ? -1 : 1;
  const back = wall + inward * 5;
  const facing = side === "left" ? "east" : "west";
  must(node, `server fill ${wall} ${y} ${from} ${back} ${y + height} ${from - 9} ${block}; `
    + `server fill ${wall} ${y - 1} ${from} ${back} ${y - 1} ${from - 9} minecraft:spruce_planks; `
    + `server fill ${wall + inward} ${y} ${from - 1} ${back} ${y + 2} ${from - 8} minecraft:air; `
    + `server fill ${wall} ${y + 1} ${from - 5} ${wall} ${y + 2} ${from - 8} minecraft:glass; `
    + `server fill ${wall} ${y + height} ${from} ${wall} ${y + height} ${from - 9} minecraft:polished_deepslate; `
    + `server setblock ${wall} ${y} ${from - 2} minecraft:dark_oak_door[facing=${facing},half=lower]; `
    + `server setblock ${wall} ${y + 1} ${from - 2} minecraft:dark_oak_door[facing=${facing},half=upper]; `
    + `server fill ${wall + inward} ${y} ${from - 5} ${wall + inward} ${y} ${from - 8} minecraft:dark_oak_planks; `
    + `server setblock ${wall + inward * 3} ${y + 2} ${from - 5} minecraft:lantern[hanging=true]`);
  for (let up = y + 7; up + 2 < y + height; up += 4) {
    for (const along of [2, 6]) {
      const pane = lit.includes(along) ? "minecraft:orange_stained_glass" : "minecraft:black_stained_glass";
      must(node, `server fill ${wall} ${up} ${from - along} ${wall} ${up + 1} ${from - along - 1} ${pane}`);
      if (lit.includes(along)) {
        must(node, `server setblock ${wall + inward} ${up} ${from - along} minecraft:shroomlight`);
      }
    }
  }
}

// The street: a road between two pavements, four shops a side and the cocktail bar closing its far end.
function buildStreet(node, x, y, row) {
  must(node, `server fill ${x - 6} ${y - 1} ${row + 12} ${x + 6} ${y - 1} ${row - 41} minecraft:smooth_stone; `
    + `server fill ${x - 3} ${y - 1} ${row + 12} ${x + 3} ${y - 1} ${row - 36} minecraft:gray_concrete`);
  const left = [["bricks", 10, [6]], ["stone_bricks", 13, []], ["mud_bricks", 10, [2]], ["bricks", 13, []]];
  const right = [["stone_bricks", 10, []], ["bricks", 13, [2]], ["polished_andesite", 10, []], ["mud_bricks", 13, [6]]];
  for (const [side, wall, fronts] of [["left", x - 7, left], ["right", x + 7, right]]) {
    fronts.forEach(([block, height, lit], i) =>
      building(node, [wall, y, row - 10 * i], { block: `minecraft:${block}`, height, side, lit }));
  }
  const end = row - 41;
  must(node, `server fill ${x - 12} ${y} ${end} ${x + 12} ${y + 12} ${end - 5} minecraft:stone_bricks; `
    + `server fill ${x - 6} ${y + 12} ${end + 1} ${x + 6} ${y + 12} ${end + 1} minecraft:polished_deepslate; `
    + `server fill ${x - 5} ${y} ${end - 1} ${x + 5} ${y + 2} ${end - 4} minecraft:air; `
    + `server fill ${x - 5} ${y + 1} ${end} ${x - 2} ${y + 2} ${end} minecraft:glass; `
    + `server fill ${x + 2} ${y + 1} ${end} ${x + 5} ${y + 2} ${end} minecraft:glass; `
    + `server fill ${x - 1} ${y} ${end} ${x + 1} ${y + 2} ${end} minecraft:dark_oak_planks; `
    + `server setblock ${x} ${y} ${end} minecraft:dark_oak_door[facing=south,half=lower]; `
    + `server setblock ${x} ${y + 1} ${end} minecraft:dark_oak_door[facing=south,half=upper]; `
    + `server setblock ${x - 3} ${y + 2} ${end - 3} minecraft:lantern[hanging=true]; `
    + `server setblock ${x + 3} ${y + 2} ${end - 3} minecraft:lantern[hanging=true]`);
  // What stands on the pavements: barrels, plants and benches.
  for (const [dx, dz, block] of [[-6, -9, "barrel"], [-6, -10, "potted_fern"], [6, -9, "potted_azalea_bush"],
    [6, -18, "barrel"], [6, -19, "barrel"], [-6, -29, "potted_fern"], [6, -28, "composter"],
    [-3, -40, "potted_azalea_bush"], [3, -40, "potted_azalea_bush"],
    [-6, -16, "spruce_stairs[facing=west]"], [-6, -17, "spruce_stairs[facing=west]"]]) {
    must(node, `server setblock ${x + dx} ${y} ${row + dz} minecraft:${block}`);
  }
}

// The street's signs: flat ones over the shops' windows, and brackets out over the pavements, hung from the far end
// back, so none stands between the player and the next.
function hangStreet(node, x, y, row) {
  const [left, right, end] = [x - 7, x + 7, row - 41];
  flat(node, "Cocktails", hold(node, "Cocktails", "board"), [x - 2, y + 4, end], "south");
  for (const [name, backing, wall, up, dz] of [["Moon and Stars", "acrylic", "right", 4, -34],
    ["Heart", "none", "left", 3, -34], ["Coffee", "none", "left", 3, -29], ["Rocket", "board", "right", 3, -28],
    ["Cocktail", "acrylic", "right", 3, -21], ["Barber Pole", "board", "right", 2, -11],
    ["Pizza", "acrylic", "left", 3, -9]]) {
    bracket(node, name, hold(node, name, backing), [wall === "left" ? left : right, y + up, row + dz], wall);
  }
  for (const [name, backing, [wx, wy, wz], facing] of [["Open", "board", [left, y + 4, row - 24], "east"],
    ["Music", "acrylic", [left, y + 4, row - 36], "east"], ["Beer", "acrylic", [right, y + 4, row - 38], "west"]]) {
    flat(node, name, hold(node, name, backing), [wx, wy, wz], facing);
  }
  lettered.at = [x, y, row + 20];
  for (const [name, sign, hang] of [
    ["HOTEL", HOTEL, () => bracket(node, "HOTEL", HOTEL.size, [left, y + 4, row - 17], "left")],
    ["BOOKS", BOOKS, () => flat(node, "BOOKS", BOOKS.size, [right, y + 4, row - 19], "west")],
    ["RAMEN", RAMEN, () => flat(node, "RAMEN", RAMEN.size, [left, y + 4, row - 2], "east")],
    ["ARCADE", ARCADE, () => flat(node, "ARCADE", ARCADE.size, [right, y + 4, row - 9], "west")]]) {
    lettered(node, sign);
    hang(name);
  }
}

// The street at midnight, shot down its length, low from the pavement, at the bar, and by the shops on either side.
function shootStreet(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - STREET_ROW;
  standBefore(node, x, y, row);
  must(node, `server time set midnight; server weather clear; fly on; ${UNSEEN}`);
  buildStreet(node, x, y, row);
  hangStreet(node, x, y, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 14}; server clear @p`);
  const at = (dx, dy, dz) => [x + 0.5 + dx, y + dy, row + dz];
  shoot(node, "street", at(0, 2.4, 5), at(0, 4, -24));
  shoot(node, "street-low", at(4.4, 0.7, 2), at(-2, 4.2, -20), 65);
  shoot(node, "street-above", at(2, 9, 4), at(-0.5, 3.5, -22), 60);
  shoot(node, "bar", at(0, 2, -30), at(0, 4, -41), 65);
  shoot(node, "ramen", at(0.5, 2, 2), at(-6, 4.2, -7), 60);
  shoot(node, "arcade", at(-1.5, 2, 1), at(6, 4.2, -8), 60);
  shoot(node, "hotel", at(-1, 2, -9), at(-5.5, 6, -18), 60);
  shoot(node, "books", at(-2, 2, -11.5), at(6, 4.2, -18.5), 60);
  shoot(node, "coffee", at(-3.6, 3.6, -26.4), at(-5, 4, -29), 55);
  must(node, "server time set 13000; wait 20t");
  shoot(node, "street-dusk", at(0, 2.4, 5), at(0, 4, -24));
  must(node, `camera reset; fly off; ${SEEN}`);
  expect(true, "the street's pictures are taken");
}

// A room lit by its neon alone; one sign on each backing, hanging side by side; an acrylic sign on brick from beside
// it; and every template on one wall.
function shootRooms(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - ROOMS_ROW;
  standBefore(node, x, y, row);
  must(node, `server time set midnight; server weather clear; fly on; ${UNSEEN}`);
  room(node, x, y, row);
  backings(node, x, y, row - 40);
  templateWall(node, x, y, row - 80);
  must(node, `camera reset; fly off; ${SEEN}`);
  expect(true, "the rooms' pictures are taken");
}

function room(node, x, y, row) {
  must(node, `server fill ${x - 7} ${y - 1} ${row} ${x + 7} ${y + 6} ${row + 11} minecraft:light_gray_concrete; `
    + `server fill ${x - 6} ${y} ${row + 1} ${x + 6} ${y + 5} ${row + 11} minecraft:air; `
    + `server fill ${x - 6} ${y - 1} ${row + 1} ${x + 6} ${y - 1} ${row + 11} minecraft:spruce_planks; `
    + `server fill ${x - 7} ${y + 6} ${row} ${x + 7} ${y + 6} ${row + 11} minecraft:dark_oak_planks; `
    + `server fill ${x - 7} ${y} ${row} ${x + 7} ${y + 5} ${row} minecraft:bricks; `
    + `server fill ${x - 6} ${y} ${row + 1} ${x - 5} ${y + 3} ${row + 1} minecraft:bookshelf; `
    + `server fill ${x - 2} ${y} ${row + 2} ${x + 2} ${y} ${row + 2} minecraft:dark_oak_stairs[facing=north]; `
    + `server fill ${x - 3} ${y} ${row + 4} ${x + 3} ${y} ${row + 7} minecraft:gray_carpet; `
    + `server setblock ${x} ${y} ${row + 5} minecraft:dark_oak_slab; `
    + `server setblock ${x + 1} ${y} ${row + 5} minecraft:dark_oak_slab; `
    + `server setblock ${x + 5} ${y} ${row + 1} minecraft:jukebox; `
    + `server setblock ${x + 6} ${y} ${row + 1} minecraft:barrel; `
    + `server setblock ${x + 6} ${y + 1} ${row + 1} minecraft:potted_fern; `
    + `server setblock ${x - 4} ${y} ${row + 1} minecraft:potted_azalea_bush`);
  flat(node, "Hello", hold(node, "Hello", "acrylic"), [x - 4, y + 2, row], "south");
  flat(node, "Music", hold(node, "Music", "none"), [x + 7, y + 2, row + 4], "west");
  flat(node, "Moon and Stars", hold(node, "Moon and Stars", "none"), [x - 7, y + 2, row + 6], "east");
  must(node, "server clear @p");
  shoot(node, "room", [x + 0.5, y + 2, row + 10.5], [x + 0.5, y + 2.4, row], 75);
  shoot(node, "room-corner", [x - 4.5, y + 2.2, row + 9.5], [x + 3, y + 2.2, row + 1], 65);
}

function backings(node, x, y, row) {
  must(node, `server fill ${x - 14} ${y} ${row - 4} ${x + 14} ${y + 9} ${row - 4} minecraft:bricks; `
    + `server fill ${x - 14} ${y - 1} ${row - 3} ${x + 14} ${y - 1} ${row + 8} minecraft:smooth_stone; `
    + `server fill ${x - 6} ${y + 5} ${row} ${x + 6} ${y + 5} ${row} minecraft:dark_oak_log[axis=x]`);
  ["board", "acrylic", "none"].forEach((backing, i) =>
    hanging(node, `Cocktail on ${backing}`, hold(node, "Cocktail", backing), [x - 4 + 4 * i, y + 5, row]));
  must(node, "server clear @p");
  shoot(node, "backings", [x + 1, y + 3.4, row + 7.5], [x + 1, y + 3.8, row], 50);
  shoot(node, "backings-close", [x + 4.4, y + 4.4, row + 2.6], [x + 0.6, y + 4, row], 60);
  shoot(node, "backings-behind", [x + 1.6, y + 4.3, row - 2.8], [x + 0.9, y + 4.2, row], 65);
  shoot(node, "backings-side", [x + 3, y + 4.2, row + 1.1], [x + 0.8, y + 3.9, row + 0.5], 55);
  flat(node, "Beer", hold(node, "Beer", "acrylic"), [x + 8, y + 2, row - 4], "south");
  must(node, "server clear @p");
  shoot(node, "acrylic", [x + 7, y + 3.5, row - 1], [x + 9, y + 3, row - 3], 55);
  shoot(node, "acrylic-side", [x + 7.2, y + 3.6, row - 2.6], [x + 8.8, y + 3, row - 3], 55);
  shoot(node, "acrylic-front", [x + 9, y + 3, row - 0.2], [x + 9, y + 3, row - 3], 55);
}

function templateWall(node, x, y, row) {
  const rows = [["Hello", "Cocktails", "Barber Pole", "Rocket"], ["Open (Lever)", "Closed (Lever)", "Open", "Arrow"],
    ["Shop Frame", "Beer", "Coffee", "Pizza", "Cocktail", "Heart", "Music", "Moon and Stars", "Storm Cloud"]];
  const sizes = Object.fromEntries(TEMPLATES.map(([name, across, up]) => [name, [across, up]]));
  const top = y + 1 + rows.reduce((sum, names) => sum + Math.max(...names.map((name) => sizes[name][1])) + 1, 0);
  must(node, `server fill ${x - 24} ${y} ${row} ${x + 24} ${top + 5} ${row} minecraft:deepslate_tiles; `
    + `server fill ${x - 24} ${y - 1} ${row + 1} ${x + 24} ${y - 1} ${row + 12} minecraft:smooth_stone`);
  let bottom = top;
  for (const names of rows) {
    const height = Math.max(...names.map((name) => sizes[name][1]));
    const width = names.reduce((sum, name) => sum + sizes[name][0] + 1, -1);
    bottom -= height + 1;
    let left = x - Math.floor(width / 2);
    for (const name of names) {
      flat(node, name, hold(node, name, "board"), [left, bottom + Math.floor((height - sizes[name][1]) / 2), row],
        "south");
      if (name === "Open (Lever)") {
        // Lit only while powered, as by the lever beside it: by a block behind its board, out of sight.
        must(node, `server setblock ${left} ${bottom} ${row} minecraft:redstone_block`);
      }
      left += sizes[name][0] + 1;
    }
  }
  must(node, "server clear @p");
  const middle = (y + top) / 2;
  shoot(node, "templates", [x + 0.5, middle - 0.5, row + 21.5], [x + 0.5, middle - 0.5, row], 48);
}
