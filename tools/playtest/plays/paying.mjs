// A survival player crafting signs and paying for each as Done saves it.

import { must, REPLY_SECONDS, send } from "../../blockpilot.mjs";
import { expect, WORLD, WORLD_SECONDS } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { SIGN, itemsIn } from "../items.mjs";
import { placed, takeDown } from "../sign.mjs";
import { clickButtons, clickPixels, designer, held, openDesigner, sizeTo } from "../designer-ui.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  paying: { run: checkPaying, about: "a survival player crafts signs and pays for each as Done saves it" },
};

// Paying for a sign (docs/backlog/20-paying-for-signs.md), in survival before a wide white wall: the player, given
// three signs' materials, crafts them at a table. Drawn on, a 1 × 1 sign bills a pane and a dye the player lacks, and
// Done waits, saying so, until they are given; it designs one sign of the three, the other two given back, and hangs.
// A 3 × 1 and a 6 × 4 sign take their bills as Done saves them, and hang. An edit adding a tube to the hung 3 × 1 pays
// its glass; one clearing it gives back the glass and the dye. In creative, and with the game rule neonart:free_signs
// on, the designer bills nothing and Done takes nothing; the rule turned off again, the bill is back. Screenshotted,
// then taken down.
function checkPaying(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 184;
  must(node, `server fill ${x - 12} ${y} ${row} ${x + 12} ${y + 6} ${row} minecraft:white_concrete; `
    + `server setblock ${x + 1} ${y} ${row + 6} minecraft:crafting_table`);
  try {
    payingCrafted(node, x, y, row);
    payingHung(node, x, y, row);
    payingEdited(node, x, y, row);
    payingFree(node, x, y, row);
  } finally {
    send(node, "?server gamerule neonart:free_signs false");
    must(node, "server gamemode creative @p");
    takeDown(node, [[[x - 12, y, row], [x + 12, y + 6, row + 1]], [[x + 1, y, row + 6], [x + 1, y, row + 6]]]);
  }
}

// How many of an item the player carries in their inventory's slots.
function carriedBy(node, item) {
  return itemsIn(node, "container.*", item);
}

// The player stood before the wall at a column, facing it, close enough to use it.
function standAt(node, x, y, row) {
  must(node, `server tp @p ${x + 0.5} ${y} ${row + 3.5} 180 0; wait 5t`);
}

// Three signs crafted from what the player is given, at the table behind them.
function payingCrafted(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode survival @p; server tp @p ${x + 1.5} ${y} ${row + 4.5} 0 0; `
    + "server give @p minecraft:glass_pane 9; server give @p minecraft:copper_ingot 3; "
    + "server give @p minecraft:redstone 3; server give @p minecraft:glowstone_dust 3; wait 5t");
  send(node, `?craft ${SIGN} x3`);
  // The table opened again, so the server sends every slot: crafting through the recipe book, the client sometimes
  // keeps one recipe's ingredients the server took, and the bill counts what the client sees.
  send(node, `?close; wait 5t; open ${x + 1},${y},${row + 6}; wait 10t; close; wait 5t`);
  const signs = carriedBy(node, SIGN);
  const left = ["glass_pane", "copper_ingot", "redstone", "glowstone_dust"]
    .map((item) => carriedBy(node, `minecraft:${item}`));
  expect(signs === 3 && left.every((count) => count === 0),
    "a survival player crafts three Neon Signs at a table from what three take",
    `${signs} signs; left: ${left.join(", ")} of panes, copper, redstone and glowstone`);
}

// A 1 × 1 sign waiting for its pane and dye, then hung; a 3 × 1 and a 6 × 4 sign paid and hung.
function payingHung(node, x, y, row) {
  must(node, `select ${SIGN}`);
  openDesigner(node, x, y, row);
  sizeTo(node, "2 × 1", [1, 1]);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const billed = designer(node);
  clickButtons(node, "Done");
  const waited = designer(node);
  screenshot(node, "paying-waiting");
  must(node, "server give @p minecraft:glass_pane 1; server give @p minecraft:pink_dye 1; wait 5t");
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const one = { held: held(node), blanks: carriedBy(node, SIGN) - 1, panes: carriedBy(node, "minecraft:glass_pane") };
  expect(billed.bill === "glass_pane=1/1 pink_dye=1/1" && waited.open === true
    && waited.said === "Gather what the bill shows in red, then press Done; closing keeps your drawing"
    && one.held.size === "1x1" && one.blanks === 2 && one.panes === 0,
    "Done on a 1 × 1 sign billing a pane and a dye the player lacks waits, saying why; given them, it takes them and "
      + "designs one sign of the three, the other two given back",
    `bill "${billed.bill}"; Done: ${waited.open ? "open" : "closed"}, "${waited.said}"; then ${one.held.size}, `
      + `${one.blanks} blank signs besides, ${one.panes} panes left`);
  standAt(node, x - 9, y, row);
  must(node, `use ${x - 9},${y + 1},${row}; wait 10t`);
  const three = paidAndHung(node, x, y, row, [3, 1], [[4, 8], [44, 8]], ["copper_ingot 2", "glass_pane 3"],
    [x - 5, y + 1]);
  const six = paidAndHung(node, x, y, row, [6, 4], [[4, 8], [92, 8]], ["copper_ingot 23", "glass_pane 6"],
    [x + 4, y + 2]);
  must(node, `server tp @p ${x + 0.5} ${y + 2} ${row + 12.5} 180 0; wait 40t`);
  screenshot(node, "paying-hung");
  const hung = [[x - 9, y + 1], [x - 5, y + 1], [x + 4, y + 2]].map(([at, up]) => placed(node, [at, up, row + 1]));
  expect(three.bill === "copper_ingot=2 glass_pane=3 pink_dye=1" && six.bill === "copper_ingot=23 glass_pane=6 "
    + "pink_dye=1" && three.left === 0 && six.left === 0 && hung.map((sign) => sign.size).join(" ") === "1x1 3x1 6x4",
    "a 3 × 1 and a 6 × 4 sign take their bills from the inventory as Done saves them, and the three signs hang",
    `3 × 1 "${three.bill}", ${three.left} left; 6 × 4 "${six.bill}", ${six.left} left; hung `
      + hung.map((sign) => sign.size ?? "none").join(", "));
}

// A blank sign sized and drawn on, given what its bill takes, saved by Done and hung by its click: what it billed and
// how many of its items are left.
function paidAndHung(node, x, y, row, size, tube, items, [atX, atY]) {
  must(node, `select ${SIGN}; ${items.map((item) => `server give @p minecraft:${item}`).join("; ")}; `
    + "server give @p minecraft:pink_dye 1; wait 5t");
  openDesigner(node, x, y, row);
  sizeTo(node, "2 × 1", size);
  clickPixels(node, tube);
  must(node, "key press enter; wait 3t");
  const bill = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const left = ["copper_ingot", "glass_pane", "pink_dye"].map((item) => carriedBy(node, `minecraft:${item}`))
    .reduce((sum, count) => sum + count, 0);
  standAt(node, atX, y, row);
  must(node, `use ${atX},${atY},${row}; wait 10t`);
  return { bill, left };
}

// The hung 3 × 1 sign edited: a tube added pays its glass; the sign cleared gives the glass and the dye back.
function payingEdited(node, x, y, row) {
  // The panes above the hotbar: a sneak-use opens a placed sign's designer only with both hands empty.
  send(node, "?server clear @p");
  must(node, "server item replace entity @p container.9 with minecraft:glass_pane 2; wait 5t");
  standAt(node, x - 5, y, row);
  must(node, `use ${x - 5},${y + 1},${row + 1} sneak; wait 10t`);
  // A placed sign's designer opens in Edit.
  clickButtons(node, "Draw");
  clickPixels(node, [[4, 4], [44, 4]]);
  must(node, "key press enter; wait 3t");
  const added = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 20t");
  const afterAdding = { tubes: placed(node, [x - 5, y + 1, row + 1]).tubes,
    panes: carriedBy(node, "minecraft:glass_pane") };
  must(node, `use ${x - 5},${y + 1},${row + 1} sneak; wait 10t`);
  clickButtons(node, "Clear");
  const cleared = designer(node).bill;
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const back = { tubes: placed(node, [x - 5, y + 1, row + 1]).tubes, panes: carriedBy(node, "minecraft:glass_pane"),
    dye: carriedBy(node, "minecraft:pink_dye") };
  // The bill is the whole design's: two 40-pixel tubes are 5 blocks of tube, against one's 3.
  expect(added === "glass_pane=2" && afterAdding.tubes === 2 && afterAdding.panes === 0 && cleared === "glass_pane=+5 "
    + "pink_dye=+1" && back.tubes === 0 && back.panes === 5 && back.dye === 1,
    "an edit adding a tube to a hung sign pays the glass it adds; clearing the sign gives back the glass and the dye",
    `added "${added}": ${afterAdding.tubes} tubes, ${afterAdding.panes} panes left; cleared "${cleared}": `
      + `${back.tubes} tubes, ${back.panes} panes and ${back.dye} dye back`);
}

// Nothing billed in creative, nor with the game rule on, Done taking nothing, and still nothing once the world is left
// and joined again, as the server tells a client joining (it forgets out of any world); the bill back with the rule
// off.
function payingFree(node, x, y, row) {
  send(node, "?server clear @p");
  must(node, `server gamemode creative @p; server give @p ${SIGN} 4; wait 5t; select ${SIGN}`);
  const creative = drawnAndDone(node, x, y, row);
  must(node, `server gamemode survival @p; server gamerule neonart:free_signs true; wait 10t; select ${SIGN}`);
  const free = drawnAndDone(node, x, y, row, "paying-free");
  send(node, "?leave", WORLD_SECONDS);
  must(node, `join world ${WORLD}`, WORLD_SECONDS);
  must(node, `wait 40t; settle timeout=${WORLD_SECONDS}s; select ${SIGN}`, WORLD_SECONDS + REPLY_SECONDS);
  const rejoined = drawnAndDone(node, x, y, row);
  must(node, `server gamerule neonart:free_signs false; wait 10t; select ${SIGN}`);
  openDesigner(node, x, y, row);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const billedAgain = designer(node).bill;
  // Undone before Cancel: a drawing closed while Done waits on its bill would be kept for the next blank sign.
  clickButtons(node, "Undo", "Cancel");
  expect(creative.bill === "" && creative.tubes === 1 && free.bill === "" && free.tubes === 1
    && rejoined.bill === "" && rejoined.tubes === 1 && billedAgain === "copper_ingot=1/1 glass_pane=1/1 pink_dye=1/1",
    "in creative, and with the game rule neonart:free_signs on, the designer bills nothing and Done saves with "
      + "nothing carried, the world left and joined again too; the rule turned off, the bill is back",
    `creative: bill "${creative.bill}", ${creative.tubes} tube saved; rule on: bill "${free.bill}", `
      + `${free.tubes} tube saved; joined again: bill "${rejoined.bill}", ${rejoined.tubes} tube saved; rule off: `
      + `"${billedAgain}"`);
}

// A blank sign drawn on and saved by Done with nothing else carried: what it billed and what the sign took.
function drawnAndDone(node, x, y, row, shot) {
  openDesigner(node, x, y, row);
  clickPixels(node, [[2, 8], [14, 8]]);
  must(node, "key press enter; wait 3t");
  const bill = designer(node).bill;
  if (shot) {
    screenshot(node, shot);
  }
  clickButtons(node, "Done");
  must(node, "wait 5t");
  const { tubes } = held(node);
  must(node, "server item replace entity @p weapon.mainhand with minecraft:air; wait 3t");
  return { bill, tubes };
}
