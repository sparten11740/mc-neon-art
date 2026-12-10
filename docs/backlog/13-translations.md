# F13 English and German

Milestone: M3 · Status: todo · Depends on: F05 to F12, F19 to F21

## Why

Every word the player reads is in a language file, so the mod can be translated; Jan reads German.

## Acceptance criteria

- [ ] Every name, tooltip, screen label and hotbar message from `en_us.json`, none written in code.
- [ ] `de_de.json` with every key; a unit test that both files have the same keys.
- [ ] The designer fits in every language at the smallest screen a GUI scale gives, 320 × 240: an 8 × 6 design's grid
  inside its room, each hint clear of the buttons. Longer labels widen the left column, and longer hints add rows;
  in English an 8 × 6 grid has 10 pixels to spare across, and a 6-block-tall one still fits under 6 hint rows, but
  not 7.

## Tests

- Unit: the two lang files hold the same keys, and every key the code names is in them.
- Played: designer-edit's scale check in German, and an 8 × 6 design at 320 × 240.
