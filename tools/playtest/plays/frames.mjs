// Frames round a whole sign (docs/backlog/23-sign-frames.md): the designer's frame button and menu, a frame laid,
// laid again as the sign resizes or left off where it has no room, the menu in German on the smallest screen, and every
// style hung lit on a wall.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signCarrying } from "../items.mjs";
import { hangSign, placed, standBefore, takeDown } from "../sign.mjs";
import { clickButtons, clickOption, clickPixels, designer, designerWords, held, hoverOption, hoverSize,
  openDesigner, sizeTo } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  frames: { run: checkFrames,
    about: "the frame button's menu, a frame laid, laid again on resize or left off, in German, and every style hung" },
};

// The styles, as the menu lists them after No frame and Blockpilot's frame query names them.
const STYLES = ["straight", "rounded", "double", "wavy", "zigzag", "scalloped", "dashed", "deco"];
// The styles laid round a single block, where a repeating or stepped pattern has no room to show.
const PLAIN = ["straight", "rounded", "double", "dashed"];

// The frames, played in creative. A blank sign used in the air opens the designer, made 1 × 1: the frame menu greys the
// patterned styles, the hint saying why. Made 4 × 2, the frame button reads Frame: none, and its menu lists No frame,
// selected, then the eight styles, the hint saying what one lays. Wavy picked lays one tube, the button naming it; made
// 8 × 3, the wave is laid again round the new size, one change. Straight picked replaces it. A bar drawn across x 62,
// where a 4 × 2 frame's right side would run, leaves no room for one at 4 × 2: the size picker says so under the mouse
// and once picked, the frame left off and the bar kept, and Undo brings the frame and the size back. Done keeps the
// frame in the sign. Then, in German on the smallest screen, the menu reads Kein Rahmen and the styles' German names,
// in columns within the stage. Last, at midnight on a black wall, a sign of each style at 4 × 1, 4 × 2, 8 × 3 and
// 4 × 6, and of each plain style at 1 × 1, from Blockpilot's frame query, which finds no room for the patterned ones
// there, is hung a size at a time, each as the query wrote it, screenshotted, and taken down.
function checkFrames(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 336;
  checkFrameMenu(node, x, y, row);
  checkGermanMenu(node, x, y, row);
  hangFrames(node, x, y, row);
}

// The frame button and its menu in English: laid, laid again, replaced, left off, brought back, and kept by Done.
function checkFrameMenu(node, x, y, row) {
  const words = designerWords("en_us");
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", "not open");
    return;
  }
  const sized = (across, up) => words("size").replace("%s", across).replace("%s", up);
  sizeTo(node, sized(opened.pixels.split(",")[0] / 16, opened.pixels.split(",")[1] / 16), [1, 1]);
  checkSingleBlockMenu(node, words);
  const blank = sizeTo(node, sized(1, 1), [4, 2]);
  clickButtons(node, words("frame.off"));
  const menu = designer(node);
  const about = hoverOption(node, words("frame.wavy")).said;
  screenshot(node, "frames-menu");
  clickOption(node, words("frame.wavy"));
  const waved = designer(node);
  expect(blank.frame === "none" && menu.menu === [`${words("frame.none")}*`,
    ...STYLES.map((style) => words(`frame.${style}`))].join("|")
    && about === words("frame.about").replace("%s", words("frame.wavy"))
    && waved.frame === "wavy" && waved.tubes === 1 && waved.widgets.split("|").includes("Frame: Wavy"),
  "the frame button reads Frame: none, its menu lists No frame, selected, then the eight styles, the hint saying what "
    + "one lays, and Wavy picked lays one tube, the button naming it",
  `frame ${blank.frame}; menu ${menu.menu}; hovered "${about}"; then ${waved.frame}, ${waved.tubes} tubes`);
  const wider = sizeTo(node, "4 × 2", [8, 3]);
  clickButtons(node, "Frame: Wavy");
  clickOption(node, words("frame.straight"));
  const straight = designer(node);
  expect(wider.frame === "wavy" && wider.tubes === 1 && wider.pixels === "128,48"
    && straight.frame === "straight" && straight.tubes === 1,
  "made 8 × 3, the wave is laid again round the new size; Straight picked replaces it",
  `8 × 3: ${wider.frame}, ${wider.tubes} tubes, ${wider.pixels} pixels; then ${straight.frame}, ${straight.tubes}`);
  // A bar on the snapping grid, crossing where a 4 × 2 frame's right side runs, x 62, at 14°: finished by a right
  // click, as Enter would press the button the menu left focused.
  clickPixels(node, [[60, 8], [64, 24]]);
  must(node, "mouse click right; wait 3t");
  const barred = designer(node);
  const { shown: { said: hovered }, at } = hoverSize(node, "8 × 3", [4, 2]);
  must(node, `click ${at}; wait 3t`);
  const narrowed = designer(node);
  clickButtons(node, words("undo"));
  const undone = designer(node);
  expect(barred.tubes === 2 && hovered === words("size.drops.frame").replace("%s", 4).replace("%s", 2)
    && narrowed.said === words("size.dropped.frame") && narrowed.frame === "none" && narrowed.tubes === 1
    && narrowed.pixels === "64,32" && undone.frame === "straight" && undone.tubes === 2 && undone.pixels === "128,48",
  "with a bar across where a 4 × 2 frame's right side would run, the size picker says 4 × 2 leaves the frame off, "
    + "under the mouse and once picked, the bar kept; Undo brings the frame and the size back",
  `bar drawn: ${barred.tubes} tubes; hovered "${hovered}"; picked: "${narrowed.said}", ${narrowed.frame}, `
    + `${narrowed.tubes} tubes, ${narrowed.pixels}; undone: ${undone.frame}, ${undone.tubes} tubes, ${undone.pixels}`);
  clickButtons(node, words("done"));
  const kept = held(node);
  expect(kept.tubes === 2 && kept.size === "8x3", "Done keeps the frame and the bar in the sign",
    `the sign holds ${kept.tubes} tubes at ${kept.size}`);
}

// The frame menu round a single block: the plain styles offered, the patterned ones greyed, the hint over Wavy saying
// its pattern needs a larger sign; the menu closed again.
function checkSingleBlockMenu(node, words) {
  clickButtons(node, words("frame.off"));
  const rows = must(node, "screen").rows ?? [];
  const greyed = STYLES.filter((style) => rows.filter((row) => row.kind === "button"
    && row.label === words(`frame.${style}`)).at(-1)?.active === false);
  const said = hoverOption(node, words("frame.wavy")).said;
  screenshot(node, "frames-menu-1x1");
  clickButtons(node, words("frame.off"));
  const patterned = STYLES.filter((style) => !PLAIN.includes(style));
  expect(greyed.join("|") === patterned.join("|")
    && said === words("frame.too_small").replace("%s", words("frame.wavy")),
  "round a single block the frame menu offers the plain styles and greys wavy, zigzag, scalloped and deco, the hint "
    + "over Wavy saying its pattern needs a larger sign",
  `greyed ${greyed.join(", ") || "none"}; hovered "${said}"`);
}

// The menu in German on the smallest screen: its options' German names, every one within the stage.
function checkGermanMenu(node, x, y, row) {
  const words = designerWords("de_de");
  let report;
  try {
    must(node, "neonart:language de_de; wait 5s");
    must(node, "option guiScale 4; wait 5t");
    send(node, "?server clear @p");
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    openDesigner(node, x, y, row);
    clickButtons(node, words("frame.off"));
    report = designer(node);
    report.options = must(node, "screen").rows.filter((one) => one.kind === "button"
      && report.menu.split("|").map((option) => option.replace("*", "")).includes(one.label)).slice(-9);
    screenshot(node, "frames-menu-de");
    clickButtons(node, words("frame.off"), words("cancel"));
  } finally {
    if (designer(node).open) {
      send(node, "?key press escape; wait 3t");
    }
    send(node, "?option guiScale 0; wait 5t");
    must(node, "neonart:language en_us; wait 5s");
  }
  const [left, top, right, bottom] = report.room.split(",").map(Number);
  const within = report.options.every(({ bounds: [ox, oy, across, up] }) => ox >= left && oy >= top
    && ox + across <= right && oy + up <= bottom);
  const columns = new Set(report.options.map(({ bounds }) => bounds[0])).size;
  expect(report.menu === [`${words("frame.none")}*`, ...STYLES.map((style) => words(`frame.${style}`))].join("|")
    && report.options.length === 9 && within && columns === 2,
  "in German on the smallest screen the frame menu reads Kein Rahmen and the styles' German names, in two columns "
    + "within the stage",
  `${report.screen}: ${report.menu}; ${report.options.length} options in ${columns} columns, `
    + `${within ? "within" : "past"} the stage ${report.room}`);
}

// The sizes the styles are hung at, and how many of a size stand in a row: the smallest sign, a long low one, a
// middling one, and the widest and tallest of the largest.
const HUNG = [[[1, 1], 4], [[4, 1], 4], [[4, 2], 4], [[8, 3], 4], [[4, 6], 8]];

// Whether a style's frame is laid round a sign so many blocks across and up: a plain style's round any, a patterned
// one's round more than a single block.
function laidAt(style, [across, up]) {
  return PLAIN.includes(style) || across > 1 || up > 1;
}

// A sign of each style at each size, from Blockpilot's frame query, hung at midnight on a black wall, a size at a time,
// each as the query wrote it, screenshotted, then taken down; a patterned style at 1 × 1 refused by the query.
function hangFrames(node, x, y, row) {
  const refused = STYLES.filter((style) => !laidAt(style, [1, 1]))
    .filter((style) => must(node, `neonart:frame ${style} 1 1`).fits).map((style) => `${style} 1 × 1 laid`);
  const wrong = [...refused, ...HUNG.flatMap(([size, across]) => hangSize(node, [x, y, row], size, across))];
  const hung = HUNG.reduce((count, [size]) => count + STYLES.filter((style) => laidAt(style, size)).length, 0);
  expect(wrong.length === 0, "a sign of each style at 4 × 1, 4 × 2, 8 × 3 and 4 × 6, and of each plain style at "
    + "1 × 1, from Blockpilot's frame query, hangs as written; the patterned styles find no room at 1 × 1",
  wrong.join("; ") || `${hung} hung, ${STYLES.length - PLAIN.length} refused at 1 × 1`);
}

// A sign of each style laid at a size, so many blocks across and up, hung in rows of so many on a black wall,
// screenshotted from as near as shows them all, the player out of the shot, and taken down: those not hung as the
// query wrote them, named.
function hangSize(node, [x, y, row], [across, up], perRow) {
  const styles = STYLES.filter((style) => laidAt(style, [across, up]));
  const rows = Math.ceil(styles.length / perRow);
  const width = perRow * (across + 1) - 1;
  const height = rows * (up + 1) + 1;
  const from = x - Math.floor(width / 2);
  standBefore(node, x, y, row);
  must(node, `server fill ${from - 1} ${y} ${row} ${from + width} ${y + height} ${row} minecraft:black_concrete; `
    + "server weather clear");
  // 26.3 refuses to set the time it already is: midnight from the size before.
  send(node, "?server time set midnight; wait 2t");
  const wrong = [];
  try {
    styles.forEach((style, i) => {
      const report = must(node, `neonart:frame ${style} ${across} ${up}`);
      const left = from + (i % perRow) * (across + 1);
      const bottom = y + 1 + (rows - 1 - Math.floor(i / perRow)) * (up + 1);
      hangRaised(node, signCarrying(node, report.design), [across, up], [left, bottom, row], y);
      const sign = placed(node, [left, bottom, row + 1]);
      if (!report.fits || sign.sign !== true || sign.tubes !== report.tubes) {
        wrong.push(`${style} ${across} × ${up}: ${sign.sign ? `${sign.tubes} tubes for ${report.tubes}` : "no sign"}`);
      }
    });
    const middle = `${x + 0.5},${y + height / 2}`;
    const away = Math.ceil(Math.max(0.45 * width, 0.75 * height)) + 2;
    // The player, left before the last sign hung, stood behind the camera, out of the shot.
    must(node, `server tp @p ${x + 0.5} ${y} ${row + away + 4.5} 180 0; wait 5t`);
    must(node, `camera at ${middle},${row + 1 + away} look ${middle},${row}; wait 40t`);
    screenshot(node, `frames-hung-${across}x${up}`);
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[from - 1, y, row], [from + width, y + height, row + 1]]]);
  }
  return wrong;
}

// A sign hung as hangSign hangs one, the player stood for it on a barrier where its row is above the ground, as the
// templates play stands its upper row, the barrier taken away after.
function hangRaised(node, item, [across, up], [left, bottom, row], ground) {
  const stand = [left + Math.floor((across - 1) / 2), bottom - 2, row + 3];
  const raised = bottom - 2 >= ground;
  if (raised) {
    must(node, `server setblock ${stand.join(" ")} minecraft:barrier`);
  }
  try {
    hangSign(node, item, [across, up], left, bottom, row);
  } finally {
    if (raised) {
      send(node, `?server setblock ${stand.join(" ")} minecraft:air`);
    }
  }
}
