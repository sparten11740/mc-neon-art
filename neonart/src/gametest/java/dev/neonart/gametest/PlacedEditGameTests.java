package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.net.DesignPackets;
import dev.neonart.net.DesignPackets.EditHeldSign;
import dev.neonart.net.DesignPackets.EditPlacedSign;
import dev.neonart.net.rules.Edits.Outcome;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Editing a placed sign on the server (docs/backlog/17-editing-placed-signs.md), as a make-believe player: a sneak-use
 * with both hands empty opens an editing session, and the designer closing, as the packet's handler takes it, saves a
 * changed design into the sign, its cells lit anew. One is ignored, the sign left as it was, with no session open (none
 * opened by a use without sneaking, with something in hand, or by a player who may not build, or the last closed), the
 * sign gone or changed since it opened (another's edit saved, or another sign hung in its place), the design of another
 * size, the player too far, past the chunk's budget, unchanged, or too soon after the player's last saved edit. A
 * sneak-use too soon after the player's last opening opens nothing.
 */
final class PlacedEditGameTests {
    private static final int WALL_Z = 5;
    private static final BlockPos CLICK = new BlockPos(4, 1, WALL_Z);
    private static final Tube PINK = Tube.open(0xFF2D95, List.of(Point.sharp(2, 8), Point.sharp(14, 8)));
    private static final Tube BLUE = Tube.open(0x2D95FF, List.of(Point.sharp(18, 8), Point.sharp(30, 8)));
    /** A 2×1 design lighting its left cell alone, one lighting its right alone, and one lighting both. */
    private static final Design LEFT = Design.blank(2, 1).withTube(PINK);
    private static final Design RIGHT = Design.blank(2, 1).withTube(BLUE);
    private static final Design BOTH = LEFT.withTube(BLUE);

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private PlacedEditGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("a sneak-use opens a placed sign's designer and an edit saves, lit anew", PlacedEditGameTests::saved);
        tests.put("a use without sneaking, or with something in hand, opens nothing", PlacedEditGameTests::notOpened);
        tests.put("a player who may not build opens nothing", PlacedEditGameTests::notAllowed);
        tests.put("a designer closed without a design closes its session", PlacedEditGameTests::closedWithout);
        tests.put("a sneak-use too soon after the last opening opens nothing", PlacedEditGameTests::reopenedTooSoon);
        tests.put("a placed sign's edit from too far is ignored", PlacedEditGameTests::tooFar);
        tests.put("a placed sign's edit for a sign gone is ignored", PlacedEditGameTests::gone);
        tests.put("a placed sign's edit after another's saved is ignored", PlacedEditGameTests::savedByAnother);
        tests.put("a placed sign's edit after another sign hung in place is ignored", PlacedEditGameTests::replaced);
        tests.put("a placed sign's edit of another size is ignored", PlacedEditGameTests::resized);
        tests.put("a placed sign's edit past the chunk's budget is ignored", PlacedEditGameTests::pastBudget);
        tests.put("a placed sign's unchanged edit is ignored", PlacedEditGameTests::unchanged);
        tests.put("a placed sign's edit too soon after the last is ignored", PlacedEditGameTests::tooSoon);
        return tests;
    }

    /** The wall built across the site and a sign of a design hung on it, facing north; its anchor, absolute. */
    static BlockPos hung(GameTestHelper helper, Design design) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, WALL_Z), Blocks.STONE.defaultBlockState());
            }
        }
        SignPlacing placing = SignPlacing.at(helper.absolutePos(CLICK), Direction.NORTH, design);
        placing.place(helper.getLevel());
        return placing.anchor();
    }

    /**
     * A survival player, sneak-using the sign at its anchor with both hands empty, as the server takes a use, then
     * stocked to pay for edits (F20).
     */
    static ServerPlayer opened(GameTestHelper helper, BlockPos anchor) {
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        use(helper, player, anchor, true);
        GameTestKit.stocked(player);
        return player;
    }

    /** A player using a cell with what is in their main hand, sneaking or not, as the server takes a use. */
    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos cell, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cell), Direction.NORTH, cell, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** The design the sign anchored there holds, or none where it is gone. */
    @Nullable
    private static Design onWall(GameTestHelper helper, BlockPos anchor) {
        ServerLevel level = helper.getLevel();
        return level.getBlockState(anchor).getBlock() instanceof SignBlock
            ? SignBlock.designAt(level, level.getBlockState(anchor), anchor) : null;
    }

    /**
     * Fails unless the designer closing with a design (or none) becomes what it should, the sign then holding the
     * design given.
     */
    private static void checkClosed(GameTestHelper helper, ServerPlayer player, BlockPos anchor, @Nullable Design sent,
        Outcome outcome, @Nullable Design held) {
        Outcome was = DesignPackets.editPlacedSign(new EditPlacedSign(Optional.ofNullable(sent)), player);
        check(was == outcome, "the edit should be " + outcome + ", not " + was);
        Design now = onWall(helper, anchor);
        check(Objects.equals(now, held), "the sign should hold " + held + ", not " + now);
    }

    /** Whether a cell of the sign anchored there gives light. */
    private static boolean lit(GameTestHelper helper, BlockPos anchor, int col) {
        BlockPos cell = SignBlock.cellPos(anchor, Lie.upright(Direction.NORTH), new Cell(col, 0));
        return helper.getLevel().getBlockState(cell).getValue(SignBlock.LIT);
    }

    private static void saved(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        check(lit(helper, anchor, 0) && !lit(helper, anchor, 1), "the left cell alone should be lit as hung");
        checkClosed(helper, opened(helper, anchor), anchor, RIGHT, Outcome.SAVED, RIGHT);
        check(!lit(helper, anchor, 0) && lit(helper, anchor, 1), "the right cell alone should be lit once edited");
        helper.succeed();
    }

    private static void notOpened(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        use(helper, player, anchor, false);
        checkClosed(helper, player, anchor, RIGHT, Outcome.NO_SESSION, LEFT);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        use(helper, player, anchor, true);
        checkClosed(helper, player, anchor, RIGHT, Outcome.NO_SESSION, LEFT);
        helper.succeed();
    }

    private static void notAllowed(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = GameTestKit.player(helper, GameType.ADVENTURE);
        use(helper, player, anchor, true);
        checkClosed(helper, player, anchor, RIGHT, Outcome.NO_SESSION, LEFT);
        helper.succeed();
    }

    private static void closedWithout(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        checkClosed(helper, player, anchor, null, Outcome.UNCHANGED, LEFT);
        checkClosed(helper, player, anchor, RIGHT, Outcome.NO_SESSION, LEFT);
        helper.succeed();
    }

    private static void tooFar(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        Vec3 away = helper.absoluteVec(GameTestKit.STANDS_AT.add(0, 0, -12));
        player.setPos(away.x, away.y, away.z);
        checkClosed(helper, player, anchor, RIGHT, Outcome.TOO_FAR, LEFT);
        helper.succeed();
    }

    private static void gone(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        helper.getLevel().setBlockAndUpdate(anchor, Blocks.AIR.defaultBlockState());
        checkClosed(helper, player, anchor, RIGHT, Outcome.NOT_A_SIGN, null);
        helper.succeed();
    }

    /** Another player's edit saved while this one's designer is open, as the server saves one. */
    private static void savedByAnother(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        SignBlock.redesign(helper.getLevel(), anchor, RIGHT);
        checkClosed(helper, player, anchor, BOTH, Outcome.CHANGED, RIGHT);
        helper.succeed();
    }

    /** The sign taken down and another hung at its anchor while the designer is open: of its size, then of another. */
    private static void replaced(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        takenDown(helper, anchor);
        check(hung(helper, RIGHT).equals(anchor), "the other sign should hang at the same anchor");
        checkClosed(helper, player, anchor, BOTH, Outcome.CHANGED, RIGHT);
        player = opened(helper, anchor);
        takenDown(helper, anchor);
        Design small = Design.blank(1, 1).withTube(PINK);
        check(hung(helper, small).equals(anchor), "the small sign should hang at the same anchor");
        checkClosed(helper, player, anchor, BOTH, Outcome.CHANGED, small);
        helper.succeed();
    }

    /** A design of another size than the sign's. */
    private static void resized(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        checkClosed(helper, opened(helper, anchor), anchor, Design.blank(1, 1).withTube(PINK), Outcome.RESIZED, LEFT);
        helper.succeed();
    }

    /** Every cell of the 2×1 sign hung at an anchor taken away. */
    private static void takenDown(GameTestHelper helper, BlockPos anchor) {
        for (int col = 0; col < 2; col++) {
            BlockPos cell = SignBlock.cellPos(anchor, Lie.upright(Direction.NORTH), new Cell(col, 0));
            helper.getLevel().setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
        }
    }

    /**
     * Anchors carrying the large design fill the chunk until it has less room left than the edit would take, so the
     * edit is ignored; with one of them gone, it saves.
     */
    private static void pastBudget(GameTestHelper helper) {
        Design small = Design.blank(1, 1).withTube(PINK);
        BlockPos anchor = hung(helper, small);
        Design large = ChunkFiller.largeOneByOne();
        ServerLevel level = helper.getLevel();
        int growth = DesignCodecs.bytes(large) - DesignCodecs.bytes(small);
        int room = SignPlacing.CHUNK_BUDGET - SignPlacing.bytesInChunk(level, anchor);
        List<BlockPos> filled = new ArrayList<>();
        try {
            ChunkFiller.fill(level, anchor, large, (room - growth) / DesignCodecs.bytes(large) + 1, filled);
            checkClosed(helper, opened(helper, anchor), anchor, large, Outcome.CHUNK_FULL, small);
            ChunkFiller.clear(level, List.of(filled.remove(filled.size() - 1)));
            // In creative: the large design's glass is more than a stack, and paying is not what this tries.
            ServerPlayer creative = opened(helper, anchor);
            creative.setGameMode(GameType.CREATIVE);
            checkClosed(helper, creative, anchor, large, Outcome.SAVED, large);
        } finally {
            ChunkFiller.clear(level, filled);
        }
        helper.succeed();
    }

    private static void unchanged(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        checkClosed(helper, opened(helper, anchor), anchor, LEFT, Outcome.UNCHANGED, LEFT);
        helper.succeed();
    }

    private static void reopenedTooSoon(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        checkClosed(helper, player, anchor, null, Outcome.UNCHANGED, LEFT);
        use(helper, player, anchor, true);
        checkClosed(helper, player, anchor, RIGHT, Outcome.NO_SESSION, LEFT);
        helper.succeed();
    }

    /** A held sign's edit saved while the placed sign's designer is open: a player's edits of either kind wait. */
    private static void tooSoon(GameTestHelper helper) {
        BlockPos anchor = hung(helper, LEFT);
        ServerPlayer player = opened(helper, anchor);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Signs.item()));
        Outcome held = DesignPackets.editHeldSign(new EditHeldSign(false, RIGHT), player);
        check(held == Outcome.SAVED, "the held sign's edit should be saved, not " + held);
        checkClosed(helper, player, anchor, BOTH, Outcome.TOO_SOON, LEFT);
        helper.succeed();
    }
}
