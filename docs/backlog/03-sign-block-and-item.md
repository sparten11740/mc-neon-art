# F03 Sign block and item

Milestone: M1 · Status: doing · Depends on: F02

## Why

A design needs something to carry it and somewhere to hang: an item in the hand and a sign on the wall, sized by its
grid.

## What the player gets

- A **Neon Sign** item, crafted from three glass panes over a copper ingot, redstone dust and glowstone dust (in the
  recipe book once a player holds copper, redstone or glowstone), in Neon Art's own creative tab. It carries its
  design; one without a design is blank, and the tooltip says which ("Blank", or the grid's size, "3 × 2 blocks").
  Signs with the same design stack to 16 and stay out of shulker boxes and bundles. The tab also holds three example
  designs (a heart, an arrow, a framed star), so a sign can be hung before the designer exists, and `/give` takes a
  design written out as the `neonart:design` component.
- Used on a wall, a sign with a design hangs there, covering as many blocks as its grid, centered on the block clicked
  (the clicked block the lower left of the middle where the grid has no middle cell), running to the player's right
  and up. Every block it covers must be free (air, replaceable or water), have a solid wall behind it, lie within the
  world's height and border, and be one the player may build at (spawn protection, adventure mode; claims on
  NeoForge, see F16 for Fabric). Otherwise nothing is placed and the hotbar says why.
- The sign is thin, lets players and mobs through, is outlined block by block when looked at, holds water like a wall
  sign (so flowing water neither washes it away nor flows through it), and pistons neither push nor break it.
- Taking any of its blocks away takes the whole sign down and drops one Neon Sign carrying its design: broken by a
  player in survival, blown up, set to air by `/setblock`, or with the wall behind any block gone. Broken in creative,
  it drops nothing. A sign belongs to its anchor's block: it may be broken from any cell where its anchor may be.
- Its blocks with tubes in them give off light level 10, so mobs don't spawn under a lit sign.
- Picking a placed sign in creative, with or without its data, gives a Neon Sign with its design, like any other.

## Acceptance criteria

- [x] The item, the block, its block entity and the `neonart:design` data component registered on both loaders, the
  component through `DesignCodecs` (so neither a save, a `/give` nor a creative client's item gets a design past the
  limits); the item in the creative tab with the example designs, told apart by their tooltips; the recipe and the
  advancement unlocking it; English names.
- [x] Placement as above, every covered block checked for room, wall, height, border and the player's permission
  (`level.mayInteract`, `player.mayUseItemAt`), refused with a reason, never half placed; a sign hung tells
  advancements (`placed_block`) and sculk sensors (`block_place`) once, at its anchor.
- [x] A chunk holds at most 256 KiB of designs (`DesignCodecs.bytes`, the largest design 12 KiB at most): a sign whose
  design would pass that in its anchor's chunk is refused with a reason, so no chunk's data grows past what a client
  takes.
- [x] The design kept in the block entity of the sign's lower left block (its anchor), saved with the world and sent
  to clients when they load it and whenever it changes; given to items as the component alone, never again in the
  block entity data a ctrl-pick copies.
- [x] One way down, each cell checking only what it can see: its state says whether its right and upper neighbors
  are in the sign, and its place whether its left and lower ones are. Whenever a block beside a cell changes, the cell
  checks that its wall still stands and that each neighbor its state puts in the sign is still that cell (facing,
  column and row); failing either, it goes (`updateShape` to air, the block's water left by `destroyBlock`), so its
  neighbors go in turn. A sign stands however its cells arrive (a structure places its anchor last) or across an
  unloaded chunk. Only the anchor drops anything, through its loot table (the design copied from its block entity,
  written in the spelling up to 26.2 and 26.3's). Broken by a player in creative, the anchor goes first, without its
  drop.
- [x] Breaking a cell other than the anchor asks the player's permission at the anchor (`mayInteract`, the loader's
  break check, heard after every other listener).
- [x] Light level 10 from each cell with tubes in it, set from the design when placed.
- [x] Pick block gives the item with the anchor's design from any cell (1.21.1 asks the client's block, 1.21.4 and
  later the server's, with `includeData`).
- [ ] Played in a dev client through Blockpilot: hung by a survival player, refused with a reason, taken down with one
  drop, picked, listed in the tab with tooltips, crafted from the recipe book; screenshots kept.

## Design

- `sign/SignBlock` (all versions) and each version tree's `NeonSignBlock` (the overrides whose signatures differ): one
  block for every cell of a sign, its state holding the way it faces (`FACING`), its place in the sign (`COL` 0–7,
  `ROW` 0–5), whether its right and upper neighbors are in the sign (`RIGHT`, `UP`), whether tubes run through it
  (`LIT`) and whether it holds water (`WATERLOGGED`): 3,072 states. The cell at 0,0 holds `sign/SignBlockEntity`,
  which holds the design; every other cell finds it by its place.
- `sign/rules/SignCells`: pure: the cells a design of a size covers, the one on the clicked block, which cells its
  tubes run through (each straight piece clipped against each cell's square, grown by a pixel), and which neighbors of
  a cell are in the sign.
- `sign/SignItem` and each tree's `NeonSignItem` (its tooltip): placing through `sign/SignPlacing` (the checks, the
  chunk's sum, hanging every cell anchor first), the design as the `neonart:design` data component.
- The platform gains registering data components (Glowline's `register`), blocks, items, block entities and a
  creative tab, and asking and hearing the loader's break check.
- A mirrored structure's signs are not supported (a cell's `COL` would need the width to mirror): they go, without a
  drop. Rotating is supported.
- A cell left without its anchor (a structure or a tool that copied part of a sign) goes without a drop when next
  updated; F08's light leaves it dark as well.

## Tests

- Unit: `SignCellsTest` (cells for every size, the clicked cell, lit cells and their reach, a long zigzag, neighbors in
  the sign), `ExampleDesignsTest`.
- GameTests (26 with the harness's): a 2×2 sign hangs whole, used up in survival and kept in creative; refused without
  room, without a wall, on a floor, past the chunk's budget; lit cells give light 10, unlit none; taken down with
  exactly one item carrying the design by a survival player breaking the anchor or another cell, by the wall going, by
  an explosion, by `/setblock` on a cell, and with a waterlogged anchor (its water left); none in creative; untouched
  by a piston and by flowing water; an orphan cell goes without a drop; a sign saved as a structure and placed from it
  turned a quarter stands with its design; relighting leaves every cell; picking any cell, and ctrl-picking the
  anchor, give the design once; the item's design round-trips the game's item codec and one past the limits does not
  load; an advancement unlocks the recipe; the tooltip says the size or blank.
- Played (`tools/playtest.mjs`): hanging, refusals, taking down, picking, the creative tab and crafting, screenshotted.
