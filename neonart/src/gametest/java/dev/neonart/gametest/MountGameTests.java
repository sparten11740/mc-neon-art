package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.sign.Mounting;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells.Cell;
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
 * site's middle, stands on a base, on a post or out on a bracket, or hangs on chains, as where it is used and the look
 * pick, facing back toward them, north, so its cells run west (to the viewer's right) and up from its anchor, which
 * saves the mount; and the block holding it going takes it down, dropping one.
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
        tests.put("along a wall a sign stands out on a bracket, as clicked", MountGameTests::onABracket);
        tests.put("the preview finds each cell that would not fit", MountGameTests::misfits);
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

    /**
     * Two blocks of a wall east of the player, the lower used on its west face from well along it, glancing: the sign
     * stands out on a bracket, its left column against the wall, though the server last heard the player face
     * straight at the wall, as a click reaches it before the turn that aimed it; gone with the wall's upper block.
     */
    private static void onABracket(GameTestHelper helper) {
        BlockPos wall = new BlockPos(6, 1, 5);
        helper.setBlock(wall, Blocks.STONE.defaultBlockState());
        helper.setBlock(wall.above(), Blocks.STONE.defaultBlockState());
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        player.setYRot(-90);
        player.setYHeadRot(-90);
        placed(helper, player, wall, Direction.WEST, wall.west(), Mount.BRACKET_LEFT);
        helper.setBlock(wall.above(), Blocks.AIR.defaultBlockState());
        SignGameTests.checkTakenDown(helper, cellsFrom(wall.west()), 1);
    }

    /**
     * The cells a preview shows refusing: under a lone block, the top right cell of a sign hanging from it, which has
     * nothing over it, and with glass where its anchor would go, that cell too; under two blocks, none.
     */
    private static void misfits(GameTestHelper helper) {
        BlockPos over = new BlockPos(4, 3, 2);
        helper.setBlock(over, Blocks.STONE.defaultBlockState());
        SignPlacing placing = SignPlacing.at(helper.absolutePos(over), Direction.DOWN, SignGameTests.TWO_BY_TWO,
            new Mounting(Mount.HANGING, Direction.NORTH));
        check(placing.misfits(helper.getLevel()).equals(List.of(new Cell(1, 1))), "misfits under a lone block: "
            + placing.misfits(helper.getLevel()));
        helper.setBlock(over.below(2), Blocks.GLASS.defaultBlockState());
        check(placing.misfits(helper.getLevel()).equals(List.of(new Cell(0, 0), new Cell(1, 1))),
            "misfits with glass in the anchor's way: " + placing.misfits(helper.getLevel()));
        helper.setBlock(over.below(2), Blocks.AIR.defaultBlockState());
        helper.setBlock(over.west(), Blocks.STONE.defaultBlockState());
        check(placing.misfits(helper.getLevel()).isEmpty(), "misfits under two blocks: "
            + placing.misfits(helper.getLevel()));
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
