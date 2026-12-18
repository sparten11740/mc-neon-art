# F26 Continuous animations for Script lettering

Milestone: after v1 · Status: todo · Depends on: F21, F09

[Script lettering](21-board-typing-and-script.md) joins letters into a single tube. When a word exceeds the
point limit, the designer splits it near the middle. Both halves currently start animating at the same time.
A player should see one stroke travel across the word.

## Acceptance criteria

- [ ] Write-on moves at a constant speed across the word. Each part starts when the previous part ends.
- [ ] Chase follows the same continuous path across tube boundaries.
- [ ] Existing designs load and animate as before.

## Proposed design

Store an optional flag on a tube to indicate that it continues the previous tube. Set it when Script splits
a word. Calculate animation progress over the combined length of the connected tubes. Each part still counts
separately toward the material cost and the 64-tube limit.

Decide when moving, deleting, or recoloring a part should break the connection.

## Tests

- Check animation progress on either side of a join, including parts of different lengths.
- Save and reload a split word. Also load a design saved before the flag existed.
- Capture a long Script word halfway through Write-on in a development client.
