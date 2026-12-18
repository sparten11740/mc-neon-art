// The designer's shapes panel: every frame and three symbols placed and recolored.

import { must, mustAll, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot, screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import {
  BLUE_SWATCH, clickButtons, clickPixels, clickSwatch, designer, held, hoverPixel, onGrid, openDesigner,
} from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  shapes: { run: checkShapes, about: "the shapes panel; every frame and three symbols placed and recolored" },
};

// The shapes the shapes check places, in its boxes' order: every frame, then three symbols; and those that place more
// tubes than one.
const SHAPES_PLACED = ["rectangle", "rounded_rectangle", "double_rectangle", "circle", "oval", "hexagon", "diamond",
  "octagon", "banner", "speech_bubble", "heart", "star", "arrow"];
const SHAPE_TUBES = { double_rectangle: 2, arrow: 2 };

/** The middle of a shape's cell in the open designer's shapes panel, x,y, as Neon Art's Blockpilot command says. */
function shapeCell(node, name) {
  const report = must(node, `neonart:shape ${name}`);
  if (report.open !== true) {
    throw new Error(`the shapes panel is shut, looking for the ${name}`);
  }
  return report.at;
}

/**
 * Picks each of the shapes from the panel and drags its box on the open designer's 8 × 3 grid, 12 pixels a side, eight
 * to a row from the top left, each in a swatch of its own (skipping blue), the arrow dragged leftward: what went
 * otherwise than placed, and the arrow's head as placed.
 */
function placeShapes(node, sized) {
  const missed = [];
  let tubes = 0;
  let arrowHead = "";
  for (const [i, name] of SHAPES_PLACED.entries()) {
    clickSwatch(node, sized, i < BLUE_SWATCH ? i : i + 1);
    clickButtons(node, "Shapes");
    must(node, `click ${shapeCell(node, name)}; wait 3t`);
    const [left, top] = [(i % 8) * 16, 48 - Math.floor(i / 8) * 16];
    const box = name === "arrow" ? [[left + 12, top], [left, top - 12]] : [[left, top], [left + 12, top - 12]];
    must(node, `drag left ${box.map((corner) => onGrid(sized, corner).join(",")).join(" ")} 10t; wait 3t`);
    const shown = designer(node);
    tubes += SHAPE_TUBES[name] ?? 1;
    if (shown.tubes !== tubes || shown.holding !== name || shown.tool !== "shape") {
      missed.push(`${name}: ${shown.tubes} tubes holding ${shown.holding} with ${shown.tool}`);
    }
    arrowHead = name === "arrow" ? shown.shape : arrowHead;
  }
  return { missed, tubes, arrowHead };
}

// The shapes panel (F06), at midnight on a white wall: a blank Neon Sign used in the air opens the designer, made 8 × 3
// by the size picker. The Shapes button opens the panel over the grid, each shape a glowing picture in the next tube's
// look, and the mouse resting on the heart says its name in the hint; a swatch and Bold picked with it open leave it
// open, its pictures painted again in the look. Every frame, then the heart, the star and the
// arrow, picked from the panel and placed by dragging a box, each in a swatch of its own, the arrow dragged leftward
// so it points left; the arrow undone in one step and redone. A plain click places the star a block across, centered
// where clicked. In Edit, the rectangle and the heart selected and recolored blue, the heart showing its handles while
// the mouse is on the stage and brackets while it is at the palette. Done saves every tube into the sign, which then
// hangs on the wall. Screenshotted with the panel open, in the first look and in blue and bold, with the shapes placed,
// the heart selected in blue and in warm white, each with the mouse at the palette and on the stage, and hung.
function checkShapes(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 88;
  must(node, `server fill ${x - 8} ${y} ${row} ${x + 8} ${y + 5} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  clickButtons(node, "2 × 1");
  const [pickerLeft, pickerTop, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${pickerLeft + 7.5 * cell},${pickerTop + 2.5 * cell}; wait 3t`);
  const sized = designer(node);
  clickButtons(node, "Shapes");
  const panel = designer(node);
  must(node, `cursor ${shapeCell(node, "heart")}; wait 3t`);
  const named = designer(node);
  screenshot(node, "shapes-panel");
  clickSwatch(node, sized, BLUE_SWATCH);
  clickButtons(node, "Bold");
  const restyled = designer(node);
  screenshot(node, "shapes-panel-blue");
  clickButtons(node, "Regular");
  must(node, "key press escape; wait 3t");
  const shut = designer(node);
  expect(sized.pixels === "128,48" && panel.shapes !== "" && named.said === "Heart" && shut.shapes === "",
    "the Shapes button opens the panel over an 8 × 3 design, the hint naming the shape under the mouse, and Escape "
      + "shuts it",
    `${sized.pixels} pixels; the panel at ${panel.shapes || "none"}; the hint on the heart says "${named.said}"; `
      + `after Escape the panel is ${shut.shapes ? "open" : "shut"}`);
  expect(restyled.shapes !== "" && restyled.color === "#2E6BFF" && restyled.thickness === "bold",
    "a swatch and a thickness picked with the panel open leave it open, its pictures in the look",
    `the panel ${restyled.shapes ? "open" : "shut"}, the look ${restyled.color} ${restyled.thickness}`);
  const { missed, tubes, arrowHead } = placeShapes(node, sized);
  const arrowTip = arrowHead.split(" ")[1] ?? "";
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  expect(missed.length === 0 && arrowTip.startsWith("64,") && undone.tubes === tubes - 2,
    "every frame and three symbols are picked from the panel and placed by a dragged box, each its tubes, the arrow "
      + "pointing the way it was dragged and undone in one step",
    `${missed.join("; ") || `all ${SHAPES_PLACED.length} placed, ${tubes} tubes`}; the arrow's tip at ${arrowTip} `
      + `(64 for the box's left); Undo leaves ${undone.tubes}`);
  clickButtons(node, "Shapes");
  must(node, `click ${shapeCell(node, "star")}; wait 3t`);
  clickPixels(node, [[104, 24]]);
  const clicked = designer(node);
  const across = (clicked.shape ?? "").split(" ").filter((at) => /^\d+,\d+$/.test(at))
    .map((at) => Number(at.split(",")[0]));
  const [from, to] = [Math.min(...across), Math.max(...across)];
  expect(clicked.tubes === tubes + 1 && clicked.holding === "star" && to - from <= 16 && to - from >= 12
    && Math.abs((from + to) / 2 - 104) <= 1,
  "a plain click places the star a block across, centered where clicked",
  `${clicked.tubes - tubes} tube placed holding ${clicked.holding}, across ${from} to ${to} for a click at 104`);
  clickButtons(node, "Edit");
  clickPixels(node, [[0, 42]]);
  clickSwatch(node, sized, BLUE_SWATCH);
  // The heart's tip, the bottom middle of the third box of the second row; the heart the twelfth tube.
  const hovering = hoverPixel(node, sized, [38, 20]);
  clickPixels(node, [[38, 20]]);
  const heart = designer(node);
  clickSwatch(node, sized, BLUE_SWATCH);
  const bracketed = designer(node);
  screenshot(node, "shapes-placed");
  // The mouse on the stage, on no tube: low in the empty bottom row (a pixel's y counts up from the grid's foot).
  const handled = hoverPixel(node, sized, [60, 8]);
  screenshot(node, "shapes-placed-handles");
  // The heart's tip held and pulled down, read and shot while held, then taken back by Escape and let go, as it lies
  // off the snap it would move to: in one script, as Blockpilot lets a held button go as the script that held it ends.
  const pulled = mustAll(node, `cursor ${onGrid(sized, [38, 20]).join(",")}; wait 3t; mouse down left; wait 3t; `
    + `cursor ${onGrid(sized, [38, 16]).join(",")}; wait 5t; neonart:designer; screenshot 1280; key press escape; `
    + "wait 3t; mouse up left; wait 3t");
  const pulling = pulled.find((reply) => "marked" in reply) ?? {};
  keepShot(node, "shapes-dragging", pulled.find((reply) => reply.file)?.file);
  const letGo = designer(node);
  // The heart in warm white, near its handles' spark, so only their outlines tell its smooth points; then blue again.
  clickSwatch(node, sized, 0);
  screenshot(node, "shapes-placed-warm");
  hoverPixel(node, sized, [60, 8]);
  screenshot(node, "shapes-placed-warm-handles");
  clickSwatch(node, sized, BLUE_SWATCH);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const saved = held(node);
  const colors = (saved.colors ?? "").split(",");
  expect(bracketed.marked === "brackets" && handled.marked === "handles" && handled.hoveredTube === -1,
    "the heart selected shows its handles while the mouse is on the stage, and brackets once it is at the palette",
    `at the palette ${bracketed.marked || "none"}, on the stage ${handled.marked || "none"} over tube `
      + `${handled.hoveredTube}`);
  expect(pulling.marked === "dragged" && pulling.hoveredTube === -1 && letGo.marked === "handles"
    && letGo.shape === handled.shape,
  "while a point of the heart is dragged only its handle shows, and every handle once Escape takes it back",
  `dragging ${pulling.marked || "none"} over tube ${pulling.hoveredTube}, let go ${letGo.marked || "none"}, the points `
      + `${letGo.shape === handled.shape ? "as before" : "moved"}`);
  expect((handled.said ?? "").startsWith("Drag it or its points"),
    "with a tube selected, Edit's hint says what can be done to it, not how to select one",
    `the hint says "${handled.said}"`);
  expect(hovering.hoveredTube === 11 && hovering.selected === 0,
    "in Edit the tube a click would select is marked under the mouse before the click",
    `the heart's tip under the mouse marks tube ${hovering.hoveredTube}, tube ${hovering.selected} still selected`);
  expect(saved.tubes === tubes + 1 && heart.selected === 11 && colors[0] === "#2E6BFF" && colors[11] === "#2E6BFF"
    && new Set(colors).size >= 12,
  "in Edit the rectangle and the heart are selected and recolored blue, and Done saves every shape into the sign",
  `the sign carries ${saved.tubes} tubes in ${new Set(colors).size} colors, the first ${colors[0]}, the twelfth `
      + `${colors[11]} (tube ${heart.selected} selected on the heart)`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t; use ${x},${y + 1},${row}; wait 10t; `
    + `server tp @p ${x + 0.5} ${y + 1} ${row + 8.5} 180 0; wait 40t`);
  screenshot(node, "shapes-hung");
  must(node, "server time set noon");
}
