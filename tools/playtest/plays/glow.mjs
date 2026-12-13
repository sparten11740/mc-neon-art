// A sign's glow at midnight: Shop Frame's up close, from afar and in fog, and one's glow before another sign.

import { join } from "node:path";
import { must, REPLY_SECONDS, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot, screenshot, SHOTS } from "../shots.mjs";
import { readPng } from "../png.mjs";
import { hangSign, SIGN, signOf, standBefore, takeDown } from "../sign.mjs";
import { PINK_ARROW_BOARD } from "../designs.mjs";
import { templateSign } from "../template-signs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "glow-close": { run: checkGlowClose,
    about: "Shop Frame's glow up close, its corner from a block, the sign from eight and in fog, at midnight" },
  "glow-staggered": { run: checkGlowStaggered,
    about: "a sign's glow past its board in front of another sign, hung at midnight, for the order signs draw in" },
};

/** Whether a reply answered ok: neither failed nor skipped after a failure. */
const answered = (reply) => reply !== undefined && reply.ok !== false && !reply.skip;

/**
 * Shop Frame hung at midnight on black concrete, a row of blocks 264 south, and its glow screenshotted up close: its
 * upper left corner from a block off, where the frame's two tubes' glows meet, the whole sign from eight, and from
 * three blinded, its glow fading into the fog as the tubes do. Up close its glow must fade out smoothly: along a row
 * out from the frame and one inside it, clear of the tubes, no two neighboring pixels may differ by more than
 * GLOW_STEP, as they do where the glow is cut off. With a light renderer, whose light the halo fades to KEEP for, the
 * corner is shot too as soon as a frame writes the halo over the light as the sign is hung (neonart:halos), kept for
 * review with its steps measured; else it says why not. Where the game has Improved Transparency (from 1.21.11),
 * the corner is shot again with it on and held to the same steps (transparentCorner).
 */
function checkGlowClose(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 264;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const shop = templateSign(node, "Shop Frame");
    const left = x - Math.floor(shop.size[0] / 2);
    const corner = `${left + 0.5},${y + 1 + shop.size[1] - 0.5}`;
    const atCorner = `camera at ${corner},${row + 2} look ${corner},${row + 1} fov=70`;
    // Shot as soon as a frame writes the halo over the light as it is hung, the light fading in over a few ticks:
    // in the click's own script, or the light shows whole first.
    const [, fading, shot] = hangSign(node, shop.item, shop.size, left, y + 1, row, `${atCorner}; `
      + "wait neonart:halos until drawn>0 written>0 whole>0 every=1t timeout=5s; screenshot 1280");
    fadingShot(node, fading, shot);
    must(node, `${atCorner}; wait 40t`);
    screenshot(node, "glow-close-corner");
    const steps = glowSteps(join(SHOTS, node, "glow-close-corner.png"));
    expect(steps.most <= GLOW_STEP, "Shop Frame's glow fades out smoothly up close, never cut off", steps.text);
    transparentCorner(node, atCorner);
    const middle = `${left + shop.size[0] / 2},${y + 1 + shop.size[1] / 2}`;
    must(node, `camera at ${middle},${row + 9} look ${middle},${row + 1}; wait 40t`);
    screenshot(node, "glow-close-8-blocks");
    must(node, `server effect give @a minecraft:blindness 30 0 true; camera at ${middle},${row + 4} look ${middle},`
      + `${row + 1}; wait 60t`);
    screenshot(node, "glow-close-fog");
  } finally {
    send(node, "?server effect clear @a minecraft:blindness");
    send(node, "?camera reset");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 1]]]);
  }
}

// With a light renderer, Shop Frame's corner shot as a frame first wrote its halo over the light as it was hung, kept
// for review with its steps measured, not judged: the halo's strength then, as the light fades in, is not told, so a
// faint one would pass however it was cut. Else what kept it from being shot, said.
function fadingShot(node, fading, shot) {
  const missed = [[fading, `no halo written over a light (${fading?.err ?? "skipped"})`],
    [shot, `the screenshot failed (${shot?.err ?? "skipped"})`]].find(([reply]) => !answered(reply))?.[1];
  if (missed) {
    console.log(`       the halo over a light as Shop Frame was hung not shot: ${missed}`);
    return;
  }
  const steps = glowSteps(keepShot(node, "glow-close-fading", shot.file));
  console.log(`       the halo over a light as Shop Frame was hung, shot as a frame first wrote it (`
    + `${fading.written} of ${fading.whole} cells, at a strength not told), for review: ${steps.text}`);
}

// Where the game has Improved Transparency (from 1.21.11), Shop Frame's corner shot again with it on and held to the
// same steps: from 26.3 the eyes render type then cuts a picture's texels less than a tenth opaque, so the glow is
// drawn as cells instead. With a light renderer, whose light the glow is drawn over instead, it measures the halo. The
// option and the graphics preset it turns to custom put back as they were after, the put-back checked; where the game
// has no such option, said.
function transparentCorner(node, atCorner) {
  const [was] = send(node, "?option improvedTransparency");
  if (!answered(was)) {
    console.log("       Shop Frame's corner not shot with Improved Transparency: this game has no such option");
    return;
  }
  const [preset] = send(node, "?option graphicsPreset");
  try {
    must(node, "option improvedTransparency on", 30 + REPLY_SECONDS);
    must(node, `${atCorner}; wait 40t`);
    screenshot(node, "glow-close-corner-transparency");
    const steps = glowSteps(join(SHOTS, node, "glow-close-corner-transparency.png"));
    expect(steps.most <= GLOW_STEP, "with Improved Transparency on, Shop Frame's glow still fades out smoothly up "
      + "close, never cut off", steps.text);
  } finally {
    const back = [send(node, `?option improvedTransparency ${was.value}`, 30 + REPLY_SECONDS)[0],
      ...answered(preset) ? send(node, `?option graphicsPreset ${preset.value}`, 30 + REPLY_SECONDS) : []];
    expect(back.every(answered), "Improved Transparency and the graphics preset put back as they were",
      `improvedTransparency ${was.value}${answered(preset) ? `, graphicsPreset ${preset.value}` : ""}: `
        + back.map((reply) => (answered(reply) ? "back" : `not back (${reply?.err ?? "no reply"})`)).join(", "));
  }
}

// The most a glow's color may change between neighboring pixels of a row, 0-255, seen from a block off: far past
// what its fading gives (3 at most), far short of the step where a texel cutout or a nearest filter cuts it (19 on).
const GLOW_STEP = 8;

/**
 * The steepest steps of Shop Frame's glow in a shot of its corner from a block off, at 70 degrees: along a row out
 * from the frame, ending short of the board's edge, and one inside it, clear of the tubes; the most, and in words.
 */
function glowSteps(file) {
  const shot = readPng(file);
  const outer = steepest(shot, 0.7, 0, 0.28);
  const inner = steepest(shot, 0.83, 0.48, 0.99);
  return { most: Math.max(outer.step, inner.step), text: `steepest step between neighboring pixels ${outer.step} out `
    + `from the frame (x ${outer.x}), ${inner.step} inside it (x ${inner.x}), of ${GLOW_STEP} at most` };
}

/**
 * The steepest step along a row of a screenshot, a share of its height down, between shares of its width: the most
 * any channel changes from a pixel to the next, and the x it does at.
 */
function steepest(shot, down, from, to) {
  const y = Math.round(down * (shot.height - 1));
  let most = { step: 0, x: 0 };
  for (let x = Math.round(from * shot.width); x < Math.round(to * shot.width) - 1; x++) {
    const [a, b] = [shot.rgb(x, y), shot.rgb(x + 1, y)];
    const step = Math.max(...[16, 8, 0].map((shift) => Math.abs(((a >> shift) & 255) - ((b >> shift) & 255))));
    most = step > most.step ? { step, x } : most;
  }
  return most;
}

/**
 * Two signs staggered at midnight, for the order the glow of signs is drawn in (F04): the Open template, which chases,
 * hung on black concrete a row of blocks 280 south, and 3 blocks in front of it the pink arrow on a board, hung on
 * chains under a bar of stone, its glow reaching past its board over open air in front of Open's tubes. Screenshotted
 * from 8 blocks in front, from 8 at an angle and from 4: from 1.21.11 every sign's glow pictures are drawn before every
 * sign's glass and chase cells, so there the farther sign's tubes are drawn over the nearer one's glow past its board;
 * a build drawing the glow as cells, in one batch with the glass sorted by distance, gives the reference shots on 26.3.
 */
function checkGlowStaggered(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 280;
  standBefore(node, x, y, row);
  must(node, `server fill ${x - 4} ${y} ${row} ${x + 4} ${y + 4} ${row} minecraft:black_concrete; `
    + `server fill ${x - 1} ${y + 4} ${row + 4} ${x + 1} ${y + 4} ${row + 4} minecraft:stone; `
    + "server time set midnight; server weather clear; fly on");
  try {
    const open = templateSign(node, "Open");
    hangSign(node, open.item, open.size, x - Math.floor(open.size[0] / 2), y + 1, row);
    send(node, "?server clear @p");
    must(node, `server give @p ${signOf(PINK_ARROW_BOARD)} 1; wait 5t; select 0; `
      + `server tp @p ${x + 0.5} ${y + 1} ${row + 7.5} 180 0; wait 5t; use ${x},${y + 4},${row + 4} at 0.5,0,0.5; `
      + "wait 5t");
    const far = must(node, `block ${x},${y + 1},${row + 1}`).id === SIGN;
    const near = must(node, `block ${x},${y + 3},${row + 4}`).id === SIGN;
    const looked = `${x + 1},${y + 3},${row + 4}`;
    must(node, `server tp @p ${x + 0.5} ${y} ${row + 14.5} 180 0; `
      + `camera at ${x + 1},${y + 3.5},${row + 12} look ${looked}; wait 40t`);
    screenshot(node, "glow-staggered-front");
    must(node, `camera at ${x + 6.5},${y + 3.5},${row + 10.5} look ${looked}; wait 20t`);
    screenshot(node, "glow-staggered-angle");
    must(node, `camera at ${x + 3},${y + 3.2},${row + 7.5} look ${looked}; wait 20t`);
    screenshot(node, "glow-staggered-near");
    expect(far && near, "a sign hung on chains in front of another, both drawn at midnight for the shots",
      `Open on the wall ${far ? "hung" : "missing"}, the arrow on chains ${near ? "hung" : "missing"}`);
  } finally {
    send(node, "?camera reset");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 4, row + 4]]]);
  }
}
