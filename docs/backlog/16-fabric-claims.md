# F16 Claims on Fabric

Milestone: after v1 · Status: done · Depends on: F03

## Why

A sign covers up to 48 blocks from one click. On NeoForge every item use goes through its place event with a snapshot
of each block changed, so a claim mod sees every cell and rolls the sign back if any lies in a claim. Fabric API has no
such event: claim mods check the clicked block in `UseBlockCallback`, so a sign hung from outside a claim can reach up
to 7 cells into it. It replaces only air, replaceable blocks or water, which limits the harm, but a claim should hold.

## What the player gets

On Fabric with a claim mod, a sign that would cover a block of someone else's claim is refused with "You can't build
here", as on NeoForge.

## Acceptance criteria

- [x] Each cell checked through the Common Protection API, which most Fabric claim mods implement, where it is
  installed: entered by name, nothing of it loaded where it is not, and a node built without it leaves it out.
- [x] The same refusal and message as `level.mayInteract` failing.

## Design

- `SignPlacing.refusal` asks each cell of `sign/Claims` besides the game's own protection. Claims holds the checks of
  the claim mods heeded and answers yes where none is, as on NeoForge, whose place event already covers every cell.
- `compat/protection/CommonProtectionClaims` heeds the Common Protection API. `Compat`'s shared half enters it by name
  where `common-protection-api` is loaded, on servers and clients alike.
- A Fabric node's `common_protection_api` names the API it compiles against (1.0.0 on 1.21.x, 2.0.0 on 26.x, from
  Nucleoid's Maven repository); a node without it, as every NeoForge node, leaves the integration out.
- Out of scope: taking a sign down and editing it are still asked of the block broken and of the anchor, on both
  loaders, as for doors and beds. A sign across a claim's edge comes only from a player the claim lets build, or
  from a claim made over it.

## Tests

- GameTests on every Fabric node, with a make-believe claim registered through the API: a sign reaching into the claim
  is refused with `not_allowed` and kept; one beside it hangs.
- Played on Fabric with a claim mod (`claims`, with Flan on 26.3): a sign reaching into another player's claim from
  outside is refused; one wholly outside hangs.
