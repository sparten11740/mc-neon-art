package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The quads a design is drawn as: how many, where they lie, which way they face, and within the budget. */
class TubeMeshTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final float PX = 1F / Limits.PIXELS;

    /**
     * A straight open tube is its core's and glass's faces, rounded off past each end as far as its glass's faces stand
     * off its axis at their middles, and its glow: cells a pixel across on the wall, on whole pixels, winding
     * counterclockwise seen off it, the glow's under the tube's axis too, so no wall shows between it and the glass
     * standing off the wall.
     */
    @Test
    void aStraightOpenTubeIsItsFacesItsCapsAndItsGlow() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        assertEquals(2 + 2 * 2 * 2, mesh.layer(Layer.SOLID).count(), "the core's two faces, two rings each end");
        assertEquals(3 + 2 * 3 * 2, mesh.layer(Layer.GLASS).count(), "the glass's three, two rings of them each end");
        float[] glass = mesh.layer(Layer.GLASS).corners();
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int corner = 0; corner < glass.length / 3; corner++) {
            least = Math.min(least, glass[3 * corner] / PX);
            most = Math.max(most, glass[3 * corner] / PX);
        }
        float radius = Thickness.REGULAR.pixels() / 2 * flats(3);
        assertEquals(4 - radius, least, 1e-4, "its glass rounded off past its start");
        assertEquals(28 + radius, most, 1e-4, "and its end");
        Quads glow = mesh.layer(Layer.GLOW);
        assertCells(glow, 1);
        assertTrue(IntStream.range(0, glow.count()).anyMatch(quad -> corner(glow, quad, 0)[0] == 16 * PX
            && corner(glow, quad, 0)[1] == 8 * PX && glow.colors()[4 * quad] >>> 24 > 0x80), "a lit cell at the axis");
        assertEquals(10 + 15 + glow.count(), mesh.quads());
    }

    // Every glow quad is a cell so many pixels across, its first corner on a multiple of them, on the wall a pixel's
    // tenth out, its corners counterclockwise seen off the wall from its lower left.
    private static void assertCells(Quads glow, int pixels) {
        assertTrue(glow.count() > 0);
        float across = pixels * PX;
        for (int quad = 0; quad < glow.count(); quad++) {
            float[] first = corner(glow, quad, 0);
            float[][] expected = {first, {first[0] + across, first[1], first[2]},
                {first[0] + across, first[1] + across, first[2]}, {first[0], first[1] + across, first[2]}};
            for (int corner = 0; corner < 4; corner++) {
                assertArrayEquals(expected[corner], corner(glow, quad, corner), 1e-5F, "glow quad " + quad);
            }
            assertEquals(0, Math.IEEEremainder(first[0] / across, 1), 1e-3, "glow quad " + quad + " on the grid");
            assertEquals(0.1F * PX, first[2], 1e-6F);
        }
    }

    /**
     * A tube's glass is shaded round, unlit and lit: unlit, its corners at the rims denser than those over its front;
     * lit, those over its front whiter than the rims, as dense but for a faint shine. Its core and glow look alike
     * either way, one array.
     */
    @Test
    void aTubesGlassIsShadedRoundUnlitAndLit() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        // The glass's first face runs from the tube's left rim, its first corner, a third of the way round its front.
        Quads glass = mesh.layer(Layer.GLASS);
        int[] unlit = glass.unlit();
        assertTrue(unlit[0] >>> 24 > unlit[1] >>> 24, "unlit, the rim denser: " + (unlit[0] >>> 24) + ", "
            + (unlit[1] >>> 24));
        int[] lit = glass.colors();
        assertEquals(lit[0] >>> 24, lit[1] >>> 24, 4, "lit, as dense at the rim as over the front, but for its shine");
        assertTrue((lit[1] & 0xFF00) > (lit[0] & 0xFF00), "lit, whiter over the front than at the rim");
        assertSame(mesh.layer(Layer.SOLID).colors(), mesh.layer(Layer.SOLID).unlit(), "the core alike either way");
        assertSame(mesh.layer(Layer.GLOW).colors(), mesh.layer(Layer.GLOW).unlit(), "the glow alike either way");
    }

    /**
     * Where two tubes cross, the earlier dips back behind the later, far enough that its glass clears the later's, and
     * eases back away from the crossing; with a board behind leaving less room than a bold tube needs, the later rises
     * by the rest.
     */
    @Test
    void whereTubesCrossTheEarlierDipsBackBehindTheLater() {
        Tube across = Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(30, 8)));
        Tube up = Tube.open(PINK, List.of(Point.sharp(16, 1), Point.sharp(16, 15)));
        Quads glass = TubeMesh.of(Design.blank(2, 1).withTubes(List.of(across, up))).layer(Layer.GLASS);
        float[] crossing = {15.9F, 16.1F, 0, 16};
        assertEquals((TubeMesh.AXIS - 0.8F) * PX, lowest(glass, 0, crossing), 1e-4, "dipped under the crossing");
        assertEquals(TubeMesh.AXIS * PX, lowest(glass, 0, new float[] {2, 8, 0, 16}), 1e-4, "as before away from it");
        float[] whole = {0, 32, 0, 16};
        assertTrue(highest(glass, 0, crossing) <= lowest(glass, 1, whole) + 1e-4, "its glass below the later's");
        assertEquals(TubeMesh.AXIS * PX, lowest(glass, 1, whole), 1e-4, "the later where it was");
        Tube bold = across.withThickness(Thickness.BOLD);
        Quads boarded = TubeMesh.of(Design.blank(2, 1).withBacking(Backing.BOARD).withTubes(List.of(bold, up)))
            .layer(Layer.GLASS);
        assertEquals((TubeMesh.AXIS - 0.8F) * PX, lowest(boarded, 0, crossing), 1e-4, "as far as the board lets");
        assertEquals((TubeMesh.AXIS + 0.25F) * PX, lowest(boarded, 1, new float[] {0, 32, 7.9F, 8.1F}), 1e-4,
            "the later risen by the rest");
    }

    /**
     * Where three tubes cross at one place, as an asterisk's strokes do, they stack: the first behind the second, the
     * second behind the third, each one's glass clear of the next one's, not the first two side by side at one depth.
     */
    @Test
    void threeTubesCrossingAtOnePlaceStackEachBehindTheNext() {
        Tube across = Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(30, 8)));
        Tube up = Tube.open(PINK, List.of(Point.sharp(16, 1), Point.sharp(16, 15)));
        Tube slant = Tube.open(PINK, List.of(Point.sharp(9, 1), Point.sharp(23, 15)));
        assertStacked(Design.blank(2, 1).withTubes(List.of(across, up, slant)), "on the wall");
        assertStacked(Design.blank(2, 1).withBacking(Backing.BOARD).withTubes(List.of(
            across.withThickness(Thickness.BOLD), up.withThickness(Thickness.BOLD), slant)), "bold on a board");
    }

    /**
     * A stack of a design's three tubes crossing at the middle of a 2×1 grid, as above, standing each behind the next,
     * past the sign's depth where it must but within the most a stack may stand out.
     */
    private static void assertStacked(Design design, String what) {
        Quads glass = TubeMesh.of(design).layer(Layer.GLASS);
        float[] onAcross = {15.9F, 16.1F, 0, 16};
        float[] onUp = {0, 32, 7.9F, 8.1F};
        float[] onSlant = {15.9F, 16.1F, 7.9F, 8.1F};
        assertTrue(highest(glass, 0, onAcross) <= lowest(glass, 1, onUp) + 1e-4, what + ": the first's glass behind "
            + "the second's: " + highest(glass, 0, onAcross) + ", " + lowest(glass, 1, onUp));
        assertTrue(highest(glass, 1, onUp) <= lowest(glass, 2, onSlant) + 1e-4, what + ": the second's behind the "
            + "third's: " + highest(glass, 1, onUp) + ", " + lowest(glass, 2, onSlant));
        assertTrue(lowest(glass, 0, onAcross) < lowest(glass, 1, onUp) - 1e-4, what + ": the first deepest");
        assertTrue(highest(glass, 2, onSlant) <= Crossovers.MOST_OUT * PX + 1e-4, what + ": within the most out");
    }

    // The lowest a tube's corners within a box stand off the wall, the box from x to x and y to y in pixels; in blocks.
    private static float lowest(Quads quads, int tube, float[] box) {
        return standing(quads, tube, box, true);
    }

    // The highest a tube's corners within a box stand off the wall, as lowest has the box; in blocks.
    private static float highest(Quads quads, int tube, float[] box) {
        return standing(quads, tube, box, false);
    }

    private static float standing(Quads quads, int tube, float[] box, boolean lowest) {
        float found = lowest ? Float.MAX_VALUE : -Float.MAX_VALUE;
        for (int corner = 0; corner < 4 * quads.count(); corner++) {
            float x = quads.corners()[3 * corner] / PX;
            float y = quads.corners()[3 * corner + 1] / PX;
            boolean counted = quads.tubes()[corner / 4] == tube && x >= box[0] && x <= box[1] && y >= box[2]
                && y <= box[3];
            float z = quads.corners()[3 * corner + 2];
            found = !counted ? found : lowest ? Math.min(found, z) : Math.max(found, z);
        }
        return found;
    }

    /**
     * Each quad knows its tube, the board's none, and each corner how far along it it lies: along a straight tube, as
     * far as across it; round a loop, from its start back to it, the length all the way round.
     */
    @Test
    void eachQuadKnowsItsTubeAndHowFarAlongItItLies() {
        Tube line = Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8)));
        Tube square = new Tube(List.of(Point.sharp(36, 4), Point.sharp(44, 4), Point.sharp(44, 12),
            Point.sharp(36, 12)), true, PINK, Thickness.REGULAR, Effect.BLINK, Timing.NONE);
        TubeMesh mesh = TubeMesh.of(Design.blank(3, 1).withBacking(Backing.BOARD).withTube(line).withTube(square));
        assertEquals(List.of(Animation.STEADY, Animation.of(Effect.BLINK)), mesh.animations());
        assertEquals(24, mesh.lengths()[0], 1e-4);
        assertEquals(32, mesh.lengths()[1], 1e-4);
        assertTrue(!mesh.steady() && TubeMesh.of(Design.blank(2, 1).withTube(line)).steady());
        Quads board = mesh.layer(Layer.BOARD);
        assertTrue(Arrays.stream(board.tubes()).allMatch(tube -> tube == TubeMesh.NO_TUBE), "the board's quads");
        for (Layer layer : List.of(Layer.SOLID, Layer.GLASS, Layer.GLOW)) {
            Quads quads = mesh.layer(layer);
            for (int quad = 0; quad < quads.count(); quad++) {
                assertTrue(quads.tubes()[quad] == 0 || quads.tubes()[quad] == 1, layer + " quad " + quad);
            }
        }
        Quads glass = mesh.layer(Layer.GLASS);
        float least = 1;
        float most = 0;
        for (int corner = 0; corner < 4 * glass.count(); corner++) {
            float along = glass.along()[corner];
            if (glass.tubes()[corner / 4] == 0) {
                assertEquals(Math.max(0, Math.min(1, (glass.corners()[3 * corner] / PX - 4) / 24)), along, 1e-4,
                    "across the line, its rounded ends at its ends");
            } else {
                least = Math.min(least, along);
                most = Math.max(most, along);
            }
        }
        assertEquals(0, least, 1e-6, "round the loop from its start");
        assertEquals(1, most, 1e-6, "back to it");
    }

    /**
     * A frame lights a quad's corners alone, so a straight tube whose light runs along it, chase's or write-on's, has
     * corners along it no further apart than a quarter of chase's bands; a steady one keeps its straight line whole.
     */
    @Test
    void aTubeWhoseLightRunsAlongItHasCornersAlongItsStraightLines() {
        Tube shaft = Tube.open(PINK, List.of(Point.sharp(3, 8), Point.sharp(44, 8)));
        for (Effect effect : List.of(Effect.CHASE, Effect.WRITE_ON)) {
            double[] along = alongs(TubeMesh.of(Design.blank(3, 1).withTube(shaft.withEffect(effect))));
            double widest = IntStream.range(1, along.length).mapToDouble(i -> along[i] - along[i - 1]).max().orElse(1);
            assertTrue(widest <= Effects.CHASE_SPACING / 4 / 41 + 1e-4, effect + ": " + Arrays.toString(along));
        }
        assertArrayEquals(new double[] {0, 1}, alongs(TubeMesh.of(Design.blank(3, 1).withTube(shaft))), 1e-6);
    }

    // How far along their tube the glass's corners lie, each once, in order.
    private static double[] alongs(TubeMesh mesh) {
        Quads glass = mesh.layer(Layer.GLASS);
        return IntStream.range(0, 4 * glass.count())
            .mapToDouble(corner -> Math.round(glass.along()[corner] * 1e4) / 1e4).distinct().sorted().toArray();
    }

    /**
     * A corner sharper than a right angle, as an N's, is bent round an arc of the tube's radius, so its glass keeps its
     * width: none of it is drawn out past the corner's point, as a miter there would be, flattened to a wedge.
     */
    @Test
    void aSharpCornerIsBentRoundNotDrawnOutToAFlatPoint() {
        Tube n = Tube.open(PINK, List.of(Point.sharp(4, 4), Point.sharp(4, 28), Point.sharp(16, 4)));
        double length = Math.hypot(12, 24);
        double awayX = -12 / length;
        double awayY = 1 + 24 / length;
        double away = Math.hypot(awayX, awayY);
        Quads glass = TubeMesh.of(Design.blank(2, 2).withTube(n)).layer(Layer.GLASS);
        for (int quad = 0; quad < glass.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(glass, quad, corner);
                double past = ((at[0] / PX - 4) * awayX + (at[1] / PX - 28) * awayY) / away;
                assertTrue(past <= n.thickness().pixels() / 2 + 1e-3, "glass quad " + quad + " reaches " + past
                    + " px past the corner");
            }
        }
    }

    /**
     * A square loop's right-angled corners are mitered, and each side's glass is shaded by the way the side itself
     * faces right up to the miter, as a straight tube welded there is, not by the miter's diagonal: along every face a
     * corner's shade at one end is its shade at the other, unlit and lit, so the shading meets along the diagonal.
     */
    @Test
    void aMiteredCornersSidesKeepTheirOwnShadingUpToTheMiter() {
        Tube square = Tube.loop(PINK, List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(28, 28),
            Point.sharp(4, 28)));
        Quads glass = TubeMesh.of(Design.blank(2, 2).withTube(square)).layer(Layer.GLASS);
        for (int[] shades : List.of(glass.unlit(), glass.colors())) {
            for (int quad = 0; quad < glass.count(); quad++) {
                assertEquals(shades[quad * 4], shades[quad * 4 + 3], "quad " + quad + "'s starting side");
                assertEquals(shades[quad * 4 + 1], shades[quad * 4 + 2], "quad " + quad + "'s other side");
            }
        }
    }

    /**
     * The fullest sign, 64 bold tubes zigzagging over 8 by 3 blocks, draws its tubes within their own allowance, as
     * it was drawn while its glow shared their budget: sampled at the coarsest, each crossing bent, its glow's cells a
     * pixel apart, as no coarser glow makes room for tubes.
     */
    @Test
    void theFullestSignsTubesKeepToTheirAllowanceAndItsGlowStaysFine() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < 64; tube++) {
            int first = tube;
            tubes.add(new Tube(IntStream.range(0, 16).mapToObj(i -> new Point(i % 2 == 1 ? 127 : 1,
                2 + ((i / 2) * 7 + first) % 44, false)).toList(), false, PINK, Thickness.BOLD, Effect.STEADY,
                Timing.NONE));
        }
        Design full = Design.blank(8, 3).withBacking(Backing.BOARD).withTubes(tubes);
        TubeMesh mesh = TubeMesh.of(full);
        int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
        assertTrue(drawn <= 8_529, drawn + " tube quads, no more than while its glow shared their budget");
        assertEquals(1_629 * 5, drawn, "each piece one line, bent at its first 64 crossings, as it was");
        assertTrue(mesh.layer(Layer.GLOW).count() > mesh.layer(Layer.GLASS).count(),
            "its glow summed a pixel apart, not coarsened for tubes no coarser glow helps");
    }

    /**
     * No size of sign is drawn along fewer lines than while its glow shared its tubes' budget: eight bold curls a
     * block, over 1, 2, 4 and 8 blocks, along 102, 197, 404 and 628 lines then, five quads each, as their ends are
     * buried in each other.
     */
    @Test
    void noSizeOfSignIsDrawnAlongFewerLinesThanWhileItsGlowSharedTheBudget() {
        int[][] sizes = {{1, 1, 102}, {2, 1, 197}, {2, 2, 404}, {4, 2, 628}};
        for (int[] size : sizes) {
            TubeMesh mesh = TubeMesh.of(curls(size[0], size[1]));
            int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
            assertTrue(drawn >= 5 * size[2], size[0] + "x" + size[1] + ": " + drawn + " tube quads");
        }
    }

    /**
     * A tube ending buried in another, as an E's middle bar starts on its stem and a P's bowl ends on its own, is left
     * open there: a rounded end inside the other's glass showed through it as a dark notch. A free end stays rounded.
     */
    @Test
    void aTubeEndingInsideAnotherIsLeftOpenThere() {
        Tube stem = Tube.open(PINK, List.of(Point.sharp(8, 4), Point.sharp(8, 28)));
        Tube bar = Tube.open(PINK, List.of(Point.sharp(8, 16), Point.sharp(20, 16)));
        Quads glass = TubeMesh.of(Design.blank(2, 2).withTubes(List.of(stem, bar))).layer(Layer.GLASS);
        double[] across = IntStream.range(0, 4 * glass.count()).filter(corner -> glass.tubes()[corner / 4] == 1)
            .mapToDouble(corner -> glass.corners()[3 * corner] / PX).sorted().toArray();
        assertEquals(4 * (3 + 2 * 3), across.length, "the bar's glass: its three faces and its free end's two rings");
        assertEquals(8, across[0], 1e-4, "the bar's glass stops at the stem's axis");
        assertEquals(20 + 0.75 * Math.cos(Math.PI / 6), across[across.length - 1], 1e-4, "its free end rounded");
        List<Tube> p = Lettering.set(Design.blank(4, 2), "P", 16, 8, 30, PINK, Thickness.REGULAR);
        Quads letter = TubeMesh.of(Design.blank(4, 2).withTubes(p)).layer(Layer.GLASS);
        assertTrue(IntStream.range(0, 4 * letter.count()).filter(corner -> letter.along()[corner] == 1)
            .allMatch(corner -> letter.corners()[3 * corner] / PX >= 8 - 1e-4),
            "the P's bowl stops at its stem's axis");
        assertTrue(IntStream.range(0, 4 * letter.count()).filter(corner -> letter.along()[corner] == 0)
            .anyMatch(corner -> letter.corners()[3 * corner + 1] / PX < 14 - 0.6), "the P's stem's foot rounded");
    }

    /**
     * An open tube's core is rounded off inside its glass's rounded end, each its own radius past the tube's end, so
     * the two never meet, nor fight each other for depth.
     */
    @Test
    void anOpenTubesCoreIsRoundedOffInsideItsGlass() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        float[] core = across(mesh.layer(Layer.SOLID));
        float[] glass = across(mesh.layer(Layer.GLASS));
        float radius = Thickness.REGULAR.pixels() / 2;
        float coreEnd = radius * TubeLook.CORE * flats(2);
        assertArrayEquals(new float[] {(4 - coreEnd) * PX, (28 + coreEnd) * PX}, core, 1e-5F,
            "the core from " + core[0] / PX + " to " + core[1] / PX + " px");
        assertArrayEquals(new float[] {(4 - radius * flats(3)) * PX, (28 + radius * flats(3)) * PX}, glass, 1e-5F,
            "the glass");
    }

    // How far off its axis a layer of so many faces across stands at a face's middle, for each pixel of its radius.
    private static float flats(int faces) {
        return (float) Math.cos(Math.PI / 2 / faces);
    }

    // The least and the most x of a layer's corners, in blocks.
    private static float[] across(Quads quads) {
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int quad = 0; quad < quads.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                least = Math.min(least, corner(quads, quad, corner)[0]);
                most = Math.max(most, corner(quads, quad, corner)[0]);
            }
        }
        return new float[] {least, most};
    }

    /** A board's face and its four edges, a quad for each cell they cover, so each can be lit as its cell is. */
    @Test
    void aBoardAddsItsFaceAndItsEdgesCellByCell() {
        Design tube = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
        assertEquals(TubeMesh.of(tube).quads() + 2 + 2 * 3, TubeMesh.of(tube.withBacking(Backing.BOARD)).quads());
        assertEquals(6 + 2 * 5, TubeMesh.of(Design.blank(3, 2).withBacking(Backing.BOARD)).quads());
        assertEquals(0, TubeMesh.of(Design.blank(3, 2)).quads());
        Quads board = TubeMesh.of(Design.blank(3, 2).withBacking(Backing.BOARD)).layer(Layer.BOARD);
        for (int quad = 0; quad < board.count(); quad++) {
            float[] middle = center(board, quad);
            int col = Math.min(2, (int) Math.floor(middle[0]));
            int row = Math.min(1, (int) Math.floor(middle[1]));
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(board, quad, corner);
                assertTrue(at[0] >= col && at[0] <= col + 1 && at[1] >= row && at[1] <= row + 1,
                    "board quad " + quad + " lies in one cell");
            }
        }
    }

    @Test
    void everyQuadOfAStraightTubeFacesAwayFromIt() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(new Tube(List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)), false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE)));
        float[] middle = {16 * PX, 8 * PX, TubeMesh.AXIS * PX};
        for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
            Quads quads = mesh.layer(layer);
            for (int quad = 0; quad < quads.count(); quad++) {
                assertTrue(dot(normal(quads, quad), minus(center(quads, quad), middle)) > 0,
                    layer + " quad " + quad + " faces into the tube");
            }
        }
        assertEveryGlowFacesOut(mesh);
    }

    @Test
    void everyQuadOfACorneredLoopFacesAwayFromItsAxis() {
        Tube square = new Tube(List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(28, 28),
            Point.sharp(4, 28)), true, PINK, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 2).withTube(square));
        for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
            Quads quads = mesh.layer(layer);
            for (int quad = 0; quad < quads.count(); quad++) {
                float[] center = center(quads, quad);
                float[] axis = nearestOnSquare(center, 4 * PX, 28 * PX);
                axis = new float[] {axis[0], axis[1], TubeMesh.AXIS * PX};
                assertTrue(dot(normal(quads, quad), minus(center, axis)) > 0,
                    layer + " quad " + quad + " faces into the tube");
            }
        }
        assertEveryGlowFacesOut(mesh);
    }

    /**
     * A letter drawn in one stroke, a T retracing its bar: each line's glass keeps its left side on its left from one
     * end to the other, pinching to the axis where the stroke turns back, never twisting across it.
     */
    @Test
    void aStrokeTurningBackOnItselfDoesNotTwist() {
        float[][] path = {{2, 20}, {30, 20}, {16, 20}, {16, 4}};
        Tube stroke = Tube.open(PINK, List.of(Point.sharp(2, 20), Point.sharp(30, 20), Point.sharp(16, 20),
            Point.sharp(16, 4)));
        Quads glass = TubeMesh.of(Design.blank(2, 2).withTube(stroke)).layer(Layer.GLASS);
        for (int line = 0; line < path.length - 1; line++) {
            float[] from = path[line];
            float[] to = path[line + 1];
            for (int corner : new int[] {0, 3}) {
                float[] at = corner(glass, 3 * line, corner);
                float left = (to[0] - from[0]) * (at[1] / PX - from[1]) - (to[1] - from[1]) * (at[0] / PX - from[0]);
                assertTrue(left >= -1e-3F, "line " + line + "'s left edge crosses to its right at corner " + corner);
            }
        }
    }

    /**
     * A star's glow rounds off at its tips: no cell of it reaches farther from the star's tube than its reach and a
     * cell's diagonal, where a glow drawn out along each corner's miter would throw a spike off each tip.
     */
    @Test
    void aSharpTipsGlowDoesNotSpike() {
        Tube star = Shapes.filled(Shape.STAR, Shapes.centered(Shape.STAR, 48, 28), 0xFFE81A, Thickness.REGULAR).get(0);
        Quads glow = TubeMesh.of(Design.blank(3, 2).withTube(star)).layer(Layer.GLOW);
        float reach = star.thickness().pixels() / 2 + TubeLook.GLOW + (float) Math.sqrt(2) + 1e-3F;
        for (int quad = 0; quad < glow.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(glow, quad, corner);
                float away = toLoop(at[0] / PX, at[1] / PX, star.points());
                assertTrue(away <= reach, "glow quad " + quad + " reaches " + away + " px off the star");
            }
        }
    }

    /** A small ring, a dot or a letter's bowl, tighter than its glow reaches: none of its glow folds over. */
    @Test
    void theGlowInsideATightRingDoesNotFoldOver() {
        for (int radius = 2; radius <= 6; radius++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * i / 4;
                points.add(Point.smooth(16 + (int) Math.round(radius * Math.cos(angle)),
                    16 + (int) Math.round(radius * Math.sin(angle))));
            }
            for (Thickness thickness : Thickness.values()) {
                Tube ring = new Tube(Tube.withoutRepeats(points, true), true, PINK, thickness, Effect.STEADY,
                    Timing.NONE);
                assertEveryGlowFacesOut(TubeMesh.of(Design.blank(2, 2).withTube(ring)), "a " + thickness
                    + " ring of radius " + radius + ": ");
            }
        }
        Tube s = new Tube(List.of(Point.sharp(20, 4), Point.smooth(8, 6), Point.smooth(10, 14), Point.smooth(20, 18),
            Point.smooth(22, 26), Point.sharp(10, 28)), false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
        assertEveryGlowFacesOut(TubeMesh.of(Design.blank(2, 2).withTube(s)), "an S: ");
    }

    @Test
    void aBoardFacesOutFromItself() {
        Quads board = TubeMesh.of(Design.blank(3, 2).withBacking(Backing.BOARD)).layer(Layer.BOARD);
        float[] middle = {1.5F, 1, TubeMesh.BOARD * PX / 2};
        for (int quad = 0; quad < board.count(); quad++) {
            assertTrue(dot(normal(board, quad), minus(center(board, quad), middle)) > 0, "board quad " + quad);
        }
    }

    @Test
    void eachTemplateLiesOnItsSignThinnerThanItsBlocks() {
        for (Design design : Templates.ALL) {
            assertWithinSign(design, TubeMesh.of(design));
        }
    }

    @Test
    void tubesAlongTheGridsEdgesBendNoFurtherOutThanTheirGlow() {
        Design edges = Design.blank(2, 1).withTube(Tube.loop(PINK, List.of(Point.smooth(0, 0), Point.smooth(32, 0),
            Point.smooth(32, 16), Point.smooth(0, 16))));
        assertWithinSign(edges, TubeMesh.of(edges));
    }

    @Test
    void samplesHeldOntoOnePointAreOne() {
        float[] path = {4, 2, 1, -1, -1, -2, -2, -1, 2, 3};
        org.junit.jupiter.api.Assertions.assertArrayEquals(new float[] {4, 2, 1, 0, 0, 0, 2, 3},
            TubeMesh.heldToGrid(path, false, 16, 16));
        float[] loop = {0, 0, 8, 0, 8, 8, -1, -1};
        org.junit.jupiter.api.Assertions.assertArrayEquals(new float[] {0, 0, 8, 0, 8, 8},
            TubeMesh.heldToGrid(loop, true, 16, 16));
    }

    /**
     * A mesh's bytes are its quads' as held, each quad's four corners and how far along its tube each lies, their
     * colors and its tube, 84 bytes, the glow's cells drawn as quads among them, with each tube's length and a byte for
     * each point of each glow picture.
     */
    @Test
    void aMeshsBytesAreItsQuadsAsHeld() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))).withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4), Point.sharp(28, 4)))
            .withEffect(Effect.CHASE)));
        Picture picture = mesh.pictures().getFirst();
        assertEquals((mesh.quads() + mesh.glowCells().count()) * 84L + mesh.layer(Layer.GLASS).count() * 4L
            * Integer.BYTES + 2 * 4 + picture.across() * picture.up(), mesh.bytes(), "its glass's unlit colors too");
    }

    /**
     * Where no tube's glow is a picture, as where every tube chases, its cells drawn as quads are its glow, held and
     * counted once.
     */
    @Test
    void aGlowWithoutPicturesIsHeldOnce() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4),
            Point.sharp(28, 4))).withEffect(Effect.CHASE)));
        assertEquals(List.of(), mesh.pictures());
        assertSame(mesh.layer(Layer.GLOW), mesh.glowCells());
        assertEquals(mesh.quads() * 84L + mesh.layer(Layer.GLASS).count() * 4L * Integer.BYTES + 4, mesh.bytes());
    }

    /**
     * The glow of tubes lit alike in one color is one picture, its points' alphas those of its cells' corners, and is
     * left out of the cells drawn as quads; a chasing tube's glow, lit along it, stays cells.
     */
    @Test
    void tubesLitAlikeGlowAsAPictureAndAChasingOneAsCells() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))).withTube(Tube.open(PINK, List.of(Point.sharp(4, 12), Point.sharp(28, 12))))
            .withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4), Point.sharp(28, 4))).withEffect(Effect.CHASE)));
        assertEquals(1, mesh.pictures().size(), "the two steady pink tubes' one picture");
        Picture picture = mesh.pictures().getFirst();
        assertEquals(0, picture.tube());
        assertEquals(PINK & 0xFFFFFF, picture.color());
        Quads glow = mesh.layer(Layer.GLOW);
        Quads cells = mesh.glowCells();
        assertTrue(cells.count() > 0 && IntStream.range(0, cells.count()).allMatch(quad -> cells.tubes()[quad] == 2),
            "only the chasing tube's glow drawn as cells");
        assertEquals(glow.count(), cells.count() + IntStream.range(0, glow.count())
            .filter(quad -> glow.tubes()[quad] == 0).count(), "every cell either the picture's or drawn as one");
        int matched = 0;
        for (int quad = 0; quad < glow.count(); quad++) {
            matched += glow.tubes()[quad] == 0 ? assertCellOnPicture(glow, quad, picture) : 0;
        }
        assertTrue(matched > 0);
    }

    // Each corner of one of the glow's cells as opaque as the picture's point there; one.
    private static int assertCellOnPicture(Quads glow, int quad, Picture picture) {
        for (int corner = 0; corner < 4; corner++) {
            float[] at = corner(glow, quad, corner);
            int i = Math.round((at[0] / PX - picture.left()) / picture.step());
            int j = Math.round((at[1] / PX - picture.bottom()) / picture.step());
            assertEquals(glow.colors()[4 * quad + corner] >>> 24, picture.alphaAt(i, j), "cell " + quad);
            assertEquals(picture.at() * PX, at[2], 1e-6F);
        }
        return 1;
    }

    /**
     * A design's budget is 558 quads a block for its tubes, 8,529 at most; a cell of glow for each pixel of it and the
     * 10 round it its glow reaches; and its board's quads, where it has one.
     */
    @Test
    void theBudgetGrowsWithTheBlocksUpToTheMost() {
        assertEquals(558 + 36 * 36, TubeMesh.budget(Design.blank(1, 1)));
        assertEquals(2_232 + 52 * 52, TubeMesh.budget(Design.blank(2, 2)));
        assertEquals(8_529 + 116 * 84, TubeMesh.budget(Design.blank(6, 4)));
        assertEquals(8_529 + 148 * 68, TubeMesh.budget(Design.blank(8, 3)));
        assertEquals(4_464, TubeMesh.tubeAllowance(Design.blank(4, 2)));
        assertEquals(8_529, TubeMesh.tubeAllowance(Design.blank(4, 4)));
    }

    /**
     * A tube's glow fades to nothing at its reach, round its ends as along its sides: its corners that far out from its
     * axis or farther clear, so no edge shows where it stops, and those 3 pixels inside it still lit.
     */
    @Test
    void aTubesGlowFadesToNothingAtItsReach() {
        TubeMesh mesh = TubeMesh.of(Design.blank(4, 2).withTube(Tube.open(PINK, List.of(Point.sharp(16, 16),
            Point.sharp(48, 16)))));
        Quads glow = mesh.layer(Layer.GLOW);
        float reach = (Thickness.REGULAR.pixels() / 2 + TubeLook.GLOW) / Limits.PIXELS;
        int clear = 0;
        int lit = 0;
        for (int corner = 0; corner < 4 * glow.count(); corner++) {
            float x = glow.corners()[3 * corner];
            float y = glow.corners()[3 * corner + 1];
            double out = Math.hypot(x - Math.max(1, Math.min(3, x)), y - 1);
            boolean shows = glow.colors()[corner] >>> 24 > 0;
            assertTrue(out < reach || !shows, "corner " + corner + ", " + out + " blocks out");
            assertTrue(out > reach - 3 * PX || shows, "corner " + corner + ", " + out + " blocks out");
            clear += out >= reach ? 1 : 0;
            lit += out < reach - 3 * PX && x < 1 ? 1 : 0;
        }
        assertTrue(clear > 0 && lit > 0, "corners past its reach and lit round its end");
    }

    /**
     * Inside a ring tighter than its glow's reach, the light from all round it adds up, so its middle glows more than
     * a straight tube's glow as far out, but never solid: at most {@code 0.8} opaque, even inside a bold dot, its
     * color kept.
     */
    @Test
    void insideATightRingItsGlowAddsUpWithoutGoingSolid() {
        Tube ring = new Tube(List.of(Point.smooth(4, 8), Point.smooth(8, 12), Point.smooth(12, 8), Point.smooth(8, 4)),
            true, PINK, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
        Quads glow = TubeMesh.of(Design.blank(1, 1).withTube(ring)).layer(Layer.GLOW);
        int middle = IntStream.range(0, glow.count()).filter(quad -> corner(glow, quad, 0)[0] == 0.5F
            && corner(glow, quad, 0)[1] == 0.5F).findFirst().orElseThrow();
        float straight = TubeLook.glow(4 - Thickness.REGULAR.pixels() / 2);
        assertTrue(glow.colors()[4 * middle] >>> 24 > 2 * 0xFF * straight, "the middle lit from all round");
        Tube dot = new Tube(List.of(Point.smooth(6, 8), Point.smooth(8, 10), Point.smooth(10, 8), Point.smooth(8, 6)),
            true, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
        for (Tube each : List.of(ring, dot)) {
            int[] colors = TubeMesh.of(Design.blank(1, 1).withTube(each)).layer(Layer.GLOW).colors();
            assertTrue(Arrays.stream(colors).allMatch(argb -> argb >>> 24 <= Math.round(0.8F * 0xFF)), "not solid");
            assertTrue(Arrays.stream(colors).allMatch(argb -> (argb & 0xFFFFFF) == PINK), "pink throughout");
        }
    }

    /**
     * A design whose tubes pass their allowance at their finest sampling, its glow's points a pixel apart, is sampled
     * coarser before they are spaced wider: eight bold curls crowding a block, at their finest on a sign of 4 by 4.
     */
    @Test
    void aCrowdedDesignIsSampledCoarserBeforeItsGlowIsSpacedWider() {
        TubeMesh finest = TubeMesh.of(Design.blank(4, 4).withTubes(curls().tubes()));
        TubeMesh mesh = TubeMesh.of(curls());
        int tubes = finest.layer(Layer.SOLID).count() + finest.layer(Layer.GLASS).count();
        assertTrue(tubes > TubeMesh.tubeAllowance(curls()), tubes + " tube quads at its finest");
        int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
        assertTrue(drawn <= TubeMesh.tubeAllowance(curls()), drawn + " tube quads");
        assertTrue(mesh.quads() <= TubeMesh.budget(curls()), mesh.quads() + " quads");
        assertTrue(mesh.layer(Layer.GLASS).count() < finest.layer(Layer.GLASS).count(), "sampled coarser");
        assertTrue(mesh.layer(Layer.GLASS).count() > 8 * 7 * 3, "finer than each piece one line");
        assertCells(mesh.layer(Layer.GLOW), 1);
    }

    /** A design whose glow passes its budget at any sampling has its glow's points spaced wider: two pixels apart. */
    @Test
    void aDesignWhoseGlowPassesItsBudgetHasItsGlowSpacedWider() {
        Design open = Templates.OPEN;
        TubeMesh mesh = TubeMesh.of(open, TubeMesh.of(open).layer(Layer.GLOW).count());
        assertTrue(mesh.quads() <= TubeMesh.of(open).layer(Layer.GLOW).count(), mesh.quads() + " quads");
        assertCells(mesh.layer(Layer.GLOW), 2);
    }

    // Eight bold curls crowding one block.
    private static Design curls() {
        return curls(1, 1);
    }

    // Eight bold curls crowding each block of a sign so many blocks across and up.
    private static Design curls(int width, int height) {
        List<Tube> tubes = new ArrayList<>();
        for (int block = 0; block < width * height; block++) {
            for (int tube = 0; tube < 8; tube++) {
                tubes.add(curl(16 * (block % width), 16 * (block / width), tube));
            }
        }
        return Design.blank(width, height).withTubes(tubes);
    }

    // The nth of eight bold curls crowding the block whose corner is at a place.
    private static Tube curl(int x, int y, int nth) {
        List<Point> points = IntStream.range(0, 8)
            .mapToObj(i -> Point.smooth(x + (i % 2 == 0 ? 2 : 14), y + 1 + nth + i % 3)).toList();
        return new Tube(points, false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
    }

    /**
     * Tubes lit alike in one color, steady, blinking or pulsing, glow as one: in as many cells as steady ones. Tubes
     * each lit their own way, flickering, glow apart, as do tubes blinking in two colors.
     */
    @Test
    void tubesLitAlikeInOneColorGlowAsOneAndOthersApart() {
        int steady = glowCells(Effect.STEADY, PINK);
        assertEquals(steady, glowCells(Effect.BLINK, PINK), "blinking");
        assertEquals(steady, glowCells(Effect.PULSE, PINK), "pulsing");
        assertTrue(glowCells(Effect.FLICKER, PINK) > steady * 3 / 2, "flickering, apart");
        assertTrue(glowCells(Effect.BLINK, BLUE) > steady * 3 / 2, "blinking pink and blue, apart");
        Timing half = new Timing(Timing.STEPS / 2, Speed.NORMAL);
        assertTrue(glowCells(Effect.BLINK, PINK, Timing.NONE, half) > steady * 3 / 2, "blinking half a cycle apart");
        assertEquals(steady, glowCells(Effect.BLINK, PINK, half, half), "blinking, both set back alike");
        assertEquals(steady, glowCells(Effect.STEADY, PINK, Timing.NONE, half), "steady, its timing showing nothing");
    }

    // The glow's cells of two tubes 4 pixels apart, lit with an effect, the first pink and the second in a color.
    private static int glowCells(Effect effect, int color) {
        return glowCells(effect, color, Timing.NONE, Timing.NONE);
    }

    // As above, the first tube with one timing and the second with another.
    private static int glowCells(Effect effect, int color, Timing first, Timing second) {
        Tube low = new Tube(List.of(Point.sharp(4, 6), Point.sharp(28, 6)), false, PINK, Thickness.REGULAR, effect,
            first);
        Tube high = new Tube(List.of(Point.sharp(4, 10), Point.sharp(28, 10)), false, color, Thickness.REGULAR, effect,
            second);
        return TubeMesh.of(Design.blank(2, 1).withTube(low).withTube(high)).layer(Layer.GLOW).count();
    }

    /** The most quads a design can take stay within its budget, its tubes all steady, all blinking or all pulsing. */
    @Test
    void theMostQuadsADesignCanTakeStayWithinTheBudget() {
        for (Effect effect : List.of(Effect.STEADY, Effect.BLINK, Effect.PULSE)) {
            Design zigzags = zigzags(effect);
            assertEquals(Limits.MAX_POINTS, zigzags.pointCount());
            TubeMesh mesh = TubeMesh.of(zigzags);
            assertTrue(mesh.quads() <= TubeMesh.budget(zigzags), effect + ": " + mesh.quads() + " quads");
            assertTrue(mesh.quads() > 7 * (Limits.MAX_POINTS - Limits.MAX_TUBES), mesh.quads() + " quads, too few");
            assertWithinSign(zigzags, mesh, Crossovers.MOST_OUT);
        }
    }

    // The most points a design holds, as bold tubes lit with an effect, zigzagging across an 8×3 board.
    private static Design zigzags(Effect effect) {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_POINTS / Limits.MAX_TUBES; i++) {
                points.add(Point.smooth(i % 2 == 0 ? 1 : 127, 2 + (i / 2 * 7 + tube) % 44));
            }
            tubes.add(new Tube(points, false, PINK, Thickness.BOLD, effect, Timing.NONE));
        }
        return Design.blank(8, 3).withBacking(Backing.BOARD).withTubes(tubes);
    }

    /** Every glow quad faces off the wall, by both its triangles; one held to no width is left out. */
    private static void assertEveryGlowFacesOut(TubeMesh mesh) {
        assertEveryGlowFacesOut(mesh, "");
    }

    private static void assertEveryGlowFacesOut(TubeMesh mesh, String what) {
        Quads glow = mesh.layer(Layer.GLOW);
        for (int quad = 0; quad < glow.count(); quad++) {
            float[] a = corner(glow, quad, 0);
            float[] b = corner(glow, quad, 1);
            float[] c = corner(glow, quad, 2);
            float[] d = corner(glow, quad, 3);
            float first = cross(minus(b, a), minus(c, a))[2];
            float second = cross(minus(c, a), minus(d, a))[2];
            assertTrue(first >= -1e-9F && second >= -1e-9F, what + "glow quad " + quad + " folds toward the wall");
        }
    }

    /** Every corner within the grid grown by a tube's glow and radius, and no deeper off the wall than its blocks. */
    private static void assertWithinSign(Design design, TubeMesh mesh) {
        assertWithinSign(design, mesh, (float) SignCells.DEPTH);
    }

    // As above, no farther off the wall than so many pixels.
    private static void assertWithinSign(Design design, TubeMesh mesh, float most) {
        float margin = (TubeLook.GLOW + Thickness.BOLD.pixels() / 2) * PX + 1e-4F;
        for (Layer layer : Layer.values()) {
            float[] corners = mesh.layer(layer).corners();
            for (int i = 0; i < corners.length; i += 3) {
                String at = layer + " corner " + corners[i] + ", " + corners[i + 1] + ", " + corners[i + 2];
                assertTrue(corners[i] >= -margin && corners[i] <= design.width() + margin, at);
                assertTrue(corners[i + 1] >= -margin && corners[i + 1] <= design.height() + margin, at);
                assertTrue(corners[i + 2] >= 0 && corners[i + 2] <= most * PX + 1e-4F, at);
            }
        }
    }

    private static float[] corner(Quads quads, int quad, int corner) {
        int at = 12 * quad + 3 * corner;
        return new float[] {quads.corners()[at], quads.corners()[at + 1], quads.corners()[at + 2]};
    }

    private static float[] center(Quads quads, int quad) {
        float[] sum = new float[3];
        for (int corner = 0; corner < 4; corner++) {
            float[] at = corner(quads, quad, corner);
            for (int axis = 0; axis < 3; axis++) {
                sum[axis] += at[axis] / 4;
            }
        }
        return sum;
    }

    /** The quad's normal by its winding, from its first three corners that are apart. */
    private static float[] normal(Quads quads, int quad) {
        float[] a = corner(quads, quad, 0);
        float[] b = corner(quads, quad, 1);
        float[] c = corner(quads, quad, 2);
        float[] d = corner(quads, quad, 3);
        float[] n = cross(minus(b, a), minus(c, b));
        float[] m = cross(minus(c, a), minus(d, a));
        return dot(n, n) > dot(m, m) ? n : m;
    }

    /** How far a point lies from a closed polyline through points, in pixels. */
    private static float toLoop(float x, float y, List<Point> points) {
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            Point a = points.get(i);
            Point b = points.get((i + 1) % points.size());
            float dx = b.x() - a.x();
            float dy = b.y() - a.y();
            float t = Math.max(0, Math.min(1, ((x - a.x()) * dx + (y - a.y()) * dy) / (dx * dx + dy * dy)));
            nearest = Math.min(nearest, (float) Math.hypot(x - (a.x() + t * dx), y - (a.y() + t * dy)));
        }
        return nearest;
    }

    private static float[] nearestOnSquare(float[] p, float low, float high) {
        float x = Math.max(low, Math.min(high, p[0]));
        float y = Math.max(low, Math.min(high, p[1]));
        float toLeft = Math.abs(x - low);
        float toRight = Math.abs(high - x);
        float toBottom = Math.abs(y - low);
        float toTop = Math.abs(high - y);
        float nearest = Math.min(Math.min(toLeft, toRight), Math.min(toBottom, toTop));
        if (nearest == toLeft) {
            return new float[] {low, y};
        }
        if (nearest == toRight) {
            return new float[] {high, y};
        }
        return nearest == toBottom ? new float[] {x, low} : new float[] {x, high};
    }

    private static float[] minus(float[] a, float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
