# F11 Redstone

Milestone: M3 · Status: todo · Depends on: F03

## Why

Shop signs switch on at night and off by day; a builder wires them to a daylight sensor or a lever.

## What the player gets

A sign with a redstone signal at any of its blocks is switched off, or, set the other way in the designer, switched
on only while powered (the default: always on, whatever the signal). Switched off, its tubes show as dark glass and
it gives no light.

## Acceptance criteria

- [ ] The setting saved in the design: always on, on while powered, off while powered.
- [ ] Power at any cell of the sign counts; the sign updates within a tick of the signal changing.
- [ ] Switched off: dark tubes, no game light, no Luminel light.

## Tests

- GameTests: a lever beside one cell switches a 2×2 sign on and off, its light level following.
- Played: a sign on a daylight sensor across a day.
