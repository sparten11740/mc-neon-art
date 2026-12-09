package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.shapes.rules.Shape.Facing;
import dev.neonart.shapes.rules.Strokes.Key;
import java.util.List;

/**
 * Shapes filling boxes on a design's grid, as tubes in a look: each key point scaled from the shape's own grid into
 * the box and snapped to the grid's pixels, then mirrored or turned over as the shape follows the drag
 * ({@link Shape#facing}), as {@link Strokes#placed} makes them: a stroke in a box too small for it is left out.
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

        /**
         * The box held an inset in from the edges of a grid so many pixels across and up, so no tube along its sides
         * is cut by an edge: each corner kept that far in, across where the grid is wider than twice the inset, and up
         * where it is higher; the box as it was where that would leave no room between its sides.
         */
        public Box heldIn(int across, int up, int inset) {
            Box held = new Box(held(fromX, across, inset), held(fromY, up, inset), held(toX, across, inset),
                held(toY, up, inset));
            boolean squashed = held.fromX == held.toX && fromX != toX || held.fromY == held.toY && fromY != toY;
            return squashed ? this : held;
        }

        // A place kept an inset in from 0 and from the most, where there is room for it.
        private static int held(int at, int most, int inset) {
            int margin = margin(most, inset);
            return Math.max(margin, Math.min(most - margin, at));
        }
    }

    /** The tubes a shape makes filling a box, in a color and thickness, steady: one for each stroke left in. */
    public static List<Tube> filled(Shape shape, Box box, int color, Thickness thickness) {
        return Strokes.placed(shape.strokes(), key -> placed(shape, box, key), color, thickness);
    }

    /**
     * The box a drag from a corner toward a place makes at the shape's own proportions, as Shift keeps them, held an
     * inset in from the grid's edges as {@link Box#heldIn} holds a box, the corner with it: as wide as the drag went
     * across, or as tall as it went up, whichever makes it larger, and no larger than the grid, so many pixels across
     * and up, has room for that way from the corner inside the inset.
     */
    public static Box proportioned(Shape shape, int fromX, int fromY, int toX, int toY, int across, int up,
        int inset) {
        int inX = margin(across, inset);
        int inY = margin(up, inset);
        int heldX = Math.max(inX, Math.min(across - inX, fromX));
        int heldY = Math.max(inY, Math.min(up - inY, fromY));
        return moved(proportioned(shape, heldX - inX, heldY - inY, toX - inX, toY - inY, across - 2 * inX,
            up - 2 * inY), inX, inY);
    }

    // The box a drag makes at the shape's proportions on a grid with no inset, the corner on it.
    private static Box proportioned(Shape shape, int fromX, int fromY, int toX, int toY, int across, int up) {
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
     * The box a click places a shape in: at the shape's own proportions, its longer side so many pixels or as long as
     * a grid so many pixels across and up allows inside an inset from its edges, as {@link Box#heldIn} holds a box,
     * centered on the place clicked and moved by as little as keeps it inside; drawn from its top left, as a drag down
     * and to the right would.
     */
    public static Box around(Shape shape, int x, int y, int size, int across, int up, int inset) {
        int inX = margin(across, inset);
        int inY = margin(up, inset);
        return moved(around(shape, x - inX, y - inY, size, across - 2 * inX, up - 2 * inY), inX, inY);
    }

    // The box a click places a shape in on a grid with no inset.
    private static Box around(Shape shape, int x, int y, int size, int across, int up) {
        Box fit = centered(shape, Math.min(size, across), Math.min(size, up));
        int wide = fit.right() - fit.left();
        int high = fit.top() - fit.bottom();
        int left = Math.max(0, Math.min(across - wide, x - wide / 2));
        int bottom = Math.max(0, Math.min(up - high, y - high / 2));
        return new Box(left, bottom + high, left + wide, bottom);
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

    // The inset a grid so many pixels along keeps from its edges: all of it where the grid is wider than twice it, none
    // where it is not.
    private static int margin(int most, int inset) {
        return most > 2 * inset ? inset : 0;
    }

    // A box moved so many pixels across and up, drawn the same way.
    private static Box moved(Box box, int across, int up) {
        return new Box(box.fromX() + across, box.fromY() + up, box.toX() + across, box.toY() + up);
    }

    // A key point's place in the box: scaled, snapped, then mirrored or turned over as the drag went.
    private static Point placed(Shape shape, Box box, Key key) {
        int x = Strokes.scaled(key.x(), shape.width(), box.left(), box.right());
        int y = Strokes.scaled(key.y(), shape.height(), box.bottom(), box.top());
        boolean mirrored = shape.facing() != Facing.UPRIGHT && box.toX() < box.fromX();
        boolean turned = shape.facing() == Facing.BOTH && box.toY() > box.fromY();
        int mirroredX = mirrored ? box.left() + box.right() - x : x;
        int turnedY = turned ? box.bottom() + box.top() - y : y;
        return key.sharp() ? Point.sharp(mirroredX, turnedY) : Point.smooth(mirroredX, turnedY);
    }
}
