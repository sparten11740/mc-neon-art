# F01 Luminel from Maven Central

Milestone: M0 foundation · Status: todo · Depends on: Luminel's API released to Maven Central (Jan)

## Why

Until `dev.luminel:luminel-api` is on Maven Central, only a machine with Luminel built into its local Maven repository
compiles the integration; CI and anyone else build jars without colored light.

## What the player gets

Nothing directly: every released jar carries the Luminel integration.

## Acceptance criteria

- [ ] `dev.luminel:luminel-api:0.2.0-alpha.1` and `luminel-api-testkit` resolve from `mavenCentral()` (checked by
  fetching `https://repo1.maven.org/maven2/dev/luminel/luminel-api/0.2.0-alpha.1/luminel-api-0.2.0-alpha.1.pom`).
- [ ] `integrations.gradle.kts` takes both from Maven Central; mavenLocal, the local-repository checks and
  `-Pneonart.requireLuminel` go.
- [ ] The integration and its tests compile on every node with an empty local Maven repository
  (`-Dmaven.repo.local=<empty dir>`).

## Design

The Luminel session said on 2026-12-07 that Jan is about to release it; it was still 404 that evening.
