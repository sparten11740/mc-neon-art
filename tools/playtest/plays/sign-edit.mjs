// A hung sign sneak-used opens the designer on it, recolored and saved on the wall (F17).

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSquare, now, placed, said } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { BLUE_SWATCH, clickButtons, clickPixels, clickSwatch, designer } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-edit": { run: checkSignEdit, about: "a hung sign sneak-used opens the designer, recolored, saved on the wall" },
};

/** A 2×1 sign: a pink tube across its left block, a warm white one across its right. */
const PINK_AND_WHITE = {
  width: 2, height: 1, backing: "none", tubes: [
    { points: [[2, 8], [14, 8]], closed: false, color: PINK },
    { points: [[18, 8], [30, 8]], closed: false, color: 0xFFE6C4 },
  ],
};

// Editing a hung sign (F17), at midnight on a white wall: a sneak-use with both hands empty opens the designer on its
// design, its size fixed (the size button opens no picker); its pink tube, in a color the palette no longer offers,
// selected, the hint saying so, and recolored blue, Done saves it on the wall. Opened again, cleared and cancelled, the
// sign keeps it; a sneak-use with a stick in hand uses the stick and opens nothing. Opened, cleared and Done from 20
// blocks away, nothing is saved and the player is told they are too far; in adventure mode a sneak-use opens nothing
// and tells them they can't build there. Screenshotted before, in the designer, and after.
function checkSignEdit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 80;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, PINK_AND_WHITE, x, y + 1, row);
  const cell = [x, y + 1, row + 1];
  const front = `server tp @p ${x + 0.5} ${y} ${row + 4.5} 180 0; wait 20t`;
  send(node, "?server clear @p");
  must(node, front);
  screenshot(node, "sign-edit-before");
  const before = placed(node, cell);
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  const opened = designer(node);
  expect(opened.open === true && opened.fixed === true && opened.pixels === "32,16" && opened.tubes === 2,
    "a sneak-use with both hands empty opens the designer on a hung sign's design, its size fixed",
    opened.open ? `${opened.pixels} pixels, ${opened.tubes} tubes, fixed ${opened.fixed}` : "not open");
  if (opened.open !== true) {
    return;
  }
  clickButtons(node, "2 × 1");
  const noPicker = designer(node);
  clickPixels(node, [[8, 8]]);
  const older = designer(node);
  clickSwatch(node, opened, BLUE_SWATCH);
  const recolored = designer(node);
  screenshot(node, "sign-edit-open");
  clickButtons(node, "Done");
  must(node, "wait 20t");
  const saved = placed(node, cell);
  const olderSaid = older.said ?? "";
  expect(before.colors === "#FF2D95,#FFE6C4" && noPicker.picker === "" && recolored.selected === 0
    && olderSaid.startsWith("This tube keeps an older color") && saved.size === "2x1"
    && saved.colors === "#2E6BFF,#FFE6C4",
  "its pink tube, in a color the palette no longer offers, selected and recolored blue, the hint saying it keeps an "
    + "older color till then, and Done saves the design on the wall",
  `hung ${before.colors}; the size button opened ${noPicker.picker || "no picker"}; tube ${recolored.selected} `
      + `selected, the hint "${olderSaid}"; the sign now ${saved.size} in ${saved.colors}`);
  must(node, front);
  screenshot(node, "sign-edit-after");
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  clickButtons(node, "Clear", "Cancel");
  must(node, "wait 10t");
  const cancelled = placed(node, cell);
  must(node, `server give @p minecraft:stick 1; wait 5t; select 0; use ${cell.join(",")} sneak; wait 10t`);
  const withStick = designer(node);
  expect(cancelled.colors === "#2E6BFF,#FFE6C4" && withStick.open === false,
    "Cancel leaves the hung sign as it was, and a sneak-use with something in hand opens nothing",
    `after Clear and Cancel the sign is in ${cancelled.colors}; with a stick the designer is `
      + `${withStick.open ? "open" : "shut"}`);
  send(node, "?server clear @p");
  must(node, `${front}; use ${cell.join(",")} sneak; wait 10t`);
  clickButtons(node, "Clear");
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 20.5} 180 0; wait 10t`);
  const farSince = now(node);
  clickButtons(node, "Done");
  const tooFar = said(node, farSince, "*far*").length;
  const keptFar = placed(node, cell);
  must(node, `server gamemode adventure @p; ${front}`);
  const deniedSince = now(node);
  must(node, `use ${cell.join(",")} sneak; wait 10t`);
  const denied = said(node, deniedSince, "*build*").length;
  const deniedOpen = designer(node).open;
  must(node, "server gamemode creative @p");
  expect(tooFar > 0 && keptFar.colors === "#2E6BFF,#FFE6C4" && denied > 0 && deniedOpen === false,
    "an edit from too far is not saved and says so, and a player who can't build there is told and shown nothing",
    `from 20 blocks: ${tooFar} message(s) of being too far, the sign in ${keptFar.colors}; in adventure mode: `
      + `${denied} message(s) of not building, the designer ${deniedOpen ? "open" : "shut"}`);
  must(node, "server time set noon");
}
