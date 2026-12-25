# F10 Light budget and level of detail

Milestone: M2 · Status: done · Depends on: F08

Luminel's default budget of 256 lights per frame includes blocks and entities. A street with 30 signs can
use 240 lights on its own. Neon Art reduces the number of lights when the renderer runs out of space.
It also simplifies the geometry of signs that appear small on screen.

## Acceptance criteria

- [x] Adjust each sign's light count to the available budget. Keep stable keys through merges and splits.
- [x] Fade each color of the halo by how much its lights show. Test at reduced detail with `halo-detail`. See
  [F08](08-luminel-lights.md).
- [x] Measure lights drawn and skipped, frame time, and mesh size with 30 signs visible. Use `sign-detail`
  and `/luminel owners`.
- [x] Limit mesh memory and simplify distant signs. Check the result with `far-detail` and `wall-cost`.
- [x] Compare lighting layouts on a 6 × 4 billboard and a lettering sign. Check the wall and floor for stripes
  and measure brightness changes as the player moves.
- [x] Preserve colored lighting when a sign has fewer lights than rows of blocks.
- [x] Share the cap out over the whole street, so standing still no sign changes its lights. Merge first where it
  shows least. Check with `sign-detail`, and with `glow-hold` that every glow stays with them.

## How light detail changes

Every ten client ticks `SignLights` hands `StreetDetail` all signs in the level. It works out how many lights each may
cast (8, 4, 2, or 1) so that together they fit, and each sign's `SignDetail` fades from one level to the other over 24
ticks, under separate keys, at most every 30 ticks. Under a kept key a light moved at once while the others faded, and
the wall flashed. Signs out of view take no room and turn only to fewer lights.

`MergeChange` works out how much each level changes the light on a white wall, as a length in blocks, at the worst
moment of the sign's effects. A change of hue counts threefold. One limit holds for the street: the largest change a
sign may make for each block it is away. `StreetDetail` picks the least limit at which the lights in view fit
Luminel's cap, less 16 for signs that are fading. While all fit, no sign merges, however far away it is. A merged sign
turns back once it is a quarter nearer. The limit falls only after a lower one would have done for 5 seconds.

The limit stops at 0.07 blocks of change per block away, 5% of the view's height, so near signs stay whole however
many there are. Past it, and where other mods' lights take part of the cap, Luminel leaves out the weakest lights: far
or dim signs go dark. Block lights such as torches rank below signs and take nothing. An earlier version measured how
many lights others took and merged signs to make room. That cost the near signs theirs, and trying for more brought
the switching back.

Before, each sign merged when its own lights were left out and tried for more on its own after a wait. On a crowded
street they kept pushing each other out. In a simulated street of 66 signs, with the camera still, signs changed their
lights 474 times in two minutes, and now never. The same holds for 132 signs, at a cap of 128 or 64, and with 250
other lights in view. In the game, with 64 signs, spots on the walls jumped by more than 10 of 255 221 times a minute,
and now never.

Distance counts, not the size on screen. Through a spyglass the game still counts everything in the normal view as
seen, so bringing out one sign's lights there would mean merging the others', and changing them back afterwards.

A few merged lights gather in one spot what eight spread along a tube. A spot is pale, as the sign's own color channel
is already full and the light can only raise the others. Behind a Hello 60 blocks off, two lights made a spot 36 of
255 brighter. So `DetailLevels.brightness` dims lights 15% each time their number halves, twice at most. The spot is
then 20 brighter, and the darkest place 20 darker instead of 11. Moving the lights off the wall instead lost all the
color, as Luminel fades surfaces behind a light that faces away from them.

`DetailLevels` builds the levels once per design.

- Minimize the total distance between paired lights. Count a pair of different colors as one block farther
  apart. In the alternating pink and blue rows test, four lights preserve two of each color.
- Merge nearly parallel segments along their centerline. If the sign boundary would cut that line too short,
  connect the farthest endpoints instead. This also handles segments at wider angles.
- Follow the animation of the part representing more tube length. Mix colors in proportion to length only
  when both parts light up in sync. A blinking tube merged into a steady one contributes no color.
- Assign uncovered lit cells to the nearest light's `standInBox`. Recalculate shares for each level.
  `countsAs` scales each light by the ratio of total full-detail shares to current shares, with a minimum of one.
  This compensates for the loss of direct light when several segments merge.

## Mesh budget

`SignMeshes` checks the cache once a second. It drops meshes beyond 64 blocks after five seconds out of view.
Nearby signs keep their meshes so turning around doesn't force a rebuild. When fine meshes exceed the 64 MiB
budget, the least recently drawn signs switch to roughly a quarter of their original quad count.

`TubeMesh.tubeAllowance` budgets 558 quads per block, up to 8,529 per sign, plus a frame allowance of seven
quads per edge pixel and 21 glow cells. Previously, a single-block design with 512 points used 9,816 quads
(0.60 MiB), and a chunk could hold about 95 of them.

`MeshDetail` uses projected size. At 1080p with a 70° field of view, the thresholds work out as follows.

| Detail | Screen pixels per design pixel | Approximate distance | Glow spacing |
| --- | --- | --- | --- |
| Plain | 0.75 or less | 64 blocks | 2 design pixels |
| Flat | 0.375 or less | 128 blocks | 4 design pixels |

`PlainQuads` replaces a tube with a band in its average color. It keeps bends at crossings with different
lighting. Plain curves use a tolerance of 0.4 pixels. Flat curves use the coarsest sampling. Signs regain finer
detail once the player moves a quarter closer. A spyglass always requests fine detail.

## Measurements and decisions

- **Street.** On 1.21.1, about 4,000 quads took 0.79 ms of a 25 ms frame within the original 64-block range.
  The 26.x measurement of 0.07 ms excludes deferred drawing. Extending visibility to the render distance
  motivated the simpler meshes.
- **Billboard.** Parallel rows varied by three luma units on the floor one block away and by zero at three
  blocks. The four proposed layouts (center, lower, two lights at 0.6, four at 0.25) produced jumps of 16–36
  luma units at the tested distances of 8, 16, and 32 blocks. One full-strength light per block row came
  within 0.4 units of the reference for rows and 13 for columns and letters.
- **Coverage.** A light on a row boundary covered two rows but produced less red on the floor (34 versus 55).
  Giving each light the entire board as a box brought the one-light rows test to 103–112% of the reference,
  compared with 133–160% for a center segment alone. Brightness still jumped 12–16 units for rows, 24 for
  columns, and 15 for letters. Under an awning, a single light reached only 35–36% of the reference.
- **Brightness.** The `copies` test established the scaling now handled by `countsAs`. At 32 blocks, two lights
  still produced changes of 2.4–3.5 units on columns and open boards due to placement. Four stayed below two
  on the street. Luminel uses each light's share when ranking it against the cap.
- **Trade-off.** On December 9, 2026, Jan chose to keep merging below one light per row and accept small
  brightness jumps. A proposed one-block limit on how far a merged light could move would have kept more
  lights active for little visible benefit.

## Follow-ups

### Color and timing

- At low detail, the barber pole's stripes can pulse together despite different delays. Chase, flicker, and
  Write-on can lose a matching light when tubes merge. On the Chase board, 50%, 75%, and 88% of the halo
  stayed at full strength at four, two, and one lights respectively. Investigate representing multiple timings.
- A merged segment casts one color across its length. Try Luminel's endpoint colors. Shader packs that mix in
  linear light can dim pink and blue by about 27%, or red and cyan by 57%. Nearly identical colors also
  compete for separate slots.
- With 100 or more lights of other mods in view, such as Glowline's, more far signs go dark than when each sign made
  room for them, and with blinking signs near the cut others may switch with them. Luminel ranks by the brightness a
  light has now. Ask it to rank by the effect's brightest instead.
- On a crowded street a sign on a ship of the Sable mod counts as far away, as its blocks are, and casts one light.
- A sign's lights fade into fewer or more without waiting for the new lights' shadows. Where many signs turn at once,
  as when the cap is lowered, their walls may dim by a sixth to a third for a few ticks. Try holding the fade's first
  step until Luminel shows the new lights, for 20 ticks at most.
- In `sign-lit-accent`, a short blue bar occupied its own cell and accounted for a third of the sign's light.
  At one light, the right wall turned pink. Wall brightness stayed within 10% (+8.5% on the left), while the
  strip below the bars brightened by about 15%. Weighting by share preserved the tint (#B942B8), but Jan
  preferred the dominant color. Try scaling intensity and position by tube length and avoiding distant pairs
  of the same color.
- Frames can consume half the slots, or seven to eight with two animated loops. At four lights, Open and Shop
  Frame can produce two overlapping diagonals. Pairing across corners broke the merge hierarchy and lost the
  lettering color at two lights. Consider a per-color and per-effect limit in `LightFit.chosen`.

### Coverage and performance

- Luminel can cover only part of a sign near the block cap or a window edge. Ask about grouping boxes without
  applying each light's share everywhere. For uncovered cells, try preferring a nearby light of the same color.
- In `boxed-lit`, nine bars covered seven cells while eight bars covered eight. The upper-right corner dropped
  to 24–37 luma from 45–54. Identify the missing cells before changing the assignment algorithm.
- `far-free` showed no back frame bleeding through the board at 300 blocks on 1.21.1 or 26.3. Skip the hidden
  frame to reduce work. Compare unlit tubes at noon before changing band transparency. Plain pink measured
  32 luma against 46–56 for fine. Avoid building a fine mesh first when a sign is already distant.
- On 1.21.11, third-party zoom can leave signs at low detail. Investigate exposing `GameRenderer.getFov`
  through an access widener.
- Flat signs use 13 times fewer quads but take about one eighth of the time (0.04 versus 0.33 ms on 1.21.1).
  Measure a town of 200 signs before a large server rollout. The estimate for 150–200 signs is 6–8 ms per
  frame. If distant signs exceed 2–3 ms, try batching or a frame budget that simplifies signs before hiding any.
  Test levers, schedules, blink, and pulse at a distance. Fly into town with an elytra to check for stuttering.
