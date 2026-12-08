package dev.neonart.net.rules;

import dev.neonart.design.rules.Design;
import javax.annotation.Nullable;

/**
 * Whether the server takes a design a player's designer sent it, checked on the server thread before anything is
 * saved. For the held item: a Neon Sign still in that hand, a design not the same as the one it carries, and the
 * player's last saved edit at least {@link #APART} ticks before. The packet's codec has refused a design past the
 * limits before this is asked. A design not taken is ignored.
 */
public final class Edits {
    /** The fewest ticks between two of a player's saved edits. */
    public static final long APART = 10;

    /** What becomes of a design sent. */
    public enum Outcome {
        /** Saved. */
        SAVED,
        /** Ignored: no Neon Sign in that hand. */
        NOT_A_SIGN,
        /** Ignored: the same design as the sign's. */
        UNCHANGED,
        /** Ignored: too soon after the player's last saved edit. */
        TOO_SOON
    }

    private Edits() {
    }

    /**
     * What becomes of a design sent for the sign in a player's hand: whether a Neon Sign is in it, the design it
     * carries (none for a blank one), the design sent, the server's tick now, and the tick of the player's last saved
     * edit, if any.
     */
    public static Outcome held(boolean signInHand, @Nullable Design carried, Design sent, long now,
        @Nullable Long lastSaved) {
        if (!signInHand) {
            return Outcome.NOT_A_SIGN;
        }
        if (sent.equals(carried)) {
            return Outcome.UNCHANGED;
        }
        return lastSaved != null && now - lastSaved < APART ? Outcome.TOO_SOON : Outcome.SAVED;
    }
}
