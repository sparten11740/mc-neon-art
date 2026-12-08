package dev.neonart.designer.rules;

import java.util.Objects;

/**
 * Whether Escape closes the designer, throwing away what changed since it opened: at once where nothing changed;
 * where something did, only when pressed again within {@link #WINDOW} milliseconds of the Escape that asked, with
 * nothing changed in between. The designer asks with its hint meanwhile. Cancel discards without asking.
 */
public final class DiscardAsk {
    /** How long after the Escape that asks a second one closes, in milliseconds. */
    public static final long WINDOW = 3000;
    // The state Escape asked at, and when; none before it asks.
    private Object askedAt;
    private long askedWhen;

    /**
     * Whether an Escape closes now, given whether anything changed since the designer opened, its state now (anything
     * that equals itself while nothing changes), and the moment, in milliseconds; where it does not, it asks.
     */
    public boolean closes(boolean changed, Object state, long now) {
        if (!changed || asking(state, now)) {
            return true;
        }
        askedAt = state;
        askedWhen = now;
        return false;
    }

    /** Whether it is asking at a state and moment: within the window of the Escape that asked, nothing changed. */
    public boolean asking(Object state, long now) {
        return Objects.equals(askedAt, state) && now - askedWhen <= WINDOW;
    }
}
