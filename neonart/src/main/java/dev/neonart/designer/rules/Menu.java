package dev.neonart.designer.rules;

import dev.neonart.designer.rules.DesignerLayout.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * A menu of a control's settings, opened from its button over what lies beside it, or of what can be done to tubes,
 * opened at a place, as a popup: a column of buttons as high as the designer's, in a frame reaching round them as far
 * as a selected one's glow and a unit more; under its button or to its left, clear of the button's focus ring, or from
 * the place, and held within a box, as the stage it opens over, so it covers nothing beyond.
 */
public record Menu(Box frame, List<Box> options) {
    /** How far the frame reaches round the options: a selected one's glow and a unit more. */
    public static final int REACH = 3;
    // The room kept from the menu's button: its focus ring's unit and the gap between controls.
    private static final int OFF = DesignerLayout.GAP + 1;

    /** A menu of so many options so wide under its button, from its left, held within a box. */
    public static Menu below(Box button, int width, int count, Box within) {
        return held(button.x(), button.bottom() + OFF + REACH, width, count, within);
    }

    /**
     * A menu of so many options so wide under its button, with room kept at its options' left inside its frame, so
     * many units across and up, for a picture of what they set: the frame reaching round both, from under the button's
     * left, held within a box.
     */
    public static Menu belowBeside(Box button, int width, int count, int roomAcross, int roomUp, Box within) {
        int high = Math.max(height(count), roomUp);
        int left = Math.max(within.x() + REACH + roomAcross, Math.min(button.x() + roomAcross,
            within.right() - REACH - width));
        int top = Math.max(within.y() + REACH, Math.min(button.bottom() + OFF + REACH, within.bottom() - REACH - high));
        Menu options = of(left, top, width, count);
        Box frame = options.frame();
        return new Menu(new Box(frame.x() - roomAcross, frame.y(), frame.width() + roomAcross, high + 2 * REACH),
            options.options());
    }

    /**
     * A menu of so many options so wide under its button, from its left, in as few columns as keep it within a box's
     * foot, each column filled before the next and the last no longer than the others, held within the box: the
     * options' order runs down each column, so the keyboard's Up and Down still step through them in turn.
     */
    public static Menu belowInColumns(Box button, int width, int count, Box within) {
        int room = within.bottom() - REACH - (button.bottom() + OFF + REACH);
        int most = Math.max(1, Math.min(count, (room + DesignerLayout.GAP) / (DesignerLayout.BUTTON
            + DesignerLayout.GAP)));
        int columns = (count + most - 1) / most;
        int rows = (count + columns - 1) / columns;
        int across = columns * width + (columns - 1) * DesignerLayout.GAP;
        int left = Math.max(within.x() + REACH, Math.min(button.x(), within.right() - REACH - across));
        int top = Math.max(within.y() + REACH, Math.min(button.bottom() + OFF + REACH,
            within.bottom() - REACH - height(rows)));
        List<Box> options = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            options.add(new Box(left + i / rows * (width + DesignerLayout.GAP),
                top + i % rows * (DesignerLayout.BUTTON + DesignerLayout.GAP), width, DesignerLayout.BUTTON));
        }
        return new Menu(new Box(left - REACH, top - REACH, across + 2 * REACH, height(rows) + 2 * REACH),
            List.copyOf(options));
    }

    /** A menu of so many options so wide to its button's left, from its top, held within a box. */
    public static Menu beside(Box button, int width, int count, Box within) {
        return held(button.x() - OFF - REACH - width, button.y(), width, count, within);
    }

    /**
     * A menu of so many options so wide at a place on the screen, as a right click opens one: its frame's top left
     * there, held within a box, so its foot and right keep within it, then its left and top.
     */
    public static Menu at(int x, int y, int width, int count, Box within) {
        return held(x + REACH, y + REACH, width, count, within);
    }

    /** Whether a place on the screen lies within the menu's frame. */
    public boolean contains(double screenX, double screenY) {
        return screenX >= frame.x() && screenX < frame.right() && screenY >= frame.y() && screenY < frame.bottom();
    }

    /**
     * The option the keyboard's focus steps to from one, by its place among the options (-1 for none), on to the next
     * live one or back to the one before, round from the last to the first: the focus stays among the menu's live
     * options, skipping the greyed. From none, on is the first live option and back the last. -1 where none is live.
     */
    public static int stepped(List<Boolean> live, int from, boolean back) {
        int count = live.size();
        int step = back ? count - 1 : 1;
        int at = from < 0 ? (back ? 0 : count - 1) : from;
        for (int i = 0; i < count; i++) {
            at = (at + step) % count;
            if (live.get(at)) {
                return at;
            }
        }
        return -1;
    }

    // How high a column of so many options stands.
    private static int height(int count) {
        return count * DesignerLayout.BUTTON + (count - 1) * DesignerLayout.GAP;
    }

    // The menu of so many options so wide from their top left as near a place as keeps the frame within a box, its
    // right and foot first, then its left and top.
    private static Menu held(int x, int y, int width, int count, Box within) {
        int left = Math.max(within.x() + REACH, Math.min(x, within.right() - REACH - width));
        int top = Math.max(within.y() + REACH, Math.min(y, within.bottom() - REACH - height(count)));
        return of(left, top, width, count);
    }

    // The menu of so many options so wide from their top left.
    private static Menu of(int x, int y, int width, int count) {
        List<Box> options = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            options.add(new Box(x, y + i * (DesignerLayout.BUTTON + DesignerLayout.GAP), width, DesignerLayout.BUTTON));
        }
        return new Menu(new Box(x - REACH, y - REACH, width + 2 * REACH, height(count) + 2 * REACH),
            List.copyOf(options));
    }
}
