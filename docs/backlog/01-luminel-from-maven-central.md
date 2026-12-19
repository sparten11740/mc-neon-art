# F01 Build with Luminel from Maven Central

Milestone: M0 · Status: in progress

Every Neon Art jar includes support for colored lighting. Players can use Neon Art on its own or install
Luminel 1.x on the client. The remaining work is to test lighting in game on every supported version and loader.

## Build checks

- [x] Resolve the API and test kit from Maven Central at the version pinned in
  [gradle.properties](../../neonart/gradle.properties). Only tests need the test kit. Luminel supplies the API
  at runtime.
- [x] Remove Luminel's local Maven checks and `-Pneonart.requireLuminel`. Keep Blockpilot's local setup.
- [x] Check the published 1.0.0 API with `javap`. It includes `Light.smooth(boolean)`, `Light.intensity(float)`,
  `Light.standInShare(float)`, `Light.standInBox(BlockBox)`, and `KeyedLightGroup.inSight`.
- [x] Update the [build instructions](../../README.md#build-from-source).

## Verification

Build with an empty local Maven repository (`-Dmaven.repo.local=<empty-directory>`). Check that each jar
includes the integration and that the Luminel tests run. All 13 builds passed at `0d3bac4`. Each ran 737 unit tests,
including 18 Luminel tests.

- [ ] Run `sign-lit`, `sign-shared`, `sign-detail`, and `billboard` on every node with a released Luminel jar.
  Confirm that lights stay on during `/tick freeze` where the client clock can be frozen.

These four scenarios passed with Luminel 1.0.0 on both loaders for 1.21.1 and on NeoForge for 26.3.
They also passed with Luminel 1.2.2 on Forge for 1.20.1, Fabric for 1.21.1, NeoForge for 26.3,
and both loaders for 26.4.
On 1.20.1, Blockpilot freezes only the server. Skip checks that require a frozen client clock.

- [ ] Retest `glow-close` on Fabric 26.4 when a Luminel fix ships. With 1.2.2, enabling Improved Transparency
  while a light is active crashes the renderer. This also happens without Neon Art. Aim at a block, run
  `/luminel light red`, then enable Improved Transparency.
