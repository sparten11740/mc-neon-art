package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.shapes.rules.Shape;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The shapes panel: every shape in a cell of its own, eight to a row, each group beginning a row; the cell under the
 * mouse its shape, an empty one or a place off the panel none; fitted against a room's top right, its cells as large as
 * the room fits up to the largest.
 */
class ShapePickerTest {
    private final ShapePicker picker = new ShapePicker(100, 50, 10);

    @Test
    void eachGroupBeginsARowOfItsOwnInTheShapesOrder() {
        assertEquals(Optional.of(Shape.RECTANGLE), picker.shapeAt(105, 55));
        assertEquals(Optional.of(Shape.SPEECH_BUBBLE), picker.shapeAt(115, 65), "the tenth frame, on the second row");
        assertEquals(Optional.of(Shape.HEART), picker.shapeAt(105, 75), "the symbols from the third");
        assertEquals(Optional.of(Shape.SKULL), picker.shapeAt(125, 105), "the last symbol, on the sixth");
        assertEquals(Optional.of(Shape.STRAIGHT_LINE), picker.shapeAt(105, 115), "the lines on the seventh");
        assertEquals(7, ShapePicker.rows());
    }

    @Test
    void everyShapeIsInTheCellItSays() {
        for (Shape shape : Shape.values()) {
            assertEquals(Optional.of(shape), picker.shapeAt(picker.cellLeft(shape) + 5, picker.cellTop(shape) + 5),
                shape.name());
        }
        assertEquals(Shape.values().length, Arrays.stream(Shape.values()).map(shape -> picker.cellLeft(shape) * 1000
            + picker.cellTop(shape)).distinct().count(), "no two in a cell");
    }

    @Test
    void anEmptyCellOrAPlaceOffThePanelIsNone() {
        assertEquals(Optional.empty(), picker.shapeAt(125, 65), "after the frames");
        assertEquals(Optional.empty(), picker.shapeAt(179, 119), "after the lines");
        assertEquals(Optional.empty(), picker.shapeAt(99, 55));
        assertEquals(Optional.empty(), picker.shapeAt(180, 55));
        assertEquals(Optional.empty(), picker.shapeAt(105, 120));
    }

    @Test
    void itFitsARoomAgainstItsTopRightWithCellsAsLargeAsFit() {
        assertEquals(new ShapePicker(208, 32, 24), ShapePicker.fit(0, 32, 400, 400, 24), "the largest, room to spare");
        assertEquals(new ShapePicker(240, 32, 20), ShapePicker.fit(0, 32, 400, 172, 24), "as high as the room");
        assertEquals(new ShapePicker(86, 32, 17), ShapePicker.fit(80, 32, 222, 400, 24), "as wide as the room");
    }
}
