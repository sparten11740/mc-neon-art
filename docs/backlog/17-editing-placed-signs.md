# F17 Editing a placed sign

Milestone: M1 · Status: done · Depends on: F05

## Why

A sign on the wall is often a sign you want to fix: a color off, a tube a pixel too long. Taking it down to redraw
it in hand loses where it hung.

## What the player gets

Using a placed sign while sneaking with both hands empty (the game skips a block's use while sneaking with anything
in either hand) opens the designer (F05) on its design. Its size is fixed (take it down to change it). **Done** saves
the design into the sign on the wall; **Cancel** or Escape leaves it as it was, Escape asking first where anything
changed (F05).

## Acceptance criteria

- [x] Opened by a sneak-use with both hands empty, on any cell of the sign; the server opens an editing session
  (player, the sign's dimension and anchor, the design it opened on) as it handles the use, where the player may
  build there, telling them why not, and at most every 10 ticks.
- [x] The size picker shut: the sign's size fixed.
- [x] Done sends the design to the server, which handles it on the server thread and checks it: the codec's limits,
  the session it opened, the sign still there and still the one opened (its design unchanged since, so no other
  player's edit or sign is overwritten), the design of its size, the player still within reach of the nearest cell,
  `player.mayBuild()`, `level.mayInteract` and the loader's break check (which claim mods hook into), and the
  chunk's design budget (F03). A design the same as the sign's is ignored, and a player's edits are at least 10
  ticks apart. It then saves it, recomputing every cell's light. Anything else is ignored, the player told why over
  the hotbar where they could have met it.

## Design

- `net/DesignPackets`: `EditPlacedSign(design)`, for the session the server opened; its checks a pure rule beside
  `EditHeldSign`'s.
- The session kept on the server per player, closed when the screen closes, the player leaves, or a new one opens.
  The screen tells the server it closed: `EditPlacedSign` carries the design Done saved, or none.
- `OpenPlacedSign(design)`, server to client, through the platform's clientbound adapter.

## Tests

- Unit: the packet's check rule.
- GameTests: the handler saves a valid design, and ignores one from too far, with no session open, for a sign gone,
  changed by another player's edit saved first, replaced by another sign (of its size or another), of another
  size, past the chunk's budget, unchanged, or too soon after the last; a sneak-use too soon after the last opening
  opens nothing.
- Played: sneak-use a placed sign, recolor a tube, Done; screenshotted. Done from too far, and a sneak-use in
  adventure mode, each told why. `sign-edit` on all 10 nodes.
