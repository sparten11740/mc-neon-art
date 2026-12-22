// A sign's backings (F28): a board, clear acrylic and none, each on a wall and on every free mount.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signOf } from "../items.mjs";
import { standBefore, standing, takeDown } from "../sign.mjs";
import { PINK_ARROW } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  backings: { run: checkBackings,
    about: "the arrow on a board, clear acrylic and none, on a wall and every free mount, shot front and back" },
};

// The backings, as designs save them, and the rows they are played on, a block apart from those of other plays.
const BACKINGS = ["board", "acrylic", "none"];
const FIRST_ROW = 400;
const ROW_STEP = 16;

/**
 * The arrow in the first hotbar slot used by a creative player standing at a place on a point of a block, so the look
 * runs from their eyes to that point; the anchor's facing, the mount it saved, and how many of its two cells stand.
 */
function used(node, [px, py, pz], [bx, by, bz], at, cells) {
  must(node, `select 0; server tp @p ${px} ${py} ${pz}; wait 5t; use ${bx},${by},${bz} at ${at}; wait 5t`);
  const anchor = must(node, `block ${cells[0]}`);
  // A sign on a wall saves no mount, so reading one fails.
  const [saved] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
  return { facing: anchor.props?.facing, mount: saved.value ?? "wall",
    standing: standing(node, cells.map((cell) => ({ at: cell }))) };
}

// One backing's row (docs/backlog/28-acrylic-and-wire-frame.md), at midnight, every sign facing south: the arrow on a
// wall of stone straight on, on a bracket at a glancing look along another wall, on chains under a bar of stone, on a
// post on a fence and on a base on a stone block. Shot from in front and from behind, the wall's back hiding its sign,
// and from close in front of the free ones, where the metal meets the tubes; then taken down. What each saved.
function backingRow(node, backing, [x, y, row]) {
  standBefore(node, x, y, row);
  send(node, "?server clear @p");
  must(node, `server fill ${x - 4} ${y} ${row - 1} ${x - 4} ${y + 3} ${row + 1} minecraft:stone; `
    + `server fill ${x + 1} ${y + 3} ${row} ${x + 3} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:oak_fence; `
    + `server setblock ${x + 10} ${y} ${row} minecraft:stone; `
    + `server fill ${x + 13} ${y} ${row - 1} ${x + 16} ${y + 2} ${row - 1} minecraft:stone; `
    + `server give @p ${signOf(node, { ...PINK_ARROW, backing })} 5; wait 5t`);
  const along = (cx, cy) => [`${cx},${cy},${row}`, `${cx + 1},${cy},${row}`];
  const held = {
    wall: used(node, [x + 14.5, y, row + 2.5], [x + 14, y + 1, row - 1], "0.5,0.5,0.99", along(x + 14, y + 1)),
    bracket: used(node, [x - 2.7, y, row + 4.5], [x - 4, y + 1, row], "0.99,0.5,0.5", along(x - 3, y + 1)),
    hanging: used(node, [x + 2.5, y, row + 3.5], [x + 2, y + 3, row], "0.5,0,0.5", along(x + 2, y + 2)),
    post: used(node, [x + 6.5, y, row + 3.5], [x + 6, y, row], "0.5,1,0.5", along(x + 6, y + 1)),
    base: used(node, [x + 10.5, y, row + 3.5], [x + 10, y, row], "0.5,1,0.5", along(x + 10, y + 1)),
  };
  must(node, `server tp @p ${x + 6.5} ${y} ${row + 14.5} 180 0; option hud off; `
    + `camera at ${x + 6.5},${y + 2.5},${row + 10} look ${x + 6.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, `backing-${backing}-front`);
  must(node, `camera at ${x + 4.5},${y + 2.5},${row - 9} look ${x + 4.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, `backing-${backing}-back`);
  for (const [name, cx, cy] of [["hanging", x + 3, y + 2.5], ["post", x + 7, y + 1.5], ["base", x + 11, y + 1.2]]) {
    must(node, `camera at ${cx + 0.8},${cy + 0.3},${row + 2.2} look ${cx},${cy},${row + 0.5}; wait 20t`);
    screenshot(node, `backing-${backing}-${name}-close`);
  }
  must(node, "camera reset; option hud on");
  takeDown(node, [[[x - 5, y, row - 2], [x + 17, y + 4, row + 2]]]);
  return held;
}

// Each backing's row (backingRow), every sign standing whole, facing south, holding the mount it was used as.
function checkBackings(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server time set midnight");
  must(node, "server gamemode creative @p; server weather clear");
  const rows = Object.fromEntries(BACKINGS.map((backing, i) =>
    [backing, backingRow(node, backing, [x, y, z - FIRST_ROW - ROW_STEP * i])]));
  const wanted = { wall: "wall", bracket: "bracket_left", hanging: "hanging", post: "post", base: "base" };
  const wrong = Object.entries(rows).flatMap(([backing, held]) => Object.entries(held)
    .filter(([name, { facing, mount, standing: stood }]) => facing !== "south" || mount !== wanted[name] || stood !== 2)
    .map(([name, { facing, mount, standing: stood }]) => `${backing} ${name}: ${stood} of 2 facing ${facing} as `
      + `${mount}`));
  expect(wrong.length === 0, "the arrow stands whole on a board, on clear acrylic and on none, on a wall and on a "
    + "bracket, chains, a post and a base, facing the player", wrong.join("; ") || "all 15 stand as used");
}
