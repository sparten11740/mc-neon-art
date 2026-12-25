// With Luminel, the lights signs cast: a wall of signs past the cap keeps its near signs whole and cuts its far ones,
// and large signs' glow holds whatever they cast (F10).

import { must, send } from "../../blockpilot.mjs";
import { clockSteps, expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { hangSign, hangSquare, standBefore, takeDown } from "../sign.mjs";
import { BLUE } from "../designs.mjs";
import { templateSign } from "../template-signs.mjs";
import { glow, luminelOwned } from "../light.mjs";
import { costWords, frameCost } from "../costs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-detail": { run: checkSignDetail, needs: "luminel",
    about: "with Luminel, a wall of signs past the cap keeps its near signs whole and cuts its far ones" },
  "glow-hold": { run: checkGlowHold, needs: "luminel",
    about: "with Luminel, the same large signs keep their glow at every detail their lights are cast at" },
};

// A sign two blocks by two of eight short tubes, red and blue in turn, so it casts eight lights.
const RED = 0xFF0000;
const RED_AND_BLUE = {
  width: 2, height: 2, backing: "board", tubes: [
    [[2, 4], [13, 4]], [[3, 16], [12, 16]], [[4, 28], [11, 28]], [[1, 6], [1, 26]],
    [[19, 4], [30, 4]], [[20, 16], [29, 16]], [[21, 28], [28, 28]], [[31, 6], [31, 26]],
  ].map((points, k) => ({ points, closed: false, color: k % 2 ? BLUE : RED })),
};

/**
 * A sign's lights at each detail, from the glow report: for each, how many stretches, each light's count, and their
 * shares times their counts added up.
 */
function levelsOf(report) {
  return (report.levels ?? "").split(" ").filter(Boolean).map(levelOf);
}

/** One detail of a sign's lights, from the glow report's 8:1.00,1.00:2.00. */
function levelOf(level) {
  const [stretches, counts, standsFor] = level.split(":");
  return { stretches: Number(stretches), counts: counts.split(",").filter(Boolean).map(Number),
    standsFor: Number(standsFor) };
}

/** How many lights each of a sign's lights as last cast counts as, from the glow report. */
const countsOf = (report) => (report.counts ?? "").split(" ").filter(Boolean).map(Number);

/** Whether what a sign last cast counts as its detail's lights do. */
const castAsLevel = (report) => countsOf(report).join() === levelsOf(report)
  .find((level) => level.stretches === report.detail)?.counts.join();

/**
 * The street's signs' glow reports, each sign not cast as its detail counts read again 5 and then 40 ticks after:
 * the report gives a sign's detail now and its lights as last cast, and a sign whose detail changed in the tick before
 * is cast anew at its next tick, so it would differ for a tick. Each such sign logged with what each read gave; one
 * still not cast so after 40 ticks is left so, for the check.
 */
function streetCast(node, signs) {
  return signs.map(({ column, at: [sx, sy, sz] }, i) => {
    let report = { column, ...glow(node, sx, sy, sz + 1) };
    for (const ticks of [5, 35]) {
      if (castAsLevel(report)) {
        break;
      }
      console.log(`       sign ${i} (column ${column}) not cast as its detail counts: detail ${report.detail}, `
        + `counts ${report.counts}, levels ${report.levels}, capped ${report.capped}; read again ${ticks} ticks on`);
      must(node, `wait ${ticks}t`);
      report = { column, ...glow(node, sx, sy, sz + 1) };
      console.log(`         read again: detail ${report.detail}, counts ${report.counts}, `
        + `${castAsLevel(report) ? "cast as its detail counts" : "still not"}`);
    }
    return report;
  });
}

// With Luminel, a wall of 40 signs of eight lights each, ten across and four high, 320 lights against Luminel's 256 a
// frame, side by side, seen along it from its west end: after 300 ticks the signs nearest keep all eight (F10's sign
// detail), the farthest are cut to fewer, none is left out for the cap, and none changes in the 300
// ticks after. With the 28 nearest taken down, the 12 left come back to eight. While the game's ticks are frozen, or
// the camera looks away from the street from past its lights' reach, no sign's detail changes, and the street's signs
// keep their meshes, within the renderers' 64 blocks. Luminel's own count of Neon Art's lights and what the street
// costs the frames are reported. Screenshotted both ways.
function checkSignDetail(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 168;
  must(node, `server fill ${x - 2} ${y} ${row} ${x + 22} ${y + 9} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const signs = [];
  for (let column = 0; column < 10; column++) {
    for (let up = 0; up < 4; up++) {
      signs.push({ column, at: [x + 2 * column, y + 1 + 2 * up, row] });
    }
  }
  signs.forEach(({ at: [sx, sy] }) => hangSquare(node, RED_AND_BLUE, sx, sy, row));
  const view = `server tp @p ${x - 5.5} ${y + 4} ${row + 7.5} 225 0; `
    + `camera at ${x - 5},${y + 4.5},${row + 7} look ${x + 20},${y + 4.5},${row}`;
  must(node, `${view}; wait 300t`);
  const street = streetCast(node, signs);
  const luminel = luminelOwned(node);
  const inColumn = (rows, column, field) => rows.filter((each) => each.column === column).map((each) => each[field]);
  const byColumn = (rows, field) => [...Array(10).keys()].map((column) => inColumn(rows, column, field).join(","))
    .join(" ");
  const cost = streetCost(node);
  const details = () => signs.map(({ at: [sx, sy, sz] }) => glow(node, sx, sy, sz + 1).detail).join(",");
  const before = details();
  must(node, "wait 300t");
  const later = details();
  // Blockpilot on 1.20.1 only freezes the server. Detail follows client ticks and can still change there.
  const checkFreeze = clockSteps(node);
  let frozen, stillFrozen;
  if (checkFreeze) {
    must(node, "tick freeze; wait 20t");
    frozen = details();
    must(node, "wait 200t");
    stillFrozen = details();
    must(node, "tick unfreeze");
  }
  const freezeResult = checkFreeze
    ? `frozen 200 ticks, the detail ${frozen === stillFrozen ? "held" : `went from ${frozen} to ${stillFrozen}`}`
    : "client freeze unavailable, skipped";
  const heldBefore = send(node, "?neonart:meshes")[0].held;
  must(node, `camera at ${x - 25},${y + 4.5},${row + 20} look ${x - 60},${y + 4.5},${row + 40}; `
    + "wait 20t");
  const away = details();
  must(node, "wait 300t");
  const stillAway = details();
  const heldAway = send(node, "?neonart:meshes")[0].held;
  must(node, view);
  const near = inColumn(street, 0, "detail");
  const far = inColumn(street, 9, "detail");
  const capped = street.reduce((sum, each) => sum + each.capped, 0);
  screenshot(node, "sign-detail-street");
  must(node, `server fill ${x - 1} ${y + 1} ${row + 1} ${x + 13} ${y + 9} ${row + 1} minecraft:air; ${view}`);
  const detail = (column) => signs.filter((sign) => sign.column === column)
    .map(({ at: [sx, sy, sz] }) => glow(node, sx, sy, sz + 1).detail);
  let left = [];
  let waited = 0;
  while (waited < 800 && !(left.length > 0 && left.every((each) => each === 8))) {
    must(node, "wait 100t");
    waited += 100;
    left = [7, 8, 9].flatMap(detail);
  }
  screenshot(node, "sign-detail-left");
  must(node, "camera reset; server time set noon");
  // At every detail a sign's lights count alike, as the lights they stand for: their shares times their counts add up
  // to its finest lights' (one each), or they count one where their shares add up to more. What it casts now counts
  // as its detail's lights do, a sign that differs read again (streetCast).
  const finest = (each) => levelsOf(each).find((level) => level.stretches === 8);
  const standsIn = (each) => finest(each)?.counts.every((count) => count === 1) && levelsOf(each).every((level) =>
    level.counts.every((count) => count === level.counts[0])
    && (Math.abs(level.standsFor - finest(each).standsFor) <= 0.05
      || level.standsFor > finest(each).standsFor && level.counts.every((count) => count === 1)));
  const counted = street.some((each) => levelsOf(each).some((level) => level.counts[0] > 1));
  const shown = levelsOf(street[0]).map((level) => `${level.stretches}: ${level.counts.length} lights each `
    + `${level.counts[0] ?? "-"}, ${level.standsFor}`);
  expect(street.every(standsIn) && street.every(castAsLevel) && counted,
    "with Luminel, a sign's lights at every detail count as the lights they stand for, standing in as its finest do",
    `a sign's details, its lights each counting so many, their shares times their counts: ${shown.join("; ")}; `
      + `${street.filter(standsIn).length} of ${street.length} signs stand in alike at every detail, `
      + `${street.filter(castAsLevel).length} cast as their detail counts`);
  expect(near.every((each) => each === 8) && far.some((each) => each < 8) && capped === 0 && later === before
    && (!checkFreeze || frozen === stillFrozen) && away === stillAway && heldAway >= heldBefore
    && left.every((each) => each === 8),
  "with Luminel, a wall of signs past the cap keeps its near signs whole and cuts its far ones, back to whole once "
    + "the near ones go",
  `detail by column, nearest first: ${byColumn(street, "detail")}; capped: `
    + `${byColumn(street, "capped")}; Luminel: ${luminel}; ${cost}; ${freezeResult}; `
    + `300 ticks later ${later === before ? "the same" : later}; seen from behind 300 ticks, it `
    + `${away === stillAway ? "held" : `went from ${away} to ${stillAway}`}, ${heldAway} of ${heldBefore} meshes still `
    + "held; with the "
    + "28 nearest taken down, the 12 "
    + "left at "
    + `${left.join(",")} after ${waited} ticks`);
}

/** What a street costs the frames over five seconds, in words (frameCost, costWords). */
function streetCost(node) {
  return costWords(frameCost(node, "sign-detail", 5));
}

// Ticks four Hellos' halos are read for at each detail: a glow lost or found for two of them is seen.
const HOLD_TICKS = 40;

/**
 * With Luminel, four Hellos hung two by two on a white wall at midnight, held at eight lights each, four, two and one:
 * at every tick, their detail fading too, all their glow is written over their lights, and once they show, at KEEP.
 * Screenshotted at each.
 */
function checkGlowHold(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 504;
  const wall = [[x - 1, y, row], [x + 17, y + 8, row]];
  standBefore(node, x + 8, y, row);
  must(node, `server fill ${wall[0].join(" ")} ${wall[1].join(" ")} minecraft:white_concrete; `
    + "server time set midnight; server weather clear; fly on");
  const signs = [[x, y + 1], [x + 8, y + 1], [x, y + 5], [x + 8, y + 5]];
  const hold = (stretches) => must(node, signs
    .map(([sx, sy]) => `neonart:detail ${sx},${sy},${row + 1} ${stretches}`).join("; "));
  try {
    const hello = templateSign(node, "Hello");
    signs.forEach(([sx, sy]) => hangSign(node, hello.item, hello.size, sx, sy, row));
    must(node, `server tp @p ${x + 8} ${y} ${row + 21.5} 180 0; camera at ${x + 8},${y + 4},${row + 21} look `
      + `${x + 8},${y + 4},${row}; wait 80t`);
    const seen = [8, 4, 2, 1].map((stretches) => {
      hold(stretches);
      const halos = send(node, Array(HOLD_TICKS).fill("wait 1t; neonart:halos").join("; "))
        .filter((reply) => "whole" in reply);
      const [last] = send(node, "wait 40t; ?neonart:halos").slice(-1);
      screenshot(node, `glow-hold-${stretches}`);
      return { stretches, last, held: signs.every(([sx, sy]) => glow(node, sx, sy, row + 1).detail === stretches)
        && halos.length === HOLD_TICKS && [...halos, last].every(({ drawn, crowded, written, whole }) =>
        drawn >= signs.length && crowded === 0 && written === whole) && last.kept === last.whole };
    });
    expect(seen.every(({ held }) => held), "with Luminel, large signs keep their glow whatever detail their lights are "
      + "cast at", seen.map(({ stretches, held, last }) => `at ${stretches} lights ${held ? "all" : "not all"}, `
      + `${last.kept} of ${last.whole} quads at KEEP`).join("; "));
  } finally {
    hold(0);
    must(node, "camera reset; server time set noon");
    takeDown(node, [[[x, y + 1, row + 1], [x + 15, y + 7, row + 1]], wall]);
  }
}
