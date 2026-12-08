# F07 Neon lettering

Milestone: M1 · Status: done · Depends on: F05

## Why

Text is one feature of a neon sign, not the whole of it, but shop names, OPEN and BAR signs need it, and tube letters
are hard to draw by hand.

## What the player gets

A Text tool in the designer: type a line, pick a height (from 4 pixels to a whole block and more) and a style, and
click on the grid to place it; it lands as tubes in the current look, one or a few per letter, which can be edited
like any tube.

- Styles: **Tube** (rounded single-line letters, as a neon bender bends them). **Script** (joined-up, slanted) is
  left for later: Tube is the only style, so there is no style picker yet.
- Characters: A to Z, 0 to 9, and `& ! ? . , ' " - + # @ $ % : / ( ) *`, plus a heart.

## Acceptance criteria

- [x] Every character of the Tube style drawn from single strokes on a 4 by 6 grid, with smooth bends where a bent
  tube would bend, at most 4 tubes a character.
- [x] A line placed at its height, letters spaced by their widths; a line too long for the design is refused with a
  word on the screen.
- [x] Lowercase typed comes out as the capitals.
- [x] The placed line is one step to undo.

## Design

- `lettering/rules/TubeFont`: 55 glyphs written as `Strokes` (shared with the shapes) on the 4 by 6 grid in half
  steps, 8 across and 12 up, descenders to 2 below; a glyph is as wide as its rightmost point, 3 apart, a space 4.
  "<3" is the heart, and a character outside the style can't be typed.
- `Lettering` lays a line out at a height (`HEIGHTS`, 4 to 96 pixels) from its top left, in whole pixels: each glyph
  is as wide as its scaled width (an even width stays even), its points placed from the nearer edge
  (`Strokes.scaled`), so a letter is the same, and as symmetric as drawn, wherever it stands. `fit` checks the box
  before any point is made: set, empty, off the grid, past the limits.
- `Editor.writing`/`lettersHigh`/`lettered` and `Gestures`: a click sets the line, one change.
- The screen: a text field and a - height + row under Shapes. The line is shown where a click would set it, outlined,
  red and explained in the hint where it is refused.

## Tests

- Unit: `TubeFontTest` (every character listed has a glyph within the limits; lowercase, "<3", what can't be typed),
  `LetteringTest` (a line lands with its top left where put, at its height; spacing; the same glyph wherever it
  stands; refusals; height steps), `StrokesTest`, and the text tool's cases in `EditorTest` and `GesturesTest`.
- Played, `lettering`: OPEN on a 3 × 1 (previewed, set, undone, refused further right with the hint saying why), and
  JOE'S over BAR and a heart on a 3 × 2, both hung lit at midnight.
