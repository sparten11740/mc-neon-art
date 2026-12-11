// With Luminel, a sign of many lights lights as one light to each cell.

import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSquare } from "../sign.mjs";
import { PINK_EIGHT, PINK_TWO } from "../designs.mjs";
import { leans, LIT_LEANS } from "../light.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-shared": { run: checkSignShared, needs: "luminel",
    about: "with Luminel, a sign of many lights lights as one light to each cell" },
};

// With Luminel, a sign of eight lights, four to each of its two cells, lights a white alcove as a sign of one light to
// each cell does, its lights sharing each cell's game light by length where the other's stands in for it whole: the
// wall beside it, the floor in front, and the floor behind a fin of wall round a corner from the signs each within
// a sixth (or 12 luma) of the other's; and, told in numbers, the wall just under the sign, which the eight's nearest
// tubes light most. Each alcove 24 blocks from the other, past the signs' reach, at midnight, screenshotted.
function checkSignShared(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 100;
  must(node, "server time set midnight; server weather clear");
  const eight = alcove(node, PINK_EIGHT, x - 12, y, row, "sign-shared-eight");
  const two = alcove(node, PINK_TWO, x + 12, y, row, "sign-shared-two");
  must(node, "camera reset; server time set noon");
  const near = (probe) => Math.abs(eight[probe].luma - two[probe].luma) <= Math.max(12, two[probe].luma / 6);
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  const told = (probe) => `${probe} ${rgb(eight[probe])} against ${rgb(two[probe])}`;
  expect(["wall", "floor", "corner"].every(near) && leans(two.floor, "r") >= LIT_LEANS,
    "with Luminel, a sign of eight lights sharing its cells' light lights an alcove as one light to each cell does",
    ["wall", "floor", "corner", "under"].map(told).join(", "));
}

/**
 * A white alcove round the wall block at x y row, with a fin of wall a block deep a block east of a design two blocks
 * across hung on it, seen from the south-east: the colors of the wall beside the sign, the floor in front of it, the
 * floor behind the fin, round a corner from it, and the wall just under the sign's west cell; screenshotted.
 */
function alcove(node, design, x, y, row, name) {
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 6} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 4} ${y - 1} ${row + 1} ${x + 6} ${y - 1} ${row + 7} minecraft:white_concrete`);
  hangSquare(node, design, x, y + 1, row);
  must(node, `server fill ${x + 3} ${y} ${row + 1} ${x + 3} ${y + 3} ${row + 1} minecraft:white_concrete; `
    + `server tp @p ${x + 1.5} ${y} ${row + 12.5} 180 0; `
    + `camera at ${x + 6},${y + 2.5},${row + 7} look ${x + 2},${y + 1},${row + 1}; wait 60t`);
  screenshot(node, name);
  return must(node, `pixels wall=@${x - 1.5},${y + 1.5},${row + 1.02} floor=@${x + 1},${y + 0.02},${row + 2.5} `
    + `corner=@${x + 4.5},${y + 0.02},${row + 1.5} under=@${x + 0.5},${y + 0.8},${row + 1.02} r=0.15`);
}
