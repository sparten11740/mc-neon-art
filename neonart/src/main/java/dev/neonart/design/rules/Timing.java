package dev.neonart.design.rules;

/**
 * When and how fast a tube's effect runs: its delay, in twelfths of the effect's cycle, from none to {@link #STEPS}
 * less one, and its speed. A share of the cycle rather than a time, so tubes set apart stay apart at any speed and
 * under any effect: two blinks half a cycle apart alternate as pulses too. Twelfths hold halves, thirds and quarters.
 */
public record Timing(int delay, Speed speed) {
    /** The twelfths a cycle is set back in. */
    public static final int STEPS = 12;
    /** No delay, at normal speed: a tube's timing until it is given one. */
    public static final Timing NONE = new Timing(0, Speed.NORMAL);

    public Timing {
        if (delay < 0 || delay >= STEPS) {
            throw new IllegalArgumentException("a delay of " + delay + " twelfths, not 0 to " + (STEPS - 1));
        }
        if (speed == null) {
            throw new IllegalArgumentException("a timing with no speed");
        }
    }

    /** The same timing with another delay. */
    public Timing withDelay(int newDelay) {
        return new Timing(newDelay, speed);
    }

    /** The same timing at another speed. */
    public Timing withSpeed(Speed newSpeed) {
        return new Timing(delay, newSpeed);
    }
}
