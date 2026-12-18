// A sign's mounts (F15): a bracket, chains, a post and a base; the held sign's preview; lying flat; and solid.

import { must, send, USE_DELAY } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signOf, signsIn } from "../items.mjs";
import { now, said, standBefore, standing, takeDown } from "../sign.mjs";
import { PINK_ARROW, PINK_ARROW_BOARD } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  mounts: { run: checkMounts, about: "a sign on a bracket, chains, a post and a base by the look, held by each" },
  preview: { run: checkPreview, about: "a held sign's outline shows where it would go, its mount and its misfits" },
  flat: { run: checkFlat, about: "a sign lies flat on a floor and under a ceiling as looked at steeply" },
  solid: { run: checkSolid, about: "a sign on a base stops a player walking into it; refused over a pig" },
};

/**
 * The pink arrow in a hotbar slot used by a creative player standing at a place on a point of a block (each from 0 to
 * 1, as Blockpilot aims), so the look runs from their eyes to that point; the anchor's facing and the mount it saved,
 * and how many of its two cells stand at the places given.
 */
function mountedArrow(node, slot, [px, py, pz], [bx, by, bz], at, cells) {
  must(node, `select ${slot}; server tp @p ${px} ${py} ${pz}; wait 5t; use ${bx},${by},${bz} at ${at}; wait 5t`);
  const anchor = must(node, `block ${cells[0]}`);
  // A sign on a wall saves no mount, so reading one fails.
  const [saved] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
  return { facing: anchor.props?.facing, mount: saved.value ?? null,
    standing: standing(node, cells.map((cell) => ({ at: cell }))) };
}

// Mounts picked by where a sign is used and the look (F15), at midnight, every sign facing south, an arrow on a board
// on the bracket and the chains and one with no board on the post and the base:
// - used on the east face of a wall running north from beside it, at a glancing look from the south, it stands out on
//   a bracket, its left column against the wall;
// - used under a bar of stone three blocks long, it hangs on chains from both its top corners;
// - used on top of a fence it stands on a post, and on a stone block on a base.
// Each anchor saves its mount. Screenshotted from in front and from behind, where the arrows on boards point the
// viewer's way too, and those with none the other way. Then each one's support taken away takes the sign down with
// it: the wall beside the bracket, the bar over the chains, the fence under the post and the block under the base.
function checkMounts(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 120;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 4} ${y} ${row - 1} ${x - 4} ${y + 3} ${row + 1} minecraft:stone; `
    + `server fill ${x + 1} ${y + 3} ${row} ${x + 3} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:oak_fence; `
    + `server setblock ${x + 10} ${y} ${row} minecraft:stone; `
    + `server give @p ${signOf(node, PINK_ARROW_BOARD)} 4; server give @p ${signOf(node, PINK_ARROW)} 4; wait 5t`);
  const along = (cx, cy) => [`${cx},${cy},${row}`, `${cx + 1},${cy},${row}`];
  const held = {
    bracket: mountedArrow(node, 0, [x - 2.7, y, row + 4.5], [x - 4, y + 1, row], "0.99,0.5,0.5", along(x - 3, y + 1)),
    hanging: mountedArrow(node, 0, [x + 2.5, y, row + 3.5], [x + 2, y + 3, row], "0.5,0,0.5", along(x + 2, y + 2)),
    post: mountedArrow(node, 1, [x + 6.5, y, row + 3.5], [x + 6, y, row], "0.5,1,0.5", along(x + 6, y + 1)),
    base: mountedArrow(node, 1, [x + 10.5, y, row + 3.5], [x + 10, y, row], "0.5,1,0.5", along(x + 10, y + 1)),
  };
  must(node, `server tp @p ${x + 4.5} ${y} ${row + 12.5} 180 0; option hud off; `
    + `camera at ${x + 4.5},${y + 2.5},${row + 8} look ${x + 4.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, "mounts-front");
  must(node, `camera at ${x + 4.5},${y + 2.5},${row - 8} look ${x + 4.5},${y + 1.5},${row}; wait 40t`);
  screenshot(node, "mounts-back");
  must(node, "camera reset");
  must(node, `server setblock ${x - 4} ${y + 1} ${row} minecraft:air; `
    + `server fill ${x + 1} ${y + 3} ${row} ${x + 3} ${y + 3} ${row} minecraft:air; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:air; server setblock ${x + 10} ${y} ${row} minecraft:air; `
    + "wait 5t");
  const cellsOf = (cells) => cells.map((at) => ({ at }));
  const left = {
    bracket: standing(node, cellsOf(along(x - 3, y + 1))), hanging: standing(node, cellsOf(along(x + 2, y + 2))),
    post: standing(node, cellsOf(along(x + 6, y + 1))), base: standing(node, cellsOf(along(x + 10, y + 1))),
  };
  takeDown(node, [[[x - 5, y, row - 2], [x + 12, y + 4, row + 2]]]);
  const right = Object.entries(held).every(([name, { facing, mount, standing: stood }]) => facing === "south"
    && mount === (name === "bracket" ? "bracket_left" : name) && stood === 2 && left[name] === 0);
  const told = Object.entries(held).map(([name, { facing, mount, standing: stood }]) =>
    `${name}: ${stood} of 2 facing ${facing} as ${mount}, ${left[name]} left without its support`).join("; ");
  expect(right, "a sign stands out on a bracket, hangs on chains and stands on a post and a base as it is used, "
    + "facing the player, and falls with its support", told);
}

// Signs as solid as they show, at midnight, the arrow with no board: used on the ground two blocks before the
// player, it stands on a base, facing them, its slab 3/16 of a block either side of its blocks' middle. Walked into
// from in front and from behind, the player sticks against that slab, their middle 0.3 off it, never passing;
// screenshotted from the side, against its front. Then, a pig standing where the second cell of another would go, that
// sign is refused, saying someone stands in the way, and stays in hand: used in survival, where a sign hung takes one
// from the stack, as one in creative never does.
function checkSolid(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 240;
  const [half, body] = [3 / 16, 0.3];
  standBefore(node, x, y, row);
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 2} ${y - 1} ${row - 4} ${x + 7} ${y - 1} ${row + 4} minecraft:stone; `
    + `server give @p ${signOf(node, PINK_ARROW)} 2; wait 5t`);
  const based = mountedArrow(node, 0, [x + 0.5, y, row + 3.5], [x, y - 1, row], "0.5,1,0.5",
    [`${x},${y},${row}`, `${x + 1},${y},${row}`]);
  const walked = (from, yaw) => {
    must(node, `server tp @p ${x + 0.5} ${y} ${from} ${yaw} 0; wait 5t`);
    const [reply] = send(node, "move forward 5");
    return { stuck: reply.err === "stuck", at: must(node, "status").pos[2] };
  };
  const behind = walked(row - 2.5, 0);
  const front = walked(row + 3.5, 180);
  must(node, `option hud off; camera at ${x - 3},${y + 1.6},${row + 1.5} look ${x + 0.5},${y + 0.8},${row + 0.8}; `
    + "wait 40t");
  screenshot(node, "solid-side");
  must(node, "camera reset; option hud on");
  must(node, `server summon minecraft:pig ${x + 5.5} ${y} ${row + 0.5} {NoAI:1b}; server gamemode survival @p; `
    + `server tp @p ${x + 4.5} ${y} ${row + 3.5} 180 0; wait 5t`);
  const held = signsIn(node, "weapon.mainhand", PINK_ARROW);
  const since = now(node);
  send(node, `wait ${USE_DELAY}; use ${x + 4},${y - 1},${row} at 0.5,1,0.5`);
  const refused = said(node, since, "*standing*where*").length;
  const placed = standing(node, [`${x + 4},${y},${row}`, `${x + 5},${y},${row}`].map((at) => ({ at })));
  const inHand = signsIn(node, "weapon.mainhand", PINK_ARROW);
  send(node, "?server gamemode creative @p");
  send(node, `?server kill @e[type=minecraft:pig,x=${x + 5},y=${y},z=${row},dx=1,dy=1,dz=1]`);
  takeDown(node, [[[x - 2, y, row - 4], [x + 7, y + 2, row + 4]]]);
  const near = (at, want) => Math.abs(at - want) < 0.01;
  const frontAt = row + 0.5 + half + body;
  const backAt = row + 0.5 - half - body;
  expect(based.mount === "base" && based.standing === 2 && front.stuck && near(front.at, frontAt) && behind.stuck
    && near(behind.at, backAt) && refused > 0 && placed === 0 && held > 0 && inHand === held,
  "a sign on a base stops a player walking into it from either side, and is refused where a pig stands in its way",
  `${based.standing} of 2 standing as ${based.mount}; from in front ${front.stuck ? "stuck" : "not stuck"} at `
    + `z ${front.at.toFixed(4)} (slab ${frontAt.toFixed(4)}), from behind ${behind.stuck ? "stuck" : "not stuck"} at `
    + `z ${behind.at.toFixed(4)} (slab ${backAt.toFixed(4)}); "standing where" said ${refused} times, ${placed} `
    + `blocks placed, ${inHand} in hand of ${held} before`);
}

// Signs lying flat (F15), at midnight, the arrow on a board: used on the top of the ground a step before the player,
// looked at steeply down, it lies on the floor; used on the underside of a ceiling over them, looked at steeply up, it
// lies under it. Each faces back north toward them, its cells running west, the anchor lying on its plane and saving
// no mount. Screenshotted from where a reader stands south of it, looking down and up: the arrow reads pointing right
// in both, the way it does on a wall, as a mirrored sign would point left. The preview, aimed at the ground as
// steeply, shows a floor sign. Then the ground under one cell and the ceiling over one take each down.
function checkFlat(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 208;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 3} ${y - 1} ${row - 2} ${x + 8} ${y - 1} ${row + 3} minecraft:stone; `
    + `server fill ${x + 4} ${y + 3} ${row} ${x + 6} ${y + 3} ${row + 2} minecraft:stone; `
    + `server give @p ${signOf(node, PINK_ARROW_BOARD)} 4; wait 5t; select 0`);
  const lying = (cells) => {
    const anchor = must(node, `block ${cells[0]}`);
    return { facing: anchor.props?.facing, plane: anchor.props?.plane, standing: standing(node,
      cells.map((at) => ({ at }))) };
  };
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 0.9}; wait 5t; face ${x},${y - 1},${row + 1} at 0.5,1,0.5; `
    + "wait 10t");
  const preview = must(node, "neonart:preview");
  const floorCells = [`${x},${y},${row + 1}`, `${x - 1},${y},${row + 1}`];
  must(node, `use ${x},${y - 1},${row + 1} at 0.5,1,0.5; wait 5t`);
  const floor = lying(floorCells);
  const ceilingCells = [`${x + 5},${y + 2},${row + 1}`, `${x + 4},${y + 2},${row + 1}`];
  must(node, `server tp @p ${x + 5.5} ${y} ${row + 0.9}; wait 5t; use ${x + 5},${y + 3},${row + 1} at 0.5,0,0.5; `
    + "wait 5t");
  const ceiling = lying(ceilingCells);
  must(node, `server clear @p; option hud off; server tp @p ${x + 0.5} ${y} ${row - 1.5} 0 50; wait 10t`);
  screenshot(node, "flat-floor");
  must(node, `server tp @p ${x + 5.5} ${y} ${row - 1.5} 0 -45; wait 10t`);
  screenshot(node, "flat-ceiling");
  must(node, `server setblock ${x - 1} ${y - 1} ${row + 1} minecraft:air; `
    + `server setblock ${x + 4} ${y + 3} ${row + 1} minecraft:air; wait 5t`);
  const left = { floor: lying(floorCells).standing, ceiling: lying(ceilingCells).standing };
  takeDown(node, [[[x - 3, y - 1, row - 2], [x + 8, y + 3, row + 3]]]);
  const right = preview.shown && preview.mount === "wall" && preview.plane === "floor" && preview.facing === "north"
    && floor.facing === "north" && floor.plane === "floor" && floor.standing === 2
    && ceiling.facing === "north" && ceiling.plane === "ceiling" && ceiling.standing === 2
    && left.floor === 0 && left.ceiling === 0;
  expect(right, "a sign lies flat on a floor and under a ceiling as looked at steeply, facing the player, and falls "
    + "with what it lies on", `preview: ${preview.shown ? `${preview.mount} ${preview.plane} facing ${preview.facing}`
    : "none"}; floor: ${floor.plane} facing ${floor.facing}, ${floor.standing} of 2 cells, ${left.floor} left; `
    + `ceiling: ${ceiling.plane} facing ${ceiling.facing}, ${ceiling.standing} of 2 cells, ${left.ceiling} left`);
}

// The preview of where a held sign would go (F15), in place of the block's outline, at midnight, the arrow on a board
// in hand: aimed at a wall's face straight on, a wall sign that fits, facing the player; along the wall, a bracket;
// under a lone block, chains, the cell under nothing refusing; on a fence's top, a post. Every frame aimed draws it
// (neonart:preview); holding no sign, there is none. Screenshotted for each, the hotbar shown, as the game draws block
// outlines only with it.
function checkPreview(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 176;
  send(node, "?server time set midnight");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server weather clear; `
    + `server fill ${x - 4} ${y} ${row - 1} ${x - 4} ${y + 3} ${row + 1} minecraft:stone; `
    + `server setblock ${x + 2} ${y + 3} ${row} minecraft:stone; `
    + `server setblock ${x + 6} ${y} ${row} minecraft:oak_fence; `
    + `server give @p ${signOf(node, PINK_ARROW_BOARD)} 1; wait 5t; select 0; option hud on`);
  const aimed = (name, [px, pz], [bx, by, bz], at) => {
    const before = must(node, "neonart:preview").drawn;
    must(node, `server tp @p ${px} ${y} ${pz}; wait 5t; face ${bx},${by},${bz} at ${at}; wait 10t`);
    const seen = must(node, "neonart:preview");
    screenshot(node, `preview-${name}`);
    return { ...seen, drew: seen.drawn - before };
  };
  const seen = {
    wall: aimed("wall", [x - 1.5, row + 0.5], [x - 4, y + 1, row], "0.99,0.5,0.5"),
    bracket: aimed("bracket", [x - 2.7, row + 4.5], [x - 4, y + 1, row], "0.99,0.5,0.5"),
    hanging: aimed("hanging", [x + 2.5, row + 3.5], [x + 2, y + 3, row], "0.5,0,0.5"),
    post: aimed("post", [x + 6.5, row + 3.5], [x + 6, y, row], "0.5,1,0.5"),
  };
  send(node, "?server clear @p");
  const empty = must(node, "wait 5t; neonart:preview");
  must(node, "option hud off");
  takeDown(node, [[[x - 5, y, row - 2], [x + 7, y + 4, row + 2]]]);
  const wanted = {
    wall: ["east", "wall", `${x - 3},${y + 1},${row}`, ""],
    bracket: ["south", "bracket_left", `${x - 3},${y + 1},${row}`, ""],
    hanging: ["south", "hanging", `${x + 2},${y + 2},${row}`, "1,0"],
    post: ["south", "post", `${x + 6},${y + 1},${row}`, ""],
  };
  const right = Object.entries(wanted).every(([name, [facing, mount, anchor, refusing]]) => seen[name].shown
    && seen[name].facing === facing && seen[name].mount === mount && seen[name].anchor === anchor
    && (seen[name].refusing ?? "") === refusing && seen[name].drew > 0);
  const told = Object.entries(seen).map(([name, s]) => `${name}: ${s.shown ? `${s.mount} facing ${s.facing} at `
    + `${s.anchor}, refusing "${s.refusing ?? ""}", drawn ${s.drew} frames` : "none"}`).join("; ");
  expect(right && empty.shown === false, "a held sign's outline shows where it would go, its mount and the cells that "
    + "would not fit, drawn every frame aimed, and none without a sign", `${told}; empty-handed: `
    + `${empty.shown ? "shown" : "none"}`);
}
