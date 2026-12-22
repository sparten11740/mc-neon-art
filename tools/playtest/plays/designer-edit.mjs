// The designer's size picker, editing tools, look, keyboard and GUI scales, and several tubes selected.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import {
  clickButtons, clickOption, clickPixels, clickSwatch, designer, designerWords, GREEN_SWATCH, held, onGrid,
  openDesigner, overlaps, SHORTCUT, sizeTo, tabTo,
} from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "designer-edit": { run: checkDesignerEdit,
    about: "the designer's size picker, editing tools, look, keyboard and GUI scales" },
  "designer-select": { run: checkDesignerSelect,
    about: "several tubes selected: all at once, carried together, one alone, two boxed in" },
  "designer-languages": { run: checkDesignerLanguages,
    about: "in English and German, at GUI scales 1 to 4 and on the smallest screen, the largest grids fit" },
};

// The widest grid a sign may have and the tallest, in blocks.
const LARGEST = [[8, 3], [4, 6]];
// A window, in the screen's points, whose largest GUI scale gives the smallest screen, 320 × 240: 1280 × 960 pixels at
// scale 4 on a display of two pixels a point, 640 × 480 at 2 on one of one.
const SMALLEST_WINDOW = "640 480";

/**
 * In English and in German, at GUI scales 1 to 4 and on the smallest screen a scale gives, 320 × 240: a blank sign
 * opened in the air and made the widest grid a sign may have, 8 × 3, then the tallest, 4 × 6, each fitting as the GUI
 * scales check has it (the grid within its room, the hint's lines within the screen, the title clear, every hint clear
 * of the buttons and fields, every widget clear of the screen's edges and of each other); Cancel. Screenshotted on the
 * smallest screen with each in German (F13).
 */
function checkDesignerLanguages(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const place = [x, y, z - 64];
  const lines = [];
  // The window's own size, in points, as width,height, once the play has set another.
  let own = null;
  try {
    send(node, "?server clear @p");
    must(node, `server gamemode creative @p; server give @p ${SIGN} 1; wait 5t; select 0`);
    for (const language of ["en_us", "de_de"]) {
      if (language !== "en_us") {
        must(node, `neonart:language ${language}; wait 5s`);
      }
      for (const scale of [1, 2, 3, 4]) {
        must(node, `option guiScale ${scale}; wait 5t`);
        lines.push(...largestFit(node, place, language, `${scale}`));
      }
      own = must(node, `neonart:window ${SMALLEST_WINDOW}`).was;
      must(node, "wait 20t");
      lines.push(...largestFit(node, place, language, "smallest"));
      must(node, `neonart:window ${own.replace(",", " ")}; wait 20t`);
    }
  } finally {
    if (designer(node).open) {
      send(node, "?key press escape; wait 3t; key press escape; wait 3t");
    }
    if (own) {
      send(node, `?neonart:window ${own.replace(",", " ")}; wait 20t`);
    }
    send(node, "?option guiScale 0; wait 5t; neonart:language en_us; wait 5s");
  }
  const smallest = lines.filter((line) => line.includes(" smallest, "));
  expect(lines.length === 20 && lines.every((line) => !line.includes("does not fit"))
    && smallest.length === 4 && smallest.every((line) => line.includes(" in 320,240,")),
  "in English and German at GUI scales 1 to 4 and on the smallest screen, 320 × 240, the widest grid, 8 × 3, and the "
      + "tallest, 4 × 6, fit the designer: grid in its room, hint and title within the screen, every hint clear of "
      + "the buttons and fields, every widget clear of the edges and of each other",
  lines.join("; "));
}

// A blank sign's designer, at the GUI scale and window set, in a language, made the widest grid and then the tallest:
// a line for each, saying how it fits, or "not open"; Cancel.
function largestFit(node, [x, y, row], language, screen) {
  const words = designerWords(language);
  const sized = (across, up) => words("size").replace("%s", across).replace("%s", up);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    return [`${language} ${screen}: not open (does not fit)`];
  }
  const [across0, up0] = opened.pixels.split(",").map((pixels) => Number(pixels) / 16);
  let now = sized(across0, up0);
  const lines = LARGEST.map(([across, up]) => {
    const shown = sizeTo(node, now, [across, up]);
    now = sized(across, up);
    const off = offScreen(node, shown);
    const fits = shown.pixels === `${across * 16},${up * 16}` && gridFits(shown) && !shown.crowded && !off.length;
    if (screen === "smallest" && language === "de_de") {
      screenshot(node, `designer-de-${across}x${up}`);
    }
    return `${language} ${screen}, ${across} × ${up}: ${shown.pixels} pixels at ${shown.scale} in ${shown.screen}, `
      + `hint ${shown.hint}${shown.crowded ? `, a hint over ${shown.crowded}` : ""}`
      + `${off.length ? `, off the screen or overlapping: ${off.join(", ")}` : ""}${fits ? "" : " (does not fit)"}`;
  });
  clickButtons(node, words("cancel"));
  must(node, "wait 5t");
  return lines;
}

/**
 * The labels of the open designer's widgets that reach past an edge of its screen or into its padding, and of each two
 * that overlap, as one+other.
 */
function offScreen(node, report) {
  const [width, height] = report.screen.split(",").map(Number);
  const pad = 6;
  const rows = (must(node, "screen").rows ?? []).filter((row) => row.bounds);
  const name = (row) => row.label ?? row.kind;
  const off = rows.filter(({ bounds: [left, top, across, up] }) => left < pad || top < pad
    || left + across > width - pad || top + up > height - pad).map(name);
  const pairs = rows.flatMap((row, i) => rows.slice(i + 1).filter((other) => overlaps(row.bounds, other.bounds))
    .map((other) => `${name(row)}+${name(other)}`));
  return [...off, ...pairs];
}

/**
 * Whether the open designer fits its screen: the grid at a pixel's scale of one or more, clear of its columns and above
 * the hint; the hint's lines within the screen's width; the title within the room between the buttons, or left out.
 */
function gridFits(report) {
  const [left, top] = report.grid.split(",").map(Number);
  const [across, up] = report.pixels.split(",").map(Number);
  const [width] = report.screen.split(",").map(Number);
  const [paletteLeft] = report.palette.split(",").map(Number);
  const [, widest] = report.hint.split(",").map(Number);
  const [roomLeft, roomTop, roomRight, roomBottom] = report.room.split(",").map(Number);
  const [titleLeft, titleRight, from, to] = report.title.split(",").map(Number);
  const titled = titleRight === 0 || titleLeft >= from && titleRight <= to;
  return report.scale >= 1 && left >= roomLeft && top >= roomTop && left + across * report.scale <= roomRight
    && top + up * report.scale <= roomBottom && paletteLeft < width && widest <= width - 12 && titled;
}

// Several tubes selected in the designer: three bars drawn on a blank sign opened in the air; in Edit, the shortcut
// and A selecting all three, a drag from the middle one carrying them all, a plain click on the top one selecting it
// alone, and a drag from the grid's empty space boxing in the two it crosses, their brackets screenshotted. Cancel
// leaves the sign blank.
function checkDesignerSelect(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 96;
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "several tubes selected in the designer", "the designer did not open");
    return;
  }
  for (const bar of [4, 8, 12]) {
    clickPixels(node, [[4, bar], [28, bar]]);
    must(node, "key press enter; wait 3t");
  }
  clickButtons(node, "Edit");
  must(node, `key press ${SHORTCUT}+a; wait 3t`);
  const all = designer(node);
  must(node, `drag left ${onGrid(all, [16, 8]).join(",")} ${onGrid(all, [20, 8]).join(",")} 10t; wait 3t`);
  const carried = designer(node);
  const top = onGrid(carried, [20, 12]).join(",");
  must(node, `click ${top}; wait 3t`);
  const alone = designer(node);
  must(node, `drag left ${onGrid(alone, [2, 2]).join(",")} ${onGrid(alone, [24, 10]).join(",")} 10t; wait 3t`);
  const boxed = designer(node);
  screenshot(node, "designer-select");
  clickButtons(node, "Cancel");
  must(node, "wait 10t");
  const kept = held(node);
  expect(opened.tubes === 0 && all.chosen === "0,1,2" && carried.chosen === "0,1,2" && carried.shape === "8,8 32,8"
    && alone.chosen === "2" && boxed.chosen === "0,1" && boxed.marked !== "" && kept.size === "blank",
  "the shortcut and A select every tube, a drag from one carries them all, a click selects one alone, and a drag "
    + "from empty space boxes in the tubes it crosses",
  `all: ${all.chosen}; carried: ${carried.chosen}, the middle at ${carried.shape}; clicked: ${alone.chosen}; `
      + `boxed: ${boxed.chosen}, marked ${boxed.marked || "none"}; the sign ${kept.size} after Cancel`);
}

// The designer's other tools, played. A blank sign used on a wall opens it too; the size picker, the buttons it lies
// over hidden while it is open, makes the design 4 × 2; a tube drawn, a second, and a third begun and dropped with
// Escape. Editing: a point of the first dragged, then double-clicked smooth, the tube made bold and colored green by
// its swatch, the board turned on, the second tube selected, carried whole by its glass, recolored and deleted, Clear,
// and the shortcut (Cmd+Z on a Mac, Ctrl+Z elsewhere) bringing the first back. Done saves it as edited, nothing
// reaching the sign before, and the screen lets its texture go; Cancel, and Escape, leave the sign as it was, Escape in
// the line's field only leaving it, the line dropped, and Escape after Clear asking first, the hint saying so, and
// closing when pressed again. At GUI scales 1 to 4 the grid fits the screen beside its columns and above the hint,
// which wraps between the columns, every hint clear of the buttons and fields, and the title keeps clear of the
// buttons. Screenshotted with the size picker open, while editing, and at GUI scale 4.
function checkDesignerEdit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 64;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete`);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0; server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; `
    + `wait 5t; use ${x},${y + 1},${row}; wait 10t`);
  const onWall = designer(node);
  expect(onWall.open === true, "a blank Neon Sign used on a wall opens the designer",
    onWall.open ? `${onWall.pixels} pixels` : "not open");
  if (onWall.open !== true) {
    return;
  }
  clickButtons(node, "2 × 1");
  const [pickerLeft, pickerTop, cell] = designer(node).picker.split(",").map(Number);
  must(node, `cursor ${pickerLeft + 3.5 * cell},${pickerTop + 1.5 * cell}; wait 3t`);
  screenshot(node, "designer-picker");
  const covered = designer(node).hidden.split(",");
  must(node, `click ${pickerLeft + 3.5 * cell},${pickerTop + 1.5 * cell}; wait 3t`);
  const sized = designer(node);
  expect(covered.includes("Draw") && covered.includes("Edit") && !covered.includes("Done") && sized.hidden === "",
    "the buttons the size picker lies over hide while it is open, and show again once a size is picked",
    `hidden with the picker open: ${covered.join(", ") || "none"}; after: ${sized.hidden || "none"}`);
  clickPixels(node, [[8, 8], [24, 8], [40, 16]]);
  must(node, "key press enter; wait 3t");
  clickPixels(node, [[8, 24], [24, 24]]);
  must(node, "key press enter; wait 3t");
  clickPixels(node, [[48, 24]]);
  must(node, "key press escape; wait 3t");
  const dropped = designer(node);
  clickButtons(node, "Edit");
  const editing = designer(node);
  must(node, `drag left ${onGrid(editing, [24, 8]).join(",")} ${onGrid(editing, [28, 4]).join(",")} 10t; wait 3t`);
  const dragged = designer(node);
  const corner = onGrid(editing, [28, 4]).join(",");
  must(node, `click ${corner}; click ${corner}; wait 3t`);
  const bent = designer(node);
  clickButtons(node, "Bold");
  clickSwatch(node, bent, GREEN_SWATCH);
  const typed = designer(node);
  clickButtons(node, "No backing");
  clickOption(node, "Board");
  clickPixels(node, [[16, 24]]);
  const second = designer(node);
  must(node, `drag left ${onGrid(second, [16, 24]).join(",")} ${onGrid(second, [20, 28]).join(",")} 10t; wait 3t`);
  const carried = designer(node);
  // A swatch picked (warm white, the first) recolors the second tube, and Delete then takes it.
  clickSwatch(node, second, 0);
  must(node, "key press delete; wait 3t");
  const deleted = designer(node);
  screenshot(node, "designer-edit");
  clickButtons(node, "Clear");
  const cleared = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const restored = designer(node);
  expect(sized.pixels === "64,32" && dropped.tubes === 2 && dropped.drawing === 0 && dropped.open
    && dragged.shape === "8,8 28,4 40,16" && bent.shape === "8,8 28,4~ 40,16" && typed.color === "#1AFF5C"
    && typed.thickness === "bold" && second.selected === 1
    && carried.shape === "12,28 28,28" && deleted.tubes === 1
    && cleared.tubes === 0
    && restored.tubes === 1 && restored.backing === "board",
  "the size picker, Escape, a point dragged and bent, bold, a swatch, the board, a tube carried, delete, clear "
    + "and the undo shortcut each work",
  `${sized.pixels} pixels; ${dropped.tubes} tubes, ${dropped.drawing} drawn after Escape; dragged ${dragged.shape}, `
      + `bent ${bent.shape}; ${typed.thickness} in ${typed.color}; tube ${second.selected} selected, `
      + `carried to ${carried.shape}, `
      + `${deleted.tubes} left deleted, ${cleared.tubes} cleared, ${restored.tubes} undone, ${restored.backing}`);
  // The keyboard: Tab moves the focus along the controls, the hint naming the icon button it is on, and Enter presses
  // that button, as the game's buttons take Enter, rather than finishing a tube, opening the backing menu.
  const tabs = tabTo(node, "Board");
  must(node, "key press enter; wait 3t");
  const pressed = designer(node);
  clickOption(node, "Board");
  const back = designer(node);
  expect(tabs > 0 && (pressed.menu ?? "").startsWith("Board*|Clear acrylic|No backing") && back.backing === "board",
    "Tab moves the keyboard's focus along the buttons, the hint naming the one it is on, and Enter presses it",
    `${tabs > 0 ? `on Board after ${tabs} Tabs` : "never on Board"}; Enter opened "${pressed.menu ?? ""}", the `
      + `board kept: ${back.backing}`);
  const before = held(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const saved = held(node);
  const closed = designer(node);
  expect(before.sign === true && before.size === "blank" && saved.size === "4x2" && saved.tubes === 1
    && saved.colors === "#1AFF5C" && saved.backing === "board" && closed.open === false && closed.textures === 0,
  "nothing reaches the sign before Done, which saves the design as edited; the designer lets its texture go",
  `before Done the sign was ${before.size}; after, it carries ${saved.size} with ${saved.tubes} tube in `
      + `${saved.colors} on ${saved.backing}; ${closed.textures} textures left`);
  openDesigner(node, x, y, row);
  clickButtons(node, "Draw");
  clickPixels(node, [[8, 24], [24, 24]]);
  must(node, "key press enter; wait 3t");
  const drawnMore = designer(node);
  clickButtons(node, "Cancel");
  must(node, "wait 10t");
  const cancelled = held(node);
  openDesigner(node, x, y, row);
  clickButtons(node, "Text");
  clickPixels(node, [[8, 14]]);
  must(node, "type OPEN; wait 3t");
  const lined = designer(node);
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const leftField = designer(node);
  clickButtons(node, "Clear");
  must(node, "key press escape; wait 3t");
  const asked = designer(node);
  must(node, "key press escape; wait 10t");
  const escaped = held(node);
  const shut = designer(node);
  expect(drawnMore.tubes === 2 && cancelled.tubes === 1 && escaped.tubes === 1 && shut.open === false,
    "Cancel, and Escape with no tube being drawn, close the designer and leave the sign as it was",
    `${drawnMore.tubes} tubes drawn, ${cancelled.tubes} kept on Cancel; cleared, ${escaped.tubes} kept on Escape`);
  expect(lined.line === "OPEN" && lined.typing !== "" && leftField.open === true && leftField.line === ""
    && leftField.typing === "" && leftField.tubes === 1 && asked.open === true && asked.tubes === 0
    && asked.said.startsWith("Press Escape again"),
  "the shortcut's Z throws away what is typed on the board, nothing set; after a change, Escape asks before it "
      + "throws it away",
  `typed ${lined.line || "nothing"}, then the shortcut's Z: ${leftField.open ? "open" : "closed"} with `
      + `${leftField.line || "nothing typed"}, ${leftField.tubes} tube; cleared, then Escape: `
      + `${asked.open ? "open" : "closed"}, hint `
      + `"${asked.said}"; then Escape: ${shut.open ? "open" : "closed"}`);
  const scales = [];
  for (const scale of [1, 2, 3, 4]) {
    must(node, `option guiScale ${scale}; wait 5t`);
    const shown = openDesigner(node, x, y, row);
    const off = shown.open ? offScreen(node, shown) : [];
    scales.push(`${scale}: ${shown.open ? `${shown.scale} a pixel in ${shown.screen}, hint ${shown.hint}, `
      + `title ${shown.title}${shown.crowded ? `, a hint over ${shown.crowded}` : ""}`
      + `${off.length ? `, off the screen or overlapping: ${off.join(", ")}` : ""}` : "not open"}`
      + (shown.open && gridFits(shown) && !shown.crowded && !off.length ? "" : " (does not fit)"));
    if (scale === 4) {
      screenshot(node, "designer-gui-scale-4");
    }
    must(node, "key press escape; wait 5t");
  }
  must(node, "option guiScale 0; wait 5t");
  const after = designer(node);
  expect(scales.every((line) => !line.includes("not open") && !line.includes("does not fit")) && after.textures === 0,
    "at GUI scales 1 to 4 the designer fits: grid beside its columns and above the hint, hint and title within the "
      + "screen, every hint clear of the buttons and fields, every widget clear of the screen's edges and of each "
      + "other, its texture let go each time",
    `${scales.join("; ")}; ${after.textures} textures left`);
}
