// The game's HUD drawn over a sign's halo with Luminel: no frame goes dark.

import { must } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { standBefore, takeDown } from "../sign.mjs";
import { faceWallWithFramedStar } from "../framed-star.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "hud-shown": { run: checkHudShown, needs: "luminel",
    about: "with Luminel, the HUD shown at noon by a lit sign, no frame of the world goes dark" },
};

/**
 * With Luminel, a framed star hung at noon with the HUD shown, as players see it: the wall beside it and the ground
 * before it keep their daylight in every frame for three seconds from the click, as its halo fades in and holds.
 * Luminel 1.2.1 and older on 1.20.1 left a blend mode behind after the quads it was handed, so the game drew its
 * vignette opaque, black over the whole screen; the other plays hide the HUD, and with it the vignette.
 */
function checkHudShown(node) {
  const [start, y, z] = must(node, "status").pos.map(Math.floor);
  // Sixty blocks east of where the other checks play, out of their way.
  const x = start + 60;
  const row = z - 40;
  standBefore(node, x, y, row);
  try {
    faceWallWithFramedStar(node, x, y, row, "creative");
    // Four and a half blocks off the wall, within a creative player's reach, the wall either side of the sign in view.
    must(node, `server tp @p ${x + 0.5} ${y} ${row + 5.5} 180 0; server time set noon; server weather clear; `
      + `option hud on; wait 40t; use ${x},${y + 1},${row}`);
    const read = must(node, `flicker 3s wall=@${x - 3.5},${y + 2.5},${row + 1.02} `
      + `ground=@${x - 1.5},${y - 0.02},${row + 2.5} r=0.03`);
    screenshot(node, "hud-shown");
    const parts = ["wall", "ground"].map((name) => ({ name, mean: read[name].luma, min: read[name].min }));
    const dark = parts.filter(({ min, mean }) => !(min >= 0.8 * mean && mean >= 40));
    expect(dark.length === 0 && read.fps > 0,
      "with Luminel, the HUD shown at noon by a lit sign, the world keeps its daylight in every frame",
      parts.map(({ name, mean, min }) => `${name} luma ${Math.round(mean)}, at least ${Math.round(min)}`).join("; ")
        + ` over ${read.fps} frames a second`);
  } finally {
    must(node, "option hud off");
    takeDown(node, [[[x - 4, y, row], [x + 4, y + 3, row + 1]]]);
  }
}
