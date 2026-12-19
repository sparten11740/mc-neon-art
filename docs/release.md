# Releasing Neon Art

## GitHub setup

Give the repository Actions secret `MOD_TOOLING_TOKEN` read access to the contents of
`sparten11740/mod-tooling`. The build uses it to install the revision pinned in `pnpm-lock.yaml`.

In the `release` environment, set `CURSEFORGE_TOKEN` as a secret and `CURSEFORGE_PROJECT_ID` as a variable.
To also publish the two 26.1.2 jars on Modrinth, set the secret `MODRINTH_TOKEN` and variable
`MODRINTH_PROJECT_ID` there.

## Prepare a version

1. Set `mod_version` in [neonart/gradle.properties](../neonart/gradle.properties). Add a section to
   [CHANGELOG.md](../CHANGELOG.md) with a heading like `## 1.0.0 (2026-12-19)`. The text up to the next version
   becomes the release notes on every platform. Commit both files.
2. For a stable release, run `./gradlew build` on that clean commit, then run `node tools/fixtures.mjs`.
   Commit the new files under `neonart/src/test/resources/fixtures/<version>/`. Later builds use these signs
   to test whether players can still load their designs. Keep earlier versions unchanged.
3. Push the release commit to `main`. Tag that commit with the version prefixed by `v` and push the tag.

## What the tag publishes

The [release workflow](../.github/workflows/release.yml) checks the tag, release notes and stable save examples.
It builds every jar, runs unit tests and GameTests, and checks the contents of each jar before uploading it.

| Version example | CurseForge | GitHub |
| --- | --- | --- |
| `1.1.0-alpha.1` | No upload | Prerelease |
| `1.1.0-beta.1` | Beta | Prerelease |
| `1.1.0` | Release | Release |

Each upload lists all the Minecraft versions and loaders tested with that jar. CurseForge lists Luminel as
required on every file and Fabric API as required on Fabric. Modrinth follows the same release types when enabled.

GitHub publishes the release with all jars after the uploads succeed. If an upload fails, check which files
arrived before choosing **Re-run failed jobs**. Repeating successful jobs can duplicate CurseForge files.
