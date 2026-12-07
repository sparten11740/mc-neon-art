# F06 Shapes

Milestone: M1 · Status: todo · Depends on: F05

## Why

Most signs are built from a few familiar shapes: a frame round the whole thing, a heart, an arrow, a star. Drawing a
good circle point by point is hard, so the designer brings them ready to place, each a tube of its own, to bend
further or mix with others.

## What the player gets

A Shapes panel in the designer. Pick a shape, then drag a box on the grid: the shape fills the box as tubes in the
current look, which can then be edited like any drawn tube. Shift keeps its proportions.

- **Frames**: rectangle, rounded rectangle, double rectangle, circle, oval, hexagon, diamond, octagon, a banner with
  notched ends, a speech bubble.
- **Symbols**: heart, star, arrow (straight, curved, U-turn), chevron, lightning bolt, crescent moon, sun, music note,
  cocktail glass, coffee cup, beer mug, pizza slice, eye, smiley, sparkle, cross, check, wave, zigzag, spiral, cloud,
  flame, diamond gem, crown, skull.
- **Lines**: straight line, arc (a half circle), corner bracket, underline swash.

## Acceptance criteria

- [ ] Every shape above fills a dragged box in the current look, made of at most 8 tubes, each within the design's
  limits, and lands as one step to undo.
- [ ] A shape shrunk to a single block stays recognizable (checked by eye in the designer at 1×1).
- [ ] The panel shows each shape as a small glowing picture, with its name on hover.

## Design

- `shapes/rules/Shapes`: each shape a function from a box in grid units to tubes (points with smooth or sharp
  corners), from a few named key points on a unit square scaled to the box; snapped to the pixel grid.
- The panel's pictures are the same shapes rastered by F05's `Raster`.

## Tests

- Unit: `ShapesTest` (every shape fits its box, stays within the limits at the largest and smallest boxes, and its
  closed shapes are closed).
- Played: each frame and three symbols placed and recolored.
