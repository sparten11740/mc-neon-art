// Tubes copied, pasted and moved, duplicated and cut in the designer, by its keys and its edit menu (F25).

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, signOf } from "../items.mjs";
import {
  clickButtons, clickOption, clickPixels, designer, designerWords, held, onGrid, openDesigner, SHORTCUT,
} from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "copy-paste": { run: checkCopyPaste,
    about: "tubes copied, pasted and moved, duplicated, cut, the edit menu, and pasted into another sign" },
};

// A line longer than the 32 characters a typed line holds, in letters the tube font draws.
const LONG_LINE = "WELCOME TO THE NEON BAR HAVE FUN TONIGHT";

// Copy, cut, paste and duplicate in the designer (F25), the player's clipboard put back after. On a blank sign opened
// in the air, two bars drawn, the lower selected in Edit and copied with the shortcut and C: the clipboard holds a clip
// of one tube. Pasted, it floats on its original, clashing, and a click there does nothing; the mouse moved two snaps'
// worth right carries it clear, an arrow a snap up, and a click drops it, Edit in hand, it selected: one undo step,
// redone. Duplicated, the lower bar floats, the clipboard left as it was, and Escape drops it, the designer staying
// open and its discard not asking. The upper bar cut: gone, on the clipboard. A right click on the lower bar opens the
// edit menu, each option naming its key, none greyed, and its Duplicate floats the bar; Shift+F10 opens the menu too,
// and Down twice and Enter pick its Paste, the cut bar floating where it was. Done saves two tubes. On a blank sign of
// 3 × 2, the cut bar pasted floats where it was copied, landing, and Enter drops it; Done saves it. Text holding no
// clip pastes nothing, saying so, and a line of it longer than a typed line holds, pasted while typing, types the part
// that fits, saying so. The narrator is given each outcome once, not each move: the copy, the float as it starts,
// nothing as it is refused, moved and nudged, the drop, and the menu as it opens. Then in German (germanClip) the
// selected tube's hint names the Delete key as the menu does, and the copy's hint and narration and the menu's options
// read in German. Screenshotted refused, floating clear, and with the menu open, in English and in German.
function checkCopyPaste(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 108;
  const [kept] = send(node, "?neonart:clipboard");
  const base64 = (text) => Buffer.from(text, "utf8").toString("base64");
  const mac = process.platform === "darwin";
  const [shortcutName, deleteName] = mac ? ["Cmd", "\u232b"] : ["Ctrl", "Del"];
  const report = {};
  let switched = false;
  try {
    send(node, "?server clear @p");
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    if (openDesigner(node, x, y, row).open !== true) {
      expect(false, "tubes copied and pasted in the designer", "the designer did not open");
      return;
    }
    for (const bar of [4, 12]) {
      clickPixels(node, [[4, bar], [12, bar]]);
      must(node, "key press enter; wait 3t");
    }
    clickButtons(node, "Edit");
    clickPixels(node, [[8, 4]]);
    const narrating = designer(node).narrations;
    must(node, `key press ${SHORTCUT}+c; wait 3t`);
    report.copied = { said: designer(node).said, tubes: must(node, "neonart:clipboard").tubes };
    report.narrated = { copied: narratedSince(node, narrating) };
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.narrated.floated = narratedSince(node, report.narrated.copied.count);
    clickPixels(node, [[8, 4]]);
    report.onOriginal = designer(node);
    screenshot(node, "paste-refused");
    must(node, `cursor ${onGrid(report.onOriginal, [24, 4]).join(",")}; wait 3t`);
    report.moved = designer(node).floating;
    must(node, "key press up; wait 3t");
    const clear = designer(node);
    report.clear = clear.floating;
    report.narrated.moved = narratedSince(node, report.narrated.floated.count);
    screenshot(node, "paste-floating");
    must(node, `click ${onGrid(clear, [24, 4]).join(",")}; wait 3t`);
    report.dropped = designer(node);
    report.narrated.dropped = narratedSince(node, report.narrated.moved.count);
    must(node, `key press ${SHORTCUT}+z; wait 3t`);
    report.undone = designer(node).tubes;
    must(node, `key press ${SHORTCUT}+y; wait 3t`);
    report.redone = designer(node).tubes;
    clickPixels(node, [[8, 4]]);
    const before = must(node, "neonart:clipboard").text;
    must(node, `key press ${SHORTCUT}+d; wait 3t`);
    report.duplicated = designer(node).floating;
    report.clipboardKept = must(node, "neonart:clipboard").text === before;
    must(node, "key press escape; wait 3t");
    report.escaped = designer(node);
    clickPixels(node, [[8, 12]]);
    must(node, `key press ${SHORTCUT}+x; wait 3t`);
    report.cut = { tubes: designer(node).tubes, clip: must(node, "neonart:clipboard").tubes };
    const menuAt = onGrid(designer(node), [8, 4]).join(",");
    must(node, `click ${menuAt} right; wait 3t`);
    report.menu = designer(node);
    screenshot(node, "paste-menu");
    clickOption(node, "Duplicate");
    report.fromMenu = designer(node).floating;
    must(node, "key press escape; wait 3t; key press left.shift+f10; wait 3t");
    report.keyMenu = designer(node).menu;
    must(node, "key press down; wait 2t; key press down; wait 2t; key press enter; wait 3t");
    report.keyPicked = designer(node);
    must(node, "key press escape; wait 3t");
    clickButtons(node, "Done");
    must(node, "wait 10t");
    report.saved = held(node);
    send(node, "?server clear @p");
    must(node, `server give @p ${signOf(node, { width: 3, height: 2, backing: "none", tubes: [] })} 1; wait 5t; `
      + "select 0");
    report.other = openDesigner(node, x, y, row).pixels;
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.otherFloating = designer(node).floating;
    must(node, "key press enter; wait 3t");
    report.otherDropped = designer(node);
    clickButtons(node, "Done");
    must(node, "wait 10t");
    report.otherSaved = held(node);
    must(node, `neonart:clipboard_set ${base64("OPEN 24")}`);
    openDesigner(node, x, y, row);
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.noClip = designer(node);
    clickButtons(node, "Text");
    clickPixels(node, [[4, 24]]);
    must(node, `neonart:clipboard_set ${base64(LONG_LINE)}`);
    must(node, `key press ${SHORTCUT}+v; wait 3t`);
    report.lined = designer(node);
    clickButtons(node, "Cancel");
    must(node, "wait 5t");
    switched = true;
    must(node, "neonart:language de_de; wait 5s");
    report.german = germanClip(node, x, y, row);
  } finally {
    if (switched) {
      must(node, "neonart:language en_us; wait 5s");
    }
    // Put back only what was read: a clipboard not read is left as the play left it, not emptied.
    if (typeof kept?.text === "string") {
      send(node, `?neonart:clipboard_set ${kept.text || "-"}`);
    }
  }
  const words = ["Cut", "Copy", "Paste", "Duplicate"].map((name, i) => `${name}  ${shortcutName}+${"XCVD"[i]}`)
    .concat(`Delete  ${deleteName}`).join("|");
  expect(report.copied.tubes === 1 && report.copied.said === "Copied a tube"
    && report.onOriginal.floating === "0,0,clashes,1" && report.onOriginal.tubes === 2
    && report.moved === "16,0,set,1" && report.clear === "16,4,set,1" && report.dropped.floating === ""
    && report.dropped.tubes === 3 && report.dropped.chosen === "2" && report.dropped.tool === "edit"
    && report.undone === 2 && report.redone === 3,
  "a tube copied pastes floating, refused on its original, moved by the mouse and an arrow, and dropped by a click, "
    + "one undo step",
  `copied: "${report.copied.said}", the clipboard holding ${report.copied.tubes}; on its original `
    + `${report.onOriginal.floating}, ${report.onOriginal.tubes} tubes after a click there; moved ${report.moved}, `
    + `nudged ${report.clear}; dropped: ${report.dropped.tubes} tubes, ${report.dropped.chosen} selected in `
    + `${report.dropped.tool}; undone ${report.undone}, redone ${report.redone}`);
  expect(report.duplicated === "0,0,clashes,1" && report.clipboardKept && report.escaped.open === true
    && report.escaped.floating === "" && !report.escaped.said.includes("throw away")
    && report.cut.tubes === 2 && report.cut.clip === 1 && report.menu.menu === words && report.menu.chosen === "0"
    && report.fromMenu === "0,0,clashes,1" && report.keyMenu === words && report.keyPicked.menu === ""
    && report.keyPicked.floating === "0,0,set,1" && report.saved.size === "2x1" && report.saved.tubes === 2,
  "duplicate floats the selection leaving the clipboard, Escape drops it and keeps the designer open, cut takes a "
    + "tube onto the clipboard, and the right-click menu and Shift+F10 offer each with its key, the arrows and Enter "
    + "picking one",
  `duplicated ${report.duplicated}, clipboard ${report.clipboardKept ? "kept" : "changed"}; after Escape open `
    + `${report.escaped.open}, floating "${report.escaped.floating}", hint "${report.escaped.said}"; cut: `
    + `${report.cut.tubes} tubes, the clipboard holding ${report.cut.clip}; menu "${report.menu.menu}" on tube `
    + `${report.menu.chosen}, its Duplicate floating ${report.fromMenu}; Shift+F10 "${report.keyMenu}", Down twice `
    + `and Enter leaving "${report.keyPicked.menu}", floating ${report.keyPicked.floating}; saved `
    + `${report.saved.size} with ${report.saved.tubes} tubes`);
  expect(report.other === "48,32" && report.otherFloating === "0,0,set,1" && report.otherDropped.tubes === 1
    && report.otherSaved.size === "3x2" && report.otherSaved.tubes === 1 && report.noClip.floating === ""
    && report.noClip.said === "The clipboard holds no tubes" && report.noClip.tubes === 1
    && report.lined.line === LONG_LINE.slice(0, 32)
    && report.lined.said === "Only part of the clipboard's line fit: a line holds 32 characters",
  "tubes cut from one sign paste into another of another size, text holding no clip pastes nothing, and a line too "
    + "long to type types the part that fits",
  `the other sign ${report.other} pixels, the paste floating ${report.otherFloating}, ${report.otherDropped.tubes} `
    + `tubes after Enter, saved ${report.otherSaved.size} with ${report.otherSaved.tubes}; plain text: floating `
    + `"${report.noClip.floating}", hint "${report.noClip.said}"; a line pasted while typing: "${report.lined.line}", `
    + `hint "${report.lined.said}"`);
  const { copied, floated, moved, dropped } = report.narrated;
  const english = designerWords("en_us");
  const menuSaid = (label, menu) => label("menu.narration").replace("%s", menu.split("|").join(", "));
  expect(copied.times === 1 && copied.last === english("clip.copied.one") && floated.times === 1
    && floated.last === english("clip.floating.one") && moved.times === 0 && dropped.times === 1
    && dropped.last === english("clip.pasted.one") && report.menu.narrated === menuSaid(english, words),
  "the narrator is given each outcome once, not each move: the copy, the float, nothing as it is refused and moved, "
    + "the drop, and the menu as it opens",
  `copied ${copied.times}× "${copied.last}"; floated ${floated.times}× "${floated.last}"; refused, moved and nudged `
    + `${moved.times}×; dropped ${dropped.times}× "${dropped.last}"; the menu "${report.menu.narrated}"`);
  const german = report.german;
  const deutsch = german.label;
  const [shortcut, deleteKey] = mac ? ["shortcut.mac", "key.delete.mac"] : ["shortcut.other", "key.delete.other"];
  const germanWords = ["cut", "copy", "paste", "duplicate"].map((name, i) => `${deutsch(`menu.${name}`)}  `
    + `${deutsch(shortcut)}+${"XCVD"[i]}`).concat(`${deutsch("menu.delete")}  ${deutsch(deleteKey)}`).join("|");
  const selectedHint = deutsch("hint.edit.selected").replace("%s", deutsch(deleteKey));
  expect(german.selected.said === selectedHint && german.copied.said === deutsch("clip.copied.one")
    && german.copiedTimes === 1 && german.copied.narrated === deutsch("clip.copied.one")
    && german.menu.menu === germanWords && german.menu.narrated === menuSaid(deutsch, germanWords),
  "in German the selected tube's hint names the Delete key as the menu does, and the copy's hint and narration, and "
    + "the edit menu's options with their keys, read in German",
  `selected: hint "${german.selected.said}"; copied: hint "${german.copied.said}", narrated `
    + `${german.copiedTimes}× "${german.copied.narrated}"; menu "${german.menu.menu}", narrated `
    + `"${german.menu.narrated}"`);
}

// What the designer gave the narrator since it had given it so many words: how many times, the words last given, and
// how many times in all.
function narratedSince(node, since) {
  const { narrations, narrated } = designer(node);
  return { times: narrations - since, last: narrated, count: narrations };
}

/**
 * In German, on a blank sign opened in the air: a bar drawn, selected with Edit, the hint saying how to delete it, and
 * copied, the hint and the narrator saying so; the edit menu opened on it by a right click, screenshotted, and shut by
 * Escape; Cancel. The German words, the designer with the bar selected, what the copy left and how many times it
 * narrated, and the designer with the menu open.
 */
function germanClip(node, x, y, row) {
  const label = designerWords("de_de");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 4], [12, 4]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, label("edit"));
  clickPixels(node, [[8, 4]]);
  const selected = designer(node);
  const since = selected.narrations;
  must(node, `key press ${SHORTCUT}+c; wait 3t`);
  const copied = designer(node);
  must(node, `click ${onGrid(copied, [8, 4]).join(",")} right; wait 3t`);
  const menu = designer(node);
  screenshot(node, "paste-menu-de_de");
  must(node, "key press escape; wait 3t");
  clickButtons(node, label("cancel"));
  must(node, "wait 5t");
  return { label, selected, copied, copiedTimes: copied.narrations - since, menu };
}
