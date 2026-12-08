package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.designer.rules.SizePicker.Size;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The size picker: the cell under the mouse picks the size from the top left corner to it, within a sign's limits. */
class SizePickerTest {
    private final SizePicker picker = new SizePicker(100, 50, 10);

    @Test
    void theCellUnderTheMousePicksTheSizeToIt() {
        assertEquals(Optional.of(new Size(1, 1)), picker.sizeAt(105, 55));
        assertEquals(Optional.of(new Size(4, 2)), picker.sizeAt(135, 65));
        assertEquals(Optional.of(new Size(8, 3)), picker.sizeAt(179, 79), "24 blocks, the most");
    }

    @Test
    void nothingPastTheMostBlocksOrOffThePicker() {
        assertEquals(Optional.empty(), picker.sizeAt(155, 95), "6 by 5 is 30 blocks");
        assertEquals(Optional.empty(), picker.sizeAt(99, 55));
        assertEquals(Optional.empty(), picker.sizeAt(180, 55), "past the eighth column");
        assertEquals(Optional.empty(), picker.sizeAt(105, 110), "past the sixth row");
    }
}
