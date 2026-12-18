// Tubes crossing, the earlier bent back under the later, and a sign inside a window of glass (F15).

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signOf } from "../items.mjs";
import { standing, takeDown } from "../sign.mjs";
import { BLUE, PINK, PINK_ARROW } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  crossover: { run: checkCrossover, about: "two tubes crossing, the earlier bent back under the later" },
  "crossover-three": {
    run: (node) => checkCrossover(node, CROSSED_THREE, "crossover-three"),
    about: "three tubes crossing at one place, stacked each behind the next",
  },
  glass: { run: checkGlass, about: "a sign inside a window of glass, seen at night from both sides and at noon" },
};

/** A bold blue bar crossed by a bold pink one, in an X on a board a block square: the blue drawn first. */
const CROSSED_BARS = {
  width: 1, height: 1, backing: "board",
  tubes: [
    { points: [[2, 2], [14, 14]], closed: false, color: BLUE, thickness: "bold" },
    { points: [[2, 14], [14, 2]], closed: false, color: PINK, thickness: "bold" },
  ],
};

// The crossed bars with a third, amber bar across their middle, as an asterisk's strokes cross: three tubes stacked at
// one place, the blue deepest, the pink in front of it and the amber in front of both, squeezed to fit the sign.
const CROSSED_THREE = {
  ...CROSSED_BARS,
  tubes: [...CROSSED_BARS.tubes, { points: [[2, 8], [14, 8]], closed: false, color: 0xFFB02D, thickness: "regular" }],
};

// A sign inside glass (F15): the pink arrow with no board used on the north face of a window of clear glass, from the
// north, takes the place of the block used and the one to its right, facing the player, saving its mount and the
// glass it took; screenshotted at midnight from the front, at an angle and from behind, and at noon from the front.
// Another in a window of light blue stained glass beside it keeps that glass and shows its tubes through it, tinted
// (the glass drawn after the tubes, as the game draws glass over what stands behind it). The preview, the hotbar shown
// as the game draws block outlines only with it, outlines the glass blocks whole (glass-preview); aimed at the window's
// end, the cell past it refuses, dashed (glass-preview-refused).
function checkGlass(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  const at = x + 22;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${at - 3} ${y - 1} ${row - 3} ${at + 11} ${y - 1} ${row + 6} minecraft:stone; `
    + `server fill ${at - 2} ${y} ${row + 2} ${at + 4} ${y + 2} ${row + 2} minecraft:glass; `
    + `server fill ${at + 6} ${y} ${row + 2} ${at + 10} ${y + 2} ${row + 2} minecraft:light_blue_stained_glass; `
    + `server give @p ${signOf(node, PINK_ARROW)} 2; wait 5t; select 0`);
  must(node, `option hud on; server tp @p ${at - 1.5} ${y} ${row - 0.5} 0 0; wait 5t; `
    + `face ${at - 2},${y + 1},${row + 2} at 0.5,0.5,0; wait 10t`);
  const refusedPreview = must(node, "neonart:preview");
  screenshot(node, "glass-preview-refused");
  must(node, `server tp @p ${at + 1.5} ${y} ${row - 0.5} 0 0; wait 5t; `
    + `face ${at + 1},${y + 1},${row + 2} at 0.5,0.5,0; wait 10t`);
  const preview = must(node, "neonart:preview");
  screenshot(node, "glass-preview");
  must(node, `use ${at + 1},${y + 1},${row + 2} at 0.5,0.5,0; wait 5t`);
  const cells = [`${at + 1},${y + 1},${row + 2}`, `${at},${y + 1},${row + 2}`];
  const anchor = must(node, `block ${cells[0]}`);
  const [mount] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
  const [glass] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=glass`) : [{}];
  const stood = standing(node, cells.map((cell) => ({ at: cell })));
  must(node, `server tp @p ${at + 8.5} ${y} ${row - 0.5} 0 0; wait 5t; use ${at + 8},${y + 1},${row + 2} at 0.5,0.5,0; `
    + "wait 5t");
  const stained = { cells: [`${at + 8},${y + 1},${row + 2}`, `${at + 7},${y + 1},${row + 2}`] };
  [stained.glass] = send(node, `?nbt ${stained.cells[0]} path=glass`);
  stained.stood = standing(node, stained.cells.map((cell) => ({ at: cell })));
  must(node, `server clear @p; option hud off; server tp @p ${at + 1} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-front");
  must(node, `server tp @p ${at - 1.5} ${y} ${row - 0.5} -50 12; wait 10t`);
  screenshot(node, "glass-angle");
  must(node, `server tp @p ${at + 1} ${y} ${row + 5.5} 180 8; wait 10t`);
  screenshot(node, "glass-behind");
  must(node, `server tp @p ${at + 8} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-stained");
  must(node, `server time set noon; server tp @p ${at + 1} ${y} ${row - 1.5} 0 8; wait 10t`);
  screenshot(node, "glass-noon");
  send(node, "?server time set midnight");
  takeDown(node, [[[at - 3, y - 1, row - 3], [at + 11, y + 2, row + 6]]]);
  const right = preview.shown && preview.mount === "glass" && !preview.refusing && anchor.props?.facing === "north"
    && mount.value === "glass" && stood === 2 && stained.stood === 2 && refusedPreview.refusing === "1,0"
    && stained.glass?.value === "minecraft:light_blue_stained_glass,minecraft:light_blue_stained_glass";
  expect(right, "a sign used on a window of glass takes the place of the glass, facing the player, saving the glass",
    `preview: ${preview.shown ? preview.mount : "none"}, refusing "${preview.refusing ?? ""}", at the window's end `
    + `"${refusedPreview.refusing ?? ""}"; anchor `
    + `${anchor.id === SIGN ? `facing ${anchor.props?.facing}, mount ${mount.value}, glass ${glass.value}` : anchor.id}`
    + `; ${stood} of 2 cells; in stained glass ${stained.stood} of 2 cells, glass ${stained.glass?.value}`);
}

// Tubes crossing (a crossover), at midnight: a block-square sign of a bold blue bar crossed by a bold pink one, laid
// flat on the ground, the blue, drawn first, bending back under the pink where they cross and the pink rising over it,
// as a board leaves a bold tube too little room behind. Screenshotted low from the side, from a pit beside it, where
// the bend shows, and from above, where the gap round the pink does; the sign lies whole. Or another design so laid,
// its screenshots named for it.
function checkCrossover(node, design = CROSSED_BARS, name = "crossover") {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  const at = x + 14;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${at - 2} ${y - 2} ${row - 2} ${at + 3} ${y - 1} ${row + 3} minecraft:stone; `
    + `server setblock ${at + 2} ${y - 1} ${row + 1} minecraft:air; `
    + `server give @p ${signOf(node, design)} 1; wait 5t; select 0`);
  must(node, `server tp @p ${at + 0.5} ${y} ${row + 0.9}; wait 5t; face ${at},${y - 1},${row + 1} at 0.5,1,0.5; `
    + "wait 10t");
  must(node, `use ${at},${y - 1},${row + 1} at 0.5,1,0.5; wait 5t`);
  const laid = must(node, `block ${at},${y},${row + 1}`);
  must(node, `server clear @p; option hud off; server tp @p ${at + 2.5} ${y - 1} ${row + 1.5} 90 18; wait 10t`);
  screenshot(node, `${name}-side`);
  must(node, `server tp @p ${at + 0.5} ${y} ${row - 0.3} 0 62; wait 10t`);
  screenshot(node, `${name}-above`);
  takeDown(node, [[[at - 2, y - 2, row - 2], [at + 3, y, row + 3]]]);
  const lies = laid.props?.plane ? `lies on the ${laid.props.plane}` : "is not there";
  expect(laid.props?.plane === "floor", `a sign of ${design.tubes.length} tubes crossing lies whole, each earlier one `
    + "bent back under the later", `the sign ${lies}`);
}
