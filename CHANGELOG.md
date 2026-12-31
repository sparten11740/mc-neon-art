# Changelog

## 1.3.0 (2026-12-31)

Your neon signs can now hang in shop windows.

- Right-click a glass pane or iron bars to hang a sign on your side of the glass. Sneak and right-click to hang it on
  the far side, facing you. Every block of the sign needs a pane or bars behind it or in front of it.
- Pick the board if people should read the sign from both sides. Without it, the sign reads backward from behind.
- Arrows and tridents no longer freeze in the air beside a freestanding sign, where nobody could pick them up.
- In adventure mode, freestanding signs and signs inside glass can now be placed where their item allows.

## 1.2.1 (2026-12-26)

Your signs now glow properly with shader packs such as Complementary, BSL and MakeUp.

- With a shader pack on, the glow fades out softly in the colors of the tubes. Before, it could stop at a hard edge,
  turn white or shine far too brightly, depending on the pack and the Minecraft version.
- On Minecraft 1.20.1 and 1.21.1 with Iris or Oculus installed, the glow no longer covers the sides of the tubes, with
  shaders on or off.
- On the same versions with Luminel installed too, signs on a board glow again while shaders are off.
- On Minecraft 26.4.1 with Complementary, a wall of 30 signs now runs at more than twice the frame rate.

With a shader pack on, a sign behind stained glass or water shows its tubes but no glow. If you let Luminel draw over a
shader pack (it's off by default), its light can still flicker at the edges of blocks.

## 1.2.0 (2026-12-26)

Your neon signs can now match the pixel size of Minecraft's own textures.

- Turn on **Neon Art: Pixel Signs** under Options → Resource Packs. The pack comes with the mod, so there's nothing to
  download. It's off by default. Signs look as before until you turn it on.
- With the pack on, signs in the world use square pixels, 16 to a block. Only your view changes.
- The designer and the sign in your hand stay smooth. With Luminel, the glow around the tubes stays soft.

## 1.1.1 (2026-12-25)

Crowded streets of neon now glow steadily, and animated signs draw much faster.

- With Luminel, the lights of a long street of signs no longer switch back and forth when there are more of them than
  Luminel draws. Small and distant signs share fewer, softer lights instead, so the walls beside them are a little
  darker.
- With Luminel, signs on a crowded wall or street no longer lose the glow around their tubes.
- Signs with chase or write-on effects take far less time to draw. On Minecraft 1.21.1 without Luminel, a test wall of
  30 acrylic signs runs at about twice the frame rate. With Luminel little changes, as it already drew their glow this
  way. On Minecraft 26.4, and on 26.3 with Improved Transparency on, the glow is still drawn the slower way.

## 1.1.0 (2026-12-23)

Hang your neon on clear acrylic, as real signs are, or with nothing behind the tubes at all.

- Choose what holds a sign's tubes: a board, a clear acrylic panel cut to the design, or nothing. The acrylic is a solid
  slab whose edge glows in the colors of the tubes beside it. Free signs with no backing hang in a thin black wire frame
  clipped to the tubes.
- New Cocktails template: two glasses clinking inside a purple circle, with COCKTAILS written below them.
- Brackets, chains, posts and bases now fit each design, so no metal runs through a tube.
- Free signs without a board no longer show a gray patch where two tubes cross.
- Clouds, water and stained glass behind a free sign without a board no longer show over its tubes.

Acrylic costs one glass pane per block it covers. An older Neon Art reads acrylic signs as having no backing.

On Minecraft 26.4 and 26.4.1, use Luminel 1.2.6 or newer. Older versions can crash with Improved Transparency on.

## 1.0.0 (2026-12-19)

Draw a neon sign for your shop, hang it above the door, and let it light up the street at night.

- Start with one of 16 templates or draw your own tubes, shapes, and lettering.
- Make the sign pulse, flicker, or trace itself in light. Set opening hours or connect it to redstone.
- Hang it on a wall or bracket, suspend it from the ceiling, mount it on a post, or set it into glass.
- Save designs to your library and reuse them in other worlds.

Install [Luminel](https://www.curseforge.com/minecraft/mc-mods/luminel) for colored light on nearby blocks.
Fabric also needs Fabric API.

On Minecraft 26.1 and 26.1.1, use the 26.1.2 Fabric jar or the 26.1.1 NeoForge jar.
On 1.20.1, the Forge jar also works on NeoForge 47.1.
