# Neon Art

![Neon Art](docs/branding/banner.png)

Neon signs you draw yourself, in real colored light. Bend tubes into curves, letters and shapes, and their glow
lights the walls around them in its own color through [Luminel](https://github.com/sparten11740/mc-luminel).

For Minecraft 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3 (Fabric and NeoForge). Nothing to play yet: the repository holds
the build, the checks and a mod that loads.

## Building

`./gradlew build` builds every node (`<minecraft>-<loader>`) and runs its GameTests; the jars land in `build/libs`.
The Luminel integration compiles only where `dev.luminel:luminel-api` is in the local Maven repository
(`./gradlew :luminel-api:publishToMavenLocal` in Luminel's repository).

The tools in `tools/` are run with Node 24. Most are short wrappers around
[mod-tooling](https://github.com/sparten11740/mod-tooling), which the mods share; run `pnpm install` once to fetch it.

- `generate_resources.mjs` writes `neonart/src/generated` and `neonart/src/gametest/generated`.
- `lint.mjs`, `commit-msg.mjs`: the pre-commit and commit-msg hooks run them.
- `gate.mjs`: the pre-push hook. It runs the generator, lint, the tools' tests, the build, `audit.mjs`, and
  `boot.mjs` when a push touches what loads.
- `audit.mjs`: each jar holds only its own loader's and version's classes and metadata.
- `boot.mjs`: each jar on a real dedicated server.
- `playtest.mjs`: plays a dev client through Blockpilot.
- `branding.mjs`: renders the mod's icon, its animated logo and its banner (`docs/branding`). The animation needs
  ffmpeg.

## License

Neon Art is licensed under the [PolyForm Perimeter License 1.0.1](LICENSE).
