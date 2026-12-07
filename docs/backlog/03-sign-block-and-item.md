# F03 Sign block and item

Milestone: M1 · Status: todo · Depends on: F02

## Why

A design needs something to carry it and somewhere to hang: an item in the hand and a sign on the wall, sized by its
grid.

## What the player gets

- A **Neon Sign** item, crafted from three glass panes over a copper ingot, redstone dust and glowstone dust, in Neon
  Art's own creative tab. It carries its design; one without a design is blank.
- Used on a wall, a sign with a design hangs there, covering as many blocks as its grid, centered on the block clicked
  (to its lower left where the grid has no middle). It needs room: every block it covers must be free (air or
  replaceable) and the wall behind each must be solid. Otherwise nothing is placed and the hotbar says why.
- The sign is thin, lets players and mobs through, and is outlined block by block when looked at. Breaking any of
  its blocks takes the whole sign down and drops one Neon Sign carrying its design, never more. The same happens
  when a wall block behind it goes.
- Its blocks give off game light where tubes run through them, so mobs don't spawn under a lit sign.
- Picking a placed sign in creative gives a Neon Sign with its design.

## Acceptance criteria

- [ ] The item, the block, its block entity and the design's data component registered on both loaders; the item in
  the creative tab; the recipe; English names.
- [ ] Placement as above, refused with a reason where there is no room or no wall, never half placed.
- [ ] The design kept in the block entity of the sign's lower left block, saved with the world and sent to clients
  when they load it and whenever it changes.
- [ ] Breaking any block, or the wall behind, drops exactly one item with the design, in survival only; creative
  breaks drop nothing.
- [ ] Game light from each block with tubes in it.
- [ ] Pick block gives the item with its design.

## Design

- `sign/SignBlock`: one block for every cell of a sign, its state holding the wall it hangs on (`FACING`), its place
  in the sign (`COL` 0–7, `ROW` 0–5) and whether tubes run through it (`LIT`). The cell at 0,0 holds
  `sign/SignBlockEntity`, which holds the design; every other cell finds it by its place.
- `sign/rules/SignCells`: pure: the cells a design of a size covers when placed on a face at a clicked cell, which
  cells are lit by the design's tubes, and the anchor from a cell's place.
- `sign/SignItem`: placing, the design as the `neonart:design` data component.
- The platform gains registering blocks, items, block entities, data components and a creative tab.

## Tests

- Unit: `SignCellsTest` (cells for every size and facing, centering, lit cells).
- GameTests: a 2×2 sign placed on a wall fills four cells and keeps its design; refused without room or wall;
  breaking any cell or the wall drops one item with the design; the design survives a save and load (block entity
  NBT round trip); lit cells give light.
- Played: placing a 3×2 sign, breaking it, placing it again.
