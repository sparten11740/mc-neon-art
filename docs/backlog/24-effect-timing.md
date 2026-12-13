# F24 Effect timing

Milestone: M2 · Status: done · Depends on: F09

## Why

Every tube of an effect runs in step with every other, in a sign and across signs. A sign can't write OPEN letter by
letter, blink two arrows in turn, ripple a pulse along a row, or run one tube slower than the rest.

## What the player gets

- **A delay per tube**: when its cycle runs, in twelfths of the cycle, from none to 11/12. A share of the cycle, not
  seconds, so tubes set apart stay apart at any speed and under another effect: two arrows half a cycle apart alternate
  as blinks and as pulses.
- **A speed per tube**: ½×, 1× or 2×, scaling every phase of its effect (write-on's hold and dark too; for flicker,
  how often it fails, never a stutter's ticks).
- Steady takes neither. Flicker takes speed only: each flickering tube already fails on its own, so a delay shows
  nothing.
- **Two buttons under the effect button**, showing the selected tubes' delay and speed and stepping them, a click
  forward and Shift-click back, for every selected tube as one change. Greyed, value kept, where the effect doesn't
  use one. New tubes take them as they take the effect. Icons: the delay a dial filled by its share, the speed a
  gauge's needle; the status line names each. Under 250 units high they share the effect's row, its icon alone.
- Set per tube with those buttons only, no tool on the board (Jan, 2026-12-11).

## Acceptance criteria

- [x] Delay and speed saved per tube, left out at none and 1×, so designs without them stay as they were; a speed's
  name an older version doesn't know loads 1×, a delay past 11 refuses the design. The largest design, with every tube
  at the longest delay and speed name, within `DesignCodecs.MOST_BYTES`.
- [x] Every client and the designer agree: a delayed, sped tube reads the game's clock as
  `floor-if-snapping(ticks) × speed − delay × cycle / 12`; a flickering tube reads it as it is, its speed changing
  how many spells stutter. Flicker and blink still change only at whole game ticks, at every speed, so a tube and its
  light snap together.
- [x] Tubes whose effect or timing differ never share a light, a halo's light or a glow picture; tubes alike in both
  still do. A steady tube's leftover timing splits nothing. (At full detail. Under the light cap, the coarser levels
  merge the nearest lights whatever their effect or timing, as they did across effects before F24.)
- [x] A sign buzzes once for each stutter seen at every speed.
- [x] Copying, moving, recoloring, lettering and every other edit of a tube keeps its timing.
- [x] Played on 1.21.1-fabric and 26.3-neoforge: four blink bars (plain, delayed 6/12, 2×, and plain again lowest, so
  a bar's place is not what tells them apart), each read lit or dull at phases that tell them apart, with screenshots;
  the effects play unchanged.

## Design

- `design/rules/Timing` (delay in twelfths, `Speed` by name) on `Tube`; `Animation` (effect and timing, timing
  dropped where the effect ignores it) is what the effects, lights, halos and the designer's raster compare and read.
- `Effects` takes an `Animation` and the game's ticks, and turns them into the effect's own clock in one place.
- Survival: no cost; a tube with an effect already costs a redstone dust.

## Known

- Library cards paint each tube at tick 0, so a blink delayed half a cycle shows dark there and a delayed pulse dim.
- A hand-edited delay past 11 refuses the whole design, so the sign loses it; reading it as none, as an unknown speed
  reads as normal, would keep the rest (closing review, 13 Dec 2026).
- A step of delay or speed on tubes timed differently sets them all from the last selected (closing review).

## Tests

- Unit: `DesignCodecsTest`, `TubeTest`, `EffectsTest`, `LightFitTest`, `HaloSharesTest`, `TubeMeshTest`,
  `RasterTest`, `EditorTest`, each with a negative control: equal timing still merges, a dropped timing fails.
- Played: `timing` in `tools/playtest.mjs`.
