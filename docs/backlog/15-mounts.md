# F15 Mounts

Milestone: after v1 · Status: todo · Depends on: F14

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
the block's states stay as they are.

## Acceptance criteria

- [ ] Bracket, post and hanging mounts, each chosen by where the sign is placed, with a preview.
- [ ] Flat on a floor or under a ceiling, free-standing on a base, and inside a glass block or pane.
- [ ] Two-sided signs: the design drawn mirrored on the back, the light cast both ways.
