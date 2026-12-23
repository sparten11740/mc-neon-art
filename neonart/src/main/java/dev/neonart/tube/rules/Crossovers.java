package dev.neonart.tube.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.tube.rules.Crossings.Crossing;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * How each tube bends where it crosses another ({@link Crossings}), as a bender bends it: the tube behind dips back
 * toward the wall far enough that its glass clears the front one's, flat under it and easing in and out over
 * {@link #RAMP}, and where the wall or board leaves too little room behind, the tube in front rises by the rest. Where
 * more than two pass through one place, as the strokes of an asterisk do, they stack: the earliest deepest, each clear
 * of the one in front of it. A bend lies where the crossing does, and along the tube as near as the tube's path as
 * drawn comes to how far along it was found, so a tube crossing itself bends each of its passes. With no board behind
 * them the tubes may be seen from behind too, so there each clears the other from both sides, and on an acrylic panel
 * none dips into the panel.
 */
final class Crossovers {
    /** How far a bend eases in and out each side of its flat stretch, along its tube, in pixels. */
    static final float RAMP = 2.5F;
    /**
     * The farthest off the wall the front of a stack of tubes crossing at one place may stand, in pixels: short of a
     * free sign's block face, from the middle of its blocks. A stack stands as far out as keeps each tube's glass clear
     * of the next one's, past the sign's own depth where it must, as a bender's would; only one deeper still, as an
     * old design's tube passing one place again and again, is squeezed to fit.
     */
    static final float MOST_OUT = 7F;
    // How far a tube's glass clears the other's beyond touching, in pixels.
    private static final float CLEAR = 0.05F;
    // How near the wall or board's glow a tube's axis may come, in pixels, so its near half's rims never sink into it.
    private static final float ABOVE_GLOW = 0.1F;
    // The shallowest a bend's flat stretch is reckoned for: shallower crossings clash and are not drawn wider.
    private static final double SHALLOWEST = Math.toRadians(20);
    // How near a path a crossing's place must lie, in pixels, for a stretch of it to be the one that crosses there.
    private static final float ON_PATH = 0.75F;
    // How far apart along a path two samples must lie, in pixels, so no line has no length.
    private static final float APART = 0.02F;
    // How near each other crossings lie, in pixels, to be one place, its tubes stacked; and how near along a tube two
    // of them were found to be one pass of it through there.
    private static final float SAME_PLACE = 1;
    private static final float SAME_PASS = 2;

    private Crossovers() {
    }

    /**
     * One bend of a tube: where the crossing lies, x and y in pixels, how far along the tube it was found, how far its
     * flat stretch reaches each side, and how far it moves the tube's axis, back toward the wall where negative.
     */
    record Bend(float x, float y, float along, float half, float depth) {
    }

    /** A tube passing through a place where tubes cross: the tube, and how far along it the crossing was found. */
    private record Pass(int tube, float along) {
    }

    /**
     * Each tube's bends at some of a design's crossings, in the design's order, for a design whose tubes' axes stand
     * {@link TubeMesh#AXIS} off the wall and whose glow lies so far off it.
     */
    static List<List<Bend>> of(Design design, List<Crossing> crossings, float glowAt) {
        List<List<Bend>> bends = new ArrayList<>();
        for (int i = 0; i < design.tubes().size(); i++) {
            bends.add(new ArrayList<>());
        }
        boolean[] placed = new boolean[crossings.size()];
        for (int i = 0; i < crossings.size(); i++) {
            if (!placed[i]) {
                stacked(design, together(crossings, i, placed), glowAt, bends);
            }
        }
        return bends;
    }

    // The crossings not yet placed lying within SAME_PLACE of one, that one first, each marked placed.
    private static List<Crossing> together(List<Crossing> crossings, int first, boolean[] placed) {
        Crossing at = crossings.get(first);
        List<Crossing> here = new ArrayList<>();
        for (int i = first; i < crossings.size(); i++) {
            Crossing other = crossings.get(i);
            if (!placed[i] && Math.hypot(other.x() - at.x(), other.y() - at.y()) <= SAME_PLACE) {
                placed[i] = true;
                here.add(other);
            }
        }
        return here;
    }

    // The tubes passing through one place where tubes cross, stacked: in the design's order, a tube crossing itself
    // its earlier pass first, the first deepest, each back from the next so their glass clears (apart), and the last
    // where it was; where what stands behind leaves too little room behind the first (room), the whole stack rises by
    // the rest, out to MOST_OUT, and is squeezed evenly to fit only past that. Each tube moved
    // gets a bend there, flat as far as the widest crossing needs.
    private static void stacked(Design design, List<Crossing> here, float glowAt, List<List<Bend>> bends) {
        List<Pass> passes = new ArrayList<>();
        float half = 0;
        for (Crossing crossing : here) {
            passing(passes, new Pass(crossing.under(), crossing.underAlong()));
            passing(passes, new Pass(crossing.over(), crossing.overAlong()));
            float radii = radius(design, crossing.under()) + radius(design, crossing.over());
            half = Math.max(half, (float) (radii / Math.sin(Math.max(crossing.angle(), SHALLOWEST))));
        }
        passes.sort(Comparator.comparingInt(Pass::tube).thenComparingDouble(Pass::along));
        float[] levels = new float[passes.size()];
        for (int k = passes.size() - 2; k >= 0; k--) {
            levels[k] = levels[k + 1] - apart(design, passes.get(k), passes.get(k + 1));
        }
        float span = -levels[0];
        float room = room(design, passes.get(0).tube(), glowAt);
        float front = MOST_OUT - TubeMesh.AXIS - radius(design, passes.get(passes.size() - 1).tube());
        float squeeze = span > room + front ? (room + front) / span : 1;
        float rise = Math.max(0, span * squeeze - room);
        Crossing at = here.get(0);
        for (int k = 0; k < passes.size(); k++) {
            Pass pass = passes.get(k);
            float depth = levels[k] * squeeze + rise;
            if (depth != 0) {
                bends.get(pass.tube()).add(new Bend(at.x(), at.y(), pass.along(), half, depth));
            }
        }
    }

    // How far a tube's axis stands back from that of the one in front of it, in pixels: by its own radius and a little,
    // so its near half clears that one; with no board, by the larger radius, so that one's far half clears it too.
    private static float apart(Design design, Pass behind, Pass before) {
        float own = radius(design, behind.tube());
        return CLEAR + (design.backing() == Backing.BOARD ? own : Math.max(own, radius(design, before.tube())));
    }

    // How far back the deepest tube's axis may dip, in pixels: short of the glow behind it, or on an acrylic panel,
    // seen from behind, only until its glass meets the panel's face.
    private static float room(Design design, int deepest, float glowAt) {
        if (design.backing() == Backing.ACRYLIC) {
            return Math.max(0, TubeMesh.AXIS - TubeMesh.BOARD - radius(design, deepest));
        }
        return TubeMesh.AXIS - glowAt - ABOVE_GLOW;
    }

    // A pass put among the passes through a place, unless the same tube already passes there as near along it.
    private static void passing(List<Pass> passes, Pass pass) {
        boolean known = passes.stream()
            .anyMatch(other -> other.tube() == pass.tube() && Math.abs(other.along() - pass.along()) <= SAME_PASS);
        if (!known) {
            passes.add(pass);
        }
    }

    // A tube's glass radius, in pixels.
    private static float radius(Design design, int tube) {
        return design.tubes().get(tube).thickness().pixels() / 2;
    }

    /**
     * A path with samples put in where its bends ease in and out and at their middles, so a straight line can bend:
     * the same line, and as long; none put in within {@link #APART} of a sample.
     */
    static float[] withBends(float[] path, boolean closed, List<Bend> bends) {
        if (bends.isEmpty()) {
            return path;
        }
        float[] along = TubePath.along(path, closed);
        float length = along[along.length - 1];
        List<Float> wanted = new ArrayList<>();
        for (Bend bend : bends) {
            float middle = alongOf(path, along, closed, bend);
            for (float off : new float[] {0, bend.half(), bend.half() + RAMP / 3, bend.half() + 2 * RAMP / 3,
                bend.half() + RAMP}) {
                wanted.add(wrapped(middle - off, length, closed));
                wanted.add(wrapped(middle + off, length, closed));
            }
        }
        wanted.sort(Float::compare);
        return inserted(path, along, closed, wanted);
    }

    /** How far each of a path's samples moves its tube's axis off the wall, in pixels, by the tube's bends. */
    static float[] depths(float[] path, boolean closed, List<Bend> bends) {
        int samples = path.length / 2;
        float[] depths = new float[samples];
        if (bends.isEmpty()) {
            return depths;
        }
        float[] along = TubePath.along(path, closed);
        float length = along[along.length - 1];
        float[] middles = new float[bends.size()];
        for (int b = 0; b < bends.size(); b++) {
            middles[b] = alongOf(path, along, closed, bends.get(b));
        }
        for (int i = 0; i < samples; i++) {
            depths[i] = depthAt(along[i], length, closed, bends, middles);
        }
        return depths;
    }

    // The axis moved at a place along a tube by its bends, their eased depths added, held within the room there is.
    private static float depthAt(float at, float length, boolean closed, List<Bend> bends, float[] middles) {
        float depth = 0;
        float deepest = 0;
        for (int b = 0; b < bends.size(); b++) {
            Bend bend = bends.get(b);
            float apart = Math.abs(at - middles[b]);
            apart = closed ? Math.min(apart, length - apart) : apart;
            depth += bend.depth() * eased(apart, bend.half());
            deepest = Math.min(deepest, bend.depth());
        }
        return Math.max(deepest, depth);
    }

    // How much of a bend's depth lies so far along from its middle: whole on its flat stretch, easing out over RAMP.
    private static float eased(float apart, float half) {
        if (apart <= half) {
            return 1;
        }
        if (apart >= half + RAMP) {
            return 0;
        }
        return (float) (0.5 * (1 + Math.cos(Math.PI * (apart - half) / RAMP)));
    }

    // How far along a path a bend lies: at the place on it nearest the crossing, of the stretches that pass within
    // ON_PATH of it, the one lying nearest to how far along the tube the crossing was found.
    private static float alongOf(float[] path, float[] along, boolean closed, Bend bend) {
        int samples = path.length / 2;
        int pieces = closed ? samples : samples - 1;
        float best = bend.along();
        float bestMiss = Float.MAX_VALUE;
        for (int i = 0; i < pieces; i++) {
            int j = (i + 1) % samples;
            float[] near = nearest(path[2 * i], path[2 * i + 1], path[2 * j], path[2 * j + 1], bend.x(), bend.y());
            float at = along[i] + near[1] * (along[i + 1] - along[i]);
            float miss = Math.abs(at - bend.along());
            if (near[0] <= ON_PATH && miss < bestMiss) {
                best = at;
                bestMiss = miss;
            }
        }
        return best;
    }

    // How far a place lies from a line, and how far along the line the place on it nearest lies, as a share.
    private static float[] nearest(float ax, float ay, float bx, float by, float x, float y) {
        float dx = bx - ax;
        float dy = by - ay;
        float length = dx * dx + dy * dy;
        float t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
        return new float[] {(float) Math.hypot(x - ax - t * dx, y - ay - t * dy), t};
    }

    // A place along a path, round to its start on a closed one, held within its ends on an open one.
    private static float wrapped(float at, float length, boolean closed) {
        if (closed) {
            return ((at % length) + length) % length;
        }
        return Math.max(0, Math.min(length, at));
    }

    // A path with samples put in at places along it, in order, those within APART of a sample or each other left out.
    private static float[] inserted(float[] path, float[] along, boolean closed, List<Float> wanted) {
        int samples = path.length / 2;
        int pieces = closed ? samples : samples - 1;
        List<Float> out = new ArrayList<>();
        int next = 0;
        for (int i = 0; i < pieces; i++) {
            out.add(path[2 * i]);
            out.add(path[2 * i + 1]);
            next = between(path, along, i, wanted, next, out);
        }
        if (!closed) {
            out.add(path[path.length - 2]);
            out.add(path[path.length - 1]);
        }
        float[] flat = new float[out.size()];
        for (int k = 0; k < flat.length; k++) {
            flat[k] = out.get(k);
        }
        return flat;
    }

    // Puts in the places wanted that lie along a path's line from its sample i on, from the next wanted, and gives the
    // first wanted beyond the line.
    private static int between(float[] path, float[] along, int i, List<Float> wanted, int next, List<Float> out) {
        int j = (i + 1) % (path.length / 2);
        float last = along[i];
        int k = next;
        while (k < wanted.size() && wanted.get(k) <= along[i + 1] + APART) {
            float at = wanted.get(k++);
            if (at > last + APART && at < along[i + 1] - APART) {
                float t = (at - along[i]) / (along[i + 1] - along[i]);
                out.add(path[2 * i] + t * (path[2 * j] - path[2 * i]));
                out.add(path[2 * i + 1] + t * (path[2 * j + 1] - path[2 * i + 1]));
                last = at;
            }
        }
        return k;
    }
}
