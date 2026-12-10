package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A button's face: an icon, words or both kept the same inset from every edge, the room a button's height leaves round
 * an icon; an icon alone in the middle of a square button, words alone centered, an icon with words from the left.
 */
class ButtonFaceTest {
    // How wide some words are, as the game's font measures them.
    private static final int WORDS = 31;

    @Test
    void anIconAloneKeepsTheInsetOnEverySideOfASquareButton() {
        assertEquals(DesignerLayout.BUTTON, ButtonFace.width(true, 0), "as wide as a button is high");
        assertEquals(ButtonFace.INSET, ButtonFace.iconTop(0, DesignerLayout.BUTTON), "the inset above it");
        assertEquals(ButtonFace.INSET, DesignerLayout.BUTTON - ButtonFace.iconTop(0, DesignerLayout.BUTTON)
            - ChromeIcons.CELL, "and below, its shadow in its cell");
        assertEquals(ButtonFace.INSET, ButtonFace.iconLeft(0, DesignerLayout.BUTTON, false), "the same across");
        assertEquals(40 + (30 - ChromeIcons.CELL) / 2, ButtonFace.iconLeft(40, 30, false), "in a wider one's middle");
    }

    /**
     * An icon and a label stand in a button's middle alike, each as many units clear above as below: the icon's cell,
     * its glyph and shadow centered in it, and the label's capitals, 7 units of the font's 9 unit line, with their
     * shadow a unit under them.
     */
    @Test
    void anIconAndALabelStandInAButtonsMiddleExactly() {
        int iconTop = ButtonFace.iconTop(0, DesignerLayout.BUTTON);
        assertEquals(iconTop, DesignerLayout.BUTTON - iconTop - ChromeIcons.CELL);
        int capitals = Chrome.textTop(0, DesignerLayout.BUTTON, 9);
        assertEquals(capitals, DesignerLayout.BUTTON - capitals - (7 + 1), "the capitals and their shadow");
        assertEquals(iconTop + 1, capitals, "a full height icon a unit taller than capitals either way");
    }

    @Test
    void anIconWithWordsStartsAtTheInsetTheWordsAfterItAndTheInsetPastThem() {
        int width = ButtonFace.width(true, WORDS);
        assertEquals(ButtonFace.INSET, ButtonFace.iconLeft(0, width, true));
        int words = ButtonFace.wordsLeft(0, width, true, WORDS);
        assertEquals(ButtonFace.INSET + ChromeIcons.CELL + ButtonFace.ICON_GAP, words, "the gap after the icon");
        assertEquals(ButtonFace.INSET, width - words - WORDS, "the inset past the words");
        assertEquals(WORDS, ButtonFace.room(width, true), "room for those words and no more");
        assertEquals(ButtonFace.INSET, ButtonFace.iconLeft(0, width + 40, true), "from the left on a wider one");
    }

    @Test
    void wordsAloneAreCenteredTheInsetEitherSideWhereTheyFillTheirRoom() {
        int width = ButtonFace.width(false, WORDS);
        assertEquals(ButtonFace.INSET, ButtonFace.wordsLeft(0, width, false, WORDS));
        assertEquals(WORDS, ButtonFace.room(width, false));
        assertEquals(10 + (60 - WORDS) / 2, ButtonFace.wordsLeft(10, 60, false, WORDS), "centered on a wider one");
    }
}
