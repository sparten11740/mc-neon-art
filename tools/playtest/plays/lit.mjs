// A sign's tubes drawn bright at midnight, at noon and in the Nether, and with Luminel, signs lighting a wall.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSquare, onSign } from "../sign.mjs";
import { hangFramedStar } from "../framed-star.mjs";
import { BLUE_ARROW, PINK_HEART } from "../designs.mjs";
import { leans, LIT_LEANS } from "../light.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-drawn": { run: checkSignDrawn, without: "luminel",
    about: "a sign's tubes are drawn, bright at midnight and at noon" },
  "sign-lit": { run: checkSignLit, needs: "luminel",
    about: "with Luminel, signs light a white wall in their own colors" },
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
// arrow's though no tube runs through the cell it is anchored in. Each sign's halo gives way to its light, which shows
// whole: both signs drawn with their glow left out of the frame's pass, and at most a tenth of their glow's cells
// written over the light (neonart:halos, from Neon Art's Blockpilot integration). The light holds while the game's
// ticks are frozen (/tick freeze), though the signs stop ticking, and once 20 are stepped: the floor by the heart as
// pink, within a tenth of its brightness. Screenshotted from the front, frozen, and along the wall.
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
  expect(halos.ok !== false && halos.drawn >= 2 && halos.whole > 0 && halos.written <= halos.whole / 10,
    "each sign's halo gives way to its light, which shows whole", halos.ok === false
      ? `not told: neonart:halos answers ${halos.err}, as Neon Art was built without blockpilot-api in the local Maven `
        + "repository (./gradlew :blockpilot-api:publishToMavenLocal in Blockpilot's repository)"
      : `${halos.drawn} signs drawn with their halos over the light, ${halos.written} of their ${halos.whole} cells `
        + `written, ${halos.crowded} crowded`);
  const holds = (later) => leans(later, "r") >= LIT_LEANS
    && Math.abs(later.luma - seen.pinkFloor.luma) <= seen.pinkFloor.luma / 10;
  expect(holds(frozen) && holds(stepped), "the signs' light holds while the game's ticks are frozen, and stepped",
    `floor by the heart ${rgb(seen.pinkFloor)}, ${rgb(frozen)} frozen 60 ticks, ${rgb(stepped)} once 20 stepped`);
}
