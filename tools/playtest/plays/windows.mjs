// Signs against window panes (F32): on the player's side of the glass, and sneaking on the far side.

import { must, mustAll, send, USE_DELAY } from "../../blockpilot.mjs";
import { expect } from "../harness.mjs";
import { keepShot, screenshot } from "../shots.mjs";
import { SIGN, signOf, signsIn } from "../items.mjs";
import { now, said, standBefore, standing, takeDown } from "../sign.mjs";
import { PINK_ARROW } from "../designs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  windows: { run: checkWindows, about: "a sign hangs on either side of a window's panes, on every backing, and falls "
    + "with them" },
};

// The windows, west to east, each five panes wide and three high: what each is made of and its signs' backing.
const WINDOWS = [["glass_pane", "board"], ["glass_pane", "acrylic"], ["glass_pane", "none"],
  ["red_stained_glass_pane", "none"], ["iron_bars", "acrylic"]];
const STEP = 7;

// A row of windows at midnight, looked at from the street, south of them (docs/backlog/32-signs-on-windows.md): the
// arrow used straight on at each window's left panes hangs before them; used sneaking at its right panes it hangs
// behind them; both facing the street, each anchor saving its mount. The preview says so before each. On a window's
// last pane, where its second cell would have none, it is refused and stays in hand. Shot from the street, along the
// glass and from inside. Then a pane gone from behind one and one from before another take both signs down.
function checkWindows(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 552;
  const left = (i) => x - 16 + STEP * i;
  standBefore(node, x, y, row);
  send(node, "?server time set midnight");
  must(node, "server gamemode creative @p; server weather clear; "
    + `server fill ${left(0) - 1} ${y - 1} ${row - 8} ${left(4) + 5} ${y - 1} ${row + 8} minecraft:stone; `
    + `server fill ${left(0) - 1} ${y} ${row} ${left(4) + 5} ${y + 3} ${row} minecraft:stone`);
  WINDOWS.forEach(([pane], i) => must(node, `server fill ${left(i)} ${y} ${row} ${left(i) + 4} ${y + 2} ${row} `
    + `minecraft:${pane}`));
  const clicked = (i, dx) => `${left(i) + dx},${y + 1},${row}`;
  const hung = WINDOWS.flatMap(([pane, backing], i) => {
    send(node, "?server clear @p");
    must(node, `server give @p ${signOf(node, { ...PINK_ARROW, backing })} 4; wait 5t; select 0; option hud on`);
    return [["on_pane", 0, row + 1], ["behind_pane", 3, row - 1]].map(([mount, dx, at]) => {
      const far = mount === "behind_pane";
      // Sneaking lasts as long as the script it is held in, so the preview is read and shot in that one.
      const [preview, shot] = mustAll(node, `server tp @p ${left(i) + dx + 1} ${y} ${row + 3.5}; wait 5t; `
        + `${far ? "sneak on; " : ""}face ${clicked(i, dx)} at 0.5,0.5,0.56; wait 10t; neonart:preview; `
        + "screenshot 1280").slice(-2);
      keepShot(node, `windows-preview-${mount}-${pane}-${backing}`, shot.file);
      send(node, `wait ${USE_DELAY}; use ${clicked(i, dx)} at 0.5,0.5,0.56${far ? " sneak" : ""}; wait 5t`);
      const cells = [0, 1].map((col) => `${left(i) + dx + col},${y + 1},${at}`);
      const anchor = must(node, `block ${cells[0]}`);
      const [saved] = anchor.id === SIGN ? send(node, `?nbt ${cells[0]} path=mount`) : [{}];
      return { what: `${backing} ${mount} ${pane}`, mount, cells, preview, facing: anchor.props?.facing,
        saved: saved.value, standing: standing(node, cells.map((cell) => ({ at: cell }))) };
    });
  });
  const held = signsIn(node, "weapon.mainhand", { ...PINK_ARROW, backing: WINDOWS.at(-1)[1] });
  const since = now(node);
  must(node, `server gamemode survival @p; server tp @p ${left(2) + 4.5} ${y} ${row + 3.5} 180 0; wait 5t`);
  send(node, `wait ${USE_DELAY}; use ${left(2) + 4},${y},${row} at 0.5,0.5,0.56`);
  const refused = said(node, since, "*pane*").length;
  const kept = signsIn(node, "weapon.mainhand", { ...PINK_ARROW, backing: WINDOWS.at(-1)[1] });
  must(node, `server gamemode creative @p; option hud off; server tp @p ${x + 0.5} ${y} ${row + 14.5} 180 0; wait 5t`);
  const views = {
    street: [x + 0.5, y + 2, row + 13, x + 0.5, y + 1.5, row],
    inside: [x + 0.5, y + 2, row - 13, x + 0.5, y + 1.5, row],
    "street-close": [left(1) - 1, y + 2, row + 4.5, left(1) - 0.5, y + 1.5, row],
    "inside-close": [left(1) - 1, y + 2, row - 4.5, left(1) - 0.5, y + 1.5, row],
    along: [left(0) + 6.5, y + 1.9, row + 1.8, left(0) + 1, y + 1.4, row],
  };
  for (const [view, [ax, ay, az, bx, by, bz]] of Object.entries(views)) {
    must(node, `camera at ${ax},${ay},${az} look ${bx},${by},${bz}; wait 20t`);
    screenshot(node, `windows-${view}`);
  }
  must(node, `camera reset; server setblock ${left(0) + 1} ${y + 1} ${row} minecraft:air; `
    + `server setblock ${left(0) + 4} ${y + 1} ${row} minecraft:air; wait 5t`);
  const fallen = hung.slice(0, 2).map(({ cells }) => standing(node, cells.map((cell) => ({ at: cell }))));
  takeDown(node, [[[left(0) - 1, y, row - 2], [left(4) + 5, y + 3, row + 2]]]);
  const wrong = hung.filter(({ mount, cells, preview, facing, saved, standing: stood }) => facing !== "south"
    || saved !== mount || stood !== 2 || !preview.shown || preview.mount !== mount || preview.anchor !== cells[0]
    || preview.refusing)
    .map(({ what, preview, facing, saved, standing: stood }) => `${what}: ${stood} of 2 facing ${facing} as ${saved}, `
      + `preview ${preview.mount} at ${preview.anchor} refusing "${preview.refusing ?? ""}"`);
  expect(wrong.length === 0 && refused > 0 && held > 0 && kept === held && fallen.every((left) => left === 0),
    "a sign hangs before a window's panes, and used sneaking behind them, facing the player, is refused where a block "
      + "of it has no pane, and falls with a pane that held it",
    `${wrong.join("; ") || `all ${hung.length} hang as used`}; "pane" said ${refused} times, ${kept} in hand of `
      + `${held}; left with a pane gone: ${fallen.join(" and ")}`);
}
