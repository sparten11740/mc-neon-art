# F12 Saved designs

Milestone: M3 · Status: done · Depends on: F05

## Why

A builder making a street wants the same logo on five buildings, and wants to keep a good sign for the next world.

## What the player gets

- **Copy**: using a blank Neon Sign on a placed sign while sneaking copies its design into the item.
- **Library**: Save in the designer keeps the design under a name, kept across worlds in `config/neonart/designs/`;
  Open lists them with their pictures under Saved; a design can be deleted.
- **Templates**: ten common signs come with the mod under the library's Templates tab, each lit with its effects:
  Open, Shop Frame, Arrow, Cocktail, Beer, Coffee, Pizza, Heart, Moon and Stars, Storm Cloud. A click opens a copy.
  The panel opens on the tab last picked; before one is, on Saved where something is saved.

## Acceptance criteria

- [x] Copy from a placed sign into a blank item, in survival too, server-checked.
- [x] Save, open and delete in the library; a broken file skipped with a log line, never a crash.
- [x] The templates, each opened and placed once, and the tabs played in English and German.

## Tests

- Unit: the library's file format round-trips; a broken file is skipped.
- GameTests: copying fills a blank item and leaves a designed item alone.
