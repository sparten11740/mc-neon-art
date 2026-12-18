// A blank sign sneak-used on a hung sign copies its design.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, itemsIn } from "../items.mjs";
import { hangSquare, now, placed, said, takeDown } from "../sign.mjs";
import { PINK_HEART } from "../designs.mjs";
import { designer, held } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-copy": { run: checkSignCopy, about: "a blank sign sneak-used on a hung sign copies its design" },
};

// Copying a hung sign (F12), at midnight on a white wall: a blank Neon Sign used while sneaking by a survival player on
// a cell of a hung pink heart copies nothing while they carry none of its bill (F20), saying what is missing; given it,
// the sign takes the design, saying so over the hotbar, the bill taken, and the designer stays shut; the copy then
// hangs beside it, carrying the same design. Screenshotted with both hung, then taken down, as the wall stands in the
// billboard's sight of its rows street.
function checkSignCopy(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 200;
  must(node, `server fill ${x - 5} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_HEART, x - 3, y + 1, row);
  send(node, "?server clear @p");
  // A survival player's reach is shorter than a creative one's: each use from just in front of its sign.
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; wait 5t; select 0; `
    + `server tp @p ${x - 2} ${y} ${row + 3.5} 180 0; wait 10t`);
  const unpaidSince = now(node);
  must(node, `use ${x - 3},${y + 2},${row + 1} sneak; wait 10t`);
  const missing = said(node, unpaidSince, "Missing*");
  const unpaid = held(node);
  // The heart's bill: three copper ingots, four black concrete, its glass and a magenta dye; 64 of each given.
  const bill = ["copper_ingot", "black_concrete", "glass_pane", "magenta_dye"].map((item) => `minecraft:${item}`);
  must(node, `${bill.map((item) => `server item replace entity @p container.${9 + bill.indexOf(item)} with ${item} 64`)
    .join("; ")}; wait 5t`);
  const since = now(node);
  must(node, `use ${x - 3},${y + 2},${row + 1} sneak; wait 10t`);
  const told = said(node, since, "*copied*").length;
  const shut = designer(node).open !== true;
  const copy = held(node);
  const left = bill.map((item) => itemsIn(node, "container.*", item));
  must(node, `server tp @p ${x + 3} ${y} ${row + 3.5} 180 0; wait 10t; use ${x + 2},${y + 1},${row}; wait 10t; `
    + `camera at ${x + 0.5},${y + 2},${row + 7} `
    + `look ${x + 0.5},${y + 2},${row + 1}; wait 20t`);
  screenshot(node, "sign-copy");
  must(node, "camera reset; server gamemode creative @p");
  const original = placed(node, [x - 3, y + 1, row + 1]);
  const hung = placed(node, [x + 2, y + 1, row + 1]);
  takeDown(node, [[[x - 5, y, row + 1], [x + 5, y + 4, row + 1]], [[x - 5, y, row], [x + 5, y + 4, row]]]);
  const same = (a, b) => a.sign === true && a.size === b.size && a.colors === b.colors && a.points === b.points;
  expect(missing.length === 1 && !(unpaid.tubes > 0), "a blank sign sneak-used on a hung sign by a survival player "
    + "carrying none of its bill copies nothing, saying what is missing",
  `${missing.map((line) => `"${line.text}"`).join(", ") || "nothing said"}; the sign in hand carries `
      + `${unpaid.tubes ?? 0} tubes`);
  expect(left[0] === 61 && left[1] === 60 && left[2] < 64 && left[3] === 63,
    "the copy takes the heart's bill: three copper ingots, four black concrete, its glass and a magenta dye",
    `left of 64: ${left.join(", ")} copper, concrete, panes and dye`);
  expect(told === 1 && shut && copy.size === original.size && copy.colors === original.colors && same(hung, original),
    "a blank sign sneak-used on a hung sign copies its design, which then hangs as the same",
    `${told} message(s) of copying, the designer ${shut ? "shut" : "open"}; the sign in hand ${copy.size} in `
      + `${copy.colors}; hung ${hung.size} in ${hung.colors} with ${hung.points} points, against ${original.size} in `
      + `${original.colors} with ${original.points}`);
}
