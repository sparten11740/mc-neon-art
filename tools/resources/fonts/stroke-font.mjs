// The stroke fonts' model, whatever file a font comes from (each format's reader, as svg-font.mjs, gives it): glyphs
// by character, each its advance and its strokes, a stroke the points a pen passes, y up from the baseline. Here a
// font is measured, borrows glyphs from another, is scaled so its capitals stand CAP high, simplified and welded, and
// checked against the characters Neon Art's lettering sets, before it is written as the mod reads it.

/** How tall a converted font's capitals stand, in its units: its H's top. */
export const CAP = 1000;
/** How far a simplified stroke may stray from the font's own, in units: a fifth of a pixel at the largest lettering. */
export const TOLERANCE = 2;
/** Every character a font must have: the Tube style's, with lowercase. */
export const REQUIRED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
/** The marks the Tube style sets: a font without one falls back to the Tube style's, which is reported. */
export const MARKS = "&!?.,'\"-+#@$%:/()*";

/** A glyph's bounds over its strokes' points, as [left, bottom, right, top]; none for a glyph with no strokes. */
export function bounds(glyph) {
  const points = glyph.strokes.flat();
  if (points.length === 0) {
    return null;
  }
  const xs = points.map(([x]) => x);
  const ys = points.map(([, y]) => y);
  return [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)];
}

/**
 * A font's metrics, measured from its glyphs rather than taken from what its file claims (EMS fonts claim a cap
 * height their H passes): the capitals' height, the H's top; the x-height, the x's; and how far any glyph reaches
 * above and below the baseline.
 */
export function measured(glyphs) {
  const top = (character) => {
    const box = glyphs.get(character) && bounds(glyphs.get(character));
    if (!box) {
      throw new Error(`no "${character}" to measure the font by`);
    }
    return box[3];
  };
  const boxes = [...glyphs.values()].map(bounds).filter(Boolean);
  return { cap: top("H"), xHeight: top("x"), ascent: Math.max(...boxes.map((box) => box[3])),
    descent: Math.min(...boxes.map((box) => box[1])) };
}

/**
 * A glyph moved into another font's: scaled so the font it comes from stands as tall as the one it joins (their cap
 * heights given), slanted by so much across for each unit up, as an upright figure set beside a script's, and its
 * advance widened by the slant's lean at the cap height.
 */
export function borrowed(glyph, fromCap, toCap, slant = 0) {
  const scale = toCap / fromCap;
  return { advance: glyph.advance * scale + slant * toCap,
    strokes: glyph.strokes.map((stroke) => stroke.map(([x, y]) => [(x + slant * y) * scale, y * scale])) };
}

/** A glyph scaled by a factor, each point rounded to a whole unit, its advance too. */
export function scaled(glyph, factor) {
  return { advance: Math.round(glyph.advance * factor),
    strokes: glyph.strokes.map((stroke) => stroke.map(([x, y]) => [Math.round(x * factor), Math.round(y * factor)])) };
}

/**
 * A glyph's strokes welded where one ends where the next starts, as a pen lifted and set down on the same spot draws
 * one line; a stroke whose points all lie on one spot left out.
 */
export function welded(glyph) {
  const strokes = [];
  for (const stroke of glyph.strokes) {
    const last = strokes.at(-1);
    if (last && same(last.at(-1), stroke[0])) {
      last.push(...stroke.slice(1));
    } else {
      strokes.push([...stroke]);
    }
  }
  return { ...glyph, strokes: strokes.filter((stroke) => stroke.some((point) => !same(point, stroke[0]))) };
}

// Whether two points lie on one spot.
function same([x, y], [otherX, otherY]) {
  return x === otherX && y === otherY;
}

/**
 * A glyph's strokes simplified (Ramer-Douglas-Peucker) to the fewest points that keep each within a tolerance of
 * where it was, its ends kept; repeated points dropped first.
 */
export function simplified(glyph, tolerance = TOLERANCE) {
  return { ...glyph, strokes: glyph.strokes.map((stroke) => reduced(stroke.filter((point, at) => at === 0
    || !same(point, stroke[at - 1])), tolerance)) };
}

// A run of points simplified within a tolerance, its ends kept.
function reduced(points, tolerance) {
  if (points.length < 3) {
    return points;
  }
  const [first, last] = [points[0], points.at(-1)];
  let farthest = 0;
  let at = 0;
  points.slice(1, -1).forEach((point, i) => {
    const away = fromLine(point, first, last);
    if (away > farthest) {
      [farthest, at] = [away, i + 1];
    }
  });
  if (farthest <= tolerance) {
    return [first, last];
  }
  return [...reduced(points.slice(0, at + 1), tolerance).slice(0, -1), ...reduced(points.slice(at), tolerance)];
}

// How far a point lies from the line through two others, or from the first where they lie on one spot.
function fromLine([x, y], [x0, y0], [x1, y1]) {
  const length = Math.hypot(x1 - x0, y1 - y0);
  return length === 0 ? Math.hypot(x - x0, y - y0) : Math.abs((y1 - y0) * (x - x0) - (x1 - x0) * (y - y0)) / length;
}

/**
 * What a font lacks: the required characters it has no strokes for, which make it unfit, and the marks it has none
 * for, which the lettering sets in the Tube style instead.
 */
export function lacking(glyphs) {
  const drawn = (character) => (glyphs.get(character)?.strokes.length ?? 0) > 0;
  return { required: [...REQUIRED].filter((character) => !drawn(character)),
    marks: [...MARKS].filter((character) => !drawn(character)) };
}

/**
 * A converted font as the mod reads it: its id, name and metrics, a space's advance, and each glyph on a line of its
 * own (so a change to one shows as one line changed), its strokes as flat lists of x, y in whole units.
 */
export function written(font) {
  const head = { id: font.id, name: font.name, cap: font.metrics.cap, x_height: font.metrics.xHeight,
    ascent: font.metrics.ascent, descent: font.metrics.descent, space: font.space };
  const lines = [...font.glyphs].sort(([one], [other]) => one.codePointAt(0) - other.codePointAt(0))
    .map(([character, glyph]) => `    ${JSON.stringify(character)}: ${JSON.stringify({ advance: glyph.advance,
      strokes: glyph.strokes.map((stroke) => stroke.flat()) })}`);
  const fields = Object.entries(head).map(([key, value]) => `  ${JSON.stringify(key)}: ${JSON.stringify(value)},`);
  return `{\n${fields.join("\n")}\n  "glyphs": {\n${lines.join(",\n")}\n  }\n}\n`;
}
