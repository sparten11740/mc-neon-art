package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares.CellBox;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.templates.rules.Templates;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A design's lights at 8, 4, 2 and 1: each coarser level its finer one's nearest pairs merged, shared afresh. */
class DetailLevelsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final int GREEN = 0x2DFF6A;
    private static final int WHITE = 0xFFE6C4;

    /** A word framed keeps a light of its own color at two lights, the frame the other, in every frame's style. */
    @Test
    void aFramedWordKeepsItsColorAtTwoLights() {
        for (Frames.Style style : Frames.Style.values()) {
            List<Integer> colors = lights(DetailLevels.of(framedWord(style)), 2).stream().map(Segment::color).sorted()
                .toList();
            assertEquals(List.of(BLUE, PINK), colors, style.name());
        }
    }

    // OPEN in pink bold capitals, 16 pixels high, in the middle of eight blocks by three, framed in blue in a style.
    private static Design framedWord(Frames.Style style) {
        Design framed = Design.blank(8, 3).withTubes(Frames.laid(style, 8, 3, BLUE, Thickness.REGULAR));
        List<Tube> tubes = new ArrayList<>(framed.tubes());
        tubes.addAll(Lettering.set(framed, "OPEN", 16, 40, 16, PINK, Thickness.BOLD));
        return framed.withTubes(tubes);
    }

    /**
     * Each light of n is one of the two of 2n at its place, or the two merged: reaching along it to each of their ends,
     * but where its line leaves the border before it reaches one, and no farther than their farthest ends lie apart.
     */
    @Test
    void eachLevelMergesThePairsOfTheOneBefore() {
        List<Design> designs = new ArrayList<>(Templates.ALL);
        designs.add(stripes(12));
        for (Design design : designs) {
            DetailLevels levels = DetailLevels.of(design);
            for (int stretches = 4; stretches >= 1; stretches /= 2) {
                assertMergedPairs(design, levels, stretches);
            }
            assertNotNull(levels.fitted(1, 0), "a sign with tubes keeps a light at its least");
        }
    }

    /**
     * Every template's finest lights cross each of its lit cells, but Hello's and Cocktails': Hello's Script leaves the
     * o's tail to no light of the eight, and the cocktails sign's circle and glasses take all eight from its word's
     * short strokes, so the light nearest a cell left out holds it in its box ({@link StandInShares#boxes}).
     */
    @Test
    void theTemplatesFinestLightsCrossTheirLitCellsButHellosAndCocktails() {
        List<String> boxed = Templates.NAMED.stream().filter(template -> DetailLevels.of(template.design()).boxed(8))
            .map(Templates.Template::id).toList();
        assertEquals(List.of("hello", "cocktails"), boxed);
    }

    /** Four lights, two by two at either end: each kept whole at 8 and 4, the near ones paired at 2, one at 1. */
    @Test
    void lightsArePairedNearestFirstAndOnlyAsTheyMustBe() {
        Design design = Design.blank(4, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(10, 4))),
            Tube.open(BLUE, List.of(Point.sharp(2, 12), Point.sharp(12, 12))),
            Tube.open(GREEN, List.of(Point.sharp(50, 4), Point.sharp(62, 4))),
            Tube.open(WHITE, List.of(Point.sharp(52, 12), Point.sharp(62, 12)))));
        DetailLevels levels = DetailLevels.of(design);
        assertEquals(4, lit(levels, 8));
        assertEquals(4, lit(levels, 4), "four lights in four stretches, none merged");
        assertEquals(2, lit(levels, 2));
        for (int stretch = 0; stretch < 2; stretch++) {
            Segment pair = levels.fitted(2, stretch);
            double left = Math.min(pair.x1(), pair.x2());
            double right = Math.max(pair.x1(), pair.x2());
            assertTrue(right <= 12 || left >= 50, pair + " pairs two lights of one end");
        }
        Segment last = levels.fitted(1, 0);
        assertEquals(2, Math.min(last.x1(), last.x2()), 1e-4, "the last light spans the sign");
        assertEquals(62, Math.max(last.x1(), last.x2()), 1e-4);
    }

    /** Two lights crossing one cell share its game light; merged into one, it takes the cell's light whole. */
    @Test
    void eachLevelSharesItsCellsAfresh() {
        Design design = Design.blank(1, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 6), Point.sharp(14, 6))),
            Tube.open(BLUE, List.of(Point.sharp(2, 10), Point.sharp(14, 10)))));
        DetailLevels levels = DetailLevels.of(design);
        List<Segment> most = lights(levels, 8);
        assertEquals(2, most.size());
        assertEquals(0.5F, most.get(0).share(), 1e-4, "two lights, a cell's light between them");
        assertEquals(0.5F, most.get(1).share(), 1e-4);
        assertEquals(1, levels.fitted(1, 0).share(), 1e-4, "one light, the cell's light whole");
    }

    /**
     * A level whose merged lights leave a lit cell to the game light hands it to the nearest light's box; a level
     * covering every lit cell keeps its cells' shares: a board of eight rows of tubes, two a block row, cut to one
     * light a row, then two along the edges between rows, each standing in for both, then one along the middle edge,
     * whose box, holding the top and bottom rows it leaves, is the sign's.
     */
    @Test
    void aLevelLeavingALitCellUncoveredHandsItToTheNearestLightsBox() {
        DetailLevels levels = DetailLevels.of(rows());
        assertFalse(levels.boxed(8), "every tube's own light");
        assertFalse(levels.boxed(4), "one light through each block row");
        assertFalse(levels.boxed(2), "two lights along the edges between block rows, each standing in for both");
        assertTrue(levels.boxed(1), "one light along the middle edge, leaving the top and bottom rows");
        assertEquals(new CellBox(0, 0, 5, 3), levels.box(1, 0), "the sign's cells");
        assertEquals(1, lights(levels, 1).stream().mapToDouble(Segment::share).sum(), 1e-4, "sharing the box's light");
        assertEquals(2, lights(levels, 2).stream().mapToDouble(Segment::share).sum(), 1e-4, "each two rows' light");
        assertEquals(4, lights(levels, 4).stream().mapToDouble(Segment::share).sum(), 1e-4, "each its row's light");
    }

    /**
     * At every level of every template and of large Script, Hello 40 pixels high on 8 × 3, whose loops leave lit cells
     * to none of its finest lights: every lit cell stood in for, by a light crossing it or holding it in its box, each
     * box holding or touching a cell its light crosses, as Luminel asks, and no cell's lights adding up to more than
     * its light.
     * Hello's finest lights, boxed, light as their own cells do, not as one light standing in for the sign's box.
     */
    @Test
    void everyLitCellIsStoodInForAtEveryLevelNoneAboveItsLight() {
        Stream.concat(Templates.ALL.stream(), Stream.of(hello())).forEach(design -> {
            DetailLevels levels = DetailLevels.of(design);
            for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
                for (Cell cell : SignCells.lit(design)) {
                    double sum = 0;
                    int standing = 0;
                    for (int stretch = 0; stretch < stretches; stretch++) {
                        Segment light = levels.fitted(stretches, stretch);
                        CellBox box = levels.box(stretches, stretch);
                        if (light != null && (StandInShares.crosses(light, cell) || box != null && box.holds(cell))) {
                            sum += light.share();
                            standing++;
                        }
                    }
                    String at = cell + " at " + stretches + " of " + design;
                    assertTrue(standing > 0, at + ": left to the game light");
                    assertTrue(sum <= 1 + 1e-4, at + ": " + sum);
                }
                for (int stretch = 0; stretch < stretches; stretch++) {
                    Segment light = levels.fitted(stretches, stretch);
                    CellBox box = levels.box(stretches, stretch);
                    assertTrue(box == null || SignCells.cells(design.width(), design.height()).stream()
                        .anyMatch(cell -> box.touches(cell) && StandInShares.crosses(light, cell)),
                        stretch + " of " + stretches + ": a box touching no cell its light crosses");
                }
            }
        });
        DetailLevels hello = DetailLevels.of(hello());
        assertTrue(hello.boxed(8), "Hello's loops leave cells to its finest lights");
        assertTrue(lights(hello, 8).stream().mapToDouble(Segment::share).sum() > 3,
            "its finest lights lighting as their cells do, not as the sign's one light");
    }

    /**
     * Each light of a level counts as the lights it stands for, the finest lights' shares over the level's: on the
     * board of eight rows, two a block row, one each at 4, two at 2 and four at 1; a blank sign's one.
     */
    @Test
    void eachLightOfALevelCountsAsTheFinestLightsItStandsFor() {
        DetailLevels levels = DetailLevels.of(rows());
        assertEquals(1, levels.countsAs(8), 1e-4, "the finest lights themselves");
        assertEquals(1, levels.countsAs(4), 1e-4, "one a row, its row's light, as the two there were");
        assertEquals(2, levels.countsAs(2), 1e-4, "each along an edge, for two rows");
        assertEquals(4, levels.countsAs(1), 1e-4, "one for the whole board");
        assertEquals(1, DetailLevels.of(Design.blank(1, 1)).countsAs(1), 1e-4, "a blank sign's none");
    }

    /** Merged lights shine 15% dimmer each time they halve, twice at the most; as many as the design has, whole. */
    @Test
    void mergedLightsShineDimmer() {
        DetailLevels levels = DetailLevels.of(rows());
        assertEquals(1, levels.brightness(8));
        assertEquals(0.85F, levels.brightness(4), 1e-6);
        assertEquals(0.7F, levels.brightness(2), 1e-6);
        assertEquals(0.7F, levels.brightness(1), 1e-6);
        assertEquals(1, DetailLevels.of(Design.blank(1, 1)).brightness(1), "a blank sign's");
        DetailLevels hello = DetailLevels.of(hello());
        assertTrue(hello.change(4) <= hello.change(2) && hello.change(2) <= hello.change(1), "fewer never change less");
        assertEquals(8, levels.lights(8));
        assertEquals(1, levels.lights(1));
    }

    /**
     * Each merged pair puts the part standing for more tube first, so the merged light looks as that one does: two
     * short tubes paired first and two long ones after, the long pair comes first at 2.
     */
    @Test
    void theHeavierPartOfAPairComesFirst() {
        Design design = Design.blank(6, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(40, 4))),
            Tube.open(BLUE, List.of(Point.sharp(2, 12), Point.sharp(40, 12))),
            Tube.open(GREEN, List.of(Point.sharp(80, 6), Point.sharp(84, 6))),
            Tube.open(WHITE, List.of(Point.sharp(80, 8), Point.sharp(84, 8)))));
        List<Design> designs = new ArrayList<>(Templates.ALL);
        designs.add(stripes(12));
        designs.add(design);
        for (Design each : designs) {
            DetailLevels levels = DetailLevels.of(each);
            for (int stretches = 4; stretches >= 1; stretches /= 2) {
                assertHeavierFirst(levels, stretches);
            }
        }
        assertEquals(PINK, DetailLevels.of(design).fitted(2, 0).color(), "the long pair first");
    }

    /**
     * Two tubes side by side merge down their middle, nearer the longer, along their way and spanning both, not corner
     * to corner; so do two within 30 degrees of parallel, and two lying end to end merge end to end. A diagonal and a
     * short tube in a corner, whose middle the border would cut short, merge between their farthest ends instead.
     */
    @Test
    void tubesSideBySideMergeDownTheirMiddle() {
        Segment rows = merged(Point.sharp(2, 4), Point.sharp(30, 4), Point.sharp(4, 12), Point.sharp(28, 12));
        assertEquals(rows.y1(), rows.y2(), 1e-4, rows + " runs along the rows");
        assertEquals((28 * 4 + 24 * 12) / 52.0, rows.y1(), 1e-3, rows + " lies between them, by length");
        assertEquals(2, rows.x1(), 1e-3, rows + " starts where the first does");
        assertEquals(30, rows.x2(), 1e-3, rows + " ends where the first does");
        Segment tilted = merged(Point.sharp(2, 4), Point.sharp(30, 4), Point.sharp(30, 20), Point.sharp(4, 10));
        assertTrue(Math.abs(tilted.y2() - tilted.y1()) < Math.abs(tilted.x2() - tilted.x1()), tilted + " runs across");
        assertTrue(tilted.x1() < tilted.x2(), tilted + " runs the longer's way, though the other runs back");
        Segment cornered = merged(Point.sharp(1, 1), Point.sharp(31, 31), Point.sharp(1, 24), Point.sharp(7, 30));
        assertTrue(cornered.length() >= Math.hypot(30, 30) - 1e-3, cornered + " no shorter than the diagonal, "
            + "though the border cuts the middle the short one in the corner draws aside");
        Segment split = merged(Point.sharp(2, 8), Point.sharp(14, 8), Point.sharp(18, 8), Point.sharp(30, 8));
        assertEquals(List.of(2F, 8F, 30F, 8F), List.of(split.x1(), split.y1(), split.x2(), split.y2()), split
            + " runs end to end");
    }

    /**
     * Every light at every level lies INSIDE the sign's border, as the fit's do: two slashes side by side on a 2 x 1
     * sign, whose middle reaches past the top and bottom unless held, the stripes, and every template.
     */
    @Test
    void everyLightAtEveryLevelLiesInsideTheBorder() {
        List<Design> designs = new ArrayList<>(Templates.ALL);
        designs.add(stripes(12));
        designs.add(Design.blank(2, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(1, 1), Point.sharp(15, 15))),
            Tube.open(BLUE, List.of(Point.sharp(17, 1), Point.sharp(31, 15))))));
        for (Design design : designs) {
            DetailLevels levels = DetailLevels.of(design);
            for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
                lights(levels, stretches).forEach(light -> assertInside(design, light));
            }
        }
    }

    /** Two tubes at a right angle merge between their farthest ends, across the corner. */
    @Test
    void tubesAtACornerMergeBetweenTheirFarthestEnds() {
        Segment corner = merged(Point.sharp(2, 4), Point.sharp(30, 4), Point.sharp(2, 6), Point.sharp(2, 30));
        assertEquals(List.of(30F, 4F, 2F, 30F), List.of(corner.x1(), corner.y1(), corner.x2(), corner.y2()), corner
            + " from the far end of one to the far end of the other");
    }

    /**
     * A merged light keeps the color its kind is known by, and its effect, of its longer part, but casts its parts'
     * colors mixed, each weighing as much tube as it stands for.
     */
    @Test
    void aMergedLightKeepsItsLongerPartsColor() {
        Design design = Design.blank(1, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 6), Point.sharp(14, 6))),
            Tube.open(BLUE, List.of(Point.sharp(2, 10), Point.sharp(6, 10)))));
        Segment last = DetailLevels.of(design).fitted(1, 0);
        assertEquals(PINK, last.color());
        assertEquals(LightColors.mixed(PINK, 12, BLUE, 4), last.cast());
    }

    /**
     * Two short pink bars on one line and a longer blue bar below: the pink bars pair first, their light running the
     * longer, but the blue bar stands for more tube, so the last light is known by blue and casts it mixed with pink,
     * each by the tube it stands for, not by how long the merged lights run.
     */
    @Test
    void aMergedLightIsKnownByThePartStandingForMoreTube() {
        DetailLevels levels = DetailLevels.of(Design.blank(4, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(8, 4))),
            Tube.open(PINK, List.of(Point.sharp(40, 4), Point.sharp(46, 4))),
            Tube.open(BLUE, List.of(Point.sharp(20, 28), Point.sharp(44, 28))))));
        assertEquals(3, lit(levels, 8));
        Segment pinks = lights(levels, 2).stream().filter(light -> light.color() == PINK).findFirst().orElseThrow();
        assertTrue(pinks.length() > 24, pinks + " runs longer than the blue bar");
        Segment last = levels.fitted(1, 0);
        assertEquals(BLUE, last.color());
        assertEquals(LightColors.mixed(BLUE, 24, PINK, 12), last.cast());
    }

    /**
     * Two pink bars at either end of a sign and two blue bars between: the pink bars pair each with the blue bar beside
     * it, not with each other across the sign, a pair of two colors counting only a block farther apart.
     */
    @Test
    void lightsOfTwoColorsPairWhereOneColorWouldCrossTheSign() {
        DetailLevels levels = DetailLevels.of(Design.blank(6, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(3, 2), Point.sharp(3, 14))),
            Tube.open(PINK, List.of(Point.sharp(93, 2), Point.sharp(93, 14))),
            Tube.open(BLUE, List.of(Point.sharp(12, 8), Point.sharp(44, 8))),
            Tube.open(BLUE, List.of(Point.sharp(52, 8), Point.sharp(84, 8))))));
        assertEquals(2, lit(levels, 2));
        for (Segment light : lights(levels, 2)) {
            assertTrue(Math.max(light.x1(), light.x2()) <= 48 || Math.min(light.x1(), light.x2()) >= 48,
                light + " lies in one half");
            assertEquals(LightColors.mixed(BLUE, 32, PINK, 12), light.cast());
        }
    }

    /**
     * Three pink bars in a column and a short blue one beside the top bar: the blue bar pairs with the top bar beside
     * it, the other two with each other, the lights lying nearest altogether, though the top two pink bars lie nearest.
     */
    @Test
    void lightsArePairedNearestAltogether() {
        DetailLevels levels = DetailLevels.of(Design.blank(4, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 2), Point.sharp(18, 2))),
            Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(18, 8))),
            Tube.open(PINK, List.of(Point.sharp(2, 14), Point.sharp(18, 14))),
            Tube.open(BLUE, List.of(Point.sharp(24, 2), Point.sharp(24, 6))))));
        assertEquals(4, lit(levels, 8));
        Segment mixed = lights(levels, 2).stream().filter(light -> light.cast() != PINK).findFirst().orElseThrow();
        assertTrue(Math.max(mixed.y1(), mixed.y2()) <= 6, mixed + " pairs the blue bar with the top one");
    }

    /**
     * A steady pink bar merged with a shorter blinking blue one casts pink alone, as the merged light follows the pink
     * bar's steady light and the blue bar is dark half the time; two bars blinking alike, or steady whatever their
     * timing, cast both mixed, and two blinking half a cycle apart the first's color alone.
     */
    @Test
    void onlyLightsLitInStepMixTheirColors() {
        Tube pink = Tube.open(PINK, List.of(Point.sharp(2, 6), Point.sharp(14, 6)));
        Tube blue = Tube.open(BLUE, List.of(Point.sharp(2, 10), Point.sharp(6, 10)));
        Timing half = new Timing(Timing.STEPS / 2, Speed.NORMAL);
        int mixed = LightColors.mixed(PINK, 12, BLUE, 4);
        assertEquals(PINK, castAtOne(pink, blue.withEffect(Effect.BLINK)), "steady with blinking");
        assertEquals(mixed, castAtOne(pink.withEffect(Effect.BLINK), blue.withEffect(Effect.BLINK)), "blinking alike");
        assertEquals(PINK, castAtOne(pink.withEffect(Effect.BLINK), blue.withEffect(Effect.BLINK).withTiming(half)),
            "blinking half a cycle apart");
        assertEquals(mixed, castAtOne(pink, blue.withTiming(half)), "steady, its timing showing nothing");
    }

    /**
     * A steady pink bar paired with a blinking pink one, then with a steady blue bar: the last light mixes blue by the
     * tube its pink stands for, the steady bar's, not the blinking one's too.
     */
    @Test
    void aMixWeighsOnlyTheTubeItsColorStandsFor() {
        DetailLevels levels = DetailLevels.of(Design.blank(2, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(14, 4))),
            Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(10, 8))).withEffect(Effect.BLINK),
            Tube.open(BLUE, List.of(Point.sharp(20, 12), Point.sharp(30, 12))))));
        assertEquals(3, lit(levels, 8));
        assertEquals(LightColors.mixed(PINK, 12, BLUE, 10), levels.fitted(1, 0).cast());
    }

    /**
     * Two pink bars crossing in an X lie none apart, though each one's ends lie far from the other, so at two lights
     * they pair, and a short blue bar by an end keeps a light of its own.
     */
    @Test
    void crossingLightsPairAsTouching() {
        DetailLevels levels = DetailLevels.of(Design.blank(4, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 2), Point.sharp(60, 30))),
            Tube.open(PINK, List.of(Point.sharp(2, 30), Point.sharp(60, 2))),
            Tube.open(BLUE, List.of(Point.sharp(62, 24), Point.sharp(62, 30))))));
        assertEquals(3, lit(levels, 8));
        List<Integer> casts = lights(levels, 2).stream().map(Segment::cast).toList();
        assertTrue(casts.contains(PINK) && casts.contains(BLUE), "the X pink, the blue bar blue: " + casts);
    }

    /**
     * Pink and blue rows in turn, two sets side by side: though each row lies nearer a row of the other color, rows of
     * one color pair first, so the sign casts pink and blue apart at four lights and at two, and both mixed at one.
     */
    @Test
    void lightsOfOneColorPairFirst() {
        List<Tube> rows = new ArrayList<>();
        for (int row = 0; row < 4; row++) {
            for (int left : new int[] {2, 38}) {
                rows.add(Tube.open(row % 2 == 0 ? PINK : BLUE, List.of(Point.sharp(left, 4 + 6 * row),
                    Point.sharp(left + 24, 4 + 6 * row))));
            }
        }
        DetailLevels levels = DetailLevels.of(Design.blank(4, 2).withTubes(rows));
        assertEquals(8, lit(levels, 8));
        for (int stretches = 4; stretches >= 2; stretches /= 2) {
            List<Integer> casts = new ArrayList<>();
            for (int stretch = 0; stretch < stretches; stretch++) {
                casts.add(levels.fitted(stretches, stretch).cast());
            }
            assertEquals(stretches / 2, casts.stream().filter(cast -> cast == PINK).count(), stretches + ": " + casts);
            assertEquals(stretches / 2, casts.stream().filter(cast -> cast == BLUE).count(), stretches + ": " + casts);
        }
        assertEquals(LightColors.mixed(PINK, 96, BLUE, 96), levels.fitted(1, 0).cast(), "both mixed at one");
    }

    /** A sign without tubes casts nothing at any detail. */
    @Test
    void aBlankSignCastsNothing() {
        DetailLevels levels = DetailLevels.of(Design.blank(2, 1));
        for (int stretches = 8; stretches >= 1; stretches /= 2) {
            for (int stretch = 0; stretch < stretches; stretch++) {
                assertNull(levels.fitted(stretches, stretch));
            }
        }
    }

    // Hello in Script 40 pixels high, in the middle of a blank 8 × 3 grid: its loops reach cells its lights don't.
    private static Design hello() {
        Design blank = Design.blank(8, 3);
        Lettering.Bounds box = Lettering.bounds(Lettering.Style.SCRIPT, "Hello", 40, 0, 0).orElseThrow();
        int x = (blank.pixelsAcross() - box.left() - box.right()) / 2;
        int y = (blank.pixelsUp() - box.bottom() - box.top()) / 2;
        return blank.withTubes(Lettering.set(Lettering.Style.SCRIPT, blank, "Hello", 40, x, y, PINK, Thickness.BOLD));
    }

    // Eight rows of tubes across a 6 x 4 sign, two a block row.
    private static Design rows() {
        List<Tube> rows = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            rows.add(Tube.open(PINK, List.of(Point.sharp(4, 4 + 8 * row), Point.sharp(92, 4 + 8 * row))));
        }
        return Design.blank(6, 4).withTubes(rows);
    }

    // So many parallel tubes of alternating colors across a 6 x 4 sign, more than it keeps lights for.
    private static Design stripes(int count) {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < count; tube++) {
            int y = 4 + tube * 5;
            tubes.add(Tube.open(tube % 2 == 0 ? PINK : BLUE, List.of(Point.sharp(4, y), Point.sharp(92, y))));
        }
        return Design.blank(6, 4).withTubes(tubes);
    }

    // Each light of so many is merged from the two of twice as many at its place, or is the one of them there is.
    private static void assertMergedPairs(Design design, DetailLevels levels, int stretches) {
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment merged = levels.fitted(stretches, stretch);
            Segment first = levels.fitted(2 * stretches, 2 * stretch);
            Segment second = levels.fitted(2 * stretches, 2 * stretch + 1);
            assertEquals(first == null && second == null, merged == null, stretches + " stretches");
            assertTrue(merged == null || covers(design, merged, first, second), merged + " from " + first + " and "
                + second);
        }
    }

    // The one light of a 2 x 2 sign of two straight tubes, the first pink and the second blue, each from one point to
    // another.
    private static Segment merged(Point from, Point to, Point otherFrom, Point otherTo) {
        Design design = Design.blank(2, 2).withTubes(List.of(Tube.open(PINK, List.of(from, to)),
            Tube.open(BLUE, List.of(otherFrom, otherTo))));
        return DetailLevels.of(design).fitted(1, 0);
    }

    // Fails unless a light lies INSIDE a design's border at both ends, so all along, the sign being convex.
    private static void assertInside(Design design, Segment light) {
        double low = LightFit.INSIDE - 1e-4;
        double across = design.pixelsAcross() - low;
        double up = design.pixelsUp() - low;
        assertTrue(Stream.of(light.x1(), light.x2()).allMatch(x -> x >= low && x <= across)
            && Stream.of(light.y1(), light.y2()).allMatch(y -> y >= low && y <= up), light + " on " + design);
    }

    // Each light of so many merged from two lights has the part standing for more tube first.
    private static void assertHeavierFirst(DetailLevels levels, int stretches) {
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment first = levels.fitted(2 * stretches, 2 * stretch);
            Segment second = levels.fitted(2 * stretches, 2 * stretch + 1);
            assertTrue(first != null || second == null, "a light before an empty stretch");
            assertTrue(first == null || second == null || weight(levels, 2 * stretches, 2 * stretch)
                >= weight(levels, 2 * stretches, 2 * stretch + 1) - 1e-4, first + " before " + second);
        }
    }

    // How much tube a light of so many stands for, in pixels: the finest lights' lengths under it added up, in their
    // order, so within a rounding of the pairs' sums.
    private static double weight(DetailLevels levels, int stretches, int stretch) {
        int each = SignDetail.MOST / stretches;
        double weight = 0;
        for (int finest = stretch * each; finest < (stretch + 1) * each; finest++) {
            Segment light = levels.fitted(SignDetail.MOST, finest);
            weight += light == null ? 0 : light.length();
        }
        return weight;
    }

    // The color the one light of a 1 x 1 sign of two tubes casts.
    private static int castAtOne(Tube one, Tube other) {
        return DetailLevels.of(Design.blank(1, 1).withTubes(List.of(one, other))).fitted(1, 0).cast();
    }

    // The lights of so many stretches, in order, the empty ones left out.
    private static List<Segment> lights(DetailLevels levels, int stretches) {
        List<Segment> lights = new ArrayList<>();
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment light = levels.fitted(stretches, stretch);
            if (light != null) {
                lights.add(light);
            }
        }
        return lights;
    }

    // How many stretches of so many cast a light.
    private static int lit(DetailLevels levels, int stretches) {
        return lights(levels, stretches).size();
    }

    // Whether a light merged from two, or the one there is, reaches along its line to each end of them (within a
    // hundredth of a pixel), but an end its line reaches only beyond the border lights are held INSIDE, and is no
    // longer than their farthest ends lie apart.
    private static boolean covers(Design design, Segment merged, Segment first, Segment second) {
        List<float[]> ends = new ArrayList<>();
        for (Segment part : Stream.of(first, second).filter(Objects::nonNull).toList()) {
            ends.add(new float[] {part.x1(), part.y1()});
            ends.add(new float[] {part.x2(), part.y2()});
        }
        double length = merged.length();
        double widest = ends.stream().flatMapToDouble(end -> ends.stream().mapToDouble(other -> Math.hypot(
            other[0] - end[0], other[1] - end[1]))).max().orElse(0);
        return length <= widest + 0.01 && ends.stream().mapToDouble(end -> along(merged, end))
            .allMatch(at -> at >= -0.01 && at <= length + 0.01 || beyondBorder(design, merged, at));
    }

    // Whether the place so far along a light's line, in pixels, lies beyond the border lights are held INSIDE.
    private static boolean beyondBorder(Design design, Segment light, double at) {
        double length = light.length();
        double x = light.x1() + at * (light.x2() - light.x1()) / length;
        double y = light.y1() + at * (light.y2() - light.y1()) / length;
        double low = LightFit.INSIDE - 1e-3;
        return length > 0 && (x < low || y < low || x > design.pixelsAcross() - low || y > design.pixelsUp() - low);
    }

    // How far along a light's line, from its start, a point lies, in pixels; a point light's own place is at 0.
    private static double along(Segment light, float[] point) {
        double length = light.length();
        return length == 0 ? 0 : ((point[0] - light.x1()) * (light.x2() - light.x1())
            + (point[1] - light.y1()) * (light.y2() - light.y1())) / length;
    }
}
