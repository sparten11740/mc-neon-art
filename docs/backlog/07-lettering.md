# F07 Neon lettering

Milestone: M1 · Status: todo · Depends on: F05

## Why

Text is one feature of a neon sign, not the whole of it, but shop names, OPEN and BAR signs need it, and tube letters
are hard to draw by hand.

## What the player gets

A Text tool in the designer: type a line, pick a height (from 4 pixels to a whole block and more) and a style, and
click on the grid to place it; it lands as tubes in the current look, one or a few per letter, which can be edited
like any tube.

- Styles: **Tube** (rounded single-line letters, as a neon bender bends them) and **Script** (joined-up, slanted),
  a later style if Tube takes the night.
- Characters: A to Z, 0 to 9, and `& ! ? . , ' " - + # @ $ % : / ( ) *`, plus a heart.

## Acceptance criteria

- [ ] Every character of the Tube style drawn from single strokes on a 4 by 6 grid, with smooth bends where a bent
  tube would bend, at most 4 tubes a character.
- [ ] A line placed at its height, letters spaced by their widths; a line too long for the design is refused with a
  word on the screen.
- [ ] Lowercase typed comes out as the capitals.
- [ ] The placed line is one step to undo.

## Design

- `lettering/rules/TubeFont`: each glyph as strokes of key points on its grid, with its advance; `Lettering` lays a
  line out into tubes at a height and a place, snapped to the pixel grid.

## Tests

- Unit: `TubeFontTest` (every character listed has a glyph, within the limits; a line's width is the sum of its
  advances), `LetteringTest` (a line lands where clicked, at its height).
- Played: OPEN, BAR and a two-line shop name placed on a 3×1 and a 2×2.
