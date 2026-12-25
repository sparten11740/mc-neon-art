#!/usr/bin/env node
// Writes Neon Art's generated resources for each data format the nodes read: each node's build adds
// neonart/src/generated/<its data_format>/ to its resources, and neonart/src/gametest/generated/<format>/ to its
// GameTests', which never reach the jar. Each feature writes its own (tools/resources/<feature>.mjs) through the
// format's output, and the lang of all of them is written last, a file for each language. Change these scripts,
// never what they write. Files under those folders no longer written are deleted, so rerunning the generator leaves
// `git status` clean.
//
//   node tools/generate_resources.mjs
import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join, relative } from "node:path";
import { ROOT, TREE, treeProperties } from "./nodes.mjs";
import { designerResources } from "./resources/designer.mjs";
import { effectsResources } from "./resources/effects.mjs";
import { fontsResources } from "./resources/fonts.mjs";
import { gameTestResources } from "./resources/gametest.mjs";
import { pixelPack } from "./resources/pixel-pack.mjs";
import { signResources } from "./resources/sign.mjs";

const MOD_ID = treeProperties().mod_id;

// Each data format, the versions it serves, and what its packs call differently, after Glowline's generator: the data
// version a structure file is written at (newer versions upgrade it as they load it), the folders structures, loot
// tables, recipes, advancements and block tags sit in, the loaders' common tag of glass blocks, whether items need a
// definition beside their model, how a recipe names an ingredient (an item's id or a tag's after its #) and its result,
// and how a loot table says when a pool applies and what is done to what it drops (see listedWhen and bothWhens);
// and what a resource pack in the jar says it is made for.
// Glowline's holds the rest as a feature first needs it: glowing model elements.
const FORMATS = {
  // 1.20.1: the folders' names plural, and an item's data a tag rather than components.
  "1.20.1": {
    dataVersion: 3465, structures: "structures", lootTables: "loot_tables", recipes: "recipes",
    advancements: "advancements", blockTags: "tags/blocks", glassBlocks: "#forge:glass", itemDefinitions: false,
    ingredient: ingredientObject, result: (id, count) => ({ item: id, count }), when: listedWhen, doing: taggedDoing,
    packFormat: { pack_format: 15 },
  },
  // 1.21.1.
  "1.21.1": {
    dataVersion: 3955, structures: "structure", lootTables: "loot_table", recipes: "recipe",
    advancements: "advancement", blockTags: "tags/block", glassBlocks: "#c:glass_blocks", itemDefinitions: false,
    ingredient: ingredientObject, result: (id, count) => ({ id, count }), when: listedWhen, doing: listedDoing,
    packFormat: { pack_format: 34 },
  },
  // 1.21.4 and later (1.21.11 and 26.x): item model definitions in assets/<id>/items; loot conditions and functions
  // in both the old spelling and 26.3's. The pack's format has no end, as its one file means the same in every later
  // one, and the game drops a pack picked before once its format has passed.
  "1.21.4": {
    dataVersion: 4189, structures: "structure", lootTables: "loot_table", recipes: "recipe",
    advancements: "advancement", blockTags: "tags/block", glassBlocks: "#c:glass_blocks", itemDefinitions: true,
    ingredient: (ref) => ref, result: (id, count) => ({ id, count }), when: bothWhens, doing: bothDoings,
    packFormat: { min_format: 75, max_format: 9999 },
  },
};

// Each loot condition and function a feature names, as [kind, ...its values], in the spelling up to 26.2, a list under
// "conditions" each named by "condition" and one under "functions" each named by "function", and in 26.3's, one under
// "condition" and one under "modifier", each named by "type", match_block taking block_state_property's place. A
// version reads the spelling it knows and ignores the other: 26.3 drops the old lists without a word, so a table the
// old way there loses every condition and function.
const LISTED = {
  blockState: (block, state) => ({ condition: "minecraft:block_state_property", block, properties: state }),
  copyFromBlockEntity: (components) => ({ function: "minecraft:copy_components", source: "block_entity",
    include: components }),
};
const TYPED = {
  blockState: (block, state) => ({ type: "minecraft:match_block", blocks: block, state }),
  copyFromBlockEntity: (components) => ({ type: "minecraft:copy_components", source: "block_entity",
    include: components }),
};

/** When a loot pool applies, as versions up to 26.2 read it: each condition in a list. */
function listedWhen(conditions) {
  return { conditions: conditions.map(([kind, ...values]) => LISTED[kind](...values)) };
}

/** What is done to what a loot entry drops, as versions up to 26.2 read it: each function in a list. */
function listedDoing(functions) {
  return { functions: functions.map(([kind, ...values]) => LISTED[kind](...values)) };
}

/**
 * What is done to what a loot entry drops on 1.20.1, whose items have no components: what a later version copies as the
 * component neonart:design copied from under "design" in the block entity's tag into the item's, by the whole name.
 */
function taggedDoing(functions) {
  return { functions: functions.map(([, components]) => ({ function: "minecraft:copy_nbt", source: "block_entity",
    ops: components.map((id) => ({ source: id.split(":")[1], target: id, op: "replace" })) })) };
}

/** Only one of 26.3's, which takes one condition or one function where a list was. */
function typed(written) {
  if (written.length !== 1) {
    throw new Error(`26.3's spelling is written for one loot condition or function, not ${written.length}`);
  }
  const [kind, ...values] = written[0];
  return TYPED[kind](...values);
}

/** When a loot pool applies, for a format serving both sides of 26.3's change: the list beside 26.3's one. */
function bothWhens(conditions) {
  return { ...listedWhen(conditions), condition: typed(conditions) };
}

/** What is done to what a loot entry drops, for a format serving both sides of 26.3's change. */
function bothDoings(functions) {
  return { ...listedDoing(functions), modifier: typed(functions) };
}

/** An ingredient as recipes named one up to 1.21.1: an item's id, or a tag's after its #. */
function ingredientObject(ref) {
  return ref.startsWith("#") ? { tag: ref.slice(1) } : { item: ref };
}

// Every feature's resources, each written for every format.
const FEATURES = [gameTestResources, signResources, pixelPack, designerResources, effectsResources,
  fontsResources];

// Where each kind of output goes, by format below it: the mod's own resources, and those only its GameTests read.
const OUTPUTS = {
  main: join(TREE, "src", "generated"),
  gametest: join(TREE, "src", "gametest", "generated"),
};

const written = new Set();

// How wide a line of the JSON written may be, in characters, as the repository's code is.
const WIDTH = 120;

/**
 * JSON as people read it: an array or object on one line where it fits in the width, else one entry a line, indented
 * two spaces a level. A line starts so far in, with its key, when it has one.
 */
function pretty(value, lead = 0, indent = "") {
  const inline = oneLine(value);
  if (typeof value !== "object" || value === null || lead + inline.length <= WIDTH) {
    return inline;
  }
  const inner = `${indent}  `;
  const [open, close, entries] = Array.isArray(value)
    ? ["[", "]", value.map((entry) => [inner, entry])]
    : ["{", "}", Object.entries(value).map(([key, entry]) => [`${inner}${JSON.stringify(key)}: `, entry])];
  const lines = entries.map(([start, entry]) => `${start}${pretty(entry, start.length, inner)}`);
  return `${open}\n${lines.join(",\n")}\n${indent}${close}`;
}

/** JSON on one line, a space after each comma and colon. */
function oneLine(value) {
  if (typeof value !== "object" || value === null) {
    return JSON.stringify(value);
  }
  if (Array.isArray(value)) {
    return `[${value.map(oneLine).join(", ")}]`;
  }
  return `{${Object.entries(value).map(([key, entry]) => `${JSON.stringify(key)}: ${oneLine(entry)}`).join(", ")}}`;
}

/** Writes a file under an output, if its content changed; every file written this run is kept, the rest deleted. */
function write(output, formatName, path, content) {
  const file = join(OUTPUTS[output], formatName, path);
  written.add(file);
  const bytes = typeof content === "string" ? Buffer.from(content) : content;
  if (existsSync(file) && readFileSync(file).equals(bytes)) {
    return;
  }
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, bytes);
}

/** Deletes the files under a folder this run did not write, and the folders left empty; whether it is empty now. */
function removeStale(folder) {
  for (const entry of readdirSync(folder, { withFileTypes: true })) {
    const path = join(folder, entry.name);
    if (entry.isDirectory() ? removeStale(path) : !written.has(path)) {
      rmSync(path, { recursive: true });
      console.log(`removed ${relative(ROOT, path)}`);
    }
  }
  return readdirSync(folder).length === 0;
}

/**
 * A shaped crafting recipe in a format: its rows of key letters, each letter's ingredient (an item's id or a tag's),
 * and so many of the item it makes.
 */
function shaped(format, pattern, key, result, count) {
  const keys = Object.fromEntries(Object.entries(key).map(([letter, ref]) => [letter, format.ingredient(ref)]));
  return {
    type: "minecraft:crafting_shaped", category: "misc", pattern, key: keys, result: format.result(result, count),
  };
}

/**
 * The advancement that unlocks a recipe in a player's recipe book once they hold any of the items given, as the game's
 * own recipes are unlocked: without one, a mod's recipe never shows there. It leaves out the game's has_the_recipe
 * criterion, whose condition 26.3 renamed (recipe to recipes); a player who knows the recipe already is given it again.
 */
function recipeUnlock(recipe, items) {
  const criteria = Object.fromEntries(items.map((item) => [`has_${item.split(":")[1]}`,
    { trigger: "minecraft:inventory_changed", conditions: { items: [{ items: [item] }] } }]));
  return {
    parent: "minecraft:recipes/root", criteria, requirements: [Object.keys(criteria)], rewards: { recipes: [recipe] },
  };
}

/**
 * A flat item in a format, drawn from its own texture: its model, its definition where the format has them, and its
 * texture's PNG.
 */
function writeItem(formatName, name, texture) {
  const format = FORMATS[formatName];
  write("main", formatName, `assets/${MOD_ID}/models/item/${name}.json`,
    `${pretty({ parent: "minecraft:item/generated", textures: { layer0: `${MOD_ID}:item/${name}` } })}\n`);
  if (format.itemDefinitions) {
    write("main", formatName, `assets/${MOD_ID}/items/${name}.json`,
      `${pretty({ model: { type: "minecraft:model", model: `${MOD_ID}:item/${name}` } })}\n`);
  }
  write("main", formatName, `assets/${MOD_ID}/textures/item/${name}.png`, texture);
}

/**
 * What a feature writes through for one format: files, JSON, recipes, flat items and lang entries, under its id, each
 * entry in a language (en_us unless named).
 */
function outputFor(formatName) {
  const lang = {};
  const format = FORMATS[formatName];
  return {
    modId: MOD_ID,
    format,
    write: (output, path, content) => write(output, formatName, path, content),
    json: (output, path, value) => write(output, formatName, path, `${pretty(value)}\n`),
    shaped: (name, pattern, key, result, count, unlockedBy) => {
      write("main", formatName, `data/${MOD_ID}/${format.recipes}/${name}.json`,
        `${pretty(shaped(format, pattern, key, result, count))}\n`);
      write("main", formatName, `data/${MOD_ID}/${format.advancements}/recipes/misc/${name}.json`,
        `${pretty(recipeUnlock(`${MOD_ID}:${name}`, unlockedBy))}\n`);
    },
    item: (name, texture) => writeItem(formatName, name, texture),
    lang: (entries, locale = "en_us") => Object.assign(lang[locale] ??= {}, entries),
    lines: lang,
  };
}

for (const formatName of Object.keys(FORMATS)) {
  const out = outputFor(formatName);
  FEATURES.forEach((feature) => feature(out));
  for (const [locale, lines] of Object.entries(out.lines)) {
    const sorted = Object.fromEntries(Object.entries(lines).sort(([one], [other]) => one.localeCompare(other)));
    out.json("main", `assets/${MOD_ID}/lang/${locale}.json`, sorted);
  }
}
for (const folder of Object.values(OUTPUTS)) {
  if (existsSync(folder)) {
    removeStale(folder);
  }
}
console.log(`${written.size} files written`);
