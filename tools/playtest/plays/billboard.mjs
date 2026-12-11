// With Luminel, a billboard's light laid out each of the light renderer's ways, read near and far.

import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { SHOTS } from "../shots.mjs";
import { against, billboard, FAR, LAYOUTS, PINK_COLUMNS, PINK_OPEN, PINK_ROWS } from "../billboards.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  billboard: { run: checkBillboard, needs: "luminel",
    about: "with Luminel, a billboard's light laid out each of the light renderer's ways, read near and far" },
};

/**
 * How striped a row of the sidewalk reads: the mean luma each point stands off the line through its neighbors a
 * quarter block either side, so an even wash or a smooth band reads near 0 and stripes a block or less apart do not.
 */
function ripple(seen, prefix) {
  const row = Object.keys(seen).filter((name) => name.startsWith(prefix)).map((name) => seen[name].luma);
  const off = row.slice(1, -1).map((each, i) => Math.abs(each - (row[i] + row[i + 2]) / 2));
  return off.reduce((sum, each) => sum + each, 0) / Math.max(1, off.length);
}

/** A billboard's report in a line: each layout against the sign's own near, and the pop from it far. */
function billboardLine(report) {
  const one = (value) => value.toFixed(1);
  const layouts = Object.keys(LAYOUTS).filter((layout) => layout !== "own");
  const own = report.near.own;
  const ownLeans = ["f", "w_", "a_"].map((prefix) => one(against(own, own, prefix).lean)).join("/");
  const stripes = (seen) => `${one(ripple(seen, "f1_"))}/${one(ripple(seen, "f3_"))}`;
  const near = layouts.map((layout) => {
    const floor = against(own, report.near[layout], "f");
    const wall = against(own, report.near[layout], "w_");
    const awning = against(own, report.near[layout], "a_");
    const percent = (part) => `${Math.round(100 * part.level)}% leaning ${one(part.lean)}`;
    return `${layout}: floor ${percent(floor)} (±${one(floor.change)} luma), wall ${percent(wall)}, awning `
      + `${percent(awning)}, stripes ${stripes(report.near[layout])}`;
  });
  const pops = layouts.map((layout) => `${layout} ${FAR.map((d) => one(against(report.far[d].own, report.far[d][layout])
    .change)).join("/")}`);
  return `own leaning ${ownLeans} red (floor/wall/awning), stripes ${stripes(own)}; ${near.join("; ")}; `
    + `pop at ${FAR.join("/")} blocks, mean luma: `
    + pops.join(", ");
}

// With Luminel, F10's billboard play test, for the light renderer's question whether area lights are needed: two 6×4
// boards of eight parallel tubes, rows along one and columns up the other, and a lettering sign, each on its own street
// at midnight, side by side 40 blocks apart, so none is in another's view, lit by its own eight lights and by each of
// the renderer's candidates (one across the middle, one low, two at a quarter and three quarters at 0.6, four at 0.25),
// one through each block row and one along the edge between each pair of rows at full brightness, one or two across and
// one upright standing in for the sign's every cell, each taking the place of the sign's own (neonart:lights). Each
// layout casts its count of lights, Luminel's owners say. The street is read near and from 8, 16 and 32 blocks,
// reported against the sign's own, and kept as build/playtest/<node>/billboard.json for a person to judge with the
// screenshots: near for every layout, and from 16 blocks.
function checkBillboard(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, "fly on");
  const streets = { rows: PINK_ROWS, columns: PINK_COLUMNS, open: PINK_OPEN };
  const reports = {};
  Object.entries(streets).forEach(([name, design], i) => {
    reports[name] = billboard(node, design, x + 40 * i, y, z - 216, `billboard-${name}`);
  });
  const kept = join(SHOTS, node, "billboard.json");
  mkdirSync(dirname(kept), { recursive: true });
  writeFileSync(kept, JSON.stringify(reports, null, 1));
  const counted = Object.entries(reports).every(([name, report]) => Object.entries(LAYOUTS)
    .every(([layout, count]) => report.cast[layout] - report.cast.own === count(streets[name]) - 8));
  expect(counted, "with Luminel, a billboard's lights laid out each of the light renderer's ways cast their count",
    Object.entries(reports).map(([name, report]) => `${name}: ${Object.keys(LAYOUTS)
      .map((layout) => `${layout} ${report.cast[layout]}`).join(", ")} placed`).join("; "));
  Object.entries(reports).forEach(([name, report]) => console.log(`       ${name}: ${billboardLine(report)}`));
}
