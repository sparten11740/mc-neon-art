# F19 Survival costs: the bill

Milestone: M3 · Status: todo · Depends on: F18, F09

## Why

F18 picked what a sign costs. The bill works it out the same way on the client, to show it while the player draws,
and on the server, which charges it (F20).

## What the player gets

A line in the designer, in survival, listing what the sign costs and what the player lacks; for an edit of a placed
sign, what the edit adds and what it gives back. Nothing in creative, or where the game rule makes signs free.

## Acceptance criteria

- [ ] The bill of a design: a copper ingot for each block past the first, a glass pane for each block of tube (all
  its tubes together, rounded up), a dye for each color used, a black concrete for each block its board covers, a
  redstone dust for each tube that is not steady.
- [ ] A color's dye: the nearest of the game's 16 dyes, by a fixed table for the palette's swatches and by nearest
  color for any other hex.
- [ ] The bill of an edit: what it adds (a larger size, more tube, a new color, the board turned on, a tube given an
  effect) to pay, and what it takes away to give back, item by item, never more of an item than the sign was paid
  for (F20 keeps that).
- [ ] Shown in the designer with what the player lacks, short enough to fit beside the hint at every GUI scale.

## Design

- `survival/rules/Bill`: pure, by item names, so the rules never reach a game class; a thin adapter counts the
  player's items.

## Tests

- Unit: every cost, the edit's difference both ways, the give-back held to what was paid, the dye table and nearest
  dye.
- Played: the bill for a drawn sign in survival, with what is missing, and none in creative.
