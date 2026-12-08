package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Tube;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.Signs;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * A sign and redstone (docs/backlog/11-redstone.md): a lever on the wall beside one cell of a 2×2 sign, the upper one
 * its tubes leave dark, switches the whole sign as its design answers the signal, the light of its lit cells following
 * within the tick. A wall of stone stands across the site at z 5; the sign hangs on its north face, its anchor at 4, 1,
 * 4 and its cells running west and up; the lever stands west of its upper right cell.
 */
final class RedstoneGameTests {
    private static final int WALL_Z = 5;
    private static final BlockPos ANCHOR = new BlockPos(4, 1, 4);
    private static final List<BlockPos> LIT_CELLS = List.of(ANCHOR, new BlockPos(3, 1, 4));
    private static final List<BlockPos> CELLS = List.of(ANCHOR, new BlockPos(3, 1, 4), new BlockPos(4, 2, 4),
        new BlockPos(3, 2, 4));
    private static final BlockPos LEVER = new BlockPos(2, 2, 4);
    /** A 2×2 design, a pink tube along its bottom row, so its lower cells are lit and its upper ones not. */
    private static final Design TWO_BY_TWO = Design.blank(2, 2)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private RedstoneGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("a lever switches a sign on while powered", RedstoneGameTests::onWhilePowered);
        tests.put("a sign off while powered hangs dark by a lever on", RedstoneGameTests::offWhilePowered);
        tests.put("a sign always on keeps lit by a lever", RedstoneGameTests::alwaysOn);
        tests.put("a sign set otherwise in place follows at once", RedstoneGameTests::redesigned);
        tests.put("a one-block sign hangs set right, no later cell to set it", RedstoneGameTests::oneBlock);
        return tests;
    }

    /** The wall built, the lever on it off, and the 2×2 sign hung set to switch so. */
    private static void hang(GameTestHelper helper, Switching switching) {
        wallAndLever(helper);
        hangOnly(helper, switching);
    }

    /** The wall built, and the lever on it, off. */
    private static void wallAndLever(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, WALL_Z), Blocks.STONE.defaultBlockState());
            }
        }
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
            .setValue(LeverBlock.FACING, Direction.NORTH));
    }

    /** The 2×2 sign hung, set to switch so, as a player hangs it. */
    private static void hangOnly(GameTestHelper helper, Switching switching) {
        Design design = TWO_BY_TWO.withSwitching(switching);
        SignPlacing.at(helper.absolutePos(new BlockPos(4, 1, WALL_Z)), Direction.NORTH, design)
            .place(helper.getLevel());
    }

    /** Fails unless each cell is on, or each off, and the lit ones give light only while on. */
    private static void checkOn(GameTestHelper helper, boolean on, String when) {
        for (BlockPos cell : CELLS) {
            check(helper.getLevel().getBlockState(helper.absolutePos(cell)).getValue(SignBlock.ON) == on,
                when + ": cell " + cell + " not " + (on ? "on" : "off"));
        }
        for (BlockPos cell : LIT_CELLS) {
            int light = helper.getLevel().getBlockState(helper.absolutePos(cell)).getLightEmission();
            check(light == (on ? Signs.LIGHT : 0), when + ": a lit cell gives " + light);
        }
    }

    private static void onWhilePowered(GameTestHelper helper) {
        hang(helper, Switching.ON_WHILE_POWERED);
        checkOn(helper, false, "hung unpowered");
        helper.pullLever(LEVER);
        checkOn(helper, true, "the lever on");
        helper.pullLever(LEVER);
        checkOn(helper, false, "the lever off again");
    }

    private static void offWhilePowered(GameTestHelper helper) {
        wallAndLever(helper);
        helper.pullLever(LEVER);
        hangOnly(helper, Switching.OFF_WHILE_POWERED);
        checkOn(helper, false, "hung by the lever on");
        helper.pullLever(LEVER);
        checkOn(helper, true, "the lever off");
    }

    private static void alwaysOn(GameTestHelper helper) {
        hang(helper, Switching.ALWAYS_ON);
        checkOn(helper, true, "hung");
        helper.pullLever(LEVER);
        checkOn(helper, true, "the lever on");
    }

    /**
     * A 1×1 sign on while powered hung unpowered hangs dark: no cell placed after its anchor tells it a neighbor
     * changed, so it is set right as it is placed, or not at all.
     */
    private static void oneBlock(GameTestHelper helper) {
        wallAndLever(helper);
        Tube bar = Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(12, 8)));
        Design design = Design.blank(1, 1).withTube(bar).withSwitching(Switching.ON_WHILE_POWERED);
        SignPlacing.at(helper.absolutePos(new BlockPos(4, 1, WALL_Z)), Direction.NORTH, design)
            .place(helper.getLevel());
        int light = helper.getLevel().getBlockState(helper.absolutePos(ANCHOR)).getLightEmission();
        check(light == 0, "hung unpowered, it gives " + light);
    }

    private static void redesigned(GameTestHelper helper) {
        hang(helper, Switching.ALWAYS_ON);
        SignBlock.redesign(helper.getLevel(), helper.absolutePos(ANCHOR),
            TWO_BY_TWO.withSwitching(Switching.ON_WHILE_POWERED));
        checkOn(helper, false, "set on while powered, unpowered");
        helper.pullLever(LEVER);
        SignBlock.redesign(helper.getLevel(), helper.absolutePos(ANCHOR),
            TWO_BY_TWO.withSwitching(Switching.OFF_WHILE_POWERED));
        checkOn(helper, false, "set off while powered, powered");
    }
}
