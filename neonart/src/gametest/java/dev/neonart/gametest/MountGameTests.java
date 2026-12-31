package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.DesignCodecs;
import dev.neonart.mc.Mc;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Mounting;
import dev.neonart.sign.Plane;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
//? if >=26.2 {
/*import net.minecraft.world.entity.EntityTypes;
*///?} else
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * The mounts' GameTests (docs/backlog/15-mounts.md): the 2×2 sign used by the make-believe player, standing before the
 * site's middle, stands on a base, on a post or out on a bracket, hangs on chains, or lies flat on a floor or under a
 * ceiling, as where it is used and the look pick, facing back toward them, north, so its cells run west (to the
 * viewer's right) and up from its anchor, which saves the mount; and the block holding it going takes it down, dropping
 * one. Used on glass, it takes the glass's place, its anchor keeping each cell's glass, and broken, gives every cell
 * but the one broken its glass back. Used on a window of panes or bars, it hangs against it, on the player's side or,
 * as they sneak, on the far one. A free sign is as solid as it shows: walked into, it stops the player; and it is
 * refused where a mob stands in its way, mobs find no way through it, and nothing hangs on it.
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
        tests.put("on a pane's top a sign stands on a base", helper -> stands(helper, Blocks.GLASS_PANE, Mount.BASE));
        tests.put("under two blocks a sign hangs on chains", helper -> hangs(helper, Blocks.STONE));
        tests.put("under two fences a sign hangs on chains", helper -> hangs(helper, Blocks.OAK_FENCE));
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
        tests.put("in adventure mode a sign goes on the blocks its item lists, in place of the glass it lists only",
            MountGameTests::inAdventure);
        tests.put("on a window a sign hangs on the player's side of the glass",
            helper -> onAWindow(helper, "minecraft:glass_pane", false));
        tests.put("on a window a sign used sneaking hangs on the far side, facing the player",
            helper -> onAWindow(helper, "minecraft:glass_pane", true));
        tests.put("bars hold a sign as panes do", helper -> onAWindow(helper, "minecraft:iron_bars", false));
        tests.put("on panes a sign is refused where a block of it has none", MountGameTests::notAllPanes);
        tests.put("a lone pane, joined to nothing, holds no sign", MountGameTests::onALonePane);
        tests.put("one standing at a window's glass is in no sign's way", MountGameTests::atTheGlass);
        tests.put("a player walks up to a sign on a window, not into it or its own blocks' middle",
            MountGameTests::solidOnAWindow);
        tests.put("a chicken walking along a window's glass is stopped by a sign's edge",
            MountGameTests::solidAlongTheGlass);
        tests.put("an arrow flies on just before a sign on a window", MountGameTests::arrowFliesOn);
        tests.put("a sign on a base stops a player walking into it, from in front and from behind",
            MountGameTests::solid);
        tests.put("a sign on a base is refused where a mob stands in its way", MountGameTests::inTheWay);
        tests.put("mobs find no way through a sign on a base, but past one on a wall", MountGameTests::pathed);
        tests.put("mobs find their way past a sign on a window", MountGameTests::pathedPastAWindow);
        tests.put("nothing hangs on either side of a sign on a base", MountGameTests::holdsNothing);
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

    /**
     * The 2×2 sign on a base before the player, its slab through its blocks' middle: walking south at it, they stop
     * against its front face; brought round behind it and walking north, against its back.
     */
    private static void solid(GameTestHelper helper) {
        BlockPos under = new BlockPos(4, 0, 3);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        placed(helper, player, under, Direction.UP, under.above(), Mount.BASE);
        double middle = helper.absolutePos(under.above()).getZ() + 0.5;
        double half = SignCells.DEPTH / 16;
        player.move(MoverType.SELF, new Vec3(0, 0, 4));
        double front = player.getBoundingBox().maxZ;
        GameTestKit.standAt(player, helper.absoluteVec(GameTestKit.STANDS_AT.add(0, 0, 4)));
        player.move(MoverType.SELF, new Vec3(0, 0, -4));
        double back = player.getBoundingBox().minZ;
        check(Math.abs(front - (middle - half)) < 1.0E-6 && Math.abs(back - (middle + half)) < 1.0E-6,
            "walked into, the player stopped at " + front + " in front and " + back + " behind, not at the slab's "
            + (middle - half) + " and " + (middle + half));
    }

    /**
     * The 2×2 sign on a base, before it is used: its anchor's cell would stand where a pig stands, so the preview finds
     * it in the way; the pig gone, none.
     */
    private static void inTheWay(GameTestHelper helper) {
        BlockPos under = new BlockPos(4, 0, 3);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        SignPlacing placing = SignPlacing.at(helper.absolutePos(under), Direction.UP, SignGameTests.TWO_BY_TWO,
            new Mounting(Mount.BASE, Direction.NORTH));
        Mob pig = pig(helper, under.above());
        List<Cell> blocked = placing.misfits(helper.getLevel());
        pig.discard();
        List<Cell> clear = placing.misfits(helper.getLevel());
        check(blocked.equals(List.of(new Cell(0, 0))) && clear.isEmpty(), "misfits with a pig at the anchor: "
            + blocked + "; with it gone: " + clear);
    }

    /**
     * Mobs find no way through the 2×2 sign on a base before the player, across its blocks' middle, as through a wall;
     * but past one hung on the wall across the site, which leaves them room, as through air, unless its anchor can't be
     * read.
     */
    private static void pathed(GameTestHelper helper) {
        BlockPos under = new BlockPos(4, 0, 3);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        placed(helper, player, under, Direction.UP, under.above(), Mount.BASE);
        SignGameTests.wall(helper);
        SignGameTests.hang(helper, player, SignGameTests.TWO_BY_TWO, SignGameTests.CLICK, Direction.NORTH);
        SignGameTests.checkHangs(helper, cellsFrom(SignGameTests.CLICK.north()), Direction.NORTH);
        Mob pig = pig(helper, new BlockPos(1, 1, 1));
        PathType free = GameTestKit.pathType(pig, helper.absolutePos(under.above()));
        BlockPos wallCell = helper.absolutePos(SignGameTests.CLICK.north());
        PathType onTheWall = GameTestKit.pathType(pig, wallCell);
        pig.discard();
        PathType unread = SignBlock.pathType(helper.getLevel().getBlockState(wallCell), EmptyBlockGetter.INSTANCE,
            wallCell);
        check(free == PathType.BLOCKED && (onTheWall == PathType.OPEN || onTheWall == PathType.WALKABLE)
            && unread == PathType.BLOCKED, "a pig finds the sign on a base " + free + " and the one on the wall "
            + onTheWall + ", that one " + unread + " where its anchor can't be read");
    }

    /**
     * The 2×2 sign on a base before the player: neither a torch nor a wooden wall sign may hang on its anchor's cell
     * from in front or behind, where its slab, through the block's middle, leaves nothing to hold them; and the cell is
     * not solid to what stands on it.
     */
    private static void holdsNothing(GameTestHelper helper) {
        BlockPos under = new BlockPos(4, 0, 3);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), under, Direction.UP, under.above(), Mount.BASE);
        BlockPos anchor = under.above();
        List<String> held = Stream.of(Direction.NORTH, Direction.SOUTH).flatMap(away -> Stream.of(Blocks.WALL_TORCH,
            Blocks.OAK_WALL_SIGN).filter(hung -> hung.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, away)
                .canSurvive(helper.getLevel(), helper.absolutePos(anchor.relative(away))))
            .map(hung -> hung + " " + away)).toList();
        boolean solid = helper.getLevel().getBlockState(helper.absolutePos(anchor)).isSolid();
        check(held.isEmpty() && !solid, "the cell held " + held + (solid ? " and is solid" : ""));
    }

    /** A pig the test spawns at a place on the site, standing there till discarded. */
    private static Mob pig(GameTestHelper helper, BlockPos at) {
        //? if >=26.2 {
        /*return helper.spawn(EntityTypes.PIG, at);
        *///?} else
        return helper.spawn(EntityType.PIG, at);
    }

    /** A sign used under one of two of a block over its top corners hangs from both; gone with either. */
    private static void hangs(GameTestHelper helper, Block block) {
        BlockPos over = new BlockPos(4, 3, 2);
        helper.setBlock(over, block.defaultBlockState());
        helper.setBlock(over.west(), block.defaultBlockState());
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

    /**
     * A player in adventure mode with a 2×2 sign listing the blocks it may go on: listing stone, it stands on a base on
     * stone, whose cells above nothing hold; listing red glass, it is refused where it would take clear glass too;
     * listing both, it goes inside the glass. Behind a window with bars for one of its panes it is refused listing
     * panes, and hangs listing bars too.
     */
    private static void inAdventure(GameTestHelper helper) {
        ServerPlayer player = GameTestKit.player(helper, GameType.ADVENTURE);
        BlockPos under = new BlockPos(4, 0, 2);
        helper.setBlock(under, Blocks.STONE.defaultBlockState());
        SignGameTests.hang(helper, player, placeable(helper, "minecraft:stone"), under, Direction.UP);
        SignGameTests.checkHangs(helper, cellsFrom(under.above()), Direction.NORTH);
        glassWall(helper);
        ItemStack left = SignGameTests.hang(helper, player, placeable(helper, "minecraft:red_stained_glass"),
            GLASS_ANCHOR, Direction.NORTH);
        check(left.getCount() == 1 && helper.getLevel().getBlockState(helper.absolutePos(GLASS_ANCHOR)).is(redGlass()),
            "listing red glass, it took clear glass's place");
        SignGameTests.hang(helper, player, placeable(helper, "minecraft:red_stained_glass", "minecraft:glass"),
            GLASS_ANCHOR, Direction.NORTH);
        SignGameTests.checkHangs(helper, cellsFrom(GLASS_ANCHOR), Direction.NORTH);
        cellsFrom(GLASS_ANCHOR).forEach(cell -> helper.setBlock(cell, Blocks.AIR.defaultBlockState()));
        window(helper, Blocks.GLASS_PANE);
        helper.setBlock(PANE.west(), across(Blocks.IRON_BARS));
        player.setShiftKeyDown(true);
        left = SignGameTests.hang(helper, player, placeable(helper, "minecraft:glass_pane"), PANE, Direction.NORTH);
        check(left.getCount() == 1, "listing panes, it hung behind bars too");
        SignGameTests.hang(helper, player, placeable(helper, "minecraft:glass_pane", "minecraft:iron_bars"), PANE,
            Direction.NORTH);
        SignGameTests.checkHangs(helper, cellsFrom(PANE.south()), Direction.NORTH);
    }

    // The 2×2 sign as an item listing the blocks it may go on in adventure mode.
    private static ItemStack placeable(GameTestHelper helper, String... blocks) {
        ListTag names = new ListTag();
        Stream.of(blocks).map(StringTag::valueOf).forEach(names::add);
        CompoundTag tag = new CompoundTag();
        tag.put("neonart:design", DesignCodecs.tag(SignGameTests.TWO_BY_TWO));
        tag.put("CanPlaceOn", names);
        return StackKit.from1201(helper, tag);
    }

    /** The pane of a window ({@link #window}) used, a few blocks before the player. */
    private static final BlockPos PANE = new BlockPos(4, 1, GLASS_Z);

    // A window two blocks wide and high across the site, its lower left pane, seen from the north, the one used.
    private static void window(GameTestHelper helper, Block pane) {
        cellsFrom(PANE).forEach(at -> helper.setBlock(at, across(pane)));
    }

    // A pane, or bars, running across the north side of its block.
    private static BlockState across(Block pane) {
        return pane.defaultBlockState().setValue(BlockStateProperties.EAST, true)
            .setValue(BlockStateProperties.WEST, true);
    }

    /**
     * The 2×2 sign used on the north side of a window of two by two panes, or bars, by their name: it hangs before it,
     * or used sneaking behind it, facing north to the player either way; gone with one of the panes.
     */
    private static void onAWindow(GameTestHelper helper, String pane, boolean sneaking) {
        window(helper, Mc.block(pane));
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        player.setShiftKeyDown(sneaking);
        BlockPos anchor = sneaking ? PANE.south() : PANE.north();
        placed(helper, player, PANE, Direction.NORTH, anchor, sneaking ? Mount.BEHIND_PANE : Mount.ON_PANE);
        helper.setBlock(PANE.west().above(), Blocks.AIR.defaultBlockState());
        SignGameTests.checkTakenDown(helper, cellsFrom(anchor), 1);
    }

    /** Mobs find their way through the cells of the 2×2 sign on a window as through air: its slab is at the glass. */
    private static void pathedPastAWindow(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), PANE, Direction.NORTH, PANE.north(),
            Mount.ON_PANE);
        Mob pig = pig(helper, new BlockPos(1, 1, 1));
        PathType past = GameTestKit.pathType(pig, helper.absolutePos(PANE.north()));
        pig.discard();
        check(past == PathType.OPEN || past == PathType.WALKABLE, "a pig finds the sign on a window " + past);
    }

    /** The 2×2 sign used on a window lacking the pane at one of its cells: refused there, on either side. */
    private static void notAllPanes(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        helper.setBlock(PANE.west().above(), Blocks.AIR.defaultBlockState());
        for (boolean farSide : new boolean[] {false, true}) {
            List<Cell> misfits = SignPlacing.at(helper.absolutePos(PANE), Direction.NORTH, SignGameTests.TWO_BY_TWO,
                Mounting.onPane(Direction.NORTH, farSide)).misfits(helper.getLevel());
            check(misfits.equals(List.of(new Cell(1, 1))), "misfits with one pane gone: " + misfits);
        }
        ItemStack left = SignGameTests.hang(helper, GameTestKit.player(helper, GameType.SURVIVAL),
            SignGameTests.TWO_BY_TWO, PANE, Direction.NORTH);
        check(left.getCount() == 1, "a refused sign was used up");
    }

    /** A pane joined to nothing is a post of glass: a sign would have none across its back. */
    private static void onALonePane(GameTestHelper helper) {
        helper.setBlock(PANE, Blocks.GLASS_PANE.defaultBlockState());
        SignPlacing placing = SignPlacing.at(helper.absolutePos(PANE), Direction.NORTH, SignGameTests.TWO_BY_TWO,
            Mounting.onPane(Direction.NORTH, false));
        check(placing.misfits(helper.getLevel()).contains(new Cell(0, 0)), "a lone pane held a sign");
    }

    /** A pig pressed against the glass, where the 2×2 sign before it would go: the sign fits, as on a wall. */
    private static void atTheGlass(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        Mob pig = pig(helper, PANE.north());
        pig.move(MoverType.SELF, new Vec3(0, 0, 1));
        double gap = helper.absolutePos(PANE).getZ() + 7 / 16.0 - pig.getBoundingBox().maxZ;
        List<Cell> misfits = SignPlacing.at(helper.absolutePos(PANE), Direction.NORTH, SignGameTests.TWO_BY_TWO,
            Mounting.onPane(Direction.NORTH, false)).misfits(helper.getLevel());
        pig.discard();
        check(Math.abs(gap) < 1.0E-6 && misfits.isEmpty(), "misfits with a pig " + gap + " off the glass: " + misfits);
    }

    /**
     * The 2×2 sign on each side of a window: walking south at it, the player passes through the near sign's own blocks
     * up to its slab against the glass; walking north from behind the window, up to the far one's.
     */
    private static void solidOnAWindow(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        placed(helper, player, PANE, Direction.NORTH, PANE.north(), Mount.ON_PANE);
        SignPlacing.at(helper.absolutePos(PANE), Direction.NORTH, SignGameTests.TWO_BY_TWO,
            Mounting.onPane(Direction.NORTH, true)).place(helper.getLevel());
        double pane = helper.absolutePos(PANE).getZ();
        GameTestKit.standAt(player, helper.absoluteVec(GameTestKit.STANDS_AT));
        player.move(MoverType.SELF, new Vec3(0, 0, 4));
        double front = player.getBoundingBox().maxZ;
        GameTestKit.standAt(player, helper.absoluteVec(GameTestKit.STANDS_AT.add(0, 0, 5)));
        player.move(MoverType.SELF, new Vec3(0, 0, -4));
        double back = player.getBoundingBox().minZ;
        check(Math.abs(front - (pane + 1 / 16.0)) < 1.0E-6 && Math.abs(back - (pane + 15 / 16.0)) < 1.0E-6,
            "walked into, the player stopped " + (front - pane) + " and " + (back - pane) + " across the window's "
            + "block, not at the slabs' 1/16 and 15/16");
    }

    /**
     * A chicken, narrow enough to stand between the glass's plane and the sign's own blocks, walking west along the
     * glass at the 2×2 sign before it: stopped at the sign's edge, though it never touches the sign's own blocks.
     */
    private static void solidAlongTheGlass(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), PANE, Direction.NORTH, PANE.north(),
            Mount.ON_PANE);
        //? if >=26.2 {
        /*Mob chicken = helper.spawn(EntityTypes.CHICKEN, PANE.east());
        *///?} else
        Mob chicken = helper.spawn(EntityType.CHICKEN, PANE.east());
        BlockPos pane = helper.absolutePos(PANE);
        chicken.setPos(pane.getX() + 1.5, pane.getY(), pane.getZ() + 7 / 16.0 - chicken.getBbWidth() / 2);
        chicken.move(MoverType.SELF, new Vec3(-1, 0, 0));
        double past = pane.getX() + 1 - chicken.getBoundingBox().minX;
        chicken.discard();
        check(Math.abs(past) < 1.0E-6, "the chicken went " + past + " past the sign's edge");
    }

    /**
     * An arrow in the sign's own blocks, two pixels before the slab at the glass, where a sign on a wall has its own,
     * flying off to the north: it moves on, not taken for one stuck there.
     */
    private static void arrowFliesOn(GameTestHelper helper) {
        window(helper, Blocks.GLASS_PANE);
        placed(helper, GameTestKit.player(helper, GameType.SURVIVAL), PANE, Direction.NORTH, PANE.north(),
            Mount.ON_PANE);
        //? if >=26.2 {
        /*Entity arrow = helper.spawn(EntityTypes.ARROW, PANE.north());
        *///?} else
        Entity arrow = helper.spawn(EntityType.ARROW, PANE.north());
        BlockPos pane = helper.absolutePos(PANE);
        double from = pane.getZ() - 1 / 16.0;
        arrow.setPos(pane.getX() + 0.5, pane.getY() + 0.5, from);
        arrow.setDeltaMovement(0, 0, -0.5);
        arrow.tick();
        double flown = from - arrow.getZ();
        arrow.discard();
        check(flown > 0.4, "the arrow flew " + flown + " of half a block");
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
