package dev.neonart.net.rules;

import dev.neonart.design.rules.Design;
import javax.annotation.Nullable;

/**
 * Whether the server takes a design a player's designer sent it, checked on the server thread before anything is
 * saved. For the held item: a Neon Sign still in that hand, a design not the same as the one it carries, and the
 * player's last saved edit at least {@link #APART} ticks before. For a placed sign, besides: the editing session the
 * server opened, the sign still there and still holding the design the session opened on, so an edit never overwrites
 * another player's, or another sign hung in its place; the design sent of its size, the player within reach and
 * allowed to build there, and the sign's chunk within its budget with the design. The packet's codec has refused a
 * design past the limits before this is asked. A design not taken is ignored.
 */
public final class Edits {
    /** The fewest ticks between two of a player's saved edits, or two openings of a placed sign's designer. */
    public static final long APART = 10;

    /** What becomes of a design sent. */
    public enum Outcome {
        /** Saved. */
        SAVED,
        /** Ignored: no Neon Sign in that hand, or none left where the session opened. */
        NOT_A_SIGN,
        /** Ignored: the same design as the sign's. */
        UNCHANGED,
        /** Ignored: too soon after the player's last saved edit. */
        TOO_SOON,
        /** Ignored: no editing session open for the player. */
        NO_SESSION,
        /**
         * Ignored: the sign no longer holding the design the session opened on, as another player's edit saved since,
         * or another sign hung in its place, leaves it.
         */
        CHANGED,
        /** Ignored: the design sent not of the size of the sign the session opened on. */
        RESIZED,
        /** Ignored: the player out of reach of every cell of the sign. */
        TOO_FAR,
        /** Ignored: the player not allowed to build where the sign hangs. */
        NOT_ALLOWED,
        /** Ignored: the sign's chunk past its budget of designs with this one. */
        CHUNK_FULL,
        /** Ignored: the player, paying for signs, lacking some of what the edit's bill takes. */
        UNPAID;

        /**
         * Whether a design sent was turned down, so the player's drawing is worth keeping for them: neither saved, nor
         * the same as the sign's, nor sent with no designer open.
         */
        public boolean refused() {
            return this != SAVED && this != UNCHANGED && this != NO_SESSION;
        }
    }

    /**
     * What the server finds of a placed sign, as a design for its open editing session arrives: the design the
     * session opened on; the sign's design now, none where it is gone; whether the player is within reach of a cell of
     * it, and allowed to build there; and whether its chunk keeps within its budget with the design sent in place of
     * its own.
     */
    public record AtSign(Design opened, @Nullable Design onWall, boolean inReach, boolean allowed,
        boolean fitsChunk) {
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
        return tooSoon(now, lastSaved) ? Outcome.TOO_SOON : Outcome.SAVED;
    }

    /**
     * Whether something a player does now, by the server's tick, comes too soon after the last time they did it, if
     * ever: fewer than {@link #APART} ticks since. Asked of saved edits, and of opening a placed sign's designer, which
     * sends the player its whole design.
     */
    public static boolean tooSoon(long now, @Nullable Long last) {
        return last != null && now - last < APART;
    }

    /**
     * What becomes of a design sent for a placed sign: what the server finds of the sign, none where no session is
     * open; the design sent, the server's tick now, and the tick of the player's last saved edit, if any.
     */
    public static Outcome placed(@Nullable AtSign sign, Design sent, long now, @Nullable Long lastSaved) {
        if (sign == null) {
            return Outcome.NO_SESSION;
        }
        if (sign.onWall() == null) {
            return Outcome.NOT_A_SIGN;
        }
        if (!sign.onWall().equals(sign.opened())) {
            return Outcome.CHANGED;
        }
        if (sent.width() != sign.opened().width() || sent.height() != sign.opened().height()) {
            return Outcome.RESIZED;
        }
        if (!sign.inReach()) {
            return Outcome.TOO_FAR;
        }
        if (!sign.allowed()) {
            return Outcome.NOT_ALLOWED;
        }
        Outcome held = held(true, sign.onWall(), sent, now, lastSaved);
        return held == Outcome.SAVED && !sign.fitsChunk() ? Outcome.CHUNK_FULL : held;
    }

}
