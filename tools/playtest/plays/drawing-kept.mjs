// A drawing the server turned down, kept to come back as the designer opens on the same sign again.

import { must, send } from "../../blockpilot.mjs";
import { nodeProperties } from "../../nodes.mjs";
import { expect } from "../harness.mjs";
import { SIGN, signOf } from "../items.mjs";
import { FRAMED_STAR } from "../framed-star.mjs";
import { clickButtons, clickPixels, designer, held, openDesigner } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "drawing-kept": { run: checkDrawingKept,
    about: "a drawing the server turned down comes back as the designer opens on the same sign again" },
};

// A drawing the server turned down kept for the player, so a Done that did not save loses nothing: a creative player
// draws on a blank sign in hand, a command takes the sign out of their hand while the designer is open, and Done's edit
// is turned down (no sign in that hand); a blank sign in hand again, the designer opens on the drawing, saying so, a
// change Undo takes back. Discarded by Escape, it is gone at the next opening. Turned down again and brought back, it
// saves by Done, and another blank sign then opens blank, nothing brought back. Then in survival, the bill red: Done
// waits, and one Escape closes the designer, keeping the drawing; another sign opened in that hand leaves it kept, and
// given what the bill takes, the blank sign opens on the drawing, which Done pays for and saves. Last, a drawing the
// game closes, the player killed while drawing (keeping their inventory), is back once they respawn. Played in the
// air: nothing is built.
function checkDrawingKept(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 192;
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server give @p ${SIGN} 1; wait 5t; select 0`);
  try {
    // A drawing an earlier check left kept for the hand, as one closed while Done waited on a bill, undone and
    // discarded first.
    if (openDesigner(node, x, y, row).said.startsWith("Back")) {
      clickButtons(node, "Undo");
    }
    clickButtons(node, "Cancel");
    keptRefused(node, x, y, row);
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    const back = openDesigner(node, x, y, row);
    clickButtons(node, "Undo");
    const undone = designer(node);
    clickButtons(node, "Redo");
    // Escape asks first where the design changed, and closes at once where it did not, as with nothing brought back.
    must(node, "key press escape; wait 3t");
    if (designer(node).open !== false) {
      must(node, "key press escape; wait 3t");
    }
    const discarded = openDesigner(node, x, y, row);
    must(node, "key press escape; wait 3t");
    expect(back.tubes === 1 && back.said.startsWith("Back as you left it") && undone.tubes === 0
      && discarded.open !== false && discarded.tubes === 0 && !discarded.said.startsWith("Back"),
    "a drawing the server turned down comes back as the designer opens on the same sign, Undo taking it back; "
      + "discarded by Escape, it stays gone",
    `back: ${back.tubes} tube, "${back.said}"; undone: ${undone.tubes}; after discarding: ${discarded.tubes} tubes, `
      + `"${discarded.said}"`);
    keptRefused(node, x, y, row);
    must(node, `server give @p ${SIGN} 2; wait 5t; select 0`);
    const again = openDesigner(node, x, y, row);
    clickButtons(node, "Done");
    must(node, "wait 5t");
    const saved = held(node);
    send(node, "?server clear @p");
    must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
    const next = openDesigner(node, x, y, row);
    must(node, "key press escape; wait 3t");
    expect(again.tubes === 1 && saved.tubes === 1 && next.tubes === 0 && !next.said.startsWith("Back"),
      "turned down again, the drawing brought back saves by Done; another blank sign then opens blank",
      `brought back: ${again.tubes} tube; saved: ${saved.tubes} tube; the next blank sign: ${next.tubes} tubes, `
        + `"${next.said}"`);
    keptWaiting(node, x, y, row);
    keptDying(node, x, y, row);
  } finally {
    send(node, "?close");
    send(node, "?server clear @p");
    send(node, `?server gamerule ${vanillaRule(node, "keepInventory")} false`);
    must(node, "server gamemode creative @p");
  }
}

/**
 * A vanilla game rule's name on a node: in camel case up to 1.21.1, keepInventory, and from 1.21.11, where game rules
 * are a registry, as its id's path, keep_inventory.
 */
function vanillaRule(node, camel) {
  const [major, minor, patch = 0] = nodeProperties(node).minecraft_version.split(".").map(Number);
  const registered = major > 1 || minor > 21 || patch >= 11;
  return registered ? camel.replace(/[A-Z]/g, (letter) => `_${letter.toLowerCase()}`) : camel;
}

// In creative, keeping their inventory, a player killed with a tube drawn on a blank sign: the death screen takes the
// designer's place, and once they respawn the blank sign opens on the drawing.
function keptDying(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server gamerule ${vanillaRule(node, "keepInventory")} true; `
    + `server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; server kill @p; wait 40t");
  clickButtons(node, "Respawn");
  must(node, "wait 20t; select 0");
  const back = openDesigner(node, x, y, row);
  clickButtons(node, "Undo", "Cancel");
  expect(back.tubes === 1 && back.said.startsWith("Back as you left it"),
    "a drawing the game closes, the player killed while drawing, is back once they respawn",
    `back: ${back.tubes} tube, "${back.said}"`);
}

// In survival with nothing carried, a tube drawn on a blank sign: Done waits on the bill, one Escape closes the
// designer, the drawing kept; a framed star opened in the same hand meanwhile leaves it kept; with a copper ingot, the
// glass and a pink dye, the blank sign opens on the drawing, and Done saves it.
function keptWaiting(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t");
  clickButtons(node, "Done");
  const waiting = designer(node);
  must(node, "key press escape; wait 3t");
  const closed = designer(node).open === false;
  must(node, `server item replace entity @p hotbar.1 with ${signOf(node, FRAMED_STAR)}; wait 5t; select 1`);
  const star = held(node);
  const other = openDesigner(node, x, y, row);
  clickButtons(node, "Cancel");
  const bill = ["copper_ingot", "glass_pane", "pink_dye"];
  must(node, `${bill.map((item, at) => `server item replace entity @p container.${9 + at} with minecraft:${item} 8`)
    .join("; ")}; wait 5t; select 0`);
  const back = openDesigner(node, x, y, row);
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const saved = held(node);
  expect(waiting.open === true && waiting.said.startsWith("Gather") && closed && other.tubes === star.tubes
    && !other.said.startsWith("Back") && back.tubes === 1 && back.said.startsWith("Back as you left it")
    && saved.tubes === 1,
  "in survival, a drawing closed while Done waits on the bill is kept, one Escape closing; another sign in that "
    + "hand leaves it kept; given the bill, the drawing is back and Done saves it",
  `waiting: ${waiting.open ? "open" : "closed"}, "${waiting.said}"; after one Escape ${closed ? "closed" : "open"}; `
    + `a framed star of ${star.tubes} tubes opened with ${other.tubes}; back: ${back.tubes} tube, "${back.said}"; `
    + `saved: ${saved.tubes} tube`);
}

// A tube drawn on the blank sign in hand, the sign taken out of the hand while the designer is open, and Done pressed:
// the server turns the edit down, and the designer is shut.
function keptRefused(node, x, y, row) {
  openDesigner(node, x, y, row);
  clickPixels(node, [[4, 8], [28, 8]]);
  must(node, "key press enter; wait 3t; server item replace entity @p weapon.mainhand with minecraft:air; wait 5t");
  clickButtons(node, "Done");
  must(node, "wait 10t");
}
