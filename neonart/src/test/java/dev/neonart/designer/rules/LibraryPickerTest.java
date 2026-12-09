package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * The library panel's cards: as many columns as cards of the least width fit, sharing the room out from its left; a
 * picture as large as its card and two rows leave room for, down to the least, up to the largest, its design's
 * proportions kept, standing on its name's line; a click on a card finds its design, none between cards or past the
 * last; scrolled by rows, held to the rows there are, a thin track at the right while it scrolls, its thumb as long
 * and as far down as the rows shown are among all; a name kept in from its card's sides.
 */
class LibraryPickerTest {
    @Test
    void asManyColumnsAsCardsOfTheLeastWidthFitShareTheRoomFromItsLeft() {
        LibraryPicker roomy = LibraryPicker.fit(100, 20, 500, 400, 48, 6, 0);
        assertEquals(5, roomy.across(), "400 across, 76 a card and its gap");
        assertEquals(76, roomy.card());
        assertEquals(100, roomy.left(), "from the room's left");
        assertTrue(500 - roomy.left() - roomy.width() < roomy.across(), "the room shared out");
        assertEquals(48, roomy.picture(), "the largest");
        assertEquals(70, roomy.nameRoom(), "a name kept three in from each side");
        assertEquals(4, roomy.rowsShown(), "380 high, 80 a row and its gap");
        assertEquals(2, LibraryPicker.fit(100, 20, 260, 400, 48, 6, 0).across(), "160 across");
        LibraryPicker narrow = LibraryPicker.fit(0, 0, 40, 400, 48, 6, 0);
        assertEquals(1, narrow.across(), "one column at least");
        assertEquals(34, narrow.picture(), "the picture within its card's border");
        LibraryPicker low = LibraryPicker.fit(0, 0, 300, 140, 48, 6, 0);
        assertEquals(40, low.picture(), "smaller, for two rows in a room 140 high");
        assertEquals(2, low.rowsShown());
        assertEquals(LibraryPicker.SMALLEST, LibraryPicker.fit(0, 0, 300, 60, 48, 6, 0).picture(), "down to the least");
    }

    @Test
    void aPictureKeepsItsProportionsStandingOnItsNamesLine() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 152, 400, 48, 6, 0);
        assertEquals(new DesignerLayout.Box(13, 27, 48, 24), panel.picture(0, 2, 1), "a wide design across the middle");
        assertEquals(new DesignerLayout.Box(103, 3, 24, 48), panel.picture(1, 1, 2), "a tall one its square's height");
        assertEquals(panel.picture(0, 2, 1).bottom(), panel.picture(1, 1, 2).bottom(), "both on the same line");
        assertEquals(56, panel.nameTop(0), "the name under the border");
        assertEquals(panel.nameTop(0) + LibraryPicker.LINES * LibraryPicker.NAME, panel.cardHeight(), "two lines");
    }

    @Test
    void aClickOnACardFindsItsDesign() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 152, 400, 48, 6, 0);
        assertEquals(OptionalInt.of(0), panel.entryAt(5, 5));
        assertEquals(OptionalInt.of(1), panel.entryAt(80, 70), "on the second's name");
        assertEquals(OptionalInt.empty(), panel.entryAt(76, 5), "between cards");
        assertEquals(OptionalInt.empty(), panel.entryAt(5, 77), "between rows");
        assertEquals(OptionalInt.of(5), panel.entryAt(80, 165), "the third row's second");
        assertEquals(OptionalInt.empty(), panel.entryAt(5, 245), "past the last");
        assertEquals(OptionalInt.empty(), panel.entryAt(5, -1), "off the panel");
        assertEquals(78, panel.cardLeft(5));
        assertEquals(160, panel.cardTop(5));
    }

    @Test
    void itScrollsByRowsHeldToTheRowsThereAre() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 152, 156, 48, 14, 0);
        assertEquals(2, panel.rowsShown());
        assertFalse(panel.shown(4), "the third row");
        LibraryPicker down = panel.scrolled(2);
        assertEquals(2, down.scroll());
        assertTrue(down.shown(4));
        assertFalse(down.shown(3));
        assertEquals(OptionalInt.of(4), down.entryAt(5, 5));
        assertEquals(0, down.cardTop(4));
        assertEquals(5, panel.scrolled(9).scroll(), "seven rows, two shown");
        assertEquals(0, down.scrolled(-9).scroll());
        assertEquals(0, LibraryPicker.fit(0, 0, 152, 156, 48, 3, 7).scroll(), "one row, none to scroll");
    }

    @Test
    void whileItScrollsAThinTrackStandsAtTheRightItsThumbTheRowsShown() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 152, 156, 48, 14, 0);
        assertEquals(72, panel.card(), "the cards give way to the track");
        assertEquals(Optional.of(new DesignerLayout.Box(150, 0, 2, 156)), panel.track(), "against the room's right");
        assertEquals(Optional.of(new DesignerLayout.Box(150, 0, 2, 44)), panel.thumb(), "two rows of seven shown");
        assertEquals(Optional.of(new DesignerLayout.Box(150, 112, 2, 44)), panel.scrolled(9).thumb(), "at the last");
        LibraryPicker still = LibraryPicker.fit(0, 0, 152, 400, 48, 6, 0);
        assertEquals(Optional.empty(), still.track(), "none while every row shows");
        assertEquals(74, still.card(), "the cards the room's whole width");
        LibraryPicker spare = LibraryPicker.fit(0, 0, 153, 156, 48, 14, 0);
        assertEquals(72, spare.card(), "a unit spare after the cards");
        assertEquals(151, spare.track().orElseThrow().x(), "the track still against the room's right, not the cards'");
    }
}
