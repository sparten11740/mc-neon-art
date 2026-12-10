# F23 Sign frames

Milestone: after v1 · Status: todo · Depends on: F06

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

## Acceptance criteria

- [ ] Every style fits every sign size from 1 × 1 to the largest: a whole number of repeats on each side, the
  corners closed or meeting, every tube within the limits. A frame too long for one tube is split at its corners.
- [ ] Inset and pattern size the same on every side and every size, checked in unit tests.
- [ ] The frame keeps clear of the sign's content: where it would press into a tube, it is refused, with the hint
  saying why.
- [ ] Played: every style on a 1 × 1, a 4 × 2 and the largest sign, hung lit, with screenshots.

## Design

A frame generator in the shapes rules takes a rectangle, an inset and a style, and returns tubes. It measures each side,
rounds the repeat count to fit, and adjusts the repeat length to match. The designer only calls it, as it calls the
shapes.
