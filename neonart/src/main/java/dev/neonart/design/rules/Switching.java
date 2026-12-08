package dev.neonart.design.rules;

/** How a sign answers a redstone signal at any of its blocks. Saved by name. */
public enum Switching {
    /** Lit whatever the signal: a sign's default. */
    ALWAYS_ON,
    /** Lit only while powered, as by a lever or a daylight sensor. */
    ON_WHILE_POWERED,
    /** Dark while powered. */
    OFF_WHILE_POWERED;

    /** Whether a sign set so is switched on, its blocks powered or not. */
    public boolean on(boolean powered) {
        return switch (this) {
            case ALWAYS_ON -> true;
            case ON_WHILE_POWERED -> powered;
            case OFF_WHILE_POWERED -> !powered;
        };
    }
}
