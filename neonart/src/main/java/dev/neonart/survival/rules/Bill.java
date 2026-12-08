package dev.neonart.survival.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * What a sign costs in survival (docs/backlog/19-survival-bill.md), by items' names, so the rules never reach a game
 * class: a copper ingot for each block past the first, which the blank sign held covers; a glass pane for each block
 * of tube, all its tubes together, rounded up, whatever their thickness; one of each dye its colors cost
 * ({@link Dyes}), two colors of one dye costing one; a black concrete for each block its board covers; and a redstone
 * dust for each tube that is not steady. An edit's bill is the design's whole bill after less its whole bill before,
 * item by item, never a bill of the parts changed, whose rounding would mint glass: what is more is paid, what is less
 * given back, so a run of edits nets the last design's bill less the first's. Items are kept in a fixed order: copper,
 * glass, the dyes in the game's order, concrete, redstone; an item of no count is left out.
 */
public record Bill(Map<String, Integer> items) {
    /** A copper ingot, for each block past the first. */
    public static final String COPPER = "minecraft:copper_ingot";
    /** A glass pane, for each block of tube. */
    public static final String GLASS = "minecraft:glass_pane";
    /** A black concrete, for each block of board. */
    public static final String CONCRETE = "minecraft:black_concrete";
    /** A redstone dust, for each tube with an effect. */
    public static final String REDSTONE = "minecraft:redstone";
    /** Every item a bill may name, in the order it lists them. */
    public static final List<String> ITEMS = order();
    /** Nothing. */
    public static final Bill NONE = new Bill(Map.of());
    // How closely a tube's curves are followed in measuring it, in pixels.
    private static final double TOLERANCE = 0.25;
    // How far past a whole block a tube's length may be measured and still count as that block, in blocks: a
    // measure's last digits, which may differ from one machine to another, never tip a pane.
    private static final double SLACK = 1e-4;

    /** A bill of these items' counts, kept in the bills' order, an item of no count left out. */
    public Bill {
        Map<String, Integer> kept = new LinkedHashMap<>();
        for (String item : ITEMS) {
            int count = items.getOrDefault(item, 0);
            if (count != 0) {
                kept.put(item, count);
            }
        }
        if (kept.size() != items.values().stream().filter(count -> count != 0).count()) {
            throw new IllegalArgumentException("A bill names only its own items: " + items.keySet());
        }
        items = Collections.unmodifiableMap(kept);
    }

    /** What a design costs whole, its first block aside. */
    public static Bill of(Design design) {
        Map<String, Integer> items = new LinkedHashMap<>();
        int blocks = design.width() * design.height();
        items.put(COPPER, blocks - 1);
        items.put(GLASS, panes(design.tubes()));
        Set<String> dyes = new LinkedHashSet<>();
        design.tubes().forEach(tube -> dyes.add(Dyes.of(tube.color()).item()));
        dyes.forEach(dye -> items.put(dye, 1));
        items.put(CONCRETE, design.backing() == Backing.BOARD ? blocks : 0);
        items.put(REDSTONE, (int) design.tubes().stream().filter(tube -> tube.effect() != Effect.STEADY).count());
        return new Bill(items);
    }

    /** This bill less one before it, item by item: more of an item counted up, less down. */
    public Bill minus(Bill before) {
        Map<String, Integer> difference = new LinkedHashMap<>(items);
        before.items.forEach((item, count) -> difference.merge(item, -count, Integer::sum));
        return new Bill(difference);
    }

    /** What this bill takes: its items counted up. */
    public Bill paid() {
        return kept(1);
    }

    /** What this bill gives back: its items counted down, as many as each was down. */
    public Bill returned() {
        return kept(-1);
    }

    /** What this bill takes of each item past what a player carries of it, by its name. */
    public Bill lacking(ToIntFunction<String> carried) {
        Map<String, Integer> lacking = new LinkedHashMap<>();
        paid().items.forEach((item, count) -> lacking.put(item, Math.max(0, count - carried.applyAsInt(item))));
        return new Bill(lacking);
    }

    /** How many of an item this bill counts, up or down; 0 for one it doesn't name. */
    public int count(String item) {
        return items.getOrDefault(item, 0);
    }

    /** This bill for as many signs: each item as many times, for an edit of a held stack. */
    public Bill times(int signs) {
        Map<String, Integer> times = new LinkedHashMap<>();
        items.forEach((item, count) -> times.put(item, count * signs));
        return new Bill(times);
    }

    /** Whether this bill names nothing. */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    // The items counted one way, as many as each is that way.
    private Bill kept(int sign) {
        Map<String, Integer> kept = new LinkedHashMap<>();
        items.forEach((item, count) -> kept.put(item, Math.max(0, sign * count)));
        return new Bill(kept);
    }

    // The glass panes some tubes take: their lengths together in blocks, rounded up.
    private static int panes(List<Tube> tubes) {
        return (int) Math.ceil(pixels(tubes) / Limits.PIXELS - SLACK);
    }

    /** Some tubes' lengths together, in pixels, as the bill measures them: frozen as released, as the panes are. */
    static double pixels(List<Tube> tubes) {
        double pixels = 0;
        for (Tube tube : tubes) {
            float[] along = TubePath.along(TubePath.sample(tube, TOLERANCE), tube.closed());
            pixels += along[along.length - 1];
        }
        return pixels;
    }

    private static List<String> order() {
        List<String> order = new ArrayList<>(List.of(COPPER, GLASS));
        Dyes.ALL.forEach(dye -> order.add(dye.item()));
        order.addAll(List.of(CONCRETE, REDSTONE));
        return List.copyOf(order);
    }
}
