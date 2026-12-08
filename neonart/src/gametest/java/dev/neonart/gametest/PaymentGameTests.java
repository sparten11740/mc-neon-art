package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.mc.Mc;
import dev.neonart.net.DesignPackets;
import dev.neonart.net.DesignPackets.EditHeldSign;
import dev.neonart.net.DesignPackets.EditPlacedSign;
import dev.neonart.net.rules.Edits.Outcome;
import dev.neonart.sign.Signs;
import dev.neonart.survival.PlayerPurse;
import dev.neonart.survival.rules.Bill;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Paying for a sign on the server (docs/backlog/20-paying-for-signs.md), as a make-believe player's edits reach the
 * packets' handlers: Done takes a held sign's bill from the inventory, or with anything missing takes nothing and saves
 * nothing; it designs one sign of a stack, in either hand, the rest given back, or dropped where the inventory is full;
 * an edit of a placed sign, or of a held one, pays what it adds and gives back what it takes away, dropped where the
 * inventory is full; creative pays nothing and is given nothing; a name that is no item's is neither put away nor
 * dropped, rather than looping. The game rule is played (tools/playtest.mjs), as it is the whole server's and tests run
 * side by side.
 */
final class PaymentGameTests {
    private static final int PINK = 0xFF2D95;
    /** A 2×1 design of a 24-pixel pink tube: a copper ingot, two glass panes and a magenta dye. */
    private static final Design DRAWN = Design.blank(2, 1)
        .withTube(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
    private static final String MAGENTA = "minecraft:magenta_dye";
    private static final int STACK = 16;

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private PaymentGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("Done takes a held sign's bill from the inventory", PaymentGameTests::heldPays);
        tests.put("Done with an item missing takes nothing and saves nothing", PaymentGameTests::heldRefused);
        tests.put("Done designs one sign of a stack in hand, the rest given back",
            helper -> oneOfAStack(helper, InteractionHand.MAIN_HAND));
        tests.put("Done designs one sign of a stack in the off hand, the rest given back",
            helper -> oneOfAStack(helper, InteractionHand.OFF_HAND));
        tests.put("the rest of a stack is dropped where the inventory is full", PaymentGameTests::restDropped);
        tests.put("an edit of a placed sign gives back what it takes away", PaymentGameTests::placedGivesBack);
        tests.put("what an edit gives back is dropped where the inventory is full", PaymentGameTests::givenBackDropped);
        tests.put("creative pays nothing", PaymentGameTests::creativeFree);
        tests.put("a held sign's edit pays what it adds and gives back what it takes away",
            PaymentGameTests::heldPaysTheDifference);
        tests.put("creative is given nothing back", PaymentGameTests::creativeGivenNothing);
        tests.put("a name that is no item's is put away and dropped as nothing", PaymentGameTests::noItem);
        return tests;
    }

    /** A player in a mode holding a stack in a hand and carrying some of each item named. */
    private static ServerPlayer holding(GameTestHelper helper, GameType mode, InteractionHand hand, ItemStack held,
        Map<String, Integer> items) {
        ServerPlayer player = GameTestKit.player(helper, mode);
        player.setItemInHand(hand, held);
        items.forEach((item, count) -> player.getInventory().add(new ItemStack(Mc.item(item), count)));
        return player;
    }

    /** A stack of blank signs. */
    private static ItemStack blanks(int count) {
        ItemStack blanks = Signs.blankStack();
        blanks.setCount(count);
        return blanks;
    }

    /** A design sent for a hand, as the handler takes it from the player; what became of it. */
    private static Outcome send(ServerPlayer player, InteractionHand hand, Design design) {
        return DesignPackets.editHeldSign(new EditHeldSign(hand == InteractionHand.OFF_HAND, design), player);
    }

    /** How many of an item the player carries. */
    private static int carried(ServerPlayer player, String item) {
        return new PlayerPurse(player).count(item);
    }

    /** How many Neon Signs carrying a design, or blank, the player carries in every slot but the hand's. */
    private static int signsBesides(ServerPlayer player, InteractionHand hand, @Nullable Design design) {
        Inventory inventory = player.getInventory();
        ItemStack inHand = player.getItemInHand(hand);
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            boolean sign = stack != inHand && stack.is(Signs.item());
            count += sign && Objects.equals(stack.get(Signs.designComponent()), design) ? stack.getCount() : 0;
        }
        return count;
    }

    /** How many items matching a test lie dropped round the player: counted, then taken away. */
    private static int dropped(ServerPlayer player, Predicate<ItemStack> matching) {
        int count = 0;
        for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class,
            player.getBoundingBox().inflate(4))) {
            if (matching.test(entity.getItem())) {
                count += entity.getItem().getCount();
                entity.discard();
            }
        }
        return count;
    }

    /** Every empty main slot, and the off hand, filled with stone. */
    private static void filled(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, new ItemStack(Items.STONE, 64));
            }
        }
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
    }

    private static void heldPays(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND, blanks(1),
            Map.of(Bill.COPPER, 1, Bill.GLASS, 3, MAGENTA, 1));
        Outcome was = send(player, InteractionHand.MAIN_HAND, DRAWN);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        check(DRAWN.equals(player.getMainHandItem().get(Signs.designComponent())), "the sign took no design");
        check(carried(player, Bill.COPPER) == 0 && carried(player, Bill.GLASS) == 1 && carried(player, MAGENTA) == 0,
            "the player should carry 0 copper, 1 glass and 0 dye, not " + carried(player, Bill.COPPER) + ", "
                + carried(player, Bill.GLASS) + " and " + carried(player, MAGENTA));
        helper.succeed();
    }

    private static void heldRefused(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND, blanks(STACK),
            Map.of(Bill.COPPER, 1, Bill.GLASS, 1));
        Outcome was = send(player, InteractionHand.MAIN_HAND, DRAWN);
        check(was == Outcome.UNPAID, "the edit should be unpaid, not " + was);
        ItemStack hand = player.getMainHandItem();
        check(hand.get(Signs.designComponent()) == null && hand.getCount() == STACK,
            "the hand holds " + hand.getCount() + " signs carrying " + hand.get(Signs.designComponent()));
        check(carried(player, Bill.COPPER) == 1 && carried(player, Bill.GLASS) == 1,
            "the player should still carry 1 copper and 1 glass, not " + carried(player, Bill.COPPER) + " and "
                + carried(player, Bill.GLASS));
        helper.succeed();
    }

    private static void oneOfAStack(GameTestHelper helper, InteractionHand hand) {
        ServerPlayer player = holding(helper, GameType.SURVIVAL, hand, blanks(STACK), Map.of());
        GameTestKit.stocked(player);
        Outcome was = send(player, hand, DRAWN);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        ItemStack held = player.getItemInHand(hand);
        check(DRAWN.equals(held.get(Signs.designComponent())) && held.getCount() == 1,
            "the hand holds " + held.getCount() + " signs carrying " + held.get(Signs.designComponent()));
        check(signsBesides(player, hand, null) == STACK - 1 && signsBesides(player, hand, DRAWN) == 0,
            "besides the hand, the player carries " + signsBesides(player, hand, null) + " blank signs and "
                + signsBesides(player, hand, DRAWN) + " designed");
        helper.succeed();
    }

    private static void restDropped(GameTestHelper helper) {
        // More of each than the bill takes, so no slot empties to take the rest.
        ServerPlayer player = holding(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND, blanks(STACK),
            Map.of(Bill.COPPER, 2, Bill.GLASS, 3, MAGENTA, 2));
        filled(player);
        Outcome was = send(player, InteractionHand.MAIN_HAND, DRAWN);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        int blanksDropped = dropped(player, stack -> stack.is(Signs.item())
            && stack.get(Signs.designComponent()) == null);
        check(player.getMainHandItem().getCount() == 1 && signsBesides(player, InteractionHand.MAIN_HAND, null) == 0
            && blanksDropped == STACK - 1, "the hand holds " + player.getMainHandItem().getCount() + ", the inventory "
                + signsBesides(player, InteractionHand.MAIN_HAND, null) + " blanks, " + blanksDropped + " dropped");
        helper.succeed();
    }

    private static void placedGivesBack(GameTestHelper helper) {
        BlockPos anchor = PlacedEditGameTests.hung(helper, DRAWN.withBacking(Backing.BOARD));
        ServerPlayer player = PlacedEditGameTests.opened(helper, anchor);
        int before = carried(player, Bill.CONCRETE);
        Outcome was = DesignPackets.editPlacedSign(new EditPlacedSign(Optional.of(DRAWN)), player);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        check(carried(player, Bill.CONCRETE) == before + 2, "the player carries " + carried(player, Bill.CONCRETE)
            + " black concrete, not " + (before + 2));
        helper.succeed();
    }

    private static void givenBackDropped(GameTestHelper helper) {
        BlockPos anchor = PlacedEditGameTests.hung(helper, DRAWN.withBacking(Backing.BOARD));
        ServerPlayer player = PlacedEditGameTests.opened(helper, anchor);
        player.getInventory().clearContent();
        filled(player);
        Outcome was = DesignPackets.editPlacedSign(new EditPlacedSign(Optional.of(DRAWN)), player);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        int concrete = dropped(player, stack -> stack.is(Mc.item(Bill.CONCRETE)));
        check(concrete == 2 && carried(player, Bill.CONCRETE) == 0, "the player carries "
            + carried(player, Bill.CONCRETE) + " black concrete, " + concrete + " dropped, not 0 and 2");
        helper.succeed();
    }

    private static void creativeFree(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GameType.CREATIVE, InteractionHand.MAIN_HAND, blanks(1), Map.of());
        Outcome was = send(player, InteractionHand.MAIN_HAND, DRAWN);
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        check(DRAWN.equals(player.getMainHandItem().get(Signs.designComponent())), "the sign took no design");
        helper.succeed();
    }

    /**
     * A held sign carrying the pink tube, a second drawn beside it: what it adds taken, the first tube's bill not paid
     * again; the second taken away again: what it took given back.
     */
    private static void heldPaysTheDifference(GameTestHelper helper) {
        ItemStack held = Signs.stackOf(DRAWN);
        ServerPlayer player = holding(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND, held,
            Map.of(Bill.COPPER, 8, Bill.GLASS, 8, MAGENTA, 8));
        Design twice = DRAWN.withTube(Tube.open(PINK, List.of(Point.sharp(4, 4), Point.sharp(28, 4))));
        Bill added = Bill.of(twice).minus(Bill.of(DRAWN));
        Map<String, Integer> before = Map.of(Bill.COPPER, carried(player, Bill.COPPER), Bill.GLASS,
            carried(player, Bill.GLASS), MAGENTA, carried(player, MAGENTA));
        Outcome was = send(player, InteractionHand.MAIN_HAND, twice);
        check(was == Outcome.SAVED, "the tube added should be saved, not " + was);
        check(!added.isEmpty(), "a second tube should add to the bill");
        before.forEach((item, count) -> check(carried(player, item) == count - added.count(item), "the player carries "
            + carried(player, item) + " " + item + ", not " + (count - added.count(item))));
        // The last saved edit forgotten, so the next is not too soon.
        DesignPackets.forget(player);
        Outcome undone = send(player, InteractionHand.MAIN_HAND, DRAWN);
        check(undone == Outcome.SAVED, "the tube taken away should be saved, not " + undone);
        before.forEach((item, count) -> check(carried(player, item) == count, "given back, the player carries "
            + carried(player, item) + " " + item + ", not " + count));
        helper.succeed();
    }

    /** A creative player taking the tube off a held sign: nothing given back, as nothing was taken. */
    private static void creativeGivenNothing(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GameType.CREATIVE, InteractionHand.MAIN_HAND, Signs.stackOf(DRAWN),
            Map.of());
        Outcome was = send(player, InteractionHand.MAIN_HAND, Design.blank(2, 1));
        check(was == Outcome.SAVED, "the edit should be saved, not " + was);
        check(Bill.ITEMS.stream().allMatch(item -> carried(player, item) == 0), "a creative player was given "
            + Bill.ITEMS.stream().filter(item -> carried(player, item) > 0).toList());
        check(dropped(player, stack -> true) == 0, "nothing should be dropped");
        helper.succeed();
    }

    private static void noItem(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND, blanks(1), Map.of());
        PlayerPurse purse = new PlayerPurse(player);
        int left = purse.put("minecraft:no_such_item", 3);
        purse.drop("minecraft:no_such_item", 3);
        check(left == 3, "3 of no item should be left over, not " + left);
        check(dropped(player, stack -> true) == 0, "nothing should be dropped");
        helper.succeed();
    }
}
