# F13 English and German

Milestone: M3 · Status: done · Depends on: F05 to F12, F19 to F21

## Why

Every word the player reads is in a language file, so the mod can be translated; Jan reads German.

## Acceptance criteria

- [x] Every name, tooltip, screen label and hotbar message from `en_us.json`, none written in code. Besides its keys
  the designer draws only the player's own names, counts, clock times and a dash (14 Dec 2026).
- [x] `de_de.json` with every key; a unit test that both files have the same keys (`LangFilesTest`).
- [x] The designer fits in every language at the smallest screen a GUI scale gives, 320 × 240: the widest grid, 8 × 3,
  and the tallest, 4 × 6, inside its room, each hint clear of the buttons. Longer labels widen the left column, and
  longer hints add rows. Played by designer-languages (14 Dec 2026), the window set to 640 × 480 points by
  `neonart:window`: in English and German both grids sit at a pixel's scale of one under three hint rows; a German
  Cancel 36 letters long pushes the hint to 34 rows over the buttons, and the play fails.

Left for later: `neonart:window` is a harness control like Blockpilot's `option guiScale`, nothing of Neon Art's,
so other mods' plays could use it from Blockpilot. Like every play command it is in no released jar.

## Tests

- Unit: the two lang files hold the same keys, and every key the code names is in them.
- Played: designer-languages, the largest grids in English and German at GUI scales 1 to 4 and at 320 × 240.
