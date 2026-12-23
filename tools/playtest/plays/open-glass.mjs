// What the game draws after its signs, behind a sign with nothing solid behind it: none of it over the tubes (F28).

import { join } from "node:path";
import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { SIGN, signOf } from "../items.mjs";
import { standBefore } from "../sign.mjs";
import { PINK_ARROW } from "../designs.mjs";
import { SHOTS, screenshot } from "../shots.mjs";
import { readPng } from "../png.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "open-glass": { run: checkOpenGlass,
    about: "hanging signs with no board before black stained glass, their tubes as bright as before solid black" },
};

// The player is in every world a camera looks at: unseen while the shots are taken.
const UNSEEN = "server effect give @p minecraft:invisibility infinite 0 true";
// How long an option that reloads the game's resources may take to answer, in seconds.
const OPTION_SECONDS = 60;
// How far north of where every play starts it is built, clear of the others' sight.
const ROW = 1200;
// How red a pixel of a lit pink tube is at least, of 255, past what its glow on an acrylic panel is, which darkens
// before stained glass as it should; and how far the pixels so lit may fall short before stained glass. A build that
// lets the glass show over the tubes loses half.
const PLAIN = { lit: 225, short: 0.02 };
// The same from 26.3 with Improved Transparency on, where the game weighs the see-through layers together, so the
// tubes' rims darken before stained glass and only their middles stay as red (docs/backlog/04-tubes-in-the-world.md):
// counted with the panel's glow, which so darkens less.
const WEIGHED = { lit: 170, short: 0.2 };

// A pink arrow hanging with no backing and on acrylic, at midnight, before a wall of black concrete and then of black
// stained glass, which the game draws after its signs, as it draws clouds and water: as much of the tubes lit. Again
// with Improved Transparency on, where the game has it, which draws all that is see-through another way.
function checkOpenGlass(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, "server time set midnight; server weather clear");
  send(node, `?${UNSEEN}`);
  hangBeforeWalls(node, [x, y, z - ROW], "", PLAIN);
  const [was] = send(node, "?option improvedTransparency");
  const [preset] = send(node, "?option graphicsPreset");
  if (was.ok) {
    try {
      must(node, "option improvedTransparency on", OPTION_SECONDS);
      hangBeforeWalls(node, [x, y, z - ROW - 60], "-transparency", weighsLayers(node) ? WEIGHED : PLAIN);
    } finally {
      send(node, `?option improvedTransparency ${was.value}`, OPTION_SECONDS);
      send(node, `?option graphicsPreset ${preset.value}`, OPTION_SECONDS);
    }
  }
  must(node, "camera reset; server effect clear @p");
}

// Whether a node's game weighs see-through layers together with Improved Transparency on: from 26.3.
function weighsLayers(node) {
  const [year, drop] = node.split("-")[0].split(".").map(Number);
  return year > 26 || (year === 26 && drop >= 3);
}

// The sign on each backing, hung and shot before each wall, the shots' names ended so.
function hangBeforeWalls(node, [x, y, z], ended, { lit: red, short }) {
  for (const [i, backing] of ["none", "acrylic"].entries()) {
    const row = z - 20 * i;
    standBefore(node, x, y, row);
    must(node, `server fill ${x - 4} ${y + 5} ${row} ${x + 4} ${y + 5} ${row} minecraft:black_concrete; `
      + `server item replace entity @p weapon.mainhand with ${signOf(node, { ...PINK_ARROW, backing })}`);
    must(node, `server tp @p ${x + 0.5} ${y + 2} ${row + 3.5}; wait 5t; `
      + `use ${x},${y + 5},${row} at 0.5,0,0.5; wait 5t`);
    const { id } = must(node, `block ${x},${y + 4},${row}`);
    const lit = ["concrete", "stained_glass"].map((wall) =>
      litBefore(node, `open-glass-${backing}-${wall}${ended}`, wall, [x, y, row], red));
    expect(id === SIGN && lit[0] > 0 && lit[1] >= lit[0] * (1 - short),
      `a hanging sign on ${backing === "none" ? "no backing" : backing} shows none of the stained glass behind it `
      + `over its tubes${ended && ", with Improved Transparency on"}`,
      `${lit[1]} lit pixels before stained glass, ${lit[0]} before concrete`);
  }
}

// The pixels of a sign's tubes at least so red, seen from below before a wall of a kind of black block behind it.
function litBefore(node, name, wall, [x, y, row], red) {
  must(node, `server fill ${x - 8} ${y} ${row - 3} ${x + 8} ${y + 12} ${row - 3} minecraft:black_${wall}; `
    + `camera at ${x + 1.6},${y + 3},${row + 2.6} look ${x + 0.5},${y + 4.3},${row + 0.5} fov=60; wait 60t`);
  screenshot(node, name);
  const { width, height, rgb } = readPng(join(SHOTS, node, `${name}.png`));
  let lit = 0;
  for (let i = 0; i < width * height; i++) {
    lit += rgb(i % width, Math.floor(i / width)) >> 16 > red ? 1 : 0;
  }
  return lit;
}
