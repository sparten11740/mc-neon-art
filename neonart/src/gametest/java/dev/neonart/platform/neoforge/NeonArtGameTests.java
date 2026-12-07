package dev.neonart.platform.neoforge;

import dev.neonart.NeonArt;
import dev.neonart.gametest.NeonArtTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
//? if <1.21.5 {
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?} else {
/*import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?}

/**
 * Neon Art's GameTests on NeoForge, run on its GameTest server, each standing in Neon Art's empty site. Up to 1.21.4
 * NeoForge finds them by their holder; from 1.21.5, where a GameTest is a test function and a test instance in the
 * game's registries, they are registered as each.
 */
//? if <1.21.5 {
@GameTestHolder(NeonArt.MOD_ID)
@PrefixGameTestTemplate(false)
//?} else
/*@EventBusSubscriber(modid = NeonArt.MOD_ID)*/
public final class NeonArtGameTests {
    private NeonArtGameTests() {
    }

    //? if <1.21.5 {
    @GameTest(template = NeonArtTests.SITE, timeoutTicks = NeonArtTests.MAX_TICKS)
    public static void all(GameTestHelper helper) {
        NeonArtTests.all(helper, FakePlayerFactory::getMinecraft);
    }
    //?} else {
    /*/^* The test's name, and its function's. ^/
    private static final ResourceLocation ALL_NAME = ResourceLocation.fromNamespaceAndPath(NeonArt.MOD_ID, "all");
    private static final ResourceKey<Consumer<GameTestHelper>> ALL =
        ResourceKey.create(Registries.TEST_FUNCTION, ALL_NAME);

    /^* Registers the test functions. ^/
    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, functions -> functions.register(ALL_NAME,
            helper -> NeonArtTests.all(helper, FakePlayerFactory::getMinecraft)));
    }

    /^* Registers a test for each function, in an environment that changes nothing, on the empty site. ^/
    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(ResourceLocation.fromNamespaceAndPath(NeonArt.MOD_ID, "plain"));
        var site = ResourceLocation.fromNamespaceAndPath(NeonArt.MOD_ID, NeonArtTests.SITE);
        event.registerTest(ALL_NAME, data -> new FunctionGameTestInstance(ALL, data),
            new TestData<>(environment, site, NeonArtTests.MAX_TICKS, 0, true));
    }
    *///?}
}
