// The tubes' effects (F09), drawn by the game's clock, buzzing and set in the designer, and lit with Luminel.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { hangSquare, onSign } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { glow, leans, LIT_LEANS } from "../light.mjs";
import { BLINK, stepToPhase, WRITE_ON, WRITING } from "../phases.mjs";
import { clickButtons, clickOption, clickPixels, designer, hoverOption, openDesigner } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  effects: { run: checkEffects, stepsClock: true,
    about: "each tube's effect drawn by the game's clock, its buzz, and in the designer" },
  "effects-lit": { run: checkEffectsLit, needs: "luminel", stepsClock: true,
    about: "with Luminel, a blinking tube's light snaps on and off with it" },
};

/** A sign three blocks square of six pink bars, from the top: steady, flicker, blink, pulse, chase and write-on. */
const SIX_EFFECTS = {
  width: 3, height: 3, backing: "none",
  tubes: ["steady", "flicker", "blink", "pulse", "chase", "write_on"].map((effect, i) => ({
    points: [[4, 44 - 8 * i], [44, 44 - 8 * i]], closed: false, color: PINK, effect,
  })),
};

/** A sign two blocks square of sixteen flickering pink bars, each stuttering its own way. */
const FLICKERS = {
  width: 2, height: 2, backing: "none",
  tubes: Array.from({ length: 16 }, (_, i) => ({
    points: [[4, 1 + 2 * i], [28, 1 + 2 * i]], closed: false, color: PINK, effect: "flicker",
  })),
};

/** A pink bar across a sign two blocks wide, blinking. */
const BLINKING_BAR = {
  width: 2, height: 1, backing: "none",
  tubes: [{ points: [[4, 8], [28, 8]], closed: false, color: PINK, effect: "blink" }],
};

/**
 * Waits out the next buzz due of the sign hung at a block (neonart:glow), at most four minutes off: how many ticks off
 * it fell due, -1 for none, and how many buzzes this client played meanwhile.
 */
function buzzWaited(node, [x, y, z]) {
  const before = glow(node, x, y, z);
  const due = before.buzzNext < 0 ? -1 : before.buzzNext - before.tick;
  if (due >= 0) {
    must(node, `wait ${due + 10}t`, due / 20 + 60);
  }
  return { due, heard: glow(node, x, y, z).buzzes - before.buzzes };
}

// The tubes' effects (F09), at midnight on a white wall. A sign of six pink bars, one for each effect, hangs, and with
// the game's ticks frozen and stepped to chosen ticks, its blinking bar is lit at a tick it is on and dull at one it is
// off, while its steady bar reads the same at both, as Neon Art's glow command says each tube is; its write-on bar,
// half written, lit at its start and dull at its end. Unfrozen, a sign of sixteen flickering tubes buzzes as the first
// of them stutters, as neonart:glow says one falls due, with the player beside it, and not with the player 20 blocks
// off. In the designer, the effect button sets the next tube
// blinking, and the picture of a tube drawn so is painted again tick by tick, but no longer once it is undone.
// Screenshotted on and off, half written, four times running over two seconds, and in the designer.
function checkEffects(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 128;
  must(node, `server fill ${x - 9} ${y} ${row} ${x + 9} ${y + 6} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, SIX_EFFECTS, x - 1, y + 1, row);
  const sign = [x - 1, y + 1, row + 1];
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2.5},${row + 6} look ${x + 0.5},${y + 2.5},${row + 1}; wait 20t; tick freeze`);
  // A point on a bar, its middle unless told how many pixels across, at the tubes' axis off the wall.
  const bar = (i, across = 24) => `@${onSign(x, y, row, across, 44 - 8 * i, 1.5)}`;
  const read = () => must(node, `pixels steady=${bar(0)} blink=${bar(2)} start=${bar(5, 6)} end=${bar(5, 42)} `
    + "r=0.04");
  const on = stepToPhase(node, sign, 2 * BLINK, 2);
  const lit = read();
  screenshot(node, "effects-on");
  const off = stepToPhase(node, sign, 2 * BLINK, BLINK + 2);
  const dull = read();
  screenshot(node, "effects-off");
  const writing = stepToPhase(node, sign, WRITE_ON, WRITING / 2);
  const written = read();
  screenshot(node, "effects-writing");
  must(node, "tick unfreeze; wait 5t");
  // Watched running, as no one frame shows an effect: four frames over two seconds.
  for (const frame of [1, 2, 3, 4]) {
    must(node, "wait 7t");
    screenshot(node, `effects-running-${frame}`);
  }
  const told = (report) => `tick ${report.tick}: ${report.effects} at ${report.brightness}`;
  expect(on.effects === "steady flicker blink pulse chase write_on" && lit.blink.luma > 2 * dull.blink.luma
    && Math.abs(lit.steady.luma - dull.steady.luma) <= lit.steady.luma / 10
    && on.brightness.split(" ")[2] === "1.00" && off.brightness.split(" ")[2] === "0.00",
  "a blinking bar is lit while it is on and dull while it is off, a steady one alike at both",
  `blink ${Math.round(lit.blink.luma)} on and ${Math.round(dull.blink.luma)} off, steady `
    + `${Math.round(lit.steady.luma)} and ${Math.round(dull.steady.luma)}; ${told(on)}; ${told(off)}`);
  expect(written.start.luma > 2 * written.end.luma,
    "a write-on bar half written is lit at its start and dull at its end",
    `start ${Math.round(written.start.luma)}, end ${Math.round(written.end.luma)}; ${told(writing)}`);
  hangSquare(node, FLICKERS, x + 4, y + 1, row);
  const flickers = [x + 4, y + 1, row + 1];
  must(node, `server tp @p ${x + 5} ${y} ${row + 4.5} 180 0; wait 5t`);
  const near = buzzWaited(node, flickers);
  must(node, `server tp @p ${x + 5} ${y} ${row + 24.5} 180 0; wait 5t`);
  const far = buzzWaited(node, flickers);
  expect(near.due >= 0 && near.heard > 0 && far.due >= 0 && far.heard === 0,
    "flickering tubes buzz as the first of them stutters beside the sign, and not 20 blocks off",
    `${near.heard} buzzes as one fell due ${near.due} ticks on beside it; ${far.heard} as one fell due ${far.due} `
      + "ticks on 20 blocks off");
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row + 10);
  if (opened.open !== true) {
    expect(false, "the designer opens to set an effect", `not open ${opened.err ?? ""}`);
    return;
  }
  clickButtons(node, "Effect: Steady");
  const listed = designer(node);
  const about = hoverOption(node, "Effect: Blink");
  screenshot(node, "effects-menu");
  clickOption(node, "Effect: Blink");
  const picked = designer(node);
  clickButtons(node, "Effect: Blink");
  must(node, "key press escape; wait 3t");
  const escaped = designer(node);
  clickButtons(node, "Effect: Blink");
  clickPixels(node, [[4, 8]]);
  const clickedOff = designer(node);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const blinking = designer(node);
  must(node, "wait 15t");
  const later = designer(node);
  screenshot(node, "effects-designer");
  clickButtons(node, "Undo");
  const undone = designer(node);
  must(node, "wait 15t");
  const still = designer(node);
  clickButtons(node, "Cancel");
  expect(listed.menu === "Steady*|Flicker|Blink|Pulse|Chase|Write-on"
    && about.said === "On and off, once a second at normal speed" && picked.menu === "" && picked.open
    && escaped.menu === "" && escaped.open && clickedOff.menu === "" && clickedOff.drawing === 0,
  "the effect button opens a menu of the effects, the next tube's selected, the hint saying what the one under the "
    + "mouse does, shut by a pick, by Escape and by a click off it, which lays no point",
  `listed ${listed.menu || "nothing"}; Blink under the mouse: "${about.said}"; after a pick ${picked.menu || "shut"}, `
    + "after Escape "
    + `${escaped.menu || "shut"}, after a click off it ${clickedOff.menu || "shut"} with ${clickedOff.drawing} `
    + `${escaped.menu || "shut"}, after a click off it ${clickedOff.menu || "shut"} with ${clickedOff.drawing} `
    + "points laid");
  expect(blinking.effect === "blink" && blinking.effects === "blink" && later.painted > blinking.painted
    && undone.tubes === 0 && still.painted === undone.painted,
  "the effect picked sets the next tube blinking, its picture painted again tick by tick, and not once undone",
  `next ${blinking.effect}, tubes ${blinking.effects || "none"}, painted at ${blinking.painted} then `
    + `${later.painted}; undone ${undone.tubes} tubes, painted at ${undone.painted} then ${still.painted}`);
}

// With Luminel, the light follows its tubes' effect: a blinking bar on a white wall at midnight lights the wall beside
// it pink while it is on and leaves it as the moon has it, pink no longer, while it is off, snapping. The game's ticks
// frozen and stepped to the tick it lights and the tick it goes dark, its light is cast lit whole and then not at all,
// on the very tick its tube is (neonart:glow). Screenshotted on and off.
function checkEffectsLit(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 136;
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 6} ${y + 4} ${row} minecraft:white_concrete; `
    + "server time set midnight; server weather clear");
  hangSquare(node, BLINKING_BAR, x, y + 1, row);
  const sign = [x, y + 1, row + 1];
  // The player stands behind the camera, clear of the effects play's wall a row on (z - 128): inside it, the game
  // draws the wall's face over the whole picture, and the signs before it, now solid, keep the player from being
  // pushed out.
  must(node, `server tp @p ${x + 1} ${y} ${row + 7.5} 180 0; `
    + `camera at ${x + 1},${y + 1.5},${row + 7} look ${x + 1},${y + 1.5},${row + 1}; wait 60t; tick freeze`);
  const wall = `@${x - 0.5},${y + 1.5},${row + 1.02}`;
  const on = stepToPhase(node, sign, 2 * BLINK, 0);
  const lit = must(node, `pixels wall=${wall} r=0.15`).wall;
  screenshot(node, "effects-lit-on");
  const off = stepToPhase(node, sign, 2 * BLINK, BLINK);
  const dark = must(node, `pixels wall=${wall} r=0.15`).wall;
  screenshot(node, "effects-lit-off");
  must(node, "tick unfreeze; wait 5t; camera reset; server time set noon");
  expect(leans(lit, "r") >= LIT_LEANS && leans(dark, "r") < LIT_LEANS / 3 && lit.luma > dark.luma,
    "with Luminel, a blinking bar lights the wall pink while it is on and leaves it unlit while it is off",
    `wall ${Math.round(lit.luma)} luma leaning ${Math.round(leans(lit, "r"))} red on, ${Math.round(dark.luma)} `
      + `leaning ${Math.round(leans(dark, "r"))} off`);
  expect(on.lights === "blink:1.00" && on.brightness === "1.00" && off.lights === "blink:0.00"
    && off.brightness === "0.00",
  "its light lights and goes dark on the very tick its tube does",
  `tick ${on.tick}: tube ${on.brightness}, light ${on.lights || "none"}; tick ${off.tick}: tube ${off.brightness}, `
    + `light ${off.lights || "none"}`);
}
