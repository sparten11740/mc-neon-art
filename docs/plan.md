# Neon Art plan

Rules the code keeps. The work is in the backlog. A change's commit body says what checked it.

## Rules

- Nodes: Luminel's ten (1.21.1, 1.21.11, 26.1.2, 26.2, 26.3 on NeoForge and Fabric). No 1.20.1: Luminel has no
  build there, and colored light is the point. 1.21.1-neoforge is the checked-in node.
- The repository follows Glowline's shape (Stonecutter tree, loader halves under `platform/`, version trees, hooks,
  gate, audit, boot, playtest). A piece of Glowline's comes over when a feature first needs it.
- Docs stay short: this file and the README. No checks catalogue, no long plan.
- Spelling is American, as in Luminel's API and the listing.
- Designer moves forward, and anything merges to main, only at a commit where every play ran green on
  1.21.1-fabric and 26.3-neoforge; the counts go in the report of that move. A play left red is fixed, never listed
  as expected to fail.
- A sign's design lives in its block entity; the server syncs it to clients. Drawing it needs a packet of the mod's
  own, client to server.
- Luminel is optional, on the client only, compiled against `luminel-api` and never bundled. Changes to Luminel go
  through the Luminel session: never edit its repository, never name Neon Art in it.
- An optional mod never stops the game. The metadata accepts any Luminel; Neon Art works with one that fits the API it
  was built against (`VersionFit`: an alpha alone, a release up to the next version that may change the API), and
  leaves another be with a warning, the signs keeping their own glow.
- Light, in two layers:
  - Near the tubes: the emissive tube mesh plus additive halo quads through `drawAfterLights`. This layer costs no
    lights.
  - The wash on walls and floors: a few segment lights per sign, 4 to 8. Strokes are split by color, simplified at
    about 0.25 to 0.5 block, and close parallel strokes are merged.
  - Lights are kept by Neon Art's own keys (sign, stroke, piece), not by place, so a stroke growing tick by tick
    keeps its light.
  - Animation is a `set()` each tick of each light's intensity, never a light removed and added again. A light of a
    snapping effect (flicker, blink) is `smooth(false)` on its own, as Luminel 1.0.0-alpha.1 allows per light.
  - Where `LuminelApi.drawing()` is false, the signs keep their own glow.
- Design limits only ever loosen: both codecs refuse a design past them, so a tighter limit would lose saved signs.
  The largest design takes at most 12 KiB, and a chunk holds at most 256 KiB of designs.
- Saves: a release's saved signs load as they were in every later build of their Minecraft version or a newer
  one, on either loader. Each GameTest run saves signs of every mount and setting to files and loads them, then each
  frozen release's (SaveFixtures); `node tools/fixtures.mjs` freezes a release's straight after its build. A field
  added to a design is optional and left out at its default.
- Tubes may cross, as a bender's do: the earlier tube bends back under the later, and in the designer it breaks
  beside it. Glass pressing into glass (tubes running along each other, crossing under 30°, a tube folded back) is
  refused by the editor alone, for new edits. The codecs and the server don't refuse it, so saved signs keep loading.
- Light budget: 256 lights a frame for everything, block and entity lights included. Far signs drop to 1 or 2 lights,
  with hysteresis so their keys don't churn.
- No area lights for v1. The case for them would be a billboard play test that shows stripes, or a dense street that
  measures over the cap (`/luminel owners`). Neon Art's needs then shape Luminel's API.

## Open

The work, feature by feature, is in [backlog/](backlog/README.md).

- Before a release: `javap` Light in the published luminel-api 1.0.0-alpha.4 for `smooth(Z)` and `intensity(F)`. The
  build was tested on the jar in the local Maven repository; Luminel raises the alpha number if the API changes before
  it publishes. Any alpha may change the API, so Neon Art works with the alpha built against alone: each new one
  means raising `luminel_api_version`, and building and playing against it.
- Before a release with the glow as pictures on 26.x: with the game's Improved Transparency on, its eyes pipeline
  cuts texels less than a tenth opaque again (`OIT_ENTITY_SNIPPET`). While that option is on, draw the glow as cells,
  read from the game's option; one play shot with it on, held to glow-close's edge check.
- Before a release: one shot with Iris and a widely used shader pack, a sign's pictures against its cells. If the
  pack's eyes program draws them additively and unlike the cells, draw cells while a pack is in use, as Iris's
  public API tells (`isShaderPackInUse`), detected no other way.
- At coarse detail, stripes pulsing out of step merge under one's timing (the barber pole's).
- A design at the limits (64 tubes crossing each other some 80,000 times) paints its library picture in 1.8 s on the
  render thread the first time it shows, and the editor's clash check costs about 0.13 s a tube while all of them are
  dragged. Painting pictures off the render thread, and bounding that check, wait until a real design needs them.
