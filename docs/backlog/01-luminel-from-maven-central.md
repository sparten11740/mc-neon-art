# F01 Luminel from Maven Central

Milestone: M0 foundation · Status: todo · Depends on: Luminel's API released to Maven Central (Jan)

## Why

Until `dev.luminel:luminel-api` is on Maven Central, only a machine with Luminel built into its local Maven repository
compiles the integration; CI and anyone else build jars without colored light.

## What the player gets

Nothing directly: every released jar carries the Luminel integration.

## Acceptance criteria

- [ ] `dev.luminel:luminel-api` and `luminel-api-testkit` at `luminel_api_version` (1.0.0-alpha.4 at this writing)
  resolve from `mavenCentral()` (checked by fetching
  `https://repo1.maven.org/maven2/dev/luminel/luminel-api/1.0.0-alpha.4/luminel-api-1.0.0-alpha.4.pom`).
- [ ] `integrations.gradle.kts` takes both from Maven Central; mavenLocal, the local-repository checks and
  `-Pneonart.requireLuminel` go.
- [ ] The integration and its tests compile on every node with an empty local Maven repository
  (`-Dmaven.repo.local=<empty dir>`).
- [ ] The released 1.0.0-alpha.4 is the one Neon Art was built against: it has `Light.standInShare`,
  `Light.standInBox` with `BlockBox`, `KeyedLightGroup.inSight`, and holds a lease under `/tick freeze` (sign-lit,
  sign-shared, sign-detail and billboard pass with it on every node); else `luminel_api_version` goes up to the release
  that does. A Luminel without the share or the box is refused as the integration is entered.

## Design

The Luminel session said on 2026-12-07 that Jan is about to release it; it was still 404 that evening. On 2026-12-08
it said Luminel stays on pre-releases: the share and the freeze hold are in 1.0.0-alpha.1 (API 1.0), and the 1.1.0
built before was a local test build.
