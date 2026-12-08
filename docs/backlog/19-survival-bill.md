# F19 Survival costs: the bill

Milestone: M3 · Status: todo · Depends on: F18, F09

## Why

F18 picked what a sign costs. The bill works it out the same way on the client, to show it while the player draws,
and on the server, which charges it (F20).

## What the player gets

A line in the designer, in survival, listing what the sign costs and what the player lacks; for an edit of a placed
sign, what the edit adds and what it gives back. Nothing in creative, or where the game rule makes signs free.

## Acceptance criteria

- [x] The bill of a design: a copper ingot for each block past the first, a glass pane for each block of tube (all
  its tubes together, rounded up), one of each dye its colors are nearest, a black concrete for each block its board
  covers, a redstone dust for each tube that is not steady.
- [x] A color's dye: the nearest of the game's 16 dyes, by a fixed table for the palette's swatches and by nearest
  color for any other hex.
- [x] The bill of an edit: the design's whole bill after less its whole bill before, item by item, never a bill of
  the parts changed, whose rounding would mint glass. What is more is paid (a larger size, more tube, a new dye, the
  board turned on, a tube given an effect); what is less is given back. So any run of edits nets the last design's
  bill less the first's.
- [ ] Shown in the designer with what the player lacks, short enough to fit beside the hint at every GUI scale.

## Design

- `survival/rules/Bill`: pure, by item names, so the rules never reach a game class; a thin adapter counts the
  player's items.
- The dye table and the rounding stay as released: a change would give back by the new table, a sign paid in pink
  dye returning magenta.

## Tests

- Unit: every cost, the edit's difference both ways, the dye table and nearest dye; adding a short tube and taking
  it away again nets nothing; random runs of edits net the last design's bill less the first's.
- Played: the bill for a drawn sign in survival, with what is missing, and none in creative.
