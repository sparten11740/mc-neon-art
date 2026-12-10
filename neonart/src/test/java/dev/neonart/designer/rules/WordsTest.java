package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/**
 * Text set in a room: whole where it fits, else cut short with an ellipsis; wrapped by words, a long word broken, the
 * last line cut short where more is left; by a font of six units a letter.
 */
class WordsTest {
    private static final ToIntFunction<String> SIX = text -> 6 * text.length();

    @Test
    void textThatFitsIsKeptWholeAndWiderTextCutShortWithAnEllipsis() {
        assertEquals("Heart", Words.fitted("Heart", 30, SIX));
        assertEquals("Play…", Words.fitted("Playtest Loop", 30, SIX), "four letters and the ellipsis in 30");
        assertEquals("Playtest…", Words.fitted("Playtest Loop", 60, SIX), "the space before the cut left out");
        assertEquals(Words.ELLIPSIS, Words.fitted("Playtest", 6, SIX), "nothing but the ellipsis in the least room");
    }

    @Test
    void textWrapsByWordsOntoLinesAndALongWordIsBroken() {
        assertEquals(List.of("Playtest", "Copy 12"), Words.wrapped("Playtest Copy 12", 60, 2, SIX));
        assertEquals(List.of("Playtest Copy", "12"), Words.wrapped("Playtest Copy 12", 80, 2, SIX));
        assertEquals(List.of("Heart"), Words.wrapped("Heart", 60, 2, SIX), "one line where it fits");
        assertEquals(List.of("Supercali", "fragilis"), Words.wrapped("Supercalifragilis", 54, 2, SIX), "broken");
        assertEquals(List.of(), Words.wrapped("  ", 60, 2, SIX), "no lines for blank text");
    }

    @Test
    void theLastLineIsCutShortWhereMoreIsLeft() {
        assertEquals(List.of("Joe's", "Bar and…"), Words.wrapped("Joe's Bar and Grill", 48, 2, SIX));
        assertEquals(List.of("Joe's Ba…"), Words.wrapped("Joe's Bar and Grill", 54, 1, SIX), "one line at most");
    }

    /** The words a set of texts begins with are whole words and the space after them, never part of a word. */
    @Test
    void theWordsTextsBeginWithAreWholeWords() {
        assertEquals("Effect: ", Words.shared(List.of("Effect: Steady", "Effect: Blink", "Effect: Pulse")));
        assertEquals("Font: ", Words.shared(List.of("Font: Script", "Font: Stencil")), "not the S they share");
        assertEquals("Schrift: ", Words.shared(List.of("Schrift: Blockschrift", "Schrift: Schreibschrift")));
        assertEquals("", Words.shared(List.of("Steady", "Stencil")), "no whole word shared");
        assertEquals("", Words.shared(List.of()));
        assertEquals("Font: ", Words.shared(List.of("Font: Script")), "one text: its words before the last");
        assertEquals("Font: ", Words.shared(List.of("Font: Script", "Font: Script")));
        assertEquals("", Words.shared(List.of("Font", "Font: Script")), "a word with no space after it in one");
        assertEquals("", Words.shared(List.of(" Steady", "Blink")), "a space only the first begins with");
    }
}
