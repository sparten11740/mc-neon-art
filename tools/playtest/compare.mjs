// --costs: kept scene costs set side by side, each reading judged by its rounds' medians where there are enough.

import { readFileSync } from "node:fs";

// The readings --costs sets side by side, each with its unit, and whether more of it is better.
const COST_READINGS = [["fps", "fps", true], ["low1", "fps 1% low", true], ["frameMs", "ms a frame", false],
  ["p95Ms", "ms p95", false], ["gpuMs", "ms GPU", false], ["drawMs", "ms drawing signs", false],
  ["haloMs", "ms writing halos", false],
  ["quads", "quads a frame", false], ["haloCells", "halo cells over the light", false],
  ["keptCells", "halo cells kept", true], ["crowded", "signs crowded off the light", false],
  ["unkept", "signs giving way, no room to keep", false]];
// How wide --costs sets a reading's name: its longest and a space.
const UNIT_WIDTH = Math.max(...COST_READINGS.map(([, unit]) => unit.length)) + 1;

/** Kept scene costs side by side, the first as the base: each look's readings, and each other's change in percent. */
export function compareCosts(files) {
  const runs = files.map((file) => ({ file, ...JSON.parse(readFileSync(file, "utf8")) }));
  const [base] = runs;
  runs.forEach((run, i) => console.log(`${i ? `${i}` : "base"}: ${run.scene} on ${run.node} at ${run.commit}, `
    + `${run.at} (${run.file})`));
  for (const look of Object.keys(base.costs)) {
    console.log(`\n${look}`);
    for (const [key, unit, more] of COST_READINGS) {
      const of = (run) => run.costs[look]?.[key];
      const shown = (run) => (of(run) == null ? "-" : Number(of(run).toFixed(2)));
      const change = (run) => (of(run) == null || !of(base) ? ""
        : ` (${of(run) >= of(base) ? "+" : ""}${(100 * (of(run) - of(base)) / of(base)).toFixed(1)}%)`);
      console.log(`  ${unit.padEnd(UNIT_WIDTH)}${runs.map((run, i) => `${shown(run)}${i ? change(run) : ""}`)
        .join("  ")}${more ? "" : "  (lower is better)"}`);
    }
  }
  medians(runs);
}

// How far apart the rounds of one look may lie, as a share of their median, for a change between looks to be judged,
// and how many rounds each must have.
const STEADY = 0.05;
const ROUNDS = 3;

// Where several rounds of a look were kept, each by its node and tree: on each node, each tree's median of each
// reading, the spread of its rounds as a share of the median, and each later tree's change from the first's.
function medians(runs) {
  const groups = Object.values(Object.groupBy(runs, (run) => `${run.node} ${run.commit}`));
  if (groups.every((group) => group.length < 2)) {
    console.log(`\na round of each tree on its node: no change is judged, for want of ${ROUNDS} rounds of each`);
    return;
  }
  for (const node of new Set(runs.map((run) => run.node))) {
    nodeMedians(node, groups.filter(([run]) => run.node === node));
  }
}

// One node's trees' medians, the first as the base.
function nodeMedians(node, groups) {
  const rounds = (group) => `${group.length} round${group.length === 1 ? "" : "s"} of ${group[0].commit}`;
  console.log(`\n${node}: medians over ${groups.map(rounds).join(", ")}`);
  console.log(`(rounds apart: every round of one lies past every round of the base, by more than either's spread)`);
  for (const look of Object.keys(groups[0][0].costs)) {
    console.log(`\n${look}`);
    COST_READINGS.forEach(([key, unit]) => console.log(`  ${unit.padEnd(UNIT_WIDTH)}${groups.map((group, i) =>
      spreadOf(group, look, key, i ? groups[0] : null)).join("  ")}`));
  }
}

// A look's median of a reading over its rounds, the rounds' spread, and its change from another tree's median, if
// given. The change is judged where both have ROUNDS rounds of it and neither's rounds spread past STEADY (as rounds
// with a median of 0 do whenever they differ at all), or where every round of one lies past every round of the other
// and the change is larger than either's spread: rounds apart, as when a noisy machine moves both trees alike but each
// new round beats each old one (by chance 1 in 20 for three of each). Inconclusive otherwise.
function spreadOf(group, look, key, base) {
  const middle = (rounds) => {
    const values = rounds.map((run) => run.costs[look]?.[key]).filter((value) => value != null).sort((a, b) => a - b);
    const half = values.length >> 1;
    const median = values.length % 2 ? values[half] : (values[half - 1] + values[half]) / 2;
    const apart = values.at(-1) - values[0];
    const spread = median ? apart / median : apart && Infinity;
    const [least, most] = [values[0], values.at(-1)];
    return values.length === 0 ? null : { median, spread, rounds: values.length, least, most };
  };
  const now = middle(group);
  if (!now) {
    return "-";
  }
  const wander = now.rounds < 2 ? "(1 round)" : `±${(100 * now.spread).toFixed(1)}%`;
  const shown = `${Number(now.median.toFixed(2))} ${wander}`;
  const was = base && middle(base);
  if (!was || !was.median) {
    return shown;
  }
  const enough = [now, was].every((one) => one.rounds >= ROUNDS);
  const change = (100 * (now.median - was.median)) / was.median;
  const apart = enough && (now.least > was.most || now.most < was.least)
    && Math.abs(change) > 100 * Math.max(now.spread, was.spread);
  const steady = enough && Math.max(now.spread, was.spread) <= STEADY;
  const verdict = steady ? "" : apart ? ", rounds apart" : ", inconclusive";
  return `${shown} (${change >= 0 ? "+" : ""}${change.toFixed(1)}%${verdict})`;
}
