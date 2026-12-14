package dev.neonart.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.neonart.NeonArt;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.5
/*import net.minecraft.network.chat.Component;*/

/**
 * Neon Art's GameTests, the same on every node. Each loader's glue ({@code NeonArtGameTests} in
 * {@code dev.neonart.platform.<loader>}, in this source set too) hands the game one GameTest, {@link #all}, the way its
 * Minecraft version runs GameTests; it plays every test of {@link #TESTS}, each on a freshly cleared site, and fails
 * saying each that failed. A test added there runs on every node with no glue changed. They run on a headless GameTest
 * server, so they also show that nothing of the client's loads on a dedicated server. This source set never reaches
 * the jar.
 */
public final class NeonArtTests {
    /** The empty site the GameTest stands in, in Neon Art's namespace: tools/generate_resources.mjs writes it. */
    public static final String SITE = "empty";
    /** The site's far corner, from its near one, in blocks, from the size the generator writes beside it. */
    private static final BlockPos SITE_FAR_CORNER = siteFarCorner();
    /** How long the GameTest may run before it fails, in ticks. */
    public static final int MAX_TICKS = 100;
    /** The system property naming the file at which the tests leave word that they played. */
    private static final String PLAYED = "neonart.played";
    /**
     * The most characters of a failure the GameTest says, which the game writes on a book's page by the test, with a
     * little of its own: a page holds 1024, and a longer one fails saving the book instead of the test. Every failure
     * is logged in full.
     */
    private static final int SAID_AT_MOST = 900;
    /** Every test, by name, each played on a cleared site and failing by throwing, as the helper's checks do. */
    private static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private NeonArtTests() {
    }

    /** The site's size, in blocks across, up and along. */
    static BlockPos siteSize() {
        return SITE_FAR_CORNER.offset(1, 1, 1);
    }

    private static BlockPos siteFarCorner() {
        String file = "/" + NeonArt.MOD_ID + "/gametest_site.json";
        try (InputStream site = NeonArtTests.class.getResourceAsStream(file)) {
            if (site == null) {
                throw new IllegalStateException("the GameTests' resources have no " + file);
            }
            JsonArray size = JsonParser.parseReader(new InputStreamReader(site, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonArray("size");
            return new BlockPos(size.get(0).getAsInt() - 1, size.get(1).getAsInt() - 1, size.get(2).getAsInt() - 1);
        } catch (IOException e) {
            throw new UncheckedIOException("could not read " + file, e);
        }
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("loads", NeonArtTests::loads);
        tests.put("a make-believe player plays on the test's level", NeonArtTests::makeBelievePlayer);
        tests.putAll(SignGameTests.TESTS);
        tests.putAll(MountGameTests.TESTS);
        tests.putAll(EditGameTests.TESTS);
        tests.putAll(PlacedEditGameTests.TESTS);
        tests.putAll(RedstoneGameTests.TESTS);
        tests.putAll(CopyGameTests.TESTS);
        tests.putAll(PaymentGameTests.TESTS);
        tests.putAll(optional("dev.neonart.gametest.ClaimGameTests"));
        tests.putAll(SaveFixtures.TESTS);
        return tests;
    }

    /**
     * The tests of a class built into a node only beside another mod's API, by name, as its TESTS keeps them: none on a
     * node built without it, whose build leaves its sources out (integrations.gradle.kts).
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Consumer<GameTestHelper>> optional(String className) {
        try {
            return (Map<String, Consumer<GameTestHelper>>) Class.forName(className).getDeclaredField("TESTS").get(null);
        } catch (ClassNotFoundException e) {
            return Map.of();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(className + " keeps no tests", e);
        }
    }

    /**
     * Plays every test, as the loader's make-believe server players where a test plays as a player, leaving word for
     * the build that they played, and fails saying each that failed and why.
     */
    public static void all(GameTestHelper helper, Function<ServerLevel, ServerPlayer> serverPlayers) {
        GameTestKit.serverPlayers = serverPlayers;
        List<String> failed = new ArrayList<>();
        TESTS.forEach((name, test) -> play(helper, name, test, failed));
        clearSite(helper);
        markPlayed(TESTS.size());
        if (failed.isEmpty()) {
            helper.succeed();
            return;
        }
        failed.forEach(failure -> NeonArt.LOG.error("GameTest failed: {}", failure));
        String said = String.join("\n", failed);
        fail(helper, said.length() > SAID_AT_MOST ? said.substring(0, SAID_AT_MOST) + "..." : said);
    }

    /**
     * Leaves word for the build that so many tests played, at the file it names, as a run whose game never started or
     * stopped as its mods loaded leaves none.
     */
    private static void markPlayed(int tests) {
        String marker = System.getProperty(PLAYED);
        if (marker == null) {
            throw new IllegalStateException("the build sets no " + PLAYED + " for the GameTests");
        }
        try {
            Path file = Path.of(marker);
            Files.createDirectories(file.getParent());
            Files.writeString(file, Integer.toString(tests));
        } catch (IOException e) {
            throw new UncheckedIOException("could not leave word at " + marker, e);
        }
    }

    private static void play(GameTestHelper helper, String name, Consumer<GameTestHelper> test, List<String> failed) {
        clearSite(helper);
        try {
            test.accept(helper);
        } catch (RuntimeException e) {
            failed.add(name + ": " + (e.getMessage() != null ? e.getMessage() : e));
        }
    }

    /** Clears the site: every block, then the items lying on it, such as a test before dropped. */
    static void clearSite(GameTestHelper helper) {
        BlockPos.betweenClosed(BlockPos.ZERO, SITE_FAR_CORNER)
            .forEach(at -> helper.setBlock(at.immutable(), Blocks.AIR.defaultBlockState()));
        AABB site = new AABB(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)),
            Vec3.atLowerCornerOf(helper.absolutePos(SITE_FAR_CORNER.offset(1, 1, 1))));
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, site).forEach(Entity::discard);
    }

    /** Fails the GameTest, saying why, as its Minecraft version takes a reason. */
    private static void fail(GameTestHelper helper, String why) {
        //? if >=1.21.5 {
        /*helper.fail(Component.literal(why));
        *///?} else
        helper.fail(why);
    }

    /** Neon Art started on the GameTest server, on a loader it names. */
    private static void loads(GameTestHelper helper) {
        if (NeonArt.loadedOn() == null) {
            throw new IllegalStateException("Neon Art never started on this server");
        }
    }

    /**
     * The loader's make-believe player, as the kit hands it, stands on the test's level in the game mode asked, and
     * carries nothing it carried before; nor does it still crouch, glow, hold another hotbar slot or stand where a test
     * before left it.
     */
    private static void makeBelievePlayer(GameTestHelper helper) {
        ServerPlayer creative = GameTestKit.player(helper, GameType.CREATIVE);
        if (creative.level() != helper.getLevel() || !creative.isCreative()) {
            throw new IllegalStateException("the loader's player is not a creative player on the test's level");
        }
        creative.getInventory().add(new ItemStack(Items.STICK));
        creative.setShiftKeyDown(true);
        creative.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200));
        creative.setPos(creative.getX() + 30, creative.getY() + 10, creative.getZ());
        //? if >1.21.1 {
        /*creative.getInventory().setSelectedSlot(4);
        *///?} else
        creative.getInventory().selected = 4;
        ServerPlayer survival = GameTestKit.player(helper, GameType.SURVIVAL);
        if (survival.isCreative() || survival.isSpectator() || !survival.getInventory().isEmpty()) {
            throw new IllegalStateException("the loader's player is not a survival player carrying nothing");
        }
        //? if >1.21.1 {
        /*int slot = survival.getInventory().getSelectedSlot();
        *///?} else
        int slot = survival.getInventory().selected;
        if (survival.isShiftKeyDown() || !survival.getActiveEffects().isEmpty() || slot != 0
            || survival.position().distanceTo(helper.absoluteVec(GameTestKit.STANDS_AT)) > 0.01) {
            throw new IllegalStateException("the loader's player still crouches, glows, holds slot " + slot
                + " or stands elsewhere");
        }
    }
}
