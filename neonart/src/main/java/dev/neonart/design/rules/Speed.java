package dev.neonart.design.rules;

/**
 * How fast a tube's effect runs ({@link Timing}). Saved by name, so a speed added later loads as normal in an older
 * version. Halves and doubles only: two tubes at different speeds meet again each slow cycle, and none runs a phase of
 * its effect shorter than a tick.
 */
public enum Speed {
    /** At half speed. */
    SLOW(0.5),
    /** As fast as the effect runs. */
    NORMAL(1),
    /** At twice the speed. */
    FAST(2);

    private final double factor;

    Speed(double factor) {
        this.factor = factor;
    }

    /** How many of its effect's ticks it runs in a tick of the game's clock. */
    public double factor() {
        return factor;
    }
}
