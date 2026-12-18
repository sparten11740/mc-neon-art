// OPEN 24 set small, hung at midnight and screenshotted up close for its counters.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { signCarrying } from "../items.mjs";
import { hangSign, standBefore, takeDown } from "../sign.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "small-lettering": { run: checkSmallLettering,
    about: "OPEN 24 set at 8 and 12 pixels high, hung at midnight and screenshotted up close for its counters" },
};

// The Open template's red.
const NEON_RED = 0xFF3A1A;

// At midnight on black concrete, "OPEN 24" set in red at 8 and at 12 pixels high, each on the smallest sign it fits
// (neonart:lettered), hung one over the other and screenshotted up close, each filling the frame, where the counters of
// its O, P and 4 should read as holes, dark between their tubes' glows; then taken down.
function checkSmallLettering(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 256;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 5} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const signs = [[12, y + 1], [8, y + 3]].map(([height, bottom]) => {
      const report = must(node, `neonart:lettered ${height} OPEN 24`);
      expect(report.fits, `OPEN 24 fits a sign at ${height} pixels high`, report.size);
      const design = JSON.parse(report.design);
      design.tubes.forEach((tube) => {
        tube.color = NEON_RED;
      });
      const size = report.size.split("x").map(Number);
      const left = x - Math.floor(size[0] / 2);
      hangSign(node, signCarrying(node, JSON.stringify(design)), size, left, bottom, row);
      return { height, left, bottom, size };
    });
    for (const { height, left, bottom, size: [across, up] } of signs) {
      const middle = `${left + across / 2},${bottom + up / 2}`;
      must(node, `camera at ${middle},${row + 1 + 0.6 * across} look ${middle},${row + 1}; wait 40t`);
      screenshot(node, `small-lettering-${height}`);
    }
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 5, y, row], [x + 5, y + 4, row + 1]]]);
  }
}
