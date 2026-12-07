# F09 Effects

Milestone: M2 · Status: todo · Depends on: F04, F08

## Why

Real neon flickers when a tube is going, and signs blink and chase to catch the eye. Each tube having its own effect
lets a BAR sign stay steady while its cocktail glass blinks.

## What the player gets

An effect per tube in the designer, previewed live: **steady**, **flicker** (a failing tube, with an occasional
buzz), **blink** (on and off, once a second), **pulse** (breathing slowly), **chase** (light running along the tube)
and **write-on** (the tube lights from its start to its end, then holds and starts again). The tube's light follows
its effect.

## Acceptance criteria

- [ ] Each effect drawn in the world and the designer's preview, from the game's clock so every client sees the same.
- [ ] The light follows the effect: flicker and blink snap (a group with smoothing off), pulse eases.
- [ ] Flicker's buzz is quiet, rare, and only near the sign.
- [ ] Effects are saved by name; a design from before F09 loads steady.
- [ ] The largest design's bytes (`DesignCodecsTest`) measured with every tube on the effect with the longest saved
  name, and still within `DesignCodecs.MOST_BYTES`: names are written out in full, so a longer one grows every design.

## Design

- `effects/rules/Effects`: pure: an effect's brightness at a tick and, for chase and write-on, along the tube.

## Tests

- Unit: `EffectsTest` (blink is on half the time, write-on reaches the end, flicker stays within its bounds and is the
  same for the same tick and tube).
- Played: each effect watched for a few seconds in the world and the designer.
