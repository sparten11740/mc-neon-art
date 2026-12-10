// Tests for the stroke fonts' conversion: the SVG font reader, the model's steps, and the fonts Neon Art ships.
//   node --test tools/resources/fonts.test.mjs
import assert from "node:assert/strict";
import { test } from "node:test";
import { converted, FONTS } from "./fonts.mjs";
import { borrowed, CAP, lacking, MARKS, measured, REQUIRED, simplified, welded, written }
  from "./fonts/stroke-font.mjs";
import { decoded, pathStrokes, readSvgFont } from "./fonts/svg-font.mjs";

const FONT = `<svg><font horiz-adv-x="500"><font-face font-family="Test" cap-height="1"/>
<glyph unicode="H" horiz-adv-x="600" d="M 0 0 L 0 700 M 400 0 L 400 700 M 0 350 L 400 350"/>
<glyph unicode="x" d="M 0 0 L 300 300 M 0 300 L 300 0"/>
<glyph unicode="&apos;" d="M 10 700 L 10 600"/><glyph unicode="ab" d="M 0 0 L 1 1"/>
</font><metadata>License: test</metadata></svg>`;

test("an SVG font's glyphs are read by character, with their advances, the font's default where none is given", () => {
  const font = readSvgFont(FONT);
  assert.equal(font.family, "Test");
  assert.equal(font.notice, "License: test");
  assert.deepEqual([...font.glyphs.keys()], ["H", "x", "'"], "a glyph for more than one character is left out");
  assert.equal(font.glyphs.get("H").advance, 600);
  assert.equal(font.glyphs.get("x").advance, 500);
  assert.deepEqual(font.glyphs.get("H").strokes, [[[0, 0], [0, 700]], [[400, 0], [400, 700]], [[0, 350], [400, 350]]]);
});

test("entities are decoded, named and numeric", () => {
  assert.equal(decoded("&quot;&apos;&amp;&#65;&#x42;&nope;"), "\"'&AB&nope;");
});

test("a path's relative moves, lines across and up, and a closed subpath are drawn as a pen draws them", () => {
  assert.deepEqual(pathStrokes("m 10 10 l 5 0 v 5 h -5 z M 0 0 L 1 1"), [[[10, 10], [15, 10], [15, 15], [10, 15],
    [10, 10]], [[0, 0], [1, 1]]]);
});

test("a curve is flattened from where the pen is to its end, through its controls' pull", () => {
  const [stroke] = pathStrokes("M 0 0 Q 50 100 100 0");
  assert.deepEqual(stroke[0], [0, 0]);
  assert.deepEqual(stroke.at(-1), [100, 0]);
  assert.equal(Math.max(...stroke.map(([, y]) => y)), 50, "a quadratic peaks half way to its control");
});

test("an arc is refused, as no single-line font draws one", () => {
  assert.throws(() => pathStrokes("M 0 0 A 5 5 0 0 1 10 0"), /arc/);
});

test("strokes meeting end to start are welded into one, and a stroke on one spot is dropped", () => {
  const glyph = welded({ advance: 1,
    strokes: [[[0, 0], [5, 0]], [[5, 0], [5, 5]], [[9, 9], [9, 9]], [[1, 1], [2, 2]]] });
  assert.deepEqual(glyph.strokes, [[[0, 0], [5, 0], [5, 5]], [[1, 1], [2, 2]]]);
});

test("a stroke is simplified to the fewest points within its tolerance, its ends and its corners kept", () => {
  const glyph = simplified({ advance: 1, strokes: [[[0, 0], [5, 1], [10, 0], [10, 0], [10, 10]]] }, 2);
  assert.deepEqual(glyph.strokes, [[[0, 0], [10, 0], [10, 10]]]);
});

test("a borrowed glyph is scaled to stand as tall as the font it joins, slanted, and widened by its lean", () => {
  const glyph = borrowed({ advance: 100, strokes: [[[0, 0], [0, 50]]] }, 50, 100, 0.5);
  assert.deepEqual(glyph.strokes, [[[0, 0], [50, 100]]]);
  assert.equal(glyph.advance, 250);
});

test("a font is measured by its own H and x, not by what its file claims", () => {
  assert.deepEqual(measured(readSvgFont(FONT).glyphs), { cap: 700, xHeight: 300, ascent: 700, descent: 0 });
});

test("what a font lacks: the characters the lettering needs, and the marks it falls back on the Tube style for", () => {
  const { required, marks } = lacking(readSvgFont(FONT).glyphs);
  assert.equal(required.length, REQUIRED.length - 2, "only H and x drawn");
  assert.ok(!marks.includes("'") && marks.length === MARKS.length - 1);
});

test("each font Neon Art ships converts with every character the lettering needs, its capitals CAP high", () => {
  for (const entry of FONTS) {
    const font = converted(entry);
    assert.deepEqual(font.lacks.required, [], `${font.id} lacks nothing it needs`);
    const top = Math.max(...font.glyphs.get("H").strokes.flat().map(([, y]) => y));
    assert.equal(top, CAP, `${font.id}'s H stands ${CAP} high`);
    assert.ok(font.notice.length > 0, `${font.id} ships a notice`);
    const parsed = JSON.parse(written(font));
    assert.equal(Object.keys(parsed.glyphs).length, font.glyphs.size, `${font.id}'s written glyphs read back whole`);
  }
});

test("Hershey Script's figures and marks are borrowed single-stroke, not drawn twice over", () => {
  const script = converted(FONTS.find((entry) => entry.id === "script"));
  for (const character of "0123456789!") {
    assert.ok(script.glyphs.get(character).strokes.length <= 2, `${character} in at most two strokes`);
  }
  assert.ok(script.notice.includes("HersheySans1.svg"), "the lender's notice shipped too");
});
