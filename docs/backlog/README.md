# Neon Art backlog

## Release checks

- [F01 · Luminel](01-luminel-from-maven-central.md) tracks in-game lighting tests across versions and loaders.
- [F14 · Release v1](14-release-v1.md) covers the release and follow-up checks with shader packs.

## After v1

- **[F31 · Glow under shader packs](31-shader-packs.md)** shipped in 1.2.1. Left: a look at Photon on Windows.
- **[F29 · Distant signs as pictures](29-distant-signs-as-pictures.md)** has its main cost gone: animated glow is
  drawn from pictures now. Left: the same from 26.4, and distant signs as pictures only if they still cost frames.
- **[F26 · Continuous animations for Script](26-split-words-write-on.md)** is ready to start. When a long word
  spans multiple tubes, Write-on and Chase should follow the word from start to finish.

## Follow-ups

These notes track known limitations and possible improvements to existing features.

- [Lighting and halo performance](08-luminel-lights.md#follow-ups) and
  [light budgets, color mixing, and distant signs](10-light-budget.md#follow-ups)
- [Library and editor performance on complex signs](12-saved-designs.md#performance)
- [Text placement and font ideas](21-board-typing-and-script.md#open) and
  [template ideas](22-more-templates.md#ideas)
- [Animation timing](24-effect-timing.md#known), [the hours dial](27-lit-hours.md#known-items) and
  [pixel signs](30-pixel-signs.md#known-items)
- [Sharp bends of a tube](04-tubes-in-the-world.md#open), [the placing preview](15-mounts.md#open) and
  [signs on windows](32-signs-on-windows.md#known-items)

## Completed features

Each feature file records its original scope, decisions, and test results. Later features may extend that behavior.

### Project and world integration

- [F00 · Project setup](00-project-setup.md)
- [F02 · Design format and limits](02-design-model.md)
- [F03 · Sign block and item](03-sign-block-and-item.md)
- [F11 · Redstone](11-redstone.md)
- [F15 · Mounts](15-mounts.md)
- [F32 · Signs on windows](32-signs-on-windows.md)
- [F28 · Clear acrylic backer and wire frame](28-acrylic-and-wire-frame.md)
- [F16 · Claim protection on Fabric](16-fabric-claims.md)
- [F27 · Lit hours](27-lit-hours.md)

### Designer

- [F05 · Designer](05-designer.md)
- [F06 · Shapes](06-shapes.md)
- [F07 · Lettering](07-lettering.md)
- [F12 · Saved designs](12-saved-designs.md)
- [F13 · English and German translations](13-translations.md)
- [F17 · Editing placed signs](17-editing-placed-signs.md)
- [F21 · Typing on the board and Script lettering](21-board-typing-and-script.md)
- [F22 · Additional templates](22-more-templates.md)
- [F23 · Frames](23-sign-frames.md)
- [F25 · Copy, paste, and duplicate](25-copy-paste-duplicate.md)

### Rendering and animation

- [F04 · Rendering tubes](04-tubes-in-the-world.md)
- [F08 · Luminel integration](08-luminel-lights.md)
- [F09 · Effects](09-effects.md)
- [F30 · Pixel signs](30-pixel-signs.md)
- [F10 · Light budget and level of detail](10-light-budget.md)
- [F24 · Effect timing](24-effect-timing.md)

### Survival

- [F18 · Survival design decisions](18-survival.md)
- [F19 · Material costs](19-survival-bill.md)
- [F20 · Payments and refunds](20-paying-for-signs.md)

## Working on a feature

Take the first to-do item whose dependencies are complete. Mark it in progress here and in the feature file.
Give new features the next unused number. Keep existing IDs and filenames stable because the code links to them.

Mark a feature complete when all acceptance criteria pass, `./gradlew build` succeeds on every node, and senior
review has no outstanding must-fix issues. Try player-facing changes in a development client using Blockpilot or
manual checks. Record any gaps in the feature file. Update both documents in the finishing commit and summarize
verification in its message. Follow the [development guide](../plan.md) before merging.
