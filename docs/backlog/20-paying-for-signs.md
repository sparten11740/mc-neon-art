# F20 Paying for a sign

Milestone: M3 · Status: todo · Depends on: F19, F17

## Why

The bill (F19) is only shown until something takes it. Done takes it, and the server checks it, so a client cannot
hang a sign it has not paid for.

## What the player gets

In survival, Done takes the bill from the inventory, or is refused with a message naming what is missing, the sign
as it was. An edit of a placed sign takes what it adds and gives back what it takes away, never more than the sign
was paid for. Creative pays nothing, and a game rule makes signs free for a server.

## Acceptance criteria

- [ ] The server works out the bill from the design it receives, never the client's figure, and takes it all or
  nothing.
- [ ] A held blank sign pays its design's bill; a placed sign's edit pays what the edit adds; a saved design (F12)
  put on a blank sign pays in full.
- [ ] A sign keeps what was paid for it, item by item, on the server, and carries it as an item when taken down.
  An edit gives back what it takes away, up to that, into the inventory, dropped at the player's feet where it is
  full. In creative or with the game rule, nothing changes hands, and what was paid is cut to what the new design
  costs.
- [ ] Refused with what is missing; nothing taken, the design unchanged.
- [ ] Creative and the game rule pay nothing.

## Tests

- Unit: taking the bill from a stand-in inventory, all or nothing; what was paid after every kind of edit, never more
  than the design costs.
- Played: a survival player gathering, crafting and hanging a 1 × 1, a 3 × 1 and a 6 × 4 sign; Done refused with an
  item missing; an edit paying what it adds; an edit taking a tube away giving its glass back; a sign hung in
  creative and edited in survival giving nothing back; creative and the game rule paying nothing.
