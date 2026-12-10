#!/usr/bin/env node
// The lettering's stroke fonts (docs/backlog/21-board-typing-and-script.md): each converted from a single-line font's
// file in fonts/ and written as assets/<mod>/lettering/<id>.json, its license and notices beside it as <id>.txt, as
// its license asks that they travel with its data. The mod bends a font's strokes into tubes at whatever size is set.
//
// To add a font: put its file in fonts/ with any license text it needs, check it, and add it to FONTS.
//   node tools/resources/fonts.mjs check <font file>   what it measures, and what it lacks
//   node tools/resources/fonts.mjs list                each font Neon Art ships, and what each lacks
// A format other than SVG fonts gets its own reader beside svg-font.mjs, named in READERS.
import { readFileSync } from "node:fs";
import { dirname, extname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { borrowed, CAP, lacking, MARKS, measured, REQUIRED, scaled, simplified, welded, written }
  from "./fonts/stroke-font.mjs";
import { readSvgFont } from "./fonts/svg-font.mjs";

const FONTS_DIR = join(dirname(fileURLToPath(import.meta.url)), "fonts");
// Each font file's reader, by its extension: the font's family, its notice and its glyphs.
const READERS = { ".svg": readSvgFont };

/**
 * Each font Neon Art ships: its id (the resource's name), its file, any glyphs it borrows from another file (those
 * characters taken from it, scaled to stand as tall, slanted so much across for each unit up), and any license texts
 * in fonts/ to ship with its notice. Hershey Script's own figures and marks are drawn twice over, so it borrows
 * Hershey Sans's single-stroke ones, slanted to its lean.
 */
export const FONTS = [
  { id: "script", file: "HersheyScript1.svg",
    borrow: [{ file: "HersheySans1.svg", characters: `0123456789${MARKS}`, slant: 0.2 }], licenses: [] },
];
// The characters a font ships: those the lettering sets, and the space; the rest of a font's file stays behind.
const SHIPPED = new Set([...REQUIRED, ...MARKS, " "]);

/** A font file read by its format's reader, from fonts/ or a path given. */
export function read(file) {
  const path = resolve(FONTS_DIR, file);
  const reader = READERS[extname(path).toLowerCase()];
  if (!reader) {
    throw new Error(`${file}: no reader for ${extname(path) || "a file without an extension"}`);
  }
  return reader(readFileSync(path, "utf8"));
}

/**
 * A font converted as the mod reads it: its borrowed glyphs taken in, scaled so its capitals stand CAP high, each
 * glyph welded and simplified; with what it lacks, and the notice to ship beside it, its own and its borrowings'.
 */
export function converted({ id, file, borrow = [], licenses = [] }) {
  const source = read(file);
  const glyphs = new Map(source.glyphs);
  const notices = [`${file}:\n${source.notice}`];
  const cap = measured(source.glyphs).cap;
  for (const lending of borrow) {
    const lender = read(lending.file);
    const fromCap = measured(lender.glyphs).cap;
    for (const character of lending.characters) {
      if (!lender.glyphs.has(character)) {
        throw new Error(`font ${id}: ${lending.file} has no ${character} to lend`);
      }
      glyphs.set(character, borrowed(lender.glyphs.get(character), fromCap, cap, lending.slant));
    }
    notices.push(`${lending.file} (${lending.characters}):\n${lender.notice}`);
  }
  const shipped = new Map([...glyphs].filter(([character]) => SHIPPED.has(character)));
  const metrics = measured(shipped);
  const factor = CAP / metrics.cap;
  const shaped = new Map([...shipped].map(([character, glyph]) => [character, simplified(welded(scaled(glyph,
    factor)))]));
  const fit = (value) => Math.round(value * factor);
  return {
    id, name: source.family ?? id, glyphs: shaped, lacks: lacking(shaped),
    metrics: { cap: CAP, xHeight: fit(metrics.xHeight), ascent: fit(metrics.ascent), descent: fit(metrics.descent) },
    space: fit(glyphs.get(" ")?.advance ?? metrics.cap / 3),
    notice: [...notices, ...licenses.map((license) => readFileSync(join(FONTS_DIR, license), "utf8"))].join("\n\n"),
  };
}

/** Writes each font Neon Art ships, and its notice, refusing any that lacks a character the lettering needs. */
export function fontsResources(out) {
  for (const entry of FONTS) {
    const font = converted(entry);
    if (font.lacks.required.length > 0) {
      throw new Error(`font ${font.id} (${entry.file}) lacks ${font.lacks.required.join(" ")}`);
    }
    out.write("main", `assets/${out.modId}/lettering/${font.id}.json`, written(font));
    out.write("main", `assets/${out.modId}/lettering/${font.id}.txt`, `${font.notice}\n`);
  }
}

// What a font measures and lacks, as check and list print it: its strokes and points too, as a sign counts them.
function report(font) {
  const glyphs = [...font.glyphs.values()];
  const strokes = glyphs.map((glyph) => glyph.strokes.length);
  const points = glyphs.map((glyph) => glyph.strokes.reduce((sum, stroke) => sum + stroke.length, 0));
  return [`${font.id}: ${font.name}, ${font.glyphs.size} glyphs`,
    `  x-height ${font.metrics.xHeight}, ascent ${font.metrics.ascent}, descent ${font.metrics.descent} `
      + `(capitals ${CAP}), space ${font.space}`,
    `  strokes a glyph: at most ${Math.max(...strokes)}; points a glyph: at most ${Math.max(...points)}`,
    `  lacks: ${font.lacks.required.join(" ") || "nothing it needs"}; marks set as spaces: `
      + `${font.lacks.marks.join(" ") || "none"}`].join("\n");
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const [command, file] = process.argv.slice(2);
  if (command === "check" && file) {
    const font = converted({ id: "checked", file: resolve(file) });
    console.log(report(font));
    process.exitCode = font.lacks.required.length > 0 ? 1 : 0;
  } else if (command === "list") {
    FONTS.forEach((entry) => console.log(report(converted(entry))));
  } else {
    console.error("usage: node tools/resources/fonts.mjs check <font file> | list");
    process.exitCode = 2;
  }
}
