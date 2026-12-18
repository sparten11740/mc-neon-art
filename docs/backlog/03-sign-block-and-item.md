# F03 Sign block and item

Milestone: M1 · Status: done · Depends on: F02

## Using a sign

Craft a **Blank Neon Sign** with a row of three glass panes above a copper ingot, redstone dust, and glowstone
dust, from left to right. Picking up any of the bottom three ingredients unlocks the recipe. In Creative, look
in the Redstone Blocks tab after the lamp.

The item stores its design in the `neonart:design` component, which also works with `/give`. The tooltip shows
the size of a designed sign. Identical signs stack to 16 and cannot go in bundles or shulker boxes. **Done**
applies the design to one sign in the stack. See [F20](20-paying-for-signs.md) for payments and refunds.

## Placement and removal

- For a flat wall sign, aim at the center of the intended area. With an even width or height, the clicked block
  is the left or lower one of the central pair. Each cell needs a solid wall behind it and space in front
  (air, a replaceable block, or water). The player must have permission to build across the entire area.
- Signs have solid collision, can hold water, and resist pistons. [F15](15-mounts.md) covers other mounting
  options, collision, and placement previews.
- Each cell containing a lit tube emits light level 10.
- Breaking any cell in Survival drops one sign with its design intact. Losing support, explosions, and replacing
  a cell with air also remove the whole sign. Creative mode drops nothing. Breaking any part of the sign requires
  permission at its anchor.
- Pick Block in Creative copies the design from any cell, even without the modifier key.

## Acceptance criteria

- [x] The item, the block, its block entity and the `neonart:design` data component registered on both loaders, the
  component through `DesignCodecs` (so neither a save, a `/give` nor a creative client's item gets a design past the
  limits); the blank item in the creative tab, a designed one told apart by its tooltip; the recipe and the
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
- [x] Played in a dev client through Blockpilot: hung by a survival player, refused with a reason, taken down with one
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
  the sign), `TemplatesTest`.
- GameTests (`SignGameTests`): hanging and refusals, every way down (players, the wall, explosions, commands, water),
  pistons and flowing water, structures and orphan cells, light, picking and ctrl-picking, the item's codec, the
  recipe's unlock and the tooltip.
- Played (`tools/playtest.mjs`, the `sign-` checks): hanging, a sculk sensor hearing it, refusals, taking down,
  picking, the creative tab and crafting, screenshotted.
