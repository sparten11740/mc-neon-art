# F20 Paying for a sign

Milestone: M3 · Status: todo · Depends on: F19, F17

## Why

The bill (F19) is only shown until something takes it. Done takes it, and the server checks it, so a client cannot
hang a sign it has not paid for.

## What the player gets

In survival, Done takes the bill from the inventory, or is refused with a message naming what is missing, the sign
as it was. An edit of a placed sign takes only what it adds. Creative pays nothing, and a game rule makes signs free
for a server.

## Acceptance criteria

- [ ] The server works out the bill from the design it receives, never the client's figure, and takes it all or
  nothing.
- [ ] A held blank sign pays its design's bill; a placed sign's edit pays what the edit adds; a saved design (F12)
  put on a blank sign pays in full.
- [ ] Refused with what is missing; nothing taken, the design unchanged.
- [ ] Creative and the game rule pay nothing.

## Tests

- Unit: taking the bill from a stand-in inventory, all or nothing.
- Played: a survival player gathering, crafting and hanging a 1 × 1, a 3 × 1 and a 6 × 4 sign; Done refused with an
  item missing; an edit paying only what it adds; creative and the game rule paying nothing.
