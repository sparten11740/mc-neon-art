package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;

/**
 * The shapes panel's pictures: every ready shape at one block, as large as fits at its own proportions and centered,
 * in a look, painted by {@link Raster} as a sign shows it and laid side by side, {@link #ACROSS} to a row in the
 * shapes' order, as one picture for one texture.
 */
public final class ShapeIcons implements Picture {
    /** A shape's picture's side, in texels: one block's. */
    public static final int SIDE = Limits.PIXELS * Raster.SCALE;
    /** The pictures to a row. */
    public static final int ACROSS = 8;
    private static final int ROWS = (Shape.values().length + ACROSS - 1) / ACROSS;
    private final int[] pixels = new int[ACROSS * SIDE * ROWS * SIDE];

    private ShapeIcons(int color, Thickness thickness) {
        for (Shape shape : Shape.values()) {
            int[] icon = Raster.of(icon(shape, color, thickness)).pixels();
            for (int y = 0; y < SIDE; y++) {
                System.arraycopy(icon, y * SIDE, pixels, (v(shape) + y) * width() + u(shape), SIDE);
            }
        }
    }

    /** Every shape's picture in a look: its tubes' color and thickness. */
    public static ShapeIcons of(int color, Thickness thickness) {
        return new ShapeIcons(color, thickness);
    }

    /** The design a shape's picture shows: the shape at one block, as large as fits and centered, in a look. */
    public static Design icon(Shape shape, int color, Thickness thickness) {
        Shapes.Box box = Shapes.centered(shape, Limits.PIXELS, Limits.PIXELS);
        return Design.blank(1, 1).withTubes(Shapes.filled(shape, box, color, thickness));
    }

    /** The left of a shape's picture, in texels. */
    public static int u(Shape shape) {
        return shape.ordinal() % ACROSS * SIDE;
    }

    /** The top of a shape's picture, in texels. */
    public static int v(Shape shape) {
        return shape.ordinal() / ACROSS * SIDE;
    }

    @Override
    public int width() {
        return ACROSS * SIDE;
    }

    @Override
    public int height() {
        return ROWS * SIDE;
    }

    @Override
    public int[] pixels() {
        return pixels;
    }
}
