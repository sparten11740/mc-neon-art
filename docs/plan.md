# Neon Art plan

Rules, and the open items. An open item is deleted when it lands. A change's commit body says what checked it.

## Rules

- Nodes: Luminel's ten (1.21.1, 1.21.11, 26.1.2, 26.2, 26.3 on NeoForge and Fabric). No 1.20.1: Luminel has no
  build there, and colored light is the point. 1.21.1-neoforge is the checked-in node.
- The repository follows Glowline's shape (Stonecutter tree, loader halves under `platform/`, version trees, hooks,
  gate, audit, boot, playtest). A piece of Glowline's comes over when a feature first needs it.
- Docs stay short: this file and the README. No checks catalogue, no long plan.
- Spelling is American, as in Luminel's API and the listing.
- A sign's design lives in its block entity; the server syncs it to clients. Drawing it needs a packet of the mod's
  own, client to server.
- Luminel is optional, on the client only, compiled against `luminel-api` and never bundled. Changes to Luminel go
  through the Luminel session: never edit its repository, never name Neon Art in it.
- Light, in two layers:
  - Near the tubes: the emissive tube mesh plus additive halo quads through `drawAfterLights`. This layer costs no
    lights.
  - The wash on walls and floors: a few segment lights per sign, 4 to 8. Strokes are split by color, simplified at
    about 0.25 to 0.5 block, and close parallel strokes are merged.
  - Lights are kept by Neon Art's own keys (sign, stroke, piece), not by place, so a stroke growing tick by tick
    keeps its light.
  - Animation is a `set()` each tick. A flickering stroke goes in a second group with `smooth(false)` until Luminel
    has per-light smoothing.
  - Where `LuminelApi.drawing()` is false, the signs keep their own glow.
- Light budget: 256 lights a frame for everything, block and entity lights included. Far signs drop to 1 or 2 lights,
  with hysteresis so their keys don't churn.
- No area lights for v1. The case for them would be a billboard play test that shows stripes, or a dense street that
  measures over the cap (`/luminel owners`). Neon Art's needs then shape Luminel's API.

## Open

- The first sign: a block and block entity that hold a design, the tube mesh, and the drawing screen with its packet.
- The Luminel integration (`compat/luminel/client`), once a sign casts light.
- The billboard play test and a dense-street measurement.
- From Glowline when first needed: `deps.<mod>` integrations and their boots, `release.yml`, save fixtures.
- Jan's: claim the Modrinth and CurseForge slugs, the GitHub repository, `luminel-api` on Maven Central.
