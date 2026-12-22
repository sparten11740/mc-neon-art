# F28 Clear acrylic backer and wire frame

Milestone: after v1 · Status: todo · Depends on: F15

Free signs (bracket, chains, post and base) glitch where their metal meets the tubes or the board. Real neon is held
in two ways, and players choose between them (Jan, 2026-12-22): glass neon in a thin black wire frame, clipped to the
tubes, and LED neon on a clear acrylic backer.

## Why the mounts glitch

The metal is the same for every design, whatever its tubes:

- On a board, rails and arms are exactly as thick as the two boards back to back, so their faces z-fight.
- Bracket plates, the post's socket and the base's plinth stand 2 to 3 pixels out from the middle. Tubes stand 0.5 to
  2.5 pixels off each board, so tubes near the bracket or the bottom middle run through the metal.
- Without a board, the tubes' axis lies in the blocks' middle, where the rails run. Tubes at a rail's height cross it,
  and elsewhere they float unattached.

## What the player gets

The designer's Board button becomes a backing menu: Board, Clear acrylic and None.

- **Clear acrylic** is a clear panel cut to the design's outline with a small margin, as custom LED neon is cut. The
  tubes sit on its front face. On a free mount, the mount holds the panel's edge and the tubes read reversed from
  behind, through the panel. On a wall, the panel stands off the wall on small stand-offs. It costs one glass pane
  per block of panel in survival.
- **None** on a free mount gets a thin black wire frame just outside the tubes' outline, clipped to the tubes, as a
  classic window sign is held. On a wall, the tubes sit on the wall as they do today.
- **Board** stays as it is. Its metal stays inside the boards' thickness, never level with their faces.

The metal for every backing is fitted to the design's tubes, never through them.

## Acceptance criteria

- [ ] Backing saved as `acrylic`. Existing designs load unchanged, and older Neon Art reads an acrylic design as
  having no backing.
- [ ] No metal box crosses a tube, and no metal face lies level with a board's, for every template on every free
  mount and every backing (a unit test over the templates).
- [ ] The acrylic panel follows the tubes' outline, drawn see-through with the glass, from both sides on a free mount.
  Its glow and Luminel light work as on a sign without a board.
- [ ] The wire frame and its clips are drawn on free mounts without a backing. Nothing floats.
- [ ] The backing menu, its hint and the bill (glass panes) in English and German.
- [ ] Played on 1.21.1 Fabric and 26.3 NeoForge, with and without Luminel: each backing on each mount, shot from
  front and back, and the frame cost of a wall of acrylic signs.

## Out of scope

- Signs inside glass panes (dropped from F15, Jan, 2026-12-22).
- Rectangular acrylic panels.
