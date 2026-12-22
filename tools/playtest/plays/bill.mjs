// The bill: what Done would take from a survival player, and what an edit gives back.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signOf } from "../items.mjs";
import { hangSquare, takeDown } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { clickButtons, clickOption, clickPixels, designer, openDesigner, overlaps } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  bill: { run: checkBill, about: "in survival the designer shows what Done would take, and what an edit gives back" },
};

/** A 2×1 sign with a short upright tube in each of the game's 16 dye colors, so its bill names every dye. */
const DYED = {
  width: 2, height: 1, backing: "none", tubes: [0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA,
    0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21]
    .map((color, i) => ({ points: [[1 + 2 * i, 2], [1 + 2 * i, 14]], closed: false, color })),
};

/** A 6×4 sign with two tubes zigzagging 100 points across it each, over 1000 blocks of tube in all. */
const ZIGZAG = {
  width: 6, height: 4, backing: "none", tubes: [0, 32].map((down) => ({ points: Array.from({ length: 100 }, (_, i) =>
    [i % 2 ? 94 : 2, 2 + down + Math.floor(i * 28 / 99)]), closed: false, color: PINK })),
};

/** A 2×1 sign on a board: a pink tube across its left block. */
const BOARD_SIGN = { width: 2, height: 1, backing: "board", tubes: [{ points: [[2, 8], [14, 8]], closed: false,
  color: PINK }] };

// The bill (docs/backlog/19-survival-bill.md), played in survival on a white wall: a blank sign opens the designer at
// 2 × 1, billed nothing until drawn on; a 24-pixel tube drawn bills two glass panes, one carried, and a pink dye,
// none carried, before the copper ingot the player carries, what they lack first, the hint naming the panes and how
// many more are needed; in
// creative there is no bill, the title back in its place. A hung sign on a board, edited in survival with the board
// turned off, gives back its two black concrete. A held sign in all 16 dye colors, cleared, gives back 17 kinds of
// item, more than fit at the smallest screen: at GUI scales 1 to 4 the icons drawn, and the count of the rest, stay on
// the screen and clear of every widget. A held 6 × 4 sign zigzagging over 1000 blocks of tube, cleared, gives back its
// panes in thousands. Screenshotted, then taken down.
function checkBill(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 160;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete`);
  try {
    billDrawn(node, x, y, row);
    billEdited(node, x, y, row);
    billCrowded(node, x, y, row);
    billThousands(node, x, y, row);
  } finally {
    must(node, "server gamemode creative @p");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 1]]]);
  }
}

// The bill of a blank sign drawn on in survival, and none in creative.
function billDrawn(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; server give @p minecraft:copper_ingot 1; `
    + "server give @p minecraft:glass_pane 1; wait 5t; select 0");
  const blank = openDesigner(node, x, y, row);
  if (blank.open !== true) {
    expect(false, "a blank Neon Sign used in the air in survival opens the designer", "not open");
    return;
  }
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const drawn = designer(node);
  const [left, top] = drawn.billAt.split(",").map(Number);
  must(node, `cursor ${left + 8},${top + 8}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "bill-survival");
  clickButtons(node, "Cancel");
  must(node, "server gamemode creative @p; wait 5t");
  const creative = openDesigner(node, x, y, row);
  const [titleLeft, titleRight] = (creative.title ?? "0,0").split(",").map(Number);
  must(node, "key press escape; wait 5t");
  expect(blank.bill === "" && drawn.bill === "glass_pane=2/1 pink_dye=1/1 copper_ingot=1"
    && hovered.said === "2 × Glass Pane: one for each block of tube; 1 more needed",
    "in survival the designer bills a blank 2 × 1 sign nothing until drawn on, then a 24-pixel tube two glass panes "
      + "and a dye, which the player lacks, first, then a copper ingot, naming what is missing",
    `blank: "${blank.bill}"; drawn: "${drawn.bill}"; the panes say "${hovered.said}"`);
  expect(creative.open === true && creative.bill === "" && titleRight > titleLeft,
    "in creative the designer shows no bill, the title in its place",
    `bill "${creative.bill}", the title from ${titleLeft} to ${titleRight}`);
}

// The bill of a hung board sign's edit in survival: nothing until the board is turned off, then its concrete back.
function billEdited(node, x, y, row) {
  hangSquare(node, BOARD_SIGN, x, y + 1, row);
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 0; wait 10t; `
    + `use ${x},${y + 1},${row + 1} sneak; wait 10t`);
  const opened = designer(node);
  if (opened.open !== true) {
    expect(false, "a sneak-use on a hung sign in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Board");
  clickOption(node, "No backing");
  const edited = designer(node);
  screenshot(node, "bill-edit");
  clickButtons(node, "No backing");
  clickOption(node, "Clear acrylic");
  const acrylic = designer(node);
  const [left, top] = (acrylic.billAt ?? "0,0").split(",").map(Number);
  must(node, `cursor ${left + 8},${top + 8}; wait 3t`);
  const panes = designer(node);
  screenshot(node, "bill-acrylic");
  clickButtons(node, "Cancel");
  expect(opened.fixed === true && opened.bill === "" && edited.backing === "none"
    && edited.bill === "black_concrete=+2",
    "an edit of a hung sign bills nothing until it changes, and taking its board away gives back two black concrete",
    `opened: fixed ${opened.fixed}, bill "${opened.bill}"; no backing: "${edited.bill}"`);
  expect(acrylic.backing === "acrylic" && acrylic.bill === "glass_pane=2/2 black_concrete=+2"
    && panes.said === "2 × Glass Pane: one for each block of tube and of acrylic; 2 more needed",
    "clear acrylic in its place bills a glass pane for each of the two blocks its panel reaches, the board given back",
    `acrylic: "${acrylic.bill}", the panes say "${panes.said}"`);
}

// A bill of more items than the span holds, at GUI scales 1 to 4: what is drawn stays clear of the widgets.
function billCrowded(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${signOf(node, DYED)} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a Neon Sign with a design used in the air in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Clear");
  const scales = [];
  for (const scale of [1, 2, 3, 4]) {
    must(node, `option guiScale ${scale}; wait 5t`);
    scales.push(`${scale}: ${billFits(node)}`);
    if (scale === 4) {
      screenshot(node, "bill-crowded");
    }
  }
  must(node, "option guiScale 0; wait 5t");
  const cleared = designer(node);
  clickButtons(node, "Cancel");
  const items = cleared.bill.split(" ");
  expect(items.length === 17 && items.every((item) => item.includes("=+")) && cleared.bill.includes("glass_pane=+12")
    && scales.every((line) => !line.includes("(does not fit)")),
    "clearing a sign in all 16 dye colors gives back each dye and its 12 glass panes; at GUI scales 1 to 4 the icons "
      + "drawn and the count of the rest stay on the screen, clear of every widget",
    `${items.length} items: "${cleared.bill}"; ${scales.join("; ")}`);
}

// A bill counting over 1000 of an item: a held sign of a long zigzag, cleared, gives its panes back.
function billThousands(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${signOf(node, ZIGZAG)} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a 6 × 4 Neon Sign used in the air in survival opens the designer", "not open");
    return;
  }
  clickButtons(node, "Clear");
  const cleared = designer(node);
  const [left, top] = cleared.billAt.split(",").map(Number);
  must(node, `cursor ${left + 8},${top + 8}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "bill-thousands");
  clickButtons(node, "Cancel");
  const panes = Number((/glass_pane=\+(\d+)/.exec(cleared.bill) ?? [])[1]);
  expect(panes >= 1000 && cleared.bill === `glass_pane=+${panes} magenta_dye=+1` && hovered.said === `${panes} × Glass `
    + "Pane given back",
    "clearing a sign of over 1000 blocks of tube gives back its panes, the hint saying how many in full",
    `"${cleared.bill}", the panes say "${hovered.said}"`);
}

// Where the open designer draws its bill, and whether it fits: on the screen, clear of every widget.
function billFits(node) {
  const shown = designer(node);
  const [left, top, step, drawn] = (shown.billAt || "0,0,0,0").split(",").map(Number);
  const more = drawn < shown.bill.split(" ").length ? 1 : 0;
  const box = [left, top, (drawn + more) * step - 2, 16];
  const [width] = shown.screen.split(",").map(Number);
  const hit = (must(node, "screen").rows ?? []).filter((row) => row.bounds && overlaps(box, row.bounds))
    .map((row) => row.label ?? row.kind);
  const fits = drawn > 0 && left >= 0 && box[0] + box[2] <= width && !hit.length;
  return `${drawn}${more ? " and a count of the rest" : ""} from ${left} to ${box[0] + box[2]} of ${width}`
    + `${hit.length ? `, over ${hit.join(", ")}` : ""}${fits ? "" : " (does not fit)"}`;
}
