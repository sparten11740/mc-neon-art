# F32 Signs on windows

Milestone: after v1 · Status: in progress · Depends on: F15, F28

## Why

A player wants signs behind their shop window. Today a sign needs a solid block behind it, so it can only float on
chains a step behind the glass, and a pane is no solid block.

## What the player gets

A sign hangs flat against window panes and always faces the player. A click on a pane hangs it on their side of the
glass. A click while sneaking hangs it on the far side, read through the glass (Jan, 2026-12-31): from the street, a
sneak-click puts the sign inside the shop.

- Panes of any color, iron and copper bars, and other mods' blocks of the same kind all count.
- Every block of the sign needs a pane running across it. A lone pane is a post and holds none.
- A pane breaking takes the sign down, with its design.
- On a board the sign reads from both sides. On clear acrylic or with no backing it reads mirrored from behind, as
  every free sign does.

## How

- Two mounts, `on_pane` and `behind_pane`. An older Neon Art reads them as a sign on a wall, which drops with its
  design at the next change behind it.
- `Slab` says where a mount's sign lies across its blocks. The outline, the collision, the preview and how mobs path
  read it. A pane stands in the middle of its block, so the slab reaches 7 pixels past the sign's own blocks.
- Drawn as every free sign, moved over to the glass by its backing (`Mount.shift`).
- Its light stays just inside its own blocks, as it stands in for their light.
- The preview is drawn before see-through blocks on every version, or stained glass would hide one behind it. Its
  front lies on the pane's near face, before the pane's bars.
- The game keeps each state's collision shape read once, with no mount. An upright sign's is the one against a pane, as
  arrows hovered in one inside the block, and small mobs and items slipped past a sign along the glass.
- Under a shader pack, a glow seen through the pane its sign hangs against is drawn before that pane
  ([F31](31-shader-packs.md)). Complementary draws clear glass whole into the depth, which cut the glow away.

## Acceptance criteria

- [x] Hung on either side, on every backing, on clear and stained panes and bars; refused where a block has no pane.
- [x] No template reaches into the glass or stands more than 2 pixels off it, on any backing (unit test).
- [x] Solid at the glass, its own blocks free to walk through; mobs path past it.
- [x] Both mounts saved and loaded (GameTest fixtures).
- [x] Looked at with and without Luminel, from 1.20.1 to 26.4.1 and on every loader, and with Complementary on 1.21.1
  and 26.4.1.

## Tests

- Unit: `MountTest`, `MountingTest`, `SignOutlineTest`, `SignDrawingTest`, `SignLightsTest`.
- GameTest: `MountGameTests`, `SaveFixtures`.
- Played: `windows`.

## Known items

- A sign cannot be larger than its window.
- Under a shader pack, a glow seen through the glass lies over the pane's bars too.
- From 1.21.11 a pane's bars show over the glow of an acrylic sign hung before them
  ([F04](04-tubes-in-the-world.md)).
- Three bold tubes, or four regular ones, crossing at one place can reach into the glass. Five bold ones come out of
  its other side.
- Two signs that both cover the outside corner of a window cross there.
