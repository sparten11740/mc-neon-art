package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.designer.rules.DesignerLayout.Box;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A menu of a control's settings: a column of buttons in a frame reaching three round them, under its button or to its
 * left, clear of the button's focus ring a unit round it, held within a box: the screen within its edge, or a stage.
 */
class MenuTest {
    // A screen of 427 by 240 within its edge of six.
    private static final Box SCREEN = new Box(6, 6, 415, 228);

    @Test
    void underItsButtonFromItsLeftClearOfItsFocusRing() {
        Box button = new Box(66, 6, 20, 20);
        Menu menu = Menu.below(button, 100, 3, SCREEN);
        assertEquals(new Box(66, 32, 100, 20), menu.options().get(0));
        assertEquals(new Box(66, 76, 100, 20), menu.options().get(2), "a gap of two between options");
        assertEquals(new Box(63, 29, 106, 70), menu.frame());
        assertTrue(menu.frame().y() > button.bottom(), "clear of the ring along the button's foot");
        assertEquals(318, Menu.below(new Box(400, 6, 20, 20), 100, 3, SCREEN).options().get(0).x(),
            "held off the screen's right edge");
    }

    /**
     * Nine options under their button in a stage too low for one column of them stand in two, the first of five and the
     * second of four, down each in turn, every one within the stage; in a stage high enough, in one.
     */
    @Test
    void underItsButtonInAsFewColumnsAsTheStageHolds() {
        Box button = new Box(66, 6, 20, 20);
        Box low = new Box(29, 26, 212, 175);
        Menu two = Menu.belowInColumns(button, 80, 9, low);
        assertEquals(List.of(new Box(66, 32, 80, 20), new Box(66, 120, 80, 20), new Box(148, 32, 80, 20),
            new Box(148, 98, 80, 20)), List.of(two.options().get(0), two.options().get(4), two.options().get(5),
            two.options().get(8)));
        assertEquals(new Box(63, 29, 168, 114), two.frame());
        assertTrue(two.options().stream().allMatch(option -> option.x() >= low.x() && option.right() <= low.right()
            && option.y() >= low.y() && option.bottom() <= low.bottom()), "within the stage");
        Menu one = Menu.belowInColumns(button, 80, 9, new Box(29, 26, 212, 300));
        assertTrue(one.options().stream().allMatch(option -> option.x() == 66), "one column");
        assertEquals(Menu.below(button, 80, 9, new Box(29, 26, 212, 300)), one);
    }

    @Test
    void toItsButtonsLeftHeldOffTheFootOfTheScreenOrTheStage() {
        Box button = new Box(351, 160, 70, 20);
        Menu menu = Menu.beside(button, 60, 6, SCREEN);
        assertEquals(285, menu.options().get(0).x());
        assertTrue(menu.frame().right() < button.x() - 1, "clear of the ring along the button's left");
        assertEquals(240 - DesignerLayout.PAD, menu.frame().bottom(), "raised to keep off the foot");
        assertEquals(new Box(282, 98, 66, 136), menu.frame());
        assertEquals(new Box(285, 161, 60, 20), Menu.beside(new Box(351, 161, 70, 20), 60, 3, SCREEN).options()
            .get(0), "level with its button where there is room");
        Box stage = new Box(35, 31, 312, 180);
        assertEquals(new Box(281, 75, 66, 136), Menu.beside(button, 60, 6, stage).frame(),
            "within the stage, off its foot and its right");
    }

    /**
     * Under its button with room at its options' left for a picture: the frame reaching round both from under the
     * button's left, as high as the taller, and held within a 320-wide screen by moving left as a whole.
     */
    @Test
    void underItsButtonWithRoomAtItsOptionsLeft() {
        Box button = new Box(150, 6, 20, 20);
        Menu menu = Menu.belowBeside(button, 70, 6, 118, 114, SCREEN);
        assertEquals(new Box(268, 32, 70, 20), menu.options().get(0));
        assertEquals(new Box(147, 29, 194, 136), menu.frame());
        assertEquals(button.x(), menu.frame().x() + Menu.REACH, "the room starts under the button's left");
        assertEquals(120, Menu.belowBeside(button, 70, 2, 118, 114, SCREEN).frame().height(),
            "as high as the room where the options are fewer");
        Box narrow = new Box(6, 6, 308, 228);
        Menu held = Menu.belowBeside(button, 70, 6, 118, 114, narrow);
        assertEquals(narrow.right(), held.frame().right(), "held off a 320-wide screen's right edge");
        assertEquals(held.options().get(0).x() - 118 - Menu.REACH, held.frame().x(), "the room moved with it");
    }

    @Test
    void atAPlaceFromItsFrameTopLeftHeldWithinTheStage() {
        Menu menu = Menu.at(100, 50, 80, 5, SCREEN);
        assertEquals(new Box(100, 50, 86, 114), menu.frame());
        assertEquals(new Box(103, 53, 80, 20), menu.options().get(0));
        Box stage = new Box(35, 31, 312, 180);
        assertEquals(new Box(261, 97, 86, 114), Menu.at(300, 200, 80, 5, stage).frame(),
            "near the stage's foot and right: raised and moved left to keep within it");
    }

    /** The keyboard's focus steps among the live options alone, round the ends, never off the menu. */
    @Test
    void theFocusStepsAmongTheLiveOptionsRoundTheEnds() {
        List<Boolean> live = List.of(false, true, true, false, false);
        assertEquals(1, Menu.stepped(live, -1, false), "from none, on to the first live");
        assertEquals(2, Menu.stepped(live, -1, true), "from none, back to the last live");
        assertEquals(2, Menu.stepped(live, 1, false));
        assertEquals(1, Menu.stepped(live, 2, false), "on past the greyed at the end, round to the first live");
        assertEquals(2, Menu.stepped(live, 1, true), "back past the greyed at the start, round to the last live");
        assertEquals(2, Menu.stepped(List.of(false, false, true), 2, false), "a lone live one stays");
        assertEquals(-1, Menu.stepped(List.of(false, false), -1, false), "none live");
    }

    @Test
    void aPlaceIsOnTheMenuWithinItsFrame() {
        Menu menu = Menu.below(new Box(66, 6, 20, 20), 100, 3, SCREEN);
        assertTrue(menu.contains(63, 29));
        assertFalse(menu.contains(169, 50), "past its right");
        assertFalse(menu.contains(70, 28), "above it");
    }
}
