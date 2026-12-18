// The designer's buttons, their icons and words measured centered on screenshots, and its views kept for review.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot } from "../shots.mjs";
import { readPng } from "../png.mjs";
import { SIGN } from "../items.mjs";
import { clickButtons, designer, hoverSize, openDesigner, pickSize } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "buttons-centered": { run: checkButtonsCentered,
    about: "every designer button's icon and words measured on screenshots, centered top to bottom, at GUI 2 and 3" },
  "designer-views": { run: checkDesignerViews,
    about: "the designer's canvas, size picker and Saved tab kept whole at GUI 2 and 3 for review" },
};

// The designer's views that show every button between them: the text tool in hand, its letters' buttons shown, with
// the effect menu open; the redstone menu open; the library open on Saved, its tabs and Save shown. Each opened by its
// buttons' labels, and shut by Escape, which shuts a menu, or by its button.
const BUTTON_VIEWS = [
  { name: "effects", open: ["Text", "Effect: Steady"], shut: (node) => must(node, "key press escape; wait 3t") },
  { name: "redstone", open: ["Always on"], shut: (node) => must(node, "key press escape; wait 3t") },
  { name: "library", open: ["Open", "Saved"], shut: (node) => clickButtons(node, "Open") },
];
// The designer's views kept whole for review (designer-views), each opened from the canvas and shut back to it, the
// mouse off every control but where a view puts it: the size picker's on a size of 8 × 6, too large for a sign.
const DESIGNER_VIEWS = [
  { name: "canvas", open: (node) => must(node, "cursor 1,1; wait 3t"), shut: () => {} },
  { name: "picker", open: (node) => hoverSize(node, "2 × 1", [8, 6]), shut: (node) => pickSize(node, [2, 1]) },
  { name: "saved", open: (node) => { clickButtons(node, "Open", "Saved"); must(node, "cursor 1,1; wait 3t"); },
    shut: (node) => clickButtons(node, "Open") },
];

// A button's face's units clear of its top and bottom where nothing it shows is drawn: its ink border, a selected
// one's rim and the bar of two along its foot.
const FACE_EDGE = 2;
const FACE_FOOT = 3;
// A label's capitals and their shadow, in units: 7 of the font's line and the shadow a unit under them.
const CAPITALS = 8;
// What a button's face shows inside its edges, in units from its left: all of it at least its inset from either side,
// an icon 10 units across, and words 3 units after it.
const FACE_INSET = 5;
const ICON_CELL = 10;
const ICON_GAP = 3;
// How far a unit's color, its pixels' mean, may stray from the face's, in any of red, green and blue, and still be
// face: up to 1.21.11 a screenshot is resampled even at its own size, which bleeds an edge up to 6 into the next
// unit's mean, while ink, a disabled button's shadow the faintest, lies 17 or more off.
const FACE_STRAY = 10;

/**
 * Every button of the designer measured on screenshots at GUI scales 2 and 3, in each of the views that show them
 * all: what it draws as many units clear of its top as of its bottom, its icon and its words each apart where it shows
 * both. Words are measured by their capitals and the shadow under them, so words with tails below the line, as in
 * Steady, have their capitals where words without tails stand.
 */
function checkButtonsCentered(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, z - 272).open !== true) {
    expect(false, "a blank Neon Sign opens the designer to measure its buttons", "not open");
    return;
  }
  const off = [];
  const measured = new Set();
  try {
    for (const gui of [2, 3]) {
      must(node, `option guiScale ${gui}; wait 5t`);
      for (const view of BUTTON_VIEWS) {
        clickButtons(node, ...view.open);
        must(node, "cursor 1,1; wait 3t");
        const report = designer(node);
        const shot = wholeFrame(node, `buttons-centered-${view.name}-gui-${gui}`);
        // The game reckons its screen a unit wider for a part of one left over.
        const whole = Math.ceil(shot.width / gui) === Number(report.screen.split(",")[0]);
        off.push(...(whole ? report.faces.split("|").flatMap((face) => faceOff(shot, gui, face))
          : [`a screenshot ${shot.width} wide, not the screen's ${report.screen} units at GUI scale ${gui}`]));
        report.faces.split("|").forEach((face) => measured.add(face.split(",").slice(5).join(",")));
        view.shut(node);
      }
    }
  } finally {
    send(node, "?option guiScale 0; wait 5t");
    send(node, "?close");
  }
  expect(off.length === 0, "every designer button's icon and words stand as many units clear of its top as of its "
    + "bottom, measured on screenshots at GUI scales 2 and 3",
  `${measured.size} buttons measured; ${off.join("; ") || "none off"}`);
}

/**
 * The last frame pixel for pixel, as its left and right halves, each kept as build/playtest/<node>/<name>-left.png and
 * -right.png: a screenshot keeps at most 1280 pixels across, so a frame up to 2560 wide is never scaled.
 */
function wholeFrame(node, name) {
  const [left, right] = [["left", "0,0,0.5,1"], ["right", "0.5,0,1,1"]].map(([side, crop]) => readPng(keepShot(node,
    `${name}-${side}`, must(node, `wait 5t; screenshot 1280 crop=${crop}`).file)));
  const rgb = (x, y) => (x < left.width ? left.rgb(x, y) : right.rgb(x - left.width, y));
  return { width: left.width + right.width, height: left.height, rgb };
}

/**
 * The designer's views kept whole at GUI scales 2 and 3, for a reviewer's eye (DESIGNER_VIEWS): the canvas with its
 * top bar and inspector, the size picker with a size too large under the mouse, and the library's Saved tab, each as
 * build/playtest/<node>/designer-views-<view>-gui-<scale>-left.png and -right.png. Judged by what the hint says in the
 * last two: the most blocks a sign may have, and how a design is saved.
 */
function checkDesignerViews(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, z - 280).open !== true) {
    expect(false, "a blank Neon Sign opens the designer to show its views", "not open");
    return;
  }
  const said = {};
  try {
    for (const gui of [2, 3]) {
      must(node, `option guiScale ${gui}; wait 5t`);
      for (const view of DESIGNER_VIEWS) {
        view.open(node);
        said[`${view.name} at ${gui}`] = designer(node).said;
        wholeFrame(node, `designer-views-${view.name}-gui-${gui}`);
        view.shut(node);
      }
    }
  } finally {
    send(node, "?option guiScale 0; wait 5t");
    send(node, "?close");
  }
  expect([2, 3].every((gui) => said[`picker at ${gui}`] === "At most 24 blocks"
    && said[`saved at ${gui}`]?.startsWith("Type a name and press Save.")),
  "the designer's views kept whole at GUI scales 2 and 3: a size too large under the mouse says the most blocks a sign "
    + "may have, and the Saved tab how a design is saved",
  Object.entries(said).map(([view, words]) => `${view}: ${words}`).join("; "));
}

// What is off center in a button's face on a screenshot so many pixels a unit, the face as the designer reports it:
// x,y,width,height, what it shows (icon, words or both) and its words.
function faceOff(shot, scale, face) {
  const [left, top, width, height, shows, ...words] = face.split(",");
  const box = [left, top, width, height].map(Number);
  const said = words.join(",");
  const parts = {
    icon: [["icon", FACE_INSET, box[2] - FACE_INSET]],
    words: [["words", FACE_INSET, box[2] - FACE_INSET]],
    both: [["icon", FACE_INSET, FACE_INSET + ICON_CELL], ["words", FACE_INSET + ICON_CELL + ICON_GAP,
      box[2] - FACE_INSET]],
  }[shows];
  return parts.flatMap(([part, from, to]) => {
    const ink = inkRows(shot, scale, box, from, to);
    const centered = ink && (part === "words" && /[gjpqy,;]/.test(said) ? ink[0] === (box[3] - CAPITALS) / 2
      : ink[0] === box[3] - 1 - ink[1]);
    return centered ? [] : [`${said}'s ${part} ${ink ? `${ink[0]} above, ${box[3] - 1 - ink[1]} below` : "unseen"}`];
  });
}

// The first and last units down a button's box, x,y,width,height, that something is drawn in between columns so far
// from its left, inside its top and bottom edges, on a screenshot so many pixels a unit: each unit its pixels' mean
// color, what differs from the face's, the one most there, by more than FACE_STRAY; none where nothing does.
function inkRows(shot, scale, [left, top, , height], from, to) {
  const rows = Array.from({ length: height - FACE_EDGE - FACE_FOOT }, (_, i) => top + FACE_EDGE + i);
  const means = rows.map((y) => Array.from({ length: to - from },
    (_, i) => unitColor(shot, scale, left + from + i, y)));
  const counts = new Map();
  means.flat().forEach((color) => counts.set(color.join(), (counts.get(color.join()) ?? 0) + 1));
  const face = [...counts].reduce((most, each) => (each[1] > most[1] ? each : most))[0].split(",").map(Number);
  const strays = (color) => color.some((channel, i) => Math.abs(channel - face[i]) > FACE_STRAY);
  const drawn = rows.filter((y, i) => means[i].some(strays));
  return drawn.length === 0 ? null : [drawn[0] - top, drawn.at(-1) - top];
}

// A unit's color on a screenshot so many pixels a unit: its pixels' mean red, green and blue, each rounded.
function unitColor(shot, scale, x, y) {
  const pixels = Array.from({ length: scale * scale },
    (_, i) => shot.rgb(x * scale + (i % scale), y * scale + Math.floor(i / scale)));
  return [16, 8, 0].map((shift) => Math.round(pixels.reduce((sum, rgb) => sum + ((rgb >> shift) & 255), 0)
    / pixels.length));
}
