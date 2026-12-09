package dev.neonart.shapes.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The ready shapes: each written within its own grid and filling it, at most 8 tubes within a design's limits; each
 * fills a box edge to edge, the largest a sign has and one block, keeping every stroke; frames are closed loops; a
 * shape takes the look given; one that points a way is mirrored by a drag leftward, and a line or corner also turned
 * over by one upward, the rest standing upright; a stroke snapped to too few points is left out, symmetric shapes stay
 * symmetric once snapped, and Shift's box keeps a shape's proportions within the grid; a box is held a tube's reach
 * in from the grid's edges, and a click's box is a block across, centered on the grid.
 */
class ShapesTest {
    private static final int PINK = 0xFF2D95;
    // The largest box a sign has: eight blocks across and six up, the drag from the top left to the bottom right.
    private static final Box LARGEST = new Box(0, 96, 128, 0);

    @Test
    void everyShapeIsWrittenWithinItsOwnGridAndFillsIt() {
        for (Shape shape : Shape.values()) {
            List<Strokes.Key> keys = shape.strokes().stream().flatMap(stroke -> stroke.keys().stream()).toList();
            assertTrue(shape.strokes().size() <= 8, shape + " of " + shape.strokes().size() + " strokes");
            assertEquals(0, keys.stream().mapToInt(Strokes.Key::x).min().orElseThrow(), shape + "'s left");
            assertEquals(0, keys.stream().mapToInt(Strokes.Key::y).min().orElseThrow(), shape + "'s bottom");
            assertTrue(shape.width() > 0 && shape.height() > 0, shape + " of no breadth");
        }
    }

    @Test
    void everyShapeFillsTheLargestBoxEdgeToEdgeWithinTheLimits() {
        for (Shape shape : Shape.values()) {
            List<Tube> tubes = Shapes.filled(shape, LARGEST, PINK, Thickness.BOLD);
            List<Point> points = tubes.stream().flatMap(tube -> tube.points().stream()).toList();
            assertEquals(shape.strokes().size(), tubes.size(), shape + " lost a stroke");
            assertEquals(0, points.stream().mapToInt(Point::x).min().orElseThrow(), shape + "'s left");
            assertEquals(128, points.stream().mapToInt(Point::x).max().orElseThrow(), shape + "'s right");
            assertEquals(0, points.stream().mapToInt(Point::y).min().orElseThrow(), shape + "'s bottom");
            assertEquals(96, points.stream().mapToInt(Point::y).max().orElseThrow(), shape + "'s top");
            assertTrue(points.size() <= Limits.MAX_POINTS, shape + " of " + points.size() + " points");
            assertTrue(tubes.stream().allMatch(tube -> tube.fitsWithin(128, 96)), shape + " past the grid");
        }
    }

    @Test
    void everyShapeKeepsEveryStrokeInOneBlockAtItsOwnProportions() {
        for (Shape shape : Shape.values()) {
            Box box = Shapes.proportioned(shape, 0, 16, 16, 0, 16, 16, 0);
            assertEquals(shape.strokes().size(), Shapes.filled(shape, box, PINK, Thickness.REGULAR).size(),
                shape + " lost a stroke in " + box);
        }
    }

    @Test
    void framesAreClosedLoops() {
        for (Shape shape : Shape.values()) {
            if (shape.category() == Shape.Category.FRAMES) {
                assertTrue(Shapes.filled(shape, LARGEST, PINK, Thickness.REGULAR).stream().allMatch(Tube::closed),
                    shape + " is open");
            }
        }
    }

    @Test
    void aShapeTakesTheLookGiven() {
        for (Tube tube : Shapes.filled(Shape.SKULL, LARGEST, PINK, Thickness.THIN)) {
            assertEquals(PINK, tube.color());
            assertEquals(Thickness.THIN, tube.thickness());
            assertEquals(Effect.STEADY, tube.effect());
        }
    }

    @Test
    void aShapeThatPointsAWayDraggedLeftwardIsMirrored() {
        List<Tube> right = Shapes.filled(Shape.ARROW, new Box(0, 10, 16, 0), PINK, Thickness.REGULAR);
        List<Tube> left = Shapes.filled(Shape.ARROW, new Box(16, 10, 0, 0), PINK, Thickness.REGULAR);
        for (int tube = 0; tube < right.size(); tube++) {
            List<Point> points = right.get(tube).points();
            for (int point = 0; point < points.size(); point++) {
                assertEquals(16 - points.get(point).x(), left.get(tube).points().get(point).x());
                assertEquals(points.get(point).y(), left.get(tube).points().get(point).y());
            }
        }
        assertEquals(0, left.get(1).points().get(1).x(), "the arrow points left, its head's tip at the left");
    }

    @Test
    void aShapeThatPointsNoWayStandsUprightWhicheverWayTheDragWent() {
        List<Tube> placed = Shapes.filled(Shape.CHECK, new Box(0, 16, 16, 0), PINK, Thickness.REGULAR);
        for (Box box : List.of(new Box(16, 16, 0, 0), new Box(0, 0, 16, 16), new Box(16, 0, 0, 16))) {
            assertEquals(placed, Shapes.filled(Shape.CHECK, box, PINK, Thickness.REGULAR), "a check from " + box);
        }
    }

    @Test
    void aCornerBracketBeginsAtTheCornerTheDragBeganAt() {
        assertEquals(List.of(Point.sharp(16, 0), Point.sharp(16, 16), Point.sharp(0, 16)),
            Shapes.filled(Shape.CORNER_BRACKET, new Box(16, 16, 0, 0), PINK, Thickness.REGULAR).get(0).points(),
            "the top right, dragged from there");
        assertEquals(List.of(Point.sharp(0, 16), Point.sharp(0, 0), Point.sharp(16, 0)),
            Shapes.filled(Shape.CORNER_BRACKET, new Box(0, 0, 16, 16), PINK, Thickness.REGULAR).get(0).points(),
            "the bottom left, dragged from there");
    }

    @Test
    void onlyALineOrCornerTurnsOverForADragUpward() {
        List<Point> down = Shapes.filled(Shape.STRAIGHT_LINE, new Box(0, 16, 16, 0), PINK, Thickness.REGULAR).get(0)
            .points();
        List<Point> up = Shapes.filled(Shape.STRAIGHT_LINE, new Box(0, 0, 16, 16), PINK, Thickness.REGULAR).get(0)
            .points();
        assertEquals(List.of(Point.sharp(0, 16), Point.sharp(16, 0)), down, "from the top left down");
        assertEquals(List.of(Point.sharp(0, 0), Point.sharp(16, 16)), up, "from the bottom left up");
        assertEquals(Shapes.filled(Shape.HEART, new Box(0, 16, 16, 0), PINK, Thickness.REGULAR),
            Shapes.filled(Shape.HEART, new Box(0, 0, 16, 16), PINK, Thickness.REGULAR), "a heart stands upright");
    }

    @Test
    void aBoxIsHeldATubesReachInFromTheGridsEdges() {
        assertEquals(new Box(1, 15, 31, 1), new Box(0, 16, 32, 0).heldIn(32, 16, 1), "edge to edge, a pixel in");
        assertEquals(new Box(4, 12, 20, 4), new Box(4, 12, 20, 4).heldIn(32, 16, 1), "in already");
        assertEquals(new Box(0, 1, 1, 0), new Box(0, 1, 1, 0).heldIn(32, 16, 1), "as it was where that leaves no room");
    }

    @Test
    void aClicksBoxIsABlockAcrossAtTheShapesProportionsCenteredOnTheGrid() {
        assertEquals(new Box(8, 16, 24, 0), Shapes.around(Shape.CIRCLE, 16, 8, 16, 32, 16, 0), "centered on the click");
        assertEquals(new Box(0, 16, 16, 0), Shapes.around(Shape.CIRCLE, 2, 8, 16, 32, 16, 0), "moved back on the grid");
        Box banner = Shapes.around(Shape.BANNER, 16, 8, 16, 32, 16, 0);
        assertEquals(16, banner.right() - banner.left(), "a wide shape a block across");
        assertTrue(banner.top() - banner.bottom() < 16, "and less up");
    }

    /** Held a tube's reach in, a click's circle stays round rather than losing a pixel only where an edge is near. */
    @Test
    void aClicksBoxKeepsTheShapesProportionsInsideTheInset() {
        assertEquals(new Box(9, 15, 23, 1), Shapes.around(Shape.CIRCLE, 16, 8, 16, 32, 16, 1), "14 round, centered");
        assertEquals(new Box(1, 15, 15, 1), Shapes.around(Shape.CIRCLE, 2, 8, 16, 32, 16, 1), "moved back inside");
        Box held = Shapes.around(Shape.HEART, 16, 8, 16, 32, 16, 1);
        assertEquals(held, held.heldIn(32, 16, 1), "the grid's inset leaves it as it is");
    }

    @Test
    void aStrokeSnappedToTooFewPointsIsLeftOut() {
        assertEquals(List.of(), Shapes.filled(Shape.RECTANGLE, new Box(4, 16, 4, 0), PINK, Thickness.REGULAR),
            "a rectangle of no width");
        assertEquals(List.of(Point.sharp(4, 16), Point.sharp(4, 0)),
            Shapes.filled(Shape.STRAIGHT_LINE, new Box(4, 16, 4, 0), PINK, Thickness.REGULAR).get(0).points(),
            "a line of no width, upright");
        assertEquals(2, Shapes.filled(Shape.SMILEY, new Box(0, 2, 32, 0), PINK, Thickness.REGULAR).size(),
            "a smiley too low for its eyes keeps its face and smile");
    }

    /** Even boxes only: in an odd one a point at the shape's middle falls between pixels, and no snapping helps. */
    @Test
    void symmetricShapesStaySymmetricOnceSnapped() {
        for (Shape shape : List.of(Shape.CIRCLE, Shape.HEART)) {
            for (int side : new int[] {8, 12, 16, 20}) {
                assertEquals(placesOf(shape, side, false), placesOf(shape, side, true), shape + " " + side + " across");
            }
        }
    }

    // The places of a shape's first stroke's points in a square box so many pixels across, or their mirror images.
    private static Set<List<Integer>> placesOf(Shape shape, int side, boolean mirrored) {
        return Shapes.filled(shape, new Box(0, side, side, 0), PINK, Thickness.REGULAR).get(0).points().stream()
            .map(point -> List.of(mirrored ? side - point.x() : point.x(), point.y())).collect(Collectors.toSet());
    }

    @Test
    void aShapeCenteredIsAsLargeAsFitsAtItsProportionsInTheMiddle() {
        assertEquals(new Box(0, 16, 16, 0), Shapes.centered(Shape.HEART, 16, 16), "a square shape, the whole grid");
        assertEquals(new Box(0, 10, 16, 5), Shapes.centered(Shape.BANNER, 16, 16), "a wide one, nearer the bottom");
        assertEquals(new Box(1, 16, 15, 0), Shapes.centered(Shape.COCKTAIL_GLASS, 16, 16), "a tall one, 14 across");
        assertEquals(new Box(8, 16, 24, 0), Shapes.centered(Shape.HEART, 32, 16), "in the middle of a wide grid");
    }

    @Test
    void shiftsBoxKeepsTheShapesProportionsWithinTheGrid() {
        assertEquals(new Box(0, 0, 12, 12), Shapes.proportioned(Shape.HEART, 0, 0, 12, 4, 128, 96, 0),
            "as wide as the drag went across");
        assertEquals(new Box(64, 48, 36, 20), Shapes.proportioned(Shape.HEART, 64, 48, 60, 20, 128, 96, 0),
            "as tall as it went down, leftward");
        assertEquals(new Box(0, 0, 30, 10), Shapes.proportioned(Shape.BANNER, 0, 0, 30, 4, 128, 96, 0),
            "a banner three times as wide as high");
        assertEquals(new Box(120, 0, 128, 8), Shapes.proportioned(Shape.HEART, 120, 0, 128, 40, 128, 96, 0),
            "no wider than the grid's room");
    }

    @Test
    void shiftsBoxIsHeldInsideTheInsetCornerAndAllStillAtTheShapesProportions() {
        assertEquals(new Box(1, 15, 15, 1), Shapes.proportioned(Shape.CIRCLE, 0, 16, 16, 0, 16, 16, 1),
            "pressed on the corner, dragged past the other: round, a pixel in all round");
        Box heart = Shapes.proportioned(Shape.HEART, 0, 16, 16, 0, 16, 16, 1);
        assertEquals(heart, heart.heldIn(16, 16, 1), "the grid's inset leaves it as it is");
        assertEquals(new Box(4, 4, 16, 16), Shapes.proportioned(Shape.HEART, 4, 4, 16, 8, 128, 96, 1),
            "away from the edges, as with no inset");
    }
}
