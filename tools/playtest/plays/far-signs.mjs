// Signs far off drawn plainer as they show smaller (MeshDetail): Open's quads a frame and its look either side of each
// turn.

import { join } from "node:path";
import { must, send } from "../../blockpilot.mjs";
import { frameCost } from "../costs.mjs";
import { expect } from "../harness.mjs";
import { lumaChange, readPng } from "../png.mjs";
import { screenshot, SHOTS } from "../shots.mjs";
import { PINK_ARROW_BOARD } from "../designs.mjs";
import { signOf } from "../items.mjs";
import { DISTANCE_TEST_OFFSET, hangSign, standBefore, takeDown } from "../sign.mjs";
import { templateSign } from "../template-signs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "far-detail": { run: checkFarDetail,
    about: "Open at midnight drawn plainer as it shows smaller far off, shot from one place either side of each turn" },
  "far-free": { run: checkFarFree,
    about: "a free board sign by one on a wall at midnight, shot alike from 30 and 300 blocks, for its back's glow" },
};

// How near far-detail first looks at Open from, in blocks, fine.
const NEAR = 14;

/**
 * Open, its glow drawn in thousands of cells, hung at midnight on black concrete, and looked at once its mesh is the
 * only one held, each look's quads a frame read once its mesh is built as plainly as expected and landed: from NEAR,
 * fine; then where it turns plain and flat, by how many blocks a pixel of the window spans as it is drawn, set from
 * the near look so they hold on any window: a tenth short of where it turns plain, fine coming from nearer and plain
 * from farther; a tenth short of where it turns flat, plain from nearer and flat from farther; and two fifths past,
 * flat, in under a quarter of its quads up close. So it turns plainer as it shows smaller, and finer again only a
 * quarter nearer. Fine from the farthest narrowly, at a field of view of 10, but on 1.21.11, which keeps its field of
 * view to itself. Shot for review either side of each turn from one place, coming from nearer and from farther, with
 * how much the lit pixels' luma changes between them, for a pop as it turns. Where the view distance falls short of
 * the farthest, said and not played.
 */
function checkFarDetail(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - DISTANCE_TEST_OFFSET;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const open = templateSign(node, "Open");
    const left = x - Math.floor(open.size[0] / 2);
    hangSign(node, open.item, open.size, left, y + 1, row);
    meshesOnly(node, 1);
    const at = [left + open.size[0] / 2, y + 1 + open.size[1] / 2, row + 1];
    const near = lookAtDetail(node, at, NEAR, "fine");
    // Where Open turns plain and flat coming from nearer, by the view it was drawn with; a tenth short of that it
    // shows a ninth larger, within the quarter larger it is held for coming from farther (MeshDetail).
    const { plainFrom, flatFrom } = must(node, "neonart:meshes");
    const [finer, coarser, farthest] = [0.9 * plainFrom, 0.9 * flatFrom, 1.4 * flatFrom].map(Math.round);
    const chunks = must(node, "option renderDistance").value;
    if (chunks * 16 <= farthest + 8) {
      console.log(`       Open not looked at from ${farthest} blocks: the view distance is ${chunks} chunks`);
      return;
    }
    const finerNear = lookAtDetail(node, at, finer, "fine", "far-detail-finer-near");
    const coarserNear = lookAtDetail(node, at, coarser, "plain", "far-detail-coarser-near");
    const farthestLook = lookAtDetail(node, at, farthest, "flat", "far-detail-farthest");
    const coarserFar = lookAtDetail(node, at, coarser, "flat", "far-detail-coarser-far");
    const finerFar = lookAtDetail(node, at, finer, "plain", "far-detail-finer-far");
    const words = (look) => `${look.quads} quads a frame, ${look.level}`;
    console.log(`       Open turns plain from ${plainFrom} blocks and flat from ${flatFrom}: looked at from ${NEAR}, `
      + `${finer}, ${coarser} and ${farthest} blocks`);
    expect(near.level === "fine" && coarserNear.level === "plain" && farthestLook.level === "flat"
      && farthestLook.quads * 4 < near.quads,
    `Open is drawn plainer as it shows smaller, flat from ${farthest} blocks in under a quarter of its quads`,
    `from ${NEAR}: ${words(near)}; from ${coarser}: ${words(coarserNear)}; from ${farthest}: `
      + `${words(farthestLook)}, ${(near.quads / farthestLook.quads).toFixed(1)} times fewer`);
    expect(finerNear.level === "fine" && coarserFar.level === "flat" && finerFar.level === "plain",
      "Open turns finer only a quarter nearer than it turned plainer, either side of each turn alike",
      `from ${finer} coming from nearer ${finerNear.level}, from farther ${finerFar.level}; from ${coarser}, `
      + `${coarserNear.level} against ${coarserFar.level}`);
    if (node.startsWith("1.21.11")) {
      console.log(`       Open not looked at narrowly on ${node}, which keeps its field of view to itself: a spyglass `
        + "turns it as the player's own field of view does, which Blockpilot's leaves alone");
    } else {
      const narrow = lookAtDetail(node, at, farthest, "fine", "far-detail-narrow", 10);
      expect(narrow.level === "fine", `Open is drawn fine from ${farthest} blocks at a field of view of 10`,
        words(narrow));
    }
    console.log(`       Open from ${finer} blocks coming from nearer, ${words(finerNear)}, against from farther, `
      + `${words(finerFar)}: the lit pixels' luma changes ${lumaChange(finerNear.shot, finerFar.shot)}; from `
      + `${coarser}, ${words(coarserNear)} against ${words(coarserFar)}: `
      + lumaChange(coarserNear.shot, coarserFar.shot));
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 1]]]);
  }
}

// Waits up to two minutes until the client holds the meshes of so many signs alone, those of signs taken down by
// earlier plays let go; throws where it still holds more.
function meshesOnly(node, signs) {
  for (let tries = 0; tries < 120; tries++) {
    if (must(node, "neonart:meshes").held === signs) {
      return;
    }
    must(node, "wait 20t");
  }
  throw new Error(`${must(node, "neonart:meshes").held} meshes held after two minutes, for ${signs} signs`);
}

// How plainly the meshes held are built, by how many of them are plain and how many flat: fine where neither.
function level({ plain, flat }) {
  return flat > 0 ? "flat" : plain > 0 ? "plain" : "fine";
}

// Looks at a point from so many blocks south of it at a field of view, waits up to 3 seconds, two sweeps of the
// meshes and a build, for them to be built as plainly as expected and landed, and reads the quads they draw a frame
// over 2 seconds and how plainly they are built then, as expected or not; shot where named, its pixels given back.
function lookAtDetail(node, [across, up, face], off, expected, name, fov = 70) {
  must(node, `camera at ${across},${up},${face + off} look ${across},${up},${face} fov=${fov}; wait 5t`);
  const settled = (meshes) => meshes.landed === meshes.held && level(meshes) === expected;
  for (let tries = 0; tries < 12 && !settled(must(node, "neonart:meshes")); tries++) {
    must(node, "wait 5t");
  }
  const { quads } = frameCost(node, name ?? "far-detail-near", 2);
  const look = { quads, level: level(must(node, "neonart:meshes")) };
  if (!name) {
    return look;
  }
  screenshot(node, name);
  return { ...look, shot: readPng(join(SHOTS, node, `${name}.png`)) };
}

// The view distance far-free plays at, the game's farthest, in chunks; how far off it looks from, in blocks, near and
// far, where a step of the depth outgrows the pixel and a tenth a free board's back glow lies behind its front board,
// about 250 blocks; and how wide a view it looks at, in blocks, both signs and what lies round them.
const FREE_CHUNKS = 32;
const FREE_AFAR = [30, 300];
const FREE_VIEW = 12;

/**
 * The pink arrow on a board, free on a stone base, so both its frames are drawn, back to back, and beside it the same
 * sign on a light gray concrete wall, which draws one: shot at midnight from each of FREE_AFAR blocks at a view
 * distance of FREE_CHUNKS, framed alike, FREE_VIEW blocks across, so each is drawn at the same detail from both
 * (MeshDetail) and only the depth's steps differ; with how much each sign's lit pixels' luma changes between the
 * two, the free one's back glow showing through its front board where it changes more than the one on the wall.
 * Shot for review, not judged. The view distance put back after.
 */
function checkFarFree(node) {
  const was = must(node, "option renderDistance").value;
  must(node, `option renderDistance ${FREE_CHUNKS}; wait 100t`);
  const chunks = must(node, "option renderDistance").value;
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - DISTANCE_TEST_OFFSET;
  if (chunks * 16 <= FREE_AFAR[1] + 8) {
    console.log(`       the free sign not looked at from ${FREE_AFAR[1]} blocks: the view distance is ${chunks} `
      + "chunks");
    send(node, `?option renderDistance ${was}; wait 20t`);
    return;
  }
  try {
    standBefore(node, x, y, row);
    must(node, `server fill ${x - 7} ${y} ${row} ${x - 2} ${y + 2} ${row} minecraft:light_gray_concrete; `
      + `server setblock ${x + 2} ${y} ${row + 1} minecraft:stone; server weather clear; server gamemode creative @p; `
      + "fly on");
    send(node, "?server time set midnight");
    hangSign(node, signOf(node, PINK_ARROW_BOARD), [2, 1], x - 5, y + 1, row);
    must(node, `server give @p ${signOf(node, PINK_ARROW_BOARD)} 1; wait 5t; select 0; `
      + `server tp @p ${x + 2.5} ${y} ${row + 4.5} 180 0; wait 5t; use ${x + 2},${y},${row + 1} at 0.5,1,0.5; wait 5t`);
    // The player behind the wall, out of the shots.
    must(node, `server tp @p ${x - 4.5} ${y} ${row - 2.5}; wait 5t`);
    // Vertical, in degrees, for FREE_VIEW blocks across 1280 pixels by 719 off.
    const fov = (off) => 2 * Math.atan(FREE_VIEW / 2 / off / (1280 / 719)) * 180 / Math.PI;
    const shots = FREE_AFAR.map((off) => {
      must(node, `camera at ${x - 1},${y + 1.5},${row + 1 + off} look ${x - 1},${y + 1.5},${row + 1} `
        + `fov=${fov(off).toFixed(3)}; wait 60t`);
      screenshot(node, `far-free-${off}`);
      return readPng(join(SHOTS, node, `far-free-${off}.png`));
    });
    // The left half of a shot, the sign on the wall, or its right half, the free one.
    const half = (shot, right) => ({ width: shot.width / 2, height: shot.height,
      rgb: (px, py) => shot.rgb(px + (right ? shot.width / 2 : 0), py) });
    console.log(`       the pink arrow on a board from ${FREE_AFAR[0]} and ${FREE_AFAR[1]} blocks, framed alike: free, `
      + `its lit pixels' luma changes ${lumaChange(half(shots[0], true), half(shots[1], true))}; on the wall, `
      + lumaChange(half(shots[0], false), half(shots[1], false)));
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 7, y, row], [x + 4, y + 2, row + 1]]]);
    send(node, `?option renderDistance ${was}; wait 20t`);
  }
}
