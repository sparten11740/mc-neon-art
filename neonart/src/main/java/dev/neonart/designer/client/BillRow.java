package dev.neonart.designer.client;

import dev.neonart.NeonArt;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.mc.Mc;
import dev.neonart.survival.PlayerPurse;
import dev.neonart.survival.rules.Bill;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The bill in the designer, in survival (docs/backlog/19-survival-bill.md): what saving the design takes, item by item,
 * as {@link Bill} works it out against the design the sign carried before (none for a blank sign, which has paid for
 * its first block only), how many of each the player lacks, and what it gives back. Drawn as the items' icons with
 * their counts in a span along the top, where the title is drawn otherwise: a count white, red where the player lacks
 * some, green with a plus for what is given back; where they don't all fit, the last shown says how many more. The icon
 * under the mouse is explained in the hint. Nothing in creative, nor where the server says signs are free (F20). Done
 * waits while the player lacks anything the bill takes.
 */
final class BillRow {
    private static final String KEY = NeonArt.MOD_ID + ".designer.bill.";
    // An icon's room across, in the screen's units: 16 and a gap.
    private static final int STEP = 18;
    private static final int ICON = 16;
    // A count wider than any bill's, for the hint's room: 1024 points bouncing across an 8 × 3 sign's diagonal, the
    // longest a sign has, make under 9000 panes, drawn at most as +8k. More points allowed may need a wider slot.
    private static final int WIDEST = 99_999;

    /**
     * An item the bill shows: how many it takes, or gives back, how many of those the player lacks, and the key of why
     * it is billed.
     */
    record Shown(String item, int count, int lacking, boolean back, String why) {
    }

    // Whether the server last said signs are free where the player stands; none said, they are not.
    private static volatile boolean signsFree;

    private final Bill before;
    // The design the designer opened on, which Done leaves as it was: nothing billed while the design is still it.
    private final Design opened;
    // The design last billed and its bill, so a design is billed once however many frames show it.
    @Nullable
    private Design billed;
    private Bill bill = Bill.NONE;

    /**
     * The bill of a sign that carried a design before, or none for a blank sign, the designer opened on a design: the
     * one carried, or a blank one's first.
     */
    BillRow(@Nullable Design carried, Design opened) {
        before = carried == null ? Bill.NONE : Bill.of(carried);
        this.opened = opened;
    }

    /** What the server says: whether signs are free where the player stands, so nothing is billed. */
    static void toldFree(boolean free) {
        signsFree = free;
    }

    /**
     * What the bill shows for a design, the player carrying what they do: what it takes first, what the player lacks
     * of it before the rest, so a span too short for every item still shows those, then what it gives back; nothing in
     * creative, where signs are free, with no player, or for the design opened on, which Done leaves as it was.
     */
    List<Shown> shown(Design design, @Nullable Player player) {
        if (player == null || player.isCreative() || signsFree || design.equals(opened)) {
            return List.of();
        }
        if (!design.equals(billed)) {
            bill = Bill.of(design).minus(before);
            billed = design;
        }
        Bill paid = bill.paid();
        Bill lacking = paid.lacking(new PlayerPurse(player)::count);
        List<Shown> shown = new ArrayList<>();
        boolean acrylic = design.backing() == Backing.ACRYLIC;
        paid.items().forEach((item, count) -> shown.add(new Shown(item, count, lacking.count(item), false,
            reason(item, acrylic))));
        shown.sort(Comparator.comparing(item -> item.lacking() == 0));
        bill.returned().items().forEach((item, count) -> shown.add(new Shown(item, count, 0, true,
            reason(item, acrylic))));
        return shown;
    }

    /** The items shown drawn along a span of the screen, from left to right, their icons' tops at a height. */
    void draw(GuiGraphics graphics, Font font, List<Shown> shown, int from, int to, int top) {
        int fit = fit(shown, from, to);
        int left = left(shown, from, to);
        for (int index = 0; index < fit; index++) {
            Shown item = shown.get(index);
            int x = left + index * STEP;
            ItemStack stack = new ItemStack(Mc.item(item.item()));
            ChatFormatting color = item.back() ? ChatFormatting.GREEN : item.lacking() > 0 ? ChatFormatting.RED
                : ChatFormatting.WHITE;
            graphics.renderItem(stack, x, top);
            graphics.renderItemDecorations(font, stack, x, top, color + (item.back() ? "+" : "") + count(item.count()));
        }
        if (fit < shown.size()) {
            String more = "+" + (shown.size() - fit);
            graphics.drawString(font, more, left + fit * STEP, Chrome.textTop(top, ICON, font.lineHeight), Chrome.TEXT);
        }
    }

    /** What the hint says of the item whose icon is under the mouse, drawn along a span at a height; none off them. */
    Optional<Component> hint(List<Shown> shown, int from, int to, int top, double mouseX, double mouseY) {
        int left = left(shown, from, to);
        int index = (int) Math.floor((mouseX - left) / STEP);
        boolean over = mouseX >= left && mouseY >= top && mouseY < top + ICON && mouseX - left - index * STEP < ICON;
        return over && index < fit(shown, from, to) ? Optional.of(said(shown.get(index))) : Optional.empty();
    }

    /** What the hint says of an item shown: how many, of what and why, and how many the player lacks. */
    static Component said(Shown item) {
        Component name = new ItemStack(Mc.item(item.item())).getHoverName();
        if (item.back()) {
            return Component.translatable(KEY + "back", item.count(), name);
        }
        Component why = Component.translatable(KEY + item.why(), item.count(), name);
        return item.lacking() > 0 ? Component.translatable(KEY + "lacking", why, item.lacking()) : why;
    }

    /** Whether Done waits on a bill shown: while the player lacks any of what it takes. */
    static boolean waiting(List<Shown> shown) {
        return shown.stream().anyMatch(item -> item.lacking() > 0);
    }

    /** What the hint says as Done waits on a bill. */
    static Component waited() {
        return Component.translatable(KEY + "waiting");
    }

    /** Everything the hint may say of a bill, of any item, as Done waits on one, for the room it may take. */
    static Stream<Component> hints() {
        return Stream.concat(Stream.of(waited()), Bill.ITEMS.stream().flatMap(item -> Stream.of(false, true)
            .flatMap(acrylic -> Stream.of(said(new Shown(item, WIDEST, WIDEST, false, reason(item, acrylic))),
                said(new Shown(item, WIDEST, 0, true, reason(item, acrylic)))))));
    }

    /**
     * Where the items shown lie along a span at a height: the first icon's left and top, the step to the next, and how
     * many are drawn, as x,y,step,drawn; none for none.
     */
    static String at(List<Shown> shown, int from, int to, int top) {
        return shown.isEmpty() ? "" : left(shown, from, to) + "," + top + "," + STEP + "," + fit(shown, from, to);
    }

    /** What a play test reads of the items shown: each as item=count, +count given back, /lacking. */
    static String report(List<Shown> shown) {
        return String.join(" ", shown.stream().map(item -> item.item().replace("minecraft:", "") + "="
            + (item.back() ? "+" : "") + item.count() + (item.lacking() > 0 ? "/" + item.lacking() : "")).toList());
    }

    // A count as drawn on its icon, within its 18 units: in full below 1000, in thousands above, as 7k; the hint says
    // it in full.
    private static String count(int count) {
        return count < 1000 ? String.valueOf(count) : count / 1000 + "k";
    }

    // How many items fit along a span: all, or as many as leave room for how many more.
    private static int fit(List<Shown> shown, int from, int to) {
        int room = Math.max(0, (to - from) / STEP);
        return shown.size() <= room ? shown.size() : Math.max(0, room - 1);
    }

    // The left of the first icon, the icons and any count of more centered along the span.
    private static int left(List<Shown> shown, int from, int to) {
        int fit = fit(shown, from, to);
        int across = (fit < shown.size() ? fit + 1 : fit) * STEP - (STEP - ICON);
        return (from + to - across) / 2;
    }

    // Why an item is billed, for a design on acrylic or not: the key of its reason.
    private static String reason(String item, boolean acrylic) {
        return switch (item) {
            case Bill.COPPER -> "copper";
            case Bill.GLASS -> acrylic ? "glass.acrylic" : "glass";
            case Bill.CONCRETE -> "concrete";
            case Bill.REDSTONE -> "redstone";
            default -> "dye";
        };
    }
}
