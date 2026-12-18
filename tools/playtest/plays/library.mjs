// The designer's library: a design saved by name, and the saved ones listed, scrolled, opened and deleted.

import { copyFileSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { must, send } from "../../blockpilot.mjs";
import { nodeDir } from "../../nodes.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { cellMiddle, clickButtons, clickPixels, designer, openDesigner, typeField } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  library: { run: checkLibrary,
    about: "the designer saves a design by name, and lists, scrolls, opens and deletes the saved ones" },
};

/** Whether a file in a node's saved designs is one a library check makes: its own designs, and a broken file. */
function libraryFile(name) {
  return name.startsWith("Playtest ") || name === "broken.json";
}

// The library (docs/backlog/12-saved-designs.md), played on a blank design opened in the air: Save with no name typed
// is refused; a loop drawn is saved by Enter in the name field, its file kept in the client's config folder; twelve
// copies of it and a broken file put beside it; Open lists the saved designs in order, the broken one left out and
// logged, and the wheel scrolls it; a click opens a design in place of the one cleared, undone as one change; a right
// click on a saved design asks, and a second deletes it.
function checkLibrary(node) {
  const folder = join(nodeDir(node), "run", "config", "neonart", "designs");
  mkdirSync(folder, { recursive: true });
  readdirSync(folder).filter(libraryFile).forEach((name) => rmSync(join(folder, name)));
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, z - 4);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  try {
    saveAndList(node, folder);
  } finally {
    readdirSync(folder).filter(libraryFile).forEach((name) => rmSync(join(folder, name)));
  }
}

// The library check's saving, listing, opening and deleting, the designer open on a blank design. The name field and
// Save show under the library panel's tabs on Saved, which is picked first, and which Open opens on again after.
function saveAndList(node, folder) {
  clickButtons(node, "Open", "Saved", "Save");
  const unnamed = designer(node);
  clickButtons(node, "Open");
  clickPixels(node, [[4, 8], [8, 12], [12, 8], [8, 4], [4, 8]]);
  clickButtons(node, "Open");
  typeField(node, "Name", "Playtest Loop");
  must(node, "key press enter; wait 3t");
  const saved = designer(node);
  const file = join(folder, "Playtest Loop.json");
  const kept = existsSync(file);
  expect(unnamed.said === "Type a name to save the design under" && saved.said === "Saved as Playtest Loop" && kept,
    "Save with no name typed is refused, saying why; Enter in the name field saves the design under the name, in the "
      + "client's config folder",
    `with no name: "${unnamed.said}"; with one: "${saved.said}", the file ${kept ? "kept" : "missing"}`);
  if (!kept) {
    return;
  }
  must(node, "key press enter; wait 3t");
  const resaved = designer(node);
  clickButtons(node, "Undo");
  typeField(node, "Name", "Playtest Loop");
  must(node, "key press enter; wait 3t");
  const undoneAsks = designer(node).said;
  clickButtons(node, "Redo");
  const copies = Array.from({ length: 12 }, (_, i) => `Playtest Copy ${String(i + 1).padStart(2, "0")}`);
  copies.forEach((name) => copyFileSync(file, join(folder, `${name}.json`)));
  typeField(node, "Name", "Playtest Copy 01");
  must(node, "key press enter; wait 3t");
  const askedFirst = designer(node).said;
  clickButtons(node, "Templates", "Saved", "Save");
  const switched = designer(node).said;
  typeField(node, "Name", "Playtest Copy 01");
  must(node, "wait 70t; key press enter; wait 3t");
  const late = designer(node).said;
  must(node, "key press enter; wait 3t");
  const replaced = designer(node).said;
  // The hint cuts a long name short, as it does Playtest Copy 01.
  const asks = askedFirst.startsWith("Playtest Copy")
    && askedFirst.endsWith(" is saved already: Save again to replace it");
  expect(resaved.said === "Saved as Playtest Loop" && undoneAsks === "Playtest Loop is saved already: Save again to "
    + "replace it" && asks && switched === askedFirst && late === askedFirst
    && replaced.startsWith("Replaced Playtest Copy"),
    "the design just saved saves again unasked, and asks once undone; under another saved design's name Save asks, a "
      + "second Save after a tab is picked or the ask has gone asks again, and one while it shows replaces it",
    `again: "${resaved.said}"; undone: "${undoneAsks}"; another's name: "${askedFirst}"; after the tabs: `
      + `"${switched}"; 3.5 s later: "${late}"; at once: "${replaced}"`);
  writeFileSync(join(folder, "broken.json"), "{ not a design");
  clickButtons(node, "Open", "Clear", "Open");
  const listed = designer(node);
  const ours = listed.library.split("|").filter((name) => name.startsWith("Playtest "));
  const first = cellMiddle(listed, 0);
  must(node, `scroll -1 ${first}; wait 3t`);
  const scrolled = designer(node);
  must(node, `scroll -20 ${first}; wait 3t`);
  const bottom = designer(node);
  const [, , , end, shown, across] = bottom.libraryPanel.split(",").map(Number);
  const last = Math.ceil(listed.library.split("|").length / across) - shown;
  const loop = cellMiddle(bottom, listed.library.split("|").indexOf("Playtest Loop"));
  const skipped = logged(node, "Skipped the saved design broken.json");
  expect(ours.join("|") === [...copies, "Playtest Loop"].join("|") && !listed.library.includes("broken") && skipped
    && listed.tubes === 0 && scrolled.libraryPanel.split(",")[3] === "1" && end === last && last > 1,
    "Open lists the saved designs by name in order, a broken file left out and logged, and the wheel scrolls it a row "
      + "a notch, to its last rows and no further",
    `listed ${ours.length} of ours: ${ours.slice(-2).join(", ")}; broken ${listed.library.includes("broken")
      ? "listed" : "left out"}, ${skipped ? "logged" : "not logged"}; scrolled ${scrolled.libraryPanel}, then `
      + `${bottom.libraryPanel} (the last rows from ${last})`);
  must(node, `cursor ${loop}; wait 3t`);
  const hovered = designer(node);
  screenshot(node, "library-panel");
  must(node, `click ${loop}; wait 3t`);
  const openedOne = designer(node);
  clickButtons(node, "Undo");
  const undone = designer(node);
  clickButtons(node, "Redo");
  const redone = designer(node);
  screenshot(node, "library-opened");
  expect(hovered.said === "Playtest Loop: click to open it, right click to delete it" && openedOne.tubes === 1
    && openedOne.said === "Opened Playtest Loop" && openedOne.libraryPanel === "" && undone.tubes === 0
    && redone.tubes === 1,
    "a click on a saved design opens it in place of the one in the designer, shutting the panel, undone as one change",
    `hovered: "${hovered.said}"; opened: ${openedOne.tubes} tubes, "${openedOne.said}", the panel `
      + `${openedOne.libraryPanel ? "open" : "shut"}; undone ${undone.tubes}, redone ${redone.tubes}`);
  clickButtons(node, "Open");
  const reopened = designer(node);
  const again = cellMiddle(reopened, reopened.library.split("|").indexOf("Playtest Loop"));
  must(node, `cursor ${again}; click ${again} right; wait 3t`);
  const asked = designer(node);
  const askedKept = existsSync(file);
  screenshot(node, "library-delete-asked");
  must(node, `click ${again} right; wait 3t`);
  const deleted = designer(node);
  must(node, "key press escape; wait 3t");
  const shut = designer(node);
  expect(asked.said === "Right click Playtest Loop again to delete it" && askedKept
    && deleted.said === "Deleted Playtest Loop" && !existsSync(file) && !deleted.library.includes("Playtest Loop")
    && shut.open === true && shut.libraryPanel === "",
    "a right click on a saved design asks, a second deletes it, and Escape shuts the panel, the designer still open",
    `first: "${asked.said}", the file ${askedKept ? "kept" : "gone"}; second: "${deleted.said}", the file `
      + `${existsSync(file) ? "kept" : "gone"}; after Escape the designer ${shut.open ? "open" : "shut"}, the panel `
      + `${shut.libraryPanel ? "open" : "shut"}`);
  clickButtons(node, "Cancel");
}

/** Whether the node's client log has a line saying something. */
function logged(node, said) {
  const log = join(nodeDir(node), "run", "logs", "latest.log");
  return existsSync(log) && readFileSync(log, "utf8").includes(said);
}
