package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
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
