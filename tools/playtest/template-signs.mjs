// The templates the mod comes with, and a template's sign by its name.

import { must } from "../blockpilot.mjs";
import { expect } from "./harness.mjs";
import { signCarrying } from "./items.mjs";

/**
 * A template's sign as a give names it, and its size, across and up, from neonart:template, by its TEMPLATES name;
 * on another backing where one is given.
 */
export function templateSign(node, name, backing) {
  const report = must(node, `neonart:template ${templateKey(name)}`);
  expect(report.found, `the template ${name} is found`);
  const design = backing ? JSON.stringify({ ...JSON.parse(report.design), backing }) : report.design;
  return { item: signCarrying(node, design), size: report.size.split("x").map(Number) };
}

/** A template's id, as neonart:template and the lang files know it, from the name the library lists it by. */
export function templateKey(name) {
  return name.toLowerCase().replace(/[()]/g, "").replaceAll(" ", "_");
}

/**
 * The templates that come with the mod, by the names the library lists them by, with their size and the effects their
 * tubes light with, each once, in the library's order.
 */
export const TEMPLATES = [["Open", 4, 2, "chase steady"], ["Open (Lever)", 6, 2, "chase steady"],
  ["Closed (Lever)", 6, 2, "steady"], ["Shop Frame", 4, 2, "steady"], ["Hello", 8, 3, "steady"],
  ["Arrow", 3, 1, "chase"], ["Barber Pole", 2, 4, "pulse steady"], ["Cocktail", 2, 2, "blink steady"],
  ["Cocktails", 5, 4, "pulse steady"], ["Beer", 2, 2, "steady"], ["Coffee", 2, 2, "steady write_on"],
  ["Pizza", 2, 2, "blink steady"], ["Heart", 2, 2, "pulse"], ["Music", 2, 2, "pulse steady"],
  ["Rocket", 2, 3, "chase flicker steady"], ["Moon and Stars", 2, 2, "flicker steady"],
  ["Storm Cloud", 2, 2, "flicker steady"]];

/** The ten templates the mod first came with, by name, as the wall of signs whose cost is set against older builds. */
export const FIRST_TEN = ["Open", "Shop Frame", "Arrow", "Cocktail", "Beer", "Coffee", "Pizza", "Heart",
  "Moon and Stars", "Storm Cloud"];
