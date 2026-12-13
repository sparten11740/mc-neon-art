# F15 Mounts

Milestone: after v1 · Status: in progress · Depends on: F14

## Why

Signs hang flat on walls, but also on brackets out from a wall, on posts, under ceilings, on counters and in
windows. Blade signs sticking out over a street are a large part of what a neon street looks like.

## What the player gets

A sign placed at an angle to the wall on a bracket, standing on a post, hanging under a block on chains, lying flat on
a floor or under a ceiling, standing on a small base on a counter or shelf, or hung inside glass, the last three
picked with Jan on 2026-12-08. Signs that can be seen from behind show both sides.

## Placing

The sign faces you: the face clicked picks where it goes, and what is clicked and how the player looks pick the mount,
as a piston or banner picks from the look. Asked for by Jan on 2026-12-08 ("decide the way the sign is mounted
automatically based on where the user clicks/looks").

| Clicked | Looking | Mount |
|---|---|---|
| Side of a block | at the wall, under 60° off straight | Flat on the wall, as before |
| Side of a block | along the wall, 60° or more off straight | On a bracket, standing out from the wall, facing you |
| Top of a fence or wall | any | On a post |
| Top of another block | across | On a small base |
| Top of another block | steeply down | Flat on the floor |
| Underside of a block | across | Hanging on chains |
| Underside of a block | steeply up | Flat under the ceiling |
| A glass block or pane | any | Inside the glass |

Signs bigger than a block snap to the four directions. Sneaking stays the game's own. A free-standing sign is held
where its mount is: a bracket by its cells against the wall, chains by the blocks over its two top corners, a post or
base by the block under its middle; its other cells hang on their neighbors, as before. The anchor keeps the mount, so
the block's states stay as they are. The look is the way from the player's eyes to the point clicked, not the way the
server last heard them face, which lags the click by a tick.

A free sign on a board shows two faces back to back, each reading as the front does. One with no board is its tubes
alone, in the middle of its blocks: from behind they read the other way round, as glass does, and they have no glow,
as nothing stands behind them. Its light shines both ways from the middle.

A sign inside glass takes the place of the glass blocks it covers, each of which must be glass (the
`neonart:sign_glass` tag), facing the face clicked or, for a top or underside, the player. It is drawn in that glass
and is as solid as it. The anchor keeps each block's glass: a player breaking the sign smashes the block broken and
gives the rest their glass back. Panes come later.

Every sign is as solid as it shows, asked for by Jan on 2026-12-11 ("you can't just glitch through them"): players,
mobs and arrows stop at its slab, against its wall, floor or ceiling or through the middle of a free sign's blocks. A
free sign is refused where a player or mob stands in its way; one against a block is not, as that block is past it.
Mobs find their way past a sign on a wall, as past a ladder, and round a free one, as round a pane. Nothing hangs on
a sign. As with panes, anything already inside a slab, as after an ender pearl, can walk out through it.

## Preview

Ruled by Identity on 2026-12-09. While a sign is held and aimed at a face in reach, an unlit outline shows where it
would go: the sign's edge and its block lines in the designer's block-line accent, thin, blended, depth-tested, at
about the game's block outline alpha, and the mount's metal outlined too, as the mount is what a player can't guess.
No ghost of the design, glow or pulse. Cells that refuse are dashed in REFUSED (dashes of 2/16 block), and then the
rest of the outline is dashed too. Aimed at glass, the outline is the glass blocks whole, with no metal.

## Acceptance criteria

- [x] Bracket, post and hanging mounts, each chosen by where the sign is placed, with a preview.
- [x] Flat on a floor or under a ceiling, free-standing on a base, and inside a glass block.
- [ ] Inside a glass pane.
- [x] Two-sided signs: the design drawn on the back, the light cast both ways.
- [x] Solid: walked into from either side, a sign stops the player; refused over a mob; mobs path round free signs.
