// Signs in the game's own pixels, as the resource pack in the jar asks (PixelPack.java): off until picked, every sign
// drawn anew once it is and again once it is dropped, shot in both looks from the same places.
import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { standBefore } from "../sign.mjs";
import { templateSign } from "../template-signs.mjs";

export const plays = { pixels: { run: playPixels, about: "signs smooth and in the resource pack's pixels" } };

// How often the look is asked for after a switch, a second apart, before the play gives up on it.
const TRIES = 40;

// Holds a template's sign, its tubes steady but the Arrow's, whose chase shows the light running pixel by pixel; lit
// at night alone where asked, so noon shows it unlit.
function hold(node, name, backing, atNight) {
  const { item: always, size } = templateSign(node, name, backing);
  const own = atNight ? always.replace(`"backing":"${backing}"`, `$&,"lit_hours":{"from":18,"to":6}`) : always;
  const item = name === "Arrow" ? own : own.replaceAll(/effect:\s*"\w+"/g, 'effect:"steady"')
    .replaceAll(/"effect":\s*"\w+"/g, '"effect":"steady"');
  send(node, "?server clear @p");
  must(node, `server give @p ${item} 1; wait 5t; select 0`);
  return size;
}

// Hangs a template's sign on the wall, its lower left block that given.
function flat(node, name, backing, [x, y, z], atNight = false) {
  const [across, up] = hold(node, name, backing, atNight);
  const cx = x + Math.floor((across - 1) / 2);
  const cy = y + Math.floor((up - 1) / 2);
  must(node, `server tp @p ${cx + 0.5} ${cy - 1} ${z + 4}; wait 5t; use ${cx},${cy},${z} at 0.5,0.5,0.99; wait 5t`);
  expect(must(node, `block ${x},${y},${z + 1}`).id.endsWith("neon_sign"), `${name} hangs`);
}

// Hangs a template's sign under a block, seen from both sides.
function hanging(node, name, backing, [x, y, z]) {
  hold(node, name, backing);
  must(node, `server tp @p ${x + 0.5} ${y - 3} ${z + 3.5}; wait 5t; use ${x},${y},${z} at 0.5,0,0.5; wait 5t`);
  expect(must(node, `block ${x},${y - 1},${z}`).id.endsWith("neon_sign"), `${name} hangs under a block`);
}

// Picks the pack or drops it, and waits until the signs are drawn so from the front, their meshes all built: how many
// bytes those take, other for pixels than for smooth tubes, and none where they never land.
function look(node, on, front) {
  must(node, front);
  if (must(node, "neonart:meshes").pixels !== on) {
    must(node, `neonart:pixels ${on ? "on" : "off"}`);
  }
  for (let i = 0; i < TRIES; i++) {
    must(node, "wait 20t");
    const { pixels, held, landed, bytes } = must(node, "neonart:meshes");
    if (pixels === on && held > 0 && landed === held) {
      return bytes;
    }
  }
  return 0;
}

// Shoots every place at midnight, and three at noon, in the look the signs are drawn in.
function shoot(node, shots, style) {
  for (const [hour, names] of [["midnight", Object.keys(shots)], ["noon", ["front", "hello", "drinks"]]]) {
    // From 26.1 the game refuses to set the hour it already is.
    send(node, `?server time set ${hour}`);
    must(node, "wait 20t");
    for (const name of names) {
      const [from, to, fov] = shots[name];
      must(node, `camera at ${from} look ${to} fov=${fov}; wait 25t`);
      screenshot(node, `pixels-${hour}-${name}-${style}`);
    }
  }
}

function playPixels(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 1300;
  standBefore(node, x, y, row);
  must(node, "server weather clear; fly on; server effect give @p minecraft:invisibility infinite 0 true");
  must(node, `server fill ${x - 14} ${y} ${row} ${x + 14} ${y + 9} ${row} minecraft:bricks; `
    + `server fill ${x - 14} ${y} ${row} ${x - 4} ${y + 9} ${row} minecraft:stone_bricks; `
    + `server fill ${x + 5} ${y} ${row} ${x + 14} ${y + 9} ${row} minecraft:spruce_planks; `
    + `server fill ${x - 14} ${y - 1} ${row + 1} ${x + 14} ${y - 1} ${row + 12} minecraft:smooth_stone; `
    + `server fill ${x + 10} ${y + 5} ${row + 3} ${x + 17} ${y + 5} ${row + 3} minecraft:dark_oak_log[axis=x]`);
  hanging(node, "Cocktail", "none", [x + 11, y + 5, row + 3]);
  hanging(node, "Heart", "acrylic", [x + 15, y + 5, row + 3]);
  flat(node, "Open", "board", [x - 1, y + 5, row]);
  flat(node, "Hello", "none", [x - 13, y + 5, row], true);
  flat(node, "Cocktail", "acrylic", [x - 1, y + 1, row], true);
  flat(node, "Coffee", "none", [x + 2, y + 1, row]);
  flat(node, "Rocket", "board", [x - 11, y + 1, row]);
  flat(node, "Pizza", "acrylic", [x - 7, y + 1, row]);
  flat(node, "Barber Pole", "board", [x + 6, y + 1, row]);
  flat(node, "Arrow", "board", [x - 1, y + 8, row]);
  must(node, "server clear @p");
  const at = (dx, dy, dz) => `${x + dx},${y + dy},${row + dz}`;
  const shots = { front: [at(-1, 4.5, 15), at(-1, 4.5, 0), 60], hello: [at(-9, 6.5, 7), at(-9, 6.5, 1), 55],
    open: [at(1, 6, 4), at(1, 6, 1), 55], drinks: [at(1.8, 2, 3.8), at(1.8, 2, 1), 55],
    rocket: [at(-8, 2.4, 4.2), at(-8, 2.4, 1), 60], side: [at(-1.7, 2.3, 2.3), at(0.6, 2, 1), 55],
    free: [at(10.3, 4.6, 6), at(11.6, 4, 3.5), 50], panel: [at(14.3, 4.6, 6), at(15.6, 4, 3.5), 50],
    arrow: [at(0.5, 8.5, 3), at(0.5, 8.5, 1), 55] };
  const front = `camera at ${shots.front[0]} look ${shots.front[1]} fov=${shots.front[2]}; wait 20t`;
  expect(!must(node, "neonart:meshes").pixels, "signs are smooth until the pack is picked");
  shoot(node, shots, "smooth");
  // Once every sign has been in view, so each counts.
  const smooth = look(node, false, front);
  try {
    const pixels = look(node, true, front);
    expect(pixels > 0 && pixels !== smooth, "every sign is drawn in pixels once the pack is picked",
      `${smooth} bytes smooth, ${pixels} in pixels`);
    shoot(node, shots, "pixels");
  } finally {
    // The client keeps the pack in its options, so a play cut short would leave it to the next.
    const again = look(node, false, front);
    expect(again > 0 && again === smooth, "every sign is smooth again once the pack is dropped",
      `${smooth} bytes before, ${again} after`);
  }
  must(node, "camera reset; fly off; server effect clear @p minecraft:invisibility");
}
