# F00 Project setup

Milestone: M0 foundation · Status: done · Depends on: none

## Why

Neon Art is built the way Glowline is, so the same checks guard it from the first commit: one source tree for every
Minecraft version and loader, GameTests on every node, jars audited and booted on real servers, and hooks that stop
a bad commit or push.

## What the player gets

Nothing to play yet: a mod that loads on every node and says so.

## Acceptance criteria

- [x] A Stonecutter tree with Luminel's ten nodes, checked in for 1.21.1-neoforge.
- [x] Each loader's build, common build, version-tree script, Blockpilot in the client run, Luminel's API from the
  local Maven repository on every node.
- [x] GameTests on every node, a run that never plays failing the build.
- [x] Unit tests about the code itself: boundaries and rename rules.
- [x] Tools: generator, lint, commit-msg, gate, audit, boot, playtest (smoke checks); hooks; a build workflow run by
  hand only.

## Tests

Commit 09215d0: `./gradlew build` on every node; a failure planted in a GameTest failed both loaders' runs; audit;
every jar booted on its dedicated server (servers cloned from Glowline's cache, as Node has no network here). Not
tried: the playtest.
