package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.rules.Mount;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The mounts' GameTests (docs/backlog/15-mounts.md): the 2×2 sign used by the make-believe player, standing before the
 * site's middle, stands on a base or on a post, or hangs on chains, as where it is used and the look pick, facing back
 * toward them, north, so its cells run west (to the viewer's right) and up from its anchor, which saves the mount; and
 * the block holding it going takes it down, dropping one.
 */
final class MountGameTests {
    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private MountGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("on a block's top a sign stands on a base", helper -> stands(helper, Blocks.STONE, Mount.BASE));
        tests.put("on a fence's top a sign stands on a post", helper -> stands(helper, Blocks.OAK_FENCE, Mount.POST));
        tests.put("under two blocks a sign hangs on chains", MountGameTests::hangs);
        return tests;
    }

    /** The 2×2 sign's cells, facing north from its anchor, the anchor first, as SignGameTests.checkHangs takes them. */
    private static List<BlockPos> cellsFrom(BlockPos anchor) {
        return List.of(anchor, anchor.west(), anchor.above(), anchor.west().above());
    }

    /** A sign used on the top of a block before the player stands on it, held from below; gone with that block. */
    private static void stands(GameTestHelper helper, Block block, Mount mount) {
        BlockPos under = new BlockPos(4, 0, 3);
        helper.setBlock(under, block.defaultBlockState());
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), under, Direction.UP, under.above(), mount);
        helper.setBlock(under, Blocks.AIR.defaultBlockState());
        SignGameTests.checkTakenDown(helper, cellsFrom(under.above()), 1);
    }

    /** A sign used under one of two blocks over its top corners hangs from both; gone with either. */
    private static void hangs(GameTestHelper helper) {
        BlockPos over = new BlockPos(4, 3, 2);
        helper.setBlock(over, Blocks.STONE.defaultBlockState());
        helper.setBlock(over.west(), Blocks.STONE.defaultBlockState());
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), over, Direction.DOWN, over.below(2),
            Mount.HANGING);
        helper.setBlock(over.west(), Blocks.AIR.defaultBlockState());
        SignGameTests.checkTakenDown(helper, cellsFrom(over.below(2)), 1);
    }

    // Uses the 2×2 sign on a face of a block, and fails unless it stands whole, facing north from the anchor given,
    // which saved the mount given.
    private static void placed(GameTestHelper helper, ServerPlayer player, BlockPos clicked, Direction face,
        BlockPos anchor, Mount mount) {
        SignGameTests.hang(helper, player, SignGameTests.TWO_BY_TWO, clicked, face);
        SignGameTests.checkHangs(helper, cellsFrom(anchor), Direction.NORTH);
        Mount saved = helper.getLevel().getBlockEntity(helper.absolutePos(anchor)) instanceof SignBlockEntity sign
            ? sign.mount() : null;
        check(saved == mount, "the anchor saved " + saved + ", not " + mount);
    }
}
