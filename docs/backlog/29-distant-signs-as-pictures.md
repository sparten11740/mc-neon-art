# F29 Distant signs as pictures

Milestone: after v1 · Status: todo · Depends on: F08, F28

Signs cost the processor, not the graphics card: the game rewrites a block entity's vertices every frame. In 1.1.0
a wall of 30 acrylic signs on 1.21.1 took 8.3 ms a frame to draw its 34,000 quads. Most were the glow of chasing and
writing tubes, a quad for each cell of its grid (4,592 of about 5,200 on the lever OPEN sign). That glow is drawn
from pictures of its steps now, as its halo was: 2.4 ms and 11,600 quads (medians of three alternating rounds, every
round of one far past every round of the other).

So a picture of a whole distant sign saves much less than it would have. Take it up only if a town's distant signs
still cost frames.

## Tried and dropped

- Uploading each sign's mesh once: only signs with no moving tube can keep it, 4 of the 17 templates, and it was no
  faster in three rounds.
- Not sorting a sign's see-through quads: past about 30 degrees off its front a tube's back shows over its front.

## Acceptance criteria

- [x] What a sign's quads split into is measured, and uploading once is tried on one version family.
- [ ] From 26.4, and on 26.3 with Improved Transparency on, the glow is still drawn as cells, as the eyes pipeline
  cuts a picture's faint texels there. Draw its pictures in a pipeline that keeps them.
- [ ] If still needed: past a distance a sign draws as a picture, its look and timing as they are, with no pop at the
  threshold, and with shader packs, Luminel's light and halos working.

## Proposed design

Bake each design's lit tubes into an alpha picture once, like the glow's pictures (`GlowPictures`). Replace the
plain and flat meshes (`TubeMesh.Detail`) with it. Animated tubes need a picture for each animation step, as
halos already have. Use no custom shader: shader packs replace the game's shaders, and each version family draws
differently.
