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
