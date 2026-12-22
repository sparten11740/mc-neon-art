// What a wall of signs costs the frames: 24 signs, the templates twice, and four of the most a design holds.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { signOf } from "../items.mjs";
import { DISTANCE_TEST_OFFSET, hangSign, standBefore, takeDown } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { costWords, sceneCost } from "../costs.mjs";
import { FIRST_TEN, templateSign } from "../template-signs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "wall-cost": { run: checkWallCost,
    about: "what a wall of 24 signs, the templates twice and four of the most a design holds, costs the frames" },
  "wall-cost-acrylic": { run: checkAcrylicWallCost,
    about: "what a wall of 30 signs on clear acrylic, the first ten templates three times, costs the frames" },
};

/** The most a design holds, lit steady: 64 bold tubes of 16 smooth points each, zigzagging across an 8×3 board. */
const MOST_STEADY = {
  width: 8, height: 3, backing: "board", tubes: Array.from({ length: 64 }, (_, tube) => ({
    points: Array.from({ length: 16 }, (_, i) => [i % 2 ? 127 : 1, 2 + ((Math.floor(i / 2) * 7 + tube) % 44), false]),
    closed: false, color: PINK, thickness: "bold",
  })),
};

/**
 * Waits up to two minutes until a node holds the meshes of so many signs at least, and has built every mesh it holds
 * as last asked for, as they land off-thread; fails where it has not.
 */
function meshesLanded(node, signs) {
  const meshes = () => must(node, "wait 20t; neonart:meshes");
  const done = ({ held, landed }) => held >= signs && landed === held;
  let now = meshes();
  for (let poll = 1; poll < 120 && !done(now); poll++) {
    now = meshes();
  }
  if (!done(now)) {
    throw new Error(`${now.landed} of ${now.held} meshes held landed in two minutes, for ${signs} signs`);
  }
}

/**
 * A wall of signs at midnight: rows of sign items, each with its size across and up as hangSign takes them, the first
 * row lowest, hung a block apart and a block between rows, each row centered on x, the lowest a block over y, on black
 * concrete at a row of blocks, the player brought before it first (standBefore). Waits for every sign's mesh to
 * land, the camera at an eye 18 blocks off looking at the wall's middle. Where the wall reaches, its concrete and the
 * air in front, for takeDown; the eye, the wall's middle, and a place as far behind the eye, turned away; how many
 * signs hang; and where each hangs, row by row, its left, bottom and the face of the wall it hangs on.
 */
function signWall(node, rows, [x, y, row]) {
  const widths = rows.map((signs) => signs.reduce((sum, { size: [across] }) => sum + across + 1, -1));
  const tops = rows.map((signs) => Math.max(...signs.map(({ size: [, up] }) => up)));
  const width = Math.max(...widths);
  const height = tops.reduce((sum, up) => sum + up + 1, 1);
  const box = [[x - Math.ceil(width / 2) - 1, y, row], [x + Math.ceil(width / 2) + 1, y + height, row + 1]];
  standBefore(node, x, y, row);
  must(node, `server fill ${box[0].join(" ")} ${box[1][0]} ${box[1][1]} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const hung = [];
  try {
    let bottom = y + 1;
    rows.forEach((signs, i) => {
      let left = x - Math.floor(widths[i] / 2);
      for (const { item, size } of signs) {
        hangSign(node, item, size, left, bottom, row);
        hung.push([left, bottom, row + 1]);
        left += size[0] + 1;
      }
      bottom += tops[i] + 1;
    });
  } catch (error) {
    takeDown(node, [box]);
    throw error;
  }
  const middle = y + height / 2;
  const eye = [x + 0.5, middle, row + 18];
  must(node, `camera at ${eye.join(",")} look ${x + 0.5},${middle},${row}`);
  const count = rows.flat().length;
  try {
    meshesLanded(node, count);
  } catch (error) {
    takeDown(node, [box]);
    throw error;
  }
  return { box, eye, toward: [x + 0.5, middle, row], away: [x + 0.5, middle, row + 36], count, hung };
}

// How far off the wall's cost is read again, in blocks: as far as glow-afar looks at a sign from, past the game's
// default 64, and farther, each within the nodes' view distance, where each sign is drawn coarser (MeshDetail).
const AFAR = [100, 180];

// A wall of 24 signs (signWall): four of the most a design holds lit steady along the bottom, each 8×3, and the
// first ten templates twice above them, a row each. Once every mesh has landed, screenshotted, and what it costs the
// frames read (sceneCost), the whole wall in view and then turned away from it, and from each of AFAR blocks off where
// the view distance reaches past it, with how many signs are drawn plain and flat there; then taken down. Reported,
// not judged: kept as wall-cost.json and wall-cost-afar.json, wall-cost-afar-180.json, to set against the same wall
// on another build with --costs.
function checkWallCost(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const most = { item: signOf(node, MOST_STEADY), size: [MOST_STEADY.width, MOST_STEADY.height] };
  const templates = FIRST_TEN.map((name) => templateSign(node, name));
  let wall;
  try {
    wall = signWall(node, [[most, most, most, most], templates, templates], [x, y, z - DISTANCE_TEST_OFFSET]);
    must(node, "wait 40t");
    screenshot(node, "wall-cost");
    const costs = sceneCost(node, "wall-cost", wall.eye, { "in-view": wall.toward, away: wall.away });
    const [across, up, along] = wall.toward;
    const reach = must(node, "option renderDistance").value * 16;
    const afar = AFAR.filter((off) => off + 8 < reach).map((off) => {
      const scene = off === AFAR[0] ? "wall-cost-afar" : `wall-cost-afar-${off}`;
      const cost = sceneCost(node, scene, [across, up, along + off], { "in-view": wall.toward })["in-view"];
      screenshot(node, scene);
      const { plain, flat, plainFrom, flatFrom } = must(node, "neonart:meshes");
      return `from ${off} blocks: ${costWords(cost)}, ${plain} plain, ${flat} flat (plain from ${plainFrom} blocks, `
        + `flat from ${flatFrom})`;
    });
    // The first of the fullest signs from a block off its middle, once its costs are read: the detail they cost.
    const [left, bottom, face] = wall.hung[0];
    const middle = `${left + MOST_STEADY.width / 2},${bottom + MOST_STEADY.height / 2}`;
    must(node, `camera at ${middle},${face + 1} look ${middle},${face}; wait 20t`);
    screenshot(node, "wall-cost-most-close");
    expect(true, `what a wall of ${wall.count} signs costs the frames`,
      [`in view: ${costWords(costs["in-view"])}`, `turned away: ${costWords(costs.away)}`, ...afar].join("; "));
  } finally {
    send(node, "?camera reset");
    if (wall) {
      takeDown(node, [wall.box]);
    }
  }
}

// A wall of 30 signs on clear acrylic (signWall, F28): the first ten templates three rows over, each cut from its
// panel. Once every mesh has landed, screenshotted, and what it costs the frames read (sceneCost) in view and turned
// away; then taken down. Reported, not judged: kept as wall-cost-acrylic.json, to set against the wall-cost play's
// templates and another build with --costs.
function checkAcrylicWallCost(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const templates = FIRST_TEN.map((name) => templateSign(node, name, "acrylic"));
  let wall;
  try {
    wall = signWall(node, [templates, templates, templates], [x, y, z - DISTANCE_TEST_OFFSET]);
    must(node, "wait 40t");
    screenshot(node, "wall-cost-acrylic");
    const costs = sceneCost(node, "wall-cost-acrylic", wall.eye, { "in-view": wall.toward, away: wall.away });
    expect(true, `what a wall of ${wall.count} acrylic signs costs the frames`,
      `in view: ${costWords(costs["in-view"])}; turned away: ${costWords(costs.away)}`);
  } finally {
    send(node, "?camera reset");
    if (wall) {
      takeDown(node, [wall.box]);
    }
  }
}
