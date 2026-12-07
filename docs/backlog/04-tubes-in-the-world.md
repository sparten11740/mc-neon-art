# F04 Tubes in the world

Milestone: M1 · Status: todo · Depends on: F03

## Why

The tubes are the sign. They have to look like lit glass, bright at any time of day, from any side, and soft where
their glow falls on the wall, with or without Luminel.

## What the player gets

A placed sign's tubes, standing a little off the wall: a bright core, the tube's color around it, round from any side
it is seen from, at full brightness at midnight and at noon; a soft glow of their color on the wall right round them;
the dark board behind them where the design has one.

## Acceptance criteria

- [ ] Each tube drawn along its path, curved through smooth points and cornered at sharp ones, closed loops closed,
  in its color and thickness, at full brightness.
- [ ] The tube looks round: at least three faces around its axis (or a strip turned to the camera), so it neither
  vanishes nor turns into a flat stripe when seen along the wall.
- [ ] A glow of the tube's color on the wall round it, fading out within a few pixels.
- [ ] The backing drawn where the design has one.
- [ ] The whole sign drawn while any part of it is on screen, though its anchor is off screen, as Glowline's
  `LedPanelRenderer` does in each tree (`shouldRenderOffScreen`, NeoForge's `getRenderBoundingBox`,
  `getViewDistance`, `shouldRender`).
- [ ] The mesh built once per design as a cached list of quads (not a GPU buffer, which differs between 1.21.1, 1.21.5
  and 26.x) and reused every frame; at most 16,384 quads for the largest design, checked in `TubeMeshTest`.
- [ ] The glow and glass drawn with additive blending, so overlapping layers need no sorting.

## Design

- `tube/rules/TubePath`: pure: a tube's points sampled into a polyline in blocks (centripetal Catmull-Rom through
  smooth points, straight at sharp ones), and `TubeMesh`: the quads of each sampled piece (core, glass, halo) in the
  sign's own space, as plain corners and colors.
- `sign/client/SignRenderer`: draws the mesh from the anchor's block entity, turned to the wall it hangs on, through a
  version's way of writing vertices (Glowline's `VertexSink`, with each version tree's drawing).
- The halo is drawn over Luminel's light once F08 casts it (`drawAfterLights`); until then, and wherever Luminel draws
  nothing, it is drawn in the frame's translucent pass.

## Tests

- Unit: `TubePathTest` (straight, cornered, smooth, closed paths sample through their points; sampling stays within
  its tolerance), `TubeMeshTest` (quad counts and that every corner lies in the sign's box).
- Played: a sign at midnight and noon, from the front and along the wall, screenshotted with Blockpilot on each
  node.
