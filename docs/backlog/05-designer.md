# F05 The designer

Milestone: M1 · Status: done · Depends on: F03

## Why

Drawing your own sign is the mod. The designer has to make a good-looking sign quick for anyone, and still let a
builder place every bend.

## What the player gets

A screen opened by using a Neon Sign in the air (or on a block, while it has no design yet); the same screen edits a
placed sign in F17:

- **The grid**: the design's blocks as a wall of squares, each split into the game's 16 pixels, the tubes drawn
  glowing on it as they will look. A size picker like a word processor's table picker: hover over a block grid up to
  8 across and 6 up and click to pick 1×1, 2×1, 2×2, 4×3 or any size up to 24 blocks; a smaller size says, before
  and after the pick, how many tubes it drops, and Undo brings them back.
- **Draw**: click to lay a tube's points one by one; each point snaps to every fourth pixel, or to every pixel while
  Shift is held; the tube shows reaching the mouse before each click; a click on the first point closes the loop;
  right click or Enter finishes the tube; Escape drops the tube being drawn.
- **Edit**: click a tube to select it, the one a click would select marked under the mouse; drag its points, Escape
  taking a drag back; double-click a point to switch it between smooth and sharp; Delete removes the selected tube.
- **Look**: fifteen strong neon colors and no other (warm white, neon red, orange, amber, lemon, lime, green,
  turquoise, cyan, argon blue, blacklight, purple, magenta, pink, rose; asked by Jan and ruled by the Identity session
  on 2026-12-09), three to a row; a design saved in another color keeps it, the hint saying so while its tube is
  selected; thin, regular or bold; the backing on or off.
  Changing them changes the next tube drawn and, with Edit, the selected tube too; with Draw the tube just finished
  keeps its look, as a pen's next stroke does.
- **Undo and redo** of every change; **Clear**; **Done** saves the design into the held item; **Cancel** leaves it
  as it was, and so does Escape, but where anything changed only when pressed again within 3 seconds, the hint
  asking meanwhile (picked with Jan on 2026-12-08). Escape in the line's field leaves the field, a half-typed line
  dropped.

## Acceptance criteria

- [x] Opened from the held item as above.
- [x] The grid with its blocks and pixels, tubes previewed with their glow, at every GUI scale.
- [x] Size picker.
- [x] Draw, close, finish, cancel a tube; select, drag points, toggle smooth, delete.
- [x] Palette, thickness, backing.
- [x] Undo and redo; clear.
- [x] Done sends the design to the server, which handles it on the server thread and checks it: the codec's limits
  (the largest design fits a packet, F02), still a Neon Sign in that hand, a design not the same as the item's, and a
  player's edits at least 10 ticks apart. It then saves it into the item. Anything else is ignored.
- [x] Nothing the designer does reaches the server before Done.
- [x] The preview is painted again only when the design changes, each tube within its own bounding box: `RasterTest`
  counts the pixels a repaint writes, held to the changed tubes' boxes, rather than timing it, which a busy build
  machine would make flaky; its texture is released when the screen closes.

## Design

- `designer/rules`: pure editor state (the design being drawn, the tube in progress, the selection, the tool, the
  look for the next tube) and history (undo, redo), and the hit tests (nearest point, nearest tube) in grid units.
- `designer/rules/Raster`: the preview painted into pixels in plain Java (each tube's distance field: a bright core,
  its color, a glow fading out), so every version shows the same picture; `designer/client/DesignerScreen` uploads it
  into a texture and draws it with the version's own blit. The texture code lives in the version trees: 1.21.1's
  `NativeImage.setPixelRGBA` takes ABGR, 1.21.11's `setPixel` ARGB, and its `DynamicTexture` takes a label.
- `net/DesignPackets`: `EditHeldSign(hand, design)`, client to server, registered on each loader through the
  platform; its checks a pure rule.

## Tests

- Unit: `EditorTest` (each action and its undo), `HistoryTest`, `HitsTest`, `PaletteTest`, `RasterTest` (a tube
  paints its pixels, the glow fades, a repaint held to the changed tubes' boxes); the packet's check rule.
- GameTests: the handler saves a valid design, and ignores one unchanged, too soon after the last, or into another
  item.
- Played on all 10 nodes: `designer` (a loop and a zigzag drawn in two colors, undo, redo, Done, the sign hung;
  under `/tick freeze`, two edits of a held sign `Edits.APART` server ticks apart both saved) and `designer-edit`
  (the size picker, Escape, dragging and bending a point, bold, a swatch, the board, a tube carried and recolored,
  delete, clear, undo by its shortcut; nothing saved before Done; Cancel and Escape keep the sign, Escape asking
  first after a change and leaving the line's field; the grid, hint and title fit at GUI scales 1 to 4, every hint
  clear of the buttons, its texture let go).
