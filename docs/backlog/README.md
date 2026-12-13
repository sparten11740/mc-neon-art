# Neon Art backlog

One file per feature, worked through from top to bottom. Each file says why the feature exists, what the player gets,
its acceptance criteria, the design and how it is tested. `docs/plan.md` holds the rules the code keeps; this folder is
the work.

## How to work through it

- Take the first feature whose status is `todo` and whose dependencies are `done`. Set it to `doing`.
- A feature is `done` when every acceptance criterion is ticked, `./gradlew build` passes on every node, the senior
  review of its commits has no open must-fix item, and what a player sees has been tried in a dev client (Blockpilot
  where it reaches, by hand otherwise; the feature file says what was not tried).
- Update the status here and in the feature file in the commit that finishes it. The commit body says what checked it.
- A feature found to need splitting gets a new file with the next free number; numbers are never reused.
- Every feature is built for all ten nodes at once: 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3 on NeoForge and Fabric.

## Milestones

**M0, foundation**

| ID | Feature | Status | Depends on |
|---|---|---|---|
| F00 | [Project setup](00-project-setup.md) | done | |
| F01 | [Luminel from Maven Central](01-luminel-from-maven-central.md) | todo | Luminel's release |

**M1, a sign you design and hang**

| ID | Feature | Status | Depends on |
|---|---|---|---|
| F02 | [Design model](02-design-model.md) | done | F00 |
| F03 | [Sign block and item](03-sign-block-and-item.md) | done | F02 |
| F04 | [Tubes in the world](04-tubes-in-the-world.md) | done | F03 |
| F05 | [The designer](05-designer.md) | done | F03 |
| F06 | [Shapes](06-shapes.md) | done | F05 |
| F07 | [Neon lettering](07-lettering.md) | done | F05 |
| F17 | [Editing a placed sign](17-editing-placed-signs.md) | done | F05 |

**M2, colored light**

| ID | Feature | Status | Depends on |
|---|---|---|---|
| F08 | [Luminel lights](08-luminel-lights.md) | done | F04 |
| F09 | [Effects](09-effects.md) | done | F04, F08 |
| F10 | [Light budget and detail](10-light-budget.md) | todo | F08 |
| F24 | [Effect timing](24-effect-timing.md) | done | F09 |

**M3, finish v1**

| ID | Feature | Status | Depends on |
|---|---|---|---|
| F11 | [Redstone](11-redstone.md) | done | F03 |
| F12 | [Saved designs](12-saved-designs.md) | done | F05 |
| F13 | [English and German](13-translations.md) | todo | F05 to F12, F19 to F21 |
| F14 | [Release v1](14-release-v1.md) | todo | F01 to F13, F17, F19 to F21 |
| F18 | [Signs in survival](18-survival.md) | done | F05, F17 |
| F19 | [Survival costs: the bill](19-survival-bill.md) | done | F18, F09 |
| F20 | [Paying for a sign](20-paying-for-signs.md) | done | F19, F17 |
| F21 | [Typing on the board and a Script style](21-board-typing-and-script.md) | done | F07 |
| F25 | [Copy, paste and duplicate](25-copy-paste-duplicate.md) | doing | F05 |
| F27 | [Lit hours](27-lit-hours.md) | doing | F11 |

### After v1

| ID | Feature | Status | Depends on |
|---|---|---|---|
| F15 | [Mounts](15-mounts.md) | todo | F14 |
| F16 | [Claims on Fabric](16-fabric-claims.md) | done | F03 |
| F22 | [More templates](22-more-templates.md) | todo | F12, F21 |
| F23 | [Sign frames](23-sign-frames.md) | todo | F06 |
| F26 | [Split words write on as one](26-split-words-write-on.md) | todo | F21, F09 |
