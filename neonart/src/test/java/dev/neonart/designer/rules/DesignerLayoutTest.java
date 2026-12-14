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
    private static final Widths ENGLISH = new Widths(30, 24, 34, 22, 32, 49, 42, 39, 29, 27, 88, 66);
    private static final Widths GERMAN = new Widths(30, 32, 51, 50, 44, 60, 51, 73, 29, 36, 68, 66);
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
        assertEquals(layout.palette().x() - layout.strokes().get(0).x(),
            layout.strokes().get(2).right() - layout.palette().right(), screen + "the palette centered in its column");
    }

    @Test
    void everyControlFitsClearOfTheOthersFrom320By240UpInEnglishAndGerman() {
        for (int[] screen : SCREENS) {
            fits(screen[0], screen[1], ENGLISH, ENGLISH_HINT);
            fits(screen[0], screen[1], GERMAN, GERMAN_HINT);
        }
    }

    @Test
    void aBoxHoldsItsLeftAndTopEdgesButNotItsRightAndBottom() {
        Box box = new Box(10, 20, 30, 40);
        assertTrue(box.contains(10, 20), "its top left corner");
        assertTrue(box.contains(39.9, 59.9), "just short of its bottom right");
        assertFalse(box.contains(40, 30), "its right edge");
        assertFalse(box.contains(20, 60), "its bottom edge");
        assertFalse(box.contains(9.9, 30), "left of it");
        assertFalse(box.contains(20, 19.9), "above it");
    }

    @Test
    void theSwatchesAreAsLargeAsTheHeightLeavesRoomFor() {
        assertEquals(DesignerLayout.SMALLEST_SWATCH, DesignerLayout.fit(320, 220, ENGLISH, wrapping(ENGLISH_HINT))
            .swatch(), "the smallest, the screen too low for more");
        assertEquals(DesignerLayout.LARGEST_SWATCH, DesignerLayout.fit(640, 360, ENGLISH, wrapping(ENGLISH_HINT))
            .swatch());
        DesignerLayout layout = DesignerLayout.fit(640, 360, ENGLISH, wrapping(ENGLISH_HINT));
        Box last = layout.swatchBox(14);
        assertEquals(layout.palette().right(), last.right(), "three to a row, the last against the palette's right");
        assertEquals(layout.palette().bottom(), last.bottom(), "five rows");
        assertEquals(layout.strokes().get(2).right() - layout.strokes().get(0).x(), layout.palette().width(),
            "the largest swatches fill the inspector's column");
        assertEquals(layout.palette().bottom() + DesignerLayout.SECTION, layout.strokes().get(0).y(),
            "the thicknesses straight under the palette");
    }

    /**
     * The inspector's tube's and text's groups labeled and 10 units apart where the column holds that with the
     * smallest swatches, at 640 by 360; at 427 by 230 it doesn't, and the swatches keep their room, unlabeled.
     */
    @Test
    void theInspectorsGroupsAreLabeledWhereTheColumnHasRoom() {
        DesignerLayout roomy = DesignerLayout.fit(640, 360, ENGLISH, wrapping(ENGLISH_HINT));
        List<Box> groups = roomy.groups();
        assertEquals(2, groups.size(), "Tube and Text");
        assertEquals(List.of(groups.get(0).bottom() + 2, roomy.timing().get(0).bottom() + 10,
            groups.get(1).bottom() + 2, roomy.font().bottom() + 2), List.of(roomy.palette().y(), groups.get(1).y(),
            roomy.font().y(), roomy.smaller().y()), "the palette under Tube, Text 10 under the effect's delay and"
            + " speed, the font under Text, the letters' size under the font");
        assertEquals(roomy.strokes().get(0).x(), groups.get(0).x(), "the labels at the column's left");
        groups.forEach(group -> assertTrue(roomy.controls().stream().noneMatch(group::overlaps), group + " clear"));
        assertEquals(DesignerLayout.LARGEST_SWATCH, roomy.swatch(), "the largest swatches still");
        DesignerLayout tight = DesignerLayout.fit(427, 230, ENGLISH, wrapping(ENGLISH_HINT));
        assertEquals(List.of(), tight.groups(), "no room for labels");
        assertEquals(List.of(tight.timing().get(0).bottom() + DesignerLayout.SECTION, tight.font().bottom()
            + DesignerLayout.GAP), List.of(tight.font().y(), tight.smaller().y()),
            "the font under the effect's delay and speed, the letters' size under the font");
    }

    /**
     * The board's, the frame's and the redstone mode's buttons show their words beside their icons where the rail
     * names its tools, all or none, side by side in that order, the redstone button as wide as its widest mode's name;
     * elsewhere a button's side each.
     */
    @Test
    void theTopBarNamesTheBoardTheFrameAndTheModeWhereTheRailNamesItsTools() {
        for (Widths words : List.of(ENGLISH, GERMAN)) {
            DesignerLayout wide = DesignerLayout.fit(640, 360, words, wrapping(ENGLISH_HINT));
            assertEquals(List.of(ButtonFace.width(true, words.board()), ButtonFace.width(true, words.frame()),
                ButtonFace.width(true, words.mode())), List.of(wide.board().width(), wide.frame().width(),
                wide.redstone().width()), "all named");
            assertEquals(List.of(wide.board().right() + DesignerLayout.GAP, wide.frame().right() + DesignerLayout.GAP),
                List.of(wide.frame().x(), wide.redstone().x()), "side by side");
            assertTrue(wide.tools().get(0).width() > DesignerLayout.BUTTON, "as the rail is");
            DesignerLayout narrow = DesignerLayout.fit(480, 270, words, wrapping(ENGLISH_HINT));
            assertEquals(List.of(DesignerLayout.BUTTON, DesignerLayout.BUTTON, DesignerLayout.BUTTON),
                List.of(narrow.board().width(), narrow.frame().width(), narrow.redstone().width()), "none named");
        }
    }

    @Test
    void aHintCentersOnDonesLabelTheTraysEndLevelAndThePaletteCentersInItsColumn() {
        DesignerLayout layout = DesignerLayout.fit(427, 240, ENGLISH, wrapping(ENGLISH_HINT));
        assertEquals(2, layout.statusRows(), "English's longest hint wraps once");
        assertEquals(layout.done().y() + (DesignerLayout.BUTTON - 9) / 2, layout.hintTop(1),
            "a line level with Done's label");
        assertEquals(layout.done().y(), layout.hintTop(2), "two lines as high as Done");
        List<Box> trays = layout.trays();
        assertEquals(trays.get(3).bottom(), trays.get(4).bottom(), "the rail's tray and the inspector's end level");
        assertEquals(List.of(), layout.groups(), "no room for the groups' labels with the font's row");
        assertEquals(14, layout.swatch(), "the swatches keeping the room the labels would take");
        assertEquals(layout.palette().x() - layout.strokes().get(0).x(),
            layout.strokes().get(2).right() - layout.palette().right(), "the palette centered over its column");
    }

    @Test
    void onAWideScreenTheRailShowsItsToolsNamesAndOnANarrowOneTheirIconsAlone() {
        DesignerLayout wide = DesignerLayout.fit(DesignerLayout.NAMED_RAIL, 360, GERMAN, wrapping(GERMAN_HINT));
        int named = ButtonFace.width(true, GERMAN.rail());
        assertEquals(named, wide.tools().get(0).width(), "a tool's icon and name");
        assertEquals(named, wide.clear().width(), "and Clear's");
        DesignerLayout narrow = DesignerLayout.fit(DesignerLayout.NAMED_RAIL - 1, 360, GERMAN, wrapping(GERMAN_HINT));
        assertEquals(DesignerLayout.BUTTON, narrow.tools().get(0).width(), "the icon alone");
        assertEquals(wide.room().x() - narrow.room().x(), named - DesignerLayout.BUTTON, "the stage giving way");
    }

    /**
     * The effect's delay and speed stand on a row under it, the two as wide as it, where the column holds that row with
     * the smallest swatches, from 250 high, the effect then named beside its icon; on a lower screen the three share a
     * row, each as wide as a thickness above, the effect's icon alone.
     */
    @Test
    void theDelayAndSpeedStandUnderTheEffectWhereTheColumnHasRoomElseBesideIt() {
        DesignerLayout roomy = DesignerLayout.fit(480, 250, GERMAN, wrapping(GERMAN_HINT));
        assertTrue(roomy.effectNamed());
        assertTrue(roomy.effect().width() >= ButtonFace.width(true, GERMAN.effect()),
            "Dauerlicht fits the effect button beside its icon");
        assertEquals(List.of(roomy.effect().bottom() + DesignerLayout.GAP, roomy.effect().x(), roomy.effect().right()),
            List.of(roomy.timing().get(0).y(), roomy.timing().get(0).x(), roomy.timing().get(1).right()),
            "the delay and the speed under the effect, as wide as it together");
        assertEquals(DesignerLayout.SMALLEST_SWATCH, roomy.swatch(), "the smallest swatches, holding that row");
        for (int[] screen : List.of(new int[] {480, 249}, new int[] {320, 240})) {
            DesignerLayout low = DesignerLayout.fit(screen[0], screen[1], GERMAN, wrapping(GERMAN_HINT));
            assertFalse(low.effectNamed(), screen[1] + " high");
            assertEquals(List.of(low.effect().y(), low.effect().y()), List.of(low.timing().get(0).y(),
                low.timing().get(1).y()), "beside the effect");
            assertEquals(low.strokes().stream().map(Box::width).toList(), List.of(low.effect().width(),
                low.timing().get(0).width(), low.timing().get(1).width()), "as wide as the thicknesses");
            assertTrue(low.effect().width() >= DesignerLayout.BUTTON, "an icon fits");
        }
    }

    @Test
    void theLabelsHaveRoomAndTheTitleLiesBetweenTheTrays() {
        DesignerLayout layout = DesignerLayout.fit(320, 240, GERMAN, wrapping(GERMAN_HINT));
        assertTrue(layout.cancel().width() >= GERMAN.cancel() + 8, "Abbrechen fits Cancel");
        assertTrue(layout.save().width() >= GERMAN.save() + 8, "Speichern fits Save");
        assertEquals(List.of(DesignerLayout.BUTTON, DesignerLayout.BUTTON), List.of(layout.smaller().width(),
            layout.smaller().height()), "the letters' buttons as high as the rest, their icons alone square");
        assertTrue(layout.titleFrom() > layout.redstone().right() && layout.titleTo() < layout.undo().x()
            && layout.titleFrom() < layout.titleTo(), "the title between the sign's tray and the history's");
        assertTrue(layout.statusRows() >= 2, "German's longest hint wraps");
    }

    @Test
    void theLibrarysTabsLieAlongTheStagesTopItsNameAndSaveUnderThemAndEachShelfUnderThose() {
        for (int[] screen : SCREENS) {
            tabbed(screen[0], screen[1], ENGLISH);
            tabbed(screen[0], screen[1], GERMAN);
        }
    }

    // The library's tabs, name, Save and shelves on a screen for labels so wide.
    private static void tabbed(int width, int height, Widths widths) {
        DesignerLayout layout = DesignerLayout.fit(width, height, widths, wrapping(GERMAN_HINT));
        String at = width + "x" + height + " " + widths.tab() + " ";
        Box room = layout.room();
        for (Box box : List.of(layout.templates(), layout.saved(), layout.templateShelf(), layout.name(), layout.save(),
            layout.shelf())) {
            assertTrue(box.x() >= room.x() && box.right() <= room.right() && box.y() >= room.y()
                && box.bottom() <= room.bottom(), at + box + " on the stage " + room);
        }
        assertEquals(layout.templates().y(), layout.saved().y(), at + "the tabs side by side");
        assertTrue(layout.templates().right() < layout.saved().x(), at + "Templates first");
        assertTrue(layout.templates().width() >= widths.tab() + 8, at + "each tab's label fits");
        assertEquals(layout.templates().width(), layout.saved().width(), at + "the tabs alike");
        assertTrue(layout.templateShelf().y() >= layout.saved().bottom(), at + "the templates under the tabs");
        assertTrue(layout.save().y() >= layout.saved().bottom(), at + "Save under the tabs");
        assertFalse(layout.name().overlaps(layout.save()), at + "the name beside Save");
        assertEquals(List.of(layout.save().y(), layout.save().height(), layout.name().right() + 4),
            List.of(layout.name().y(), layout.name().height(), layout.save().x()), at + "the name as high as Save, "
                + "Save 4 units after it");
        assertTrue(layout.name().width() <= 160, at + "the name no wider than a name needs");
        assertTrue(layout.name().width() >= 100, at + "room to type a name: " + layout.name());
        assertTrue(layout.shelf().y() >= layout.save().bottom(), at + "the saved designs under them");
        assertEquals(room.bottom(), layout.shelf().bottom(), at + "both shelves down to the stage's foot");
        assertEquals(room.bottom(), layout.templateShelf().bottom(), at);
    }
}
