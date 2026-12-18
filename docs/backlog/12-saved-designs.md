# F12 Saved designs

Milestone: M3 · Status: done · Depends on: F05

Players can reuse a logo on several buildings or carry a design from one world to another.

## Acceptance criteria

- [x] Sneak and use a Blank Neon Sign on a placed sign to copy its design. The server checks the request.
  In Survival, the copy costs the [full material bill](20-paying-for-signs.md).
- [x] **Save** stores a named design in `config/neonart/designs/`. **Open → Saved** shows previews and lets
  players load or delete designs. Skip damaged files and log the problem.
- [x] **Open → Templates** loads an editable copy. The library remembers the last tab and initially prefers
  Saved if the player has saved designs. The original ten templates and the [six additions](22-more-templates.md)
  bring the total to sixteen.

## Tests

Unit tests cover saving, loading, and skipping damaged files. GameTests check that copying fills a blank sign
and leaves an existing design alone. Client tests cover opening and placing templates and navigating the library
in English and German.

## Performance

A stress test with 64 tubes and roughly 80,000 crossings took 1.8 seconds to render the first library preview
on the render thread. Dragging the whole selection took about 0.13 seconds per tube for collision checks.
If real designs hit these limits, generate previews off the render thread and bound the work per drag.
