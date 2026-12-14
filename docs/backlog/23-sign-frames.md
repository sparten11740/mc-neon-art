# F23 Sign frames

Milestone: after v1 · Status: done · Depends on: F06

## Why

Most neon signs have a frame running round their edge. The Frames shapes can be dragged to the sign's full size, but
stretching a shape stretches its details too. A wave gets longer on the long sides than on the short ones, a corner
rounds more on a wide sign than a narrow one, and the inset from the edge changes with the size. A frame should follow
the sign's rectangle instead, and keep its pattern the same size on every side.

## What the player gets

- **A Frame button** in the designer. It lays a frame round the whole sign, a set inset from its edge, in the next
  tube's look, as one change.
- **Styles**, each with its own icon: straight, rounded corners, double, wavy, zigzag, scalloped, dashed (short tubes
  with gaps, as a bender blocks out glass) and deco (stepped corners).
- **A pattern that fits each side**: a whole number of waves, zigzags or scallops on every side, the corners matching,
  and the pattern's size the same on every side.
- **Resizing the sign** lays the frame again for the new size, as one change Undo takes back.
- The Frames shapes stay, for a box round part of a sign.

## Landed

Eight styles (14 Dec 2026), each one closed tube but dashed, whose dashes and corners are tubes of their own: 2 px in
from the edge, a zigzag's and a scallop's crest every 8 px on every side, a wave's every block. A zigzag turns a corner
square and a scallop and a wave sweep round it, as crests meeting there hooked. A wave runs a block long, 4 px deep in
every glass, so it doesn't read as a zigzag from across a street; the 4 × 2 Open takes none, its troughs meeting the
letters. Round a single block the patterned styles (wavy, zigzag, scalloped, deco) are refused as too small, the menu
saying so. A frame is found again by its points, so nothing marks it in a saved design, and one edited by hand becomes
ordinary tubes, which the hint says once. A resize lays it again, or leaves it off where it has no room, which the size
picker says before and after. The menu stands in two columns on a low stage. The bill lists what the player lacks first,
as the frame button takes one item's room from it.

A sign's mesh budget grants a frame 7 tube quads and 21 glow cells per edge pixel, so every template that takes a
frame keeps its finest drawing and a glow a pixel apart. Without it, a crowded 2 × 2 drew a wave along its points
alone, as a zigzag.

Left for later, from the designers' review: Left and Right moving between the menu's columns; timing the menu's
opening on a 64-tube design, which asks every style's fit; deco's step size; rounded corners at 1 × 1; an icon for no
frame other than a ring struck through.

## Acceptance criteria

- [x] Every style fits every sign size from 1 × 1 to the largest: a whole number of repeats on each side, the
  corners closed or meeting, every tube within the limits. At 1 × 1 only the plain styles are offered.
- [x] Inset and pattern size the same on every side and every size, checked in unit tests.
- [x] The frame keeps clear of the sign's content: where it would press into a tube, it is refused, with the hint
  saying why.
- [x] Played: every style on a 4 × 1, a 4 × 2 and the largest sign, and the plain ones on a 1 × 1, hung lit, with
  screenshots.

## Design

A frame generator in the shapes rules takes a rectangle, an inset and a style, and returns tubes. It measures each side,
rounds the repeat count to fit, and adjusts the repeat length to match. The designer only calls it, as it calls the
shapes.
