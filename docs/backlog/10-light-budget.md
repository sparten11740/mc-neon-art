# F10 Light budget and detail

Milestone: M2 · Status: done · Depends on: F08

## Why

Luminel draws at most 256 lights a frame, block and entity lights included. A street of signs at 8 lights each runs
into that. It's also where the case for area lights would show (docs/plan.md).

## What the player gets

A street of signs that stays lit: near signs in full detail, far ones with fewer, softer lights, with no popping as
the player walks.

## Acceptance criteria

- [x] A sign's detail follows the cap rather than distance: 8, 4, 2 or 1 lights, each fitted to an equal stretch of its
  tubes under a key of its own. Every 10 client ticks, nearest sign first, `why(key) == PAST_CAP` decides, for the
  lights `inSight(key)` says were in sight, a sign with none in sight let be (Luminel 1.0.0-alpha.2): two capped
  checks merge it in one jump (each merged light keeping the key of its part shown most); a quiet hold (40 to 70 ticks,
  jittered) probes it back up by halves, and a probe that loses merges back and doubles the hold, up to 640. Changes 30
  ticks apart, `now` in client ticks. `light/rules/SignDetail` is the controller, which Luminel's panel reviewed.
  `SignLights` runs one for each sign over `DetailLevels`, and it sets the sign's Luminel group.
- [x] The halo drawn per key at `HaloShares.strength(shown(key))`, so a far sign drawn whole keeps `KEEP` of its picture
  glow's halo, room allowing (F08). At fewer lights each glow quad fades with the nearest light of its kind cast,
  however far, where one of its kind lies within a block at the finest detail (`HaloShares`), as each level's lights
  stand in for every lit cell. So a board of one kind (one color, its effect alike tube by tube) cut to two lights or
  its last writes its halo at `KEEP` (none where it chases, flickers or writes on) once they show, and a glow picture at
  one strength is one quad. Played by halo-detail.
- [x] A dense street (30 signs in view) measured with `/luminel owners`: drawn, set aside, and frame time, written in
  the commit; and the tubes' own meshes measured on the same street (quads drawn each frame), with far signs drawn
  from a coarser mesh (fewer samples along each curve, fewer faces round each tube) if they cost frames. The play
  check sign-detail measures it. On 1.21.1 the signs cost 0.79 ms of a 25 ms frame, about 4,000 quads, so far signs
  kept their mesh while the game drew them to 64 blocks; drawn to the render distance since (04), they turn plainer
  as they show smaller (below). 26.x defers the draw, so its 0.07 ms leaves the draw out.
- [x] The client's meshes held to a budget: a mesh not drawn for a few seconds is dropped once its sign is past 64
  blocks (stamped each frame it is drawn, swept once a second), and their bytes held under a cap (about 64
  MiB, least recently drawn first, past which a sign is drawn from a mesh of a quarter of its quads), with a design's
  tubes held to 558 quads a block and 8,529 a sign (`TubeMesh.tubeAllowance`, what the most crowded block and the
  fullest sign drew while their glow shared the budget), so a single block cannot cost what a 6×4 does; besides, 7 a
  pixel of its edge and 21 glow cells, so a frame round a crowded sign keeps its style (F23). A mesh used to
  live as long as its block entity: a 1×1 of 512 points built 9,816 quads (0.60 MiB), and a chunk's budget held about
  95 of them. `SignMeshes` holds them so now. NeoForge draws only the signs in view, so
  a sign out of view keeps its mesh while in reach, and turning round pops none in.
- [x] Signs past the game's 64 blocks drawn plainer as they show smaller on the screen (`MeshDetail`,
  `TubeMesh.Detail`), so a street seen to the render distance costs about what it did to 64: each line of a tube one
  flat band in the mean of what fine shows across it, so the tone holds (`PlainQuads`), its ends cut flat, bends kept
  where tubes lit unalike cross; plain once a pixel of a design spans three quarters of a screen pixel (about 64
  blocks on a 1080-pixel window at 70 degrees), its glow two pixels apart, its curves sampled to 0.4 of a pixel;
  flat from three eighths (about 128), its glow four pixels apart, its curves at their coarsest; finer again only a
  quarter nearer, and at once. Fine through a spyglass. Played by far-detail and wall-cost.
- [x] A billboard play test: a 6×4 sign of many parallel tubes and a lettering sign on a wall, screenshotted near and
  far for each layout Luminel asks about (one light on the middle segment, one lower, two at a quarter and three
  quarters at 0.6, four at 0.25; pops at 8, 16 and 32 blocks), judged for stripes on the wall and floor. What it
  shows is told to the Luminel session. The play check billboard plays it, with one light through each block row
  added. Stripes don't show: tubes up a board ripple the floor by 3 luma a block out, none by three. Luminel's four
  layouts all pop, by 16 to 36 luma. A light stands in only for the cells it crosses, and its intensity stops at 1.
  So the board's other cells keep their warm game light and wash the pink out, or at 0.25 every cell is dimmed. One
  light per block row at full intensity matches the sign's own on a board of rows (0.4 luma), and comes within 13 on
  columns and lettering.
- [x] Below one light per block row, a sign's merged lights leave rows of cells to the game light, as the billboard
  shows, so a 6×4 cut to 2 or 1 washes out. A light along the edge between two rows stands in for both but lights as
  one (the billboard's edges layout: the floor leans 34 red against 55, pop 9 to 13), so one per row is the floor.
  Jan chose on 2026-12-09 to keep merging below it, so each far sign keeps some color, and to accept the pop left.
  Luminel 1.0.0-alpha.3 adds a light standing in for a box:
  the billboard's box1 and box2 give every light the sign's cells. That ends the wash: a rows board cut to one light
  reads 103 to 112% of its own (middle: 133 to 160%) and pops by 12 to 16 luma, half of middle's, though less red and
  dim under the awning (36%). Columns and lettering pop as before (about 24 and 15). A lit cell a sign's lights leave
  uncovered is now handed to the nearest light's own box, so keeping merging no longer washes out, and a sign whose
  finest lights miss a cell (large Script's loops) lights as its cells do, not as one cell. Known and intended, as
  Luminel said on 2026-12-08:
  - Luminel ranks a light by its share, so a light whose box holds other lights' cells ranks by its share of them, by
    length, and under the cap such a sign settles at fewer lights. A light at 0.5 is worth half a slot.
  - A merged light gives at most one light's worth of direct light, against the several of the sign's own, so the
    awning stays dim however it lies: boxv, one light upright through the middle, reads 35% as box1 does.
  - A light standing for several comes as `countsAs` in Luminel 1.0.0-alpha.5, decided on the copies check's numbers
    (copies of a merged light stacked at its point). Each level's lights count as the finest lights' shares over the
    level's, and light as their copies did. Two lights on columns and open boards still pop 2.4 to 3.5 at 32 blocks
    against the finest, from where they lie, not how much they light; four hold under 2 on the street.
  - Two near parallel lights merge down their middle, held inside the sign, or between their farthest ends where the
    border would cut that short. So a rows board at two lights lies on the row edges, unboxed.
  - Luminel's panel advised a limit on how far merged lights lie (measured: about 1 block from the farthest tube a
    light stands for). Jan declined it on 2026-12-09: the pop is too small to keep lights for. The hold against
    flapping is `SignDetail`'s doubling hold.
  - Colors, as Jan asked on 2026-12-13: each level pairs its lights nearest altogether, two colors counting a block
    farther apart (the panel's), so a color keeps its lights while that costs little: pink and blue rows in turn keep
    two lights of each at 4 (DetailLevelsTest). A pair of two colors casts both mixed by the tube each stands for, and
    is known by the part standing for more, whose effect it follows; a part not lit in step with that one (a blinking
    tube merged into a steady one) adds no color.

Open:
- A merged light keeps the kind of its heavier part, so the other part's kind can lose its last light while others
  remain, and its glow comes back whole. Colors now pair apart first; effects don't. A tube whose effect differs
  tube by tube (chase, flicker, write-on) is a kind of its own: the board of rows chasing keeps 50%, 75% and 88% of its
  glow whole at 4, 2 and 1 lights (all of it at 1 before). That needs a light to stand for several tubes' timings.
- Colors merged (panel, 2026-12-13): a pair of two colors merged across a sign casts one mix along it, where
  Luminel's colors along a light could run from one to the other; and a shader pack, mixing in linear light, reads a
  mix dimmer (pink and blue about 27%, red and cyan 57%). From the game designer: a short accent's light reaches as
  far and shines as brightly as a long tube's, a light's strength not growing with its length, so a sign mostly pink
  lights half its wall blue; and two near-identical colors count as two, each keeping a light.
- Measured in sign-lit-accent (outcome review, 2026-12-14): the blue bar, alone in its cell, stands in for that
  cell's light (share 1, a third of the sign's), so at one light the mix by length gives back that third as pink. Luma
  holds within 10% from 8 lights to 1 (the left wall +8.5%), but the strip just under the bars rises about 15%, and
  the wall's right half turns from blue to pink. Weighing the mix by share (#B942B8, mauve) keeps the 8-light tint;
  both designers kept the sign's main color, as Jan chose. The fix they point at: a light scaled by the tube it stands
  for. Also from the panel: a merged light placed by its parts' length, not their ends, and lights of one color far
  apart left unmerged.
- Luminel takes a joined box whole or none, but blocks no box holds one by one, so at its cap of lit blocks or a
  window's edge a sign whose lights have boxes of their own can be stood in for in part, a cell left warm beside pink
  ones, as a sign without boxes already can. Ask Luminel for a box that joins a group's blocks without its share
  counting there. A cell handed to the nearest light takes its color in the outer ring past that light's own reach,
  though another color's tube lights it; preferring the nearest light of the cell's own color would keep it.
- Frames (F23, rendering review, 14 Dec 2026): at 4 lights a framed sign's frame loop can pair into two lights on
  the same diagonal, corner to corner, as Open's and Shop Frame's do. Merging such a pair across the corners instead
  broke the rule that each level merges the pairs of the one before, and cost a framed word its own color at 2 lights,
  so it was taken back. A frame takes about half a sign's lights; a double frame with chase, flicker or write-on
  takes 7 or 8 of 8, its loops' timings differing. A cap per color and effect in `LightFit.chosen` would bound that.
- Seen in boxed-lit (outcome review, 13 Dec 2026): nine short bars on a 6x4 board stand in for 7 cells' light where
  eight stand in for 8, so a tube more lights the sign a little less, backwards though hard to see; and the nine's
  upper-right bars sit in a dim corner of its face (luma 24 to 37 against 45 to 54 on the eight's). Find which
  cells' light the nine's lights leave out before changing the handing.
- Far signs (rendering and code review, 14 Dec 2026): a free board sign draws its back frame too, its glow two pixels
  behind the front board; from 300 blocks far-free shows none of it through the board on 1.21.1 or 26.3, but skipping
  the frame turned away would halve its cost. A plainer tube's band shows the board's dark behind its rims, unlit,
  where fine's glass shows the wall: off by day on a sign without a board, its tubes go a little darker as it turns
  plain (luma 32 against 46 to 56, pink); a frame's line, about a pixel wide. Shoot one forced fine against plain at
  noon before changing it (the band drawn see-through, as the glass is). A far sign is built fine first, then plain
  once measured, twice the work arriving at a sign-dense street at 32 chunks; only the budget's coarse mesh needs the
  fine one measured. 1.21.11 keeps its field of view to itself, so another mod's zoom leaves far signs plain there (a
  spyglass's own turns them fine); an access widener for `GameRenderer.getFov` would read it.
- Far signs at a town's scale (game design review, 14 Dec 2026): flat, a sign draws 13 times fewer quads but costs
  only about 8 times less (0.04 ms against 0.33 on 1.21.1), so each sign's own cost leads; 150 to 200 signs in
  reach would add 6 to 8 ms a frame. Time a 200-sign town before a large server; past 2 to 3 ms for the far ones,
  draw them in one batch or hold them to a frame budget, flat first, never hidden. Play a plain and a flat sign
  switched and animated from afar (a lever, lit hours, blink, pulse), and flying into a town by elytra for a stutter
  as many turn finer at once.

## Tests

- Unit: the controller against a stand-in group: it merges after two capped checks, probes after its hold, backs
  off when a probe loses, and holds its changes 30 ticks apart.
- Played: the street and the billboard, on 1.21.1 NeoForge with Luminel.
