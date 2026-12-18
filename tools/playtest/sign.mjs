// Builds and reads the plays' signs in the world: signs hung and taken down, what the
// game says of them, and the player brought before a build.

import { must, REPLY_SECONDS, send } from "../blockpilot.mjs";
import { SIGN, signOf } from "./items.mjs";

// Keep the full 480-block camera path clear of other plays. A wall left in front of the camera can hide the
// target and add its own signs to the measured quad count.
export const DISTANCE_TEST_OFFSET = 1024;

/** The game's tick now, as Blockpilot counts the messages it hears. */
export function now(node) {
  return must(node, "messages limit=1").tick;
}

/**
 * The messages matching a pattern said since a tick, in any part of the screen, after a moment for any to come; the
 * pattern a word, as a space would end the command's argument.
 */
export function said(node, since, match) {
  return must(node, `wait 5t; messages since=${since} match=${match}`).rows ?? [];
}

/** How many of a sign's cells are still Neon Sign blocks. */
export function standing(node, cells) {
  return cells.filter(({ at }) => must(node, `block ${at}`).id === SIGN).length;
}

/** A point a fraction of a block off the face of a south-facing sign's wall, at pixels across and up its grid. */
export function onSign(x, y, row, px, py, out) {
  return `${(x - 1 + px / 16).toFixed(3)},${(y + 1 + py / 16).toFixed(3)},${(row + 1 + out / 16).toFixed(3)}`;
}

/**
 * Takes a check's build down so that none stands in a later check's sight, as every check starts from the same place:
 * each box, from one corner to the other, filled in turn with a block, air unless given (a sign's cells before the wall
 * it hangs on), then every item lying in the world taken away, as a sign's cells drop it when their wall goes. A box
 * holding only that block already fills nothing, which the game answers as a failure, so each fill may fail; that
 * each box's first corner then holds its block is checked, so a build left standing ends the check.
 */
export function takeDown(node, boxes) {
  for (const [from, to, block = "minecraft:air"] of boxes) {
    send(node, `?server fill ${from.join(" ")} ${to.join(" ")} ${block}`);
  }
  send(node, "?server kill @e[type=minecraft:item]");
  for (const [from, , block = "minecraft:air"] of boxes) {
    must(node, `server execute if block ${from.join(" ")} ${block}`);
  }
}

/**
 * A design hung by a creative player with its anchor, its lower left cell, in front of the wall block at x y row, its
 * cells running east and up: clicked from three blocks south on the wall block its middle cell takes, as a sign lands
 * (SignCells.clicked), which is the anchor's own up to two blocks across and up.
 */
export function hangSquare(node, design, x, y, row) {
  hangSign(node, signOf(node, design), [design.width, design.height], x, y, row);
}

/**
 * A sign item, as a give names it, of a design so many blocks across and up, hung as hangSquare hangs a design; what
 * follows the click runs in the same script, nothing between, 5 ticks waited unless given: the replies to it, which
 * may fail, as a wait timing out does, though the click may not.
 */
export function hangSign(node, item, [width, height], x, y, row, then = "wait 5t") {
  const clickX = x + Math.floor((width - 1) / 2);
  const clickY = y + Math.floor((height - 1) / 2);
  // Clearing an empty inventory clears nothing, which the game answers as a failure.
  send(node, "?server clear @p");
  must(node, `server give @p ${item} 1; wait 5t; select 0; `
    + `server tp @p ${clickX + 0.5} ${y - 1} ${row + 3.5} 180 0; wait 5t`);
  const [used, ...after] = send(node, `use ${clickX},${clickY},${row}; ${then}`);
  const broken = [used, ...after].find((reply) => reply.err === "syntax") ?? (used.ok === false ? used : null);
  if (broken) {
    throw new Error(`use ${clickX},${clickY},${row}; ${then}: ${broken.err} ${broken.arg ?? ""}`);
  }
  return after;
}

/** What Neon Art's Blockpilot command says of the sign hung at a block, by any of its cells. */
export function placed(node, [x, y, z]) {
  return must(node, `neonart:placed ${x},${y},${z}`);
}

/**
 * Takes the player a dozen blocks in front of a row of blocks at x y, facing it, and waits until the chunks round them
 * have loaded and drawn, so a check can build there however far it lies from where every check starts, and however
 * near the node's view distance reaches.
 */
export function standBefore(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 12.5} 180 0; wait 20t; settle timeout=60s`, 60 + REPLY_SECONDS);
}
