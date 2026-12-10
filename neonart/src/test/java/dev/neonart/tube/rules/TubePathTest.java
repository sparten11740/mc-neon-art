package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A tube's path sampled: through its points, straight at sharp ones, curved through smooth ones, within tolerance. */
class TubePathTest {
    private static final int PINK = 0xFF2D95;
    private static final double TOLERANCE = 0.1;

    @Test
    void aStraightPieceIsOneLine() {
        assertArrayEquals(new float[] {0, 0, 32, 0}, sampled(Tube.open(PINK, List.of(Point.sharp(0, 0),
            Point.sharp(32, 0)))));
    }

    /**
     * Cut to a length, each longer line becomes as few equal lines as are no longer, a closed path's line back to its
     * first sample too, and a line no longer stays one.
     */
    @Test
    void longLinesAreCutIntoEqualLinesNoLongerThanTheLength() {
        assertArrayEquals(new float[] {0, 0, 4, 0, 8, 0, 12, 0, 12, 3}, TubePath.cut(new float[] {0, 0, 12, 0, 12, 3},
            false, 4));
        assertArrayEquals(new float[] {0, 0, 6, 0, 6, 6, 3, 3}, TubePath.cut(new float[] {0, 0, 6, 0, 6, 6}, true, 6));
    }

    /**
     * A corner sharper than a right angle, as an N's, is bent round an arc of the radius, tangent to its lines and in
     * lines turning by 30 degrees at most; the path's ends stay where they were.
     */
    @Test
    void aCornerSharperThanARightAngleIsBentRoundAnArc() {
        float[] round = TubePath.rounded(new float[] {4, 4, 4, 28, 16, 4}, false, 1);
        double reach = Math.tan((Math.PI - Math.atan2(12, 24)) / 2);
        assertArrayEquals(new float[] {4, 4, 4, (float) (28 - reach)}, Arrays.copyOf(round, 4), 1e-4F);
        assertArrayEquals(new float[] {16, 4}, Arrays.copyOfRange(round, round.length - 2, round.length));
        for (int i = 2; i < round.length - 2; i += 2) {
            assertEquals(1, Math.hypot(round[i] - 5, round[i + 1] - (28 - reach)), 1e-3, "sample " + i / 2);
        }
        assertTrue(mostTurn(round, false) <= Math.toRadians(TubePath.ARC_STEP_DEGREES) + 1e-4);
        float[] closed = TubePath.rounded(new float[] {0, 0, 20, 0, 10, 17.32F}, true, 1);
        assertTrue(mostTurn(closed, true) <= Math.toRadians(TubePath.ARC_STEP_DEGREES) + 1e-4,
            "round a closed path's every corner, its first among them");
    }

    /**
     * A path rounded keeps each sample's place along it as it was: an arc's samples spread between where it leaves
     * the lines, and a closed path's first corner's arc starting before its start, its last place its whole length on.
     */
    @Test
    void aRoundedPathKeepsEachSamplesPlaceAlongThePathAsItWas() {
        TubePath.Rounded n = TubePath.roundedAlong(new float[] {4, 4, 4, 28, 16, 4}, false, 1);
        double reach = Math.tan((Math.PI - Math.atan2(12, 24)) / 2);
        float[] along = n.along();
        assertEquals(n.path().length / 2, along.length);
        assertArrayEquals(new float[] {0, (float) (24 - reach)}, Arrays.copyOf(along, 2), 1e-4F);
        assertArrayEquals(new float[] {(float) (24 + reach), (float) (24 + Math.hypot(12, 24))},
            Arrays.copyOfRange(along, along.length - 2, along.length), 1e-4F);
        float[] corners = {0, 0, 20, 0, 10, 17.32F};
        float[] round = TubePath.roundedAlong(corners, true, 1).along();
        assertTrue(round[0] < 0, "the first corner's arc starting before the start: " + round[0]);
        assertEquals(TubePath.along(corners, true)[3], round[round.length - 1] - round[0], 1e-3);
        for (int i = 1; i < round.length; i++) {
            assertTrue(round[i] > round[i - 1], "on along the path at " + i + ": " + Arrays.toString(round));
        }
    }

    /**
     * Lines too short for an arc of the radius bend round a smaller one, through their middles; a right angle, and a
     * turn nearly straight back on itself, stay sharp.
     */
    @Test
    void shortLinesBendRoundLessAndRightAnglesAndRetracesStaySharp() {
        float[] round = TubePath.rounded(new float[] {0, 0, 2, 0, 0, 1}, false, 1);
        double length = Math.hypot(2, 1);
        assertArrayEquals(new float[] {0, 0, 1, 0}, Arrays.copyOf(round, 4), 1e-4F);
        assertArrayEquals(new float[] {(float) (2 - 2 / length), (float) (1 / length), 0, 1},
            Arrays.copyOfRange(round, round.length - 4, round.length), 1e-4F);
        float[] square = {0, 0, 10, 0, 10, 10};
        assertArrayEquals(square, TubePath.rounded(square, false, 1));
        float[] back = {0, 0, 10, 0, 0, 1};
        assertArrayEquals(back, TubePath.rounded(back, false, 1));
    }

    @Test
    void anOpenTubesOwnEndsDoNotBendIt() {
        assertArrayEquals(new float[] {0, 0, 32, 0}, sampled(Tube.open(PINK, List.of(Point.smooth(0, 0),
            Point.smooth(32, 0)))));
    }

    @Test
    void aCornerIsPassedStraightThrough() {
        assertArrayEquals(new float[] {0, 0, 16, 16, 32, 0}, sampled(Tube.open(PINK, List.of(Point.sharp(0, 0),
            Point.sharp(16, 16), Point.sharp(32, 0)))));
    }

    @Test
    void pointsInOneLineMakeStraightPiecesThoughSmooth() {
        assertArrayEquals(new float[] {0, 0, 16, 0, 32, 0}, sampled(Tube.open(PINK, List.of(Point.smooth(0, 0),
            Point.smooth(16, 0), Point.smooth(32, 0)))));
    }

    @Test
    void aSmoothPointIsCurvedThroughAndPassed() {
        Tube tube = Tube.open(PINK, List.of(Point.sharp(0, 0), Point.smooth(16, 16), Point.sharp(32, 0)));
        float[] path = sampled(tube);
        assertTrue(path.length / 2 > 3, "a bend sampled into " + (path.length / 2) + " points");
        assertTrue(passes(path, 16, 16), "the path misses its smooth point");
        assertEquals(0, path[0]);
        assertEquals(32, path[path.length - 2]);
        assertWithinTolerance(tube, path);
        for (int i = 1; i < path.length; i += 2) {
            assertTrue(path[i] <= 16 + 1e-4, "the curve rises past its point to " + path[i]);
        }
    }

    /**
     * An S through its middle piece: turned half round about its middle, which lies on its chord, so only the quarter
     * and three-quarter probes see the curve stray (0.44 px), and a cut on the middle alone would leave it one line.
     */
    @Test
    void anSWhoseMiddleLiesOnItsChordIsStillCut() {
        Tube tube = Tube.open(PINK, List.of(Point.smooth(0, 0), Point.smooth(10, 0), Point.smooth(20, 10),
            Point.smooth(30, 10)));
        assertWithinTolerance(tube, sampled(tube));
    }

    @Test
    void aClosedTubeComesBackRoundToItsFirstPoint() {
        Tube ring = Tube.loop(PINK, List.of(Point.smooth(16, 0), Point.smooth(32, 16), Point.smooth(16, 32),
            Point.smooth(0, 16)));
        float[] path = sampled(ring);
        assertEquals(16, path[0]);
        assertEquals(0, path[1]);
        assertTrue(path[path.length - 2] != 16 || path[path.length - 1] != 0, "the first point repeated at the end");
        for (Point point : ring.points()) {
            assertTrue(passes(path, point.x(), point.y()), "the ring misses " + point);
        }
        assertWithinTolerance(ring, path);
    }

    /**
     * Smooth points crowded together, where a uniform spline loops back on itself: the centripetal one turns through
     * them, no sampled line turning back against the one before it nor crossing another.
     */
    @Test
    void crowdedSmoothPointsNeitherLoopNorCusp() {
        Tube tube = Tube.open(PINK, List.of(Point.sharp(0, 0), Point.smooth(30, 0), Point.smooth(31, 1),
            Point.smooth(32, 30), Point.sharp(60, 30)));
        float[] path = sampled(tube);
        assertWithinTolerance(tube, path);
        for (int i = 2; i + 3 < path.length; i += 2) {
            double inX = path[i] - path[i - 2];
            double inY = path[i + 1] - path[i - 1];
            double outX = path[i + 2] - path[i];
            double outY = path[i + 3] - path[i + 1];
            assertTrue(inX * outX + inY * outY > 0, "the path turns back at " + path[i] + ", " + path[i + 1]);
        }
        for (int line = 0; line + 1 < path.length / 2; line++) {
            assertTrue(crossesNoLaterLine(path, line), "the path loops across its line from " + path[2 * line] + ", "
                + path[2 * line + 1]);
        }
    }

    @Test
    void aTightBendIsSampledNoFinerThanItsMostCuts() {
        Tube tube = Tube.open(PINK, List.of(Point.sharp(0, 0), Point.smooth(64, 64), Point.sharp(128, 0)));
        float[] path = TubePath.sample(tube, 1e-9);
        assertTrue(path.length / 2 <= 1 + 2 * TubePath.MOST_CUTS, (path.length / 2) + " samples");
    }

    /** Six smooth points zigzagging, so every piece bends. */
    private static final List<Point> ZIGZAG = List.of(Point.smooth(2, 2), Point.smooth(8, 12), Point.smooth(14, 3),
        Point.smooth(20, 13), Point.smooth(26, 4), Point.smooth(30, 12));

    /** A tube's pieces, each from its point to the next, laid end to end, are its path. */
    @Test
    void piecesEndToEndAreThePath() {
        for (Tube tube : List.of(Tube.open(PINK, ZIGZAG), Tube.loop(PINK, ZIGZAG))) {
            assertArrayEquals(sampled(tube), joined(tube), tube.closed() ? "closed" : "open");
        }
    }

    // A tube's pieces laid end to end, each piece's last point dropped as the next begins with it, or a closed tube's
    // first does.
    private static float[] joined(Tube tube) {
        List<Float> joined = new ArrayList<>();
        for (int piece = 0; piece < TubePath.pieces(tube); piece++) {
            float[] path = TubePath.piece(tube, piece, TOLERANCE);
            int kept = tube.closed() || piece < TubePath.pieces(tube) - 1 ? path.length - 2 : path.length;
            for (int i = 0; i < kept; i++) {
                joined.add(path[i]);
            }
        }
        float[] out = new float[joined.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = joined.get(i);
        }
        return out;
    }

    /** A point shapes the pieces either side of it and one more each way, held to an open tube's ends. */
    @Test
    void aPointShapesTheTwoPiecesBesideItAndOneMoreEachWay() {
        Tube open = Tube.open(PINK, ZIGZAG);
        assertEquals(List.of(0, 1), TubePath.shapedBy(open, 0));
        assertEquals(List.of(1, 2, 3, 4), TubePath.shapedBy(open, 3));
        assertEquals(List.of(3, 4), TubePath.shapedBy(open, 5));
        assertEquals(List.of(0, 1, 4, 5), TubePath.shapedBy(Tube.loop(PINK, ZIGZAG), 0));
    }

    /**
     * Each point of a tube moved, or switched between smooth and sharp: every piece whose path changed is one it
     * shapes, open or closed.
     */
    @Test
    void noPieceAPointDoesNotShapeChangesWithIt() {
        for (Tube tube : List.of(Tube.open(PINK, ZIGZAG), Tube.loop(PINK, ZIGZAG))) {
            for (int point = 0; point < ZIGZAG.size(); point++) {
                Point was = ZIGZAG.get(point);
                checkShapedBy(tube, point, was.movedTo(was.x() + 3, was.y() - 2));
                checkShapedBy(tube, point, was.withSharp(true));
            }
        }
    }

    // The most any sample of a path turns it, in radians: a closed path's first and last among them.
    private static double mostTurn(float[] path, boolean closed) {
        int samples = path.length / 2;
        double most = 0;
        for (int i = closed ? 0 : 1; i < (closed ? samples : samples - 1); i++) {
            int before = Math.floorMod(i - 1, samples);
            int after = (i + 1) % samples;
            double in = Math.atan2(path[2 * i + 1] - path[2 * before + 1], path[2 * i] - path[2 * before]);
            double out = Math.atan2(path[2 * after + 1] - path[2 * i + 1], path[2 * after] - path[2 * i]);
            most = Math.max(most, Math.abs(Math.IEEEremainder(out - in, 2 * Math.PI)));
        }
        return most;
    }

    private static void checkShapedBy(Tube tube, int point, Point moved) {
        List<Point> points = new ArrayList<>(tube.points());
        points.set(point, moved);
        Tube changed = tube.withPoints(points);
        for (int piece = 0; piece < TubePath.pieces(tube); piece++) {
            boolean same = Arrays.equals(TubePath.piece(tube, piece, TOLERANCE),
                TubePath.piece(changed, piece, TOLERANCE));
            assertTrue(same || TubePath.shapedBy(tube, point).contains(piece), (tube.closed() ? "closed" : "open")
                + ", point " + point + " to " + moved + " changed piece " + piece);
        }
    }

    private static float[] sampled(Tube tube) {
        return TubePath.sample(tube, TOLERANCE);
    }

    private static boolean passes(float[] path, float x, float y) {
        for (int i = 0; i < path.length; i += 2) {
            if (path[i] == x && path[i + 1] == y) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every point of each piece's curve, taken finely, lies within the tolerance of the polyline, give or take a tenth:
     * each piece is a cubic, so a stretch of it strays from its chord at most 9.4% farther than the most its quarter,
     * half and three-quarter points do, the probes a cut stops on.
     */
    private static void assertWithinTolerance(Tube tube, float[] path) {
        for (int piece = 0; piece < TubePath.pieces(tube); piece++) {
            for (int step = 0; step <= 200; step++) {
                double nearest = toPath(TubePath.at(tube, piece, step / 200.0), path, tube.closed());
                assertTrue(nearest <= TOLERANCE * 1.1, "piece " + piece + " at " + step + "/200 strays " + nearest);
            }
        }
    }

    /** Whether an open polyline's line from a sample crosses none of its lines after the one it meets. */
    private static boolean crossesNoLaterLine(float[] path, int line) {
        for (int other = line + 2; other + 1 < path.length / 2; other++) {
            if (cross(path, line, other)) {
                return false;
            }
        }
        return true;
    }

    // Whether two lines of a polyline, each from a sample to the next, cross each other.
    private static boolean cross(float[] path, int a, int b) {
        double d1 = side(path, b, 2 * a);
        double d2 = side(path, b, 2 * a + 2);
        double d3 = side(path, a, 2 * b);
        double d4 = side(path, a, 2 * b + 2);
        return d1 * d2 < 0 && d3 * d4 < 0;
    }

    // Which side of a polyline's line from a sample a point of it lies, by the sign of their cross product.
    private static double side(float[] path, int line, int point) {
        double ax = path[2 * line];
        double ay = path[2 * line + 1];
        return (path[2 * line + 2] - ax) * (path[point + 1] - ay) - (path[2 * line + 3] - ay) * (path[point] - ax);
    }

    /** How far a point lies from the nearest line of a polyline. */
    private static double toPath(double[] on, float[] path, boolean closed) {
        double nearest = Double.MAX_VALUE;
        int lines = closed ? path.length / 2 : path.length / 2 - 1;
        for (int line = 0; line < lines; line++) {
            int next = (line + 1) % (path.length / 2);
            nearest = Math.min(nearest, toSegment(on, path[2 * line], path[2 * line + 1], path[2 * next],
                path[2 * next + 1]));
        }
        return nearest;
    }

    private static double toSegment(double[] p, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1, ((p[0] - ax) * dx + (p[1] - ay) * dy)
            / lengthSquared));
        return Math.hypot(p[0] - (ax + t * dx), p[1] - (ay + t * dy));
    }
}
