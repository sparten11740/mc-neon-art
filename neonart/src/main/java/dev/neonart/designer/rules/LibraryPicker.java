package dev.neonart.designer.rules;

import java.util.OptionalInt;

/**
 * The designer's library panel: every design kept, the examples first, a square cell each for its picture with its
 * name under it, {@link #ACROSS} to a row; scrolled by rows where they are more than the room shows. From its top left
 * corner, on the screen.
 */
public record LibraryPicker(int left, int top, int cell, int count, int scroll, int rowsShown) {
    /** The cells to a row. */
    public static final int ACROSS = 4;
    /** The height of the line under a cell for its name, in the screen's units. */
    public static final int NAME = 10;

    /**
     * The panel of so many designs in a room on the screen, against its top right corner, its cells as large as a row
     * of them fits, up to the largest given, as many rows shown as fit, at least one, scrolled so many rows down, held
     * to the rows there are.
     */
    public static LibraryPicker fit(int left, int top, int right, int bottom, int largest, int count, int scroll) {
        int cell = Math.max(1, Math.min(largest, (right - left) / ACROSS));
        int shown = Math.max(1, (bottom - top) / (cell + NAME));
        int rows = (count + ACROSS - 1) / ACROSS;
        return new LibraryPicker(right - ACROSS * cell, top, cell, count, Math.clamp(scroll, 0, Math.max(0,
            rows - shown)), shown);
    }

    /** The same panel scrolled so many rows further down, or up for fewer than none, held to the rows there are. */
    public LibraryPicker scrolled(int rows) {
        int all = (count + ACROSS - 1) / ACROSS;
        return new LibraryPicker(left, top, cell, count, Math.clamp(scroll + rows, 0, Math.max(0, all - rowsShown)),
            rowsShown);
    }

    /** How wide it is on the screen. */
    public int width() {
        return ACROSS * cell;
    }

    /** How high it is on the screen: the rows it shows, each a cell and its name. */
    public int height() {
        return rowsShown * (cell + NAME);
    }

    /** Whether a place on the screen lies on the panel. */
    public boolean contains(double screenX, double screenY) {
        return screenX >= left && screenX < left + width() && screenY >= top && screenY < top + height();
    }

    /** Whether a design, by its place among them, is in a row shown. */
    public boolean shown(int index) {
        int row = index / ACROSS - scroll;
        return index >= 0 && index < count && row >= 0 && row < rowsShown;
    }

    /** The design, by its place among them, whose cell or name is at a place on the screen; none off them. */
    public OptionalInt entryAt(double screenX, double screenY) {
        if (!contains(screenX, screenY)) {
            return OptionalInt.empty();
        }
        int index = ((int) ((screenY - top) / (cell + NAME)) + scroll) * ACROSS + (int) ((screenX - left) / cell);
        return index < count ? OptionalInt.of(index) : OptionalInt.empty();
    }

    /** The left of a design's cell on the screen, by its place among them. */
    public int cellLeft(int index) {
        return left + index % ACROSS * cell;
    }

    /** The top of a design's cell on the screen, by its place among them, as scrolled. */
    public int cellTop(int index) {
        return top + (index / ACROSS - scroll) * (cell + NAME);
    }
}
