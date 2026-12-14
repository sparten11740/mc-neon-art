# F27 Lit hours

Milestone: M3 · Status: done · Depends on: F11

## Why

Shop signs light at night or through opening hours. Wiring a daylight sensor to each sign is a chore, and a sensor
can't say "from 18:00 till 2:00".

## What the player gets

The designer's Lit button opens presets (Always, At night, In the evening, By day) beside a day dial: the 24 hours round
a ring, the lit hours an arc on it, its ends dragged, its middle dragged to slide it, a press setting an end, the wheel
over an end or the arrows with the keyboard's focus on it stepping it an hour, the time now marked. The presets stand
alone beside it (Jan, 2026-12-13: the On at and Off at rows looked like buttons but took no click). A hung sign lights
only within its hours, by the game's clock, and where redstone switches it as well, only when both say on. Where the day
stands still (the Nether, the End), the hours don't apply.

## Acceptance criteria

- [x] The hours kept in the design, all day by default, saved as `lit_hours`; older designs and hours that aren't
  hours of a day read as all day.
- [x] A hung sign switches at the hour within a second, its light following, its redstone setting still applying.
- [x] The dial: presets, drag, slide, a bare press, arrows and wheel, the time now; on every node.
- [x] Its words in English and German.
- [x] Played: the lit-hours play on 1.21.1 Fabric and 26.3 NeoForge.

## Tests

- Unit: `LitHoursTest`, `DayDialTest`, `DesignCodecsTest`, `MenuTest`.
- GameTests: a sign lit at night dark at noon and on at 19:00; at night and on while powered, lit only with the lever.
- Played: `lit-hours` picks At night, drags an end, steps the off end on the dial with the keyboard and the wheel,
  presses and slides, and saves the hours with Done.

## Known items

- Nothing in the world says why a sign is dark: the sign item's tooltip could name its hours and redstone setting.
- The noon tick reaches the sun's foot, the sun sits nearer the ring than the moon, and at noon the dot for now hides
  under the sun. Sunrise and sunset read only by their small arrows.
- A press just past an end's grip (6 units, about half an hour) begins a new arc.
- A focused option's ring comes within 2–3 px of the popup's edge.
- From the outcome review (2026-12-14): the wheel finds an end only over its small square, so most players will meet
  it by chance (the game designer: let the wheel anywhere on the ring step the nearer end, as a press does); the
  presets stop high, leaving the popup's lower right empty; a preset under the mouse barely lights while the one in
  force keeps its pink border.
