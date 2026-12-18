package dev.neonart.gametest;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.net.DesignPackets;
import dev.neonart.net.DesignPackets.EditHeldSign;
import dev.neonart.net.rules.Edits.Outcome;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.Signs;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * The held designer's edits on the server (docs/backlog/05-designer.md), each sent as the packet's handler takes it
 * from a make-believe player: a changed design saved into the sign in that hand, and one ignored, the hand left as it
 * was, where no Neon Sign is in that hand, the design is the sign's own, or the player's last edit was too soon.
 */
final class EditGameTests {
    private static final Design CARRIED = Design.blank(1, 1)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(2, 8), Point.sharp(14, 8))));
    private static final Design SENT = CARRIED.withTube(Tube.open(0x2D95FF, List.of(Point.sharp(2, 4),
        Point.sharp(14, 4))));
    private static final Design SENT_AGAIN = SENT.withTube(Tube.open(0x2D95FF, List.of(Point.sharp(2, 12),
        Point.sharp(14, 12))));

    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = tests();

    private EditGameTests() {
    }

    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("an edit saves into the sign in hand", helper -> saved(helper, InteractionHand.MAIN_HAND));
        tests.put("an edit saves into the sign in the off hand", helper -> saved(helper, InteractionHand.OFF_HAND));
        tests.put("a blank sign takes its first design", EditGameTests::blankSign);
        tests.put("an edit without a sign in that hand is ignored", EditGameTests::notASign);
        tests.put("an edit for the other hand is ignored", EditGameTests::otherHand);
        tests.put("an unchanged edit is ignored", EditGameTests::unchanged);
        tests.put("an edit too soon after the last is ignored", EditGameTests::tooSoon);
        return tests;
    }

    /** A survival player holding a stack in a hand, stocked to pay for edits (F20). */
    private static ServerPlayer holding(GameTestHelper helper, InteractionHand hand, ItemStack stack) {
        ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
        player.setItemInHand(hand, stack);
        GameTestKit.stocked(player);
        return player;
    }

    /** A design sent for a hand, as the handler takes it from the player; what became of it. */
    private static Outcome send(ServerPlayer player, InteractionHand hand, Design design) {
        return DesignPackets.editHeldSign(new EditHeldSign(hand == InteractionHand.OFF_HAND, design), player);
    }

    /** Fails unless a design sent became what it should, and the hand then carries the design given. */
    private static void checkSent(ServerPlayer player, InteractionHand hand, Design design, Outcome outcome,
        Design carried) {
        Outcome was = send(player, hand, design);
        GameTestKit.check(was == outcome, "the edit should be " + outcome + ", not " + was);
        ItemStack stack = player.getItemInHand(hand);
        GameTestKit.check(stack.is(Signs.item()), "the hand should still hold a Neon Sign, not " + stack);
        Design now = SignDesigns.of(stack);
        GameTestKit.check(Objects.equals(now, carried), "the sign should carry " + carried + ", not " + now);
    }

    private static void saved(GameTestHelper helper, InteractionHand hand) {
        checkSent(holding(helper, hand, Signs.stackOf(CARRIED)), hand, SENT, Outcome.SAVED, SENT);
        helper.succeed();
    }

    private static void blankSign(GameTestHelper helper) {
        ServerPlayer player = holding(helper, InteractionHand.MAIN_HAND, new ItemStack(Signs.item()));
        checkSent(player, InteractionHand.MAIN_HAND, SENT, Outcome.SAVED, SENT);
        helper.succeed();
    }

    private static void notASign(GameTestHelper helper) {
        ServerPlayer player = holding(helper, InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        Outcome was = send(player, InteractionHand.MAIN_HAND, SENT);
        GameTestKit.check(was == Outcome.NOT_A_SIGN, "the edit should be ignored, not " + was);
        ItemStack stack = player.getMainHandItem();
        GameTestKit.check(stack.is(Items.STONE) && SignDesigns.of(stack) == null,
            "the stone should be left as it was, not " + stack);
        helper.succeed();
    }

    private static void otherHand(GameTestHelper helper) {
        ServerPlayer player = holding(helper, InteractionHand.MAIN_HAND, Signs.stackOf(CARRIED));
        Outcome was = send(player, InteractionHand.OFF_HAND, SENT);
        GameTestKit.check(was == Outcome.NOT_A_SIGN, "the edit for the empty off hand should be ignored, not " + was);
        checkSent(player, InteractionHand.MAIN_HAND, CARRIED, Outcome.UNCHANGED, CARRIED);
        helper.succeed();
    }

    private static void unchanged(GameTestHelper helper) {
        ServerPlayer player = holding(helper, InteractionHand.MAIN_HAND, Signs.stackOf(CARRIED));
        checkSent(player, InteractionHand.MAIN_HAND, CARRIED, Outcome.UNCHANGED, CARRIED);
        helper.succeed();
    }

    private static void tooSoon(GameTestHelper helper) {
        ServerPlayer player = holding(helper, InteractionHand.MAIN_HAND, Signs.stackOf(CARRIED));
        checkSent(player, InteractionHand.MAIN_HAND, SENT, Outcome.SAVED, SENT);
        checkSent(player, InteractionHand.MAIN_HAND, SENT_AGAIN, Outcome.TOO_SOON, SENT);
        helper.succeed();
    }
}
