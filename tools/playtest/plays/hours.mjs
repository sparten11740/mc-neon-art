// A sign lit through some hours of the day: hung lit at night, dark at noon and lit at 19:00; and the hours set on the
// designer's day dial, from its presets, by dragging an end of its arc, and by the keyboard.

import { must, mustAll, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot, screenshot } from "../shots.mjs";
import { MOD_ID, SIGN } from "../items.mjs";
import { hangSquare, placed, takeDown } from "../sign.mjs";
import { PINK } from "../designs.mjs";
import { glow } from "../light.mjs";
import { clickButtons, clickOption, clickPixels, designer, held, hoverOption, openDesigner, SHORTCUT }
  from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "lit-hours": { run: checkHours,
    about: "a sign lit at night is dark at noon and lit at 19:00, its hours set on the designer's day dial" },
};

// A pink bar two blocks across lit at night, from 18:00 to 6:00, and the same bar lit all day beside it.
const DAY_BAR = {
  width: 2, height: 1, backing: "none", tubes: [{ points: [[4, 8], [28, 8]], closed: false, color: PINK }],
};
const NIGHT_BAR = { ...DAY_BAR, hours: [18, 6] };
// The dial's menu while hours none of its presets holds are set: the four presets alone, none marked.
const PRESETS = "Always|At night|In the evening|By day";
// What the hint says with an end of the arc under the mouse or with the keyboard's focus: the end, then how to step it.
const stepHint = (end) => `${end} \u2013 scroll or Left/Right: an hour, Shift: three`;
// The radius of the dial's track's middle, where an end's ring stands, in the screen's units (DayDial).
const TRACK_MIDDLE = 39;

// A night sign hung on a white wall beside a bar lit all day: at noon it is switched off, its cells (on the server) and
// this client agreeing, and at 19:00 on, each read 40 ticks after the time is set, as a sign with hours looks at the
// clock once a second; the sign hung says its hours. Screenshotted at both. In the designer, the hours button opens
// the day's dial beside its four presets alone, all day held; the dial shows a preset's hours under the mouse; At
// night picked; the arc's off end dragged from 6:00 to 2:00, read and shot while held, the presets following it, set
// as it is let go and undone as one change; the keyboard's focus taken past the presets to the off end on the dial,
// the hint saying how to step it, and Right stepping it two hours later; a bare press on the track at 3:00 moving the
// nearer end there; a press at noon dragged back to 10:00 beginning an arc of its own, its on end held; the mouse over
// the off end's ring saying how to step it, and the wheel there stepping it an hour later; the arc pressed inside and
// dragged two hours later sliding whole, the presets following; the hours button, pointed at, saying whether the sign
// is lit now; and Done saves the hours into the sign in hand. The build is taken down after.
function checkHours(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 216;
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 7} ${y + 4} ${row} minecraft:white_concrete; `
    + `server fill ${x - 6} ${y - 1} ${row + 1} ${x + 7} ${y - 1} ${row + 9} minecraft:white_concrete; `
    + "server weather clear");
  hangSquare(node, NIGHT_BAR, x - 3, y + 1, row);
  hangSquare(node, DAY_BAR, x + 2, y + 1, row);
  const noon = signsAt(node, x, y, row, "noon", "noon");
  const evening = signsAt(node, x, y, row, "13000", "evening");
  const hung = placed(node, [x - 3, y + 1, row + 1]);
  must(node, "camera reset");
  send(node, "?server time set noon");
  const set = hoursSet(node, x, y, row + 6);
  takeDown(node, [[[x - 6, y, row + 1], [x + 7, y + 4, row + 1]], [[x - 6, y, row], [x + 7, y + 4, row]],
    [[x - 6, y - 1, row + 1], [x + 7, y - 1, row + 9], "minecraft:grass_block"]]);
  const told = (at) => `server ${at.server ? "on" : "off"}, client ${at.night.on ? "on" : "off"}, the bar lit all `
    + `day ${at.day.on ? "on" : "off"}`;
  expect(hung.hours === "18-6" && noon.server === false && noon.night.on === false && noon.day.on === true,
    "a sign lit from 18:00 to 6:00 is switched off at noon, the sign lit all day beside it on",
    `hung lit ${hung.hours}; at noon ${told(noon)}`);
  expect(evening.server === true && evening.night.on === true,
    "at 19:00 it is switched on within a second", `at 19:00 ${told(evening)}`);
  expect(set.button === "Lit: Always" && set.menu === "Always*|At night|In the evening|By day"
    && set.opened.startsWith("0-0@") && set.preview.startsWith("18-6:preview@")
    && set.startHint === "Press the ring at the hour it should come on",
  "the hours button opens the day's dial beside its four presets alone, all day held, saying where to press to "
    + "begin, and "
    + "shows a preset's hours under the mouse, without ends to drag",
  `button ${set.button}; listed ${set.menu || "nothing"}; the dial showed ${set.opened || "nothing"}, `
    + `${set.preview || "nothing"} over At night; the hint said "${set.startHint}"`);
  expect(set.picked === "18-6" && set.holding.startsWith("18-2:to@") && set.holdingMenu === PRESETS
    && set.dragged === "18-2" && set.undone === "18-6",
  "At night picked; the arc's off end dragged from 6:00 to 2:00, held as it goes, the presets following it, set as it "
    + "is let go, undone as one",
  `picked ${set.picked}; while held ${set.holding || "nothing"}, listed ${set.holdingMenu || "nothing"}; let go `
    + `${set.dragged}; undone ${set.undone}`);
  expect(set.focusDial.startsWith("18-6:focus-to@") && set.focusHint === stepHint("Off at 6:00")
    && set.focusSaid === "Off at 6:00" && set.stepped === "18-8" && set.steppedSaid === "Off at 8:00"
    && set.escaped === "" && set.reopened !== "",
  "the keyboard's focus taken past the presets to the off end on the dial, the hint naming it and saying how to step "
    + "it, the narrator its hour; Right stepping it two hours later, the narrator saying the new hour; Escape "
    + "shutting the dial with the focus back on the hours button, which Enter presses to open it again",
  `the dial showed ${set.focusDial || "nothing"}, the hint said "${set.focusHint}", the narrator "${set.focusSaid}"; `
    + `stepped ${set.stepped}, the narrator "${set.steppedSaid}"; after Escape the dial showed `
    + `"${set.escaped}", after Enter "${set.reopened}"`);
  expect(set.clicked === "18-3" && set.begun.startsWith("10-12:from@") && set.dragged2 === "10-12"
    && set.overHint === stepHint("Off at 12:00") && set.wheeled === "10-14",
  "a bare press at 3:00 moves the nearer end there; a press at noon dragged back to 10:00 begins its own arc over "
    + "the hours it crossed, its on end held; the mouse over the off end's ring says how to step it, and the wheel "
    + "there steps it two notches later, on as the end moves from under the mouse",
  `pressed at 3:00: ${set.clicked}; dragged back from noon: ${set.begun || "nothing"} held, ${set.dragged2} let go; `
    + `over the off end the hint said "${set.overHint}"; the wheel: ${set.wheeled}`);
  expect(set.slid.startsWith("12-16:slid@") && set.slidMenu === PRESETS && set.dragged3 === "12-16",
  "the arc pressed inside at 11:30 and dragged two hours later slides whole, the presets following",
  `while held ${set.slid || "nothing"}, listed ${set.slidMenu || "nothing"}; let go ${set.dragged3}`);
  expect(set.now === "Lit now, off at 16:00" && set.saved === "12-16",
    "the hours button, pointed at noon, says the sign is lit now and when it goes off; Done saves the hours",
    `the button said "${set.now}"; the sign in hand lit ${set.saved}`);
}

// The night sign and the bar beside it at a time of day, set and waited 40 ticks: whether the night sign is on, on the
// server and on this client, and how each glows; screenshotted.
function signsAt(node, x, y, row, time, label) {
  // From 26.1 on, setting the clock to the time it already shows is refused.
  send(node, `?server time set ${time}`);
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x + 0.5},${y + 2},${row + 8} look ${x + 0.5},${y + 2},${row + 1}; wait 40t`);
  const [onServer] = send(node, `?server execute if block ${x - 3} ${y + 1} ${row + 1} ${MOD_ID}:neon_sign[on=true]`);
  screenshot(node, `hours-${label}`);
  return {
    server: onServer.ok !== false, night: glow(node, x - 3, y + 1, row + 1), day: glow(node, x + 2, y + 1, row + 1),
  };
}

/**
 * A blank sign's designer opened from x y row, its hours set on the day's dial: what the hours button said, what its
 * menu listed and the dial showed, then over At night; At night picked; the off end dragged to 2:00, as held and as let
 * go, and undone; the off end stepped two later with the keyboard; a bar drawn and the design saved with Done; and the
 * hours the sign in hand holds.
 */
function hoursSet(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const none = { button: "", menu: "", opened: "", preview: "", picked: "", holding: "", holdingMenu: "", dragged: "",
    undone: "", focusDial: "", focusHint: "", focusSaid: "", stepped: "", steppedSaid: "", escaped: "", reopened: "",
    saved: "", startHint: "", clicked: "", begun: "", dragged2: "", overHint: "", wheeled: "", slid: "", slidMenu: "",
    dragged3: "", now: "" };
  if (openDesigner(node, x, y, row).open !== true) {
    return none;
  }
  const button = hoursButton(node);
  clickButtons(node, button);
  const opened = designer(node);
  screenshot(node, "hours-dial");
  const preview = hoverOption(node, "At night").dial;
  screenshot(node, "hours-dial-preview");
  clickOption(node, "At night");
  const picked = designer(node).hours;
  clickButtons(node, hoursButton(node));
  const [, , middleX, middleY] = designer(node).dial.split("@")[1].split(",").map(Number);
  const ring = (hour) => {
    const angle = Math.PI - (hour - 6) * Math.PI / 12;
    return [Math.round(middleX + TRACK_MIDDLE * Math.cos(angle)), Math.round(middleY - TRACK_MIDDLE * Math.sin(angle))]
      .join(",");
  };
  // Held and pulled round in one script, as Blockpilot lets a held button go as the script that held it ends.
  const pulled = mustAll(node, `cursor ${ring(6)}; wait 3t; mouse down left; wait 3t; cursor ${ring(4)}; wait 3t; `
    + `cursor ${ring(2)}; wait 3t; neonart:designer; screenshot 1280; mouse up left; wait 3t`);
  const holding = pulled.find((reply) => "dial" in reply)?.dial ?? "";
  const holdingMenu = pulled.find((reply) => "dial" in reply)?.menu ?? "";
  keepShot(node, "hours-dragging", pulled.find((reply) => reply.file)?.file);
  const dragged = designer(node).hours;
  must(node, `key press ${SHORTCUT}+z; wait 3t`);
  const undone = designer(node).hours;
  const { focusDial, focusHint, focusSaid, stepped, steppedSaid, escaped, reopened } = stepOffEnd(node);
  const { clicked, begun, dragged2, overHint, wheeled } = pressAndWheel(node, ring);
  const { slid, slidMenu, dragged3 } = slide(node, ring);
  must(node, "key press escape; wait 3t");
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  const [left, top, across, up] = buttonRow(node, hoursButton(node)).bounds;
  must(node, `cursor ${left + Math.floor(across / 2)},${top + Math.floor(up / 2)}; wait 3t`);
  const now = designer(node).said;
  screenshot(node, "hours-designer");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  return { button, menu: opened.menu, opened: opened.dial, preview, picked, holding, holdingMenu, dragged, undone,
    focusDial, focusHint, focusSaid, stepped, steppedSaid, escaped, reopened, saved: held(node).hours, startHint:
    opened.said, clicked, begun, dragged2, overHint, wheeled, slid, slidMenu, dragged3, now };
}

// With the dial open on 18:00 to 8:00: a bare press on the track at 3:00, inside the arc and nearer its off end; a
// press at noon, off the arc, dragged back through 11:00 to 10:00 and read while held; and the mouse over the off
// end's ring at noon, the hint read, and the wheel turned a notch up there twice, the end moving from under the mouse
// with the first. The hours after each.
function pressAndWheel(node, ring) {
  mustAll(node, `cursor ${ring(3)}; wait 3t; mouse down left; wait 3t; mouse up left; wait 3t`);
  const clicked = designer(node).hours;
  const pulled = mustAll(node, `cursor ${ring(12)}; wait 3t; mouse down left; wait 3t; cursor ${ring(11)}; wait 3t; `
    + `cursor ${ring(10)}; wait 3t; neonart:designer; screenshot 1280; mouse up left; wait 3t`);
  const begun = pulled.find((reply) => "dial" in reply)?.dial ?? "";
  keepShot(node, "hours-begun", pulled.find((reply) => reply.file)?.file);
  const dragged2 = designer(node).hours;
  must(node, `cursor ${ring(12)}; wait 3t`);
  const overHint = designer(node).said;
  must(node, `scroll 1 ${ring(12)}; wait 3t; scroll 1 ${ring(12)}; wait 3t`);
  return { clicked, begun, dragged2, overHint, wheeled: designer(node).hours };
}

// With the dial open on 10:00 to 14:00: a press inside the arc at 11:30, clear of both ends' rings, dragged through
// 12:30 to 13:30, read and shot while held, then let go. The dial and its presets while held, and the hours after.
function slide(node, ring) {
  const pulled = mustAll(node, `cursor ${ring(11.5)}; wait 3t; mouse down left; wait 3t; cursor ${ring(12.5)}; `
    + `wait 3t; cursor ${ring(13.5)}; wait 3t; neonart:designer; screenshot 1280; mouse up left; wait 3t`);
  const read = pulled.find((reply) => "dial" in reply);
  keepShot(node, "hours-slid", pulled.find((reply) => reply.file)?.file);
  return { slid: read?.dial ?? "", slidMenu: read?.menu ?? "", dragged3: designer(node).hours };
}

// The last button on the screen with a label, as a menu's options are added after the buttons behind them.
function buttonRow(node, label) {
  const row = (must(node, "screen").rows ?? []).filter((each) => each.kind === "button" && each.label === label).at(-1);
  if (!row) {
    throw new Error(`no ${label} button on the screen`);
  }
  return row;
}

// The hours button's label, whatever hours it says: the button whose label starts "Lit: ".
function hoursButton(node) {
  return (must(node, "screen").rows ?? []).filter((each) => each.kind === "button")
    .map((each) => each.label).find((text) => text.startsWith("Lit: ")) ?? "none";
}

// The dial opened again, the keyboard's focus put on its off end by Down, the sixth place it goes (the four presets,
// then the on end and the off end on the dial), the dial, the hint and the narrator read, Right pressed twice, then
// Escape and Enter: the dial, the hint and the narrator's words with the focus there, the hours the design holds after
// and its words, and the dial after Escape and after Enter, which opens it again from the hours button, as Escape
// gives the button the focus back.
function stepOffEnd(node) {
  clickButtons(node, hoursButton(node));
  must(node, `${"key press down; wait 2t; ".repeat(6)}`);
  const { dial: focusDial, said: focusHint, narrated: focusSaid } = designer(node);
  must(node, "key press right; wait 2t; key press right; wait 2t");
  screenshot(node, "hours-stepped");
  const after = designer(node);
  must(node, "key press escape; wait 3t");
  const escaped = designer(node).dial ?? "";
  must(node, "key press enter; wait 3t");
  const reopened = designer(node).dial ?? "";
  if (reopened === "") {
    clickButtons(node, hoursButton(node)); // open for the rest of the play, failed here alone
  }
  return { focusDial, focusHint, focusSaid, stepped: after.hours, steppedSaid: after.narrated, escaped, reopened };
}
