package dev.neonart.designer.rules;

import dev.neonart.design.rules.Limits;
import java.util.Optional;

/**
 * The designer's size picker, as a word processor picks a table's: a grid of {@link Limits#MAX_WIDTH} cells across
 * and {@link Limits#MAX_HEIGHT} down, from its top left corner, each standing for one block; the cell under the mouse
 * picks the size from the corner to it, where a sign may be that size.
 */
public record SizePicker(int left, int top, int cell) {
    /** A design's size, in blocks. */
    public record Size(int width, int height) {
        /** Whether the cell so many across and down from the corner, counted from 0, lies within the size. */
        public boolean covers(int across, int down) {
            return across < width && down < height;
        }
    }

    /**
     * How a cell shows: within the design's current size, lit; else within the size under the mouse, which a click
     * would pick, hovered; else open to pick, or too large for a sign. The current size wins where both cover it.
     */
    public enum Look {
        CURRENT, HOVERED, OPEN, TOO_LARGE
    }

    /** How the cell so many across and down from the corner, counted from 0, shows: as {@link Look} has it. */
    public static Look look(int across, int down, Size current, Optional<Size> hovered) {
        if (current.covers(across, down)) {
            return Look.CURRENT;
        }
        if (hovered.filter(size -> size.covers(across, down)).isPresent()) {
            return Look.HOVERED;
        }
        return Limits.sizeFits(across + 1, down + 1) ? Look.OPEN : Look.TOO_LARGE;
    }

    /** How wide it is on the screen. */
    public int width() {
        return Limits.MAX_WIDTH * cell;
    }

    /** How high it is on the screen. */
    public int height() {
        return Limits.MAX_HEIGHT * cell;
    }

    /** Whether a place on the screen lies on the picker. */
    public boolean contains(double screenX, double screenY) {
        return screenX >= left && screenX < left + width() && screenY >= top && screenY < top + height();
    }

    /** The size the cell at a place on the screen picks; none off the picker, or past the most blocks a sign has. */
    public Optional<Size> sizeAt(double screenX, double screenY) {
        if (!contains(screenX, screenY)) {
            return Optional.empty();
        }
        int width = (int) ((screenX - left) / cell) + 1;
        int height = (int) ((screenY - top) / cell) + 1;
        return Limits.sizeFits(width, height) ? Optional.of(new Size(width, height)) : Optional.empty();
    }
}
