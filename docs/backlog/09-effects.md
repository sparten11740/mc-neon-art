# F09 Effects

Milestone: M2 · Status: done · Depends on: F04, F08

## Why

Real neon flickers when a tube is going, and signs blink and chase to catch the eye. Each tube having its own effect
lets a BAR sign stay steady while its cocktail glass blinks.

## What the player gets

An effect per tube in the designer, previewed live: **steady**, **flicker** (a failing tube, with an occasional
buzz), **blink** (on and off, once a second), **pulse** (breathing slowly), **chase** (light running along the tube)
and **write-on** (the tube lights from its start to its end, then holds and starts again). The tube's light follows
its effect.

## Acceptance criteria

- [x] Each effect drawn in the world and the designer's preview, from the game's clock so every client sees the same.
- [x] The light follows the effect: flicker and blink snap (smoothing off for their lights alone), pulse eases.
- [x] Flicker's buzz is quiet, rare, and only near the sign.
- [x] A sign switched off goes out with a failing buzz and a click, only near it, not one coming into sight off.
- [x] Effects are saved by name; a design from before F09 loads steady.
- [x] The largest design's bytes (`DesignCodecsTest`) measured with every tube on the effect with the longest saved
  name, and still within `DesignCodecs.MOST_BYTES`: names are written out in full, so a longer one grows every design.

## Design

- `effects/rules/Effects`: pure: an effect's brightness at a tick and, for chase and write-on, along the tube. A
  tube's seed is its sign's place and its index, so tubes flicker apart and every client alike.
- Drawn each frame from the sign's level's clock, its tick and the frame's share of the next added as doubles
  (`Brightness`, worked out once a tube but for chase and write-on): `TubeMesh` keeps each quad's tube and how far
  along it each corner lies; `SignDrawing` dims cores and glass (`TubeLook.dimmed`) and fades glow and halo
  (`TubeLook.faded`). The mesh is never rebuilt for an effect.
- Light: `LightFit` keeps tubes of different effects apart, and tubes apart where the effect differs by tube or along
  one (flicker, chase, write-on); each light's intensity is set each tick under its key, for the tick the frames after
  it draw (`EffectClock`: a ticker reads the clock before the tick moves it on), and an eased light for the tick
  after, as Luminel eases over the next tick. Flicker's and blink's lights are `smooth(false)` (Luminel
  1.0.0-alpha.1, per light).
- `SignBuzz` plays the buzz on the client, with its own player within 8 blocks, as a stutter of the sign's first
  flickering tube starts (`Effects.signBuzzes`), so a sign buzzes as rarely however many tubes flicker, and a sign
  going out as one it ticked switched on is off; the sounds are made by `tools/resources/sounds/buzz.mjs` and
  `out.mjs` from the hum and crackle in `synth.mjs`.
- The designer: an effect button under the board's; the `Raster` paints each tube as bright as it is now, and again
  at each tick only within the boxes of the tubes that look otherwise then.

## Tests

- Unit: `EffectsTest` (blink is on half the time, write-on reaches the end, flicker stays within its bounds and is the
  same for the same tick and tube, a sign buzzes as its first flickering tube), `BrightnessTest`, with the effect
  cases of `TubeMeshTest`, `SignDrawingTest`, `LightFitTest`,
  `HaloSharesTest`, `SignLightsTest`, `LuminelLightsTest`, `EditorTest`, `RasterTest` and `DesignCodecsTest`.
- Played, `effects`: six bars, one per effect, with the clock frozen and stepped. Blink is lit while on and dull
  while off, steady alike at both, and write-on half written. Then four frames over two seconds running. Sixteen
  flickering tubes buzz as one falls due near, and not 20 blocks off. `redstone`: a night sign switched off by its
  daylight sensor is heard going out 4 blocks before it, and not 20 off. The designer's effect button sets blink,
  repainted tick by tick. `effects-lit`: with Luminel, a blinking bar's light turns the wall pink and then leaves it
  unlit, lit and dark on the very tick its tube is.
