# F04 Tubes in the world

Milestone: M1 · Status: done · Depends on: F03

## Why

The tubes are the sign. They have to look like lit glass, bright at any time of day, from any side, and soft where
their glow falls on the wall, with or without Luminel.

## What the player gets

A placed sign's tubes, standing a little off the wall: a bright core, the tube's color around it, round from any side
it is seen from, at full brightness at midnight and at noon; a soft glow of their color on the wall right round them;
the dark board behind them where the design has one.

## Acceptance criteria

- [x] Each tube drawn along its path, curved through smooth points and cornered at sharp ones, closed loops closed,
  in its color and thickness, at full brightness; a stroke that turns straight back on itself pinches rather than
  twists.
- [x] The tube looks round: glass of three faces over the half of it off the wall (1.5 px out), a core of two inside
  it, so it neither vanishes nor turns into a flat stripe when seen along the wall.
- [x] A glow of the tube's color on the wall round it, from under its axis: a tight bright halo inside a wide soft one,
  fading out over 9 px. Its light is summed over the whole tube (`GlowField`) on a grid of points a pixel apart, so it
  fades evenly round ends and corners and adds up inside bends and loops with no seam, as real neon's light does.
- [x] The backing drawn where the design has one.
- [x] The whole sign drawn while any part of it is on screen, though its anchor is off screen
  (`shouldRenderOffScreen`, NeoForge's `getRenderBoundingBox` over every cell); seen while that box lies within the
  game's render distance across the ground, as a beacon's beam is, and as far as a light renderer's light, not just
  within the game's default 64 blocks of its anchor (`shouldRender`, `SignReach`).
- [x] The mesh built once per design as a cached list of quads (not a GPU buffer, which differs between 1.21.1, 1.21.5
  and 26.x), off the render thread, and reused every frame; at most 16,384 quads for the largest design's tubes, and
  a glow cell for each pixel of it and the 10 round it, checked in `TubeMeshTest`.
- [x] The board and cores solid (`entityCutout`); the glow, then the glass, see-through without writing depth
  (`entityTranslucentEmissive`), so they need no sorting among themselves. Additive blending was dropped: the
  game's additive pipelines are additive on 1.21.1 only, or write depth on 26.3. The glow's pictures are drawn with
  the game's eyes shader, blended alike: the emissive one drops texels less than a tenth opaque, cutting off where a
  picture's glow fades out.

## Design

- `tube/rules/TubePath`: pure: a tube's points sampled into a polyline in blocks (centripetal Catmull-Rom through
  smooth points, straight at sharp ones), and `TubeMesh`: the quads of each sampled piece (core, glass, halo) in the
  sign's own space, as plain corners and colors.
- `sign/client/NeonSignRenderer`, one per version tree (1.21.1, and render states from 1.21.11): draws the mesh from
  the anchor's block entity, turned to the wall it hangs on by `SignDrawing`; `SignMeshes` keeps each sign's mesh.
- The halo is drawn over Luminel's light once F08 casts it (`drawAfterLights`); until then, and wherever Luminel draws
  nothing, it is drawn in the frame's translucent pass.
- Before 26.1 the halo over the light is drawn after the frame's entities, blended over the glass, which writes no
  depth, so it washed the glass's pale rims red and letters read flat (Jan, 13 Dec 2026). There a sign whose halo is
  drawn over the light has its glass drawn again writing its depth alone, just before its halo, once the light is
  laid and every block entity drawn (`GlassDepth`: on 1.21.11 the water mask's render type), cutting the halo away
  behind it; from 26.1 the halo goes before the glass. Known limits, accepted, there: translucent blocks, particles
  and an enchanted item's shimmer just behind a tube's glass are hidden, as behind the game's translucent entities,
  and on NeoForge the outline of the block looked at; a sign whose own halo is not drawn over the light writes no
  depth, so another's halo behind it may wash its glass.
- Known limit, accepted: from 1.21.11 the glow pictures of all signs are drawn before the glass of all
  signs (render orders, a render type per picture's texture). So where a nearer sign's glow reaches past its board over
  open air in front of a farther sign, the farther sign's glass is drawn over that fringe. A sign's
  own glass over its own glow is what every player sees. Sorting a picture that covers its whole sign against that
  glass by its middle would turn the order with the view. The `glow-staggered` play shows the case; the reference is
  the glow drawn as cells on 26.3, in one batch with the glass sorted by distance. If the shots show the fringe losing
  glow, draw such a pair's nearer sign after the farther.
- An open sign's glass, free of a wall with no board, is drawn in the plain translucent render type, which writes
  depth: in the emissive one clouds, water and stained glass behind it, drawn later, showed over its rims (Jan, 23 Dec
  2026). The `open-glass` play holds it. Known limits, accepted: with Improved Transparency on, from 26.3, the rims
  still darken visibly before stained glass, by less than before; an acrylic panel, its edge and its glow write no
  depth, so clouds, water and stained glass behind show over them; and before 1.21.11 a chest, a bed or another sign
  behind the rims, drawn later, is hidden.
- Known limits, accepted: from 1.21.11 the eyes pipeline culls back faces, so a wall sign hung on glass and seen from
  behind, its board unseen too, shows no glow, save where it is drawn as cells (26.4; 26.3 with Improved Transparency).
  On 1.21.1 the eyes shader fades by fog at the distance along the ground, the emissive one by the straight distance,
  so near the render distance's fog a sign's pictures fade a little apart from its tubes. A chasing or writing tube's
  glow is drawn from pictures of its steps, 48 MB of them at most, about 15 to 40 different animated tubes spanning a
  sign of the largest size: past that a chase's glow stands still and a write-on's shows once written, until others go
  undrawn for 10 seconds.

## Open

- The inside of a sharp bend has a small gap: a dark notch up close, as at the foot of the N of Open. Darkest from
  1.21.11 to 26.3 without Luminel. Older than F32, whose pictures showed it (2026-12-31).

## Tests

- Unit: `TubePathTest` (straight, cornered, smooth, closed paths sample through their points; sampling stays within
  its tolerance), `TubeMeshTest` (quad counts and that every corner lies in the sign's box).
- Played: `sign-drawn`, a framed star at midnight and noon, from the front and along the wall, screenshotted with
  Blockpilot on each node; its tube through its glass, its glow and its bare board measured at both times.
