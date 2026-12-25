package dev.neonart.light.rules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import javax.annotation.Nullable;

/**
 * A sign's detail: 8, 4, 2 or 1 lights, each fitted to one of as many stretches of its tubes and kept by a key of its
 * own, turned by the whole street's ({@link StreetDetail}). A sign turns in one step, at least 30 ticks after the last,
 * past the second in which a light moving twice stands in for nothing, fading from the one level's lights to the
 * other's over a second or so, as a light that moves under a kept key would flash. Until it is done it casts both
 * levels' lights. Out of sight, none of its lights in the camera's view in the last frame, it turns only to fewer, so
 * the camera turning to a street brings no more lights into view than fit.
 *
 * <p>The light group is a stand-in here, so the rule reaches no Luminel class.
 */
public final class SignDetail<L> {
    /** The most lights a sign casts, and the stretches its tubes are first cut into. */
    public static final int MOST = 8;
    // Ticks between two changes.
    private static final int SETTLE = 30;
    // Ticks a change takes to fade over: done, and the lights before gone from the frames, by the next change.
    private static final int FADE = SETTLE - 6;

    /** A sign's light group as the detail sees it: whether it saw each light, by its key, and sets them. */
    public interface Group<L> {
        /** Whether the light kept by a key was in sight in the last frame drawn, as the cap ranks it. */
        boolean inSight(int key);

        /** Sets the sign's lights, each kept by its key; any key left out lets its light go. */
        void set(Map<Integer, L> lights);
    }

    /** Fits a light to one of so many stretches of the sign's tubes, counted in tube order; none for an empty one. */
    public interface Tubes<L> {
        /** The light of a stretch, from 0, of so many; one across a bend cuts the corner. */
        @Nullable L fitted(int stretches, int stretch);

        /** A light standing for so much of what it does, from 0 to 1, as it fades in or out beside another level's. */
        default L part(L light, float part) {
            return light;
        }
    }

    /** A level it casts, by its stretches' keys, in tube order, and its part of the sign's light, from 0 to 1. */
    public record Level(int[] keys, float part) {
    }

    private final Group<L> group;
    private final Tubes<L> tubes;
    // Each stretch's key, in tube order.
    private int[] keys;
    private int nextKey;
    // The keys of the stretches it was cut into before, still fading out, none once they are gone, and for how long.
    private int[] fading = {};
    private int faded;
    // Whether the last look found a light in sight.
    private boolean seen = true;
    private long changedAt;

    /** A sign's detail made at a client tick, cut into so many stretches: it changes nothing for 30 ticks. */
    public SignDetail(Group<L> group, Tubes<L> tubes, int stretches, long now) {
        if (Integer.bitCount(stretches) != 1 || stretches > MOST) {
            throw new IllegalArgumentException("a sign's lights are 8, 4, 2 or 1, not " + stretches);
        }
        this.group = group;
        this.tubes = tubes;
        keys = IntStream.range(0, stretches).toArray();
        nextKey = stretches;
        changedAt = now;
    }

    /**
     * Each client tick: a light per stretch, kept by its key, in stretch order; while it fades from other stretches,
     * theirs after them, each level its part of the light.
     */
    public void tick() {
        faded = Math.min(FADE, faded + 1);
        fading = faded == FADE ? new int[0] : fading;
        Map<Integer, L> lights = new LinkedHashMap<>();
        levels().forEach(level -> put(lights, level.keys(), level.part()));
        group.set(lights);
    }

    /**
     * The levels it casts: the one it is cut into, and while it fades the one before, their parts of the light adding
     * up to one.
     */
    public List<Level> levels() {
        float in = (float) faded / FADE;
        return fading.length == 0 ? List.of(new Level(keys, 1))
            : List.of(new Level(keys, in), new Level(fading, 1 - in));
    }

    // The lights of a level's stretches, each kept by its key, for its part of the light.
    private void put(Map<Integer, L> lights, int[] level, float part) {
        for (int stretch = 0; stretch < level.length; stretch++) {
            L light = tubes.fitted(level.length, stretch);
            if (light != null) {
                lights.put(level[stretch], part == 1 ? light : tubes.part(light, part));
            }
        }
    }

    /** How many lights the sign is cut into now: 8, 4, 2 or 1. */
    public int stretches() {
        return keys.length;
    }

    /** Looks whether any light it is cut into was in sight in the last frame. */
    boolean look() {
        seen = IntStream.range(0, keys.length)
            .anyMatch(stretch -> tubes.fitted(keys.length, stretch) != null && group.inSight(keys[stretch]));
        return seen;
    }

    /**
     * Turns to so many stretches, 8, 4, 2 or 1, now in client ticks, all under new keys, so no light moves while it
     * shows; not within 30 ticks of the last change, nor to more out of sight.
     */
    void turnTo(int stretches, long now) {
        if (stretches == keys.length || !seen && stretches > keys.length || now - changedAt < SETTLE) {
            return;
        }
        fading = keys;
        faded = 0;
        keys = IntStream.range(nextKey, nextKey + stretches).toArray();
        nextKey += stretches;
        changedAt = now;
    }

    /** The keys of the stretches, in tube order, for the tests. */
    int[] keys() {
        return keys.clone();
    }
}
