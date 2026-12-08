# F17 Editing a placed sign

Milestone: M1 · Status: done · Depends on: F05

## Why

A sign on the wall is often a sign you want to fix: a color off, a tube a pixel too long. Taking it down to redraw
it in hand loses where it hung.

## What the player gets

Using a placed sign while sneaking with both hands empty (the game skips a block's use while sneaking with anything
in either hand) opens the designer (F05) on its design. Its size is fixed (take it down to change it). **Done** saves
the design into the sign on the wall; **Cancel** or Escape leaves it as it was.

## Acceptance criteria

- [x] Opened by a sneak-use with both hands empty, on any cell of the sign; the server opens an editing session
  (player, anchor, size) as it handles the use.
- [x] The size picker shut: the sign's size fixed.
- [x] Done sends the design to the server, which handles it on the server thread and checks it: the codec's limits,
  the session it opened, the player still within reach of the nearest cell, the sign still there and the same size,
  `player.mayBuild()`, `level.mayInteract` and the loader's break check (which claim mods hook into), and the
  chunk's design budget (F03). A design the same as the sign's is ignored, and a player's edits are at least 10
  ticks apart. It then saves it, recomputing every cell's light. Anything else is ignored.

## Design

- `net/DesignPackets`: `EditPlacedSign(design)`, for the session the server opened; its checks a pure rule beside
  `EditHeldSign`'s.
- The session kept on the server per player, closed when the screen closes, the player leaves, or a new one opens.
  The screen tells the server it closed: `EditPlacedSign` carries the design Done saved, or none.
- `OpenPlacedSign(design)`, server to client, through the platform's clientbound adapter.

## Tests

- Unit: the packet's check rule.
- GameTests: the handler saves a valid design, and ignores one from too far, with no session open, for a sign gone,
  of another size, past the chunk's budget, unchanged, or too soon after the last.
- Played: sneak-use a placed sign, recolor a tube, Done; screenshotted. `sign-edit` on all 10 nodes.
