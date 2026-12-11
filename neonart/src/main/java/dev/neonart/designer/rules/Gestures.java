package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Hits.PointHit;
import dev.neonart.lettering.rules.Lettering.Fit;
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
 * to every pixel and keeping the shape's proportions. With the text tool, a click puts a caret on the board, snapped,
 * finely with Shift, and what is typed then shows there ({@link TypingKey}), set as one change by a click elsewhere,
 * another tool, or Escape. Enter finishes a tube, Escape drops one, Delete takes the selected tube away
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
        DOWN,
        /** Ctrl+C, Cmd on a Mac: editing, writes the tubes selected to the clipboard. */
        COPY,
        /** Ctrl+X, Cmd on a Mac: editing, copies the tubes selected and takes them away. */
        CUT,
        /** Ctrl+V, Cmd on a Mac: floats the tubes on the clipboard over the board, to paste. */
        PASTE,
        /** Ctrl+D, Cmd on a Mac: editing, floats the tubes selected from where they stand, to paste. */
        DUPLICATE
    }

    /** What a clipboard key came to, or a float of tubes to paste, for the designer to say once. */
    public enum Clip {
        /** The tubes selected written to the clipboard. */
        COPIED,
        /** The tubes selected written to the clipboard and taken away. */
        CUT,
        /** The clipboard took nothing, so the tubes selected stay. */
        NOT_WRITTEN,
        /** The clipboard holds no tubes. */
        NO_CLIP,
        /** The tubes on the clipboard are larger than the grid, or past the limits: nothing floats. */
        NO_ROOM,
        /** Tubes float over the board, to paste. */
        FLOATING,
        /** The tubes floating pasted. */
        PASTED,
        /** The tubes floating dropped, nothing pasted. */
        NOT_PASTED
    }

    /** What a clipboard key or a float came to, how many tubes, and, where none float for want of room, why. */
    public record Clipping(Clip clip, int tubes, Fit why) {
    }

    /**
     * Tubes floating over the board to be pasted, how far across and up from where they were copied they stand, and
     * whether they paste there, or why not, as {@link Editor#pasteFit} tells.
     */
    public record Floating(Design tubes, int across, int up, Fit fit) {
    }

    /** A key that edits text typed on the board, or moves its caret. */
    public enum TypingKey {
        /** Backspace: takes away the character before the caret. */
        BACKSPACE,
        /** Delete: takes away the character after it. */
        DELETE,
        /** The left arrow: moves the caret a character left. */
        LEFT,
        /** The right arrow, as the left. */
        RIGHT,
        /** The up arrow: moves the caret a line up. */
        UP,
        /** The down arrow, as the up. */
        DOWN,
        /** Home: moves the caret to its line's start. */
        HOME,
        /** End: moves it to its line's end. */
        END,
        /** Enter: starts a new line at the caret. */
        NEW_LINE
    }

    /** The typing key a press is, by the name the screen gives it, or none. */
    public static Optional<TypingKey> typingKeyOf(String name) {
        return Optional.ofNullable(switch (name) {
            case "backspace" -> TypingKey.BACKSPACE;
            case "delete" -> TypingKey.DELETE;
            case "left" -> TypingKey.LEFT;
            case "right" -> TypingKey.RIGHT;
            case "up" -> TypingKey.UP;
            case "down" -> TypingKey.DOWN;
            case "home" -> TypingKey.HOME;
            case "end" -> TypingKey.END;
            case "enter" -> TypingKey.NEW_LINE;
            default -> null;
        });
    }

    /**
     * The key a press is, for the designer, or none: Enter, Escape, Delete and Backspace by the name the screen gives
     * them; a letter by the one the keyboard's layout types on it where that is a Latin letter, else by the name, the
     * US layout's letter at its place. So Z undoes on a German keyboard, whose Z lies where the US Y does, and on a
     * Russian one, whose key there types я. Undo, redo, select all, copy, cut, paste and duplicate take the platform's
     * shortcut modifier, Ctrl or a Mac's Cmd.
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
            case "c" -> Optional.of(Key.COPY);
            case "x" -> Optional.of(Key.CUT);
            case "v" -> Optional.of(Key.PASTE);
            case "d" -> Optional.of(Key.DUPLICATE);
            default -> Optional.empty();
        };
    }

    // Whether a key's layout types a Latin letter on it.
    private static boolean latin(@Nullable String typed) {
        return typed != null && typed.length() == 1 && Character.toLowerCase(typed.charAt(0)) >= 'a'
            && Character.toLowerCase(typed.charAt(0)) <= 'z';
    }

    private Editor editor;
    private final Clipboard clipboard;
    // The tubes floating over the board to be pasted, null while none are; how far across and up from where they were
    // copied they stand, and whether they paste there; and where they stood, and the mouse was, unsnapped, when they
    // began to float or an arrow last moved them, so they move as far as the mouse has since: null till it moves.
    private Design floating;
    private Editor.Offset floatAt;
    private Fit floatFit;
    private Editor.Offset floatFrom;
    private double[] pointerFrom;
    // Where the mouse last was over the board, in the design's pixels, unsnapped, null till it moves, and whether Shift
    // was held.
    private double[] pointer;
    private boolean pointerFine;
    // What a clipboard key or a float last came to, null once the designer has said it.
    private Clipping clipped;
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
    // Where the text typed on the board was clicked, null while none is typed, the caret's place in it, and whether an
    // Escape was refused since it last changed, as it didn't set. Its place is worked out from the click, the text,
    // its look and the caret's line ({@link Editor#letteringPlace}), kept for the editor and click it was last worked
    // out for: a caret moved takes another editor.
    private Point clicked;
    private int caret;
    private boolean escapeRefused;
    private Editor placedFor;
    private Point placedFrom;
    private Point place;

    /** Gestures on an editor, with a clipboard holding nothing and taking nothing. */
    public Gestures(Editor editor) {
        this(editor, Clipboard.NONE);
    }

    /** Gestures on an editor, copying to a clipboard and pasting from it. */
    public Gestures(Editor editor, Clipboard clipboard) {
        this.editor = editor;
        this.clipboard = clipboard;
    }

    /** The editor as the gestures so far have left it. */
    public Editor editor() {
        return editor;
    }

    /**
     * The editor changed by something other than a gesture, a button say; a drag or a shape's press under way ends.
     * Another tool taken up sets what was typed on the board; where it doesn't set, it is kept for the text tool. An
     * Escape refused before counts no more, as what was typed may set now: the next Escape sets it, or is refused
     * again. Tubes floating to be pasted are dropped, nothing pasted.
     */
    public void set(Editor changed) {
        boolean leaving = isTyping() && changed.tool() != Tool.TEXT;
        editor = changed;
        escapeRefused = false;
        if (floating != null) {
            unfloat(Clip.NOT_PASTED);
        }
        if (leaving && (typing().isBlank() || placed())) {
            stopTyping();
        }
        ended();
    }

    /** Whether text is being typed on the board: the text tool in hand, a caret put there. */
    public boolean isTyping() {
        return clicked != null && editor.tool() == Tool.TEXT;
    }

    /** Where the text typed on the board has its first line's top left, while it is being typed. */
    public Optional<Point> typingAt() {
        return isTyping() ? Optional.of(place()) : Optional.empty();
    }

    /**
     * Where text typed on the board has its first line's top left, while it is typed or while it waits for the text
     * tool, as text that didn't set does when another tool is taken up.
     */
    public Optional<Point> typedAt() {
        return clicked == null ? Optional.empty() : Optional.of(place());
    }

    // Where the text typed on the board has its first line's top left, as the editor now places it from the click.
    private Point place() {
        if (placedFor != editor || placedFrom != clicked) {
            place = editor.letteringPlace(clicked, typing().row());
            placedFor = editor;
            placedFrom = clicked;
        }
        return place;
    }

    /**
     * The text typed on the board set for Done, as a click elsewhere would set it, and typing over: whether it is, or
     * nothing was typed. Where it doesn't set it is kept, for Done to ask first.
     */
    public boolean placeTyping() {
        if (clicked != null && !typing().isBlank() && !placed()) {
            return false;
        }
        stopTyping();
        return true;
    }

    /** The text typed on the board thrown away, as a second Done throws away text that doesn't set. */
    public void dropTyping() {
        stopTyping();
    }

    /** The text typed on the board, the editor's line, and where its caret is. */
    public Typing typing() {
        String text = editor.line().text();
        return new Typing(text, Math.min(caret, text.length()));
    }

    /** Characters typed: whether typing on the board took them, as it does only while text is being typed. */
    public boolean type(String characters) {
        return isTyping() && typed(typing().typed(characters));
    }

    /**
     * A line pasted while text is typed on the board: as much of it, from its start, as the line typed has room for,
     * typed at the caret, the characters the font lacks left out as typing leaves them. How many of its characters were
     * left out for want of room: none where it all fit, or while no text is typed, as then it types nothing.
     */
    public int typePasted(String line) {
        if (!isTyping()) {
            return 0;
        }
        Typing now = typing();
        // The longer the part typed, the longer the line it makes: the longest that fits is found by halves.
        int fits = 0;
        int refused = line.length() + 1;
        while (refused - fits > 1) {
            int tried = (fits + refused) >>> 1;
            if (now.typed(line.substring(0, tried)) != now) {
                fits = tried;
            } else {
                refused = tried;
            }
        }
        if (fits > 0) {
            typed(now.typed(line.substring(0, fits)));
        }
        return line.length() - fits;
    }

    /** A typing key pressed: whether typing on the board took it, as it does only while text is being typed. */
    public boolean typingKey(TypingKey key) {
        if (!isTyping()) {
            return false;
        }
        Typing now = typing();
        return typed(switch (key) {
            case BACKSPACE -> now.backspaced();
            case DELETE -> now.deleted();
            case LEFT -> now.left();
            case RIGHT -> now.right();
            case UP -> now.up();
            case DOWN -> now.down();
            case HOME -> now.home();
            case END -> now.end();
            case NEW_LINE -> now.newLine();
        });
    }

    // The text typed on the board changed: taken.
    private boolean typed(Typing next) {
        editor = editor.writing(next.text());
        caret = next.caret();
        escapeRefused = false;
        return true;
    }

    // Whether the text typed on the board is set, as one change; it doesn't where it doesn't fit.
    private boolean placed() {
        Editor set = editor.lettered(place());
        if (set == editor) {
            return false;
        }
        editor = set;
        return true;
    }

    // Typing on the board over: nothing typed, no caret.
    private void stopTyping() {
        editor = editor.writing("");
        clicked = null;
        caret = 0;
        escapeRefused = false;
    }

    // A click on the board with the text tool: what was typed set, and a caret put where clicked, for more; where what
    // was typed doesn't set, it is moved where clicked, its caret where it was in it.
    private void clickedToType(Point at) {
        if (clicked != null && !typing().isBlank() && !placed()) {
            clicked = at;
            escapeRefused = false;
            return;
        }
        stopTyping();
        clicked = at;
    }

    // Escape while typing on the board: what was typed set, and typing over. Where it doesn't set it is kept, and the
    // next Escape throws it away; so does one with nothing typed.
    private void escapedTyping() {
        if (typing().isBlank() || escapeRefused || placed()) {
            stopTyping();
            return;
        }
        escapeRefused = true;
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
        if (floating != null) {
            pointed(x, y, fine);
            floatingPress(button);
            return;
        }
        if (editor.tool() == Tool.SHAPE) {
            boxFrom = button == Button.LEFT ? Editor.snapped(editor.design(), x, y, fine) : null;
            pressedX = x;
            pressedY = y;
            boxDragged = false;
            dragFrom = editor;
            return;
        }
        if (editor.tool() == Tool.TEXT) {
            if (button == Button.LEFT) {
                clickedToType(Editor.snapped(editor.design(), x, y, fine));
            }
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
     * Escape takes a drag under way back to where it began, and a shape's press places nothing. While text is typed on
     * the board, every key is taken: Escape sets it, undo throws it away, and the rest wait.
     */
    public boolean key(Key key) {
        return key(key, false);
    }

    /**
     * A key pressed, Shift held or not, as {@link #key(Key)} tells: an arrow moves the selected tube a snap that way,
     * or with Shift a pixel, as a carry of its own, so each is undone alone, and not into a tube or off the grid.
     */
    public boolean key(Key key, boolean fine) {
        if (isTyping()) {
            typingGesture(key);
            return true;
        }
        if (floating != null) {
            floatingKey(key, fine);
            return true;
        }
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
            case COPY, CUT, PASTE, DUPLICATE -> clipKey(key);
        };
        ended();
        return switch (key) {
            case ESCAPE -> was.isDrawing() || wasDragging;
            case LEFT, RIGHT, UP, DOWN -> nudging;
            case ALL -> was.tool() == Tool.EDIT;
            default -> true;
        };
    }

    // A key's gesture while text is typed on the board: Escape sets it, undo throws it away and leaves the history be,
    // and the other keys' gestures wait while the typing keys take theirs.
    private void typingGesture(Key key) {
        if (key == Key.ESCAPE) {
            escapedTyping();
        } else if (key == Key.UNDO) {
            stopTyping();
        }
    }

    // A clipboard key's gesture, a tube being drawn finished first, as Enter would: editing, the tubes selected copied,
    // or cut, where the clipboard takes them, or floated from where they stand; nothing where none are selected. In any
    // tool, the tubes on the clipboard floated where they were copied, held on the grid, where they have room.
    private Editor clipKey(Key key) {
        editor = editor.finished();
        Editor done = editor;
        Optional<Design> chosen = done.tool() == Tool.EDIT ? done.copied() : Optional.empty();
        if (key == Key.PASTE) {
            Optional<Design> tubes = clipboard.tubes();
            Fit room = tubes.map(done::pasteRoom).orElse(Fit.EMPTY);
            if (room == Fit.SET) {
                floatOver(tubes.get(), done.heldIn(tubes.get(), 0, 0));
            } else {
                clipped = new Clipping(tubes.isEmpty() ? Clip.NO_CLIP : Clip.NO_ROOM, 0, room);
            }
            return done;
        }
        if (chosen.isEmpty()) {
            return done;
        }
        int count = chosen.get().tubes().size();
        if (key == Key.DUPLICATE) {
            floatOver(chosen.get(), Editor.Offset.NONE);
            return done;
        }
        boolean written = clipboard.write(chosen.get());
        clipped = new Clipping(!written ? Clip.NOT_WRITTEN : key == Key.CUT ? Clip.CUT : Clip.COPIED, count, Fit.SET);
        return written && key == Key.CUT ? done.deleted() : done;
    }

    // Tubes floating over the board from where they stand, as far across and up as given.
    private void floatOver(Design tubes, Editor.Offset at) {
        floating = tubes;
        floatFrom = at;
        pointerFrom = pointer == null ? null : pointer.clone();
        floatTo(at);
        clipped = new Clipping(Clip.FLOATING, tubes.tubes().size(), Fit.SET);
    }

    // The tubes floating moved as far across and up as given, held on the grid.
    private void floatTo(Editor.Offset at) {
        Editor.Offset held = editor.heldIn(floating, at.across(), at.up());
        if (!held.equals(floatAt) || floatFit == null) {
            floatAt = held;
            floatFit = editor.pasteFit(floating, held.across(), held.up());
        }
    }

    // A press while tubes float: the left button pastes them where they paste, and does nothing where they don't; the
    // right drops them, nothing pasted.
    private void floatingPress(Button button) {
        if (button == Button.RIGHT) {
            unfloat(Clip.NOT_PASTED);
        } else {
            pasteFloating();
        }
    }

    // A key while tubes float: Enter pastes them where they paste, Escape and undo drop them, nothing pasted, and an
    // arrow moves them a snap, or with Shift a pixel, held on the grid; the rest do nothing.
    private void floatingKey(Key key, boolean fine) {
        switch (key) {
            case FINISH -> pasteFloating();
            case ESCAPE, UNDO -> unfloat(Clip.NOT_PASTED);
            case LEFT, RIGHT, UP, DOWN -> floatNudged(toward(key, fine ? 1 : Editor.SNAP));
            default -> {
            }
        }
    }

    // The tubes floating moved by an arrow, held on the grid: the mouse moves them on from there.
    private void floatNudged(Editor.Offset by) {
        floatTo(new Editor.Offset(floatAt.across() + by.across(), floatAt.up() + by.up()));
        floatFrom = floatAt;
        pointerFrom = pointer == null ? null : pointer.clone();
    }

    // The tubes floating pasted where they stand, where they paste there: whether they were.
    // The tubes floating pasted where they stand, where they paste there: whether they were. Where the design changed
    // under them since they last moved, as text typed setting for Done, they are asked of afresh.
    private boolean pasteFloating() {
        Editor pasted = floatFit == Fit.SET ? editor.pasted(floating, floatAt.across(), floatAt.up()) : editor;
        if (pasted == editor) {
            floatFit = editor.pasteFit(floating, floatAt.across(), floatAt.up());
            return false;
        }
        editor = pasted;
        unfloat(Clip.PASTED);
        return true;
    }

    // The tubes floating no longer, as said.
    private void unfloat(Clip said) {
        clipped = new Clipping(said, floating.tubes().size(), Fit.SET);
        floating = null;
        floatAt = null;
        floatFit = null;
        floatFrom = null;
        pointerFrom = null;
    }

    /**
     * The mouse moved over the board, to a place in the design's pixels, its button held or not, Shift held or not:
     * tubes floating move as far as it has since they began to float, an arrow last moved them or it came back onto
     * the board, snapped, finely with Shift, held on the grid.
     */
    public void pointed(double x, double y, boolean fine) {
        if (pointer != null && pointer[0] == x && pointer[1] == y && fine == pointerFine) {
            return;
        }
        pointer = new double[] {x, y};
        pointerFine = fine;
        if (floating == null) {
            return;
        }
        if (pointerFrom == null) {
            pointerFrom = pointer.clone();
            floatFrom = floatAt;
            return;
        }
        int step = fine ? 1 : Editor.SNAP;
        int across = (int) Math.round((x - pointerFrom[0]) / step) * step;
        int up = (int) Math.round((y - pointerFrom[1]) / step) * step;
        floatTo(new Editor.Offset(floatFrom.across() + across, floatFrom.up() + up));
    }

    /**
     * The mouse gone off the board, as to a button: tubes floating stay where they stand, and move on from there as far
     * as the mouse does once it is back, wherever it comes back.
     */
    public void pointerLeft() {
        pointer = null;
        pointerFrom = null;
    }

    /** The tubes floating over the board to be pasted, where they stand and whether they paste there; none if none. */
    public Optional<Floating> floating() {
        return floating == null ? Optional.empty()
            : Optional.of(new Floating(floating, floatAt.across(), floatAt.up(), floatFit));
    }

    /**
     * The tubes floating pasted for Done, as a click would paste them: whether they are, or none floated. Where they
     * don't paste they float on, for Done to ask first.
     */
    public boolean placeFloating() {
        return floating == null || pasteFloating();
    }

    /** The tubes floating dropped, nothing pasted, as a second Done drops tubes that don't paste. */
    public void dropFloating() {
        if (floating != null) {
            unfloat(Clip.NOT_PASTED);
        }
    }

    /** What a clipboard key or a float last came to, once: none once said, or where nothing has since. */
    public Optional<Clipping> clipped() {
        Optional<Clipping> said = Optional.ofNullable(clipped);
        clipped = null;
        return said;
    }

    // The selected tube carried a step the way an arrow points, up as the design's pixels count.
    private Editor nudged(Key arrow, int step) {
        Editor.Offset by = toward(arrow, step);
        return editor.carried(editor.selected(), by.across(), by.up(), editor);
    }

    // A step the way an arrow points, up as the design's pixels count.
    private static Editor.Offset toward(Key arrow, int step) {
        return new Editor.Offset(arrow == Key.RIGHT ? step : arrow == Key.LEFT ? -step : 0,
            arrow == Key.UP ? step : arrow == Key.DOWN ? -step : 0);
    }
}
