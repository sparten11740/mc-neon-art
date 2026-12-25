package dev.neonart.light.rules;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * A sign's detail under the cap on lights a frame (Luminel's 256, block and entity lights included): 8, 4, 2 or 1
 * lights, each fitted to one of as many stretches of its tubes and kept by a key of its own. It follows the cap rather
 * than distance: checked every 10 client ticks, nearest sign first, two checks in a row with a light in sight past the
 * cap merge it in one jump to as many lights as were drawn (each merged light keeping the key of its part shown most,
 * and with it that part's place, so the light shown stays and the rest fade out); a quiet hold, 40 to 70 ticks set
 * apart for signs side by side, probes it back up by halves, and a probe that loses merges back and doubles the hold,
 * up to 640. Changes come at least 30 ticks apart, past the second in which a light moving twice stands in for nothing.
 * A merged light looks as its first part does, the one standing for more tube (DetailLevels), but for a second part's
 * other color mixed into what it casts: a split keeps each key's look, that color eased out, and so does a merge, that
 * color eased in, but where the second part was shown more: its key then takes the merged light's look, a color eased
 * or an effect changed under a kept key. A sign none of whose lights was in sight in the last frame (its light's box,
 * grown by its reach, in the camera's view) is let be: the light renderer ranks lights in sight first, so nothing out
 * of sight says whether the cap leaves it room, and a probe there would pass for new lights ranked below every one in
 * view. Back in sight, its first check gives no verdict and counts no capped check: Luminel ranks its lights afresh
 * then, and one chosen reads past the cap for a few ticks while it waits for a place.
 * Reviewed by Luminel's panel against its 1.1 API; the light group is a stand-in here, so the rule reaches no Luminel
 * class.
 */
public final class SignDetail<L> {
    /** The most lights a sign casts, and the stretches its tubes are first cut into. */
    public static final int MOST = 8;
    // Ticks between two changes.
    private static final int SETTLE = 30;
    // The longest a quiet hold grows to, in ticks.
    private static final int LONGEST_HOLD = 640;

    /** A sign's light group as the detail sees it: what it reads back of each light by its key, and sets them. */
    public interface Group<L> {
        /** Whether the light kept by a key was left out for the cap on lights a frame. */
        boolean pastCap(int key);

        /** Whether the light kept by a key was in sight in the last frame drawn, as the cap ranks it. */
        boolean inSight(int key);

        /** How much of the light kept by a key is shown, from 0 to 1. */
        float shown(int key);

        /** Sets the sign's lights, each kept by its key; any key left out lets its light go. */
        void set(Map<Integer, L> lights);
    }

    /** Fits a light to one of so many stretches of the sign's tubes, counted in tube order; none for an empty one. */
    public interface Tubes<L> {
        /** The light of a stretch, from 0, of so many; one across a bend cuts the corner. */
        @Nullable L fitted(int stretches, int stretch);
    }

    /** A level it casts, by its stretches' keys, in tube order, and its part of the sign's light, from 0 to 1. */
    public record Level(int[] keys, float part) {
    }

    private final Group<L> group;
    private final Tubes<L> tubes;
    private final int firstHold;
    // Each stretch's key, in tube order.
    private int[] keys = {0, 1, 2, 3, 4, 5, 6, 7};
    private int nextKey = MOST;
    private int hold;
    private int cappedChecks;
    private boolean probing;
    // Whether the last check found a light in sight.
    private boolean seenLast = true;
    private long changedAt = -SETTLE;
    private long cappedAt = -SETTLE;

    /**
     * A sign's detail at its most, settled as if made long since, for the tests: signs side by side take first holds a
     * check or more apart, 40 to 70 ticks, so they do not probe in step.
     */
    SignDetail(Group<L> group, Tubes<L> tubes, int firstHold) {
        this(group, tubes, firstHold, MOST, -SETTLE);
    }

    /**
     * A sign's detail made at a client tick, at so many stretches, 8, or 4 under a cap of fewer than 64 lights, its
     * first hold as above: it changes nothing for 30 ticks, and probes up only once its first hold is over.
     */
    public SignDetail(Group<L> group, Tubes<L> tubes, int firstHold, int stretches, long now) {
        if (Integer.bitCount(stretches) != 1 || stretches > MOST) {
            throw new IllegalArgumentException("a sign's lights are 8, 4, 2 or 1, not " + stretches);
        }
        this.group = group;
        this.tubes = tubes;
        this.firstHold = firstHold;
        hold = firstHold;
        keys = Arrays.copyOf(keys, stretches);
        changedAt = now;
    }

    /**
     * Every 10 client ticks, now in client ticks: the signs of the client's level, nearest first. A sign never probes
     * while a nearer one has a light in sight past the cap.
     */
    public static void checkAll(List<? extends SignDetail<?>> nearestFirst, long now) {
        boolean nearerCapped = false;
        for (SignDetail<?> sign : nearestFirst) {
            nearerCapped |= sign.check(now, !nearerCapped);
        }
    }

    /** Each client tick: a light per stretch, kept by its key, in stretch order. */
    public void tick() {
        Map<Integer, L> lights = new LinkedHashMap<>();
        for (int stretch = 0; stretch < keys.length; stretch++) {
            L light = tubes.fitted(keys.length, stretch);
            if (light != null) {
                lights.put(keys[stretch], light);
            }
        }
        group.set(lights);
    }

    /** The levels it casts: the one it is cut into, whole. */
    public List<Level> levels() {
        return List.of(new Level(keys, 1));
    }

    /**
     * Gives the sign its first hold back, as the camera moves 16 blocks or the cap changes, so it probes soon where the
     * lights round it are new.
     */
    public void holdAnew() {
        hold = firstHold;
    }

    /** How many lights the sign is cut into now: 8, 4, 2 or 1. */
    public int stretches() {
        return keys.length;
    }

    /**
     * Merges after two capped checks, to as many stretches as lights were drawn, the empty ones counting for none; or
     * probes after a quiet hold; nothing where no light is in sight. Whether any light in sight was past the cap.
     */
    boolean check(long now, boolean mayProbe) {
        int lit = 0;
        int capped = 0;
        boolean seen = false;
        for (int stretch = 0; stretch < keys.length; stretch++) {
            boolean lights = tubes.fitted(keys.length, stretch) != null;
            boolean inSight = lights && group.inSight(keys[stretch]);
            seen |= inSight;
            lit += lights ? 1 : 0;
            capped += inSight && group.pastCap(keys[stretch]) ? 1 : 0;
        }
        if (!seen || !seenLast) {
            seenLast = seen;
            cappedChecks = 0;
            return seen && capped > 0;
        }
        cappedAt = capped > 0 ? now : cappedAt;
        if (now - changedAt < SETTLE) {
            return capped > 0;
        }
        cappedChecks = capped > 0 ? cappedChecks + 1 : 0;
        int[] to = keys;
        if (probing) {
            probing = false;
            hold = capped > 0 ? Math.min(hold * 2, LONGEST_HOLD) : Math.max(hold / 2, firstHold);
            to = capped > 0 ? merged(keys.length / 2) : keys;
        } else if (cappedChecks >= 2 && keys.length > 1) {
            to = merged(Math.max(1, Integer.highestOneBit(Math.min(lit - capped, keys.length / 2))));
        } else if (mayProbe && keys.length < MOST && now - Math.max(changedAt, cappedAt) >= hold) {
            probing = true;
            to = split();
        }
        if (to != keys) {
            keys = to;
            changedAt = now;
            cappedChecks = 0;
        }
        return capped > 0;
    }

    /** The keys of the stretches, in tube order, for the tests. */
    int[] keys() {
        return keys.clone();
    }

    /** The hold before the next probe, in ticks, for the tests. */
    int hold() {
        return hold;
    }

    // Fewer stretches, each keeping the key of its part shown most, and with it that part's place.
    private int[] merged(int stretches) {
        int parts = keys.length / stretches;
        int[] merged = new int[stretches];
        for (int stretch = 0; stretch < stretches; stretch++) {
            int best = stretch * parts;
            for (int part = best + 1; part < (stretch + 1) * parts; part++) {
                best = group.shown(keys[part]) > group.shown(keys[best]) ? part : best;
            }
            merged[stretch] = keys[best];
        }
        return merged;
    }

    // Each stretch halved, its first half keeping its key and the second taking a new one.
    private int[] split() {
        int[] split = new int[keys.length * 2];
        for (int stretch = 0; stretch < keys.length; stretch++) {
            split[2 * stretch] = keys[stretch];
            split[2 * stretch + 1] = nextKey++;
        }
        return split;
    }
}
