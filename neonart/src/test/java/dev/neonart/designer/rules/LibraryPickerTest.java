package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * The library panel's cells: four to a row against the room's top right, as large as a row fits up to the largest,
 * each with its name under it; a click on a cell or its name finds its design, none past the last; scrolled by rows,
 * held to the rows there are.
 */
class LibraryPickerTest {
    @Test
    void theCellsAreAsLargeAsARowFitsAgainstTheTopRight() {
        LibraryPicker roomy = LibraryPicker.fit(100, 20, 500, 400, 48, 6, 0);
        assertEquals(48, roomy.cell(), "the largest");
        assertEquals(500 - 4 * 48, roomy.left());
        assertEquals(6, roomy.rowsShown(), "380 high, 58 a row");
        LibraryPicker narrow = LibraryPicker.fit(100, 20, 260, 400, 48, 6, 0);
        assertEquals(40, narrow.cell(), "160 across, four to a row");
    }

    @Test
    void aClickOnACellOrItsNameFindsItsDesign() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 160, 300, 40, 6, 0);
        assertEquals(OptionalInt.of(0), panel.entryAt(5, 5));
        assertEquals(OptionalInt.of(1), panel.entryAt(45, 45), "on the second's name");
        assertEquals(OptionalInt.of(5), panel.entryAt(45, 55), "the second row's second");
        assertEquals(OptionalInt.empty(), panel.entryAt(125, 55), "past the last");
        assertEquals(OptionalInt.empty(), panel.entryAt(5, -1), "off the panel");
        assertEquals(40, panel.cellLeft(5));
        assertEquals(50, panel.cellTop(5));
    }

    @Test
    void itScrollsByRowsHeldToTheRowsThereAre() {
        LibraryPicker panel = LibraryPicker.fit(0, 0, 160, 100, 40, 14, 0);
        assertEquals(2, panel.rowsShown());
        assertFalse(panel.shown(8), "the third row");
        LibraryPicker down = panel.scrolled(5);
        assertEquals(2, down.scroll(), "four rows, two shown");
        assertTrue(down.shown(8));
        assertFalse(down.shown(3));
        assertEquals(OptionalInt.of(8), down.entryAt(5, 5));
        assertEquals(0, down.cellTop(8));
        assertEquals(0, down.scrolled(-9).scroll());
        assertEquals(0, LibraryPicker.fit(0, 0, 160, 100, 40, 3, 7).scroll(), "one row, none to scroll");
    }
}
