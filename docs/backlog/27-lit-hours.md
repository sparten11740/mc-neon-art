# F27 Lit hours

Milestone: M3 · Status: doing · Depends on: F11

## Why

Shop signs light at night or through opening hours. Wiring a daylight sensor to each sign is a chore, and a sensor
can't say "from 18:00 till 2:00".

## What the player gets

The designer's Lit button opens presets (Always, At night, In the evening, By day) beside a day dial: the 24 hours
round a ring, the lit hours an arc on it, its ends dragged, a press setting an end, the arrows or the wheel stepping
one an hour, the time now marked. A hung sign lights only within its hours, by the game's clock, and where redstone
switches it as well, only when both say on. Where the day stands still (the Nether, the End), the hours don't apply.

## Acceptance criteria

- [x] The hours kept in the design, all day by default, saved as `lit_hours`; older designs and hours that aren't
  hours of a day read as all day.
- [x] A hung sign switches at the hour within a second, its light following, its redstone setting still applying.
- [x] The dial: presets, drag, a bare press, arrows and wheel, the time now; on every node.
- [x] Its words in English and German.
- [x] Played: the lit-hours play on 1.21.1 Fabric and 26.3 NeoForge.

## Tests

- Unit: `LitHoursTest`, `DayDialTest`, `DesignCodecsTest`, `MenuTest`.
- GameTests: a sign lit at night dark at noon and on at 19:00; at night and on while powered, lit only with the lever.
- Played: `lit-hours` picks At night, drags and steps an end, presses and wheels, and saves the hours with Done.

## Known items

- While an end is dragged, the options On at and Off at show the hours saved, the dial's middle the hours dragged;
  they meet when it is let go.
