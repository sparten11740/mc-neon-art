![Neon Art](docs/branding/banner.png)

Neon Art lets you draw, animate, and hang neon signs in Minecraft. Sketch a logo, write your shop's name in
cursive, or start with one of 16 templates.

The tubes glow on their own. Add [Luminel](https://github.com/sparten11740/mc-luminel) and a pink heart will
cast pink light on the wall behind it and the pavement below.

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

## Design your own

Start with a blank grid or customize a template. A sign can cover up to 24 blocks, so you have room for a
6 × 4 billboard or an 8 × 3 storefront sign.

- **Draw** a tube by clicking to add points. Hold Shift to place them one pixel at a time. Right-click or
  press Enter to finish. In **Edit**, double-click a point to switch between a curve and a sharp corner.
- **Add lettering** with the **Text** tool. Click the grid and type in Capitals or Script. Add a frame or
  drag a shape onto the grid to turn it into editable tubes.
- **Animate** a border with **Chase**, make a letter flicker, or trace a word with **Write-on**.
- **Save** a copy to your library to reuse it in other worlds. **Done** applies the design to the sign itself.

## Put your sign to work

**Hang it over the sidewalk.** Look along a wall instead of facing it head-on. The preview shows the sign
sticking out on a bracket. You can also hang signs from ceilings, stand them on posts, or set them into glass blocks.

**Set opening hours.** Click **Lit** and drag the ends of the arc to set the hours. You can keep a sign on
from 6 PM to 2 AM, for example. If you also use redstone, the sign lights up only when both settings allow it.

**Switch between Open and Closed.** Hang the **Open (Lever)** and **Closed (Lever)** templates on a wall with
one empty block between them. Place a lever in the gap. Turn it on for Open and off for Closed.

## Compatibility

Neon Art is in development for **Minecraft Java Edition**.

| Minecraft | Mod loader | Java |
| --- | --- | --- |
| 1.20.1 | Forge | 17 |
| 1.21.1, 1.21.11 | Fabric or NeoForge | 21 |
| 26.1.2, 26.2, 26.3, 26.4 | Fabric or NeoForge | 25 |

The 26.4 NeoForge build uses a beta version of the loader (`26.4.0.34-beta`).

Install the jar for your Minecraft version and loader. Fabric also requires Fabric API. For multiplayer,
install Neon Art on the server and on each player's client.

For colored lighting, install Luminel 1.x on your client. Neon Art includes the integration, so the server
doesn't need Luminel.

**Fabric 26.4 with Luminel 1.2.2** — Leave Improved Transparency off. Turning it on while a light is active
can crash Minecraft.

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
