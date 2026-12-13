package dev.neonart.tube.rules;

import static dev.neonart.tube.rules.TubeMeshFixtures.PINK;
import static dev.neonart.tube.rules.TubeMeshFixtures.PX;
import static dev.neonart.tube.rules.TubeMeshFixtures.across;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertCells;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertEveryGlowFacesOut;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertWithinSign;
import static dev.neonart.tube.rules.TubeMeshFixtures.corner;
import static dev.neonart.tube.rules.TubeMeshFixtures.cross;
import static dev.neonart.tube.rules.TubeMeshFixtures.dot;
import static dev.neonart.tube.rules.TubeMeshFixtures.minus;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The quads a design is drawn as: how many, where they lie, which way they face, and within the budget. */
class TubeMeshTest {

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
     * Every template's glass faces away from its core, the nearest of its own tube's core quads behind each glass quad,
     * so a depth drawn of its front faces alone, as the game's water mask draws on 1.21.11, covers it: all but slivers
     * under a pixel square where a stroke bends sharply, which can face either way (two in the first template).
     */
    @Test
    void everyTemplatesGlassFacesAwayFromItsCore() {
        for (Design design : Templates.ALL) {
            TubeMesh mesh = TubeMesh.of(design);
            Quads glass = mesh.layer(Layer.GLASS);
            Quads core = mesh.layer(Layer.SOLID);
            List<Integer> inward = IntStream.range(0, glass.count())
                .filter(quad -> dot(normal(glass, quad), normal(glass, quad)) > PX * PX * PX * PX)
                .filter(quad -> facesIn(glass, quad, core)).boxed().toList();
            assertEquals(List.of(), inward, "template " + Templates.ALL.indexOf(design) + "'s glass quads facing in");
        }
    }

    // Whether a glass quad faces toward its tube's core quad nearest it.
    private static boolean facesIn(Quads glass, int quad, Quads core) {
        return dot(normal(glass, quad), minus(center(glass, quad), nearestCore(core, glass, quad))) <= 0;
    }

    // The middle of the core quad of a glass quad's own tube nearest the glass quad's middle.
    private static float[] nearestCore(Quads core, Quads glass, int quad) {
        float[] middle = center(glass, quad);
        float[] nearest = null;
        float least = Float.MAX_VALUE;
        for (int c = 0; c < core.count(); c++) {
            float[] at = center(core, c);
            float[] apart = minus(at, middle);
            if (core.tubes()[c] == glass.tubes()[quad] && dot(apart, apart) < least) {
                least = dot(apart, apart);
                nearest = at;
            }
        }
        return nearest;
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

}
