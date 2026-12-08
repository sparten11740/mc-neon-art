# F12 Saved designs

Milestone: M3 · Status: todo · Depends on: F05

## Why

A builder making a street wants the same logo on five buildings, and wants to keep a good sign for the next world.

## What the player gets

- **Copy**: using a blank Neon Sign on a placed sign while sneaking copies its design into the item.
- **Library**: Save in the designer keeps the design under a name, kept across worlds in `config/neonart/designs/`;
  Open lists them with their pictures; a design can be deleted. A few designs come with the mod as examples (OPEN, a
  heart, a cocktail glass, an arrow, a shop frame, a framed star), listed first.

## Acceptance criteria

- [x] Copy from a placed sign into a blank item, in survival too, server-checked.
- [x] Save, open and delete in the library; a broken file skipped with a log line, never a crash.
- [x] The example designs, each opened and placed once.

## Tests

- Unit: the library's file format round-trips; a broken file is skipped.
- GameTests: copying fills a blank item and leaves a designed item alone.
