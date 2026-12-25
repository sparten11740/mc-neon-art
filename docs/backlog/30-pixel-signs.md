# F30 Pixel signs

Milestone: after v1 · Status: done · Depends on: F04, F28

## Why

A player asked for signs "a little more pixelated" to go with Minecraft's textures.

## What the player gets

A resource pack in the jar, Neon Art: Pixel Signs, off until picked under Options → Resource Packs. While it is on,
tubes, glow and acrylic are drawn in pixels, 16 to a block. The smooth look stays the default, and 16 is the only pixel
size (Jan, 2026-12-25). Any pack asks for it by holding `assets/neonart/pixel_signs.json`.

## How

- `TubeMesh.inPixels` builds the mesh: thin tubes one pixel wide, regular and bold two, no glass, no crossing bends.
- `PixelPack` looks for the pack's file once a second; signs build their meshes again when it comes or goes,
  drawn as they were until then.
- Signs showing small far off use the smooth plain and flat meshes, as no pixel shows there.

## Acceptance criteria

- [x] Smooth signs unchanged with the pack off.
- [x] Tubes, glow and acrylic on whole pixels; chase and write-on run pixel by pixel.
- [x] Offered by every loader, played on each.
- [x] Looked at with and without Luminel, lit and unlit.

## Tests

- Unit: `PixelTubesTest`, `HeldMeshTest`, `GlowPicturesTest`, `SignDrawingTest`.
- Played: `pixels` picks the pack, shoots the same signs in both looks, and drops it again.

## Known items

- The designer and the item still show smooth tubes.
- With Luminel the glow is smoothed: its `TexturedQuads` filters every texture linearly.
- A sign in pixels has no coarser mesh, so many hundreds near by can pass the meshes' 64 MB cap.
- Single dots can show through a tube now and then, where merged pixels of different lengths meet, as on the game's own
  item models. Unmerged, a sign would take up to twice the quads.
- Regular and bold tubes are both two pixels wide, a thin one leaning goes from one to two and back, and small
  shapes close together crowd.
- A bracket, post or chain is fitted to the smooth acrylic, so it can end up to a pixel short of the pixels'.
