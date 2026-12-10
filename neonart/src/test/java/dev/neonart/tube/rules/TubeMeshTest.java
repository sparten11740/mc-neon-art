package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The quads a design is drawn as: how many, where they lie, which way they face, and within the budget. */
class TubeMeshTest {
    private static final int PINK = 0xFF2D95;
    private static final float PX = 1F / Limits.PIXELS;

    @Test
    void aStraightOpenTubeIsItsFacesItsCapsAndItsGlow() {
        // The glow runs from under the tube's axis, so no wall shows between it and the glass standing off the wall.
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        assertEquals(2 + 2, mesh.layer(Layer.SOLID).count(), "the core's two faces and a cap each end");
        assertEquals(3 + 2 * 2, mesh.layer(Layer.GLASS).count(), "the glass's three faces and two caps each end");
        assertEquals(2 * 5 + 2 * 4 * 5, mesh.layer(Layer.GLOW).count(),
            "the glow, five strips each side, and a fan of four pieces through each of its five rings each end");
        assertEquals(61, mesh.quads());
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
            Point.sharp(36, 12)), true, PINK, Thickness.REGULAR, Effect.BLINK);
        TubeMesh mesh = TubeMesh.of(Design.blank(3, 1).withBacking(Backing.BOARD).withTube(line).withTube(square));
        assertEquals(List.of(Effect.STEADY, Effect.BLINK), mesh.effects());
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
                assertEquals((glass.corners()[3 * corner] / PX - 4) / 24, along, 1e-4, "across the line");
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

    /** An open tube's core ends a hair short of its glass, so the glass's cap does not fight the core's for depth. */
    @Test
    void anOpenTubesCoreEndsShortOfItsGlass() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        float[] core = across(mesh.layer(Layer.SOLID));
        float[] glass = across(mesh.layer(Layer.GLASS));
        assertTrue(core[0] - glass[0] > 0.04F * PX && glass[1] - core[1] > 0.04F * PX,
            "the core runs from " + core[0] / PX + " to " + core[1] / PX + " px, the glass " + glass[0] / PX + " to "
                + glass[1] / PX);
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
            Point.sharp(28, 8)), false, PINK, Thickness.BOLD, Effect.STEADY)));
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
            Point.sharp(4, 28)), true, PINK, Thickness.REGULAR, Effect.STEADY);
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
     * A star's glow rounds off at its tips: no corner of it lies farther from the star's tube than its reach a quarter
     * again, where a miter as sharp as the glass's would throw a spike off each tip.
     */
    @Test
    void aSharpTipsGlowDoesNotSpike() {
        Tube star = Shapes.filled(Shape.STAR, Shapes.centered(Shape.STAR, 48, 28), 0xFFE81A, Thickness.REGULAR).get(0);
        Quads glow = TubeMesh.of(Design.blank(3, 2).withTube(star)).layer(Layer.GLOW);
        float reach = (star.thickness().pixels() / 2 + TubeLook.GLOW) * 1.25F + 1e-3F;
        for (int quad = 0; quad < glow.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(glow, quad, corner);
                float away = toLoop(at[0] / PX, at[1] / PX, star.points());
                assertTrue(away <= reach, "glow quad " + quad + " reaches " + away + " px off the star");
            }
        }
    }

    /**
     * A small bold ring, a dot or a letter's bowl, tighter than its glow reaches: the glow inside it is held within the
     * bend, so none of it folds back over itself.
     */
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
                Tube ring = new Tube(Tube.withoutRepeats(points, true), true, PINK, thickness, Effect.STEADY);
                assertEveryGlowFacesOut(TubeMesh.of(Design.blank(2, 2).withTube(ring)), "a " + thickness
                    + " ring of radius " + radius + ": ");
            }
        }
        Tube s = new Tube(List.of(Point.sharp(20, 4), Point.smooth(8, 6), Point.smooth(10, 14), Point.smooth(20, 18),
            Point.smooth(22, 26), Point.sharp(10, 28)), false, PINK, Thickness.BOLD, Effect.STEADY);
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
     * colors and its tube, 84 bytes, with each tube's length.
     */
    @Test
    void aMeshsBytesAreItsQuadsAsHeld() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        assertEquals(61 * 84 + 7 * 4 * Integer.BYTES + 4, mesh.bytes(), "its glass's unlit colors too");
    }

    /** A design's budget is 1,024 quads a block, 16,384 at most: a 1×1 a sixteenth of a 6×4. */
    @Test
    void theBudgetGrowsWithTheBlocksUpToTheMost() {
        assertEquals(1_024, TubeMesh.budget(Design.blank(1, 1)));
        assertEquals(4_096, TubeMesh.budget(Design.blank(2, 2)));
        assertEquals(TubeMesh.MOST_QUADS, TubeMesh.budget(Design.blank(6, 4)));
        assertEquals(TubeMesh.MOST_QUADS, TubeMesh.budget(Design.blank(8, 3)));
    }

    /**
     * A tube's glow fades to nothing at its reach, round its ends as along its sides: its corners that far out from its
     * axis clear, and only those, so no edge shows where it stops.
     */
    @Test
    void aTubesGlowFadesToNothingAtItsReach() {
        TubeMesh mesh = TubeMesh.of(Design.blank(4, 2).withTube(Tube.open(PINK, List.of(Point.sharp(16, 16),
            Point.sharp(48, 16)))));
        Quads glow = mesh.layer(Layer.GLOW);
        float reach = (Thickness.REGULAR.pixels() / 2 + TubeLook.GLOW) / Limits.PIXELS;
        int clear = 0;
        for (int corner = 0; corner < 4 * glow.count(); corner++) {
            float x = glow.corners()[3 * corner];
            float y = glow.corners()[3 * corner + 1];
            double out = Math.hypot(x - Math.max(1, Math.min(3, x)), y - 1);
            boolean far = Math.abs(out - reach) < 1e-4;
            clear += far ? 1 : 0;
            assertEquals(far, glow.colors()[corner] >>> 24 == 0, "corner " + corner + ", " + out + " blocks out");
        }
        assertTrue(clear > 0);
    }

    /**
     * Inside a ring tighter than its glow's reach, the glow's rings are drawn in to fit short of its middle, so it
     * still fades to nothing there rather than stop at an edge: its corners nearest the middle clear.
     */
    @Test
    void insideATightRingItsGlowStillFadesToNothing() {
        Tube ring = new Tube(List.of(Point.smooth(4, 8), Point.smooth(8, 12), Point.smooth(12, 8), Point.smooth(8, 4)),
            true, PINK, Thickness.REGULAR, Effect.STEADY);
        Quads glow = TubeMesh.of(Design.blank(1, 1).withTube(ring)).layer(Layer.GLOW);
        double[] out = new double[4 * glow.count()];
        for (int corner = 0; corner < out.length; corner++) {
            out[corner] = Math.hypot(glow.corners()[3 * corner] - 0.5, glow.corners()[3 * corner + 1] - 0.5);
        }
        double nearest = Arrays.stream(out).min().orElseThrow();
        for (int corner = 0; corner < out.length; corner++) {
            assertTrue(out[corner] > nearest + 1e-4 || glow.colors()[corner] >>> 24 == 0, "corner " + corner);
        }
    }

    /**
     * A design whose glow through its most rings passes its budget at its finest sampling is drawn through fewer there
     * before it is sampled coarser: three smooth rings in a block, as finely sampled, their glow three strips a side
     * of five.
     */
    @Test
    void aCrowdedDesignsGlowFadesThroughFewerRingsBeforeItsCurvesCoarsen() {
        List<Tube> tubes = new ArrayList<>();
        for (int radius = 7; radius > 4; radius--) {
            tubes.add(new Tube(List.of(Point.smooth(8 - radius, 8), Point.smooth(8, 8 + radius),
                Point.smooth(8 + radius, 8), Point.smooth(8, 8 - radius)), true, PINK, Thickness.THIN, Effect.STEADY));
        }
        Design rings = Design.blank(1, 1).withTubes(tubes);
        TubeMesh finest = TubeMesh.of(rings, Integer.MAX_VALUE);
        TubeMesh mesh = TubeMesh.of(rings);
        assertTrue(finest.quads() > TubeMesh.budget(rings), finest.quads() + " quads at its finest");
        assertTrue(mesh.quads() <= TubeMesh.budget(rings), mesh.quads() + " quads");
        assertEquals(finest.layer(Layer.GLASS).count(), mesh.layer(Layer.GLASS).count(), "as finely sampled");
        assertEquals(finest.layer(Layer.GLOW).count() * 3 / 5, mesh.layer(Layer.GLOW).count());
    }

    /** A single block of smooth curves, which its finest sampling draws in more than 1,024 quads, is held to them. */
    @Test
    void aSingleBlockOfCurvesIsHeldToItsBudget() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < 8; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                points.add(Point.smooth(i % 2 == 0 ? 2 : 14, 1 + tube + i % 3));
            }
            tubes.add(new Tube(points, false, PINK, Thickness.BOLD, Effect.STEADY));
        }
        Design curls = Design.blank(1, 1).withTubes(tubes);
        TubeMesh mesh = TubeMesh.of(curls);
        assertTrue(mesh.quads() <= 1_024, mesh.quads() + " quads");
        assertTrue(mesh.quads() > 8 * 7 * 9, mesh.quads() + " quads, fewer than each piece one line");
    }

    @Test
    void theMostQuadsADesignCanTakeStayWithinTheBudget() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_POINTS / Limits.MAX_TUBES; i++) {
                points.add(Point.smooth(i % 2 == 0 ? 1 : 127, 2 + (i / 2 * 7 + tube) % 44));
            }
            tubes.add(new Tube(points, false, PINK, Thickness.BOLD, Effect.STEADY));
        }
        Design zigzags = Design.blank(8, 3).withBacking(Backing.BOARD).withTubes(tubes);
        assertEquals(Limits.MAX_POINTS, zigzags.pointCount());
        TubeMesh mesh = TubeMesh.of(zigzags);
        assertTrue(mesh.quads() <= TubeMesh.MOST_QUADS, mesh.quads() + " quads");
        assertTrue(mesh.quads() > 7 * (Limits.MAX_POINTS - Limits.MAX_TUBES), mesh.quads() + " quads, too few");
        assertWithinSign(zigzags, mesh, Crossovers.MOST_OUT);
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
