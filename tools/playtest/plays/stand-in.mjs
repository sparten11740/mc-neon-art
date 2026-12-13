// With Luminel, a sign whose finest lights leave a lit cell to none of them lights as brightly as one whose lights
// reach every lit cell: the cell is handed to the nearest light's box, not every light made to stand in for the sign's.

import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSquare, standBefore } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { glow, leans, LIT_LEANS } from "../light.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "boxed-lit": { run: checkBoxedLit, needs: "luminel",
    about: "with Luminel, a sign leaving a lit cell to none of its finest lights lights as one reaching every cell" },
};

// Short pink bars spread over a 6 × 4 board, three columns of three, so many of them: eight, a light each, or nine,
// more than a sign's eight lights, so one bar's cells are left to none of them at the finest detail.
function bars(count) {
  return {
    width: 6, height: 4, backing: "board", tubes: Array.from({ length: count }, (_, k) => {
      const x = 12 + 34 * Math.floor(k / 3);
      const y = 6 + 26 * (k % 3);
      return { points: [[x, y], [x + 4, y]], closed: false, color: PINK };
    }),
  };
}

// The shares times counts of a sign's lights at its finest detail, from its glow report's levels; NaN for none.
function finest(report) {
  const level = (report.levels ?? "").split(" ").find((each) => each.startsWith("8:"));
  return level === undefined ? NaN : Number(level.split(":")[2]);
}

// With Luminel, eight bars and nine on 6 × 4 boards, hung nineteen blocks apart on a white concrete wall at midnight,
// stood before first so the row is loaded,
// each cast at its finest detail: the nine's lights stand in for at least seven cells' light, as the eight's for eight,
// not for one, as when every light stood in for the sign's box, by length; and the floor two blocks before the nine
// reads pink, at least 0.85 as bright as before the eight. Screenshotted from the front.
function checkBoxedLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 344;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 14} ${y} ${row} ${x + 14} ${y + 5} ${row} minecraft:white_concrete; `
    + `server fill ${x - 14} ${y - 1} ${row + 1} ${x + 14} ${y - 1} ${row + 8} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, bars(8), x - 12, y + 1, row);
  hangSquare(node, bars(9), x + 7, y + 1, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 16.5} 180 0; `
    + `camera at ${x + 0.5},${y + 3},${row + 15} look ${x + 0.5},${y + 2},${row + 1}; wait 60t`);
  screenshot(node, "boxed-lit-front");
  const floor = (across) => `@${across},${y + 0.02},${row + 3}`;
  const seen = must(node, `pixels eight=${floor(x - 8.5)} nine=${floor(x + 10.5)} r=0.15`);
  const eight = glow(node, x - 12, y + 1, row + 1);
  const nine = glow(node, x + 7, y + 1, row + 1);
  must(node, "camera reset; server time set noon");
  const rgb = ({ r, g, b }) => `${Math.round(r)},${Math.round(g)},${Math.round(b)}`;
  expect(eight.detail === 8 && nine.detail === 8 && finest(eight) >= 7.9 && finest(nine) >= 7,
    "with Luminel, a sign leaving a lit cell to none of its finest lights stands in for its cells' light, not one's",
    `at ${eight.detail} and ${nine.detail} stretches; the eight bars' lights stand in for ${finest(eight)} cells' `
      + `light, the nine's for ${finest(nine)}`);
  expect(leans(seen.nine, "r") >= LIT_LEANS && seen.nine.luma >= seen.eight.luma * 0.85,
    "and lights the floor before it as brightly as a sign whose lights reach every lit cell",
    `floor ${rgb(seen.eight)} (luma ${Math.round(seen.eight.luma)}) before the eight, ${rgb(seen.nine)} `
      + `(luma ${Math.round(seen.nine.luma)}) before the nine`);
}
