# F02 Design model

Milestone: M1 · Status: doing · Depends on: F00

## Why

A neon sign is a drawing: tubes bent along paths on a grid of blocks. Everything else (the item, the block, the
renderer, the designer, the lights) reads and writes that drawing, so it comes first, as plain code with no game in
it, tested on its own.

## What the player gets

Nothing to see: the shape every sign is saved in.

## Acceptance criteria

- [x] A design has a size in blocks across and up, from 1 by 1 to 8 across and 6 up, at most 24 blocks in all, so a
  1×1 badge, a 2×1 shop name, a 1×4 blade sign and a 6×4 billboard are all sizes.
- [x] A design holds tubes, at most 64, each a path of points on the design's grid, 16 points to a block (the game's
  pixels), from 2 to 128 points, at most 1,024 points in the design; open or closed into a loop.
- [x] Each point is smooth (the tube bends through it in a curve) or sharp (a corner). No two points in a row lie in
  the same place (a closed tube's last and first included), so every piece of a tube has a length; editors drop
  repeats first (`Tube.withoutRepeats`).
- [x] Each tube has its color (any 24-bit RGB), its thickness (thin, regular or bold) and its effect (steady until
  F09 adds more).
- [x] A design has a backing: none, the tubes alone on the wall, or a dark board behind the whole grid.
- [x] A design is saved and loaded by a codec, and sent over the network by a stream codec, each refusing what breaks
  the limits above (a size past them, a point off the grid, too many tubes or points), so a client or a save can
  never hand the game a design past them.
- [x] Sizes, colors, thicknesses, effects and backings are saved by name, never by place.
- [x] The largest design takes at most 12 KiB over the network (`DesignCodecs.MOST_BYTES`; 7,609 bytes when measured),
  which is its saved NBT written out: well within the 32,767 bytes a client may send in a packet.
- [x] The limits only ever loosen: both codecs refuse what breaks them, so a tighter limit would lose saved signs.
- [x] Changing a design's size keeps the tubes that still fit and drops the rest.

## Design

- `design/rules`: `Design` (size, tubes, backing), `Tube` (points, closed, color, thickness, effect), `Point` (x, y,
  sharp), `Thickness`, `Effect`, `Backing`, `Limits`, all immutable records with their checks in their constructors.
  Pure Java, which `BoundariesTest` holds to.
- Coordinates are in sixteenths of a block from the design's lower left corner as seen from the front, y up: a point
  lies from 0 to 16 × width across and 0 to 16 × height up.
- `design/DesignCodecs`: the persistent `Codec` (DataFixerUpper, a record per design and tube, the points packed in an
  int array) and the `StreamCodec` for packets, both refusing a design past the limits.

## Tests

- Unit: `DesignTest` (limits, repeats, resizing), `DesignCodecsTest` (a design round-trips through both codecs; a
  table of every limit broken, each refused by both; the largest design's bytes).
