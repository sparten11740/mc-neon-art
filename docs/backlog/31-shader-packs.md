# F31 Glow under shader packs

Milestone: after F30 · Status: in progress · Depends on: F04

## Why

With Complementary on, a player saw "an intense glow around the sign that abruptly stops" (Jan, 2026-12-25: next version
after the pixel signs).

## Cause

A shader pack draws what is in the frame's pass with programs of its own:

- Up to 1.21.1 Iris drops pixels less than a tenth opaque, so the glow ends in a hard edge a quarter block from the
  tube.
- From 1.21.11 packs brighten what is drawn as eyes or emissive (Complementary), turn it white (MakeUp) or paint it as
  white patches (BSL).

## Rules

- While a pack is on, Neon Art draws the glow itself after the pack is done (`OverLight.drawnByItself`, `AfterPack`):
  the halos of `SignHalos`, drawn once the level is, or once Luminel has laid its light where it draws over the pack.
- Fabric's own events come too early from 1.21.11 on, so a mixin says when the level is drawn. Where nothing says so,
  as a mixin that no longer fits, the glow stays in the frame's pass.
- Packs shake the picture by up to a pixel each frame to smooth edges, and its depth with it. Cut by that depth, the
  glow flickered along the tubes (Jan, 2026-12-26). So each sign's glow comes before its own tubes, and its glass's
  depth, drawn again unshaken, cuts it (`SignHalos.Placed`). Only seen from before the sign: behind it the glow would
  come before its board or wall.
- Iris leaves depth writing off after a pack up to 1.21.1. Turn it on before drawing depth.
- No glow under a pack while the player is blinded or in the Warden's darkness: it would shine through.
- From 1.21.11 the acrylic panel and the tubes' glass are plain translucent under a pack. The panel writes no depth, or
  it hides a hanging sign's glow from behind.
- Up to 1.21.1 the glass writes depth wherever Iris or Oculus is installed, with a pack or without: Iris draws a block
  entity's see-through layers in an order of its own, and the glow lay over the tubes' sides.
- With Iris or Oculus and no pack, Luminel doesn't draw the glow up to 1.21.1 (`LuminelLights.SIGNS_HELD_BACK`): signs
  come after its light there, and their boards covered the glow.
- Otherwise nothing changes without a pack.
- Check flicker with bursts from a camera that stands still, not with single pictures.

A first try drew the glow as cells with the game's lightning shader. Dropped: BSL painted it white (Jan, 2026-12-26).

## Known limits

- Through stained glass and water a sign shows its tubes but no glow under a pack, as both hide what is drawn later;
  through clear glass too where the pack draws it whole into the depth, as Complementary does. Only a pane the sign
  hangs against doesn't ([F32](32-signs-on-windows.md)).
- The glow lies over what stands out less than the tubes, plus 0.4 % of the distance, from the sign's plane: a trapdoor
  or a button beside it, seen from far away or along the wall.
- Luminel draws no light under a pack unless `drawUnderShaderPacks` in its settings is on. Its light then flickers at
  edges, for the same reason (accepted by Jan, 2026-12-26).

## Open

- Photon does not run on macOS: look on Windows.
