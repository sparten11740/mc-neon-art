# F03 Sign block and item

Milestone: M1 · Status: todo · Depends on: F02

## Why

A design needs something to carry it and somewhere to hang: an item in the hand and a sign on the wall, sized by its
grid.

## What the player gets

- A **Neon Sign** item, crafted from three glass panes over a copper ingot, redstone dust and glowstone dust, in Neon
  Art's own creative tab. It carries its design; one without a design is blank. Signs with the same design stack to
  16. The tab also holds three example designs (a heart, an arrow, a framed star), so a sign can be hung before the
  designer exists, and `/give` takes a design written out as the `neonart:design` component.
- Used on a wall, a sign with a design hangs there, covering as many blocks as its grid, centered on the block clicked
  (the clicked block the lower left of the middle where the grid has no middle cell). Every block it covers must be
  free (air, replaceable or water), have a solid wall behind it, lie within the world's height and border, and be one
  the player may build at (spawn protection, adventure mode, claims). Otherwise nothing is placed and the hotbar says
  why.
- The sign is thin, lets players and mobs through, is outlined block by block when looked at, holds water like a wall
  sign (so flowing water neither washes it away nor flows through it), and pistons neither push nor break it.
- Taking any of its blocks away takes the whole sign down and drops one Neon Sign carrying its design: broken by a
  player in survival, blown up, or with the wall behind any block gone. Broken in creative, it drops nothing.
- Its blocks with tubes in them give off light level 10, so mobs don't spawn under a lit sign.
- Picking a placed sign in creative gives a Neon Sign with its design.

## Acceptance criteria

- [ ] The item, the block, its block entity and the `neonart:design` data component registered on both loaders, the
  component through `DesignCodecs` (so neither a save, a `/give` nor a creative client's item gets a design past the
  limits); the item in the creative tab with the example designs; the recipe; English names.
- [ ] Placement as above, every covered block checked for room, wall, height, border and the player's permission
  (`level.mayInteract`, `player.mayUseItemAt`), refused with a reason, never half placed.
- [ ] A chunk holds at most 256 KiB of designs (`DesignCodecs.bytes`, the largest design 12 KiB at most): a sign whose
  design would pass that in its anchor's chunk is refused with a reason, so no chunk's data grows past what a client
  takes.
- [ ] The design kept in the block entity of the sign's lower left block (its anchor), saved with the world and sent
  to clients when they load it and whenever it changes.
- [ ] One way down: whenever a block beside a cell changes, the cell checks that its anchor still holds a design
  covering it, that each neighbor the design puts in the sign still is that cell, and that its wall still stands;
  failing any, it goes (`updateShape` to air or water), so its neighbors go in turn. Only the anchor drops anything,
  through its loot table (the design copied from its block entity, written in the spelling up to 26.2 and 26.3's).
  Broken by a player in creative, the anchor goes first, without its drop.
- [ ] Light level 10 from each cell with tubes in it, set from the design when placed and whenever it changes.
- [ ] Pick block gives the item with the anchor's design from any cell (1.21.1 asks the client's block, 1.21.4 and
  later the server's, with `includeData`).

## Design

- `sign/SignBlock` (all versions) and each version tree's `NeonSignBlock` (the overrides whose signatures differ): one
  block for every cell of a sign, its state holding the way it faces (`FACING`), its place in the sign (`COL` 0–7,
  `ROW` 0–5), whether tubes run through it (`LIT`) and whether it holds water (`WATERLOGGED`): 768 states. The cell
  at 0,0 holds `sign/SignBlockEntity`, which holds the design; every other cell finds it by its place.
- `sign/rules/SignCells`: pure: the cells a design of a size covers, placed at a clicked cell, which cells its tubes
  run through, and which neighbors of a cell are in the sign.
- `sign/SignItem`: placing, the design as the `neonart:design` data component.
- The platform gains registering data components (Glowline's `register`), blocks, items, block entities and a
  creative tab.
- A mirrored structure's signs are not supported (a cell's `COL` would need the width to mirror); rotating is.

## Tests

- Unit: `SignCellsTest` (cells for every size, centering, lit cells, neighbors in the sign).
- GameTests: a 2×2 sign placed on a wall fills four cells and keeps its design; refused without room, without a wall,
  past the chunk's budget; taken down with exactly one item carrying the design by a survival player breaking the
  anchor and another cell, by the wall behind a cell going, by an explosion, by `/setblock` on a cell; none in
  creative; untouched by a piston and by flowing water; an orphan cell (no anchor) goes without a drop when updated;
  the design survives the block entity's save and load; lit cells give light 10, unlit none.
- Played: placing a 3×2 example sign, breaking it, placing it again; pick block.
