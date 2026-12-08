package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * The drawing the server last turned down, kept on the client so the player's work outlives a Done that did not save:
 * the player lacking what its bill takes, as the client's view of their inventory lagged the server's, the sign out of
 * reach, its chunk full, or anything else that refuses an edit. Done's design waits as sent until the server says it
 * was refused; then it is kept, the latest only, for the next designer opening on the same sign (a hand, or a placed
 * sign by its anchor) while that sign still holds the design it held as the drawing was sent. A sign found holding
 * another, or the drawing discarded once it is back, forgets it. Only ever touched on the client's thread.
 */
final class RefusedDrawing {
    /** A drawing sent: for which sign, the design that sign held then, and the design drawn. */
    private record Drawing(String sign, Design before, Design drawn) {
    }

    @Nullable
    private static Drawing sent;
    @Nullable
    private static Drawing kept;

    private RefusedDrawing() {
    }

    /**
     * A designer's Done sent a drawing for a sign, which held a design before: one kept for that sign is forgotten, as
     * this one takes its place, and is kept in its turn only if the server turns it down too.
     */
    static void sent(String sign, Design before, Design drawn) {
        sent = new Drawing(sign, before, drawn);
        if (kept != null && kept.sign().equals(sign)) {
            kept = null;
        }
    }

    /** The server turned down the drawing last sent: kept, in place of any kept before. */
    static void refused() {
        if (sent != null) {
            kept = sent;
            sent = null;
        }
    }

    /**
     * The drawing to bring back as a designer opens on a sign holding a design: the one kept for that sign while it
     * still holds the design it held then; none otherwise, a kept one forgotten where that sign holds another.
     */
    static Optional<Design> back(String sign, Design holding) {
        Drawing last = kept;
        if (last == null || !last.sign().equals(sign)) {
            return Optional.empty();
        }
        if (!last.before().equals(holding)) {
            kept = null;
            return Optional.empty();
        }
        return Optional.of(last.drawn());
    }

    /** The drawing brought back discarded: nothing kept. */
    static void discarded() {
        kept = null;
    }
}
