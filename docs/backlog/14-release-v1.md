# F14 Release v1

The [release guide](../release.md) covers version tags, release notes, save compatibility and uploads.

## Release preparation

- [x] Adapt Glowline's release workflow. Use the same changelog section for CurseForge and GitHub.
- [x] Prepare the CurseForge listing and list Luminel as required.
- [x] Play the Fabric 1.20.1 and NeoForge 26.4 builds.
- [x] Keep a set of saved signs from every 1.0.0 build for future compatibility tests.

## After publication

- [ ] Finish the [lighting checks](01-luminel-from-maven-central.md) with and without Luminel.
  Run the client scenarios on each version and loader supported by Blockpilot.
- [ ] Compare the glow rendered with textures and with individual cells using Iris and a popular shader pack.
  Capture a screenshot. If the pack's eyes shader blends textures differently, switch to cells when Iris reports
  an active pack through its public `isShaderPackInUse` API.
- [x] Add screenshots to the README showing a street at night with Luminel, the designer, shapes, and lettering.
  `playtest.mjs gallery-designer gallery-street gallery-rooms` with Luminel takes them again.

The `glow-close` scenario checks Improved Transparency separately on the versions that support it.
