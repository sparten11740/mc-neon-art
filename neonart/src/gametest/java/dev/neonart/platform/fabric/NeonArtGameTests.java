package dev.neonart.platform.fabric;

import dev.neonart.NeonArt;
import dev.neonart.gametest.NeonArtTests;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.gametest.framework.GameTestHelper;
//? if <1.21.5 {
import net.minecraft.gametest.framework.GameTest;
//?} else
/*import net.fabricmc.fabric.api.gametest.v1.GameTest;*/

/**
 * Neon Art's GameTests on Fabric, the {@code fabric-gametest} entry point of the GameTest mod's fabric.mod.json, run on
 * Fabric API's GameTest server, each standing in Neon Art's empty site.
 */
public final class NeonArtGameTests {
    //? if <1.21.5 {
    @GameTest(template = NeonArt.MOD_ID + ":" + NeonArtTests.SITE, timeoutTicks = NeonArtTests.MAX_TICKS)
    //?} else
    /*@GameTest(structure = NeonArt.MOD_ID + ":" + NeonArtTests.SITE, maxTicks = NeonArtTests.MAX_TICKS)*/
    public void all(GameTestHelper helper) {
        NeonArtTests.all(helper, FakePlayer::get);
    }
}
