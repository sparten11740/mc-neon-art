package dev.neonart.effects.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import java.util.List;

/**
 * How bright a tube is under its effect at a moment of the game's clock, from 0, unlit, to 1, lit as a steady tube is:
 * the same on every client, as the clock is, and the same in the designer as in the world. A moment is in ticks,
 * a share of the next tick after the whole ones as the frame stands between them. Flicker and blink change only at
 * whole ticks, so a tube and its light snap together; pulse, chase and write-on run smoothly between them. Flicker
 * differs tube by tube, by a seed ({@link #seed}); the others are the same on every tube at the same moment, so the
 * tubes of a sign blink and write together, but for a tube's timing: its speed runs its effect's clock faster or slower
 * and its delay sets that clock back by twelfths of a cycle ({@link #clock}).
 */
public final class Effects {
    /** Ticks in a second of the game's clock. */
    public static final int SECOND = 20;
    /** How long a blink is on, then off, in ticks: once a second. */
    public static final int BLINK = SECOND / 2;
    /** How long a pulse takes to breathe out and in again, in ticks. */
    public static final int PULSE = 3 * SECOND;
    /** How bright a pulse is at its dimmest. */
    public static final float PULSE_LOW = 0.15F;
    /** How far apart chase's bands run along a tube, about, in pixels: a block. */
    public static final float CHASE_SPACING = 16;
    /** How long chase's bands take to run on by one band, in ticks. */
    public static final int CHASE = SECOND / 2;
    /** How bright chase's tube is between its bands. */
    public static final float CHASE_LOW = 0.2F;
    /** How long write-on takes to light its tube from start to end, in ticks. */
    public static final int WRITING = 2 * SECOND;
    /** How long write-on holds its tube lit once written, in ticks, before it goes dark to write it again. */
    public static final int HOLD = 2 * SECOND;
    /** How long write-on stays dark before it writes again, in ticks. */
    public static final int DARK = SECOND / 2;
    /** How far behind its front write-on's tube is lit whole, in pixels: the front's soft edge. */
    public static final float FRONT = 2;
    /** How long flicker's spells are, in ticks: in each, a failing tube may stutter once. */
    public static final int SPELL = 2 * SECOND;
    /** How dim flicker's tube goes at its darkest: never quite out, as a failing tube still glows. */
    public static final float FLICKER_LOW = 0.05F;
    // How dim flicker's tube goes at a half stutter.
    private static final float FLICKER_HALF = 0.45F;
    // Of 256, the spells a flickering tube stutters in; the stutters that buzz; and in a stutter, the ticks dark and
    // the ticks half lit.
    private static final int STUTTERS = 80;
    private static final int BUZZES = 48;
    private static final int DARK_TICKS = 90;
    private static final int HALF_TICKS = 70;
    // A stutter's shortest run and how much longer it may run, in ticks, and the latest tick of its spell it starts at.
    private static final int SHORTEST_STUTTER = 4;
    private static final int LONGER_STUTTER = 16;
    // How many places along a stretch of tube its brightness is taken at, to light it as a whole.
    private static final int STRETCH_SAMPLES = 16;

    private Effects() {
    }

    /** A tube's seed: from its sign's place, packed as a long, and its place among the design's tubes. */
    public static long seed(long place, int tube) {
        return mixed(place * 31 + tube);
    }

    /**
     * How bright a tube is at a moment, at a place along it: a share of its length from its start, 0 to 1, along a
     * tube so many pixels long.
     */
    public static float at(Animation animation, double ticks, long seed, float along, float length) {
        return switch (animation.effect()) {
            case STEADY -> 1;
            case FLICKER -> flicker((long) Math.floor(clock(animation, ticks)), seed);
            case BLINK -> Math.floorMod((long) Math.floor(clock(animation, ticks)), 2 * BLINK) < BLINK ? 1 : 0;
            case PULSE -> (float) (PULSE_LOW + (1 - PULSE_LOW) * wave(clock(animation, ticks) / PULSE));
            case CHASE -> chase(clock(animation, ticks), along, length);
            case WRITE_ON -> writeOn(clock(animation, ticks), along, length);
        };
    }

    /**
     * An effect's own clock at a moment of the game's, in its ticks: the game's ticks, only whole ones where the
     * effect snaps ({@link #snaps}), so it still changes only as the game's clock ticks at any speed; run at the tube's
     * speed; and set back by its delay, so many twelfths of the effect's cycle. Speeds are halves and doubles and the
     * cycles split into twelfths a sixth of a tick apart or more, so a snapping effect's whole ticks never fall to a
     * rounding.
     */
    static double clock(Animation animation, double ticks) {
        Timing timing = animation.timing();
        double game = snaps(animation.effect()) ? Math.floor(ticks) : ticks;
        return game * timing.speed().factor() - timing.delay() * (double) cycle(animation.effect()) / Timing.STEPS;
    }

    /** How long an effect's cycle is in its own ticks: none for steady and flicker, which don't repeat. */
    public static int cycle(Effect effect) {
        return switch (effect) {
            case STEADY, FLICKER -> 0;
            case BLINK -> 2 * BLINK;
            case PULSE -> PULSE;
            case CHASE -> CHASE;
            case WRITE_ON -> WRITING + HOLD + DARK;
        };
    }

    /** Whether a tube's delay shows in an effect: not steady's, nor flicker's, as each flickering tube fails alone. */
    public static boolean takesDelay(Effect effect) {
        return cycle(effect) > 0;
    }

    /** Whether a tube's speed shows in an effect: every one's but steady's. */
    public static boolean takesSpeed(Effect effect) {
        return effect != Effect.STEADY;
    }

    /**
     * How bright a stretch of a tube is at a moment, from one share of its length to another, as one light lit along
     * it shows it: its brightness taken along it and averaged, for chase and write-on, which vary along a tube.
     */
    public static float over(Animation animation, double ticks, long seed, float from, float to, float length) {
        if (!alongTube(animation.effect())) {
            return at(animation, ticks, seed, from, length);
        }
        float sum = 0;
        for (int i = 0; i < STRETCH_SAMPLES; i++) {
            sum += at(animation, ticks, seed, from + (to - from) * (i + 0.5F) / STRETCH_SAMPLES, length);
        }
        return sum / STRETCH_SAMPLES;
    }

    /** Whether an effect is alike on every tube and all along one at each moment: steady, blink and pulse. */
    public static boolean uniform(Effect effect) {
        return effect == Effect.STEADY || effect == Effect.BLINK || effect == Effect.PULSE;
    }

    /** Whether an effect varies along a tube, not only over time: chase and write-on. */
    public static boolean alongTube(Effect effect) {
        return effect == Effect.CHASE || effect == Effect.WRITE_ON;
    }

    /** Whether an effect's light snaps from tick to tick rather than easing: flicker and blink. */
    public static boolean snaps(Effect effect) {
        return effect == Effect.FLICKER || effect == Effect.BLINK;
    }

    /**
     * Whether a flickering tube buzzes at a tick: as some of its stutters start, rarely, never on a steady tube. A
     * stutter starts at a tick of the effect's own clock, which runs two to a game's tick at double speed and one to
     * two at half, so the tube buzzes at the game's tick its clock reaches that one, once for each stutter seen.
     */
    public static boolean buzzes(Animation animation, long tick, long seed) {
        if (animation.effect() != Effect.FLICKER) {
            return false;
        }
        long reached = (long) Math.floor(clock(animation, tick));
        for (long own = (long) Math.floor(clock(animation, tick - 1)) + 1; own <= reached; own++) {
            if (stutterBuzzes(own, seed)) {
                return true;
            }
        }
        return false;
    }

    // Whether a flickering tube's stutter that buzzes starts at a tick of its own clock.
    private static boolean stutterBuzzes(long tick, long seed) {
        long spell = Math.floorDiv(tick, SPELL);
        long draw = mixed(seed ^ mixed(spell));
        return stutters(draw) && tick - spell * SPELL == stutterStart(draw) && (draw >>> 24 & 0xFF) < BUZZES;
    }

    /**
     * Whether a sign buzzes at a tick: as the stutters of the first of its tubes that flickers start, so a sign buzzes
     * as rarely however many of its tubes flicker, and the stutter heard is one seen. Its tubes in the design's order;
     * a sign at a place, packed as a long.
     */
    public static boolean signBuzzes(List<Tube> tubes, long tick, long place) {
        for (int tube = 0; tube < tubes.size(); tube++) {
            if (tubes.get(tube).effect() == Effect.FLICKER) {
                return buzzes(Animation.of(tubes.get(tube)), tick, seed(place, tube));
            }
        }
        return false;
    }

    // Flicker at a tick: lit, but in some spells a stutter of a few ticks, each tick dark, half lit or lit.
    private static float flicker(long tick, long seed) {
        long spell = Math.floorDiv(tick, SPELL);
        long draw = mixed(seed ^ mixed(spell));
        long into = tick - spell * SPELL;
        long start = stutterStart(draw);
        if (!stutters(draw) || into < start || into >= start + stutterLength(draw)) {
            return 1;
        }
        int each = (int) (mixed(draw ^ tick) & 0xFF);
        return each < DARK_TICKS ? FLICKER_LOW : each < DARK_TICKS + HALF_TICKS ? FLICKER_HALF : 1;
    }

    private static boolean stutters(long draw) {
        return (draw & 0xFF) < STUTTERS;
    }

    private static long stutterLength(long draw) {
        return SHORTEST_STUTTER + (draw >>> 8 & 0xFF) % LONGER_STUTTER;
    }

    private static long stutterStart(long draw) {
        return (draw >>> 16 & 0xFF) % (SPELL - SHORTEST_STUTTER - LONGER_STUTTER);
    }

    // Chase: bands of light running from the tube's start to its end, as many as fit about a spacing apart, so a
    // closed tube's run meets itself.
    private static float chase(double ticks, float along, float length) {
        int bands = Math.max(1, Math.round(length / CHASE_SPACING));
        double band = wave(along * bands - ticks / CHASE);
        return (float) (CHASE_LOW + (1 - CHASE_LOW) * band * band);
    }

    // Write-on: lit from its start to its end, then held lit, then dark, and again; behind its front lit whole.
    private static float writeOn(double ticks, float along, float length) {
        double into = ticks - Math.floor(ticks / (WRITING + HOLD + DARK)) * (WRITING + HOLD + DARK);
        if (into >= WRITING + HOLD) {
            return 0;
        }
        if (into >= WRITING) {
            return 1;
        }
        double front = into / WRITING * (length + FRONT);
        return (float) Math.max(0, Math.min(1, (front - along * length) / FRONT));
    }

    // A wave from 1 at whole turns down to 0 at half turns, smoothly.
    private static double wave(double turns) {
        return 0.5 + 0.5 * Math.cos(2 * Math.PI * turns);
    }

    // A long's bits stirred, so neighboring longs give unalike ones (SplitMix64's finish).
    private static long mixed(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
