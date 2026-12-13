package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.LitHours;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * A sign and redstone (docs/backlog/11-redstone.md): a lever on the wall beside one cell of a 2×2 sign, the upper one
 * its tubes leave dark, switches the whole sign as its design answers the signal, the light of its lit cells following
 * within the tick. A wall of stone stands across the site at z 5; the sign hangs on its north face, its anchor at 4, 1,
 * 4 and its cells running west and up; the lever stands west of its upper right cell. A sign lit through some hours of
 * the day lights only within them, and only as its redstone setting also allows; the level's time is set for those
 * tests, and set back after.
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
    /** Lit from dusk till dawn, and two times of day: noon, and 19:00, an hour into the night. */
    private static final LitHours NIGHT = new LitHours(18, 6);
    private static final long NOON = 6_000;
    private static final long SEVEN_PM = 13_000;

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
        tests.put("a sign lit at night hangs dark by day and lights as night comes", RedstoneGameTests::atNight);
        tests.put("a sign's hours and redstone must both light it", RedstoneGameTests::hoursAndRedstone);
        return tests;
    }

    /** At noon, a sign lit at night hangs dark; at 19:00 it is on once worked out afresh, as its tick does. */
    private static void atNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long was = SignBlock.dayTime(level);
        try {
            setDayTime(level, NOON);
            wallAndLever(helper);
            hangAt(helper, TWO_BY_TWO.withLitHours(NIGHT));
            checkOn(helper, false, "hung at noon");
            BlockPos anchor = helper.absolutePos(ANCHOR);
            check(level.getBlockState(anchor).getTicker(level, Signs.blockEntityType()) != null,
                "the anchor has no server tick to look at its hours");
            setDayTime(level, SEVEN_PM);
            SignBlock.repower(level, helper.absolutePos(ANCHOR));
            checkOn(helper, true, "at 19:00");
            setDayTime(level, NOON + LitHours.DAY_TICKS);
            SignBlock.repower(level, helper.absolutePos(ANCHOR));
            checkOn(helper, false, "at noon the next day");
        } finally {
            setDayTime(level, was);
        }
    }

    /** At 19:00, a sign lit at night and on while powered lights only with the lever on; at noon not even then. */
    private static void hoursAndRedstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long was = SignBlock.dayTime(level);
        try {
            setDayTime(level, SEVEN_PM);
            wallAndLever(helper);
            hangAt(helper, TWO_BY_TWO.withSwitching(Switching.ON_WHILE_POWERED).withLitHours(NIGHT));
            checkOn(helper, false, "at night, unpowered");
            helper.pullLever(LEVER);
            checkOn(helper, true, "at night, the lever on");
            setDayTime(level, NOON);
            SignBlock.repower(level, helper.absolutePos(ANCHOR));
            checkOn(helper, false, "at noon, the lever on");
        } finally {
            setDayTime(level, was);
        }
    }

    /** A design hung on the wall, as a player hangs it. */
    private static void hangAt(GameTestHelper helper, Design design) {
        SignPlacing.at(helper.absolutePos(new BlockPos(4, 1, WALL_Z)), Direction.NORTH, design)
            .place(helper.getLevel());
    }

    // A level's time of day set, in the game's ticks: from 26.1, its own clock's.
    private static void setDayTime(ServerLevel level, long ticks) {
        //? if >=26.1 {
        /*level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), ticks);
        *///?} else
        level.setDayTime(ticks);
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
