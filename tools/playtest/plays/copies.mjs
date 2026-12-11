// With Luminel, a billboard's far light stacked as copies at one point, against its finest lights.

import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { SHOTS } from "../shots.mjs";
import { luminelOwned } from "../light.mjs";
import { against, billboard, FAR, mean, PINK_COLUMNS, PINK_OPEN, PINK_ROWS } from "../billboards.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  copies: { run: checkCopies, needs: "luminel",
    about: "with Luminel, a billboard's far light stacked as copies at one point, against its finest lights" },
};

// The stacked-copies layouts, for the light renderer's countsAs: the sign switched off, for the moonlit street the
// lights' own light is read against; its finest lights, its far one alone, it stacked at one point as many times as the
// finest lights' shares it stands for add up to (n), its two lights a level nearer and its four two levels nearer, each
// stacked so as to light as much together, and the finest lights again, for how far a reading strays with nothing
// changed; then at half brightness, as a tube breathing at its middle, the finest lights, n copies, the two nearer
// lights so stacked, and n/2 copies at full; and each stacked layout again with each light alone counting as its
// copies (Luminel's countsAs, 1.0.0-alpha.5).
const COPIES = ["dark", "finest", "far", "stacked", "two_stacked", "four_stacked", "again", "finest_dim",
  "stacked_dim", "two_stacked_dim", "half_stacked", "counted", "two_counted", "four_counted", "counted_dim",
  "two_counted_dim", "half_counted"];
// The distances the copies are read from: the billboard's, and 64 blocks, as a sign's detail follows the cap rather
// than distance and so steps wherever a street of signs reaches the cap.
const COPIES_FAR = [...FAR, 64];

/** A part's reading kept only for the street, the sign's own face left out. */
const street = (seen) => Object.fromEntries(Object.entries(seen).filter(([name]) => !name.startsWith("s")));

/**
 * How a layout's own light reads against another's over the parts named so: their lumas less a dark sign's, mean on
 * mean.
 */
function ownLevel(dark, base, other, prefix) {
  const names = Object.keys(base).filter((name) => name.startsWith(prefix));
  const lit = (seen) => mean(names.map((name) => seen[name].luma - dark[name].luma));
  return lit(other) / Math.max(1, lit(base));
}

/** The 95th percentile of some values, between the two nearest where it falls between. */
function p95(values) {
  const sorted = [...values].sort((one, other) => one - other);
  const at = 0.95 * (sorted.length - 1);
  const below = Math.floor(at);
  const above = Math.min(below + 1, sorted.length - 1);
  return sorted[below] + (sorted[above] - sorted[below]) * (at - below);
}

/**
 * How far a layout's reading strays from another's at one distance, as each part's luma less the other's, whole: on
 * the street alone and on every part, the sign's face too, the mean, then the 95th percentile, each so.
 */
function popAt(base, other) {
  const strays = (names) => names.map((name) => Math.abs(other[name].luma - base[name].luma));
  const onStreet = strays(Object.keys(street(base)));
  const onAll = strays(Object.keys(base));
  return `${mean(onStreet).toFixed(1)}/${mean(onAll).toFixed(1)}, p95 ${p95(onStreet).toFixed(1)}/`
    + `${p95(onAll).toFixed(1)}`;
}

/**
 * A stacked-copies report in lines: n, the copies a far light stood for, and those of the two lights a level nearer and
 * the four two levels nearer; each against the finest lights near, the floor, wall and awning, then the face, all,
 * middle and edge, as total luma and, in brackets, as the lights' own light (less the dark sign's), and the pop from
 * the finest lights at each distance read, on the street and on every part, mean and 95th percentile; at half
 * brightness, against the finest lights at half, the same for n copies and the two nearer lights, each with the block's
 * turned face and the wall round its corner.
 */
function copiesLines(report) {
  const copies = (layout) => report.cast[layout] - report.cast.far + 1;
  const percent = (value) => `${Math.round(100 * value)}%`;
  const both = (seen, base, layout, prefix) => `${percent(against(seen[base], seen[layout], prefix).level)} `
    + `(${percent(ownLevel(seen.dark, seen[base], seen[layout], prefix))})`;
  const parts = (base, layout, prefixes) => prefixes.map((prefix) => both(report.near, base, layout, prefix)).join("/");
  const pop = (base, layout) => Object.keys(report.far)
    .map((d) => popAt(report.far[d][base], report.far[d][layout])).join("; ");
  const row = (base, layout) => `${layout}: floor/wall/awning ${parts(base, layout, ["f", "w_", "a_"])}, face `
    + `${parts(base, layout, ["s", "sc_", "se_"])} (all/middle/edge), pop at ${Object.keys(report.far).join("/")} `
    + `(street/all, mean and p95) ${pop(base, layout)}`;
  const turned = (layout) => ["t_", "c_"].map((prefix) => both(report.side, "finest_dim", layout, prefix)).join("/");
  return [
    `n ${copies("stacked")} (two_stacked ${copies("two_stacked")}, four_stacked ${copies("four_stacked")}, half `
      + `${copies("half_stacked")}); against finest, total (own): ${row("finest", "far")}; `
      + `${row("finest", "stacked")}; ${row("finest", "two_stacked")}; ${row("finest", "four_stacked")}; `
      + `${row("finest", "again")}`,
    `at half, against finest_dim: ${row("finest_dim", "stacked_dim")}, turned/round ${turned("stacked_dim")}; `
      + `${row("finest_dim", "two_stacked_dim")}, turned/round ${turned("two_stacked_dim")}; `
      + `${row("finest_dim", "half_stacked")}, turned/round ${turned("half_stacked")}`,
    `counted, against finest, total (own): ${row("finest", "counted")}; ${row("finest", "two_counted")}; `
      + `${row("finest", "four_counted")}; against the copies: ${row("stacked", "counted")}; `
      + `${row("two_stacked", "two_counted")}; ${row("four_stacked", "four_counted")}`,
    `counted at half, against finest_dim: ${row("finest_dim", "counted_dim")}, turned/round ${turned("counted_dim")}; `
      + `${row("finest_dim", "two_counted_dim")}, turned/round ${turned("two_counted_dim")}; `
      + `${row("finest_dim", "half_counted")}, turned/round ${turned("half_counted")}`,
  ];
}

// With Luminel, the light renderer's stacked-copies test, whether a light should count as several (countsAs): each
// billboard (rows, columns, OPEN), hung off while powered, on a street of its own, a block on the wall beside its right
// edge, switched off, then lit by its finest lights, by its far light alone, by its far light stacked at one point n
// times, n the finest lights' shares it stands for added up, and by its two lights a level nearer, each stacked so the
// two light as much as the finest lights, each read near and from 8, 16, 32 and 64 blocks, the sign's face too; then at
// half brightness, as a tube breathing at its middle, by its finest lights, by n copies and by n/2 copies at full, read
// also on the block's face turned from the sign and on the wall round its corner; and each stacked layout again with
// its lights laid once, each counting as its copies (Luminel's countsAs). Kept as build/playtest/<node>/copies.json
// with the screenshots, for the renderer to decide on; held where the dark sign casts nothing, each far light stacks to
// its copies, each counted layout lays one light for each of its level's, and every part reads.
function checkCopies(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, "fly on");
  const dark = (design) => ({ ...design, switching: "off_while_powered" });
  const streets = { rows: dark(PINK_ROWS), columns: dark(PINK_COLUMNS), open: dark(PINK_OPEN) };
  const reports = {};
  Object.entries(streets).forEach(([name, design], i) => {
    // West of the billboard check's streets, as far out, in chunks the server keeps loaded round the player.
    reports[name] = billboard(node, design, x - 120 + 40 * i, y, z - 216, `copies-${name}`, { layouts: COPIES,
      corner: true, far: COPIES_FAR });
  });
  const kept = join(SHOTS, node, "copies.json");
  mkdirSync(dirname(kept), { recursive: true });
  writeFileSync(kept, JSON.stringify(reports, null, 1));
  const read = (seen) => Object.values(seen).every((part) => Number.isFinite(part.luma));
  const copies = (report, layout) => report.cast[layout] - report.cast.far + 1;
  // Half of n copies, rounded either way, as the shares are rounded before and after halving.
  const halved = (report) => Math.abs(copies(report, "half_stacked") - copies(report, "stacked") / 2) <= 0.5;
  const held = Object.values(reports).every((report) => report.cast.dark === report.cast.far - 1
    && report.cast.again === report.cast.finest && copies(report, "stacked") >= 2
    && copies(report, "two_stacked") >= 2 && copies(report, "four_stacked") >= 4 && halved(report)
    && report.cast.stacked_dim === report.cast.stacked && report.cast.two_stacked_dim === report.cast.two_stacked
    && report.cast.counted === report.cast.far && report.cast.half_counted === report.cast.far
    && report.cast.counted_dim === report.cast.far && report.cast.two_counted - report.cast.dark <= 2
    && report.cast.four_counted - report.cast.dark <= 4
    && report.cast.two_counted_dim === report.cast.two_counted
    && COPIES.every((layout) => read(report.near[layout]) && read(report.side[layout])));
  expect(held, "with Luminel, a billboard switched off casts nothing; its far light stacks to as many copies as the "
    + "shares it stands for, half as many at full, its two and four nearer lights to theirs, each counted layout lays "
    + "one light for each of the level's, and every part of its street, its face and round its corner reads",
    Object.entries(reports).map(([name, report]) => `${name}: ${COPIES.map((layout) => `${layout} `
      + `${report.cast[layout]}`).join(", ")} placed`).join("; "));
  Object.entries(reports).forEach(([name, report]) => copiesLines(report).forEach((line) => console.log(
    `       ${name}: ${line}`)));
  console.log(`       ${luminelOwned(node)}`);
}
