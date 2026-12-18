// Each tube's delay and speed: four blinking bars read apart, and both set in the designer.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { hangSquare, onSign, takeDown } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { BLINK, stepToPhase } from "../phases.mjs";
import { clickButtons, clickOption, clickPixels, designer, held, openDesigner } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  timing: { run: checkTiming, stepsClock: true,
    about: "each tube's delay and speed: four blinking bars read apart, and in the designer" },
};

// Four pink bars blinking on one sign (F24): plain, set back half a cycle, at double speed, and plain again lowest, so
// a bar's place is not what tells them apart.
const FOUR_TIMINGS = {
  width: 2, height: 2, backing: "none",
  tubes: [{}, { delay: 6 }, { speed: "fast" }, {}].map((timing, i) => ({
    points: [[4, 28 - 8 * i], [28, 28 - 8 * i]], closed: false, color: PINK, effect: "blink", ...timing,
  })),
};
// The ticks of a blink's cycle the timing play reads the bars at, each a tick inside an edge, and how bright each bar
// is then, top to bottom: the plain bars on for the cycle's first half, the delayed one for its second, the fast one
// for the first half of each half.
const TIMING_PHASES = [[2, "1.00 0.00 1.00 1.00"], [6, "1.00 0.00 0.00 1.00"], [12, "0.00 1.00 1.00 0.00"],
  [16, "0.00 1.00 0.00 0.00"]];

// Each tube's timing (F24), at midnight on a white wall. A sign of four blinking bars (FOUR_TIMINGS) hangs, and with
// the game's ticks frozen and stepped to four ticks of the cycle, each bar is lit where neonart:glow says it is on and
// dull where it is off (its least luma lit over twice its most dull), as a delay and a speed tell it: the delayed bar
// lit while the plain ones are dull, the fast one twice in a cycle. With a light renderer, the bars timed apart cast
// lights apart, lit and dark at once. In the designer, the delay and the speed are greyed for a steady tube, take a
// click once Blink is picked, the delay stepped six twelfths on and back one with Shift, the speed on to double; the
// bar then drawn takes them, picking Steady greys them with their values kept, and Done saves the bar's into the sign
// in hand. Screenshotted at each tick and in the designer; the build taken down after.
function checkTiming(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 224;
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 5} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, FOUR_TIMINGS, x, y + 1, row);
  const sign = [x, y + 1, row + 1];
  must(node, `server tp @p ${x + 1} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 1},${y + 2},${row + 6} look ${x + 1},${y + 2},${row + 1}; wait 20t; tick freeze`);
  const bars = [0, 1, 2, 3];
  const bar = (i) => `@${onSign(x + 1, y, row, 16, 28 - 8 * i, 1.5)}`;
  const seen = TIMING_PHASES.map(([phase, expected]) => {
    const report = stepToPhase(node, sign, 2 * BLINK, phase);
    const pixels = must(node, `pixels ${bars.map((i) => `bar${i}=${bar(i)}`).join(" ")} r=0.04`);
    screenshot(node, `timing-${phase}`);
    return { phase, expected, report, lumas: bars.map((i) => Math.round(pixels[`bar${i}`].luma)) };
  });
  must(node, "tick unfreeze; wait 5t; camera reset");
  const set = timingSet(node, x, y, row + 10);
  send(node, "?server time set noon");
  takeDown(node, [[[x - 4, y, row + 1], [x + 5, y + 4, row + 1]], [[x - 4, y, row], [x + 5, y + 4, row]]]);
  const on = (each, i) => each.expected.split(" ")[i] === "1.00";
  const apart = bars.map((i) => {
    const lit = seen.filter((each) => on(each, i)).map((each) => each.lumas[i]);
    const dull = seen.filter((each) => !on(each, i)).map((each) => each.lumas[i]);
    return Math.min(...lit) > 2 * Math.max(...dull);
  });
  const told = seen.map((each) => `tick ${each.report.tick}: ${each.report.brightness} told, ${each.lumas.join("/")} `
    + "luma").join("; ");
  expect(seen[0].report.timings === "0:normal 6:normal 0:fast 0:normal"
    && seen.every((each) => each.report.brightness === each.expected) && apart.every(Boolean),
  "four blinking bars, plain, delayed half a cycle, at double speed and plain again, are each lit and dull as their "
    + "timing tells, read at four ticks of the cycle",
  `timings ${seen[0].report.timings}; ${told}; ${apart.map((each, i) => `bar ${i} ${each ? "apart" : "not apart"}`)
    .join(", ")}`);
  const casts = seen.every((each) => each.report.lights !== "");
  expect(!casts || seen.every((each) => each.report.lights.includes("blink:1.00")
    && each.report.lights.includes("blink:0.00")),
  `the bars timed apart ${casts ? "cast lights apart, lit and dark at once" : "cast no lights, as no renderer runs"}`,
  seen.map((each) => `tick ${each.report.tick}: ${each.report.lights || "none"}`).join("; "));
  expect(set.steady.delay === "No delay" && !set.steady.delayActive && set.steady.speed === "Speed: normal"
    && !set.steady.speedActive && set.blink.delayActive && set.blink.speedActive
    && set.delays.join(" > ") === "Delay: 1/2 of the cycle > Delay: 5/12 of the cycle > Delay: 1/2 of the cycle"
    && set.sped === "Speed: double" && set.drawn === "6:fast" && set.kept.delay === "Delay: 1/2 of the cycle"
    && !set.kept.delayActive && set.kept.speed === "Speed: double" && !set.kept.speedActive && set.saved === "6:fast",
  "the designer's delay and speed are greyed for steady, stepped on and back with Shift once Blink is picked, taken "
    + "by the bar drawn, greyed with their values kept for steady again, and saved into the sign",
  `steady: ${timingTold(set.steady)}; blink: ${timingTold(set.blink)}; stepped ${set.delays.join(" > ")}, `
    + `${set.sped}; drawn ${set.drawn || "none"}; steady again: ${timingTold(set.kept)}; saved ${set.saved || "none"}`);
}

// The designer's delay and speed buttons as the screen lists them: each one's label, its key and whether it takes a
// click.
function timingButtons(node) {
  const rows = (must(node, "screen").rows ?? []).filter((row) => row.kind === "button");
  const delay = rows.find((row) => row.label === "No delay" || row.label.startsWith("Delay: ")) ?? {};
  const speed = rows.find((row) => row.label.startsWith("Speed: ")) ?? {};
  return { delay: delay.label, delayKey: delay.key, delayActive: delay.active !== false, speed: speed.label,
    speedKey: speed.key, speedActive: speed.active !== false };
}

function timingTold(buttons) {
  return `${buttons.delay}${buttons.delayActive ? "" : " (greyed)"}, ${buttons.speed}`
    + `${buttons.speedActive ? "" : " (greyed)"}`;
}

/**
 * The timing play's turn in the designer, a blank sign in hand: the delay and speed buttons for steady, then for
 * Blink; the delay's labels after six clicks, a Shift-click and a click; the speed's after a click; the bar drawn's
 * timing; the buttons for Steady again; and the timing Done saves into the sign in hand.
 */
function timingSet(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const missing = { delay: "", delayActive: false, speed: "", speedActive: false };
  if (openDesigner(node, x, y, row).open !== true) {
    return { steady: missing, blink: missing, delays: [], sped: "", drawn: "", kept: missing, saved: "" };
  }
  const steady = timingButtons(node);
  clickButtons(node, "Effect: Steady");
  clickOption(node, "Effect: Blink");
  const blink = timingButtons(node);
  for (let i = 0; i < 6; i++) {
    must(node, `click ${timingButtons(node).delayKey}; wait 3t`);
  }
  const delays = [timingButtons(node).delay];
  must(node, `key down left.shift; wait 2t; click ${timingButtons(node).delayKey}; wait 3t; key up left.shift; `
    + "wait 2t");
  delays.push(timingButtons(node).delay);
  must(node, `click ${timingButtons(node).delayKey}; wait 3t`);
  delays.push(timingButtons(node).delay);
  must(node, `click ${timingButtons(node).speedKey}; wait 3t`);
  const sped = timingButtons(node).speed;
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const drawn = designer(node).timings;
  screenshot(node, "timing-designer");
  clickButtons(node, "Effect: Blink");
  clickOption(node, "Effect: Steady");
  const kept = timingButtons(node);
  clickButtons(node, "Done");
  must(node, "wait 10t");
  return { steady, blink, delays, sped, drawn, kept, saved: held(node).timings };
}
