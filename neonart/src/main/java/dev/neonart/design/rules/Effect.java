package dev.neonart.design.rules;

/**
 * How a tube lights over time ({@link dev.neonart.effects.rules.Effects}). Saved by name, so effects added later leave
 * older designs as they were.
 */
public enum Effect {
    /** Lit steadily. */
    STEADY,
    /** A failing tube: lit, but now and then stuttering dark for a moment, with an occasional buzz. */
    FLICKER,
    /** On and off, once a second. */
    BLINK,
    /** Breathing slowly, dim to lit and back. */
    PULSE,
    /** Bands of light running along the tube from its start to its end. */
    CHASE,
    /** Lit from its start to its end, then held, then dark, and again. */
    WRITE_ON
}
