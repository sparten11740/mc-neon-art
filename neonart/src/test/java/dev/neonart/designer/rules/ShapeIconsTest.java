package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Thickness;
import dev.neonart.shapes.rules.Shape;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * The shapes panel's pictures: every shape at one block in the look given, centered at its own proportions, painted as
 * the designer paints a design, eight to a row in one picture, each where u and v say.
 */
class ShapeIconsTest {
    private static final int BLUE = 0x2D6BFF;

    @Test
    void everyShapesPictureIsItsDesignPaintedWhereUAndVSay() {
        ShapeIcons icons = ShapeIcons.of(BLUE, Thickness.THIN);
        assertEquals(8 * 64, icons.width());
        assertEquals(6 * 64, icons.height(), "41 shapes, eight to a row");
        for (Shape shape : Shape.values()) {
            int[] painted = Raster.of(ShapeIcons.icon(shape, BLUE, Thickness.THIN)).pixels();
            int[] cut = new int[ShapeIcons.SIDE * ShapeIcons.SIDE];
            for (int y = 0; y < ShapeIcons.SIDE; y++) {
                System.arraycopy(icons.pixels(), (ShapeIcons.v(shape) + y) * icons.width() + ShapeIcons.u(shape), cut,
                    y * ShapeIcons.SIDE, ShapeIcons.SIDE);
            }
            assertArrayEquals(painted, cut, shape.name());
        }
    }

    @Test
    void aShapesPictureIsTheShapeAtOneBlockInTheLookCentered() {
        Design banner = ShapeIcons.icon(Shape.BANNER, BLUE, Thickness.BOLD);
        assertEquals(1, banner.width());
        assertEquals(1, banner.height());
        assertTrue(banner.tubes().stream().allMatch(tube -> tube.color() == BLUE
            && tube.thickness() == Thickness.BOLD));
        int[] ys = banner.tubes().stream().flatMap(tube -> tube.points().stream()).mapToInt(point -> point.y())
            .sorted().toArray();
        assertEquals(5, ys[0], "a banner three times as wide as high, five pixels high in the middle");
        assertEquals(10, ys[ys.length - 1]);
        assertEquals(Arrays.stream(Shape.values()).mapToInt(shape -> shape.strokes().size()).sum(),
            Arrays.stream(Shape.values()).mapToInt(shape -> ShapeIcons.icon(shape, BLUE, Thickness.THIN).tubes()
                .size()).sum(), "no stroke lost at one block");
    }
}
