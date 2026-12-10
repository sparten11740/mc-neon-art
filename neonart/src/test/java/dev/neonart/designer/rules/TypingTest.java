package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Text typed on the board: characters typed at the caret, kept to the Tube style; lines started, joined and taken away
 * around it; the caret moved by characters, lines and to a line's ends; and no line longer than it may be.
 */
class TypingTest {
    @Test
    void charactersAreTypedAtTheCaretKeptToTheStyleTheCaretAfterThem() {
        Typing typed = Typing.NONE.typed("opn");
        assertEquals(new Typing("opn", 3), typed);
        assertEquals(new Typing("open", 3), typed.left().typed("_e"), "the _ kept out, the caret after the e");
        assertEquals(new Typing("A<", 2), Typing.of("A").typed("<"), "a heart begun");
        assertEquals(new Typing("A<3", 3), Typing.of("A<").typed("3"), "and finished");
        assertEquals(new Typing("AB", 2), Typing.of("A<").typed("B"), "a < not starting a heart kept out");
        assertTrue(Typing.of(" \n ").isBlank());
        assertFalse(Typing.of(" \nA").isBlank());
    }

    @Test
    void enterStartsALineThatBackspaceAndDeleteJoinAgain() {
        Typing two = Typing.of("JOESBAR").left().left().left().newLine();
        assertEquals(new Typing("JOES\nBAR", 5), two);
        assertEquals(List.of("JOES", "BAR"), two.lines());
        assertEquals(1, two.row());
        assertEquals(0, two.column());
        assertEquals(new Typing("JOESBAR", 4), two.backspaced(), "the line joined to the one above");
        assertEquals(new Typing("JOESBAR", 4), two.left().deleted(), "the next joined to its own");
        assertEquals(new Typing("JOES\nAR", 5), two.deleted());
        assertSame(Typing.NONE, Typing.NONE.backspaced(), "nothing before the caret");
        assertEquals(Typing.of("A"), Typing.of("A").deleted(), "nothing after it");
        assertEquals(List.of(""), Typing.NONE.lines(), "one blank line for nothing typed");
    }

    @Test
    void theCaretMovesByCharactersAndLinesAndToALinesEnds() {
        String text = "OPEN\nAT\nNIGHT";
        Typing three = Typing.of(text);
        assertEquals(new Typing(text, 7), three.up(), "a line up, at its end where it is shorter");
        assertEquals(new Typing(text, 2), three.up().up(), "and up again, as far in as it was");
        assertEquals(three.up().up(), three.up().up().up(), "on the first line");
        assertEquals(new Typing(text, 7), three.up().up().down(), "down again");
        assertEquals(three, three.down(), "on the last line");
        assertEquals(new Typing(text, 8), three.home());
        assertEquals(three, three.home().end());
        assertEquals(new Typing(text, 7), three.home().left(), "left from a line's start onto the line above's end");
        assertEquals(new Typing(text, 0), three.up().up().home().left(), "at the very start");
        assertEquals(three, three.right(), "at the very end");
    }

    @Test
    void aLineGrowsNoLongerThanItMay() {
        Typing full = Typing.of("A".repeat(Typing.LINE_LENGTH));
        assertSame(full, full.typed("B"), "the line full");
        assertEquals(full.left(), full.left().typed("B"), "nor typed into its middle");
        assertEquals(Typing.LINE_LENGTH + 2, full.newLine().typed("B").text().length(), "a new line takes more");
        Typing almost = Typing.of("A".repeat(Typing.LINE_LENGTH - 1));
        assertSame(almost, almost.typed("BC"), "a paste past the length changes nothing");
        assertEquals(Typing.LINE_LENGTH, almost.typed("B").text().length());
    }
}
