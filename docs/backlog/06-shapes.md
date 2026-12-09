# F06 Shapes

Milestone: M1 · Status: done · Depends on: F05

## Why

Most signs are built from a few familiar shapes: a frame round the whole thing, a heart, an arrow, a star. Drawing a
good circle point by point is hard, so the designer brings them ready to place, each a tube of its own, to bend
further or mix with others.

## What the player gets

A Shapes panel in the designer. Pick a shape, then drag a box on the grid, or click to place it a block wide: the
shape fills the box as tubes in the current look, a tube's reach in from the grid's edges, which can then be edited
like any drawn tube. Shift keeps its proportions. Arrows, the chevron and the
speech bubble point the way the box was dragged; the straight line and corner bracket begin at the corner it began
at; the rest stand upright.

- **Frames**: rectangle, rounded rectangle, double rectangle, circle, oval, hexagon, diamond, octagon, a banner with
  notched ends, a speech bubble.
- **Symbols**: heart, star, arrow (straight, curved, U-turn), chevron, lightning bolt, crescent moon, sun, music note,
  cocktail glass, coffee cup, beer mug, pizza slice, eye, smiley, sparkle, cross, check, wave, zigzag, spiral, cloud,
  flame, diamond gem, crown, skull.
- **Lines**: straight line, arc (a half circle), corner bracket, underline swash.

## Acceptance criteria

- [x] Every shape above fills a dragged box in the current look, made of at most 8 tubes, each within the design's
  limits, and lands as one step to undo.
- [x] A shape shrunk to a single block stays recognizable (checked by eye: the panel's pictures are each shape at
  1×1).
- [x] The panel shows each shape as a small glowing picture, with its name on hover.

## Design

- `shapes/rules/Shape`: each shape written as text strokes on a small grid of its own, with its group and which way
  it follows the drag (`Facing`). `Shapes.filled` scales it into a box, snapped to pixels; a point in the far half
  is measured from the far edge, so symmetric shapes stay symmetric. `proportioned` is Shift's box, `around` a
  click's, both inside the inset `Box.heldIn` keeps; `centered` is a picture's.
- `Editor.holding`/`shaped` and `Gestures`: the shape tool's box drag, amended as it goes, so one undo takes it.
- `designer/rules/ShapePicker` lays out the panel over the grid (a group to a row start); `ShapeIcons` paints every
  shape at one block with F05's `Raster` into one picture, drawn from one `DesignerTexture`.

## Tests

- Unit: `ShapesTest` (every shape fills its box within the limits at the largest box and keeps every stroke at one
  block; frames closed; facing; symmetry; Shift's and the picture's boxes), `ShapePickerTest`, `ShapeIconsTest`,
  `ShapeNamesTest`, and the shape tool's cases in `EditorTest` and `GesturesTest`.
- Played on all 10 nodes: `shapes` (the panel over an 8×3 design, the hint naming the heart; every frame, the heart,
  star and arrow placed in their own swatches, the arrow leftward; one undo; two recolored in Edit; Done; hung).
