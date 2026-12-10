// Reads a single-line SVG font, as pen plotters' Hershey and EMS fonts come, into the stroke fonts' model
// (stroke-font.mjs): each glyph its advance and its strokes, each stroke the points a pen passes in font units, y up
// from the baseline. Curves are flattened into short lines; a font's own metadata is kept as its notice.

// How many lines a curve is flattened into; the converter simplifies them again to what a size needs.
const CURVE_LINES = 16;
// The XML entities a glyph's unicode attribute is written with, beyond numeric ones.
const ENTITIES = { amp: "&", lt: "<", gt: ">", quot: "\"", apos: "'" };

// The highest code point Unicode has; a numeric entity past it stands for no character.
const LAST_CODE_POINT = 0x10ffff;

/**
 * Text with its XML entities, named or numeric, read as the characters they stand for; one standing for none, a name
 * XML doesn't have or a number past Unicode's last, left as written.
 */
export function decoded(text) {
  return text.replace(/&(#x[0-9a-f]+|#\d+|\w+);/gi, (whole, name) => {
    if (name[0] === "#") {
      const code = name[1].toLowerCase() === "x" ? parseInt(name.slice(2), 16) : Number(name.slice(1));
      return code <= LAST_CODE_POINT ? String.fromCodePoint(code) : whole;
    }
    return ENTITIES[name] ?? whole;
  });
}

// An attribute's value in an element's attributes, in double quotes or single, decoded, or undefined.
function attribute(attributes, name) {
  const found = new RegExp(`\\s${name}\\s*=\\s*(?:"([^"]*)"|'([^']*)')`).exec(` ${attributes}`);
  return found ? decoded(found[1] ?? found[2]) : undefined;
}

// An element's opening tags by name, each its attributes: a ">" inside a quoted value doesn't end the tag.
function tags(text, name) {
  return [...text.matchAll(new RegExp(`<${name}\\b((?:[^>"']|"[^"]*"|'[^']*')*?)\\/?>`, "g"))].map((tag) => tag[1]);
}

/**
 * An SVG font's family, its metadata as written (its license and credits, for the notice shipped beside it), its
 * default advance, and its glyphs by character: each its advance and its strokes, a stroke a list of [x, y].
 */
export function readSvgFont(text) {
  const [font] = tags(text, "font");
  if (font === undefined) {
    throw new Error("no <font> element: not an SVG font");
  }
  const advance = Number(attribute(font, "horiz-adv-x") ?? 0);
  const [face] = tags(text, "font-face");
  const glyphs = new Map();
  for (const attributes of tags(text, "glyph")) {
    const unicode = attribute(attributes, "unicode");
    if (unicode === undefined || [...unicode].length !== 1) {
      continue;
    }
    const own = attribute(attributes, "horiz-adv-x");
    glyphs.set(unicode, { advance: own === undefined ? advance : Number(own),
      strokes: pathStrokes(attribute(attributes, "d") ?? "") });
  }
  const metadata = /<metadata>([\s\S]*?)<\/metadata>/.exec(text);
  return { family: face === undefined ? undefined : attribute(face, "font-family"), notice: metadata?.[1].trim() ?? "",
    glyphs };
}

/**
 * A path's data as strokes, each the points a pen passes between pen-ups, absolute: lines as they are, curves
 * (cubic, quadratic and their smooth forms) flattened, a closed subpath ending back at its start. Arcs are refused,
 * as no single-line font draws them.
 */
export function pathStrokes(data) {
  const pen = { at: [0, 0], start: [0, 0], control: null, curved: 0, strokes: [], stroke: null };
  for (const [, command, numbers] of data.matchAll(/([MmLlHhVvCcSsQqTtZzAa])([^MmLlHhVvCcSsQqTtZzAa]*)/g)) {
    const values = (numbers.match(/[-+]?(?:\d+\.?\d*|\.\d+)(?:e[-+]?\d+)?/gi) ?? []).map(Number);
    STEPS[command.toUpperCase()](pen, values, command === command.toLowerCase());
  }
  return pen.strokes.filter((stroke) => stroke.length >= 2);
}

// Moves a pen to a point, relative to where it is or not, starting a stroke there.
function moveTo(pen, [x, y], relative) {
  pen.at = relative ? [pen.at[0] + x, pen.at[1] + y] : [x, y];
  pen.start = pen.at;
  pen.stroke = [pen.at];
  pen.strokes.push(pen.stroke);
  pen.control = null;
}

// Draws a pen on to a point, absolute, starting a stroke where it is if none is open (after a closed subpath).
function lineTo(pen, point) {
  if (!pen.stroke) {
    pen.stroke = [pen.at];
    pen.strokes.push(pen.stroke);
  }
  pen.stroke.push(point);
  pen.at = point;
  pen.control = null;
}

// Each path command's step: what a pen does with its numbers, taken in groups as the command repeats.
const STEPS = {
  M: (pen, values, relative) => groups(values, 2).forEach((point, at) => (at === 0 ? moveTo(pen, point, relative)
    : lineTo(pen, offset(pen, point, relative)))),
  L: (pen, values, relative) => groups(values, 2).forEach((point) => lineTo(pen, offset(pen, point, relative))),
  H: (pen, values, relative) => values.forEach((x) => lineTo(pen, [relative ? pen.at[0] + x : x, pen.at[1]])),
  V: (pen, values, relative) => values.forEach((y) => lineTo(pen, [pen.at[0], relative ? pen.at[1] + y : y])),
  C: (pen, values, relative) => groups(values, 6).forEach((six) => curve(pen, [offset(pen, six.slice(0, 2), relative),
    offset(pen, six.slice(2, 4), relative), offset(pen, six.slice(4), relative)])),
  S: (pen, values, relative) => groups(values, 4).forEach((four) => curve(pen, [mirrored(pen, 3),
    offset(pen, four.slice(0, 2), relative), offset(pen, four.slice(2), relative)])),
  Q: (pen, values, relative) => groups(values, 4).forEach((four) => curve(pen, [offset(pen, four.slice(0, 2), relative),
    offset(pen, four.slice(2), relative)])),
  T: (pen, values, relative) => groups(values, 2).forEach((two) => curve(pen, [mirrored(pen, 2),
    offset(pen, two, relative)])),
  Z: (pen) => {
    if (pen.stroke && (pen.at[0] !== pen.start[0] || pen.at[1] !== pen.start[1])) {
      lineTo(pen, pen.start);
    }
    pen.at = pen.start;
    pen.control = null;
    pen.stroke = null;
  },
  A: () => {
    throw new Error("an arc in a glyph's path: single-line fonts draw none, so this reader takes none");
  },
};

// A command's numbers in groups of a size.
function groups(values, size) {
  return Array.from({ length: Math.floor(values.length / size) }, (_, at) => values.slice(at * size, at * size + size));
}

// A point, absolute: as given, or from where the pen is.
function offset(pen, [x, y], relative) {
  return relative ? [pen.at[0] + x, pen.at[1] + y] : [x, y];
}

// The last curve's control point mirrored through where the pen is, as a smooth curve's first control, where the last
// command drew a curve of the same kind (so many controls: 3 cubic, 2 quadratic); the pen's own place after anything
// else, as SVG has it.
function mirrored(pen, controls) {
  return pen.control && pen.curved === controls ? [2 * pen.at[0] - pen.control[0], 2 * pen.at[1] - pen.control[1]]
    : pen.at;
}

// Draws a Bézier curve from where the pen is through its controls to its end, flattened, keeping its last control.
function curve(pen, [...controls]) {
  const points = [pen.at, ...controls];
  for (let line = 1; line <= CURVE_LINES; line++) {
    lineTo(pen, bezier(points, line / CURVE_LINES));
  }
  pen.control = controls.at(-2);
  pen.curved = controls.length;
}

// A Bézier curve's point at t, by de Casteljau.
function bezier(points, t) {
  let at = points;
  while (at.length > 1) {
    at = at.slice(1).map((point, i) => [at[i][0] + (point[0] - at[i][0]) * t, at[i][1] + (point[1] - at[i][1]) * t]);
  }
  return at[0];
}
