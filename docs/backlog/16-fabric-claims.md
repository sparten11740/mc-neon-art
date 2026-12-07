# F16 Claims on Fabric

Milestone: after v1 · Status: todo · Depends on: F03

## Why

A sign covers up to 48 blocks from one click. On NeoForge every item use goes through its place event with a snapshot
of each block changed, so a claim mod sees every cell and rolls the sign back if any lies in a claim. Fabric API has no
such event: claim mods check the clicked block in `UseBlockCallback`, so a sign hung from outside a claim can reach up
to 7 cells into it. It replaces only air, replaceable blocks or water, which limits the harm, but a claim should hold.

## What the player gets

On Fabric with a claim mod, a sign that would cover a block of someone else's claim is refused with "You can't build
here", as on NeoForge.

## Acceptance criteria

- [ ] Each cell checked through the Common Protection API, which most Fabric claim mods implement, where it is
  installed: entered by name, nothing of it loaded where it is not, and a node built without it leaves it out.
- [ ] The same refusal and message as `level.mayInteract` failing.

## Design

- `compat/protection/` on Fabric, asked from `SignPlacing.refusal` through the platform (NeoForge answers yes: its
  place event covers it).

## Tests

- Played on Fabric with a claim mod: a sign reaching into a claim from outside is refused; one wholly outside hangs.
