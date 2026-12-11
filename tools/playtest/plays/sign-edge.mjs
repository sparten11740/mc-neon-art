// With Luminel, a tube along the edge between a sign's rows stands in for both.

import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSquare, now, said } from "../sign.mjs";
import { PINK } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-edge": { run: checkSignEdge, needs: "luminel",
    about: "with Luminel, a tube along the edge between a sign's rows stands in for both" },
};

// A pink sign two blocks high with one tube along the edge between its rows, which lights both.
const PINK_EDGE = {
  width: 1, height: 2, backing: "board", tubes: [{ points: [[2, 16], [14, 16]], closed: false, color: PINK }],
};
// A pink sign of one block with one tube along its bottom edge.
const PINK_BOTTOM = {
  width: 1, height: 1, backing: "board", tubes: [{ points: [[2, 0], [14, 0]], closed: false, color: PINK }],
};

// With Luminel, a tube along the edge between a sign's two rows, both lit by it, stands in for both rows' game light:
// once the sign is hung, Luminel's status counts one light more, standing in for two blocks more. A tube along a
// sign's outer edge stands in for no block beyond it: a sign of one block hung over a sea lantern, its tube along its
// bottom edge, counts one light more for one block more, its own. Every count is read from the same place in front of
// the wall: Luminel stands lights in only so far from the camera (48 blocks at least), so one read from elsewhere
// counts other checks' signs in or out; and each 60 ticks after the camera comes there, as the first comes from
// furthest off. Screenshotted.
function checkSignEdge(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 144;
  must(node, `server fill ${x - 3} ${y} ${row} ${x + 3} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  const view = `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; camera at ${x + 0.5},${y + 2},${row + 5} `
    + `look ${x + 0.5},${y + 2},${row + 1}`;
  must(node, `${view}; wait 60t`);
  const before = standIns(node);
  hangSquare(node, PINK_EDGE, x, y + 1, row);
  must(node, `${view}; wait 60t`);
  const after = standIns(node);
  screenshot(node, "sign-edge");
  must(node, "camera reset; server time set noon");
  expect(after.lights - before.lights === 1 && after.blocks - before.blocks === 2,
    "with Luminel, a tube along the edge between a sign's rows stands in for both rows' light",
    `Luminel's stand-ins ${before.text || "unread"} before it was hung, ${after.text || "unread"} after`);
  // The sea lantern in front of the wall, where the sign's cell below it would be.
  must(node, `server setblock ${x + 2} ${y + 1} ${row + 1} minecraft:sea_lantern; wait 20t`);
  const lantern = standIns(node);
  hangSquare(node, PINK_BOTTOM, x + 2, y + 2, row);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 6.5} 180 0; wait 60t`);
  const bottom = standIns(node);
  expect(bottom.lights - lantern.lights === 1 && bottom.blocks - lantern.blocks === 1,
    "with Luminel, a tube along a sign's outer edge stands in for no block beyond it",
    `Luminel's stand-ins ${lantern.text || "unread"} before the sign over the sea lantern was hung, `
      + `${bottom.text || "unread"} after`);
}

/** What Luminel's status says of its stand-ins now: so many lights standing in, for so many blocks, as it says it. */
function standIns(node) {
  const since = now(node);
  must(node, "cmd luminel status");
  const text = said(node, since, "*lights*").map((row) => row.text).join(" ");
  const [said_, lights, blocks] = text.match(/(\d+) lights for (\d+) blocks/) ?? [];
  return { lights: Number(lights), blocks: Number(blocks), text: said_ ?? "" };
}
