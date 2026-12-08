package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.shapes.rules.Shape.Facing;
import java.util.ArrayList;
import java.util.List;

/**
 * Shapes filling boxes on a design's grid, as tubes in a look: each key point scaled from the shape's own grid into
 * the box and snapped to the grid's pixels, then mirrored or turned over as the shape follows the drag
 * ({@link Shape#facing}). A stroke the snapping leaves too few points for a tube, as one in a box too small for it,
 * is left out.
 */
public final class Shapes {
    private Shapes() {
    }

    /** A box on a design's grid, in pixels: from the corner a drag began at to the one it reached. */
    public record Box(int fromX, int fromY, int toX, int toY) {
        /** The box's left edge. */
        public int left() {
            return Math.min(fromX, toX);
        }

        /** The box's right edge. */
        public int right() {
            return Math.max(fromX, toX);
        }

        /** The box's bottom edge. */
        public int bottom() {
            return Math.min(fromY, toY);
        }

        /** The box's top edge. */
        public int top() {
            return Math.max(fromY, toY);
        }
    }

    /** The tubes a shape makes filling a box, in a color and thickness, steady: one for each stroke left in. */
    public static List<Tube> filled(Shape shape, Box box, int color, Thickness thickness) {
        List<Tube> tubes = new ArrayList<>();
        for (Shape.Stroke stroke : shape.strokes()) {
            List<Point> points = Tube.withoutRepeats(stroke.keys().stream().map(key -> placed(shape, box, key))
                .toList(), stroke.closed());
            if (points.size() >= (stroke.closed() ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS)) {
                tubes.add(new Tube(points, stroke.closed(), color, thickness, Effect.STEADY));
            }
        }
        return List.copyOf(tubes);
    }

    /**
     * The box a drag from a corner toward a place makes at the shape's own proportions, as Shift keeps them: as wide as
     * the drag went across, or as tall as it went up, whichever makes it larger, and no larger than the grid, so many
     * pixels across and up, has room for that way from the corner.
     */
    public static Box proportioned(Shape shape, int fromX, int fromY, int toX, int toY, int across, int up) {
        double aspect = (double) shape.width() / shape.height();
        double roomAcross = toX < fromX ? fromX : across - fromX;
        double roomUp = toY < fromY ? fromY : up - fromY;
        double wide = Math.min(Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY) * aspect),
            Math.min(roomAcross, roomUp * aspect));
        int boxAcross = (int) Math.round(wide);
        int boxUp = (int) Math.round(wide / aspect);
        return new Box(fromX, fromY, toX < fromX ? fromX - boxAcross : fromX + boxAcross,
            toY < fromY ? fromY - boxUp : fromY + boxUp);
    }

    /**
     * The box a shape fills in a grid so many pixels across and up, as a picture of it does: at the shape's own
     * proportions, as large as fits, in the middle, a pixel nearer the bottom left where the room left is odd.
     */
    public static Box centered(Shape shape, int across, int up) {
        double aspect = (double) shape.width() / shape.height();
        int boxAcross = (int) Math.round(Math.min(across, up * aspect));
        int boxUp = (int) Math.round(Math.min(up, across / aspect));
        int left = (across - boxAcross) / 2;
        int bottom = (up - boxUp) / 2;
        return new Box(left, bottom + boxUp, left + boxAcross, bottom);
    }

    // A key point's place in the box: scaled, snapped, then mirrored or turned over as the drag went.
    private static Point placed(Shape shape, Box box, Shape.Key key) {
        int x = scaled(key.x(), shape.width(), box.left(), box.right());
        int y = scaled(key.y(), shape.height(), box.bottom(), box.top());
        boolean mirrored = shape.facing() != Facing.UPRIGHT && box.toX() < box.fromX();
        boolean turned = shape.facing() == Facing.BOTH && box.toY() > box.fromY();
        int mirroredX = mirrored ? box.left() + box.right() - x : x;
        int turnedY = turned ? box.bottom() + box.top() - y : y;
        return key.sharp() ? Point.sharp(mirroredX, turnedY) : Point.smooth(mirroredX, turnedY);
    }

    // A place on a shape's grid, at so far of its whole, scaled between two edges and snapped to the nearer edge's
    // nearest pixel, a tie going to the edge: points either side of the middle stay as far from it, and a curve's
    // points halfway between pixels keep it full rather than drawing it in.
    private static int scaled(int at, int of, int low, int high) {
        return at * 2 <= of ? low + fromEdge(at, of, high - low) : high - fromEdge(of - at, of, high - low);
    }

    private static int fromEdge(int at, int of, int across) {
        return (int) Math.ceil((double) at * across / of - 0.5);
    }
}
