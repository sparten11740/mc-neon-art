package dev.neonart.effects.rules;

import dev.neonart.design.rules.Effect;
import java.util.List;

/**
 * How bright each of a design's tubes is at one moment, at each place along it ({@link Effects}): what a frame draws a
 * sign or the designer's picture at. Each tube's effect with its timing, its length in pixels and its seed, from the
 * sign's place, are taken once, as a frame reads every corner of a tube; so is the brightness of each tube whose
 * effect is alike all along it, leaving only chase and write-on to be worked out corner by corner.
 */
public final class Brightness {
    /** Every tube lit whole, as a design of steady tubes is at every moment. */
    public static final Brightness STEADY = new Brightness(new Animation[0], new float[0], new long[0], 0, false);
    /** Every tube dark, as a switched-off sign's are whatever their effects: dull glass, no glow. */
    public static final Brightness DARK = new Brightness(new Animation[0], new float[0], new long[0], 0, true);

    private final Animation[] animations;
    private final float[] lengths;
    private final long[] seeds;
    private final double ticks;
    // Each tube's brightness where its effect is alike all along it; NaN where it is not.
    private final float[] whole;
    private final boolean steady;
    private final boolean dark;

    private Brightness(Animation[] animations, float[] lengths, long[] seeds, double ticks, boolean dark) {
        this.animations = animations;
        this.lengths = lengths;
        this.seeds = seeds;
        this.ticks = ticks;
        this.whole = new float[animations.length];
        boolean all = true;
        for (int tube = 0; tube < animations.length; tube++) {
            whole[tube] = Effects.alongTube(animations[tube].effect()) ? Float.NaN
                : Effects.at(animations[tube], ticks, seeds[tube], 0, lengths[tube]);
            all &= animations[tube].effect() == Effect.STEADY;
        }
        this.steady = all && !dark;
        this.dark = dark;
    }

    /**
     * The tubes' brightness at a moment of the game's clock, a tick and a share of the next, of a sign at a place,
     * packed as a long: each tube's effect with its timing and its length in pixels, in the design's order, the lengths
     * kept as handed over, not copied. The two are added as doubles: a float keeps 24 bits, so a world past 2^24
     * ticks (233 hours) would draw its effects in steps of two ticks, then more.
     */
    public static Brightness at(List<Animation> animations, float[] lengths, long tick, float partialTick,
        long place) {
        long[] seeds = new long[animations.size()];
        for (int tube = 0; tube < seeds.length; tube++) {
            seeds[tube] = Effects.seed(place, tube);
        }
        double ticks = tick + (double) partialTick;
        return new Brightness(animations.toArray(Animation[]::new), lengths, seeds, ticks, false);
    }

    /** Whether every tube is lit whole, as steady tubes are: nothing to dim. */
    public boolean steady() {
        return steady;
    }

    /** Whether every tube is dark, as a switched-off sign's are: no glow to draw. */
    public boolean dark() {
        return dark;
    }

    /**
     * The step of its cycle a tube's glow is drawn at where it is drawn in steps ({@link EffectSteps}), by its place
     * among the design's tubes: -1 where none is, as for a tube alike all along it, one past the tubes, and every tube
     * where all are dark.
     */
    public int step(int tube) {
        return dark || tube < 0 || tube >= animations.length ? -1 : EffectSteps.at(animations[tube], ticks,
            lengths[tube]);
    }

    /**
     * How bright a tube is, by its place among the design's tubes, at a share of its length from its start, 0 to 1;
     * lit whole for a place past the tubes, as the board's; dark everywhere where every tube is.
     */
    public float of(int tube, float along) {
        if (dark) {
            return 0;
        }
        if (tube < 0 || tube >= animations.length) {
            return 1;
        }
        float alike = whole[tube];
        return Float.isNaN(alike) ? Effects.at(animations[tube], ticks, seeds[tube], along, lengths[tube]) : alike;
    }
}
