# F10 Light budget and detail

Milestone: M2 · Status: todo · Depends on: F08

## Why

Luminel draws at most 256 lights a frame, block and entity lights included. A street of signs at 8 lights each runs
into that. It's also where the case for area lights would show (docs/plan.md).

## What the player gets

A street of signs that stays lit: near signs in full detail, far ones with fewer, softer lights, with no popping as
the player walks.

## Acceptance criteria

- [ ] A sign's light count falls with distance (8, then 4, then 2, then 1), with hysteresis so walking back and forth
  at a boundary doesn't swap lights; its fitted lights for each count kept by keys of their own.
- [ ] A dense street (30 signs in view) measured with `/luminel owners`: drawn, set aside, and frame time, written in
  the commit; and the tubes' own meshes measured on the same street (quads drawn each frame), with far signs drawn
  from a coarser mesh (fewer samples along each curve, fewer faces round each tube) if they cost frames.
- [ ] A billboard play test: a 6×4 sign of many parallel tubes on a wall, screenshotted near and far, judged for
  stripes on the wall and floor. What it shows is told to the Luminel session.

## Tests

- Unit: the detail picked by distance, with its hysteresis.
- Played: the street and the billboard, on 1.21.1 NeoForge with Luminel.
