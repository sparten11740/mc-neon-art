# F20 Paying for a sign

Milestone: M3 · Status: done · Depends on: F19, F17

## Why

The bill (F19) is only shown until something takes it. Done takes it, and the server checks it, so a client cannot
hang a sign it has not paid for.

## What the player gets

In survival, Done takes the bill from the inventory, or is refused with a message naming what is missing, the sign
as it was. An edit of a placed sign takes what it adds and gives back what it takes away. Creative pays nothing,
and a game rule makes signs free for a server.

## Acceptance criteria

- [x] The server works out the bill from the design it receives, never the client's figure, and takes it all or
  nothing.
- [x] A blank sign pays its design's bill in full, a saved design (F12) put on one too. Any sign carrying a design,
  held (taken down, or copied) or placed, pays and is given back its bill after less its bill before (F19), the
  design before read on the server, from the held item or the block entity (F17), never from the client.
- [x] An edit gives back what it takes away, however the sign was hung, into the inventory, dropped at the
  player's feet where it is full. In creative or with the game rule, nothing changes hands.
- [x] Refused with what is missing; nothing taken, the design unchanged. The drawing is kept: the designer opening on
  the same sign again brings it back, after any refusal, after closing it while Done waits on the bill, as the
  player goes to gather what it takes, and after the game closes it (the player dying, another screen taking its
  place); so neither a red bill nor a client's view of the inventory lagging the server's loses work.
- [x] Creative and the game rule pay nothing.
- [x] Done designs one sign of a stack held, which stays in the hand, the rest given back as they were, so a bill is
  always one sign's. Copying a hung sign's design into a blank one pays the design's bill in full, as a design drawn
  on a blank sign does; it keeps the blank stack in the hand and gives the copy.
- [x] The designer bills nothing where the game rule makes signs free, its client told as the player joins and as
  that changes; Done waits while the player lacks anything the bill takes.

## Design

- `survival/rules/Payment`: pure, all or nothing, against a purse by item name.
- `survival/PlayerPurse`: the inventory as that purse, every slot alike; the designer's bill counts through it too,
  so the client and the server count what a player carries alike.
- `designer/client/RefusedDrawing`: the drawing Done sent, kept once the server answers that it turned it down
  (`EditRefused`), closed while Done waits on the bill, or closed by the game (the player dying, another screen
  taking its place), for the next designer on the same hand or anchor while that sign holds what it held; forgotten
  out of any world.
- `survival/SignCosts`: who pays (not creative, nor where `/gamerule neonart:free_signs true`), paying, and telling
  each client whether signs are free where its player stands. The rule is registered through the platform: the
  game's registry of rules from 1.21.11, the loader's way before.

## Tests

- Unit: taking the bill from a stand-in inventory, all or nothing; giving back into a full one.
- GameTests: paying for held and placed edits, refusals, one sign of a stack, copying, creative.
- Played: a survival player gathering, crafting and hanging a 1 × 1, a 3 × 1 and a 6 × 4 sign; Done refused with an
  item missing; an edit paying what it adds; an edit taking a tube away giving its glass back; creative and the game
  rule paying nothing.
