package dev.neonart.designer.rules;

import java.util.Objects;

/**
 * Whether a press throwing something away goes ahead, as Escape closing the designer on what changed since it opened,
 * or Done saving without text typed on the board that won't set: at once where nothing would be lost; otherwise only
 * when pressed again within {@link #WINDOW} milliseconds of the press that asked, with nothing changed in between. The
 * designer asks with its hint meanwhile. Cancel discards without asking.
 */
public final class DiscardAsk {
    /** How long after the press that asks a second one goes ahead, in milliseconds. */
    public static final long WINDOW = 3000;
    // The state the press asked at, and when; none before it asks.
    private Object askedAt;
    private long askedWhen;

    /**
     * Whether a press goes ahead now, given whether it would throw anything away, the state now (anything that equals
     * itself while nothing changes), and the moment, in milliseconds; where it does not, it asks.
     */
    public boolean closes(boolean changed, Object state, long now) {
        if (!changed || asking(state, now)) {
            return true;
        }
        askedAt = state;
        askedWhen = now;
        return false;
    }

    /** Whether it is asking at a state and moment: within the window of the press that asked, nothing changed. */
    public boolean asking(Object state, long now) {
        return Objects.equals(askedAt, state) && now - askedWhen <= WINDOW;
    }
}
