package dev.neonart.light.rules;

import java.util.List;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;

/**
 * The detail of all the signs casting, set together so their lights in sight fit the cap on lights a frame (Luminel's
 * 256): worked out beforehand for the whole street, as signs each trying for more lights on their own keep pushing each
 * other's past the cap, and their walls flicker. Checked every 10 client ticks.
 *
 * <p>One limit holds for every sign: how large the change that merging its lights makes to a wall ({@link
 * DetailLevels#change}) may be for each block the sign is off. It is the least at which the lights fit, so none merges
 * while there is room for all, and the first to are those whose merging shows least: small, far, of one color. A sign
 * turned to fewer lights turns back once a quarter nearer. The limit rises at once, and falls once a lower one would
 * have done for 5 seconds, so a glance away changes nothing.
 *
 * <p>Past the largest limit, and where other mods' lights take some of the cap, Luminel leaves out the weakest lights,
 * far or dim signs', and keeps to its choice. Merging more for those would cost the near signs theirs.
 */
public final class StreetDetail {
    // The largest change a sign may make for each block it is off: a twentieth of the view's height at a field of view
    // of 70 degrees.
    private static final double LARGEST = 0.07;
    // The part of the cap left free for signs fading from one detail to another, which cast both for a second or so.
    private static final int SPARE = 16;
    // How much larger a sign's change shows before it turns back.
    private static final double BACK = 1.25;
    // How long a lower limit has to do before the limit falls, in ticks.
    private static final int EASE = 100;

    private double limit;
    // The last check at which no lower limit would do.
    private long tightAt;

    /** A sign as the street sees it: its detail, its design's levels, and how many blocks it is off the camera. */
    public record Sign(SignDetail<?> detail, DetailLevels levels, double blocks) {
        // The limits at which the sign turns to fewer lights, or stays at them.
        private DoubleStream limits() {
            return IntStream.of(1, 2, 4).mapToDouble(fewer -> levels.change(fewer) / blocks)
                .flatMap(change -> DoubleStream.of(change, change / BACK)).filter(change -> change < LARGEST);
        }
    }

    /** Checks the street under a cap, now in client ticks, and turns each sign to as many lights as fit it. */
    public void check(List<Sign> signs, int cap, long now) {
        List<Sign> seen = signs.stream().filter(sign -> sign.detail().look()).toList();
        int most = cap - cap / SPARE;
        double needed = least(seen, most, true);
        double lower = least(seen, most, false);
        tightAt = limit > lower ? tightAt : now;
        if (needed > limit) {
            limit = needed;
        } else if (now - tightAt >= EASE) {
            limit = lower;
        }
        signs.forEach(sign -> sign.detail().turnTo(fewest(sign.levels(), sign.blocks(), limit,
            sign.detail().stretches()), now));
    }

    /** The fewest lights a new sign of these levels may cast, 8, 4, 2 or 1, so many blocks off. */
    public int fewest(DetailLevels levels, double blocks) {
        return fewest(levels, blocks, limit, SignDetail.MOST);
    }

    // The fewest lights a sign may cast under a limit, casting so many now.
    private static int fewest(DetailLevels levels, double blocks, double limit, int now) {
        for (int fewer = 1; fewer < SignDetail.MOST; fewer *= 2) {
            if (levels.change(fewer) <= limit * blocks * (now <= fewer ? BACK : 1)) {
                return fewer;
            }
        }
        return SignDetail.MOST;
    }

    // The least limit at which the signs' lights are no more than so many, each sign turned from the detail it casts at
    // or from its finest; the largest where they are more even there.
    private static double least(List<Sign> signs, int most, boolean asCast) {
        double[] limits = DoubleStream.concat(DoubleStream.of(0, LARGEST),
            signs.stream().flatMapToDouble(Sign::limits)).sorted().distinct().toArray();
        int from = 0;
        int to = limits.length - 1;
        while (from < to) {
            int middle = (from + to) / 2;
            double tried = limits[middle];
            int lights = signs.stream().mapToInt(sign -> sign.levels().lights(fewest(sign.levels(), sign.blocks(),
                tried, asCast ? sign.detail().stretches() : SignDetail.MOST))).sum();
            if (lights <= most) {
                to = middle;
            } else {
                from = middle + 1;
            }
        }
        return limits[to];
    }
}
