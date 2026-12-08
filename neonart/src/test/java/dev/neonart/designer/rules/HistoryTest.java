package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import org.junit.jupiter.api.Test;

/** The designs a designer held, undone and redone in turn, a change starting the redone over, the oldest let go. */
class HistoryTest {
    private static final Design ONE = Design.blank(1, 1);
    private static final Design TWO = Design.blank(2, 1);
    private static final Design THREE = Design.blank(3, 1);

    @Test
    void changesAreUndoneAndRedoneInTurn() {
        History history = History.of(ONE).then(TWO).then(THREE);
        assertEquals(TWO, history.undone().now());
        assertEquals(ONE, history.undone().undone().now());
        History first = history.undone().undone();
        assertFalse(first.canUndo());
        assertSame(first, first.undone(), "nothing more to undo");
        assertEquals(THREE, first.redone().redone().now());
        assertFalse(history.canRedo());
    }

    @Test
    void aChangeAfterAnUndoLeavesNothingToRedo() {
        History history = History.of(ONE).then(TWO).undone().then(THREE);
        assertFalse(history.canRedo());
        assertEquals(ONE, history.undone().now());
    }

    @Test
    void aChangeToTheSameDesignIsNone() {
        History history = History.of(ONE).then(TWO);
        assertSame(history, history.then(Design.blank(2, 1)));
    }

    /** A drag amends the change it began with, so it is undone at once. */
    @Test
    void anAmendedChangeIsUndoneWhole() {
        History history = History.of(ONE).then(TWO).amended(THREE);
        assertEquals(THREE, history.now());
        assertEquals(ONE, history.undone().now());
    }

    /** An amended change leaves nothing to redo, as any change does: what was undone no longer follows from it. */
    @Test
    void anAmendedChangeLeavesNothingToRedo() {
        History history = History.of(ONE).then(TWO).undone().amended(THREE);
        assertFalse(history.canRedo());
    }

    @Test
    void theOldestAreLetGoPastTheMost() {
        History history = History.of(ONE);
        for (int i = 0; i < History.MOST + 10; i++) {
            history = history.then(i % 2 == 0 ? TWO.withBacking(Backing.BOARD) : TWO);
        }
        assertEquals(History.MOST, history.before().size());
        assertTrue(history.canUndo());
    }
}
