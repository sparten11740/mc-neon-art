package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Escape closes the designer at once with nothing changed, and with changes only on asking again. */
class DiscardAskTest {
    /** Nothing changed: the first Escape closes. */
    @Test
    void escapeClosesAtOnceWhereNothingChanged() {
        assertTrue(new DiscardAsk().closes(false, "blank", 0), "closes");
    }

    /** Something changed: the first Escape asks, the second within the window closes, after it asks again. */
    @Test
    void escapeAsksFirstWhereSomethingChanged() {
        DiscardAsk ask = new DiscardAsk();
        assertFalse(ask.closes(true, "drawn", 1000), "asks first");
        assertTrue(ask.asking("drawn", 1000 + DiscardAsk.WINDOW), "asking for the window");
        assertTrue(ask.closes(true, "drawn", 1000 + DiscardAsk.WINDOW), "closes on asking again");
        DiscardAsk late = new DiscardAsk();
        late.closes(true, "drawn", 0);
        assertFalse(late.asking("drawn", DiscardAsk.WINDOW + 1), "no longer asking");
        assertFalse(late.closes(true, "drawn", DiscardAsk.WINDOW + 1), "asks again, too late");
    }

    /** A change between the two Escapes: the second asks again, as what it would throw away is not what it asked of. */
    @Test
    void aChangeBetweenAsksAgain() {
        DiscardAsk ask = new DiscardAsk();
        ask.closes(true, "drawn", 0);
        assertFalse(ask.asking("drawn more", 10), "not asking of the change");
        assertFalse(ask.closes(true, "drawn more", 10), "asks again");
    }
}
