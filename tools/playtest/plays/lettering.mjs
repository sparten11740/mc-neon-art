// The designer's text tool (F07, F21): OPEN and two lines typed on the board, set and refused.

import { must, mustAll, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot, screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { placed, takeDown } from "../sign.mjs";
import {
  clickButtons, clickOption, clickPixels, clickSwatch, designer, held, hoverPixel, hoverSize, onGrid, openDesigner,
  RED_SWATCH, SHORTCUT, sizeTo,
} from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  lettering: { run: checkLettering, about: "the text tool; OPEN and two lines typed on the board, set and refused" },
};

/**
 * The text tool's preview with Shift held and the mouse a quarter of a GUI unit past the middle of pixel 20 across, at
 * the first GUI scale giving the open design an odd number of GUI units a pixel: there that middle falls between two
 * units, so the mouse rounded down to a unit lies before it and the mouse as a click gets it past it. What the
 * designer says then, with the GUI scale and the units a pixel; GUI scale 0 if none is odd.
 */
function fineBetweenUnits(node) {
  for (const gui of [3, 1, 2, 4]) {
    must(node, `option guiScale ${gui}; wait 5t`);
    const report = designer(node);
    if (report.scale % 2 === 1) {
      const [left, top] = report.grid.split(",").map(Number);
      const up = Number(report.pixels.split(",")[1]);
      const at = [left + 20.5 * report.scale + 0.25, top + (up - 12) * report.scale];
      // Asked in the same script: Blockpilot lets a held key go as the script that held it ends.
      const shown = must(node, `key down left.shift; cursor ${at.join(",")}; wait 3t; neonart:designer`);
      must(node, "option guiScale 0; wait 5t");
      return { gui, scale: report.scale, shown };
    }
  }
  must(node, "option guiScale 0; wait 5t");
  return { gui: 0, scale: 0, shown: {} };
}

// The text tool (F07, F21), at midnight on a white wall, at GUI scale 2: a blank Neon Sign used in the air opens the
// designer, made 3 × 1 by the size picker, the next tube neon red. The rail's Text takes up the text tool; the mouse
// over the grid marks where a click puts a caret, a pixel in from the grid's top so no tube is cut, and a click puts it
// there. "opn" is typed on the board, then "_e" before its last letter, the "_" kept out as the Tube style hasn't it,
// so the board shows OPEN lit, but nothing is set until Escape sets it whole, undone in one step. Letters made 20
// pixels high, taller than the grid, are fitted to 16 as a click puts the caret. Script, at its smallest 24, leaves the
// hint be, its lowercase fitting one block, its caret, a line taller than the board, cut at the board's bottom; "ace"
// typed there fits the grid, its caret on the board after it, cut at an edge, and is taken back. Back with Capitals,
// made 20 again, the hint says to make them smaller before anything is typed. Typed at 20, what is typed shows unlit,
// the hint saying why. Taking up Draw leaves it waiting, unlit, the hint saying it wasn't placed, and Done asks before
// saving without it. Back with Text, Escape keeps it, a second throws it away. With Shift held, the caret's mark snaps
// where a click would, the mouse a quarter of a GUI unit past a pixel's middle. A second sign, made 3 × 2, takes JOE'S
// typed at 16 pixels, red as it is wider than the grid, the - button restyling it live to 10 so it fits; a click lower
// sets it and puts the caret there, and BAR and a heart typed at 8 are set by Escape. Then A, Enter and B type two
// lines, which the shortcut's Z throws away, the history left be. Done saves each, and both hang on the wall, lit.
// Screenshotted typing, fitted, Script on one block and typed there, refused, waiting, red, the two lines, and hung.
function checkLettering(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 112;
  must(node, `server fill ${x - 8} ${y} ${row} ${x + 8} ${y + 5} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; server item replace entity @p hotbar.1 with ${SIGN}; `
    + `server item replace entity @p hotbar.2 with ${SIGN}; wait 5t; select 0; option guiScale 2; wait 5t`);
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", "not open");
    return;
  }
  const sized = sizeTo(node, "2 × 1", [3, 1]);
  clickSwatch(node, sized, RED_SWATCH);
  clickButtons(node, "Text");
  const hovering = hoverPixel(node, sized, [4, 16]);
  clickPixels(node, [[4, 16]]);
  const caret = designer(node);
  must(node, "type opn; key press left; type _e; wait 3t");
  const typed = designer(node);
  screenshot(node, "lettering-typing");
  must(node, "wait 10t"); // past the pause typing waits for before its line is read out
  const readOut = designer(node);
  must(node, "key press escape; wait 3t");
  const set = designer(node);
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  clickButtons(node, "Larger letters", "Larger letters");
  clickPixels(node, [[4, 16]]);
  const fitted = designer(node);
  screenshot(node, "lettering-fitted");
  clickButtons(node, "Font: Capitals");
  clickOption(node, "Font: Script");
  must(node, "wait 70t"); // past the font's raising, said 3 seconds
  const scriptOnOne = hoverPixel(node, sized, [4, 16]);
  // the caret put again where it stands, then "ace" typed after it, each shot in the caret's first shown second
  const shotOnOne = caretShot(node, `click ${onGrid(designer(node), [4, 16]).join(",")}`, "lettering-script-one-block");
  const shotTyped = caretShot(node, "type ace", "lettering-script-typed");
  const scriptTyped = designer(node);
  must(node, "key press backspace; key press backspace; key press backspace; wait 3t");
  clickButtons(node, "Font: Script");
  clickOption(node, "Font: Capitals");
  clickButtons(node, "Larger letters");
  const tooTall = hoverPixel(node, sized, [4, 16]);
  must(node, "type a; wait 3t");
  const refused = designer(node);
  screenshot(node, "lettering-refused");
  clickButtons(node, "Draw");
  const waiting = designer(node);
  screenshot(node, "lettering-waiting");
  clickButtons(node, "Done");
  const asked = designer(node);
  clickButtons(node, "Text");
  must(node, "key press escape; wait 3t");
  const kept = designer(node);
  must(node, "key press escape; wait 3t");
  const dropped = designer(node);
  const shrinking = hoverSize(node, "3 × 1", [1, 1]);
  must(node, `click ${shrinking.at}; wait 3t`);
  const shrunk = designer(node);
  clickButtons(node, "Undo");
  const regrown = designer(node);
  clickButtons(node, "Smaller letters", "Smaller letters");
  const fine = fineBetweenUnits(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const first = held(node);
  expect(sized.pixels === "48,16" && hovering.tool === "text" && hovering.lettering === "4,15,caret"
    && caret.typing === "4,15,0,0",
  "the rail's Text takes up the text tool, the mouse over the grid marks where a click puts a caret, a pixel in from "
      + "the grid's top, and a click puts it there",
  `${sized.pixels} pixels; ${hovering.tool} tool, the mark at ${hovering.lettering || "none"}; the caret at `
      + `${caret.typing || "none"}`);
  expect(typed.line === "open" && typed.typing === "4,15,0,3" && typed.lettering === "4,15,set" && typed.tubes === 0
    && set.tubes === 5 && set.typing === "" && undone.tubes === 0 && first.tubes === 5,
  "what is typed shows on the board, kept to the style, the caret where it was, set by Escape whole, undone in one "
      + "step, which Done saves",
  `"${typed.line}", the caret at ${typed.typing || "none"}, ${typed.lettering || "no fit"}, ${typed.tubes} tubes `
      + `while typed; ${set.tubes} after Escape, ${undone.tubes} after Undo; the sign carries ${first.tubes}`);
  expect(readOut.narrations > caret.narrations && readOut.narrated === "Typed: open. Caret after 3 of 4 characters",
    "the line typed read out once typing pauses, with where the caret stands in it, as the game's fields are read",
    `${readOut.narrations - caret.narrations} times since the click, last "${readOut.narrated || "nothing"}"`);
  expect(fitted.letters === 16 && fitted.typing === "4,16,0,0",
    "letters made taller than the grid are fitted to it as a click puts the caret, before anything is typed",
    `${fitted.letters} pixels high, the caret at ${fitted.typing || "none"}`);
  expect(scriptOnOne.font === "script" && scriptOnOne.letters === 24 && scriptOnOne.typing !== ""
    && !scriptOnOne.said.startsWith("A line is too tall")
    && tooTall.font === "tube" && tooTall.letters === 20 && tooTall.typing !== ""
    && tooTall.said.startsWith("A line is too tall for the grid"),
  "with nothing typed, the hint tells letters too tall for one block: not Script's at 24, whose lowercase fits, but "
    + "Capitals' at 20, to make them smaller",
  `${scriptOnOne.font} at ${scriptOnOne.letters}: "${scriptOnOne.said}"; ${tooTall.font} at ${tooTall.letters}: `
    + `"${tooTall.said}"`);
  const oneBlock = caretOnBoard(scriptOnOne);
  const typedScript = caretOnBoard(scriptTyped);
  expect(!oneBlock.stub && oneBlock.from >= oneBlock.top && oneBlock.to === oneBlock.bottom && oneBlock.on
    && scriptTyped.line === "ace" && !/,(off_grid|past_limits)$/.test(scriptTyped.lettering) && !typedScript.stub
    && typedScript.on && typedScript.x > oneBlock.x
    && (typedScript.from === typedScript.top || typedScript.to === typedScript.bottom)
    && [shotOnOne, shotTyped].every((caret) => caret !== "" && !caret.endsWith(",off")),
  "Script's caret on one block, a line taller than the board, is cut at its bottom, never running past it, and "
    + "lowercase typed there fits the grid, its caret on the board after it, cut at an edge; shown in both shots",
  `the board from ${oneBlock.top} to ${oneBlock.bottom}: the caret ${scriptOnOne.caret || "none"}; `
    + `"${scriptTyped.line}" typed: ${scriptTyped.lettering || "none"}, the caret ${scriptTyped.caret || "none"}; `
    + `in the shots ${shotOnOne || "none"} and ${shotTyped || "none"}`);
  expect(refused.letters === 20 && refused.lettering === "4,16,off_grid"
    && refused.said.startsWith("A line is too tall for the grid") && kept.typing !== "" && kept.tubes === 5
    && dropped.typing === "" && dropped.tubes === 5,
  "letters taller than the grid show refused, the hint saying why; Escape keeps them, a second throws them away",
  `${refused.letters} pixels high: ${refused.lettering || "none"}; the hint says "${refused.said}"; after Escape `
      + `typing at ${kept.typing || "none"} with ${kept.tubes} tubes; after another ${dropped.typing || "none"}, `
      + `${dropped.tubes} tubes`);
  expect(waiting.tool === "draw" && waiting.typing === "" && waiting.lettering === "4,16,off_grid"
    && waiting.said.startsWith("Text not placed: larger than the grid") && asked.open === true
    && asked.said.startsWith("The text isn't placed. Press Done again") && asked.tubes === 5,
  "taking up Draw leaves refused text waiting, the hint saying it wasn't placed, and Done asks before saving "
      + "without it",
  `${waiting.tool} tool, waiting at ${waiting.lettering || "none"}, typing ${waiting.typing || "none"}, the hint `
      + `"${waiting.said}"; after Done ${asked.open ? "open" : "closed"}, "${asked.said}", ${asked.tubes} tubes`);
  expect(shrinking.shown.said.startsWith("1 × 1 drops") && shrunk.tubes < 5 && shrunk.pixels === "16,16"
    && shrunk.said.includes("didn't fit the new size; Undo brings") && regrown.tubes === 5
    && regrown.pixels === "48,16",
  "a smaller size under the mouse in the picker says what it drops, and once picked the hint says so and Undo "
    + "brings the tubes back",
  `under the mouse: "${shrinking.shown.said}"; picked: ${shrunk.pixels} pixels, ${shrunk.tubes} tubes, `
    + `"${shrunk.said}"; after Undo ${regrown.pixels} with ${regrown.tubes}`);
  expect(fine.shown.lettering?.startsWith("21,13,") === true,
    "with Shift, the caret's mark snaps where a click would, the mouse between GUI units",
    `GUI scale ${fine.gui}, ${fine.scale} units a pixel: the mark at ${fine.shown.lettering || "none"} for the `
      + "mouse just past the middle of pixel 20");
  must(node, "select 1");
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a second blank Neon Sign opens the designer", "not open");
    return;
  }
  const tall = sizeTo(node, "2 × 1", [3, 2]);
  clickButtons(node, "Larger letters");
  clickPixels(node, [[4, 28]]);
  must(node, "type JOE'S; wait 3t");
  const red = designer(node);
  screenshot(node, "lettering-red");
  clickButtons(node, "Smaller letters", "Smaller letters");
  const restyled = designer(node);
  clickPixels(node, [[4, 12]]);
  const joes = designer(node);
  clickButtons(node, "Smaller letters");
  must(node, "type BAR <3; wait 3t; key press escape; wait 3t");
  const named = designer(node);
  screenshot(node, "lettering-two-lines");
  clickPixels(node, [[32, 28]]);
  must(node, "type A; key press enter; type B; wait 3t");
  const lines = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const thrown = designer(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const second = held(node);
  expect(tall.pixels === "48,32" && red.letters === 16 && red.lettering === "4,28,off_grid"
    && restyled.letters === 10 && restyled.lettering === "4,28,set" && restyled.typing === "4,28,0,5",
  "JOE'S typed at 16 pixels shows red, and the - button restyles it live to 10, where it fits",
  `${tall.pixels} pixels; at ${red.letters}: ${red.lettering || "none"}; at ${restyled.letters}: `
      + `${restyled.lettering || "none"}, the caret at ${restyled.typing || "none"}`);
  expect(joes.tubes === 6 && joes.typing === "4,12,0,0" && named.letters === 8 && named.tubes === 6 + 7
    && named.typing === "" && second.tubes === 13,
  "a click lower sets JOE'S and puts the caret there, and BAR and a heart typed at 8 are set by Escape and saved",
  `${joes.tubes} tubes after the click, the caret at ${joes.typing || "none"}; ${named.letters} pixels high, `
      + `${named.tubes} tubes set (13 for six and seven); the sign carries ${second.tubes}`);
  expect(lines.line === "A\nB" && lines.typing.endsWith(",1,1") && thrown.typing === "" && thrown.line === ""
    && thrown.tubes === 13,
  "Enter starts a second line, and the shortcut's Z throws the typing away, the history left be",
  `"${lines.line}", the caret at ${lines.typing || "none"}; then ${thrown.typing || "no typing"}, `
      + `${thrown.tubes} tubes`);
  must(node, "select 2");
  if (openDesigner(node, x, y, row).open !== true) {
    expect(false, "a third blank Neon Sign opens the designer", "not open");
    return;
  }
  const wide = sizeTo(node, "2 × 1", [5, 2]);
  clickButtons(node, "Font: Capitals");
  clickOption(node, "Font: Script");
  const script = designer(node);
  clickPixels(node, [[4, 28]]);
  must(node, "type Bar bar; wait 3t");
  const wider = designer(node);
  must(node, "key press backspace; key press backspace; key press backspace; key press backspace; wait 3t");
  const bar = designer(node);
  screenshot(node, "lettering-script");
  must(node, "key press escape; wait 3t");
  const scripted = designer(node);
  clickButtons(node, "Font: Script");
  clickOption(node, "Font: Capitals");
  const capitals = designer(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const third = held(node);
  expect(wide.pixels === "80,32" && script.font === "script" && script.letters === 24
    && script.said === "Script starts at 24 px" && script.tool === "text",
  "the Font menu's Script takes up the text tool and raises 12-pixel letters to its smallest, 24, the hint saying so",
  `${wide.pixels} pixels; ${script.font} at ${script.letters} pixels, ${script.tool} tool, the hint "${script.said}"`);
  expect(wider.lettering.endsWith(",off_grid")
    && wider.said.startsWith("A line is too wide, even at this font's smallest"),
  "Bar bar in Script runs off the sign's side, the hint saying a line is too wide even at the font's smallest",
  `${wider.lettering || "no fit"}; the hint "${wider.said}"`);
  expect(bar.line === "Bar" && bar.lettering.endsWith(",set") && scripted.tubes === 3 && scripted.typing === ""
    && capitals.font === "tube" && capitals.letters === 12 && third.tubes === 3,
  "Bar typed in Script sets as its three welded tubes, and Capitals again brings back 12 pixels; Done saves it",
  `"${bar.line}" ${bar.lettering || "no fit"}; ${scripted.tubes} tubes after Escape; then ${capitals.font} at `
      + `${capitals.letters}; the sign carries ${third.tubes}`);
  for (const [slot, left, up] of [[0, x - 4, y + 3], [1, x + 2, y + 1], [2, x + 2, y + 4]]) {
    must(node, `select ${slot}; server tp @p ${left + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${left},${up},${row}; `
      + "wait 10t");
  }
  const hung = [placed(node, [x - 4, y + 3, row + 1]), placed(node, [x + 2, y + 1, row + 1]),
    placed(node, [x + 2, y + 4, row + 1])];
  must(node, `server tp @p ${x + 0.5} ${y + 1} ${row + 8.5} 180 0; wait 40t`);
  screenshot(node, "lettering-hung");
  expect(hung.every((one) => one.sign === true), "the three lettered signs hang on the wall",
    hung.map((one) => (one.sign ? "hung" : "not hung")).join(", "));
  must(node, "server time set noon");
  // Taken down, as it stands in far-detail's line of sight from its farthest.
  takeDown(node, [[[x - 8, y, row], [x + 8, y + 5, row + 1]]]);
}

// The board's top and bottom on the screen, from a designer's report, and its caret's place across, top and bottom
// there, whether it lies across the board, and whether it is the stub at the board's edge; NaN for a caret not drawn.
function caretOnBoard(report) {
  const [left, top] = report.grid.split(",").map(Number);
  const [across, up] = report.pixels.split(",").map(Number);
  const [x, from, to, stub] = (report.caret ?? "").split(",");
  const on = Number(x) >= left && Number(x) < left + across * report.scale;
  return { top, bottom: top + up * report.scale, x: Number(x), from: Number(from), to: Number(to), on,
    stub: stub === "stub" };
}

// A screenshot kept under a name, taken in one run of commands with what puts the caret, a click or keys, so it falls
// in the caret's first shown second however long the commands between take; the caret reported just before it.
function caretShot(node, commands, name) {
  const replies = mustAll(node, `${commands}; wait 3t; neonart:designer; screenshot 1280`);
  keepShot(node, name, replies.find((reply) => reply.file)?.file);
  return replies.find((reply) => "caret" in reply)?.caret ?? "";
}
