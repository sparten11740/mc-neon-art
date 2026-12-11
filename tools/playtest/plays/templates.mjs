// The library's templates: its tabs in English and German, and each template opened, lit and hung on a wall.

import { readFileSync } from "node:fs";
import { join } from "node:path";
import { must, send } from "../../blockpilot.mjs";
import { ROOT } from "../../nodes.mjs";
import { expect } from "../harness.mjs";
import { screenshot } from "../shots.mjs";
import { MOD_ID, placed, SIGN, takeDown } from "../sign.mjs";
import { glow } from "../light.mjs";
import { BLINK, stepToPhase } from "../phases.mjs";
import { cellMiddle, clickButtons, designer, held, openDesigner } from "../designer-ui.mjs";
import { TEMPLATES } from "../template-signs.mjs";

/** This family's plays by name, in the order they run, for the registry (plays/index.mjs). */
export const plays = {
  templates: { run: checkTemplates,
    about: "the library's tabs in English and German, and each template opened, lit and hung on a wall" },
};

// The templates (docs/backlog/12-saved-designs.md). First the library's tabs, in English and then German: Templates
// lists every template and hides the name and Save, Saved shows them, and the panel opens on the tab last picked.
// Then, at midnight on a black wall, for each template a blank sign used in the air opens the designer, the template
// clicked under Templates opens it with its effects, Done keeps it in the sign, and the sign is hung, the shop fronts
// in a row over the rest, each the same as Done kept, lit with the same effects. Screenshotted together with the ticks
// frozen, the cocktail's straw stepped on and then off, Open up close, for its letters' corners, closer still inside
// its O and P, the heart's dip and the cocktail's V, where two parts' glows meet, and all from eight blocks off, where
// a glow reads or does not; then taken down.
function checkTemplates(node) {
  const [x, y, z] = must(node, "status").pos.map(Math.floor);
  const row = z - 152;
  checkTemplateTabs(node, x, y, row);
  const rows = [TEMPLATES.slice(0, 3), TEMPLATES.slice(3)];
  const widths = rows.map((templates) => templates.reduce((sum, [, across]) => sum + across + 1, -1));
  const width = Math.max(...widths);
  const from = x - Math.floor(width / 2);
  must(node, `server fill ${from - 1} ${y} ${row} ${from + width} ${y + 6} ${row} minecraft:black_concrete; `
    + "server time set midnight; server weather clear");
  const lines = [];
  const signs = {};
  let on;
  let off;
  try {
    rows.forEach((templates, i) => {
      let left = from + Math.floor((width - widths[i]) / 2);
      const bottom = i === 0 ? y + 4 : y + 1;
      for (const template of templates) {
        lines.push(hangTemplate(node, template, [left, bottom, row], x, i === 0));
        signs[template[0]] = [left, bottom, row + 1];
        left += template[1] + 1;
      }
    });
    must(node, `server tp @p ${from + width / 2} ${y} ${row + 13.5} 180 -8; wait 40t; server tick freeze`);
    on = stepToPhase(node, signs.Cocktail, 2 * BLINK, 2);
    screenshot(node, "templates-hung");
    off = stepToPhase(node, signs.Cocktail, 2 * BLINK, BLINK + 2);
    screenshot(node, "templates-hung-later");
    const [openLeft, openBottom, openZ] = signs.Open;
    must(node, `camera at ${openLeft + 2},${openBottom + 1},${openZ + 4} look ${openLeft + 2},${openBottom + 1},`
      + `${openZ}; wait 20t`);
    screenshot(node, "templates-open-close");
    for (const [name, sign, [px, py]] of [["op", "Open", [17, 16]], ["e", "Open", [39, 16]],
      ["heart-dip", "Heart", [16, 20]], ["cocktail-v", "Cocktail", [15, 20]]]) {
      const [left, bottom, front] = signs[sign];
      const at = `${left + px / 16},${bottom + py / 16}`;
      must(node, `camera at ${at},${front + 1.2} look ${at},${front}; wait 20t`);
      screenshot(node, `templates-${name}-close`);
    }
    must(node, `camera at ${from + width / 2},${y + 3},${row + 9} look ${from + width / 2},${y + 3},${row}; wait 20t`);
    screenshot(node, "templates-8-blocks");
    must(node, "camera reset; wait 5t");
  } finally {
    send(node, "?server tick unfreeze");
    takeDown(node, [[[from - 1, y, row], [from + width, y + 6, row + 1]]]);
  }
  expect(lines.every((line) => line.endsWith("same")),
    "each template opens from the library with its effects, is kept by Done and hangs on the wall as it was opened, "
      + "lit with the same effects",
    lines.join("; "));
  const straw = (report) => report.brightness.split(" ").at(-1);
  expect(straw(on) === "1.00" && straw(off) === "0.00",
    "the hung cocktail's straw is lit and then out as its blink turns",
    `tick ${on.tick}: ${on.brightness}; tick ${off.tick}: ${off.brightness}`);
}

// The library's tabs on a blank design, in English and then in German, screenshotted on each tab in each; the game's
// language put back to English after.
function checkTemplateTabs(node, x, y, row) {
  const english = templateTabs(node, [x, y, row], "en_us");
  const shows = ({ naming }) => `shown on Templates: ${naming.templates.join(", ") || "neither"}, on Saved: `
    + `${naming.saved.join(", ") || "neither"}`;
  const top = (report) => Number(report.libraryPanel.split(",")[1]);
  expect(english.templates.libraryTab === "templates" && english.templates.library === english.names
    && english.saved.libraryTab === "saved" && top(english.templates) < top(english.saved)
    && english.naming.templates.length === 0 && english.naming.saved.length === 2 && english.reopened === "saved"
    && english.hovered === "Arrow, a template: click to open a copy of it",
    "Templates lists every template from under the tabs, the name field and Save hidden, Saved its designs under "
      + "those, the panel opens on the tab last picked, and the hint says a template opens as a copy",
    `templates: ${english.templates.libraryTab}, ${english.templates.library.split("|").length} listed from `
      + `${top(english.templates)}; saved: ${english.saved.libraryTab} from ${top(english.saved)}; ${shows(english)}; `
      + `reopened on ${english.reopened}; hovered: "${english.hovered}"`);
  let german;
  try {
    must(node, "neonart:language de_de; wait 5s");
    german = templateTabs(node, [x, y, row], "de_de");
  } finally {
    must(node, "neonart:language en_us; wait 5s");
  }
  expect(german.templates.libraryTab === "templates" && german.saved.libraryTab === "saved"
    && german.templates.library === german.names && german.naming.templates.length === 0
    && german.naming.saved.length === 2
    && german.hovered === "Pfeil, eine Vorlage: Klick öffnet eine Kopie",
    "in German the tabs read Vorlagen and Gespeichert, the templates go by their German names, and the hint says a "
      + "template opens as a copy",
    `tabs ${german.templates.libraryTab}, ${german.saved.libraryTab}; listed ${german.templates.library}; `
      + `${shows(german)}; hovered: "${german.hovered}"`);
}

/**
 * The library opened on a blank design in a language, Templates and then Saved picked, each reported and screenshotted,
 * Templates with its third template hovered, then the panel shut and opened again; what it showed, the tab it opened
 * on again, and what the hint said of the hovered template; the templates' names in the language, as the library
 * lists them; and of the name field and Save, by their labels, those shown on each tab.
 */
function templateTabs(node, [x, y, row], language) {
  const words = JSON.parse(readFileSync(join(ROOT, "neonart", "src", "generated", "1.21.1", "assets", MOD_ID,
    "lang", `${language}.json`), "utf8"));
  const label = (key) => words[`${MOD_ID}.designer.${key}`];
  const names = TEMPLATES.map(([name]) => `${label(`template.${name.toLowerCase().replaceAll(" ", "_")}`)}*`)
    .join("|");
  const naming = (report) => [label("name"), label("save")].filter((one) => report.widgets.split("|").includes(one));
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  openDesigner(node, x, y, row - 12);
  clickButtons(node, label("open"), label("library.tab.templates"));
  const templates = designer(node);
  must(node, `cursor ${cellMiddle(templates, 2)}; wait 3t`);
  const hovered = designer(node).said;
  screenshot(node, `templates-tab-${language}`);
  clickButtons(node, label("library.tab.saved"));
  const saved = designer(node);
  screenshot(node, `saved-tab-${language}`);
  clickButtons(node, label("open"), label("open"));
  const reopened = designer(node).libraryTab;
  clickButtons(node, label("open"), label("cancel"));
  return { templates, saved, reopened, hovered, names, naming: { templates: naming(templates), saved: naming(saved) } };
}

/**
 * A template opened from the library of a designer a blank sign opens in the air, by its name, scrolled to where it
 * isn't shown; Done; the sign hung with its anchor in front of a wall block, the player stood on a barrier where the
 * sign hangs above their reach. What came of it, in a line ending "same" where the template opened with its effects
 * and the hung design is the one the library opened, each tube lit with the effect it opened with.
 */
function hangTemplate(node, [name, across, up, effects], [left, bottom, row], x, raised) {
  send(node, "?server clear @p");
  must(node, `server give @p ${SIGN} 1; wait 5t; select 0`);
  const opened = openDesigner(node, x, bottom - 1, row - 12);
  if (opened.open !== true) {
    return `${name}: no designer`;
  }
  clickButtons(node, "Open", "Templates");
  const listed = designer(node);
  const index = listed.library.split("|").indexOf(`${name}*`);
  if (index < 0) {
    must(node, "key press escape; wait 3t; key press escape; wait 3t");
    return `${name}: not listed in ${listed.library}`;
  }
  must(node, `click ${cellMiddle(scrolledTo(node, listed, index), index)}; wait 3t`);
  const shown = designer(node);
  const lit = [...new Set(shown.effects.split(" "))].sort().join(" ");
  clickButtons(node, "Done");
  must(node, "wait 10t");
  const kept = held(node);
  const clickX = left + Math.floor((across - 1) / 2);
  const clickY = bottom + Math.floor((up - 1) / 2);
  const stand = [clickX, bottom - 2, row + 3];
  if (raised) {
    must(node, `server setblock ${stand.join(" ")} minecraft:barrier`);
  }
  must(node, `server tp @p ${clickX + 0.5} ${bottom - 1} ${row + 3.5} 180 0; wait 5t; use ${clickX},${clickY},${row}; `
    + "wait 10t");
  if (raised) {
    must(node, `server setblock ${stand.join(" ")} minecraft:air`);
  }
  const hung = placed(node, [left, bottom, row + 1]);
  const glowing = glow(node, left, bottom, row + 1).effects;
  const same = hung.size === kept.size && hung.tubes === kept.tubes && hung.points === kept.points
    && kept.size === `${across}x${up}` && shown.tubes === kept.tubes && kept.tubes > 0 && lit === effects
    && glowing === shown.effects;
  return `${name}: opened with ${shown.tubes} tubes lit ${lit}, kept ${kept.size} with ${kept.tubes} `
    + `(${kept.points} points), hung ${hung.size} with ${hung.tubes} (${hung.points} points)`
    + (glowing === shown.effects ? "" : ` lit ${glowing}`) + (same ? ", the same" : "");
}

/**
 * The library panel scrolled by the wheel over its first card shown until a design's card, by its place among those
 * listed, is in a row shown; the designer's report then.
 */
function scrolledTo(node, report, index) {
  const [, , , scroll, shown, across] = report.libraryPanel.split(",").map(Number);
  const row = Math.floor(index / across);
  const up = row < scroll ? scroll - row : row >= scroll + shown ? scroll + shown - 1 - row : 0;
  if (up === 0) {
    return report;
  }
  must(node, `scroll ${up} ${cellMiddle(report, scroll * across)}; wait 3t`);
  return designer(node);
}
