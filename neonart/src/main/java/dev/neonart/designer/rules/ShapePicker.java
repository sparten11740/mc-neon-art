package dev.neonart.designer.rules;

import dev.neonart.shapes.rules.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * The designer's shapes panel: every ready shape a square cell, {@link #ACROSS} to a row in the shapes' order, each of
 * their groups beginning a row of its own, frames first; from its top left corner, on the screen.
 */
public record ShapePicker(int left, int top, int cell) {
    /** The cells to a row. */
    public static final int ACROSS = 8;
    // The shapes in their cells, row by row, a group's last row filled out with none.
    private static final List<Shape> CELLS = laidOut();

    private static List<Shape> laidOut() {
        List<Shape> cells = new ArrayList<>();
        for (Shape.Category category : Shape.Category.values()) {
            cells.addAll(Collections.nCopies((ACROSS - cells.size() % ACROSS) % ACROSS, null));
            Arrays.stream(Shape.values()).filter(shape -> shape.category() == category).forEach(cells::add);
        }
        return cells;
    }

    /**
     * The panel in a room on the screen, against its top right corner, its cells as large as the room fits, up to the
     * largest given.
     */
    public static ShapePicker fit(int left, int top, int right, int bottom, int largest) {
        int cell = Math.min(largest, Math.min((right - left) / ACROSS, (bottom - top) / rows()));
        return new ShapePicker(right - ACROSS * cell, top, cell);
    }

    /** How many rows the panel has. */
    public static int rows() {
        return (CELLS.size() + ACROSS - 1) / ACROSS;
    }

    /** How wide it is on the screen. */
    public int width() {
        return ACROSS * cell;
    }

    /** How high it is on the screen. */
    public int height() {
        return rows() * cell;
    }

    /** Whether a place on the screen lies on the panel. */
    public boolean contains(double screenX, double screenY) {
        return screenX >= left && screenX < left + width() && screenY >= top && screenY < top + height();
    }

    /** The shape in the cell at a place on the screen; none off the panel, or in a cell a group left empty. */
    public Optional<Shape> shapeAt(double screenX, double screenY) {
        if (!contains(screenX, screenY)) {
            return Optional.empty();
        }
        int index = (int) ((screenY - top) / cell) * ACROSS + (int) ((screenX - left) / cell);
        return index < CELLS.size() ? Optional.ofNullable(CELLS.get(index)) : Optional.empty();
    }

    /** The left of a shape's cell on the screen. */
    public int cellLeft(Shape shape) {
        return left + CELLS.indexOf(shape) % ACROSS * cell;
    }

    /** The top of a shape's cell on the screen. */
    public int cellTop(Shape shape) {
        return top + CELLS.indexOf(shape) / ACROSS * cell;
    }
}
