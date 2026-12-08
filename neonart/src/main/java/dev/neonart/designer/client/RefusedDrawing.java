package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * The drawing kept on the client so the player's work outlives a designer that did not save it: one the server turned
 * down (the player lacking what its bill takes, as the client's view of their inventory lagged the server's, the sign
 * out of reach, its chunk full, or anything else that refuses an edit), one closed while Done waited on its bill, as
 * the player goes to gather what it takes, or one the game closed (the player dying, or another screen taking its
 * place). Done's design waits as sent until the server says it was refused; then it
 * is kept, the latest only, for the next designer opening on the same sign (a hand, or a placed sign by its level and
 * anchor) while that sign still holds the design it held then. A placed sign found holding another forgets it, as it
 * changed; a hand holding another sign leaves it be. Discarded once it is back, or the game leaving its world, it is
 * forgotten. Only ever touched on the client's thread.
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

    /**
     * A drawing closed while Done waited on its bill, or by the game, for a sign which held a design before: kept as
     * refused.
     */
    static void keep(String sign, Design before, Design drawn) {
        kept = new Drawing(sign, before, drawn);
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
     * still holds the design it held then; none otherwise, a kept one forgotten where a placed sign holds another.
     */
    static Optional<Design> back(String sign, Design holding, boolean placed) {
        Drawing last = kept;
        if (last == null || !last.sign().equals(sign)) {
            return Optional.empty();
        }
        if (!last.before().equals(holding)) {
            kept = placed ? null : last;
            return Optional.empty();
        }
        return Optional.of(last.drawn());
    }

    /** The drawing brought back discarded: nothing kept, a drawing still waiting on the server's answer left be. */
    static void discarded() {
        kept = null;
    }

    /** The game out of any world: nothing kept, nor waiting on an answer. */
    static void forgotten() {
        kept = null;
        sent = null;
    }
}
