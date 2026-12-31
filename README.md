<picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="docs/branding/banner.png">
  <img src="docs/branding/banner.webp" alt="Neon Art">
</picture>

Neon Art lets you draw, animate, and hang neon signs in Minecraft. Sketch a logo, write your shop's name in
cursive, or start with one of 17 templates.

![A street at night lit by neon signs, with a Cocktails bar at the far end](docs/images/street.webp)

The tubes glow on their own. Add [Luminel](https://github.com/sparten11740/mc-luminel) and a pink heart will
cast pink light on the wall behind it and the pavement below, as in the screenshots here.

Supports select **Minecraft Java Edition** versions from **1.20.1 to 26.4.1** on Fabric, NeoForge,
and Forge (1.20.1 only).

## Hang your first sign

In Creative, look for a **Blank Neon Sign** under **Redstone Blocks**. In Survival, place three glass panes
across the top of a crafting table. In the next row, place a copper ingot, redstone dust, and glowstone dust
from left to right.

<img src="docs/images/crafting.png" width="246" alt="A crafting table with the ingredients for one Blank Neon Sign.">

1. Hold the sign and right-click the air to open the designer.
2. Choose **Open → Templates → Heart** for a pulsing pink heart that fits on a 2 × 2 wall.
3. Click **Done** to apply the design. In Survival, the designer lists the materials you'll need and marks
   missing items in red.
4. Face the wall straight on. Check the placement outline, then right-click to hang the sign.

To edit it later, empty both hands, sneak, and right-click the sign. You can change everything except its size
while it's hanging. Take it down to resize it.

![All 17 templates lit on one wall](docs/images/templates.webp)

## Design your own

Start with a blank grid or customize a template. A sign can cover up to 24 blocks, so you have room for a
6 × 4 billboard or an 8 × 3 storefront sign.

![The designer with ARCADE typed inside a cyan frame](docs/images/designer.webp)

- **Draw** a tube by clicking to add points. Hold Shift to place them one pixel at a time. Right-click or
  press Enter to finish. In **Edit**, double-click a point to switch between a curve and a sharp corner.
- **Add lettering** with the **Text** tool. Click the grid and type in Capitals or Script. Add a frame or
  drag a shape onto the grid to turn it into editable tubes.
- **Animate** a border with **Chase**, make a letter flicker, or trace a word with **Write-on**.
- **Pick a backing**: a dark board, clear acrylic cut to the shape of the tubes, or nothing. A free-standing sign
  with no backing hangs in a thin black wire frame.
- **Save** a copy to your library to reuse it in other worlds. **Done** applies the design to the sign itself.

![The same cocktail glass on a black board, on clear acrylic, and in a wire frame](docs/images/backings.webp)

## Put your sign to work

**Hang it over the sidewalk.** Look along a wall instead of facing it head-on. The preview shows the sign
sticking out on a bracket. You can also hang signs from ceilings, stand them on posts, or set them into glass blocks.

**Light up a shop window.** Right-click a window's glass panes to hang the sign on your side of the glass. Sneak and
right-click to hang it on the far side, facing you. So from the street, you can put a sign inside your shop. The window
must be at least as large as the sign. Iron bars work too. Pick the board if people should read the sign from both
sides. Without it, the sign reads backward from behind.

**Set opening hours.** Click **Lit** and drag the ends of the arc to set the hours. You can keep a sign on
from 6 PM to 2 AM, for example. If you also use redstone, the sign lights up only when both settings allow it.

**Match Minecraft's pixels.** If smooth tubes stand out too much beside blocky builds, turn on **Neon Art: Pixel
Signs** under Options → Resource Packs. Signs in the world are then drawn in square pixels, 16 to a block. It comes
with the mod, starts switched off, and changes only your own view. The designer and the sign in your hand stay smooth,
Regular and Bold tubes look the same, and with Luminel the glow stays soft.

**Switch between Open and Closed.** Hang the **Open (Lever)** and **Closed (Lever)** templates on a wall with
one empty block between them. Place a lever in the gap. Turn it on for Open and off for Closed.

## Build from source

Run `./gradlew build` to build and test every supported combination of Minecraft version and loader.
Gradle downloads the Luminel API and test kit from Maven Central and writes the jars to `build/libs/`.

See the [development guide](docs/plan.md) for tooling and tests, or the [backlog](docs/backlog/README.md)
for release plans and feature notes.

## License

Neon Art is licensed under the [PolyForm Perimeter License 1.0.1](LICENSE).

You can include Neon Art in modpacks and run it on servers. If you distribute a copy, include the license or
[a link to it](https://polyformproject.org/licenses/perimeter/1.0.1) and keep any required notices.
You may not use Neon Art to offer a competing product, even for free.

Copyright © 2026 sparten11740. Third-party components retain their own licenses.
