// Drives the designer as a player would: opens it, reads its report, and clicks its buttons, menus, grid, swatches,
// size picker and fields.

import { readFileSync } from "node:fs";
import { join } from "node:path";
import { must, send } from "../blockpilot.mjs";
import { ROOT } from "../nodes.mjs";
import { MOD_ID } from "./items.mjs";

/**
 * The designer's words in a language, as Neon Art's language file gives them, alike on every node: a word by its name
 * under the designer's keys.
 */
export function designerWords(language) {
  const words = JSON.parse(readFileSync(join(ROOT, "neonart", "src", "generated", "1.21.1", "assets", MOD_ID, "lang",
    `${language}.json`), "utf8"));
  return (key) => words[`${MOD_ID}.designer.${key}`];
}

/** What Neon Art's Blockpilot command says of the open designer: where its grid and palette lie, what it holds. */
export function designer(node) {
  const [report] = send(node, "?neonart:designer");
  return report.ok === false ? { open: false, err: report.err } : report;
}

/** What Neon Art's Blockpilot command says of the design the sign in the main hand carries. */
export function held(node) {
  const [report] = send(node, "?neonart:held");
  return report;
}

/** Where a pixel of the open design lies on the screen, from the designer's report: pixels count up from the bottom. */
export function onGrid(report, [px, py]) {
  const [left, top] = report.grid.split(",").map(Number);
  const up = Number(report.pixels.split(",")[1]);
  return [left + px * report.scale, top + (up - py) * report.scale];
}

/** Clicks the designer's buttons by their labels, each in turn. */
export function clickButtons(node, ...labels) {
  for (const label of labels) {
    const rows = must(node, "screen").rows ?? [];
    const button = rows.find((row) => row.kind === "button" && row.label === label);
    if (!button) {
      const shown = rows.filter((row) => row.kind === "button").map((row) => row.label).join(", ");
      throw new Error(`no ${label} button on the screen, which shows ${shown || "none"}`);
    }
    must(node, `click ${button.key}; wait 3t`);
  }
}

/**
 * Clicks an option of the designer's open menu by its label: the last button of the label, as a menu's options come
 * after the button it opened from, which may show the same.
 */
export function clickOption(node, label) {
  must(node, `click ${menuOption(node, label).key}; wait 3t`);
}

/** Puts the mouse on the open menu's option with a label and reads the designer, the hint saying what it does. */
export function hoverOption(node, label) {
  const [left, top, across, up] = menuOption(node, label).bounds;
  must(node, `cursor ${left + Math.floor(across / 2)},${top + Math.floor(up / 2)}; wait 3t`);
  return designer(node);
}

// The open menu's option with a label: the last button with it, as the menu is added after its own button.
function menuOption(node, label) {
  const rows = must(node, "screen").rows ?? [];
  const option = rows.filter((row) => row.kind === "button" && row.label === label).at(-1);
  if (!option) {
    throw new Error(`no ${label} option on the screen, which shows ${rows.map((row) => row.label).join(", ")}`);
  }
  return option;
}

/** Presses Tab until the designer's hint names a control, 40 times at most: how many it took, or 0 if it never did. */
export function tabTo(node, name) {
  for (let tabs = 1; tabs <= 40; tabs++) {
    must(node, "key press tab; wait 2t");
    if (designer(node).said.startsWith(name)) {
      return tabs;
    }
  }
  return 0;
}

/** Clicks the designer's grid at pixels of the design, each in turn. */
export function clickPixels(node, points) {
  const report = designer(node);
  for (const point of points) {
    must(node, `click ${onGrid(report, point).join(",")}; wait 3t`);
  }
}

/**
 * The platform's shortcut modifier as the game names it: Cmd (the game's left.win) on a Mac, Ctrl elsewhere. A chord
 * with it presses keys by the game's names, their places on a US keyboard, while the designer reads the letter the
 * host's layout types: `z` undoes only where the layout types Z at the US Z (US and UK; not German or French).
 */
export const SHORTCUT = process.platform === "darwin" ? "left.win" : "left.control";

/** Opens the designer for the sign in hand by using it in the air, looking straight up; what it then reports. */
export function openDesigner(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 -90; wait 5t; mouse click right; wait 10t`);
  return designer(node);
}

/** Whether two boxes on the screen, each as [left, top, across, up], overlap. */
export function overlaps(a, b) {
  return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
}

// The palette's swatches to a row, as DesignerLayout lays them, and those the checks pick by their place in it.
const SWATCHES_ACROSS = 3;
export const RED_SWATCH = 1;
export const GREEN_SWATCH = 6;
export const CYAN_SWATCH = 8;
export const BLUE_SWATCH = 9;

/** Clicks one of the open designer's swatches, by its place in the palette. */
export function clickSwatch(node, report, index) {
  must(node, `click ${swatchMiddle(report, index)}; wait 3t`);
}

/** The middle of one of the open designer's swatches, by its place in the palette, as x,y. */
export function swatchMiddle(report, index) {
  const [left, top] = report.palette.split(",").map(Number);
  const half = Math.floor((report.step - 2) / 2);
  return `${left + (index % SWATCHES_ACROSS) * report.step + half},`
    + `${top + Math.floor(index / SWATCHES_ACROSS) * report.step + half}`;
}

/** Picks a size from the open size picker. */
export function pickSize(node, [across, up]) {
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}; wait 3t`);
}

/** Picks a size for the open designer from its size picker, opened by the size button showing the size it has now. */
export function sizeTo(node, now, [across, up]) {
  clickButtons(node, now);
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  must(node, `click ${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}; wait 3t`);
  return designer(node);
}

/**
 * Opens the size picker from its button, labeled with the size now, and puts the mouse on a size: the designer read
 * there, and the place, to click.
 */
export function hoverSize(node, now, [across, up]) {
  clickButtons(node, now);
  const [left, top, cell] = designer(node).picker.split(",").map(Number);
  const at = `${left + (across - 0.5) * cell},${top + (up - 0.5) * cell}`;
  must(node, `cursor ${at}; wait 3t`);
  return { shown: designer(node), at };
}

/** Types into one of the open designer's fields, by its label, clearing what it held first: up to 40 letters. */
export function typeField(node, label, text) {
  const rows = must(node, "screen").rows ?? [];
  // A field before a button of the same label.
  const field = rows.find((one) => one.label === label && one.kind === "text")
    ?? rows.find((one) => one.label === label);
  if (!field) {
    throw new Error(`no ${label} field among ${rows.map((one) => `${one.kind}:${one.label}`).join(", ")}`);
  }
  must(node, `click ${field.key}; wait 2t; key press end; ${"key press backspace; ".repeat(40)}type ${text}; wait 3t`);
  return designer(node);
}

/** Moves the mouse over a pixel of the open designer's grid: what the designer says then. */
export function hoverPixel(node, report, point) {
  must(node, `cursor ${onGrid(report, point).join(",")}; wait 3t`);
  return designer(node);
}

/** The middle of a design's card in the library panel, by its place among those listed, as the report has it. */
export function cellMiddle(report, index) {
  const [left, top, card, scroll, , across, stepX, stepY] = report.libraryPanel.split(",").map(Number);
  const row = Math.floor(index / across) - scroll;
  return `${left + (index % across) * stepX + Math.floor(card / 2)},${top + row * stepY + Math.floor(stepY / 2)}`;
}
