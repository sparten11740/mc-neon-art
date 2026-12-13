# F26 Split words write on as one

Milestone: after v1 · Status: todo · Depends on: F21, F09

## Why

Script welds a word's letters into one tube, and splits a run too long for a tube at the join nearest its middle
(F21). Each part then writes on by its own cycle, so a long word set to write-on writes both halves at once.

## What the player gets

A word split into tubes writes on as one, part after part, at one pace along the whole word, as it would in one tube.

## Acceptance criteria

- [ ] The parts of a split word write on in order and at one pace, the next starting where the last ends.
- [ ] Their chase runs on along the word the same way.
- [ ] Older designs read as before.

## Design

The design has no notion of a tube carrying on another: tubes are independent, each with its own effect, timing and
length. A tube would keep that it continues the one before it, saved with the design and set by Script's split; an
effect along tubes would take a run of them as one length. Moving, deleting or recoloring one part may need to break
the run. Whether such a run counts as one tube for redstone, the bill and the tube limits is asked of Jan (F21).

## Tests

- Unit: the run's parts' write-on fronts along the whole length; a design saved and read with a run; older designs.
- Played: a long Script word set to write-on, shot partway through.
