// The templates the mod comes with, and a template's sign by its name.

import { must } from "../blockpilot.mjs";
import { expect } from "./harness.mjs";
import { MOD_ID, SIGN } from "./sign.mjs";

/** A template's sign as a give names it, and its size, across and up, from neonart:template, by its TEMPLATES name. */
export function templateSign(node, name) {
  const report = must(node, `neonart:template ${name.toLowerCase().replaceAll(" ", "_")}`);
  expect(report.found, `the template ${name} is found`);
  return { item: `${SIGN}[${MOD_ID}:design=${report.design}]`, size: report.size.split("x").map(Number) };
}

/**
 * The templates that come with the mod, by the names the library lists them by, with their size and the effects their
 * tubes light with, each once, in order: shop fronts in a row over food, drink and decor.
 */
export const TEMPLATES = [["Open", 4, 2, "chase steady"], ["Shop Frame", 4, 2, "steady"], ["Arrow", 3, 1, "chase"],
  ["Cocktail", 2, 2, "blink steady"], ["Beer", 2, 2, "steady"], ["Coffee", 2, 2, "steady write_on"],
  ["Pizza", 2, 2, "blink steady"], ["Heart", 2, 2, "pulse"], ["Moon and Stars", 2, 2, "flicker steady"],
  ["Storm Cloud", 2, 2, "flicker steady"]];
