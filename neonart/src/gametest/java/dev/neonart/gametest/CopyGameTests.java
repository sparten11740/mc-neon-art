package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.Signs;
import dev.neonart.survival.PlayerPurse;
import dev.neonart.survival.rules.Bill;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Copying a hung sign's design (docs/backlog/12-saved-designs.md): a blank Neon Sign used while sneaking on any cell of
 * a hung 2×2 sign takes its design, alone in the hand, or as one sign given from a stack, or kept blank by a creative
 * player, who is given the copy; a sign carrying a design of its own keeps it, and a blank one used without sneaking
 * copies nothing. A wall of stone stands across the site at z 5; the sign hangs on its north face, its anchor at 4, 1,
 * 4 and its cells running west and up.
 */
final class CopyGameTests {
    private static final int WALL_Z = 5;
    private static final BlockPos FAR_CELL = new BlockPos(3, 2, 4);
    /** The hung sign's design: a pink tube along its bottom row. */
    private static final Design HUNG = Design.blank(2, 2)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
    /** Another design, which a sign in hand may carry already. */
    private static final Design OWN = Design.blank(1, 1)
        .withTube(Tube.open(0x40E0FF, List.of(Point.sharp(2, 2), Point.sharp(14, 14))));

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private CopyGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("a blank sign sneak-used on a hung sign copies its design", CopyGameTests::copiesIntoTheHand);
        tests.put("one of a stack of blanks takes the copy", CopyGameTests::oneOfAStack);
        tests.put("a creative player keeps the blank and is given the copy", CopyGameTests::creativeKeepsTheBlank);
        tests.put("a designed sign sneak-used on a hung sign keeps its own", CopyGameTests::aDesignedSignKeepsItsOwn);
        tests.put("a blank sign used without sneaking copies nothing", CopyGameTests::notSneaking);
        tests.put("copying in survival pays the design's bill", CopyGameTests::paysTheBill);
        tests.put("copying with an item missing copies nothing", CopyGameTests::lackingCopiesNothing);
        return tests;
    }

    /**
     * The wall built and the 2×2 sign hung on it; a player in a mode holding a stack, sneaking or not, stocked to pay
     * for a copy (F20).
     */
    private static ServerPlayer hungAndHeld(GameTestHelper helper, GameType mode, ItemStack held, boolean sneaking) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, WALL_Z), Blocks.STONE.defaultBlockState());
            }
        }
        SignPlacing.at(helper.absolutePos(new BlockPos(4, 1, WALL_Z)), Direction.NORTH, HUNG).place(helper.getLevel());
        ServerPlayer player = GameTestKit.player(helper, mode);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        GameTestKit.stocked(player);
        player.setShiftKeyDown(sneaking);
        return player;
    }

    /** The player's sign in hand used on the front of the sign's upper right cell. */
    private static void useOnTheSign(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(FAR_CELL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setShiftKeyDown(false);
    }

    /** How many signs carrying a design the player holds anywhere in their inventory. */
    private static int carrying(ServerPlayer player, Design design) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            count += Objects.equals(stack.get(Signs.designComponent()), design) ? stack.getCount() : 0;
        }
        return count;
    }

    private static void copiesIntoTheHand(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, Signs.blankStack(), true);
        useOnTheSign(helper, player);
        ItemStack hand = player.getMainHandItem();
        check(HUNG.equals(hand.get(Signs.designComponent())) && hand.getCount() == 1,
            "the sign in hand carries " + hand.get(Signs.designComponent()) + ", " + hand.getCount() + " of them");
    }

    private static void oneOfAStack(GameTestHelper helper) {
        ItemStack blanks = Signs.blankStack();
        blanks.setCount(3);
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, blanks, true);
        useOnTheSign(helper, player);
        ItemStack hand = player.getMainHandItem();
        check(hand.get(Signs.designComponent()) == null && hand.getCount() == 2,
            "the stack in hand is " + hand.getCount() + " signs carrying " + hand.get(Signs.designComponent()));
        check(carrying(player, HUNG) == 1, "the player holds " + carrying(player, HUNG) + " copies");
    }

    private static void creativeKeepsTheBlank(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.CREATIVE, Signs.blankStack(), true);
        useOnTheSign(helper, player);
        ItemStack hand = player.getMainHandItem();
        check(hand.get(Signs.designComponent()) == null && hand.getCount() == 1,
            "the sign in hand carries " + hand.get(Signs.designComponent()) + ", " + hand.getCount() + " of them");
        check(carrying(player, HUNG) == 1, "the player holds " + carrying(player, HUNG) + " copies");
    }

    private static void aDesignedSignKeepsItsOwn(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, Signs.stackOf(OWN), true);
        useOnTheSign(helper, player);
        check(OWN.equals(player.getMainHandItem().get(Signs.designComponent())),
            "the sign in hand now carries " + player.getMainHandItem().get(Signs.designComponent()));
        check(carrying(player, HUNG) == 0, "the player holds " + carrying(player, HUNG) + " copies");
    }

    private static void notSneaking(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, Signs.blankStack(), false);
        useOnTheSign(helper, player);
        check(player.getMainHandItem().get(Signs.designComponent()) == null, "the sign in hand took a design");
        check(carrying(player, HUNG) == 0, "the player holds " + carrying(player, HUNG) + " copies");
    }

    /** The copy's bill, the hung design's in full, taken from the stocked inventory. */
    private static void paysTheBill(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, Signs.blankStack(), true);
        useOnTheSign(helper, player);
        check(carrying(player, HUNG) == 1, "the player holds " + carrying(player, HUNG) + " copies");
        PlayerPurse purse = new PlayerPurse(player);
        for (Map.Entry<String, Integer> item : Bill.of(HUNG).items().entrySet()) {
            int left = purse.count(item.getKey());
            check(left == 64 - item.getValue(), "the player holds " + left + " " + item.getKey() + ", not "
                + (64 - item.getValue()));
        }
        helper.succeed();
    }

    /** No glass panes: the copy refused, nothing taken, the blank kept. */
    private static void lackingCopiesNothing(GameTestHelper helper) {
        ServerPlayer player = hungAndHeld(helper, GameType.SURVIVAL, Signs.blankStack(), true);
        PlayerPurse purse = new PlayerPurse(player);
        purse.take(Bill.GLASS, purse.count(Bill.GLASS));
        useOnTheSign(helper, player);
        ItemStack hand = player.getMainHandItem();
        check(hand.get(Signs.designComponent()) == null && hand.getCount() == 1,
            "the sign in hand carries " + hand.get(Signs.designComponent()) + ", " + hand.getCount() + " of them");
        check(carrying(player, HUNG) == 0, "the player holds " + carrying(player, HUNG) + " copies");
        check(purse.count(Bill.COPPER) == 64, "the player holds " + purse.count(Bill.COPPER) + " copper, not 64");
        helper.succeed();
    }
}
