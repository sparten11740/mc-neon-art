# F08 Luminel lights

Milestone: M2 · Status: done · Depends on: F04

## Why

Colored light on the walls is what no other neon sign mod has. With Luminel installed, a sign's tubes light the wall,
the floor and whoever stands in front in their own colors.

## What the player gets

With Luminel: each sign casts real light in its tubes' colors, a pink heart washing the wall pink and a blue arrow
blue beside it, standing in for the sign's game light so the floor doesn't read pale. Without Luminel, under a shader
pack Luminel leaves alone, or past Luminel's cap, the sign keeps its own glow (F04's halo) as before.

## Acceptance criteria

- [x] Each sign casts at most 8 segment lights (4 for a 1×1), fitted to its tubes (`LightFit`, on the game's
  background workers): each tube's sampled path simplified to within half a block, close pieces of one color running
  the same way merged, each color's longest kept first (a quarter block long at least, for half the lights at most),
  then the longest of the rest, each ranked among its color's.
- [x] Lights lie along the tubes' axis, face out of the wall, stand in for the sign's game light (10) and reach as far.
  Each stands in for its share (`standInShare`, `StandInShares`): the lights crossing a lit cell share its light by
  length, a light in several cells taking its smallest share, so no cell is lit more than once over. Cells counted as
  Luminel counts a stand-in's blocks (grown by 1/64, ends drawn in by 2/64): a light along an edge stands in for both.
  Lights kept half a pixel inside the sign's border, so they stand in for no block beyond it.
- [x] Lights kept by the sign's own keys: one group per sign (`keyedGroupFor(sign, level)`), each light by its color and
  rank, so editing one color's tubes leaves the others' lights steady.
- [x] Set every client tick from the block entity (a client ticker, only once a light renderer is installed), never
  from the renderer; the group made for the client's level, leased 10 ticks, forgotten when the sign goes; never for
  a contraption's level. The light holds under `/tick freeze`, while the signs stop ticking.
- [x] The halo drawn over Luminel's light (`drawAfterLights`) into `frame.beforeTranslucents()`, blended, each glow quad
  at `HaloShares.strength` of how much the light it stands for shows (`HaloShares`: the nearest of its kind cast, where
  one lies within a block at the sign's finest detail), whole where it stands for none and where Luminel does not draw.
  Only signs drawn that frame, nearest first, each whole or not at all; a sign without room draws its glow in the
  frame's pass for at least 20 frames (`Crowding`).
- [ ] A light shown whole keeps part of its halo, `KEEP`, for every effect, as Luminel's light barely brightens the
  board near the tube (Jan, 11 Dec 2026): 0.9, the least of 0.3 to 1 at which the glow's first half block out from
  Shop Frame's corner comes within 10 of 255 of the look without Luminel, no pixel brighter (9 and 10 short on
  1.21.1-fabric and 26.3-neoforge; 0.6 falls 45 short). The halo is drawn as pictures, a quad for each rectangle of
  one (`HaloPictures`): each group's at its brightness where its effect is alike all along a tube (steady, blink,
  pulse, flicker); chase and write-on each on its step's picture, chase in 16 steps of its cycle and write-on in 20 to
  40 by its front, at the last it has reached (`EffectSteps`). A picture's steps are one texture, a tile a step,
  shared by pictures alike, made as any is first drawn, at most 256 Ki texels made a tick and 48 MiB held
  (`GlowPictures`); a picture with no room yet is drawn whole till there is, write-on's once written and chase's as
  bright as its tube on the whole. A mesh weighs none of them. A write-on's halo front steps a fortieth of a long
  tube a tick, where its glass glides. A chasing 6×4 board's halo takes 8 quads, one a row, where as cells it took
  15,328 of the 8,192 quads a frame Luminel holds for every mod. Kept quads go after every sign's owed ones, nearest
  first, each sign's whole or not, at most 1,024 a frame (`HaloRoom`); a sign without room for them gives way whole,
  never crowded for them. Played by sign-lit and halo-detail (a chasing board keeps its share on its step's picture,
  16,288 of 16,288 cells at KEEP, on both nodes); its cost to be timed against the halo that gives way whole.
- [x] The board drawn in the world's light at each of its cells, the cores alone at full brightness: Luminel relights
  full-bright art dimmer than a white block as a surface, so a full-bright board washed pale (21 to 171 luma).
- [x] Nothing of Luminel loaded where it is not installed (`Compat` enters `LuminelLights` by name); a node built
  without its API leaves the integration out; a Luminel without `standInShare` is refused as it is entered.

Open:
- Worth asking Luminel for, never naming Neon Art there: a best-effort tier for drawings, room offered after every
  drawing's first call; a stated room per drawing once it shares the frame out; a near-field core on segment lights,
  drawn in the light pass, which would leave nothing for the kept halo to do.
- Kept quads go to the nearest signs first, measured to each sign's anchor, its lower left block, not its middle, so
  on a wall past 1,024 kept quads the signs giving way whole lean left. On wall-cost's 24 signs the five are the
  leftmost 8x3 board, both Open signs and both Storm Clouds (`neonart:halos` unkeptAt, 13 Dec 2026). The rightmost
  8x3 board keeps its halo, though by their middles both boards stand 13.5 blocks off; by their anchors, 17 and 10.
  Measuring to a sign's middle would even it out; some board at a busy wall's edge stays bare either way.
- Keys are a sign's own, 0 up under its detail, one group per sign, sharing none: two signs' lights by the same key
  are different lights, so one fading out as the other's fades in is right, but Luminel warns once a session as a
  sign lets go of a key another sets (Jan's modpack, 13 Dec 2026). Keys unique per sign (its anchor and stretch) with
  `shareKeys(true)` would quiet it and hand a re-created block entity's lights over (a chunk reloaded).
- Shares lean dim: a light across a cell it lights alone and one it shares leaves part of the first cell's warm game
  light (the arrow's shaft, 0.54). Splitting lights at cells would fix it at the cost of more lights.
- Glow that no light of its kind comes within a block of at the finest detail keeps its halo, though Luminel recolors
  the game light there too: a letter past a lettering sign's eight lights ("NEON ART" at 16 px, 726 of 3,924 quads). At
  KEEP 0.9 that letter's halo is whole where the others keep nine tenths, and NEON ART at its finest reads even (look
  turn, 13 Dec 2026), so it may close. Identity is to judge it from those shots (halo panel, 12 Dec 2026). Up close
  its edge is a hard step about a tenth brighter (beside Open's E, on both nodes; visual review, 13 Dec 2026).
- On 1.21.1 a sign inside glass loses its whole halo under Luminel: the glass box writes depth before the halo is
  drawn (rendering review, 13 Dec 2026). Drawing the tube glass and the box after the halo, as from 26.1, would fix
  it and replace `GlassDepth`; it needs a hook after Luminel's halo.

## Design

- `light/rules/LightFit`, `light/rules/StandInShares`, `light/rules/HaloShares`, `tube/rules/HaloPictures`,
  `effects/rules/EffectSteps`, `light/client/Crowding`: pure.
- `light/SignLights`: the seam a light renderer casts through, ticked by the anchor; `light/client/OverLight` and
  `SignHalos`: the halo over a renderer's light. Glowline's `GlowLights` and `OverLight` shapes.
- `compat/luminel/client/LuminelLights`: both seams through Luminel, entered by name.

## Tests

- Unit: `LightFitTest`, `StandInSharesTest`, `HaloSharesTest`, `SignLightsTest`, `CrowdingTest`, `OverLightTest`,
  `BuildingTest`; `LuminelLightsTest` against Luminel's test kit (placed with its share, kept by key across an edit,
  gone with the sign, none while Luminel draws nothing, fades by key, the halo's quads from the camera, blended).
- Played, with Luminel's jar for each node (`--mods '.../luminel-1.0.0-alpha.1+{node}-....jar'`):
  - `sign-lit`: a pink heart and a blue arrow on a white wall at midnight, the wall and floor beside each leaning to
    its color; each halo fading to `KEEP` as its light shows (`neonart:halos`, Neon Art's Blockpilot command); the
    light held through `/tick freeze` and a step.
  - `sign-shared`: a sign of eight lights reading as one of a light to each cell, beside it, in front, round a corner.
  - `sign-edge`: a tube along a sign's middle line standing in for both rows, and one along its outer edge for no block
    beyond it (Luminel's `/luminel status` count).
