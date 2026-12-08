# F18 Signs in survival

Milestone: M3 · Status: done · Depends on: F05, F17

## Why

In survival today one blank Neon Sign (three glass panes over a copper ingot, redstone dust and glowstone dust)
becomes any design: a single block or a 6 × 4 billboard of 64 tubes in any colors, for the same price. Big signs
are free and there is nothing to gather for them. A survival player should work up to a large sign, as to anything
else.

## What the player gets

Picked with Jan on 2026-12-08: a sign costs its size, its tubes, its colors, its board and its effects, shown in the
designer as it is drawn and taken from the inventory as Done saves.

- Size: the blank sign held covers the first block; each block more costs a copper ingot.
- Tubes: a glass pane for each block of tube, all of a sign's tubes together, rounded up, whatever their thickness.
- Colors: a dye for each color used, the dye nearest it.
- Board: a black concrete for each block it covers.
- Effects: a redstone dust for each tube that is not steady.
- Anything may be drawn: the bill names what is missing, and Done waits until the player carries it.
- An edit (F17) pays for what it adds and gives back what it takes away, changed by Jan the same day. A sign keeps
  what was paid for it and never gives back more: one hung in creative, or with costs off, gives nothing back. A sign
  taken down drops with its design and what was paid for it, nothing lost. A saved design (F12) put on a blank sign
  pays in full.
- Creative is free, and a game rule turns the costs off for a server. Every cost is checked on the server.

Built as F19 (the bill) and F20 (paying for a sign).

## Weighed and left

- Size alone, or tubes and colors alone: the one leaves a busy sign as cheap as an empty one, the other a huge sign
  with one short tube.
- A blank sign for each block: a 6 × 4 billboard would take 24 copper, 24 redstone and 24 glowstone dust, too dear.
- A tube-bending workstation, or the crafting grid: a new block and screen on every node, or no way to charge for
  tubes and colors.
- Only what the player can pay for drawable: no planning a big sign before gathering for it.
- Nothing back for what an edit takes away, picked first: it made trying a change on a hung sign cost for good.
- Full price for every edit: editing should not punish.
- Refunds without a record of what was paid: a sign hung in creative could be edited in survival into free items.
- Bold tubes costing more glass: a busier bill for little.

## Acceptance criteria

- [x] The options written up with their trade-offs, one picked with Jan and recorded here.
- [x] The picked way split into features with the next free numbers, each with its recipes, costs and play tests (a
  survival player gathering, crafting and hanging a sign of each size).
