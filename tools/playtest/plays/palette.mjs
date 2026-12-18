// The designer's fifteen colors, and a sign in each hung lit and dark.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN } from "../items.mjs";
import { hangSquare, placed, takeDown } from "../sign.mjs";
import { designer, openDesigner, swatchMiddle } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  palette: { run: checkPalette, about: "the designer's fifteen colors, and a sign in each hung lit and dark" },
};

// The palette's fifteen colors in its order, and a 4 × 2 sign of fifteen upright bars, one in each.
const PALETTE_COLORS = [0xFFD8A8, 0xFF3A1A, 0xFF7A10, 0xFFB000, 0xFFE81A, 0xA8FF1A, 0x1AFF5C, 0x00FFC4, 0x1FE6FF,
  0x2E6BFF, 0x6A1BFF, 0xB13CFF, 0xFF2BD6, 0xFF5CB4, 0xFF2D6E];
const SPECTRUM = {
  width: 4, height: 2, backing: "none",
  tubes: PALETTE_COLORS.map((color, k) => ({ points: [[4 + 4 * k, 4], [4 + 4 * k, 28]], closed: false, color })),
};
const hexOf = (rgb) => `#${rgb.toString(16).toUpperCase().padStart(6, "0")}`;

// The palette's fifteen colors and no other: the designer a blank sign opens shows them three to a row, a new design
// pink, the swatch under the mouse named in the hint, and no hex field among its widgets. Then the fifteen hung on a
// black wall at midnight, a bar in each, twice: always on, and on while powered with nothing powering it, so dark.
// Screenshotted: the designer with the mouse on Rose, the two signs, each close up, and both again at noon.
function checkPalette(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 232;
  send(node, "?server clear @p");
  must(node, `server weather clear; server time set midnight; server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, y, row + 12);
  if (opened.open !== true) {
    expect(false, "a blank Neon Sign used in the air opens the designer", `not open ${opened.err ?? ""}`);
    return;
  }
  must(node, `cursor ${swatchMiddle(opened, PALETTE_COLORS.length - 1)}; wait 3t`);
  const rose = designer(node);
  screenshot(node, "palette-designer");
  const labels = (must(node, "screen").rows ?? []).map((one) => one.label ?? "");
  must(node, "key press escape; wait 5t");
  must(node, `server fill ${x - 6} ${y} ${row} ${x + 5} ${y + 3} ${row} minecraft:black_concrete`);
  hangSquare(node, SPECTRUM, x - 5, y + 1, row);
  hangSquare(node, { ...SPECTRUM, switching: "on_while_powered" }, x + 1, y + 1, row);
  const lit = placed(node, [x - 5, y + 1, row + 1]);
  const dark = placed(node, [x + 1, y + 1, row + 1]);
  const litGlow = must(node, `neonart:glow ${x - 5},${y + 1},${row + 1}`);
  const darkGlow = must(node, `neonart:glow ${x + 1},${y + 1},${row + 1}`);
  must(node, `server clear @p; server tp @p ${x + 0.5} ${y} ${row + 10.5} 180 0; `
    + `camera at ${x},${y + 2},${row + 8} look ${x},${y + 2},${row + 1}; wait 40t`);
  screenshot(node, "palette-midnight");
  must(node, `camera at ${x - 3},${y + 2},${row + 4} look ${x - 3},${y + 2},${row + 1}; wait 10t`);
  screenshot(node, "palette-lit");
  must(node, `camera at ${x + 3},${y + 2},${row + 4} look ${x + 3},${y + 2},${row + 1}; wait 10t`);
  screenshot(node, "palette-dark");
  must(node, `server time set noon; camera at ${x},${y + 2},${row + 8} look ${x},${y + 2},${row + 1}; wait 20t`);
  screenshot(node, "palette-noon");
  must(node, "camera reset");
  takeDown(node, [[[x - 6, y, row], [x + 5, y + 3, row + 1]]]);
  const colors = PALETTE_COLORS.map(hexOf).join(",");
  expect(opened.color === hexOf(PALETTE_COLORS[13]) && rose.said === "Rose"
    && !labels.some((label) => /hex/i.test(label)),
  "the designer offers the palette's fifteen colors alone, three to a row (the fifteenth named Rose where the third "
    + "of the fifth row lies), a new design pink and no hex field",
  `a new design in ${opened.color}, the last swatch named "${rose.said}", widgets ${labels.join("|")}`);
  expect(lit.tubes === 15 && lit.colors === colors && dark.colors === colors && litGlow.on === true
    && darkGlow.on === false,
  "a sign of a bar in each of the fifteen colors hangs lit, and dark while on while powered is unpowered",
  `lit: ${lit.tubes} tubes in ${lit.colors}, on ${litGlow.on}; dark: ${dark.tubes}, on ${darkGlow.on}`);
}
