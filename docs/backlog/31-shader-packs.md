# F31 Glow under shader packs

Milestone: after F30 · Status: todo · Depends on: F04

## Why

With Complementary on, a player saw "an intense glow around the sign that abruptly stops" (Jan, 2026-12-25: next version
after the pixel signs).

## Cause

- 1.21.1: Iris draws the glow with the pack's block program and drops pixels less than a tenth opaque, so the glow ends
  in a hard edge a quarter block from the tube. Alike with MakeUp, and with Luminel, which by default draws nothing
  under a pack.
- 26.3: no edge, but Complementary r5.9.3 brightens the glow by half; r5.10.1 hardly. With MakeUp signs turn white.
- Up to 1.21.1 Iris draws a block entity's see-through layers in an order of its own, so the glow can lie over the
  tubes' sides and make them look thin, with shaders off too.

## Plan

- While a pack is on (`isShaderPackInUse`, in Iris and Oculus), draw the glow as cells with the game's lightning shader,
  which has no such cutoff. The eyes shader's cells meet the same one.
- Up to 1.21.1 let the glass write depth; from 1.21.11 draw it with the lightning shader too.
- Without a pack nothing changes.

Tried on 1.21.1-neoforge and 26.3-fabric: soft glow again with both Complementary versions and MakeUp.

## Open

- Cost: cells took 8.3 ms a frame against 2.4 for 30 animated signs. Measure with a pack on.
- Not looked at: 1.20.1, 1.21.11, 26.1, 26.2 and 26.4, white walls, the End, and pixel signs under a pack.
- Photon whitens lightning, by its source. It needs more textures than macOS has, so look at it on Windows.
