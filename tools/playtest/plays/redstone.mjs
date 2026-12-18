// A sign switched by redstone: set off while powered by a daylight sensor, dark by day and lit by night.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { MOD_ID, SIGN } from "../items.mjs";
import { hangSquare, onSign, takeDown } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { glow } from "../light.mjs";
import { clickButtons, clickOption, clickPixels, designer, held, openDesigner } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  redstone: { run: checkRedstone,
    about: "a sign set off while powered by a daylight sensor is dark by day and lit by night" },
};

// A pink bar two blocks across, always on, and F11's night sign: the same bar set off while powered, so a daylight
// sensor beside it lights it only by night.
const DAY_BAR = {
  width: 2, height: 1, backing: "none", tubes: [{ points: [[4, 8], [28, 8]], closed: false, color: PINK }],
};
const NIGHT_BAR = { ...DAY_BAR, switching: "off_while_powered" };
// The ways of answering redstone, as the designer's menu lists them.
const SWITCHING_LABELS = ["Always on", "On while powered", "Off while powered"];

// A night sign (off while powered) hung on a white wall beside a daylight sensor, an always-on bar beside it out of the
// sensor's reach, across a day (F11): at noon, the sensor powered, the night sign is switched off, its cells (on the
// server) and this client agreeing, its tube dull glass beside the other's (at most 0.6 as bright, read on the tubes'
// axis, and told as 0 by neonart:glow), and it casts no light; at midnight it is on again, lit as the other is (at
// least 0.8 as bright, as Luminel on 1.21.1 draws one of two like bars brighter than the other, whichever switched),
// and casts its lights again. The lights are told only with a light renderer, which casts them. Each time read 60 ticks
// after it is set, as a daylight sensor looks at the sky once a second; screenshotted at both. In the designer, the
// redstone menu lists the three ways, always on selected, and on while powered and then off while powered are picked
// from it, which Done saves into the sign in hand; screenshotted. Lit at midnight and switched off at noon again, the
// night sign goes out with a buzz heard with the player 4 blocks before it, and not 20 off. The build is taken down
// after, as it stands in the billboard's sight of its rows street.
function checkRedstone(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 192;
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 7} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 6} ${y - 1} ${row + 1} ${x + 7} ${y - 1} ${row + 9} minecraft:white_concrete; `
    + "server weather clear");
  hangSquare(node, NIGHT_BAR, x - 3, y + 1, row);
  hangSquare(node, DAY_BAR, x + 2, y + 1, row);
  must(node, `server setblock ${x - 4} ${y + 1} ${row + 1} minecraft:daylight_detector`);
  const noon = nightSignAt(node, x, y, row, "noon");
  const midnight = nightSignAt(node, x, y, row, "midnight");
  must(node, "camera reset");
  const near = goneOut(node, x, y, row, 4);
  const far = goneOut(node, x, y, row, 20);
  send(node, "?server time set noon");
  const set = switchingSet(node, x, y, row + 10);
  takeDown(node, [[[x - 6, y, row + 1], [x + 7, y + 4, row + 1]], [[x - 6, y, row], [x + 7, y + 4, row]],
    [[x - 6, y - 1, row + 1], [x + 7, y - 1, row + 9], "minecraft:grass_block"]]);
  const told = (at) => `server ${at.server ? "on" : "off"}, client ${at.night.on ? "on" : "off"} at `
    + `${at.night.brightness}, `
    + `${Math.round(at.lumas.night)} luma against ${Math.round(at.lumas.day)}, lights "${at.night.lights}" against `
    + `"${at.day.lights}"`;
  const casts = noon.day.lights !== "";
  expect(noon.server === false && noon.night.on === false && noon.day.on === true
    && noon.lumas.night <= noon.lumas.day * 0.6 && noon.night.brightness === "0.00" && noon.night.lights === "",
    "a sign set off while powered beside a daylight sensor is switched off by day, dull and casting no light",
    told(noon));
  expect(midnight.server === true && midnight.night.on === true
    && midnight.lumas.night >= midnight.lumas.day * 0.8
    && (!casts || midnight.night.lights !== ""),
    `at midnight it is switched on, lit as an always-on sign is${casts ? ", casting its lights again" : ""}`,
    told(midnight));
  const went = (out) => `${out.heard} heard as it went from ${out.was ? "on" : "off"} to ${out.now ? "on" : "off"}`;
  expect(near.was && !near.now && near.heard === 1 && far.was && !far.now && far.heard === 0,
    "a sign switched off goes out with a buzz heard 4 blocks before it, and not 20 blocks off",
    `4 blocks before it ${went(near)}; 20 blocks off ${went(far)}`);
  expect(set.menu === "Always on*|On while powered|Off while powered"
    && set.labels === "Always on > On while powered > Off while powered" && set.designer === "off_while_powered"
    && set.saved === "off_while_powered",
  "the designer's redstone button opens a menu of the ways of answering redstone, each picked in turn, saved by Done",
  `listed ${set.menu || "nothing"}; ${set.labels || "not open"}; the designer holds ${set.designer}, the sign in `
    + `hand ${set.saved}`);
}

/**
 * A blank sign's designer opened from x y row: on while powered and then off while powered picked from its redstone
 * menu, a bar drawn and the design saved with Done; what the menu listed first, the labels the button showed, and the
 * switching the designer and then the sign in hand held.
 */
function switchingSet(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  if (openDesigner(node, x, y, row).open !== true) {
    return { menu: "", labels: "", designer: "", saved: "" };
  }
  const label = () => (must(node, "screen").rows ?? []).filter((each) => each.kind === "button")
    .map((each) => each.label).find((text) => SWITCHING_LABELS.includes(text)) ?? "none";
  const labels = [label()];
  clickButtons(node, labels[0]);
  const { menu } = designer(node);
  screenshot(node, "redstone-menu");
  clickOption(node, SWITCHING_LABELS[1]);
  labels.push(label());
  clickButtons(node, labels[1]);
  clickOption(node, SWITCHING_LABELS[2]);
  labels.push(label());
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const report = designer(node);
  screenshot(node, "redstone-designer");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  return { menu, labels: labels.join(" > "), designer: report.switching, saved: held(node).switching };
}

/**
 * The redstone check's night sign lit at midnight and switched off at noon by its daylight sensor, with the player so
 * many blocks before it: whether it was on and is on after, and how many signs this client heard go out meanwhile.
 */
function goneOut(node, x, y, row, away) {
  // From 26.1 on, setting the clock to the time it already shows is refused.
  send(node, "?server time set midnight");
  must(node, `server tp @p ${x - 1.5} ${y} ${row + away + 1.5} 180 0; wait 60t`);
  const before = glow(node, x - 3, y + 1, row + 1);
  send(node, "?server time set noon");
  must(node, "wait 60t");
  const after = glow(node, x - 3, y + 1, row + 1);
  return { was: before.on, now: after.on, heard: after.outs - before.outs };
}

function nightSignAt(node, x, y, row, time) {
  // From 26.1 on, setting the clock to the time it already shows is refused.
  send(node, `?server time set ${time}`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2},${row + 8} look ${x + 0.5},${y + 2},${row + 1}; wait 60t`);
  const [onServer] = send(node, `?server execute if block ${x - 3} ${y + 1} ${row + 1} ${MOD_ID}:neon_sign[on=true]`);
  const bar = (anchor) => `@${onSign(anchor + 1, y, row, 16, 8, 1.5)}`;
  const seen = must(node, `pixels night=${bar(x - 3)} day=${bar(x + 2)} r=0.04`);
  screenshot(node, `redstone-${time}`);
  return {
    server: onServer.ok !== false, night: glow(node, x - 3, y + 1, row + 1), day: glow(node, x + 2, y + 1, row + 1),
    lumas: { night: seen.night.luma, day: seen.day.luma },
  };
}
