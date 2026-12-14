package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Where a design's tubes meet, as glass would have to: where one crosses another, or itself, which a bender makes by
 * bending one back behind the other, the earlier tube behind the later, a tube's earlier pass behind its later; and
 * where two would fill the same space, which no bending makes: glass pressed into glass along more than a crossing at
 * {@link #SHALLOWEST} would take, as two tubes running along each other or a tube folded back on itself. A tube's end
 * resting on another, as a letter's stem on its bar, two ends meeting, two loops touching and a sharp corner are
 * neither. Followed along each tube's path ({@link TubePath}) to a fraction of a pixel.
 */
public record Crossings(List<Crossing> crossings, List<Clash> clashes) {
    /** The shallowest two tubes may cross at, in radians: any shallower and they run along each other too far. */
    public static final double SHALLOWEST = Math.toRadians(30);
    // How finely a path's curves are followed, and how far apart its places are tried, in pixels.
    private static final double TRACED = 0.1;
    private static final double STEP = 0.25;
    // How near an open tube's end, in pixels, a crossing is the end resting on the other tube rather than passing.
    private static final double JOINT = 1;
    // How far glass may press into glass, in pixels, without counting: glass resting on glass touches.
    private static final double TOUCH = 0.05;
    // How far along a tube from a place, as a share of its thickness, its own glass is that place's neighbor.
    private static final double OWN = 2;
    // The grid the pieces are kept in, so each place is tried against those near it alone: as wide as two of the
    // boldest tubes reach, in pixels.
    private static final double CELL = 2;

    public Crossings {
        crossings = List.copyOf(crossings);
        clashes = List.copyOf(clashes);
    }

    /**
     * Where one tube passes over another, or over itself: the tube behind and how far along it, in pixels, the tube in
     * front and how far along it, the place, in pixels, and the angle they cross at, in radians, up to a right angle.
     */
    public record Crossing(int under, float underAlong, int over, float overAlong, float x, float y, float angle) {
    }

    /**
     * Where a tube presses into another, or into itself, along more than a crossing would: the tube, the other, and the
     * middle of the stretch, in pixels.
     */
    public record Clash(int tube, int other, float x, float y) {
    }

    /** Where a design's tubes cross and where they clash. */
    public static Crossings of(Design design) {
        return of(design, true);
    }

    /**
     * Where a design's tubes cross, their clashes not looked for and none listed: all a drawing of them needs. Clashes
     * cost the most to find, many times what crossings do where tubes run along each other a pixel apart.
     */
    public static Crossings withoutClashes(Design design) {
        return of(design, false);
    }

    // Where a design's tubes cross, and where they clash if asked.
    private static Crossings of(Design design, boolean clashing) {
        List<Traced> traced = traced(design);
        Grid grid = new Grid(design, traced);
        List<Crossing> crossings = new ArrayList<>();
        List<Clash> clashes = new ArrayList<>();
        for (Traced tube : traced) {
            crossed(tube, traced, grid, crossings);
            if (clashing) {
                clashed(tube, traced, grid, clashes);
            }
        }
        return new Crossings(crossings, clashes);
    }

    /**
     * How many of the tubes a test passes, a design's tube itself among them, that tube presses into further than a
     * crossing would: found along that tube alone, so it costs as much as the tube is long, as an edit to one asks.
     */
    public static int clashing(Design design, int tube, IntPredicate against) {
        return clashing(design, one -> one == tube, against);
    }

    /**
     * How many clashes the tubes one test passes have with those another passes, each found along a tube of the first
     * alone: the design traced once for all of them, as a change to many tubes asks, a frame laid among them.
     */
    public static int clashing(Design design, IntPredicate tubes, IntPredicate against) {
        List<Traced> traced = traced(design);
        Grid grid = new Grid(design, traced);
        List<Clash> clashes = new ArrayList<>();
        traced.stream().filter(each -> tubes.test(each.index())).forEach(each -> clashed(each, traced, grid, clashes));
        return (int) clashes.stream().filter(clash -> against.test(clash.other())).count();
    }

    // Each of a design's tubes followed along its path.
    private static List<Traced> traced(Design design) {
        List<Traced> traced = new ArrayList<>();
        for (int i = 0; i < design.tubes().size(); i++) {
            traced.add(Traced.of(design.tubes().get(i), i));
        }
        return traced;
    }

    /** How many of the clashes are of a tube, pressing into another or pressed into by one. */
    public int clashesOf(int tube) {
        return (int) clashes.stream().filter(clash -> clash.tube() == tube || clash.other() == tube).count();
    }

    /** The crossings a tube passes behind, in order along it. */
    public List<Crossing> under(int tube) {
        return crossings.stream().filter(crossing -> crossing.under() == tube)
            .sorted((a, b) -> Float.compare(a.underAlong(), b.underAlong())).toList();
    }

    /** The crossings a tube passes in front of, in order along it. */
    public List<Crossing> over(int tube) {
        return crossings.stream().filter(crossing -> crossing.over() == tube)
            .sorted((a, b) -> Float.compare(a.overAlong(), b.overAlong())).toList();
    }

    // Each crossing a tube's pieces make with a later tube's, or with its own later pieces, but those beside them.
    private static void crossed(Traced tube, List<Traced> traced, Grid grid, List<Crossing> out) {
        for (int i = 0; i < tube.pieces(); i++) {
            int piece = i;
            grid.near(tube.box(i)).stream().filter(near -> later(tube, piece, traced.get(near[0]), near[1]))
                .map(near -> crossing(tube, piece, traced.get(near[0]), near[1])).flatMap(Optional::stream)
                .forEach(out::add);
        }
    }

    // Whether a piece of another tube, or of the same, comes after a piece, and not beside it round the tube.
    private static boolean later(Traced tube, int i, Traced other, int j) {
        if (other.index() != tube.index()) {
            return other.index() > tube.index();
        }
        return j > i + 1 && !(tube.closed() && i == 0 && j == tube.pieces() - 1);
    }

    // Where two pieces cross, the earlier tube's piece behind, unless the crossing lies within reach of an open end.
    private static Optional<Crossing> crossing(Traced under, int i, Traced over, int j) {
        double[] a = under.piece(i);
        double[] b = over.piece(j);
        double rx = a[2] - a[0];
        double ry = a[3] - a[1];
        double sx = b[2] - b[0];
        double sy = b[3] - b[1];
        double cross = rx * sy - ry * sx;
        if (Math.abs(cross) < 1e-9) {
            return Optional.empty();
        }
        double t = ((b[0] - a[0]) * sy - (b[1] - a[1]) * sx) / cross;
        double u = ((b[0] - a[0]) * ry - (b[1] - a[1]) * rx) / cross;
        if (t <= 1e-6 || t >= 1 - 1e-6 || u <= 1e-6 || u >= 1 - 1e-6) {
            return Optional.empty();
        }
        float underAlong = (float) (under.along(i) + t * Math.hypot(rx, ry));
        float overAlong = (float) (over.along(j) + u * Math.hypot(sx, sy));
        if (under.nearEnd(underAlong) || over.nearEnd(overAlong)) {
            return Optional.empty();
        }
        double angle = Math.asin(Math.min(1, Math.abs(cross) / (Math.hypot(rx, ry) * Math.hypot(sx, sy))));
        return Optional.of(new Crossing(under.index(), underAlong, over.index(), overAlong,
            (float) (a[0] + t * rx), (float) (a[1] + t * ry), (float) angle));
    }

    // Each stretch of a tube pressed into another, or into itself away from its own neighbors, longer than a crossing
    // at the shallowest would press: tried at places a step apart along it.
    private static void clashed(Traced tube, List<Traced> traced, Grid grid, List<Clash> out) {
        double[] places = tube.places();
        int count = places.length / 3;
        long[] pressed = new long[count];
        for (int k = 0; k < count; k++) {
            pressed[k] = pressedBy(tube, places[3 * k], places[3 * k + 1], places[3 * k + 2], traced, grid);
        }
        for (Traced other : traced) {
            double most = 2 * (tube.radius() + other.radius()) / Math.sin(SHALLOWEST) + STEP;
            runs(pressed, 1L << other.index(), places, tube.closed(), tube.length()).stream()
                .filter(run -> run[0] > most)
                .map(run -> new Clash(tube.index(), other.index(), (float) run[1], (float) run[2])).forEach(out::add);
        }
    }

    // The tubes a place on a tube presses into, as bits by their place among the design's tubes: those whose glass its
    // own would fill, its own tube's only where that lies further along it than its neighbors.
    private static long pressedBy(Traced tube, double x, double y, double along, List<Traced> traced, Grid grid) {
        long pressed = 0;
        for (int[] near : grid.near(new double[] {x, y, x, y})) {
            Traced other = traced.get(near[0]);
            pressed |= presses(tube, x, y, along, other, near[1]) ? 1L << other.index() : 0;
        }
        return pressed;
    }

    // Whether a place on a tube presses into a piece of another, or of its own away from the place's neighbors.
    private static boolean presses(Traced tube, double x, double y, double along, Traced other, int piece) {
        double[] nearest = nearest(other.piece(piece), x, y);
        if (nearest[0] >= tube.radius() + other.radius() - TOUCH) {
            return false;
        }
        if (other.index() != tube.index()) {
            return true;
        }
        double apart = Math.abs(along - (other.along(piece) + nearest[1]));
        double around = tube.closed() ? Math.min(apart, tube.length() - apart) : apart;
        return around > OWN * 2 * tube.radius();
    }

    // How far a place lies from a piece, x0, y0, x1, y1, and how far along the piece the place on it nearest lies.
    private static double[] nearest(double[] piece, double x, double y) {
        double dx = piece[2] - piece[0];
        double dy = piece[3] - piece[1];
        double length = dx * dx + dy * dy;
        double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - piece[0]) * dx + (y - piece[1]) * dy) / length));
        return new double[] {Math.hypot(x - piece[0] - t * dx, y - piece[1] - t * dy), t * Math.sqrt(length)};
    }

    // Each run of places a bit is set in, round to the start of a closed tube's: how long, and its middle place.
    private static List<double[]> runs(long[] pressed, long bit, double[] places, boolean closed, double length) {
        int count = pressed.length;
        int start = 0;
        if (closed) {
            while (start < count && (pressed[start] & bit) != 0) {
                start++;
            }
            if (start == count) {
                return count == 0 ? List.of() : List.of(new double[] {length, places[0], places[1]});
            }
        }
        List<double[]> runs = new ArrayList<>();
        int from = -1;
        for (int n = 0; n <= count; n++) {
            int k = (start + n) % Math.max(1, count);
            boolean set = n < count && (pressed[k] & bit) != 0;
            if (set && from < 0) {
                from = k;
            } else if (!set && from >= 0) {
                int to = Math.floorMod(k - 1, count);
                double span = places[3 * to + 2] - places[3 * from + 2];
                int middle = (from + Math.floorMod(to - from, count) / 2) % count;
                runs.add(new double[] {span < 0 ? span + length : span, places[3 * middle], places[3 * middle + 1]});
                from = -1;
            }
        }
        return runs;
    }

    /** A tube followed along its path: its pieces, how far along each starts, and its places a step apart. */
    private record Traced(int index, float[] path, float[] alongs, boolean closed, double radius, double length) {
        static Traced of(Tube tube, int index) {
            float[] path = TubePath.sample(tube, TRACED);
            float[] alongs = TubePath.along(path, tube.closed());
            return new Traced(index, path, alongs, tube.closed(), tube.thickness().pixels() / 2,
                alongs[alongs.length - 1]);
        }

        int pieces() {
            int samples = path.length / 2;
            return closed ? samples : samples - 1;
        }

        double[] piece(int i) {
            int j = (i + 1) % (path.length / 2);
            return new double[] {path[2 * i], path[2 * i + 1], path[2 * j], path[2 * j + 1]};
        }

        double along(int i) {
            return alongs[i];
        }

        double[] box(int i) {
            double[] p = piece(i);
            return new double[] {Math.min(p[0], p[2]), Math.min(p[1], p[3]), Math.max(p[0], p[2]),
                Math.max(p[1], p[3])};
        }

        boolean nearEnd(double along) {
            return !closed && (along < JOINT || along > length - JOINT);
        }

        // The places a step apart along the path, each x, y and how far along it lies.
        double[] places() {
            List<double[]> out = new ArrayList<>();
            for (int i = 0; i < pieces(); i++) {
                double[] p = piece(i);
                double span = alongs[i + 1] - alongs[i];
                int steps = Math.max(1, (int) Math.ceil(span / STEP));
                for (int s = 0; s < steps; s++) {
                    double t = (double) s / steps;
                    out.add(new double[] {p[0] + t * (p[2] - p[0]), p[1] + t * (p[3] - p[1]), alongs[i] + t * span});
                }
            }
            if (!closed) {
                int last = path.length / 2 - 1;
                out.add(new double[] {path[2 * last], path[2 * last + 1], length});
            }
            double[] flat = new double[out.size() * 3];
            for (int k = 0; k < out.size(); k++) {
                System.arraycopy(out.get(k), 0, flat, 3 * k, 3);
            }
            return flat;
        }
    }

    /** The design's pieces kept by the cells of a grid they reach into, each as its tube and its place along it. */
    private static final class Grid {
        private final int across;
        private final int up;
        private final List<List<int[]>> cells;

        Grid(Design design, List<Traced> traced) {
            across = (int) Math.ceil(design.pixelsAcross() / CELL) + 2;
            up = (int) Math.ceil(design.pixelsUp() / CELL) + 2;
            cells = new ArrayList<>(across * up);
            for (int c = 0; c < across * up; c++) {
                cells.add(new ArrayList<>());
            }
            for (Traced tube : traced) {
                kept(tube);
            }
        }

        // A tube's pieces kept in each cell they reach into.
        private void kept(Traced tube) {
            for (int i = 0; i < tube.pieces(); i++) {
                int[] piece = {tube.index(), i};
                cellsOf(tube.box(i), 0).forEach(c -> cells.get(c).add(piece));
            }
        }

        // The pieces in the cells round a box, each once.
        List<int[]> near(double[] box) {
            Set<Long> seen = new HashSet<>();
            return cellsOf(box, 1).stream().flatMap(c -> cells.get(c).stream())
                .filter(piece -> seen.add((long) piece[0] << 32 | piece[1])).toList();
        }

        // The cells a box reaches into, and so many more round it.
        private List<Integer> cellsOf(double[] box, int round) {
            int x0 = Math.max(0, Math.min(across - 1, (int) Math.floor(box[0] / CELL) + 1 - round));
            int y0 = Math.max(0, Math.min(up - 1, (int) Math.floor(box[1] / CELL) + 1 - round));
            int x1 = Math.max(0, Math.min(across - 1, (int) Math.floor(box[2] / CELL) + 1 + round));
            int y1 = Math.max(0, Math.min(up - 1, (int) Math.floor(box[3] / CELL) + 1 + round));
            List<Integer> out = new ArrayList<>();
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    out.add(y * across + x);
                }
            }
            return out;
        }
    }
}
