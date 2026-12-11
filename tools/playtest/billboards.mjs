// A billboard of signs on a street, hung with Luminel and its light read near and far in each of the light
// renderer's layouts, for the billboard and copies plays.

import { must } from "../blockpilot.mjs";
import { screenshot } from "./shots.mjs";
import { hangSquare, now, said } from "./sign.mjs";
import { PINK } from "./designs.mjs";
import { leans } from "./light.mjs";

// Two 6×4 boards of eight parallel pink tubes, one of rows along it and one of columns up it, and a lettering sign,
// "OPEN", for the light renderer's billboard question (F10): whether a large board of many tubes is lit as well by a
// few lights across it as by its own, one to a tube.
export const PINK_ROWS = {
  width: 6, height: 4, backing: "board", tubes: [...Array(8).keys()]
    .map((k) => ({ points: [[3, 4 + 8 * k], [93, 4 + 8 * k]], closed: false, color: PINK })),
};
export const PINK_COLUMNS = {
  width: 6, height: 4, backing: "board", tubes: [...Array(8).keys()]
    .map((k) => ({ points: [[6 + 12 * k, 3], [6 + 12 * k, 61]], closed: false, color: PINK })),
};
export const PINK_OPEN = {
  width: 4, height: 2, backing: "board", tubes: [
    { points: [[4, 6], [14, 6], [14, 26], [4, 26]], closed: true, color: PINK },
    { points: [[20, 6], [20, 26], [30, 26], [30, 16], [20, 16]], closed: false, color: PINK },
    { points: [[46, 26], [36, 26], [36, 6], [46, 6]], closed: false, color: PINK },
    { points: [[36, 16], [44, 16]], closed: false, color: PINK },
    { points: [[50, 6], [50, 26], [60, 6], [60, 26]], closed: false, color: PINK },
  ],
};
// The layouts tried: the sign's own lights, one to a stretch of its tubes, then the light renderer's candidates, one
// light through each block row at full brightness, one along the edge between each pair of rows, one or two across
// standing in for the sign's every cell (its box), and one upright through its middle doing so, by their count of
// lights on a design.
export const LAYOUTS = {
  own: () => 8, middle: () => 1, low: () => 1, two: () => 2, four: () => 4, rows: (design) => design.height,
  edges: (design) => Math.ceil(design.height / 2), box1: () => 1, box2: () => 2, boxv: () => 1,
};
export const FAR = [8, 16, 32];

/**
 * The parts of a billboard's street read for its light, at world points in front of a sign x across and h high hung
 * a block up at y on the wall at row: the sidewalk one and three blocks out, every quarter block from two blocks
 * either side of it; the wall under it and the awning's underside over it, every half block.
 */
function streetParts(x, y, row, width, height) {
  const along = (from, to, step) => Array.from({ length: Math.round((to - from) / step) + 1 },
    (_, i) => from + i * step);
  return [
    ...along(x - 2, x + width + 2, 0.25).map((at, i) => [`f1_${i}`, `${at},${y + 0.02},${row + 2}`]),
    ...along(x - 2, x + width + 2, 0.25).map((at, i) => [`f3_${i}`, `${at},${y + 0.02},${row + 4}`]),
    ...along(x - 2, x + width + 2, 0.5).map((at, i) => [`w_${i}`, `${at},${y + 0.5},${row + 1.02}`]),
    ...along(x - 0.5, x + width - 0.5, 0.5).map((at, i) => [`a_${i}`, `${at},${y + height + 0.98},${row + 1.5}`]),
  ];
}

/**
 * The face of a sign x across and h high hung a block up at y on the wall at row, read between its tubes: every three
 * quarters of a block across and half a block up, so between the rows and columns of the billboards' tubes; those in
 * its middle half each way named sc_, the rest se_.
 */
function faceParts(x, y, row, width, height) {
  const across = Array.from({ length: Math.floor((width - 0.2) / 0.75) }, (_, i) => x + 0.75 * (i + 1));
  const up = Array.from({ length: 2 * height - 1 }, (_, j) => y + 1 + 0.5 * (j + 1));
  const middle = (at, from, size) => Math.abs(at - (from + size / 2)) <= size / 4;
  const name = (at, high) => (middle(at, x, width) && middle(high, y + 1, height) ? "sc" : "se");
  return across.flatMap((at, i) => up.map((high, j) => [`${name(at, high)}_${i}_${j}`, `${at},${high},${row + 1.07}`]));
}

/**
 * A block on the wall beside the right edge of a sign x across hung a block up at y on the wall at row, a block above
 * the sign's foot, where the sign's light reaches round it: the command that builds it, a camera beside it, and what
 * that camera reads, its face turned from the sign (t_) and the wall in its lee, round its corner (c_).
 */
function cornerScene(x, y, row, width) {
  const block = x + width;
  return {
    build: `server setblock ${block} ${y + 2} ${row + 1} minecraft:white_concrete`,
    camera: `camera at ${block + 5},${y + 2.5},${row + 5} look ${block + 1.5},${y + 2.5},${row + 1.5}`,
    parts: [
      ...[0.25, 0.5, 0.75].flatMap((up, i) => [0.25, 0.5, 0.75].map((out, j) => [`t_${i}_${j}`,
        `${block + 1.02},${y + 2 + up},${row + 1 + out}`])),
      ...[0.25, 0.75, 1.25].flatMap((past, i) => [0.25, 0.75].map((up, j) => [`c_${i}_${j}`,
        `${block + 1 + past},${y + 2 + up},${row + 1.02}`])),
    ],
  };
}

/** Each part of the last frame by name: its luma, and how far it leans red over green and blue, 0-255. */
function lumas(node, parts) {
  const seen = must(node, `pixels ${parts.map(([name, at]) => `${name}=@${at}`).join(" ")} r=0.1`);
  return Object.fromEntries(parts.map(([name]) => [name, { luma: seen[name]?.luma ?? NaN,
    lean: seen[name] ? leans(seen[name], "r") : NaN }]));
}

export const mean = (values) => values.reduce((sum, each) => sum + each, 0) / Math.max(1, values.length);

/**
 * How far a layout's street reads from the sign's own, over the parts named so: its mean luma over the own's, its
 * mean lean to red against the own's, and its mean change in luma.
 */
export function against(own, other, prefix = "") {
  const names = Object.keys(own).filter((name) => name.startsWith(prefix));
  const of = (seen, field) => mean(names.map((name) => seen[name][field]));
  return {
    level: of(other, "luma") / Math.max(1, of(own, "luma")),
    lean: of(other, "lean"),
    ownLean: of(own, "lean"),
    change: mean(names.map((name) => Math.abs(other[name].luma - own[name].luma))),
  };
}

/**
 * One billboard's street at midnight: a white facade, a light sidewalk six blocks deep, an awning two blocks out over
 * the sign, and, in the screenshots, armor stands a block and three blocks out. For each layout, the street read and
 * screenshotted near, ten blocks out at eye height, and from 8, 16 and 32 blocks out, where a sign swapping its own
 * lights for fewer would pop: each straight out in front of the sign, so every part read is in the picture. What each
 * layout casts is counted from Luminel's owners. Other layouts and distances may be named, and "dark" among the layouts
 * powers the wall behind the sign's anchor, switching off a sign hung off while powered, and "again" lays the finest
 * lights once more; and with a corner, the sign's face is read too, and a block stands on the wall beside the sign's
 * right edge, read near from beside it for each layout.
 */
function billboard(node, design, x, y, row, name, { layouts = Object.keys(LAYOUTS), corner = false, far = FAR } = {}) {
  const { width, height } = design;
  const middle = x + width / 2;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + width + 3} ${y + height + 3} ${row} minecraft:white_concrete; `
    + `server fill ${x - 4} ${y - 1} ${row + 1} ${x + width + 3} ${y - 1} ${row + 8} minecraft:smooth_quartz; `
    + `server fill ${x - 1} ${y + height + 1} ${row + 1} ${x + width} ${y + height + 1} ${row + 2} `
    + "minecraft:white_concrete; server time set midnight; server weather clear");
  hangSquare(node, design, x, y + 1, row);
  const side = corner ? cornerScene(x, y, row, width) : null;
  if (side) {
    must(node, side.build);
  }
  // The stands are summoned for the screenshots alone, so their shadows fall on no part read.
  const shot = (shotName) => {
    must(node, `server summon minecraft:armor_stand ${middle - 1.5} ${y} ${row + 1.5}; `
      + `server summon minecraft:armor_stand ${middle + 1.5} ${y} ${row + 3.5}; wait 10t`);
    screenshot(node, shotName);
    must(node, "server kill @e[type=minecraft:armor_stand]");
  };
  const parts = [...streetParts(x, y, row, width, height), ...(corner ? faceParts(x, y, row, width, height) : [])];
  const near = `server tp @p ${middle} ${y} ${row + 12} 180 0; `
    + `camera at ${middle},${y + 1.7},${row + 11} look ${middle},${y + 1.7},${row + 1}`;
  const out = (d) => `camera at ${middle},${y + 1.7},${row + 1 + d} look ${middle},${y + 1.5},${row + 1}`;
  // A layout laid: "dark" powers the wall behind the sign's anchor, any other powers it no longer, each only where it
  // changes, as setting a block to what it is fails; then the layout, but for the dark sign.
  let powered = false;
  const lay = (layout) => {
    const wall = (layout === "dark") === powered ? ""
      : `server setblock ${x} ${y + 1} ${row} minecraft:${powered ? "white_concrete" : "redstone_block"}; `;
    powered = layout === "dark";
    // "again" lays the finest lights a second time, for how far a reading strays with nothing changed.
    const laid = layout === "again" ? "finest" : layout;
    must(node, `${wall}${powered ? "" : `neonart:lights ${x},${y + 1},${row + 1} ${laid}; `}wait 60t`);
  };
  const report = { near: {}, far: {}, cast: {} };
  must(node, `${near}; wait 40t`);
  for (const layout of layouts) {
    lay(layout);
    report.near[layout] = lumas(node, parts);
    report.cast[layout] = placedLights(node);
    shot(`${name}-${layout}`);
  }
  if (side) {
    report.side = {};
    must(node, `${side.camera}; wait 40t`);
    for (const layout of layouts) {
      lay(layout);
      report.side[layout] = lumas(node, side.parts);
      screenshot(node, `${name}-${layout}-side`);
    }
  }
  for (const d of far) {
    must(node, `server tp @p ${middle} ${y} ${row + 2 + d}; ${out(d)}; wait 20t`);
    report.far[d] = {};
    for (const layout of layouts) {
      lay(layout);
      report.far[d][layout] = lumas(node, parts);
      if (d === 16) {
        shot(`${name}-${layout}-16`);
      }
    }
  }
  lay("own");
  must(node, "camera reset; server time set noon");
  return report;
}

/** How many lights Luminel says Neon Art has placed now. */
function placedLights(node) {
  const since = now(node);
  must(node, "cmd luminel owners");
  const owned = said(node, since, "*neonart:*").map((row) => row.text).join(" ");
  // Luminel lists no row for an owner with no lights placed.
  return owned === "" ? 0 : Number(owned.match(/(\d+) placed/)?.[1] ?? NaN);
}

// billboard exported here, as the line declaring it is full.
export { billboard };
