// The sign's item: picked in creative with its design, listed in the Redstone tab, and crafted from the recipe book.

import { must, send } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { itemsIn, MOD_ID, SIGN, signOf } from "../sign.mjs";
import { FRAMED_STAR, hangFramedStar } from "../framed-star.mjs";
import { PINK_ARROW } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  "sign-picked": { run: checkSignPicked, about: "picking a sign in creative gives its design" },
  "sign-tab": { run: checkSignTab, about: "the Redstone tab lists the blank sign after the redstone lamp" },
  "sign-crafted": { run: checkSignCrafted, about: "a survival player crafts a sign from the recipe book" },
};

// Picking a block of a hung sign in creative, here its top right one, gives a Neon Sign carrying its design.
function checkSignPicked(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const cells = hangFramedStar(node, x, y, z - 32, "creative");
  send(node, "?server clear @p");
  must(node, `select 0; face ${cells[5].at}; wait 5t; key press key.pickItem; wait 10t`);
  const picked = itemsIn(node, "entity @p", "weapon.mainhand", signOf(FRAMED_STAR));
  expect(picked === 1, "picking a block of a sign in creative gives a sign carrying its design",
    `${picked} such signs in hand`);
}

/** The creative inventory's tab with a label, paging on to find it; null where no page has it. */
function creativeTab(node, label) {
  for (let page = 0; page < 8; page++) {
    const rows = must(node, "screen").rows ?? [];
    const tab = rows.find((row) => row.kind === "tab" && row.label === label);
    const next = rows.find((row) => row.kind === "button" && row.label === ">");
    if (tab || !next) {
      return tab ?? null;
    }
    must(node, `click ${next.key}; wait 5t`);
  }
  return null;
}

// The creative inventory lists one sign, the blank one that opens the designer, in the Redstone tab right after the
// redstone lamp, among the game's lights; the wheel scrolls the tab down until it shows. Screenshotted with its
// tooltip showing (sign-tab), and then the hotbar, a sign carrying a design in hand beside a blank one (sign-hotbar).
function checkSignTab(node) {
  send(node, "?server clear @p");
  must(node, "option hud on; key press key.inventory; wait 10t");
  const tab = creativeTab(node, "Redstone Blocks");
  let items = [];
  if (tab) {
    const [left, top, width, height] = tab.bounds;
    must(node, `click ${left + width / 2},${top + height / 2}; wait 10t`);
    for (let scrolled = 0; scrolled < 12 && !items.some((row) => row.item === SIGN); scrolled++) {
      items = (must(node, "screen").rows ?? []).filter((row) => row.item);
      if (!items.some((row) => row.item === SIGN)) {
        must(node, "scroll -1; wait 3t");
      }
    }
  }
  const signs = items.filter((row) => row.item === SIGN);
  const at = items.findIndex((row) => row.item === SIGN);
  // The game's own items are named without their namespace.
  const before = at > 0 ? items[at - 1].item.replace(/^minecraft:/, "") : "nothing";
  if (signs.length > 0) {
    must(node, `cursor ${signs[0].at.join(",")}; wait 10t`);
    screenshot(node, "sign-tab");
  }
  // A sign carrying a design beside a blank one in the hotbar, the designed one in hand, named over the hotbar: the lit
  // icon and the blank one side by side.
  must(node, `key press escape; wait 5t; server give @p ${signOf(PINK_ARROW)} 1; server give @p ${SIGN} 1; wait 5t; `
    + "select 1; wait 2t; select 0; wait 10t");
  screenshot(node, "sign-hotbar");
  must(node, "option hud off; server clear @p");
  expect(signs.length === 1 && before === "redstone_lamp",
    "the creative inventory's Redstone tab lists the one blank sign, right after the redstone lamp",
    tab ? `${signs.length} signs listed, after ${before}` : "no Redstone Blocks tab on any page");
}

// A survival player who has picked up copper, redstone and glowstone finds the Neon Sign in the recipe book, which
// holding any of them unlocks, and crafts a blank one at a crafting table from three glass panes and the three.
function checkSignCrafted(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  must(node, `server gamemode survival @p; server setblock ${x + 1} ${y} ${z} minecraft:crafting_table; `
    + "server give @p minecraft:glass_pane 3; server give @p minecraft:copper_ingot 1; "
    + "server give @p minecraft:redstone 1; server give @p minecraft:glowstone_dust 1; wait 10t");
  const [crafted] = send(node, `craft ${SIGN}`);
  const blank = itemsIn(node, "entity @p", "container.*", `${SIGN}[!${MOD_ID}:design]`);
  expect(crafted.ok !== false && blank === 1, "a survival player crafts a blank sign through the recipe book",
    crafted.ok === false ? `craft said ${crafted.err} ${crafted.arg ?? ""}` : `${blank} blank signs made`);
}
