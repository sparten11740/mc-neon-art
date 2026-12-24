# F08 Luminel lighting

Milestone: M2 · Status: done · Depends on: F04

With Luminel enabled, a pink heart casts pink light on nearby walls, floors, and players. Without it, the tubes
still glow and Minecraft provides the usual block light. [F10](10-light-budget.md) covers busy scenes where
Luminel has to limit the number of lights.

## Acceptance criteria

- [x] Fit up to eight segment lights to a sign, or four to a single block. On a background thread, `LightFit`
  simplifies each path to within half a block and merges nearby parallel segments of the same color. Reserve up
  to half the slots for distinct colors, choosing the longest segment of each color if it's at least a quarter
  block long. Fill the remaining slots with the longest segments left.
- [x] Align lights with the tubes, point them away from the wall, and match the reach of light level 10.
  `StandInShares` divides each lit cell's contribution by segment length. A segment crossing several cells takes
  its smallest share so no cell contributes twice. Luminel counts a 1/64-block margin around cells and trims
  2/64 of a block from segment ends. Keep lights half a pixel inside the sign's outer edge.
- [x] Use one keyed group per sign and client level. Update it from the anchor block entity every client tick.
  The lease lasts ten ticks and survives `/tick freeze`. Forget the group when the sign disappears. Skip
  contraption levels.
- [x] Draw the halo after Luminel's lights through `drawAfterLights` and `frame.beforeTranslucents()`.
  `HaloShares` matches each quad to a light of the same kind if one is within a block at full detail.
  Unmatched quads keep their full glow. Draw visible signs nearest first. If a whole sign cannot fit, use the
  normal render pass for at least 20 frames (`Crowding`).
- [x] Retain 90% of the halo for every effect when its light is fully visible and space permits. The visual
  checks passed on both reference clients. The performance comparison remains [open](#follow-ups).
- [x] Light the board according to the world light at each cell. Only tube cores use full brightness.
  Full brightness on the board let Luminel wash it out, raising measured luma from 21 to 171.
- [x] Load `LuminelLights` by name through `Compat`. A missing integration or incompatible API must leave
  the sign's own glow intact.

## Halo rendering

Luminel lights the surrounding wall but adds little brightness immediately beside a tube. In the Shop Frame
corner test, `HaloShares.KEEP = 0.9` was the lowest tested value that kept the first half block of glow within
10 brightness levels of the reference without Luminel. The maximum differences were 9 on Fabric 1.21.1 and
10 on NeoForge 26.3. At 0.6 the difference reached 45.

`PicturedGlow` draws each rectangular region as one quad. Steady, blink, pulse, and flicker can vary the brightness
of a whole region at once. `EffectSteps` uses 16 frames for Chase and 20–40 for Write-on. A long Write-on halo
advances in steps of 1/40 of the tube while the glass animation moves smoothly. On the 6 × 4 Chase board this
reduced the halo from 15,328 quads to eight, within Luminel's shared allowance of 8,192 per frame.

`GlowPictures` packs animation frames into a shared texture and generates at most 256 Ki texels per tick.
The texture cache has a separate 48 MiB budget. While a texture is unavailable, Write-on shows the completed
stroke and Chase uses the average brightness. `HaloRoom` prioritizes missing or fading lights, then spends up to
1,024 extra quads per frame on retained halos, nearest signs first. Each sign gets its entire extra allocation
or none.

## Follow-ups

- [ ] Measure frame time with halo retention enabled and disabled under the same conditions. The visual result
  and quad count alone don't establish the cost.
- On 1.21.1, the glass around an embedded sign writes depth before the halo pass, hiding the halo under Luminel.
  Test drawing the tube glass and enclosure after the halo, as on 26.1 and later. This needs a hook after
  Luminel draws halos and could replace `GlassDepth`.
- Measure distance to the center of each sign. Using the lower-left anchor biases allocation on crowded walls.
  In `wall-cost`, two boards equally distant by center (13.5 blocks) measured 17 and 10 blocks by anchor.
  Five of 24 signs lost retention, including the left board, both Open signs, and both Storm Clouds.
- Investigate the warning when one sign releases a key that another uses. Keys are local to each group.
  Keys based on anchor and segment, with `shareKeys(true)`, could also preserve light across chunk reloads.
- A segment that shares one cell can leave some warm light in another cell it covers alone. The arrow shaft
  measured a share of 0.54. Splitting at cell boundaries would use more lights.
- Review close-ups of lettering. In “NEON ART” at 16 px, 726 of 3,924 quads retained full glow because no
  matching light was close enough. The difference is subtle at normal distance, but the edge near the E in
  Open is about 10% brighter up close.
- Discuss general API options with the Luminel team, including a lower-priority drawing pass, a per-draw
  budget, and a brighter core for segment lights.

## Tests

Unit coverage includes `LightFitTest`, `StandInSharesTest`, `HaloSharesTest`, `SignLightsTest`, `CrowdingTest`,
`OverLightTest`, and `BuildingTest`. `LuminelLightsTest` uses the Luminel test kit to check placement, keys,
level ownership, cleanup, visibility, and blending.

Run Blockpilot with the Luminel jar matching each node via `--mods`.

- `sign-lit` checks wall and floor color, halo strength, and lighting while time is frozen or stepped.
- `sign-shared` compares eight lights with one light per cell from several viewpoints.
- `sign-edge` checks cells along internal and external edges using `/luminel status`.
- `halo-detail` verified that all 16,288 cells on the Chase board retained their intended glow on both clients.
