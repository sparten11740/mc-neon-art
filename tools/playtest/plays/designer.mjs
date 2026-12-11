// The designer: a loop and a zigzag drawn, undone, redone and saved, and a tube pressing along another refused.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../sign.mjs";
import {
  clickButtons, clickPixels, clickSwatch, CYAN_SWATCH, designer, held, hoverPixel, openDesigner,
} from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  designer: { run: checkDesigner, about: "the designer draws a loop and a zigzag, undoes, redoes and saves them" },
  clash: { run: checkClash, about: "the designer refuses a tube pressing along another, but lets it cross" },
};

// The designer (docs/backlog/05-designer.md), played: a blank Neon Sign used in the air opens it; a diamond drawn by
// clicking its corners and the first again closes into a loop, its tube shown reaching the mouse before the fourth
// corner's click; a swatch picked, a zigzag drawn in it and finished
// with Enter; Undo takes the zigzag away and Redo puts it back; Done saves both tubes into the sign in hand, in their
// colors, and the sign then hangs on a wall. With the game's ticks frozen, an edit 20 ticks after the last still
// saves, as the server counts its own ticks. Screenshotted with the designer open and the sign hung.
function checkDesigner(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 56;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0; server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 -90; `
    + "wait 5t; mouse click right; wait 10t");
  const opened = designer(node);
  expect(opened.open === true && opened.tubes === 0 && opened.tool === "draw",
    "a blank Neon Sign used in the air opens the designer, drawing on a blank design",
    opened.open ? `${opened.pixels} pixels, ${opened.tubes} tubes, ${opened.tool}` : `not open ${opened.err ?? ""}`);
  if (opened.open !== true) {
    return;
  }
  clickPixels(node, [[4, 8], [8, 12], [12, 8]]);
  const reaching = hoverPixel(node, opened, [8, 4]);
  clickPixels(node, [[8, 4], [4, 8]]);
  const looped = designer(node);
  clickSwatch(node, opened, CYAN_SWATCH);
  clickPixels(node, [[16, 4], [20, 12], [24, 4], [28, 12]]);
  must(node, "key press enter; wait 3t");
  const zigzag = designer(node);
  screenshot(node, "designer-open");
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo", "Done");
  must(node, "wait 10t");
  const saved = held(node);
  expect(looped.tubes === 1 && looped.points === 4 && zigzag.tubes === 2 && zigzag.color === "#1FE6FF"
    && undone.tubes === 1 && saved.tubes === 2 && saved.colors === "#FF5CB4,#1FE6FF",
  "a loop and a zigzag drawn, undone and redone, are saved into the sign by Done, in their colors",
  `${looped.tubes} tube of ${looped.points} points closed, ${zigzag.tubes} tubes with the zigzag in `
      + `${zigzag.color}, ${undone.tubes} once undone; the sign carries ${saved.tubes} tubes in ${saved.colors}`);
  expect(reaching.drawing === 3 && reaching.shownPoints === 4 && reaching.tubes === 0,
    "the tube being drawn shows reaching the mouse, where a click would lay its next point, before the click",
    `${reaching.drawing} points laid, ${reaching.shownPoints} shown, ${reaching.tubes} tubes in the design`);
  // Each open aims straight up again: the cursor's moves on the designer can turn the camera as the screen closes.
  must(node, "server tick freeze; wait 5t");
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 2], [8, 2]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  must(node, "wait 20t");
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 14], [8, 14]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const frozen = held(node);
  must(node, "server tick unfreeze; wait 5t");
  expect(frozen.tubes === 4, "with the game's ticks frozen, two edits 20 ticks apart are both saved",
    `the sign carries ${frozen.tubes} tubes after two more edits, 4 if both saved`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${x},${y + 1},${row}; wait 10t; `
    + `server tp @p ${x + 0.5} ${y} ${row + 5.5} 180 0; wait 40t`);
  screenshot(node, "designer-hung");
  must(node, "server time set noon");
}

// The start of the hint the designer gives for a point that would lay a tube along another (8668ae4).
const ALONG_HINT = "Too close along another tube";

// Tubes pressing into each other refused in the designer: a tube drawn across the grid; a second begun a pixel from
// it, with Shift, and reaching along it, its next point's marker dashed and the hint saying why, a click there laying
// nothing; then reaching across it, at a slant, laid, and finished, the two tubes crossing. Cancel leaves the sign as
// it was. Screenshotted refused and crossed.
function checkClash(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server time set midnight; server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x + 20, y, z - 56);
  if (opened.open !== true) {
    expect(false, "a blank sign opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; key down left.shift; wait 2t");
  clickPixels(node, [[4, 9]]);
  const along = hoverPixel(node, opened, [28, 9]);
  screenshot(node, "clash-refused");
  clickPixels(node, [[28, 9]]);
  const clicked = designer(node);
  must(node, "key up left.shift; wait 2t");
  const across = hoverPixel(node, opened, [16, 0]);
  clickPixels(node, [[16, 0]]);
  must(node, "key press enter; wait 3t");
  const crossed = designer(node);
  const [width, height] = opened.screen.split(",").map(Number);
  must(node, `cursor ${Math.floor(width / 2)},${height - 4}; wait 3t`);
  screenshot(node, "clash-crossed");
  clickButtons(node, "Cancel");
  must(node, "wait 5t");
  expect(along.said.startsWith(ALONG_HINT) && along.drawing === 1 && clicked.drawing === 1,
    "a tube reaching along another a pixel from it is refused, said why, and a click there lays nothing",
    `the hint says "${along.said}"; ${along.drawing} point drawn, ${clicked.drawing} after the click`);
  expect(!across.said.startsWith(ALONG_HINT) && crossed.tubes === 2 && crossed.points === 4,
    "the same tube reaching across the other at a slant is laid, and the two tubes cross",
    `the hint says "${across.said}"; ${crossed.tubes} tubes of ${crossed.points} points once finished`);
}
