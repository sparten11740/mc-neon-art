# F19 Survival costs: the bill

Milestone: M3 · Status: done · Depends on: F18, F09

## Why

F18 picked what a sign costs. The bill works it out the same way on the client, to show it while the player draws,
and on the server, which charges it (F20).

## What the player gets

A row along the designer's top, in survival, in the title's place: what the sign costs, item by item, red where the
player lacks some; for an edit of a sign, what the edit adds and, in green, what it gives back. Nothing in creative,
or where the game rule makes signs free (F20).

## Acceptance criteria

- [x] The bill of a design: a copper ingot for each block past the first, a glass pane for each block of tube (all
  its tubes together, rounded up), one of each dye its colors are nearest, a black concrete for each block its board
  covers, a redstone dust for each tube that is not steady.
- [x] A color's dye: the nearest of the game's 16 dyes, by a fixed table for the palette's swatches, the first
  palette's too as released, and by nearest color for any other a saved design keeps.
- [x] The bill of an edit: the design's whole bill after less its whole bill before, item by item, never a bill of
  the parts changed, whose rounding would mint glass. What is more is paid (a larger size, more tube, a new dye, the
  board turned on, a tube given an effect); what is less is given back. So any run of edits nets the last design's
  bill less the first's.
- [x] Shown in the designer with what the player lacks: the items' icons and counts in the title's place, a count
  of the rest where they don't all fit, so it fits at every GUI scale; the item under the mouse explained in the hint.

## Design

- `survival/rules/Bill`: pure, by item names, so the rules never reach a game class; a thin adapter counts the
  player's items.
- `designer/client/BillRow`: the designer's bill row, billing an edit against the design the sign carried.
- The dye table, the rounding and a tube's measure (its path at 0.25 px) stay as released: a change would give back
  by the new ones, a sign paid in pink dye returning magenta, a heart paid 3 panes returning 2. BillTest pins the
  templates' lengths, to a hundredth of a pixel, and their glass.

## Tests

- Unit: every cost, the edit's difference both ways, the dye table and nearest dye; adding a short tube and taking
  it away again nets nothing; random runs of edits net the last design's bill less the first's.
- Played: the bill for a drawn sign in survival, with what is missing, and none in creative; a hung board sign's
  concrete given back; a crowded bill clear of the buttons at GUI scales 1 to 4.
