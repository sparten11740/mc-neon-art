# F21 Typing on the board and a Script style

Milestone: M3 · Status: doing · Depends on: F07

## Why

The Text tool's line is typed into a small field beside the grid and only seen where the mouse is. Typing on the
board itself, where the letters land, is how a sign maker works. And a neon sign's other classic hand is script:
slanted, joined-up letters, one tube for a word.

## What the player gets

- **Typing on the board**: with the Text tool, a click on the grid puts a caret there, in the next tube's color, and
  the letters show there lit as they are typed. Where they won't fit they are drawn unlit (a dashed outline), with
  the hint saying why. Backspace deletes, the arrows, Home and End move the caret, Enter starts a new line below.
  Size, style, color and thickness restyle the typing as it goes; effects start once it is placed. A click elsewhere
  on the grid, another tool, or Escape places it, one undo step. While it won't fit, Escape leaves it and says why,
  and a second Escape throws it away; another tool leaves it waiting, unlit, the hint saying it wasn't placed; Done
  asks before saving without it. Ctrl+Z while typing throws the typing away. The field beside the grid goes.
- **A Font menu** in the Text group (icon and word, as Effect): each style with a 9 × 9 sample letter as its icon.
- **Script**: an original 80s neon script, slanted about 12 to 15 degrees, lowercase about 55 to 60 % of the capitals'
  height, one tube for each word where the limits allow, restrained swashes on the capitals, i dots and t crosses as
  short tubes of their own. It has its own smallest height. A word too long for one tube is split at the low, short
  join nearest its middle, where a bender would black the tube out.

## Acceptance criteria

- [x] Every glyph of the Tube style reaches its lines exactly at every height from 6 to 32 pixels (flat where a
  diagonal meets a line), and keeps every dot from 6 to 40.
- [ ] Typing on the board as above, in every node's key and character events, and read out by the narrator as the
  field was. (Built; waiting on its play.)
- [ ] The Font menu, and Script with every lowercase and capital letter, the digits and the marks Tube has.
- [ ] Script looked over by a type designer panel at 12, 16 and 24 pixels before it ships, and by Identity.
- [ ] Script read cold: a fresh reviewer, not told the words, transcribes 20 or more words at 20 pixels, with on, oc,
  or, ot, vi, wn, br and st joins, every one right.
- [ ] The parts of a split word write on in order, as one word (or a backlog item, if not feasible yet).
- [ ] Played: typing, restyling and placing on the board, Escape and Ctrl+Z, both styles hung lit.

## Decided

- Script's smallest height is 20 pixels: below it the loops of e and l close to less than a tube's width.
- A letter joined from a high exit (after o, b, v, w, s) keeps the stroke that identifies it: high-entry forms.

## Open

- Whether the parts of a split word count as one tube for redstone (asked of Jan).
- **Deco**, tall narrow 1930s cinema capitals, is left for after Script.
