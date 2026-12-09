package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Hits.PointHit;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * What the designer's mouse and keys do to its editor, given in the design's pixels, so every version's screen does
 * the same. Drawing, a click lays a point, snapped (finely with Shift), a right click finishes the tube. Editing, a
 * click on a point selects its tube and starts dragging it, a second click on it soon after switches it between smooth
 * and sharp, and a click elsewhere selects the tube nearest, or none. With the shape tool, a drag from a corner,
 * snapped, fills the box it makes with the shape in hand, Shift snapping both corners to every pixel and keeping the
 * shape's proportions. With the text tool, a click sets the line in hand with its top left there, snapped, finely with
 * Shift. Enter finishes a tube,
 * Escape drops one, Delete takes the selected tube away while editing (drawing, the selection is not shown), and undo
 * and redo step through the history. Double clicks are told here, by the time between presses, as not every version's
 * screen tells them.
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
        REDO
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
            default -> null;
        };
        if (named != null || !shortcut) {
            return Optional.ofNullable(named);
        }
        String letter = latin(typed) ? typed.toLowerCase(Locale.ROOT) : name;
        return switch (letter) {
            case "z" -> Optional.of(shift ? Key.REDO : Key.UNDO);
            case "y" -> Optional.of(Key.REDO);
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

    /** The editor changed by something other than a gesture, a button say; a drag under way ends. */
    public void set(Editor changed) {
        editor = changed;
        release();
    }

    /** Whether a point, or a shape's box, is being dragged. */
    public boolean isDragging() {
        return dragging != null || boxFrom != null;
    }

    /**
     * A mouse button pressed on the grid at a place in the design's pixels, finely snapped or not, a point or tube
     * found within a reach in pixels, at a time in milliseconds.
     */
    public void press(double x, double y, Button button, boolean fine, double reach, long now) {
        if (editor.tool() == Tool.SHAPE) {
            boxFrom = button == Button.LEFT ? Editor.snapped(editor.design(), x, y, fine) : null;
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
        if (point.isEmpty()) {
            editor = editor.selecting(Hits.tube(editor.design(), x, y, reach));
            lastClicked = null;
            return;
        }
        PointHit hit = point.get();
        boolean twice = hit.equals(lastClicked) && now - lastClickedAt <= DOUBLE_CLICK;
        lastClicked = twice ? null : hit;
        lastClickedAt = now;
        editor = twice ? editor.toggled(hit.tube(), hit.point()) : editor.selecting(hit.tube());
        dragging = twice ? null : hit;
        dragFrom = editor;
    }

    /**
     * The mouse moved with its button held, to a place in the design's pixels: the point dragged there, snapped, finely
     * with Shift. Where it merges with its neighbor, the drag ends, its tube now holding fewer points. A shape's box
     * reaches there instead, snapped, or with Shift at the shape's proportions.
     */
    public void drag(double x, double y, boolean fine) {
        if (boxFrom != null) {
            editor = editor.shaped(box(x, y, fine), dragFrom);
            return;
        }
        if (dragging == null) {
            return;
        }
        int before = editor.design().tubes().get(dragging.tube()).points().size();
        editor = editor.moved(dragging.tube(), dragging.point(), Editor.snapped(editor.design(), x, y, fine), dragFrom);
        if (editor.design().tubes().get(dragging.tube()).points().size() != before) {
            dragging = null;
        }
    }

    // The box from the corner pressed to a place: snapped, or with Shift at the shape's own proportions to the pixel.
    private Box box(double x, double y, boolean proportioned) {
        Design design = editor.design();
        Point to = Editor.snapped(design, x, y, proportioned);
        return !proportioned ? new Box(boxFrom.x(), boxFrom.y(), to.x(), to.y()) : Shapes.proportioned(editor.shape(),
            boxFrom.x(), boxFrom.y(), to.x(), to.y(), design.pixelsAcross(), design.pixelsUp(),
            editor.thickness().reach());
    }

    /** The mouse button let go: a drag under way ends. */
    public void release() {
        dragging = null;
        boxFrom = null;
    }

    /** A key pressed; whether the designer took it, Escape not where no tube is being drawn, so the screen closes. */
    public boolean key(Key key) {
        Editor was = editor;
        editor = switch (key) {
            case FINISH -> editor.finished();
            case ESCAPE -> editor.dropped();
            case DELETE -> editor.tool() == Tool.EDIT ? editor.deleted() : editor;
            case UNDO -> editor.undone();
            case REDO -> editor.redone();
        };
        release();
        return key != Key.ESCAPE || was.isDrawing();
    }
}
