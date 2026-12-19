# Developing Neon Art

See the [README](../README.md) for build instructions and the [backlog](backlog/README.md) for open work.
See the [release guide](release.md) for publication and the [v1 checklist](backlog/14-release-v1.md) for testing.

## Working in the repository

Stonecutter builds 16 jars from one source tree. Each build target is called a node, such as
`1.21.1-fabric`. See [settings.gradle.kts](../settings.gradle.kts) for the full list.
Build with Java 17 for 1.20.1, Java 21 for 1.21.x, and Java 25 for 26.x.

The Fabric jar for 26.1.2 also runs on 26.1 and 26.1.1. NeoForge changed its block break event in
26.1.2, so the two earlier versions share a separate 26.1.1 jar. Each shared jar lists the extra
releases in its node’s `gradle.properties` with the matching `fabric_api_version.<minecraft>` or
`neo_version.<minecraft>`. The server boot test checks every listed release.

Keep loader-specific code under `platform/`. Forge and NeoForge share code in `platform/forgelike/`. Use
the version tree for Minecraft API differences and keep shared code compatible with Java 17.
The layout follows Glowline. Bring over shared code only when a feature needs it. Switch Stonecutter back to
`1.21.1-neoforge` before committing. Use American English and keep documentation concise.

The developer tools require Node.js 24.2 or later, pnpm, and access to the private
[mod-tooling](https://github.com/sparten11740/mod-tooling) repository. Run `pnpm install --frozen-lockfile`
once. Gradle enables the hooks in `.githooks/` automatically.

| Task | Command |
| --- | --- |
| Regenerate mod and GameTest resources | `node tools/generate_resources.mjs` |
| Check formatting and code conventions | `node tools/lint.mjs` |
| List Blockpilot scenarios | `node tools/playtest.mjs --list` |
| Check packaged classes and metadata | `node tools/audit.mjs` |
| Start each jar on a dedicated server | `node tools/boot.mjs` |
| Run the pre-push checks on the current commit | `node tools/gate.mjs` |
| Render the icons and banner (ffmpeg required for animation) | `node tools/branding.mjs` |

The commit hooks run lint and check the commit message. The pre-push hook checks generated resources, runs lint,
tool tests, builds and GameTests, and audits the jars. It also starts dedicated servers when changes affect loading.

Before merging into `main`, all playtests must pass on both `1.21.1-fabric` and
`26.3-neoforge` at the candidate commit. Run with and without Luminel to cover both sets of scenarios.
Report the counts for each node and fix any failures. Record the checks in the commit body.

## Design and save compatibility

- The server owns the design stored in each sign's block entity and syncs it to clients. Clients submit edits
  through a custom packet. The server validates edits and calculates Survival costs.
- Keep existing saves readable across loaders for the same or a newer Minecraft version. New fields must be
  optional. Omit them when they have their default value.
- Both codecs enforce [design limits](../neonart/src/main/java/dev/neonart/design/rules/Limits.java).
  Tightening a limit can make a saved sign unreadable. Only increase limits, keeping the encoded size within
  12 KiB per design and 256 KiB per chunk.
- Each GameTest run saves and reloads all mounts and settings, then loads fixtures from previous releases.
  [F14](backlog/14-release-v1.md) explains how to freeze the fixtures for a release.
- At a crossing, the earlier tube bends behind the later one. The editor shows a gap and rejects overlapping
  glass, folds, and crossings below 30°. Keep those checks in the editor so older designs still load.

## Rendering and lighting

Neon Art draws the tubes and their glow. Luminel adds colored light to nearby surfaces. Keep Luminel optional,
client-only, and outside the Neon Art jar. Coordinate API changes with the Luminel session. Keep its repository
independent of Neon Art and leave edits there to that session.

- Accept any installed version in mod metadata. At runtime, `VersionFit` requires the exact alpha used to build
  Neon Art. For stable releases it accepts compatible versions up to the next breaking change. Log a warning on
  a mismatch and keep the sign's glow. The same glow works when `LuminelApi.drawing()` returns false.
- The emissive mesh and halo use no light slots. With Luminel, draw the halo through `drawAfterLights`.
  [F08](backlog/08-luminel-lights.md) explains how the halo blends with the light on the wall.
- Each sign uses up to eight segment lights, or four for a single block. Keep stable keys within each sign's
  light group. Update intensity each tick with `set()` and disable smoothing for blink and flicker.
- Luminel's frame budget includes block and entity lights. [F10](backlog/10-light-budget.md) explains how
  signs merge lights when the renderer hits its cap and gradually restore detail when space opens up.
  Mesh detail depends on screen size. Light detail depends on the available light budget.
- Use segment lights for v1. Revisit area lights if the billboard test shows stripes or a dense street exceeds
  the budget in `/luminel owners`.
