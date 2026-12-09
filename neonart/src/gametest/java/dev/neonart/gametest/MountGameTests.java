package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.mc.Mc;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Mounting;
import dev.neonart.sign.Plane;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The mounts' GameTests (docs/backlog/15-mounts.md): the 2×2 sign used by the make-believe player, standing before the
 * site's middle, stands on a base, on a post or out on a bracket, hangs on chains, or lies flat on a floor or under a
 * ceiling, as where it is used and the look pick, facing back toward them, north, so its cells run west (to the
 * viewer's right) and up from its anchor, which saves the mount; and the block holding it going takes it down, dropping
 * one. Used on glass, it takes the glass's place, its anchor keeping each cell's glass, and broken, gives every cell
 * but the one broken its glass back.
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
        tests.put("looked straight down at, a floor takes a sign lying on it", helper -> flat(helper, Plane.FLOOR));
        tests.put("looked straight up at, a ceiling takes a sign lying under it",
            helper -> flat(helper, Plane.CEILING));
        tests.put("a block's top a step off, under sixty degrees down, takes a base", MountGameTests::notSteep);
        tests.put("on glass a sign takes the glass's place, keeping each cell's", MountGameTests::inGlass);
        tests.put("a cell of a sign in glass broken gives the rest their glass, dropping one",
            helper -> brokenInGlass(helper, new BlockPos(3, 2, GLASS_Z), GameType.SURVIVAL, 1));
        tests.put("the anchor of a sign in glass broken gives the rest their glass, dropping one",
            helper -> brokenInGlass(helper, GLASS_ANCHOR, GameType.SURVIVAL, 1));
        tests.put("a cell of a sign in glass broken in creative gives the rest their glass, dropping none",
            helper -> brokenInGlass(helper, new BlockPos(3, 2, GLASS_Z), GameType.CREATIVE, 0));
        tests.put("on glass a sign is refused where a block it would take is not glass", MountGameTests::notAllGlass);
        return tests;
    }

    /** How far south of the site's north edge the glass wall stands, a few blocks before the player. */
    private static final int GLASS_Z = 4;
    /** The glass block used, which a 2×2 sign used on its north face takes the place of with its anchor. */
    private static final BlockPos GLASS_ANCHOR = new BlockPos(4, 1, GLASS_Z);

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

    /**
     * The 2×2 sign used on the top of the block under the player's feet, looked at straight down, lies on the floor;
     * on the underside of the block over their head, looked at straight up, under the ceiling: facing north, back
     * toward them, its cells running west and, along the floor or ceiling, up its design, each held by the block it
     * lies on, its anchor saving the wall's mount; gone with one of those blocks.
     */
    private static void flat(GameTestHelper helper, Plane plane) {
        Lie lie = new Lie(Direction.NORTH, plane);
        BlockPos anchor = plane == Plane.FLOOR ? new BlockPos(4, 1, 1) : new BlockPos(4, 2, 1);
        List<BlockPos> cells = Stream.of(new Cell(0, 0), new Cell(1, 0), new Cell(0, 1), new Cell(1, 1))
            .map(cell -> SignSpace.cellPos(anchor, lie, cell)).toList();
        Direction behind = lie.out().getOpposite();
        cells.forEach(cell -> helper.setBlock(cell.relative(behind), Blocks.STONE.defaultBlockState()));
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), anchor.relative(behind), lie.out(), cells,
            Mount.WALL);
        List<Plane> planes = cells.stream().map(cell -> helper.getLevel().getBlockState(helper.absolutePos(cell))
            .getValue(SignBlock.PLANE)).toList();
        check(planes.stream().allMatch(plane::equals), "the cells lie " + planes + ", not " + plane);
        helper.setBlock(cells.get(3).relative(behind), Blocks.AIR.defaultBlockState());
        SignGameTests.checkTakenDown(helper, cells, 1);
    }

    /**
     * The top of a block a step before the player, looked down at under sixty degrees from level, takes the sign on a
     * base, upright, not lying flat.
     */
    private static void notSteep(GameTestHelper helper) {
        BlockPos under = new BlockPos(4, 0, 2);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), under, Direction.UP, cellsFrom(under.above()),
            Mount.BASE);
        Plane plane = helper.getLevel().getBlockState(helper.absolutePos(under.above())).getValue(SignBlock.PLANE);
        check(plane == Plane.UPRIGHT, "the sign lies " + plane);
    }

    /** Red stained glass, by its name, which every version keeps as the block's own field may not. */
    private static Block redGlass() {
        return Mc.block("minecraft:red_stained_glass");
    }

    /** A wall of glass across the site before the player, the block a sign's anchor would take red, the rest clear. */
    private static void glassWall(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, GLASS_Z), Blocks.GLASS.defaultBlockState());
            }
        }
        helper.setBlock(GLASS_ANCHOR, redGlass().defaultBlockState());
    }

    /**
     * The 2×2 sign used on the north face of a block of a glass wall: it takes that glass's place and its neighbors',
     * facing north, its anchor keeping the glass of each cell, the anchor's red.
     */
    private static void inGlass(GameTestHelper helper) {
        glassWall(helper);
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), GLASS_ANCHOR, Direction.NORTH, GLASS_ANCHOR,
            Mount.GLASS);
        List<String> kept = helper.getLevel().getBlockEntity(helper.absolutePos(GLASS_ANCHOR))
            instanceof SignBlockEntity sign ? sign.glass() : List.of();
        List<String> glass = List.of("minecraft:red_stained_glass", "minecraft:glass", "minecraft:glass",
            "minecraft:glass");
        check(kept.equals(glass), "the anchor kept " + kept);
    }

    /**
     * A cell of the 2×2 sign in glass broken by a player in a game mode: that cell is left empty, its glass smashed,
     * every other cell gets its glass back, the anchor's red, and the sign drops so many times.
     */
    private static void brokenInGlass(GameTestHelper helper, BlockPos broken, GameType mode, int dropped) {
        inGlass(helper);
        ServerPlayer player = GameTestKit.player(helper, mode);
        check(player.gameMode.destroyBlock(helper.absolutePos(broken)), "the player could not break " + broken);
        List<BlockPos> cells = cellsFrom(GLASS_ANCHOR);
        SignGameTests.checkTakenDown(helper, cells, dropped);
        for (int i = 0; i < cells.size(); i++) {
            Block glass = i == 0 ? redGlass() : Blocks.GLASS;
            Block expected = cells.get(i).equals(broken) ? Blocks.AIR : glass;
            Block there = helper.getLevel().getBlockState(helper.absolutePos(cells.get(i))).getBlock();
            check(there == expected, "at " + cells.get(i) + " stands " + there + ", not " + expected);
        }
    }

    /** The 2×2 sign used on glass where one block it would take is stone: refused, the sign kept, the glass left. */
    private static void notAllGlass(GameTestHelper helper) {
        glassWall(helper);
        helper.setBlock(GLASS_ANCHOR.west().above(), Blocks.STONE.defaultBlockState());
        ItemStack left = SignGameTests.hang(helper, GameTestKit.player(helper, GameType.SURVIVAL),
            SignGameTests.TWO_BY_TWO, GLASS_ANCHOR, Direction.NORTH);
        check(left.getCount() == 1, "a refused sign was used up");
        check(helper.getLevel().getBlockState(helper.absolutePos(GLASS_ANCHOR)).is(redGlass()),
            "the glass clicked is gone");
    }

    // Uses the 2×2 sign on a face of a block, and fails unless it stands whole, facing north from the anchor given,
    // which saved the mount given.
    private static void placed(GameTestHelper helper, ServerPlayer player, BlockPos clicked, Direction face,
        BlockPos anchor, Mount mount) {
        placed(helper, player, clicked, face, cellsFrom(anchor), mount);
    }

    // Uses the 2×2 sign on a face of a block, and fails unless its cells stand at the places given, the anchor first,
    // facing north, the anchor having saved the mount given.
    private static void placed(GameTestHelper helper, ServerPlayer player, BlockPos clicked, Direction face,
        List<BlockPos> cells, Mount mount) {
        SignGameTests.hang(helper, player, SignGameTests.TWO_BY_TWO, clicked, face);
        SignGameTests.checkHangs(helper, cells, Direction.NORTH);
        Mount saved = helper.getLevel().getBlockEntity(helper.absolutePos(cells.get(0))) instanceof SignBlockEntity sign
            ? sign.mount() : null;
        check(saved == mount, "the anchor saved " + saved + ", not " + mount);
    }
}
