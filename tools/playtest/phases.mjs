// The tubes' effects' cycles, and the frozen game's clock stepped to a phase of one.

import { must } from "../blockpilot.mjs";
import { glow } from "./light.mjs";

// The tubes' effects (F09), whose phases follow the game's clock: blink on for ten ticks and off for ten, write-on
// writing over forty of every ninety.
export const BLINK = 10;
export const WRITING = 40;
export const WRITE_ON = 90;

/**
 * Steps the frozen game's clock on to the next tick at a phase of a cycle so many ticks long, as a sign hung at a block
 * keeps it; the glow command's report there then. The server sets the client's clock to its own once a second, frozen
 * or not, so a step that time lands in can end with the sign's ticker a tick off the clock then set. So the steps up
 * to the tick before are waited out past the server's time, and the last is stepped alone, its ticker reading the
 * clock as the server has it; stepped again should it land elsewhere, or its lights be set for another tick, and
 * thrown out after three tries. Frozen, the frames draw the tick after the clock (a whole tick's share), so a pixel
 * read here shows that tick: the phases asked for keep a tick inside an edge.
 */
export function stepToPhase(node, [x, y, z], cycle, phase) {
  // Landed: the clock at the phase, and the sign's lights, where it casts any, set for that very tick.
  const landed = (report) => report.tick % cycle === phase && (report.lights === "" || report.litFor === report.tick);
  let report = glow(node, x, y, z);
  for (let tries = 0; tries < 3 && !landed(report); tries++) {
    const before = (((phase - 1 - report.tick) % cycle) + cycle) % cycle;
    // The server steps at its own rate, 20 ticks a second, and sends its time each 20 ticks.
    if (before > 0) {
      must(node, `server tick step ${before}; wait ${before + 25}t`);
    }
    must(node, "server tick step 1; wait 20t");
    report = glow(node, x, y, z);
  }
  if (!landed(report)) {
    throw new Error(`the clock never landed on phase ${phase} of ${cycle}: tick ${report.tick}, lights set for `
      + `${report.litFor}`);
  }
  return report;
}
