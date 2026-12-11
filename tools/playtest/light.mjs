// The light signs give, read back: how far a lit surface leans to a color, Neon Art's glow report of a hung sign,
// and what Luminel says of Neon Art's lights.

import { must, send } from "../blockpilot.mjs";
import { now, said } from "./sign.mjs";

// How far a white surface lit by a sign must lean to its color, 0-255 over the mean of the other channels.
export const LIT_LEANS = 30;

/** How much a region's color leans to one channel over the mean of the other two, 0-255. */
export const leans = (region, channel) => region[channel] - (["r", "g", "b"].filter((other) => other !== channel)
  .reduce((sum, other) => sum + region[other], 0) / 2);

/** What Neon Art's Blockpilot command says of how bright a hung sign's tubes are now, and its lights. */
export function glow(node, x, y, z) {
  const [report] = send(node, `?neonart:glow ${x},${y},${z}`);
  return report;
}

/** What Luminel says of Neon Art's lights (placed, drawn, waiting, set aside) and of the most it draws a frame. */
export function luminelOwned(node) {
  const since = now(node);
  must(node, "cmd luminel owners; cmd luminel status");
  const owned = said(node, since, "*neonart:*").map((row) => row.text).join(" ");
  const most = said(node, since, "*at*most*").map((row) => row.text.match(/at most \d+ lights[^(;]*/)?.[0])
    .find(Boolean);
  return `${owned || "nothing owned"}; ${most ?? "no cap read"}`;
}
