# F21 Typing on the board and a Script style

Milestone: M3 · Status: done · Depends on: F07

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
  Capitals (the Tube style) and Script; picking a font whose smallest height is above the line's raises it, and
  the other font brings the asked height back.
- **Script**: Hershey Script 1, an open-source single-line font, converted by tools/resources/fonts.mjs and bent
  into tubes at any height from 24 pixels (StrokeFont). Strokes are welded into one tube where they meet, as the
  font joins a word's letters; i dots and t crosses are tubes of their own. A run too long for a tube is split at the
  join nearest its middle.

## Acceptance criteria

- [x] Every glyph of the Tube style reaches its lines exactly at every height from 6 to 32 pixels (flat where a
  diagonal meets a line), and keeps every dot from 6 to 40.
- [x] Typing on the board as above, in every node's key and character events, and read out by the narrator as the
  field was. Played by lettering on 1.21.1 on both loaders, 1.21.11-neoforge, 26.1.2-fabric and 26.3-neoforge (13 Dec
  2026): "open" typed, the caret moved back, and "Typed: open. Caret after 3 of 4 characters" said once it paused.
- [x] The Font menu, and Script with every lowercase and capital letter, the digits and the marks Tube has.
- [x] Script accepted by Identity at 24 pixels on offline renders of the runtime's strokes (in-game shots to follow).
- [x] Script read cold at 24 pixels: three fresh readers, 20 made-up words with on, oc, or, ot, rn, nm, vi, wn, br
  and st joins: 20, 20 and 19 right once a j at a line's start was fixed (64118f0).
- [x] The parts of a split word write on in order, as one word (or a backlog item, if not feasible yet): F26, as tubes
  carry no run between them yet (13 Dec 2026).
- [x] Played: typing, restyling and placing on the board, Escape and Ctrl+Z, both styles hung lit: lettering, on the
  five nodes above (13 Dec 2026), Script's "Bar" hung lit beside Capitals' OPEN and JOE'S BAR.

## Decided

- Script is an open-source font, never hand-drawn glyphs (Jan, 2026-12-10); its smallest height is 24 pixels.
- The Tube style is named Capitals in the menu (Blockschrift / Schreibschrift in German), as Identity ruled.
- The parts of a split word are tubes of their own for the bill and the 64-tube limit (Jan, 2026-12-14).

## Open

- **Deco**, tall narrow 1930s cinema capitals, is left for after Script.
- A refused letter running off the grid's bottom or left shows only its dashed box: Lettering drops a glyph (a whole
  joined run in Script) with any point below 0, so nothing is left to outline. Build it shifted onto the grid and
  outline it moved back. The fitting's hint wording, a notice once letters are fitted, and the hint in the refusal's
  color wait for their lang strings.
- Script on a sign too short for its capitals says nothing until a capital is refused (game and visual designers,
  2026-12-13): lowercase fits one block, so the empty board's hint stays "Click the grid and type". Say before
  typing that capitals need a taller sign, and add "or make the sign taller" where the smallest Script is refused;
  name the clash plainly ("your text overlaps tubes already there"). These wait for their lang strings.
- A refused letter's caret stays solid in the tube's color; only the stub of a caret wholly past the board is dashed,
  and no play shows that stub yet.
