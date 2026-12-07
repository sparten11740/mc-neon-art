# F05 The designer

Milestone: M1 · Status: todo · Depends on: F03

## Why

Drawing your own sign is the mod. The designer has to make a good-looking sign quick for anyone, and still let a
builder place every bend.

## What the player gets

A screen opened by using a Neon Sign in the air (or on a block, while it has no design yet), and by using a placed
sign while sneaking with both hands empty (the game skips a block's use while sneaking with anything in either hand):

- **The grid**: the design's blocks as a wall of squares, each split into the game's 16 pixels, the tubes drawn
  glowing on it as they will look. A size picker like a word processor's table picker: hover over a block grid up to
  8 across and 6 up and click to pick 1×1, 2×1, 2×2, 4×3 or any size up to 24 blocks. A placed sign's size is fixed
  (take it down to change it).
- **Draw**: click to lay a tube's points one by one; each point snaps to every fourth pixel, or to every pixel while
  Shift is held; a click on the first point closes the loop; right click or Enter finishes the tube; Escape drops the
  tube being drawn.
- **Edit**: click a tube to select it; drag its points; double-click a point to switch it between smooth and sharp;
  Delete removes the selected tube.
- **Look**: a palette of neon colors (warm white, cool white, red, orange, amber, yellow, lime, green, mint, ice blue,
  blue, violet, purple, pink, hot pink, UV) and any color by hex; thin, regular or bold; the backing on or off.
  Changing them changes the selected tube, and the next one drawn.
- **Undo and redo** of every change; **Clear**; **Done** saves the design into the held item or the placed sign;
  **Cancel** or Escape leaves it as it was.

## Acceptance criteria

- [ ] Opened from the held item and from a placed sign as above.
- [ ] The grid with its blocks and pixels, tubes previewed with their glow, at every GUI scale.
- [ ] Size picker; size fixed for a placed sign.
- [ ] Draw, close, finish, cancel a tube; select, drag points, toggle smooth, delete.
- [ ] Palette, hex color, thickness, backing.
- [ ] Undo and redo; clear.
- [ ] Done sends the design to the server, which handles it on the server thread and checks it: the codec's limits
  (the largest design fits a packet, F02); for the held item, still a Neon Sign in that hand; for a placed sign, the
  editing session the server opened when it handled the sneak-use (player, anchor, size), the player still within
  reach of the nearest cell, the sign still there and the same size, `player.mayBuild()` and `level.mayInteract`,
  and the chunk's design budget (F03). A design the same as the sign's is ignored, and a player's edits are at
  least 10 ticks apart. It then saves it, recomputing every cell's light. Anything else is ignored.
- [ ] Nothing the designer does reaches the server before Done.
- [ ] The preview is painted again only when the design changes, each tube within its own bounding box: `RasterTest`
  counts the pixels a repaint writes, held to the changed tubes' boxes, rather than timing it, which a busy build
  machine would make flaky; its texture is released when the screen closes.

## Design

- `designer/rules`: pure editor state (the design being drawn, the tube in progress, the selection, the tool, the
  look for the next tube) and history (undo, redo), and the hit tests (nearest point, nearest tube) in grid units.
- `designer/rules/Raster`: the preview painted into pixels in plain Java (each tube's distance field: a bright core,
  its color, a glow fading out), so every version shows the same picture; `designer/client/DesignerScreen` uploads it
  into a texture and draws it with the version's own blit. The texture code lives in the version trees: 1.21.1's
  `NativeImage.setPixelRGBA` takes ABGR, 1.21.11's `setPixel` ARGB, and its `DynamicTexture` takes a label.
- `net/DesignPackets`: `EditHeldSign(hand, design)` and `EditPlacedSign(design)` (for the session the server opened),
  client to server, registered on each loader.

## Tests

- Unit: `EditorTest` (each action and its undo), `HitTest`, `RasterTest` (a tube paints its pixels, the glow fades).
- GameTests: each packet's handler saves a valid design, and ignores one from too far, with no session open, for a
  sign gone, of another size, past the chunk's budget, unchanged, too soon after the last, or into another item.
- Played: drawing a closed smooth loop and an open zigzag, picking colors, undo, done, placing it.
