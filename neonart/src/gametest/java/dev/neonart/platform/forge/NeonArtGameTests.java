package dev.neonart.platform.forge;

import dev.neonart.NeonArt;
import dev.neonart.gametest.NeonArtTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Neon Art's GameTests on Forge, which finds them by their holder and runs them on its GameTest server, each standing
 * in Neon Art's empty site.
 */
@GameTestHolder(NeonArt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NeonArtGameTests {
    private NeonArtGameTests() {
    }

    @GameTest(template = NeonArtTests.SITE, timeoutTicks = NeonArtTests.MAX_TICKS)
    public static void all(GameTestHelper helper) {
        NeonArtTests.all(helper, FakePlayerFactory::getMinecraft);
    }
}
