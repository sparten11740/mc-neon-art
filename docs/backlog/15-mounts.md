# F15 Mounts

Milestone: after v1 · Status: done · Depends on: F14

Every planned mount works, and the sign preview shows which one the game will use before the player places the
sign. Signs inside glass panes were dropped (Jan, 2026-12-22). Full glass blocks work, and signs against panes came
with [F32](32-signs-on-windows.md). Free signs' metal crosses their tubes, which
[F28](28-acrylic-and-wire-frame.md) fixes.

## Placement

The clicked face and the angle from the player's eyes to the click determine the mount. Using the click position
avoids a one-tick delay in the direction the server receives from the client.

| Click location | Viewing angle | Mount |
| --- | --- | --- |
| Side of a block | Less than 60° from straight on | Flat against the wall |
| Side of a block | At least 60° from straight on | Bracket projecting from the wall |
| Top of a fence or wall | Any | Post |
| Top of another block | Less than 60° down from horizontal | Small base |
| Top of another block | At least 60° down | Flat on the floor |
| Underside of a block | Less than 60° up from horizontal | Chains |
| Underside of a block | At least 60° up | Flat against the ceiling |
| Any face of a full glass block | Any | Inside the glass |
| Side of a pane or bars | Any | Against it, or while sneaking, on its far side ([F32](32-signs-on-windows.md)) |

Signs snap to the four cardinal directions. Sneaking changes nothing but on panes. The anchor stores the mount.
A bracket needs support along the edge against the wall. Chains attach above both top corners. A post or base
needs support under the center of the bottom row.

## Appearance and collision

- A freestanding sign with a backing shows readable text on both sides. Without a backing, the tubes sit in
  the middle of the blocks and the lettering appears reversed from behind. There is no board to catch the halo.
  The tubes cast light in both directions.
- A sign embedded in glass replaces every block it covers. Each must belong to `neonart:sign_glass`. The sign
  faces the clicked side, or the player for a top or bottom click. The anchor records the original glass blocks.
  Breaking one shatters that block and restores the others.
- The sign's solid surface stops players, mobs, and arrows. Placement fails if a freestanding sign would intersect
  a player or mob. Mobs can walk past wall signs and route around freestanding signs. An entity already inside
  the sign can walk out. Signs cannot support other blocks.

## Preview

Show a thin, unlit outline around the sign, its block grid, and the mounting hardware. Use the designer's grid
color, depth testing, and opacity close to Minecraft's block outline. For glass, outline the full blocks without
hardware. If placement fails, dash the outline and highlight blocked cells in `REFUSED` with 2/16-block dashes.

## Acceptance criteria

- [x] Preview and automatically select brackets, posts, and chains.
- [x] Support flat floor and ceiling signs, freestanding bases, and full glass blocks.
- [x] Draw both sides of freestanding signs and cast light in both directions.
- [x] Verify collision from both sides, blocked placement over mobs, and mob pathfinding.

## Open

- From 26.3 the preview is drawn opaque, as the game's `RenderTypes.lines()` no longer blends there. Pick the line type
  as the game's own block outline does: `linesTranslucentNoDepthWrite()` with Improved Transparency on, and
  `linesTranslucent()` with it off. The latter crashes the game with it on. Look at both settings in the game.
