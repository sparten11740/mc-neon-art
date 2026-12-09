package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Hits.PointHit;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * What the designer's mouse and keys do to its editor, given in the design's pixels, so every version's screen does the
 * same. Drawing, a click lays a point, snapped (finely with Shift), a right click finishes the tube. Editing, a click
 * on a point selects its tube and starts dragging it, a second click on it soon after switches it between smooth and
 * sharp, and a press elsewhere selects the tube nearest, or none, and a drag from it carries the tube whole. With the
 * shape tool, a drag from a corner, snapped, fills the box it makes with the shape in hand, Shift snapping both corners
 * to every pixel and keeping the shape's proportions. With the text tool, a click sets the line in hand with its top
 * left there, snapped, finely with Shift. Enter finishes a tube, Escape drops one, Delete takes the selected tube away
 * while editing (drawing, the selection is not shown), the arrows move it, and undo and redo step through the history.
 * Double clicks are told here, by the time between presses, as not every version's screen tells them.
 */
public final class Gestures {
    /** The longest time between two clicks on a point that make a double click, in milliseconds. */
    public static final long DOUBLE_CLICK = 250;

    /** A mouse button. */
    public enum Button {
        /** The left, or main, button. */
        LEFT,
        /** The right button. */
        RIGHT
    }

    /** A key the designer takes. */
    public enum Key {
        /** Enter: finishes the tube being drawn. */
        FINISH,
        /** Escape: drops the tube being drawn. */
        ESCAPE,
        /** Delete or Backspace: editing, takes the selected tube away. */
        DELETE,
        /** Ctrl+Z, Cmd+Z on a Mac. */
        UNDO,
        /** Ctrl+Y or Ctrl+Shift+Z, Cmd on a Mac. */
        REDO,
        /** Ctrl+A, Cmd on a Mac: editing, selects every tube. */
        ALL,
        /** The left arrow: editing, moves the selected tube a snap left, a pixel with Shift. */
        LEFT,
        /** The right arrow, as the left. */
        RIGHT,
        /** The up arrow, as the left. */
        UP,
        /** The down arrow, as the left. */
        DOWN
    }

    /**
     * The key a press is, for the designer, or none: Enter, Escape, Delete and Backspace by the name the screen gives
     * them; a letter by the one the keyboard's layout types on it where that is a Latin letter, else by the name, the
     * US layout's letter at its place. So Z undoes on a German keyboard, whose Z lies where the US Y does, and on a
     * Russian one, whose key there types я. Undo and redo take the platform's shortcut modifier, Ctrl or a Mac's Cmd.
     */
    public static Optional<Key> keyOf(String name, @Nullable String typed, boolean shortcut, boolean shift) {
        Key named = switch (name) {
            case "enter" -> Key.FINISH;
            case "escape" -> Key.ESCAPE;
            case "delete", "backspace" -> Key.DELETE;
            case "left" -> Key.LEFT;
            case "right" -> Key.RIGHT;
            case "up" -> Key.UP;
            case "down" -> Key.DOWN;
            default -> null;
        };
        if (named != null || !shortcut) {
            return Optional.ofNullable(named);
        }
        String letter = latin(typed) ? typed.toLowerCase(Locale.ROOT) : name;
        return switch (letter) {
            case "z" -> Optional.of(shift ? Key.REDO : Key.UNDO);
            case "y" -> Optional.of(Key.REDO);
            case "a" -> Optional.of(Key.ALL);
            default -> Optional.empty();
        };
    }

    // Whether a key's layout types a Latin letter on it.
    private static boolean latin(@Nullable String typed) {
        return typed != null && typed.length() == 1 && Character.toLowerCase(typed.charAt(0)) >= 'a'
            && Character.toLowerCase(typed.charAt(0)) <= 'z';
    }

    private Editor editor;
    // The point being dragged, or the corner a shape's box was pressed at, and the editor as either drag began; null
    // while neither is.
    private PointHit dragging;
    private Point boxFrom;
    // The tube being carried whole, NONE while none is, and where it was pressed, snapped.
    private int carrying = Editor.NONE;
    private Point carriedFrom;
    // The tube pressed among several selected, to select alone if let go where pressed; NONE while there is none.
    private int narrowing = Editor.NONE;
    // Whether the mouse has gone half a snap or more from where it was pressed in Edit, so its release is no click.
    private boolean went;
    // The box boxing tubes in, from the corner pressed to the mouse, null while none is, and whether it adds them.
    private double[] boxing;
    private boolean boxAdding;
    // Where the shape's corner, or anything in Edit, was pressed, unsnapped, and whether the mouse has gone on from the
    // corner since, half a snap or more or to another corner, so its release is no plain click.
    private double pressedX;
    private double pressedY;
    private boolean boxDragged;
    // Whether the drag under way last stopped for its glass pressing into a tube's.
    private boolean pressing;
    private Editor dragFrom;
    // The point last clicked, and when, to tell a double click.
    private PointHit lastClicked;
    private long lastClickedAt;

    /** Gestures on an editor. */
    public Gestures(Editor editor) {
        this.editor = editor;
    }

    /** The editor as the gestures so far have left it. */
    public Editor editor() {
        return editor;
    }

    /** The editor changed by something other than a gesture, a button say; a drag or a shape's press under way ends. */
    public void set(Editor changed) {
        editor = changed;
        ended();
    }

    /** Whether a point, a whole tube, a shape's box, or a box boxing tubes in, is being dragged. */
    public boolean isDragging() {
        return dragging != null || boxFrom != null || carrying != Editor.NONE || boxing != null;
    }

    /**
     * The box being dragged to box tubes in, from the corner pressed to the mouse, in the design's pixels, x and y of
     * each; none while none is.
     */
    public Optional<double[]> boxingTubes() {
        return Optional.ofNullable(boxing).map(double[]::clone);
    }

    /** Whether a whole tube is being carried, and has gone anywhere since it was pressed. */
    public boolean isCarrying() {
        return carrying != Editor.NONE && editor != dragFrom;
    }

    /** The point being dragged, by its tube and its place there; none while none is, as while a shape's box is. */
    public Optional<PointHit> draggedPoint() {
        return Optional.ofNullable(dragging);
    }

    /**
     * A mouse button pressed on the grid at a place in the design's pixels, finely snapped or not, a point or tube
     * found within a reach in pixels, at a time in milliseconds.
     */
    public void press(double x, double y, Button button, boolean fine, double reach, long now) {
        press(x, y, button, fine, false, reach, now);
    }

    /**
     * A mouse button pressed, as {@link #press(double, double, Button, boolean, double, long)} has it, with the
     * shortcut modifier held or not, Ctrl or a Mac's Cmd. Editing, a press with it puts the tube under the mouse among
     * those selected, or takes it out, and starts no drag; with none there it boxes tubes in, adding them. A press
     * without it on empty space boxes in tubes in place of those selected, and on a tube among several selected keeps
     * them all, to carry them together, selecting it alone if let go where it was pressed.
     */
    public void press(double x, double y, Button button, boolean fine, boolean adding, double reach, long now) {
        if (editor.tool() == Tool.SHAPE) {
            boxFrom = button == Button.LEFT ? Editor.snapped(editor.design(), x, y, fine) : null;
            pressedX = x;
            pressedY = y;
            boxDragged = false;
            dragFrom = editor;
            return;
        }
        if (editor.tool() == Tool.TEXT) {
            editor = button == Button.LEFT ? editor.lettered(Editor.snapped(editor.design(), x, y, fine)) : editor;
            return;
        }
        if (editor.tool() == Tool.DRAW) {
            editor = button == Button.LEFT ? editor.laid(Editor.snapped(editor.design(), x, y, fine))
                : editor.finished();
            return;
        }
        if (button != Button.LEFT) {
            return;
        }
        Optional<PointHit> point = Hits.point(editor.design(), x, y, reach);
        int under = Hits.selected(editor.design(), x, y, reach);
        pressedX = x;
        pressedY = y;
        went = false;
        if (under == Editor.NONE || adding) {
            lastClicked = null;
            dragFrom = editor;
            editor = under != Editor.NONE ? editor.choosing(under) : adding ? editor : editor.selecting(Editor.NONE);
            boxing = under == Editor.NONE ? new double[] {x, y, x, y} : null;
            boxAdding = adding;
            return;
        }
        narrowing = editor.chosen().size() > 1 && editor.chosen().contains(under) ? under : Editor.NONE;
        if (point.isEmpty()) {
            editor = editor.focusing(under);
            lastClicked = null;
            carrying = under;
            carriedFrom = Editor.snapped(editor.design(), x, y, fine);
            dragFrom = editor;
            return;
        }
        PointHit hit = point.get();
        boolean twice = hit.equals(lastClicked) && now - lastClickedAt <= DOUBLE_CLICK;
        lastClicked = twice ? null : hit;
        lastClickedAt = now;
        editor = twice ? editor.toggled(hit.tube(), hit.point()) : editor.focusing(hit.tube());
        dragging = twice ? null : hit;
        dragFrom = editor;
    }

    /**
     * The mouse moved with its button held, to a place in the design's pixels: the point dragged there, snapped, finely
     * with Shift. Where it merges with its neighbor, the drag ends, its tube now holding fewer points. A tube carried
     * whole moves as far as the mouse has from where it was pressed, both snapped. A shape's box reaches there
     * instead, snapped, or with Shift at the shape's proportions.
     */
    public void drag(double x, double y, boolean fine) {
        Editor was = editor;
        went |= Math.max(Math.abs(x - pressedX), Math.abs(y - pressedY)) >= Editor.SNAP / 2.0;
        if (boxing != null) {
            boxing[2] = x;
            boxing[3] = y;
            editor = editor.boxing(boxing[0], boxing[1], x, y, dragFrom, boxAdding);
            return;
        }
        if (boxFrom != null) {
            Box box = box(x, y, fine);
            boxDragged |= box.toX() != boxFrom.x() || box.toY() != boxFrom.y()
                || Math.max(Math.abs(x - pressedX), Math.abs(y - pressedY)) >= Editor.SNAP / 2.0;
            editor = editor.shaped(box, dragFrom);
            pressing = editor == was && was.refusesShaping(box, dragFrom);
            return;
        }
        if (carrying != Editor.NONE) {
            Point to = Editor.snapped(editor.design(), x, y, fine);
            int across = to.x() - carriedFrom.x();
            int up = to.y() - carriedFrom.y();
            editor = editor.carried(carrying, across, up, dragFrom);
            pressing = editor == was && was.refusesCarrying(carrying, across, up, dragFrom);
            return;
        }
        if (dragging == null) {
            return;
        }
        int before = editor.design().tubes().get(dragging.tube()).points().size();
        Point to = Editor.snapped(editor.design(), x, y, fine);
        editor = editor.moved(dragging.tube(), dragging.point(), to, dragFrom);
        pressing = editor == was && was.refusesMoving(dragging.tube(), dragging.point(), to, dragFrom);
        if (editor.design().tubes().get(dragging.tube()).points().size() != before) {
            dragging = null;
        }
    }

    /**
     * Whether the drag under way stopped where it last was, for its glass pressing into a tube's: a point dragged on or
     * a shape's box grown, so the designer can say why; not once the drag ends.
     */
    public boolean pressing() {
        return pressing;
    }

    // The box from the corner pressed to a place: snapped, or with Shift at the shape's own proportions to the pixel.
    private Box box(double x, double y, boolean proportioned) {
        Design design = editor.design();
        Point to = Editor.snapped(design, x, y, proportioned);
        return !proportioned ? new Box(boxFrom.x(), boxFrom.y(), to.x(), to.y()) : Shapes.proportioned(editor.shape(),
            boxFrom.x(), boxFrom.y(), to.x(), to.y(), design.pixelsAcross(), design.pixelsUp(),
            editor.thickness().reach());
    }

    /**
     * The mouse button let go: a drag under way ends. A plain click with a shape in hand, gone nowhere since its
     * press, places the shape a block across or up, centered where it was pressed.
     */
    public void release() {
        if (narrowing != Editor.NONE && !went) {
            editor = editor.selecting(narrowing);
        }
        if (boxFrom != null && !boxDragged) {
            Design design = editor.design();
            editor = editor.shaped(Shapes.around(editor.shape(), boxFrom.x(), boxFrom.y(), Limits.PIXELS,
                design.pixelsAcross(), design.pixelsUp(), editor.thickness().reach()), dragFrom);
        }
        ended();
    }

    // A drag under way, or a shape's press, ends with nothing placed.
    private void ended() {
        dragging = null;
        boxFrom = null;
        carrying = Editor.NONE;
        narrowing = Editor.NONE;
        boxing = null;
        pressing = false;
    }

    /**
     * A key pressed; whether the designer took it, Escape not where no tube is being drawn and nothing dragged, so the
     * screen closes, an arrow not unless a tube is selected in Edit, so it moves the focus as the game's arrows do, nor
     * select all outside Edit.
     * Escape takes a drag under way back to where it began, and a shape's press places nothing.
     */
    public boolean key(Key key) {
        return key(key, false);
    }

    /**
     * A key pressed, Shift held or not, as {@link #key(Key)} tells: an arrow moves the selected tube a snap that way,
     * or with Shift a pixel, as a carry of its own, so each is undone alone, and not into a tube or off the grid.
     */
    public boolean key(Key key, boolean fine) {
        Editor was = editor;
        boolean wasDragging = isDragging();
        boolean nudging = was.tool() == Tool.EDIT && was.selected() != Editor.NONE;
        editor = switch (key) {
            case FINISH -> editor.finished();
            case ESCAPE -> wasDragging ? dragFrom : editor.dropped();
            case DELETE -> editor.tool() == Tool.EDIT ? editor.deleted() : editor;
            case UNDO -> editor.undone();
            case ALL -> was.tool() == Tool.EDIT ? editor.choosingAll() : editor;
            case REDO -> editor.redone();
            case LEFT, RIGHT, UP, DOWN -> nudging ? nudged(key, fine ? 1 : Editor.SNAP) : editor;
        };
        ended();
        return switch (key) {
            case ESCAPE -> was.isDrawing() || wasDragging;
            case LEFT, RIGHT, UP, DOWN -> nudging;
            case ALL -> was.tool() == Tool.EDIT;
            default -> true;
        };
    }

    // The selected tube carried a step the way an arrow points, up as the design's pixels count.
    private Editor nudged(Key arrow, int step) {
        int across = arrow == Key.RIGHT ? step : arrow == Key.LEFT ? -step : 0;
        int up = arrow == Key.UP ? step : arrow == Key.DOWN ? -step : 0;
        return editor.carried(editor.selected(), across, up, editor);
    }
}
