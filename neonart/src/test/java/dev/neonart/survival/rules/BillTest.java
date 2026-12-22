package dev.neonart.survival.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * A sign's bill: each cost as F18 picked it, the bills' order, an edit's difference both ways and what a player
 * lacks; a short tube added and taken away again nets nothing, and any run of edits nets the last design's bill less
 * the first's.
 */
class BillTest {
    private static final int RED = 0xFF2A2A;
    private static final int ORANGE = 0xFF7A1A;
    private static final int AMBER = 0xFFB000;

    @Test
    void aBlockAloneCostsNothing() {
        assertEquals(Bill.NONE, Bill.of(Design.blank(1, 1)));
        assertTrue(Bill.of(Design.blank(1, 1)).isEmpty());
    }

    @Test
    void eachBlockPastTheFirstCostsACopperIngot() {
        assertEquals(Map.of(Bill.COPPER, 5), Bill.of(Design.blank(3, 2)).items());
        assertEquals(23, Bill.of(Design.blank(6, 4)).count(Bill.COPPER));
    }

    /** A block of tube is 16 pixels: all the tubes together, rounded up, a loop's way back counted, thickness aside. */
    @Test
    void eachBlockOfTubeCostsAGlassPane() {
        assertEquals(1, glass(Design.blank(2, 1).withTube(line(RED, 4, 20))));
        assertEquals(2, glass(Design.blank(2, 1).withTube(line(RED, 4, 21))), "a pixel past a block");
        assertEquals(2, glass(Design.blank(2, 1).withTubes(List.of(line(RED, 2, 12), line(RED, 14, 24)))),
            "ten pixels and ten together");
        Tube square = Tube.loop(RED, List.of(Point.sharp(2, 2), Point.sharp(10, 2), Point.sharp(10, 10),
            Point.sharp(2, 10)));
        assertEquals(2, glass(Design.blank(1, 1).withTube(square)), "32 pixels round");
        assertEquals(2, glass(Design.blank(1, 1).withTube(square.withThickness(Thickness.BOLD))), "bold the same");
    }

    /**
     * The templates' tubes measured and their glass, pinned: a curved tube's length comes from the path the renderer
     * draws, so retuning that would measure hung signs anew, and an edit would give back more or less glass than they
     * were paid. Measured to a hundredth of a pixel, as a retune shifting no template past a whole pane still shifts
     * some sign's.
     */
    @Test
    void theTemplatesMeasureAsReleased() {
        Map<String, Integer> panes = new LinkedHashMap<>();
        Map<String, Long> hundredths = new LinkedHashMap<>();
        for (Templates.Template template : Templates.NAMED) {
            panes.put(template.id(), glass(template.design()));
            hundredths.put(template.id(), Math.round(Bill.pixels(template.design().tubes()) * 100));
        }
        assertEquals(Map.ofEntries(Map.entry("open", 22), Map.entry("open_lever", 26), Map.entry("closed_lever", 30),
            Map.entry("shop_frame", 20), Map.entry("hello", 33), Map.entry("arrow", 4), Map.entry("barber_pole", 14),
            Map.entry("cocktail", 7), Map.entry("cocktails", 36), Map.entry("beer", 9), Map.entry("coffee", 7),
            Map.entry("pizza", 10), Map.entry("heart", 6), Map.entry("music", 6), Map.entry("rocket", 11),
            Map.entry("moon_and_stars", 8), Map.entry("storm_cloud", 7)), panes);
        assertEquals(Map.ofEntries(Map.entry("open", 35191L), Map.entry("open_lever", 41591L),
            Map.entry("closed_lever", 47566L), Map.entry("shop_frame", 31389L), Map.entry("hello", 51355L),
            Map.entry("arrow", 5944L), Map.entry("barber_pole", 21662L), Map.entry("cocktail", 9717L),
            Map.entry("cocktails", 56469L), Map.entry("beer", 13566L), Map.entry("coffee", 10808L),
            Map.entry("pizza", 15903L), Map.entry("heart", 9039L), Map.entry("music", 9483L),
            Map.entry("rocket", 16544L), Map.entry("moon_and_stars", 12549L), Map.entry("storm_cloud", 10252L)),
            hundredths);
    }

    /** One of each dye the colors cost, two colors of one dye costing one: orange and amber both orange. */
    @Test
    void eachDyeTheColorsCostIsOne() {
        Design design = Design.blank(3, 1).withTubes(List.of(line(RED, 2, 10), line(ORANGE, 12, 20),
            line(AMBER, 22, 30), line(RED, 32, 40)));
        Bill bill = Bill.of(design);
        assertEquals(1, bill.count("minecraft:red_dye"));
        assertEquals(1, bill.count("minecraft:orange_dye"));
        assertEquals(List.of(Bill.COPPER, Bill.GLASS, "minecraft:orange_dye", "minecraft:red_dye"),
            List.copyOf(bill.items().keySet()), "in the bills' order, the dyes in the game's");
    }

    @Test
    void theBoardCostsABlackConcreteForEachBlockAndEachEffectARedstoneDust() {
        Design design = Design.blank(3, 2).withBacking(Backing.BOARD).withTubes(List.of(line(RED, 2, 10),
            line(RED, 12, 20).withEffect(Effect.BLINK), line(RED, 22, 30).withEffect(Effect.CHASE)));
        Bill bill = Bill.of(design);
        assertEquals(6, bill.count(Bill.CONCRETE));
        assertEquals(2, bill.count(Bill.REDSTONE));
        assertEquals(0, Bill.of(design.withBacking(Backing.NONE)).count(Bill.CONCRETE));
    }

    /** A clear acrylic panel costs a glass pane for each block it reaches into, besides its tubes' panes. */
    @Test
    void anAcrylicPanelCostsAGlassPaneForEachBlockItReaches() {
        Design one = Design.blank(3, 2).withTube(line(RED, 4, 12));
        assertEquals(Bill.of(one).count(Bill.GLASS) + 1, Bill.of(one.withBacking(Backing.ACRYLIC)).count(Bill.GLASS),
            "a short tube in one block: one pane more");
        Design across = Design.blank(3, 2).withTube(line(RED, 2, 46));
        assertEquals(Bill.of(across).count(Bill.GLASS) + 3,
            Bill.of(across.withBacking(Backing.ACRYLIC)).count(Bill.GLASS), "across three blocks of a row");
        assertEquals(0, Bill.of(across.withBacking(Backing.ACRYLIC)).count(Bill.CONCRETE), "no concrete");
    }

    /** An edit pays what it adds and gives back what it takes: more tube and a new dye up, the board down. */
    @Test
    void anEditIsTheBillAfterLessTheBillBefore() {
        Design before = Design.blank(2, 1).withBacking(Backing.BOARD).withTube(line(RED, 2, 10));
        Design after = Design.blank(2, 1).withTubes(List.of(line(RED, 2, 10), line(ORANGE, 2, 30)));
        Bill edit = Bill.of(after).minus(Bill.of(before));
        assertEquals(Map.of(Bill.GLASS, 2, "minecraft:orange_dye", 1, Bill.CONCRETE, -2), edit.items());
        assertEquals(Map.of(Bill.GLASS, 2, "minecraft:orange_dye", 1), edit.paid().items());
        assertEquals(Map.of(Bill.CONCRETE, 2), edit.returned().items());
        Bill undone = Bill.of(before).minus(Bill.of(after));
        assertEquals(edit.paid(), undone.returned());
        assertEquals(edit.returned(), undone.paid());
    }

    /** A short tube added and taken away again nets nothing, however the rounding of the design without it falls. */
    @Test
    void aShortTubeAddedAndTakenAwayNetsNothing() {
        Design design = Design.blank(2, 1).withTube(line(RED, 2, 17));
        Design more = design.withTube(line(RED, 20, 22));
        Bill added = Bill.of(more).minus(Bill.of(design));
        Bill taken = Bill.of(design).minus(Bill.of(more));
        assertEquals(Map.of(Bill.GLASS, 1), added.items(), "15 pixels and 2 cross a block");
        assertEquals(Bill.NONE, sum(List.of(added, taken)));
    }

    @Test
    void aPlayerLacksWhatTheBillTakesPastWhatTheyCarry() {
        Design design = Design.blank(3, 1).withBacking(Backing.BOARD).withTube(line(RED, 2, 40));
        Map<String, Integer> carried = Map.of(Bill.COPPER, 5, Bill.GLASS, 1, Bill.CONCRETE, 2);
        Bill lacking = Bill.of(design).lacking(item -> carried.getOrDefault(item, 0));
        assertEquals(Map.of(Bill.GLASS, 2, "minecraft:red_dye", 1, Bill.CONCRETE, 1), lacking.items());
        Bill edit = Bill.NONE.minus(Bill.of(design));
        assertEquals(Bill.NONE, edit.lacking(item -> 0), "what is given back is never lacked");
    }

    @Test
    void aBillNamesOnlyItsOwnItems() {
        assertThrows(IllegalArgumentException.class, () -> new Bill(Map.of("minecraft:diamond", 1)));
        assertEquals(Bill.NONE, new Bill(Map.of(Bill.GLASS, 0)));
    }

    /** Random runs of edits, the templates among them, net the last design's bill less the first's. */
    @Test
    void anyRunOfEditsNetsTheLastBillLessTheFirst() {
        Random random = new Random(19);
        List<Design> pool = new ArrayList<>(Templates.ALL);
        for (int i = 0; i < 20; i++) {
            pool.add(randomDesign(random));
        }
        for (int run = 0; run < 50; run++) {
            List<Design> designs = new ArrayList<>();
            for (int step = 0; step < 2 + random.nextInt(6); step++) {
                designs.add(pool.get(random.nextInt(pool.size())));
            }
            List<Bill> edits = new ArrayList<>();
            for (int i = 1; i < designs.size(); i++) {
                edits.add(Bill.of(designs.get(i)).minus(Bill.of(designs.get(i - 1))));
            }
            assertEquals(Bill.of(designs.get(designs.size() - 1)).minus(Bill.of(designs.get(0))), sum(edits));
        }
    }

    private static int glass(Design design) {
        return Bill.of(design).count(Bill.GLASS);
    }

    private static Tube line(int color, int fromX, int toX) {
        return Tube.open(color, List.of(Point.sharp(fromX, 8), Point.sharp(toX, 8)));
    }

    private static Bill sum(List<Bill> bills) {
        Map<String, Integer> total = new HashMap<>();
        bills.forEach(bill -> bill.items().forEach((item, count) -> total.merge(item, count, Integer::sum)));
        return new Bill(total);
    }

    // A design of a random size, board and tubes: up to five, of random colors, lengths, curves and effects.
    private static Design randomDesign(Random random) {
        Design design = Design.blank(1 + random.nextInt(4), 1 + random.nextInt(3));
        if (random.nextBoolean()) {
            design = design.withBacking(Backing.BOARD);
        }
        List<Tube> tubes = new ArrayList<>();
        for (int i = random.nextInt(6); i > 0; i--) {
            List<Point> points = new ArrayList<>();
            for (int p = 0; p < 2 + random.nextInt(4); p++) {
                int x = random.nextInt(design.pixelsAcross() + 1);
                int y = random.nextInt(design.pixelsUp() + 1);
                points.add(random.nextBoolean() ? Point.smooth(x, y) : Point.sharp(x, y));
            }
            tubes.add(Tube.open(random.nextInt(0x1000000), Tube.withoutRepeats(points, false))
                .withEffect(random.nextBoolean() ? Effect.PULSE : Effect.STEADY));
        }
        return design.withTubes(tubes.stream().filter(tube -> tube.points().size() >= 2).toList());
    }
}
