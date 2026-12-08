package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import java.util.ArrayList;
import java.util.List;

/**
 * The designs a designer has held, for undo and redo: the one it holds now, those before it, most recent last, and
 * those undone after it, the next to redo last. A change starts the redone ones over; a change that leaves the design
 * as it was is no change. At most {@link #MOST} designs are kept before the one held, the oldest dropped first.
 */
public record History(List<Design> before, Design now, List<Design> after) {
    /** The most designs kept to undo to. */
    public static final int MOST = 200;

    public History {
        before = List.copyOf(before);
        after = List.copyOf(after);
    }

    /** A history holding a design, with nothing to undo or redo. */
    public static History of(Design design) {
        return new History(List.of(), design, List.of());
    }

    /** The design changed: the one held before kept to undo to, nothing left to redo. */
    public History then(Design changed) {
        if (changed.equals(now)) {
            return this;
        }
        List<Design> kept = new ArrayList<>(before);
        kept.add(now);
        return new History(kept.subList(Math.max(0, kept.size() - MOST), kept.size()), changed, List.of());
    }

    /**
     * The design held changed again by the same edit, as a point dragged on: nothing more kept to undo to, and nothing
     * left to redo, as for any change.
     */
    public History amended(Design changed) {
        return new History(before, changed, List.of());
    }

    /** Whether there is a design to undo to. */
    public boolean canUndo() {
        return !before.isEmpty();
    }

    /** Whether there is a design undone to redo. */
    public boolean canRedo() {
        return !after.isEmpty();
    }

    /** Back to the design before, the one held kept to redo; itself where there is none. */
    public History undone() {
        if (!canUndo()) {
            return this;
        }
        List<Design> redo = new ArrayList<>(after);
        redo.add(now);
        return new History(before.subList(0, before.size() - 1), before.get(before.size() - 1), redo);
    }

    /** On to the design last undone, the one held kept to undo to; itself where there is none. */
    public History redone() {
        if (!canRedo()) {
            return this;
        }
        List<Design> undo = new ArrayList<>(before);
        undo.add(now);
        return new History(undo, after.get(after.size() - 1), after.subList(0, after.size() - 1));
    }
}
