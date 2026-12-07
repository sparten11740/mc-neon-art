# F08 Luminel lights

Milestone: M2 · Status: todo · Depends on: F04

## Why

Colored light on the walls is what no other neon sign mod has. With Luminel installed, a sign's tubes light the wall,
the floor and whoever stands in front in their own colors.

## What the player gets

With Luminel: each sign casts real light in its tubes' colors, a pink heart washing the wall pink and a blue arrow
blue beside it, standing in for the sign's game light so the floor doesn't read pale. Without Luminel, under a shader
pack Luminel leaves alone, or past Luminel's cap, the sign keeps its own glow (F04's halo) as before.

## Acceptance criteria

- [ ] Each sign casts at most 8 segment lights (4 for a 1×1), fitted to its tubes: grouped by color, each group's
  sampled path simplified to within half a block, close pieces running the same way merged, the longest kept first.
- [ ] Lights face out of the wall, stand in for the sign's game light, and reach as far as its light does.
- [ ] Lights kept by the sign's own keys (the sign, the color group, the piece), so editing one tube leaves the
  others' lights steady.
- [ ] Set every client tick from the block entity, not from the renderer; the group made for the client's level,
  leased, cleared when the sign goes; never for a contraption's level.
- [ ] The halo drawn over Luminel's light (`drawAfterLights`) into `frame.additiveBeforeTranslucents()` at alpha
  `1 - shownFor` where Luminel draws, and whole where it does not: that batch adds each quad as strongly as its alpha
  says, so as the light fades in and the halo out the two sum without a dip (Glowline's halos use the same batch).
- [ ] Nothing of Luminel loaded where it is not installed; a node built without its API leaves the integration out.

## Design

- `light/rules/LightFit`: pure: from a design's sampled tubes to at most N segments, each with its two ends, facing
  and color.
- `compat/luminel/client/LuminelLights`: entered by name where Luminel is loaded, as Glowline's `LuminelSink` is: one
  group per sign, `owner(MOD_ID).group(level).lease(10)`, keyed `set(Map)`.

## Tests

- Unit: `LightFitTest` (a straight tube is one light, a circle a few, two colors never share a light, the budget
  holds); `LuminelLightsTest` against Luminel's test kit (lights placed, kept by key across an edit, cleared when the
  sign goes, none while Luminel draws nothing).
- Played with Luminel's jar for the node: a pink and a blue sign side by side at night, screenshotted.
