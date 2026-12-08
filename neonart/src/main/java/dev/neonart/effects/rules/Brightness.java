package dev.neonart.effects.rules;

import dev.neonart.design.rules.Effect;
import java.util.List;

/**
 * How bright each of a design's tubes is at one moment, at each place along it ({@link Effects}): what a frame draws a
 * sign or the designer's picture at. Each tube's effect, its length in pixels and its seed, from the sign's place, are
 * taken once, as a frame reads every corner of a tube; so is the brightness of each tube whose effect is alike all
 * along it, leaving only chase and write-on to be worked out corner by corner.
 */
public final class Brightness {
    /** Every tube lit whole, as a design of steady tubes is at every moment. */
    public static final Brightness STEADY = new Brightness(new Effect[0], new float[0], new long[0], 0);

    private final Effect[] effects;
    private final float[] lengths;
    private final long[] seeds;
    private final double ticks;
    // Each tube's brightness where its effect is alike all along it; NaN where it is not.
    private final float[] whole;
    private final boolean steady;

    private Brightness(Effect[] effects, float[] lengths, long[] seeds, double ticks) {
        this.effects = effects;
        this.lengths = lengths;
        this.seeds = seeds;
        this.ticks = ticks;
        this.whole = new float[effects.length];
        boolean all = true;
        for (int tube = 0; tube < effects.length; tube++) {
            whole[tube] = Effects.alongTube(effects[tube]) ? Float.NaN
                : Effects.at(effects[tube], ticks, seeds[tube], 0, lengths[tube]);
            all &= effects[tube] == Effect.STEADY;
        }
        this.steady = all;
    }

    /**
     * The tubes' brightness at a moment of the game's clock, a tick and a share of the next, of a sign at a place,
     * packed as a long: each tube's effect and its length in pixels, in the design's order, the lengths kept as handed
     * over, not copied. The two are added as doubles: a float keeps 24 bits, so a world past 2^24 ticks (233 hours)
     * would draw its effects in steps of two ticks, then more.
     */
    public static Brightness at(List<Effect> effects, float[] lengths, long tick, float partialTick,
        long place) {
        long[] seeds = new long[effects.size()];
        for (int tube = 0; tube < seeds.length; tube++) {
            seeds[tube] = Effects.seed(place, tube);
        }
        double ticks = tick + (double) partialTick;
        return new Brightness(effects.toArray(Effect[]::new), lengths, seeds, ticks);
    }

    /** Whether every tube is lit whole, as steady tubes are: nothing to dim. */
    public boolean steady() {
        return steady;
    }

    /**
     * How bright a tube is, by its place among the design's tubes, at a share of its length from its start, 0 to 1;
     * lit whole for a place past the tubes, as the board's.
     */
    public float of(int tube, float along) {
        if (tube < 0 || tube >= effects.length) {
            return 1;
        }
        float alike = whole[tube];
        return Float.isNaN(alike) ? Effects.at(effects[tube], ticks, seeds[tube], along, lengths[tube]) : alike;
    }
}
