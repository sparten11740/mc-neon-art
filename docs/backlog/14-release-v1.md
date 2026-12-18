# F14 Release v1

Milestone: M3 · Status: todo · Depends on: F01–F13, F17, F19–F21

Finish the [Luminel checks](01-luminel-from-maven-central.md) before release. Test each version and loader
with and without colored lighting.

## Acceptance criteria

- [ ] Adapt Glowline's `release.yml`. Validate the tag, generate release notes from `feat` and `fix` commit
  subjects, and require passing playtests on every node supported by Blockpilot.
- [ ] Compare the glow rendered with textures and with individual cells using Iris and a popular shader pack.
  Capture a screenshot. If the pack's eyes shader blends textures differently, switch to cells when Iris reports
  an active pack through its public `isShaderPackInUse` API.
- [ ] Freeze the save fixtures for every node. On a clean checkout of the release commit, run
  `./gradlew build` followed immediately by `node tools/fixtures.mjs`. Commit the fixtures so later GameTests
  can load them across loaders and on newer Minecraft versions.
- [ ] Add screenshots to the README showing a street at night with Luminel, the designer, shapes, and lettering.
- [ ] Prepare the listing with the subtitle “Neon Art: neon signs you draw yourself, in real colored light”.
  Recommend Luminel for every supported version and loader. Jan reserves the project slugs.
- [ ] Get Jan's approval after he plays the release candidate.

The `glow-close` scenario already checks the glow with Improved Transparency enabled on versions that support
it. The Iris comparison above covers shader packs separately.
