package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.DesignerLayout.Widths;
import java.util.List;
import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;

/**
 * The designer's layout: on every screen from 320 by 240 up, in English and in German's longer words, each control
 * within the screen's edge and clear of every other, of the status line and of the stage; the trays clear of each
 * other; the stage room for a grid of 8 by 6 blocks at a pixel's scale of one; the swatches as large as the height
 * leaves room for; the title between the sign's tray and the history's; the library's name and Save along the stage's
 * top, its shelf under them.
 */
class DesignerLayoutTest {
    // The widths of the labels, and the longest hint, in each language, as the game's font measures them.
    private static final Widths ENGLISH = new Widths(30, 24, 34, 22, 52);
    private static final Widths GERMAN = new Widths(30, 32, 51, 50, 64);
    private static final int ENGLISH_HINT = 430;
    private static final int GERMAN_HINT = 560;
    private static final List<int[]> SCREENS = List.of(new int[] {320, 240}, new int[] {427, 240},
        new int[] {480, 270}, new int[] {640, 360}, new int[] {1280, 720});

    private static IntUnaryOperator wrapping(int longest) {
        return width -> (longest + width - 1) / width;
    }

    private static void fits(int width, int height, Widths widths, int longest) {
        DesignerLayout layout = DesignerLayout.fit(width, height, widths, wrapping(longest));
        String screen = width + "x" + height + " ";
        List<Box> controls = layout.controls();
        for (Box box : controls) {
            assertTrue(box.x() >= DesignerLayout.PAD && box.y() >= DesignerLayout.PAD
                && box.right() <= width - DesignerLayout.PAD && box.bottom() <= height - DesignerLayout.PAD,
                screen + box + " within the screen's edge");
            assertFalse(box.overlaps(layout.status()), screen + box + " clear of the status line");
            assertFalse(box.overlaps(layout.room()), screen + box + " clear of the stage");
        }
        for (int i = 0; i < controls.size(); i++) {
            for (Box other : controls.subList(i + 1, controls.size())) {
                assertFalse(controls.get(i).overlaps(other), screen + controls.get(i) + " clear of " + other);
            }
        }
        List<Box> trays = layout.trays();
        for (int i = 0; i < trays.size(); i++) {
            assertFalse(trays.get(i).overlaps(layout.room()), screen + trays.get(i) + " clear of the stage");
            for (Box other : trays.subList(i + 1, trays.size())) {
                assertFalse(trays.get(i).overlaps(other), screen + trays.get(i) + " clear of " + other);
            }
        }
        assertTrue(layout.room().width() >= 8 * 16 + 8 && layout.room().height() >= 6 * 16 + 8,
            screen + "the stage " + layout.room() + " holds 8 by 6 blocks at a pixel's scale of one");
        assertFalse(layout.status().overlaps(layout.room()), screen + "the status line clear of the stage");
        assertTrue(layout.status().bottom() <= height - DesignerLayout.PAD, screen + "the status line on the screen");
    }

    @Test
    void everyControlFitsClearOfTheOthersFrom320By240UpInEnglishAndGerman() {
        for (int[] screen : SCREENS) {
            fits(screen[0], screen[1], ENGLISH, ENGLISH_HINT);
            fits(screen[0], screen[1], GERMAN, GERMAN_HINT);
        }
    }

    @Test
    void theSwatchesAreAsLargeAsTheHeightLeavesRoomFor() {
        assertEquals(16, DesignerLayout.fit(320, 240, ENGLISH, wrapping(ENGLISH_HINT)).swatch());
        assertEquals(DesignerLayout.LARGEST_SWATCH, DesignerLayout.fit(640, 360, ENGLISH, wrapping(ENGLISH_HINT))
            .swatch());
        DesignerLayout layout = DesignerLayout.fit(640, 360, ENGLISH, wrapping(ENGLISH_HINT));
        Box last = layout.swatchBox(15);
        assertEquals(layout.palette().right(), last.right(), "four to a row, the last against the palette's right");
        DesignerLayout small = DesignerLayout.fit(320, 240, ENGLISH, wrapping(ENGLISH_HINT));
        assertTrue(small.hex().width() - 8 >= 44, "the hex field shows #FFE6C4 whole within its inset: "
            + small.hex().width());
        assertEquals(small.palette().x() - small.chip().x(), small.hex().right() - small.palette().right(),
            "the palette centered over the hex field's row");
        assertEquals(layout.palette().bottom(), last.bottom(), "four rows");
    }

    @Test
    void aHintCentersOnDonesLabelTheTraysEndLevelAndThePaletteFillsItsColumn() {
        DesignerLayout layout = DesignerLayout.fit(427, 240, ENGLISH, wrapping(ENGLISH_HINT));
        assertEquals(2, layout.statusRows(), "English's longest hint wraps once");
        assertEquals(layout.done().y() + (DesignerLayout.BUTTON - 9) / 2, layout.hintTop(1),
            "a line level with Done's label");
        assertEquals(layout.done().y(), layout.hintTop(2), "two lines as high as Done");
        List<Box> trays = layout.trays();
        assertEquals(trays.get(3).bottom(), trays.get(4).bottom(), "the rail's tray and the inspector's end level");
        assertEquals(16, layout.swatch());
        assertEquals(layout.hex().right() - layout.chip().x(), layout.palette().width(),
            "the palette its column's width");
    }

    @Test
    void onAWideScreenTheRailShowsItsToolsNamesAndOnANarrowOneTheirIconsAlone() {
        DesignerLayout wide = DesignerLayout.fit(DesignerLayout.NAMED_RAIL, 360, GERMAN, wrapping(GERMAN_HINT));
        assertEquals(64, wide.tools().get(0).width(), "a tool's icon and name");
        assertEquals(64, wide.clear().width(), "and Clear's");
        DesignerLayout narrow = DesignerLayout.fit(DesignerLayout.NAMED_RAIL - 1, 360, GERMAN, wrapping(GERMAN_HINT));
        assertEquals(DesignerLayout.BUTTON, narrow.tools().get(0).width(), "the icon alone");
        assertEquals(wide.room().x() - narrow.room().x(), 64 - DesignerLayout.BUTTON, "the stage giving way");
    }

    @Test
    void theLabelsHaveRoomAndTheTitleLiesBetweenTheTrays() {
        DesignerLayout layout = DesignerLayout.fit(320, 240, GERMAN, wrapping(GERMAN_HINT));
        assertTrue(layout.cancel().width() >= GERMAN.cancel() + 8, "Abbrechen fits Cancel");
        assertTrue(layout.save().width() >= GERMAN.save() + 8, "Speichern fits Save");
        assertTrue(layout.titleFrom() > layout.redstone().right() && layout.titleTo() < layout.undo().x()
            && layout.titleFrom() < layout.titleTo(), "the title between the sign's tray and the history's");
        assertTrue(layout.statusRows() >= 2, "German's longest hint wraps");
    }

    @Test
    void theLibrarysNameAndSaveLieAlongTheStagesTopItsShelfUnderThem() {
        DesignerLayout layout = DesignerLayout.fit(427, 240, ENGLISH, wrapping(ENGLISH_HINT));
        Box room = layout.room();
        for (Box box : List.of(layout.name(), layout.save(), layout.shelf())) {
            assertTrue(box.x() >= room.x() && box.right() <= room.right() && box.y() >= room.y()
                && box.bottom() <= room.bottom(), box + " on the stage " + room);
        }
        assertFalse(layout.name().overlaps(layout.save()));
        assertTrue(layout.shelf().y() >= layout.save().bottom(), "the shelf under them");
    }
}
