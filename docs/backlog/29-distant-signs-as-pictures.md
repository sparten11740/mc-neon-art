# F29 Distant signs as pictures

Milestone: after v1 · Status: todo · Depends on: F08, F28

Signs cost the processor, not the graphics card. On 1.21.1, a wall of 30 acrylic signs took 1.3 ms of GPU time
a frame, but 7.5 ms to write its 33,000 quads, because the game rewrites a block entity's vertices every frame.
About 60 detailed signs in view fill a 60 fps frame. Most signs in a town are seen from far away, where their
round glass shows no detail. Draw such a sign as a picture of its tubes and glow on one or two quads, as the
acrylic panel and the glow already are, and keep the geometry for signs up close.

## Acceptance criteria

- [ ] A table of how a typical sign's quads split between cores, glass and glow, measured on the template wall,
  shows how much a picture saves before the work starts.
- [ ] One version family tries uploading each sign's mesh once and reusing it across frames. A timing turn
  compares it with pictures, and the result decides which approach (or both) ships.
- [ ] Past a distance, a sign draws as a picture; its look and its animation timing stay as they are.
- [ ] The switch between geometry and picture does not pop at the threshold.
- [ ] Shader packs, Luminel's light and halos still work with distant signs.
- [ ] A wall-cost timing turn shows fewer quads and no lost frames.

## Proposed design

Bake each design's lit tubes into an alpha picture once, like the glow's pictures (`GlowPictures`). Replace the
plain and flat meshes (`TubeMesh.Detail`) with it. Animated tubes need a picture for each animation step, as
halos already have. Use no custom shader: shader packs replace the game's shaders, and each version family draws
differently.
