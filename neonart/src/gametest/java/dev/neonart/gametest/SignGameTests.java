package dev.neonart.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignItem;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The sign's GameTests (docs/backlog/03-sign-block-and-item.md): hanging a sign, each reason it may not hang, and every
 * way it goes, each dropping exactly one Neon Sign carrying its design, or none in creative. A wall of stone stands
 * across the site at {@link #WALL_Z}; a 2×2 sign clicked onto its north face at {@link #CLICK} hangs facing north, its
 * anchor in front of the block clicked and its cells running west (to the viewer's right) and up.
 */
final class SignGameTests {
    /** The row of the site the wall stands in. */
    private static final int WALL_Z = 5;
    /** The block of the wall clicked to hang a sign, and where a 2×2 sign's cells go from it. */
    private static final BlockPos CLICK = new BlockPos(4, 1, WALL_Z);
    private static final BlockPos ANCHOR = new BlockPos(4, 1, 4);
    private static final BlockPos RIGHT_OF_ANCHOR = new BlockPos(3, 1, 4);
    private static final BlockPos ABOVE_ANCHOR = new BlockPos(4, 2, 4);
    private static final BlockPos FAR_CELL = new BlockPos(3, 2, 4);
    private static final List<BlockPos> CELLS = List.of(ANCHOR, RIGHT_OF_ANCHOR, ABOVE_ANCHOR, FAR_CELL);
    /** A 2×2 design, a pink tube along its bottom row, so its lower cells are lit and its upper ones not. */
    private static final Design TWO_BY_TWO = Design.blank(2, 2)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private SignGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("a sign hangs whole", SignGameTests::hangsWhole);
        tests.put("refused without room", SignGameTests::refusedWithoutRoom);
        tests.put("refused without a wall", SignGameTests::refusedWithoutAWall);
        tests.put("refused on a floor", SignGameTests::refusedOnAFloor);
        tests.put("refused past the chunk's budget", SignGameTests::refusedPastTheChunksBudget);
        tests.put("lit cells give light", SignGameTests::litCellsGiveLight);
        tests.put("breaking the anchor drops one", helper -> brokenBy(helper, ANCHOR, GameType.SURVIVAL, 1));
        tests.put("breaking another cell drops one", helper -> brokenBy(helper, FAR_CELL, GameType.SURVIVAL, 1));
        tests.put("breaking the anchor in creative drops none",
            helper -> brokenBy(helper, ANCHOR, GameType.CREATIVE, 0));
        tests.put("breaking a cell in creative drops none", helper -> brokenBy(helper, FAR_CELL, GameType.CREATIVE, 0));
        tests.put("the wall going drops one", SignGameTests::theWallGoing);
        tests.put("an explosion drops one", SignGameTests::anExplosion);
        tests.put("setblock on a cell drops one", SignGameTests::setblockOnACell);
        tests.put("a piston neither pushes nor breaks it", SignGameTests::aPiston);
        tests.put("flowing water neither washes nor fills it", SignGameTests::flowingWater);
        tests.put("a waterlogged anchor drops one and keeps its water", SignGameTests::aWaterloggedAnchor);
        tests.put("an orphan cell goes without a drop", SignGameTests::anOrphanCell);
        tests.put("a rotated sign from a structure stands with its design", SignGameTests::fromAStructure);
        tests.put("relighting leaves every cell", SignGameTests::relighting);
        tests.put("picking any cell gives the design", SignGameTests::picking);
        tests.put("ctrl-picking the anchor carries its design once", SignGameTests::pickingWithData);
        tests.put("the item's design keeps to the limits", SignGameTests::theItemsDesign);
        tests.put("an advancement unlocks the recipe", SignGameTests::recipeUnlocked);
        tests.put("a sign's tooltip says its size, or that it is blank", SignGameTests::tooltip);
        return tests;
    }

    /** Fails saying why, where something that should hold does not. */
    private static void check(boolean holds, String why) {
        if (!holds) {
            throw new IllegalStateException(why);
        }
    }

    /** Builds the wall across the site. */
    private static void wall(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, WALL_Z), Blocks.STONE.defaultBlockState());
            }
        }
    }

    /** A player using a sign carrying a design on a face of a block of the site; what is left in their hand. */
    private static ItemStack hang(GameTestHelper helper, ServerPlayer player, Design design, BlockPos clicked,
        Direction face) {
        ItemStack stack = Signs.stackOf(design);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(clicked);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return player.getMainHandItem();
    }

    /** The wall built and a 2×2 sign hung on it by a survival player. */
    private static void hangTwoByTwo(GameTestHelper helper) {
        wall(helper);
        hang(helper, GameTestKit.player(helper, GameType.SURVIVAL), TWO_BY_TWO, CLICK, Direction.NORTH);
        checkHangs(helper, CELLS, Direction.NORTH);
    }

    private static BlockState at(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockState(helper.absolutePos(pos));
    }

    private static boolean isCell(GameTestHelper helper, BlockPos pos) {
        return at(helper, pos).getBlock() instanceof SignBlock;
    }

    /** Fails unless each block given is a cell, facing the way given, the anchor first, holding the 2×2 design. */
    private static void checkHangs(GameTestHelper helper, List<BlockPos> cells, Direction facing) {
        List<Cell> places = List.of(new Cell(0, 0), new Cell(1, 0), new Cell(0, 1), new Cell(1, 1));
        for (int i = 0; i < cells.size(); i++) {
            BlockState state = at(helper, cells.get(i));
            check(state.getBlock() instanceof SignBlock, "no cell at " + cells.get(i));
            check(state.getValue(SignBlock.FACING) == facing, "a cell facing " + state.getValue(SignBlock.FACING));
            check(SignBlock.cellOf(state).equals(places.get(i)), "cell " + SignBlock.cellOf(state) + " at "
                + cells.get(i) + ", not " + places.get(i));
        }
        check(designAt(helper, cells.get(0)) != null && designAt(helper, cells.get(0)).equals(TWO_BY_TWO),
            "the anchor holds " + designAt(helper, cells.get(0)));
    }

    private static Design designAt(GameTestHelper helper, BlockPos anchor) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(anchor)) instanceof SignBlockEntity sign
            ? sign.design() : null;
    }

    /** The Neon Signs lying on the site, as items. */
    private static List<ItemStack> signsDropped(GameTestHelper helper) {
        AABB site = new AABB(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)),
            Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(8, 5, 8))));
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, site).stream().map(ItemEntity::getItem)
            .filter(stack -> stack.getItem() instanceof SignItem).toList();
    }

    /** Fails unless the sign is gone, every cell of it, and so many signs lie on the site, each with the design. */
    private static void checkTakenDown(GameTestHelper helper, int dropped) {
        CELLS.forEach(cell -> check(!isCell(helper, cell), "a cell left at " + cell));
        List<ItemStack> signs = signsDropped(helper);
        int count = signs.stream().mapToInt(ItemStack::getCount).sum();
        check(count == dropped, count + " signs dropped, not " + dropped);
        signs.forEach(stack -> check(TWO_BY_TWO.equals(stack.get(Signs.designComponent())),
            "a sign dropped carrying " + stack.get(Signs.designComponent())));
    }

    private static void hangsWhole(GameTestHelper helper) {
        wall(helper);
        ItemStack left = hang(helper, GameTestKit.player(helper, GameType.SURVIVAL), TWO_BY_TWO, CLICK,
            Direction.NORTH);
        checkHangs(helper, CELLS, Direction.NORTH);
        check(left.isEmpty(), "the sign hung was not used up: " + left);
        ItemStack kept = hang(helper, GameTestKit.player(helper, GameType.CREATIVE), TWO_BY_TWO,
            new BlockPos(1, 1, WALL_Z), Direction.NORTH);
        check(kept.getCount() == 1, "a creative player's sign was used up");
    }

    /** Fails unless a sign hung so is refused: nothing placed, and the sign still in hand. */
    private static void checkRefused(GameTestHelper helper, BlockPos clicked, Direction face) {
        ItemStack left = hang(helper, GameTestKit.player(helper, GameType.SURVIVAL), TWO_BY_TWO, clicked, face);
        check(left.getCount() == 1, "a refused sign was used up");
        BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(7, 4, 7))
            .forEach(pos -> check(!isCell(helper, pos.immutable()), "a cell placed at " + pos));
    }

    private static void refusedWithoutRoom(GameTestHelper helper) {
        wall(helper);
        helper.setBlock(FAR_CELL, Blocks.GLASS.defaultBlockState());
        checkRefused(helper, CLICK, Direction.NORTH);
    }

    private static void refusedWithoutAWall(GameTestHelper helper) {
        wall(helper);
        helper.setBlock(FAR_CELL.relative(Direction.SOUTH), Blocks.AIR.defaultBlockState());
        checkRefused(helper, CLICK, Direction.NORTH);
    }

    private static void refusedOnAFloor(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 0, 2), Blocks.STONE.defaultBlockState());
        checkRefused(helper, new BlockPos(4, 0, 2), Direction.UP);
    }

    /**
     * A 1×1 design as large as designs get: 64 closed bold tubes of 16 points, every point far out on its grid, so its
     * bytes are close to the most a design takes.
     */
    private static Design largeOneByOne() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_POINTS / Limits.MAX_TUBES; i++) {
                points.add(Point.sharp(15 - i % 2, 15 - i / 2));
            }
            tubes.add(new Tube(points, true, 0xFFFFFF - tube, Thickness.BOLD, Effect.STEADY));
        }
        return Design.blank(1, 1).withTubes(tubes);
    }

    /**
     * Anchors carrying the large design fill the chunk of the sign's anchor, above the site, as many as its budget
     * holds beside the signs other tests left standing in it: one more large sign there is refused, and with one
     * anchor fewer it hangs.
     */
    private static void refusedPastTheChunksBudget(GameTestHelper helper) {
        wall(helper);
        Design large = largeOneByOne();
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(ANCHOR);
        int fit = (SignPlacing.CHUNK_BUDGET - SignPlacing.bytesInChunk(level, anchor)) / DesignCodecs.bytes(large);
        int chunkX = SectionPos.blockToSectionCoord(anchor.getX()) * 16;
        int chunkZ = SectionPos.blockToSectionCoord(anchor.getZ()) * 16;
        List<BlockPos> filled = new ArrayList<>();
        try {
            for (int i = 0; i < fit; i++) {
                BlockPos at = new BlockPos(chunkX + i % 16, anchor.getY() + 20 + i / 16 * 2, chunkZ + i / 16 % 16);
                level.setBlock(at, Signs.block().cell(Direction.NORTH, new Cell(0, 0), 1, 1, false, false),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                ((SignBlockEntity) level.getBlockEntity(at)).setDesign(large);
                filled.add(at);
            }
            ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
            hang(helper, player, large, CLICK, Direction.NORTH);
            check(!isCell(helper, ANCHOR), "a sign past its chunk's budget hung");
            BlockPos last = filled.remove(filled.size() - 1);
            level.setBlock(last, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            hang(helper, player, large, CLICK, Direction.NORTH);
            check(isCell(helper, ANCHOR), "a sign within its chunk's budget did not hang");
        } finally {
            filled.forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
    }

    private static void litCellsGiveLight(GameTestHelper helper) {
        hangTwoByTwo(helper);
        for (BlockPos cell : List.of(ANCHOR, RIGHT_OF_ANCHOR)) {
            check(at(helper, cell).getLightEmission() == Signs.LIGHT, "a lit cell gives "
                + at(helper, cell).getLightEmission());
        }
        for (BlockPos cell : List.of(ABOVE_ANCHOR, FAR_CELL)) {
            check(at(helper, cell).getLightEmission() == 0,
                "an unlit cell gives " + at(helper, cell).getLightEmission());
        }
    }

    /** A cell of the 2×2 sign broken by a player in a game mode, the sign taken down with so many drops. */
    private static void brokenBy(GameTestHelper helper, BlockPos cell, GameType mode, int dropped) {
        hangTwoByTwo(helper);
        ServerPlayer player = GameTestKit.player(helper, mode);
        check(player.gameMode.destroyBlock(helper.absolutePos(cell)), "the player could not break " + cell);
        checkTakenDown(helper, dropped);
    }

    private static void theWallGoing(GameTestHelper helper) {
        hangTwoByTwo(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(FAR_CELL.relative(Direction.SOUTH)), false);
        checkTakenDown(helper, 1);
    }

    private static void anExplosion(GameTestHelper helper) {
        hangTwoByTwo(helper);
        Vec3 middle = Vec3.atCenterOf(helper.absolutePos(ANCHOR));
        helper.getLevel().explode(null, middle.x, middle.y, middle.z, 1.5F, Level.ExplosionInteraction.BLOCK);
        checkTakenDown(helper, 1);
    }

    /** A cell other than the anchor set to air, as /setblock does, takes the sign down; the anchor drops it. */
    private static void setblockOnACell(GameTestHelper helper) {
        hangTwoByTwo(helper);
        helper.setBlock(FAR_CELL, Blocks.AIR.defaultBlockState());
        checkTakenDown(helper, 1);
    }

    /** A powered piston in front of a cell, pushing into it, cannot extend, and the cell stays. */
    private static void aPiston(GameTestHelper helper) {
        hangTwoByTwo(helper);
        BlockPos piston = RIGHT_OF_ANCHOR.relative(Direction.NORTH);
        helper.setBlock(piston.relative(Direction.WEST), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
        BlockPos pos = helper.absolutePos(piston);
        helper.getLevel().getBlockState(pos).triggerEvent(helper.getLevel(), pos, 0, Direction.SOUTH.get3DDataValue());
        check(!at(helper, piston).getValue(PistonBaseBlock.EXTENDED), "the piston extended into the sign");
        checkHangs(helper, CELLS, Direction.NORTH);
        check(signsDropped(helper).isEmpty(), "a piston made the sign drop");
    }

    /** Water beside the anchor, flowing on, neither washes it away nor flows into it. */
    private static void flowingWater(GameTestHelper helper) {
        hangTwoByTwo(helper);
        BlockPos water = ANCHOR.relative(Direction.EAST);
        helper.setBlock(water.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(water, Blocks.WATER.defaultBlockState());
        GameTestKit.tickFluid(helper, water);
        checkHangs(helper, CELLS, Direction.NORTH);
        check(!at(helper, ANCHOR).getValue(SignBlock.WATERLOGGED), "water flowed into the anchor");
        check(signsDropped(helper).isEmpty(), "water washed the sign away");
    }

    /** A sign hung with its anchor in water holds it; taken down, it drops one sign and leaves the water. */
    private static void aWaterloggedAnchor(GameTestHelper helper) {
        wall(helper);
        helper.setBlock(ANCHOR.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(ANCHOR, Blocks.WATER.defaultBlockState());
        hang(helper, GameTestKit.player(helper, GameType.SURVIVAL), TWO_BY_TWO, CLICK, Direction.NORTH);
        checkHangs(helper, CELLS, Direction.NORTH);
        check(at(helper, ANCHOR).getValue(SignBlock.WATERLOGGED), "the anchor did not hold its water");
        GameTestKit.player(helper, GameType.SURVIVAL).gameMode.destroyBlock(helper.absolutePos(FAR_CELL));
        checkTakenDown(helper, 1);
        check(at(helper, ANCHOR).getFluidState().getType() == Fluids.WATER, "the anchor's water went with it");
    }

    /** A cell with no anchor, told the block where its anchor should be changed, goes and drops nothing. */
    private static void anOrphanCell(GameTestHelper helper) {
        wall(helper);
        helper.getLevel().setBlock(helper.absolutePos(RIGHT_OF_ANCHOR),
            Signs.block().cell(Direction.NORTH, new Cell(1, 0), 2, 1, true, false),
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.setBlock(ANCHOR, Blocks.GLASS.defaultBlockState());
        check(!isCell(helper, RIGHT_OF_ANCHOR), "an orphan cell stayed");
        check(signsDropped(helper).isEmpty(), "an orphan cell dropped a sign");
    }

    /**
     * A sign and its wall saved as a structure, then placed from it turned a quarter clockwise, as a structure places
     * blocks with block entities last and loads their data after: every cell stands, facing east, and the anchor holds
     * the design it was saved with.
     */
    private static void fromAStructure(GameTestHelper helper) {
        hangTwoByTwo(helper);
        var template = GameTestKit.template(helper, new BlockPos(3, 1, 4), new BlockPos(2, 2, 2));
        NeonArtTests.clearSite(helper);
        BlockPos at = new BlockPos(2, 1, 2);
        template.placeInWorld(helper.getLevel(), helper.absolutePos(at), helper.absolutePos(at),
            new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), RandomSource.create(),
            Block.UPDATE_CLIENTS);
        List<BlockPos> cells = new ArrayList<>();
        BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(7, 4, 7)).forEach(pos -> {
            if (isCell(helper, pos.immutable())) {
                cells.add(pos.immutable());
            }
        });
        check(cells.size() == 4, cells.size() + " cells placed from the structure, not 4");
        BlockPos anchor = cells.stream().filter(pos -> SignBlock.isAnchor(at(helper, pos))).findFirst().orElseThrow();
        List<BlockPos> expected = List.of(new Cell(0, 0), new Cell(1, 0), new Cell(0, 1), new Cell(1, 1)).stream()
            .map(cell -> SignBlock.cellPos(anchor, Direction.EAST, cell)).toList();
        checkHangs(helper, expected, Direction.EAST);
    }

    /** Every cell's light switched, as an edit of the design does, leaves the sign whole. */
    private static void relighting(GameTestHelper helper) {
        hangTwoByTwo(helper);
        for (BlockPos cell : CELLS) {
            BlockState state = at(helper, cell);
            helper.setBlock(cell, state.setValue(SignBlock.LIT, !state.getValue(SignBlock.LIT)));
        }
        checkHangs(helper, CELLS, Direction.NORTH);
    }

    private static void picking(GameTestHelper helper) {
        hangTwoByTwo(helper);
        for (BlockPos cell : CELLS) {
            ItemStack picked = GameTestKit.picked(helper, cell);
            check(picked.getItem() instanceof SignItem && TWO_BY_TWO.equals(picked.get(Signs.designComponent())),
                "picking " + cell + " gave " + picked);
        }
    }

    /** The one line a sign's tooltip adds under its name, as its translation key and what it fills in. */
    private static String tooltipOf(ItemStack stack) {
        List<Component> lines = SignItem.described(stack);
        check(lines.size() == 1, lines.size() + " lines in a sign's tooltip");
        TranslatableContents said = (TranslatableContents) lines.get(0).getContents();
        return said.getKey() + java.util.Arrays.toString(said.getArgs());
    }

    /**
     * A sign without a design says it is blank, and one with a design its size, though no tube is drawn on it yet: a
     * board of that size, which hangs as one, where a blank sign does nothing.
     */
    private static void tooltip(GameTestHelper helper) {
        String blank = tooltipOf(Signs.blankStack());
        String twoByTwo = tooltipOf(Signs.stackOf(TWO_BY_TWO));
        String board = tooltipOf(Signs.stackOf(Design.blank(3, 2)));
        check(blank.equals("item.neonart.neon_sign.blank[]"), "a blank sign's tooltip says " + blank);
        check(twoByTwo.equals("item.neonart.neon_sign.size[2, 2]"), "a 2×2 sign's tooltip says " + twoByTwo);
        check(board.equals("item.neonart.neon_sign.size[3, 2]"), "a 3×2 board's tooltip says " + board);
    }

    /**
     * The advancement unlocking the sign's recipe in the recipe book loaded, rewarding the recipe alone: one the game
     * could not read is left out with no more than a line in the log. Holding its items unlocks it, as the playtest
     * checks in a dev client; a make-believe player's inventory tells no advancement of a change.
     */
    private static void recipeUnlocked(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var unlock = server.getAdvancements().get(Mc.id("recipes/misc/neon_sign"));
        check(unlock != null, "no advancement unlocks the sign's recipe");
        ResourceLocation recipe = Mc.id("neon_sign");
        //? if >1.21.1 {
        /*var rewarded = unlock.value().rewards().recipes().stream().map(key -> key.identifier()).toList();
        boolean known = server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.RECIPE, recipe)).isPresent();
        *///?} else {
        var rewarded = unlock.value().rewards().recipes();
        boolean known = server.getRecipeManager().byKey(recipe).isPresent();
        //?}
        check(rewarded.equals(List.of(recipe)), "the advancement rewards " + rewarded + ", not " + recipe);
        check(known, "the server has no recipe " + recipe);
    }

    /**
     * The anchor ctrl-picked, its block entity's data copied onto the item, gives a sign like any other of its design:
     * the design once, as its component, and no block entity data carrying it again, which would keep the sign from
     * stacking with others and double its bytes.
     */
    private static void pickingWithData(GameTestHelper helper) {
        hangTwoByTwo(helper);
        ItemStack picked = GameTestKit.pickedWithData(helper, ANCHOR);
        check(!picked.has(DataComponents.BLOCK_ENTITY_DATA), "the picked sign carries block entity data: "
            + picked.get(DataComponents.BLOCK_ENTITY_DATA));
        check(ItemStack.isSameItemSameComponents(picked, Signs.stackOf(TWO_BY_TWO)), "the picked sign is " + picked);
    }

    /**
     * An item carrying a design round-trips through the game's own item codec, signs of one design stack to 16, and a
     * saved item whose design breaks the limits does not load: the component goes through the design's own codecs.
     */
    private static void theItemsDesign(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        ItemStack stack = Signs.stackOf(TWO_BY_TWO);
        JsonElement saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        check(ItemStack.isSameItemSameComponents(stack, loaded), "the item came back as " + loaded);
        check(ItemStack.isSameItemSameComponents(stack, Signs.stackOf(TWO_BY_TWO)) && stack.getMaxStackSize() == 16,
            "signs of one design do not stack to 16");
        JsonObject broken = saved.deepCopy().getAsJsonObject();
        broken.getAsJsonObject("components").getAsJsonObject("neonart:design").addProperty("width", 9);
        check(ItemStack.CODEC.parse(ops, broken).result().isEmpty(), "an item with a design 9 blocks across loaded");
    }
}
