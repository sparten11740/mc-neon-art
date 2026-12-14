// A sign's tubes drawn bright at midnight, at noon and in the Nether, and with Luminel, signs lighting a wall.

import { join } from "node:path";
import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { readPng } from "../png.mjs";
import { screenshot, SHOTS } from "../shots.mjs";
import { hangSign, hangSquare, onSign, standBefore, takeDown } from "../sign.mjs";
import { templateSign } from "../template-signs.mjs";
import { hangFramedStar } from "../framed-star.mjs";
import { BLUE, BLUE_ARROW, PINK, PINK_HEART } from "../designs.mjs";
import { PINK_ROWS } from "../billboards.mjs";
import { glow, leans, LIT_LEANS } from "../light.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-drawn": { run: checkSignDrawn, without: "luminel",
    about: "a sign's tubes are drawn, bright at midnight and at noon" },
  "sign-lit": { run: checkSignLit, needs: "luminel",
    about: "with Luminel, signs light a white wall in their own colors" },
  "sign-lit-accent": { run: checkSignLitAccent, needs: "luminel",
    about: "with Luminel, a pink sign lights the wall blue by its one short blue bar, both mixed at its last light" },
  "halo-detail": { run: checkHaloDetail, needs: "luminel",
    about: "with Luminel, a board held at two lights and at its last fades its glow with them" },
  "glass-lit": { run: checkGlassLit, needs: "luminel",
    about: "with Luminel, Open's tube glass up close stays pale over its halo, never washed red" },
};

/**
 * The framed star hung at x y row, seen from in front of it at a time of day (or whatever time it is, given none),
 * screenshotted: the luma of its frame's
 * lower tube, through its glass; of its glow on the board above that tube; and of the bare board, clear of every glow.
 */
function seenAt(node, x, y, row, time, shot) {
  const tube = onSign(x, y, row, 24, 2, 1.5);
  const glow = onSign(x, y, row, 24, 4, 0.6);
  const board = onSign(x, y, row, 7, 16, 0.6);
  const middle = onSign(x, y, row, 24, 16, 0);
  const clock = time ? `server time set ${time}; ` : "";
  must(node, `${clock}camera at ${x + 0.5},${y + 2},${row + 2.6} look ${middle}; wait 30t`);
  screenshot(node, shot);
  return must(node, `pixels tube=@${tube} glow=@${glow} board=@${board} r=0.03`);
}

/**
 * A framed star hung on a wall is drawn: its tubes bright through their glass (its cores alone read darker, 154
 * where the glass reads 205), its glow lighter than its bare board, as bright at midnight as at noon; seen along the
 * wall; and as bright in the Nether, whose light comes from below as much as from above (an upward normal there drew
 * it 11% darker, 182 where it read 205).
 */
function checkSignDrawn(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 48;
  hangFramedStar(node, x, y, row, "creative");
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; server weather clear; option hud off`);
  const midnight = seenAt(node, x, y, row, "midnight", "sign-drawn-midnight");
  const noon = seenAt(node, x, y, row, "noon", "sign-drawn-noon");
  must(node, `camera at ${x + 4.5},${y + 1.6},${row + 1.4} look ${onSign(x, y, row, 24, 16, 1)}; wait 30t`);
  screenshot(node, "sign-drawn-along");
  must(node, "camera reset");
  const nether = seenInNether(node, x, row, [x + 0.5, y, z + 0.5]);
  const glows = ({ tube, glow, board }) => tube.luma > 180 && board.luma < 60 && glow.luma >= board.luma + 10;
  const steady = Math.abs(midnight.tube.luma - noon.tube.luma) <= 0.15 * noon.tube.luma;
  const asInNether = nether.tube.luma >= 0.95 * midnight.tube.luma;
  const luma = (part) => `${Math.round(midnight[part].luma)} at midnight and ${Math.round(noon[part].luma)} at noon`;
  expect(glows(midnight) && glows(noon) && steady && asInNether,
    "a sign's tubes are drawn bright through their glass, glowing on its dark board, as bright at midnight as at noon "
      + "and in the Nether",
    `tube luma ${luma("tube")} and ${Math.round(nether.tube.luma)} in the Nether, glow ${luma("glow")}, `
      + `board ${luma("board")}`);
}

/**
 * The framed star hung again in the Nether, in a room high above its lava, walled in stone so none flows in, and seen
 * there as seenAt sees it, screenshotted; the player back in the overworld after, where they were. The player waits
 * above the Nether's roof while the room's chunks load, so they never stand in lava or catch fire, whose flames would
 * cover the screen.
 */
function seenInNether(node, x, row, [backX, backY, backZ]) {
  const y = 100;
  const there = "server execute in minecraft:the_nether run";
  must(node, `${there} tp @p ${x + 0.5} 140 ${row + 6.5} 180 0; wait 40t`);
  must(node, `${there} fill ${x - 6} ${y - 1} ${row - 2} ${x + 6} ${y + 6} ${row + 9} minecraft:stone hollow; `
    + `${there} tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; wait 5t`);
  hangFramedStar(node, x, y, row, "creative", "minecraft:the_nether");
  // The Nether keeps no time of day of its own to set, from 26.1 on.
  const seen = seenAt(node, x, y, row, null, "sign-drawn-nether");
  must(node, `camera reset; server execute in minecraft:overworld run tp @p ${backX} ${backY} ${backZ} 0 0; wait 20t`);
  return seen;
}

// With Luminel, a pink heart and a blue arrow hung five blocks apart on a white concrete wall at midnight light it in
// their own colors: the wall a block left of the heart reads pink and a block right of the arrow blue, as the sign's
// own warm game light, which the signs' light stands in for, never would; so does the floor in front of each, the
// arrow's though no tube runs through the cell it is anchored in. Each sign's halo fades to the part it keeps as its
// light shows whole: both signs drawn with their glow left out of the frame's pass, and at least nine tenths of their
// glow's cells written over the light at KEEP (neonart:halos, from Neon Art's Blockpilot integration). The light holds
// while the game's ticks are frozen (/tick freeze), though the signs stop ticking, and once 20 are stepped: the floor
// by the heart as pink, within a tenth of its brightness. Screenshotted from the front, frozen, and along the wall.
function checkSignLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 72;
  must(node, `server fill ${x - 9} ${y} ${row} ${x + 9} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 9} ${y - 1} ${row + 1} ${x + 9} ${y - 1} ${row + 8} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_HEART, x - 4, y + 1, row);
  hangSquare(node, BLUE_ARROW, x + 3, y + 1, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2},${row + 9} look ${x + 0.5},${y + 2},${row + 1}; wait 60t`);
  screenshot(node, "sign-lit-front");
  const wall = (across) => `@${across},${y + 2},${row + 1.02}`;
  const floor = (across) => `@${across},${y + 0.02},${row + 2}`;
  const seen = must(node, `pixels pinkWall=${wall(x - 4.5)} blueWall=${wall(x + 5.5)} pinkFloor=${floor(x - 3)} `
    + `blueFloor=${floor(x + 4)} r=0.15`);
  // Neon Art's own command, there where its jar was built with Blockpilot's API in the local Maven repository.
  const [halos] = send(node, "?neonart:halos");
  must(node, "server tick freeze; wait 60t");
  const frozen = must(node, `pixels pinkFloor=${floor(x - 3)} r=0.15`).pinkFloor;
  screenshot(node, "sign-lit-frozen");
  must(node, "server tick step 20; wait 40t");
  const stepped = must(node, `pixels pinkFloor=${floor(x - 3)} r=0.15`).pinkFloor;
  must(node, "server tick unfreeze; wait 5t");
  must(node, `camera at ${x + 8.5},${y + 1.5},${row + 4} look ${x - 2},${y + 1},${row + 1}; wait 20t`);
  screenshot(node, "sign-lit-along");
  must(node, "camera reset; server time set noon");
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  const pink = leans(seen.pinkWall, "r") >= LIT_LEANS && leans(seen.pinkFloor, "r") >= LIT_LEANS;
  const blue = leans(seen.blueWall, "b") >= LIT_LEANS && leans(seen.blueFloor, "b") >= LIT_LEANS;
  expect(pink && blue,
    "with Luminel, a pink and a blue sign light the white wall and floor beside them pink and blue",
    `wall ${rgb(seen.pinkWall)} by the heart and ${rgb(seen.blueWall)} by the arrow, floor ${rgb(seen.pinkFloor)} `
      + `and ${rgb(seen.blueFloor)}`);
  expect(halos.ok !== false && halos.drawn >= 2 && halos.whole > 0 && halos.kept >= halos.whole * 9 / 10,
    "each sign's halo fades to the part it keeps as its light shows whole", halos.ok === false
      ? `not told: neonart:halos answers ${halos.err}, as Neon Art was built without blockpilot-api in the local Maven `
        + "repository (./gradlew :blockpilot-api:publishToMavenLocal in Blockpilot's repository)"
      : `${halos.drawn} signs drawn with their halos over the light, ${halos.kept} of their ${halos.whole} cells `
        + `written at KEEP, ${halos.written} at any strength, ${halos.crowded} crowded`);
  const holds = (later) => leans(later, "r") >= LIT_LEANS
    && Math.abs(later.luma - seen.pinkFloor.luma) <= seen.pinkFloor.luma / 10;
  expect(holds(frozen) && holds(stepped), "the signs' light holds while the game's ticks are frozen, and stepped",
    `floor by the heart ${rgb(seen.pinkFloor)}, ${rgb(frozen)} frozen 60 ticks, ${rgb(stepped)} once 20 stepped`);
}

// A pink sign four blocks across of nine bars, two columns of rows, and one short blue bar upright near its right edge,
// every pink bar longer than it: past the eight lights a sign casts, were they the longest alone.
const PINK_AND_ACCENT = {
  width: 4, height: 2, backing: "none", tubes: [
    ...[20, 19, 18, 17, 16, 15, 14, 13, 12].map((length, bar) => {
      const [left, y] = [bar < 5 ? 2 : 28, 3 + 6 * (bar % 5)];
      return { points: [[left, y], [left + length, y]], closed: false, color: PINK };
    }),
    { points: [[60, 11], [60, 21]], closed: false, color: BLUE },
  ],
};

/** A color as the glow report writes it: #RRGGBB. */
const hex = (rgb) => `#${rgb.toString(16).toUpperCase().padStart(6, "0")}`;

/** Each detail's lights' colors as cast, from the glow report's 8:#FF2D95,#2D6BFF 4:…, by how many stretches. */
const castColors = (report) => Object.fromEntries((report?.colors ?? "").split(" ").filter(Boolean)
  .map((level) => level.split(":")).map(([stretches, colors]) => [stretches, colors.split(",").filter(Boolean)]));

// With Luminel, a pink sign whose one short blue bar is shorter than all nine of its pink bars, hung on a white wall
// at midnight and held at its finest detail, lights the wall a block right of it, by the blue bar, blue: the blue bar
// keeps one of the sign's eight lights. The glow report says each detail's lights' colors as cast: blue among the
// eight, and at its last light the two mixed, each channel between pink's and blue's, neither one. Built past every
// other play's row, and released and taken down however the check ends. Screenshotted at eight lights and at one.
function checkSignLitAccent(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 368;
  const at = `${x},${y + 1},${row + 1}`;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 3} ${y} ${row} ${x + 7} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 3} ${y - 1} ${row + 1} ${x + 7} ${y - 1} ${row + 8} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  const view = `server tp @p ${x + 2} ${y} ${row + 9.5} 180 0; `
    + `camera at ${x + 2},${y + 2},${row + 8} look ${x + 2},${y + 2},${row + 1}; wait 20t`;
  let seen, report, last;
  try {
    hangSquare(node, PINK_AND_ACCENT, x, y + 1, row);
    must(node, `neonart:detail ${at} 8; ${view}; wait 40t`);
    seen = must(node, `pixels accent=@${x + 4.5},${y + 2},${row + 1.02} r=0.15`).accent;
    report = glow(node, x, y + 1, row + 1);
    screenshot(node, "sign-lit-accent-8");
    must(node, `neonart:detail ${at} 1; ${view}; wait 40t`);
    last = glow(node, x, y + 1, row + 1);
    screenshot(node, "sign-lit-accent-1");
  } finally {
    send(node, `?neonart:detail ${at} 0; camera reset; server time set noon`);
    takeDown(node, [[[x, y + 1, row + 1], [x + 3, y + 2, row + 1]]]);
  }
  const eight = castColors(report)[8] ?? [];
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  expect(report?.sign === true && report.detail === 8 && eight.includes(hex(BLUE)) && leans(seen, "b") >= LIT_LEANS,
    "with Luminel, a pink sign's one short blue bar keeps a light of the eight, lighting the wall by it blue",
    `held at ${report?.detail}, the eight lights cast ${eight.join(",") || "nothing"}; the wall by the blue bar `
      + rgb(seen));
  const one = castColors(last)[1] ?? [];
  expect(last?.detail === 1 && one.length === 1 && between(one[0], PINK, BLUE),
    "at its last light the sign casts its pink and blue mixed",
    `held at ${last?.detail}, the last light casts ${one.join(",") || "nothing"}`);
}

/** Whether a color, as the glow report writes it, lies between two others in every channel, and is neither. */
function between(written, one, other) {
  const color = Number.parseInt(written.slice(1), 16);
  const channel = (rgb, shift) => rgb >> shift & 0xFF;
  return color !== one && color !== other && [16, 8, 0].every((shift) =>
    channel(color, shift) >= Math.min(channel(one, shift), channel(other, shift))
      && channel(color, shift) <= Math.max(channel(one, shift), channel(other, shift)));
}

// The finest detail a sign casts at, its most lights (SignDetail.MOST).
const FINEST = 8;

// The billboard's board of rows, its first two steady, one picture, and the six after chasing: their halos drawn on
// their steps' pictures, each picture's place among them one less than its tube's.
const STEADY_ROWS = 2;
const CHASING_ROWS = {
  ...PINK_ROWS, tubes: PINK_ROWS.tubes.map((tube, k) => (k < STEADY_ROWS ? tube : { ...tube, effect: "chase" })),
};

// The billboard's board of rows, its rows pink and blue in turn.
const PINK_AND_BLUE = {
  ...PINK_ROWS, tubes: PINK_ROWS.tubes.map((tube, k) => ({ ...tube, color: k % 2 ? BLUE : PINK })),
};

// With Luminel, a sign's glow fades with its lights at each detail it is held at (neonart:detail), as the cap would cut
// it far away. The billboard's 6×4 board of eight pink rows on a white wall at midnight, held at two lights and then at
// its last, writes at least nine tenths of its glow's cells over the light at KEEP once they show (neonart:halos), as
// sign-lit expects at the finest: each cell of its glow lies within a block of one of its eight lights, so it fades
// with the nearest light of its kind cast, however far. Then the board with its rows pink and blue in turn, held at its
// last light, pink or blue: the other color's glow has no light and is written whole, past KEEP, more than a quarter of
// it, so the reading tells a halo kept whole from one faded. Then the board with its first two rows steady and the rest
// chasing, at its finest: its halo keeps its share as a steady one does, at least nine tenths of its cells at KEEP, a
// quad at least on each chasing row's step's picture, none giving way for want of room. Each reading is taken against
// the halos the frame wrote before the board was hung, from the same place, so signs left by earlier plays count for
// nothing; each also says the board hung there, held at that detail. Built past every other play's row, nothing of
// theirs between the camera and the board. Screenshotted at each.
function checkHaloDetail(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 304;
  const at = `${x},${y + 1},${row + 1}`;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 2} ${y} ${row} ${x + 8} ${y + 6} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  const view = `server tp @p ${x + 3} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 3},${y + 3},${row + 9} look ${x + 3},${y + 3},${row + 1}; wait 20t`;
  const held = (design, name, details) => {
    must(node, view);
    const [before] = send(node, "?neonart:halos");
    hangSquare(node, design, x, y + 1, row);
    const read = {};
    for (const stretches of details) {
      must(node, `neonart:detail ${at} ${stretches}; ${view}; wait 40t`);
      const [halos] = send(node, "?neonart:halos");
      const ok = before.ok !== false && halos.ok !== false;
      const seen = glow(node, x, y + 1, row + 1);
      read[stretches] = { ok, err: halos.err ?? before.err, hung: seen?.sign === true, detail: seen?.detail,
        drawn: halos.drawn - before.drawn, whole: halos.whole - before.whole, written: halos.written - before.written,
        kept: halos.kept - before.kept, unkept: halos.unkept - before.unkept,
        stepped: halos.stepped - before.stepped };
      screenshot(node, `halo-detail-${name}-${stretches}`);
    }
    must(node, `neonart:detail ${at} 0`);
    takeDown(node, [[[x, y + 1, row + 1], [x + 5, y + 4, row + 1]]]);
    return read;
  };
  const rows = held(PINK_ROWS, "rows", [2, 1]);
  const mixed = held(PINK_AND_BLUE, "pink-and-blue", [1]);
  const chasing = held(CHASING_ROWS, "chasing", [FINEST])[FINEST];
  takeDown(node, [[[x - 2, y, row], [x + 8, y + 6, row]]]);
  must(node, "camera reset; server time set noon");
  const told = (read) => !read.hung ? "no sign hung there" : read.ok ? `detail ${read.detail}, ${read.drawn} drawn `
    + `over the light, ${read.written} of ${read.whole} cells written, ${read.kept} at KEEP, `
    + `${read.unkept} giving way for want of room to keep, ${read.stepped} quads on a step's picture`
    : `not told: neonart:halos answers ${read.err}`;
  for (const [stretches, lights] of [[2, "two lights"], [1, "its last light"]]) {
    const read = rows[stretches];
    expect(read.ok && read.hung && read.detail === stretches && read.drawn >= 1 && read.whole > 0
      && read.kept >= read.whole * 9 / 10,
    `a board of rows held at ${lights} fades its whole glow with them as they show`, told(read));
  }
  const last = mixed[1];
  expect(last.ok && last.hung && last.detail === 1 && last.drawn >= 1 && last.written - last.kept > last.whole / 4
    && last.kept >= last.whole / 4,
  "a board of pink and blue rows held at its last light keeps the other color's glow whole, its own in part",
  told(last));
  expect(chasing.ok && chasing.hung && chasing.detail === FINEST && chasing.drawn >= 1 && chasing.whole > 0
    && chasing.kept >= chasing.whole * 9 / 10 && chasing.unkept === 0
    && chasing.stepped >= PINK_ROWS.tubes.length - STEADY_ROWS,
  "a board of chasing rows keeps its halo's share as its lights show, each row drawn on its step's picture",
  told(chasing));
}

// The least share of the O's stroke lit nearly as red as its core that is as pale as the core, on each row: the glass
// round the core reads pale over the sign's own glow (0.64 without Luminel), where a halo blended over the glass
// washes its rims red (0.37).
const PALE_GLASS = 0.5;
// The fewest pixels of a row lit nearly as red as the core for it to hold the O's stroke (45 up close).
const STROKE_PIXELS = 20;
// The least red inside the O, where no glass is, for its halo to show there (69 on black concrete, 3 outside the
// sign), and how many times its green.
const HALO_RED = 40;
const HALO_REDDER = 2;

/**
 * With Luminel, Open hung on black concrete at midnight, 320 rows south, its first letter shot from 1.5 blocks with
 * the player sent out behind the camera: its tube glass stays pale, the halo cut away behind the glass rather than
 * blended over it. Across the O's left stroke, a shot's width 0.28 to 0.37 across, on three rows, each holding the
 * stroke, its core pale pink and at least 20 pixels lit nearly as red: at least half of those, 0.88 of the core's red,
 * are as pale as the core, 0.85 of its green. Inside the O, 0.40 to 0.43 across and 0.62 to 0.72 down, where no
 * glass is, its halo still glows red, so the glass's depth cuts it away nowhere else. The halo is read as drawn over
 * the light (neonart:halos) against the reading before Open was hung, from the same place.
 */
function checkGlassLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 320;
  const wall = [[x - 7, y, row], [x, y + 4, row]];
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 7} ${y} ${row} ${x} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const close = `camera at ${x - 4},${y + 2.5},${row + 2.5} look ${x - 4},${y + 2.5},${row + 1} fov=70`;
  try {
    must(node, `${close}; wait 20t`);
    const [before] = send(node, "?neonart:halos");
    const open = templateSign(node, "Open");
    hangSign(node, open.item, open.size, x - 5, y + 1, row);
    must(node, `server tp @p ${x + 0.5} ${y + 1} ${row + 30.5} 180 0; wait 20t; ${close}; wait 80t`);
    const [halos] = send(node, "?neonart:halos");
    screenshot(node, "glass-lit");
    const shot = readPng(join(SHOTS, node, "glass-lit.png"));
    const shares = [0.62, 0.667, 0.72].map((down) => paleShare(shot, down));
    const over = before.ok !== false && halos.ok !== false && halos.drawn - before.drawn >= 1
      && halos.kept - before.kept > 0;
    const held = shares.every((share) => share.stroke && share.pale >= share.lit * PALE_GLASS);
    const inside = meanColor(shot, [0.40, 0.43], [0.62, 0.72]);
    expect(over && held,
      "with Luminel, Open's tube glass up close stays as pale over its halo as without, never washed red",
      `${over ? "its halo drawn over the light, " : `its halo not drawn over the light (${halos.err ?? "none"}), `}`
        + `pale across the O's stroke: ${shares.map(({ pale, lit, stroke }) => `${pale} of ${lit}`
          + (stroke ? "" : " (no stroke)")).join(", ")} pixels, ${PALE_GLASS} at least`);
    expect(over && inside.r >= HALO_RED && inside.r >= HALO_REDDER * inside.g,
      "with Luminel, Open's halo still glows inside the O, where no glass is",
      `inside the O ${inside.r},${inside.g},${inside.b}, red ${HALO_RED} at least and ${HALO_REDDER} times its green`);
  } finally {
    send(node, "?camera reset; server time set noon");
    takeDown(node, [[[x - 5, y + 1, row + 1], [x - 2, y + 2, row + 1]], wall]);
  }
}

// The mean color of a shot between two shares of its width and of its height down.
function meanColor(shot, [left, right], [top, bottom]) {
  const sum = { r: 0, g: 0, b: 0 };
  let count = 0;
  for (let x = Math.round(left * shot.width); x < Math.round(right * shot.width); x++) {
    for (let y = Math.round(top * (shot.height - 1)); y < Math.round(bottom * (shot.height - 1)); y++) {
      const rgb = shot.rgb(x, y);
      sum.r += (rgb >> 16) & 255;
      sum.g += (rgb >> 8) & 255;
      sum.b += rgb & 255;
      count++;
    }
  }
  return { r: Math.round(sum.r / count), g: Math.round(sum.g / count), b: Math.round(sum.b / count) };
}

// Along a row a share of a shot's height down, between 0.28 and 0.37 of its width: the pixels lit nearly as red as the
// brightest, 0.88 of its red, and of those the ones as pale, 0.85 of its green; and whether the row holds the stroke,
// its brightest pale pink, half as green as it is red, and enough of it lit.
function paleShare(shot, down) {
  const y = Math.round(down * (shot.height - 1));
  const colors = [];
  for (let x = Math.round(0.28 * shot.width); x < Math.round(0.37 * shot.width); x++) {
    const rgb = shot.rgb(x, y);
    colors.push({ r: (rgb >> 16) & 255, g: (rgb >> 8) & 255, b: rgb & 255 });
  }
  const core = colors.reduce((most, color) => color.r + color.g + color.b > most.r + most.g + most.b ? color : most);
  const lit = colors.filter((color) => color.r >= 0.88 * core.r);
  const stroke = core.r >= 200 && core.g >= core.r / 2 && lit.length >= STROKE_PIXELS && lit.length < colors.length;
  return { lit: lit.length, pale: lit.filter((color) => color.g >= 0.85 * core.g).length, stroke };
}
