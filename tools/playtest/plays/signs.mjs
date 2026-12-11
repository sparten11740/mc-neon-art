// Hanging a sign: a framed star hung whole and lit, heard by a sculk sensor, refused saying why, and taken down.

import { must, send, USE_DELAY } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { itemsIn, now, said, SIGN, signOf, standing } from "../sign.mjs";
import { faceWallWithFramedStar, FRAMED_STAR, hangFramedStar, useFramedStar } from "../framed-star.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-hangs": { run: checkSignHangs, about: "a survival player hangs a framed star, whole and lit" },
  "sign-heard": { run: checkSignHeard, about: "a sculk sensor hears a sign hung" },
  "sign-refused": { run: checkSignRefused, about: "a sign without a wall or room is refused, saying why" },
  "sign-taken-down": { run: checkSignTakenDown, about: "breaking a sign's block takes it down, dropping one" },
};

// A survival player hangs a framed star on a wall from its item: its six blocks stand facing them, running to their
// right and up from the lower left, which holds the design, every block lit and giving light 10, and the sign is used
// up. Until F04 draws the tubes there is nothing to see, so nothing is screenshotted.
function checkSignHangs(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const cells = hangFramedStar(node, x, y, z - 8, "survival");
  const blocks = cells.map(({ at }) => must(node, `block ${at} light`));
  const wrong = cells.filter(({ col, row }, i) => blocks[i].id !== SIGN || blocks[i].props.facing !== "south"
    || blocks[i].props.col !== col || blocks[i].props.row !== row || blocks[i].props.lit !== "true"
    || blocks[i].block_light !== 10);
  const design = must(node, `nbt ${cells[0].at} path=design`).value ?? {};
  const left = itemsIn(node, "entity @p", "container.*", SIGN);
  expect(wrong.length === 0 && design.width === 3 && design.height === 2 && design.tubes?.length === 2 && left === 0,
    "a framed star hung by a survival player stands whole, lit, its anchor holding the design, the sign used up",
    `${6 - wrong.length} of 6 blocks right${wrong.length ? ` (${wrong.map(({ at }) => at).join(" ")} not)` : ""}, `
      + `the anchor's design ${design.width}x${design.height} of ${design.tubes?.length} tubes, ${left} signs left`);
}

// A sculk sensor two blocks from a survival player, quiet, hears the sign they hang as it would a block placed: it goes
// active, as hanging a sign tells the game a block was placed at its anchor.
function checkSignHeard(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 40;
  const sensor = `${x + 2},${y},${row + 3}`;
  faceWallWithFramedStar(node, x, y, row, "survival");
  must(node, `server setblock ${sensor.replaceAll(",", " ")} minecraft:sculk_sensor; wait 60t`);
  const before = must(node, `block ${sensor}`).props.sculk_sensor_phase;
  useFramedStar(node, x, y, row);
  const after = must(node, `block ${sensor}`).props.sculk_sensor_phase;
  expect(before === "inactive" && after === "active", "a sculk sensor hears a sign hung beside it",
    `the sensor ${before} before, ${after} after`);
}

// A sign hung on chains under a lone block, which holds neither of its top corners, and one on a wall where a block
// stands in the way of one of its cells, are refused with the reason over the hotbar, and the sign stays in hand;
// nothing of it is placed. Screenshotted with the second reason showing.
function checkSignRefused(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 16;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 1} ${y + 2} ${row + 1} minecraft:glass; server setblock ${x} ${y + 3} ${row + 2} `
    + `minecraft:stone; server give @p ${signOf(FRAMED_STAR)} 1; wait 5t; select 0; `
    + `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t`);
  const underBlock = now(node);
  send(node, `use ${x},${y + 3},${row + 2} at 0.5,0,0.5`);
  const corners = said(node, underBlock, "*corners*").length;
  must(node, `server setblock ${x} ${y + 3} ${row + 2} minecraft:air`);
  const inTheWay = now(node);
  send(node, `wait ${USE_DELAY}; use ${x},${y + 1},${row}; option hud on`);
  screenshot(node, "sign-refused");
  must(node, "option hud off");
  const room = said(node, inTheWay, "*room*").length;
  const covered = [0, 1].flatMap((up) => [-1, 0, 1].flatMap((across) => [`${x + across},${y + 1 + up},${row + 1}`,
    `${x + across},${y + 1 + up},${row + 2}`]));
  const placed = standing(node, covered.map((at) => ({ at })));
  const inHand = itemsIn(node, "entity @p", "weapon.mainhand", signOf(FRAMED_STAR));
  expect(corners > 0 && room > 0 && placed === 0 && inHand === 1,
    "a sign hung where its corners have nothing over them, or with a block in its way, is refused, saying why, and "
      + "stays in hand",
    `"top corners" said ${corners} times, "no room" ${room}, ${placed} blocks placed, ${inHand} in hand`);
}

// A survival player breaking the top right block of a framed star takes the whole sign down, and it drops one Neon
// Sign by the wall, carrying the design. Screenshotted from beside the drop, the player gone.
function checkSignTakenDown(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 24;
  const cells = hangFramedStar(node, x, y, row, "survival");
  must(node, `mine ${cells[5].at}; server tp @p ${x + 8.5} ${y} ${row + 6.5} 180 0; wait 20t`);
  const left = standing(node, cells);
  const near = `@e[type=minecraft:item,x=${x},y=${y},z=${row + 1},distance=..4]`;
  const [carrying, signs] = [signOf(FRAMED_STAR), SIGN]
    .map((item) => itemsIn(node, `entity ${near}`, "contents", item));
  const drop = (must(node, "find minecraft:item 24").rows ?? []).find((row) => row.item === SIGN)?.at_abs;
  if (drop) {
    must(node, `camera at ${drop[0] + 1.5},${y + 1.1},${row + 3.6} look ${drop.join(",")}; wait 20t`);
    screenshot(node, "sign-taken-down");
    must(node, "camera reset");
  }
  expect(left === 0 && signs === 1 && carrying === 1,
    "a survival player breaking one block of a sign takes it all down, dropping one sign carrying the design",
    `${left} blocks left, ${signs} signs dropped, ${carrying} carrying the design`);
}
