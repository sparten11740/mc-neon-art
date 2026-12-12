package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Button;
import dev.neonart.designer.rules.Gestures.Clip;
import dev.neonart.designer.rules.Gestures.Clipping;
import dev.neonart.designer.rules.Gestures.Floating;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.lettering.rules.Lettering.Fit;
import java.util.Optional;

/**
 * The designer's clipboard gestures (docs/backlog/25-copy-paste-duplicate.md): the tubes selected copied or cut to a
 * clipboard, and tubes pasted or duplicated floating over the board with the mouse till a click, Enter or Done pastes
 * them where they have room, or Escape, undo or a right click drops them. Each gesture takes the editor as the other
 * gestures left it and gives back the editor it leaves; {@link Gestures} routes the mouse and keys here.
 */
final class ClipGestures {
    private final Clipboard clipboard;
    // The tubes floating over the board to be pasted, null while none are; how far across and up from where they were
    // copied they stand, and whether they paste there; and where they stood, and the mouse was, unsnapped, when they
    // began to float or an arrow last moved them, so they move as far as the mouse has since: null till it moves.
    private Design floating;
    private Editor.Offset floatAt;
    private Fit floatFit;
    private Editor.Offset floatFrom;
    private double[] pointerFrom;
    // What a clipboard key or a float last came to, null once the designer has said it.
    private Clipping clipped;

    /** Clipboard gestures copying to a clipboard and pasting from it. */
    ClipGestures(Clipboard clipboard) {
        this.clipboard = clipboard;
    }

    /** Whether tubes float over the board to be pasted. */
    boolean isFloating() {
        return floating != null;
    }

    /**
     * A clipboard key's gesture, a tube being drawn finished first, as Enter would: editing, the tubes selected copied,
     * or cut, where the clipboard takes them, or floated from where they stand; nothing where none are selected. In any
     * tool, the tubes on the clipboard floated where they were copied, held on the grid, where they have room. The
     * mouse is where it last was over the board, null where it isn't.
     */
    Editor key(Editor editor, Key key, double[] pointer) {
        Editor done = editor.finished();
        Optional<Design> chosen = done.tool() == Tool.EDIT ? done.copied() : Optional.empty();
        if (key == Key.PASTE) {
            Optional<Design> tubes = clipboard.tubes();
            Fit room = tubes.map(done::pasteRoom).orElse(Fit.EMPTY);
            if (room == Fit.SET) {
                floatOver(done, tubes.get(), done.heldIn(tubes.get(), 0, 0), pointer);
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
            floatOver(done, chosen.get(), Editor.Offset.NONE, pointer);
            return done;
        }
        boolean written = clipboard.write(chosen.get());
        clipped = new Clipping(!written ? Clip.NOT_WRITTEN : key == Key.CUT ? Clip.CUT : Clip.COPIED, count, Fit.SET);
        return written && key == Key.CUT ? done.deleted() : done;
    }

    // Tubes floating over the board from where they stand, as far across and up as given.
    private void floatOver(Editor editor, Design tubes, Editor.Offset at, double[] pointer) {
        floating = tubes;
        floatFrom = at;
        pointerFrom = pointer == null ? null : pointer.clone();
        floatTo(editor, at);
        clipped = new Clipping(Clip.FLOATING, tubes.tubes().size(), Fit.SET);
    }

    // The tubes floating moved as far across and up as given, held on the grid.
    private void floatTo(Editor editor, Editor.Offset at) {
        Editor.Offset held = editor.heldIn(floating, at.across(), at.up());
        if (!held.equals(floatAt) || floatFit == null) {
            floatAt = held;
            floatFit = editor.pasteFit(floating, held.across(), held.up());
        }
    }

    /**
     * A press while tubes float: the left button pastes them where they paste, and does nothing where they don't; the
     * right drops them, nothing pasted.
     */
    Editor press(Editor editor, Button button) {
        if (button == Button.RIGHT) {
            drop();
            return editor;
        }
        return paste(editor);
    }

    /**
     * A key while tubes float: Enter pastes them where they paste, Escape and undo drop them, nothing pasted, and an
     * arrow moves them a snap, or with Shift a pixel, held on the grid; the rest do nothing. The mouse is where it last
     * was over the board, null where it isn't.
     */
    Editor floatingKey(Editor editor, Key key, boolean fine, double[] pointer) {
        switch (key) {
            case FINISH -> {
                return paste(editor);
            }
            case ESCAPE, UNDO -> drop();
            case LEFT, RIGHT, UP, DOWN -> floatNudged(editor, Gestures.toward(key, fine ? 1 : Editor.SNAP), pointer);
            default -> {
            }
        }
        return editor;
    }

    // The tubes floating moved by an arrow, held on the grid: the mouse moves them on from there.
    private void floatNudged(Editor editor, Editor.Offset by, double[] pointer) {
        floatTo(editor, new Editor.Offset(floatAt.across() + by.across(), floatAt.up() + by.up()));
        floatFrom = floatAt;
        pointerFrom = pointer == null ? null : pointer.clone();
    }

    /**
     * The tubes floating pasted where they stand, where they paste there: the editor with them pasted, and none
     * floating; or the editor as it was, and they float on. Where the design changed under them since they last moved,
     * as text typed setting for Done, they are asked of afresh.
     */
    Editor paste(Editor editor) {
        Editor pasted = floatFit == Fit.SET ? editor.pasted(floating, floatAt.across(), floatAt.up()) : editor;
        if (pasted == editor) {
            floatFit = editor.pasteFit(floating, floatAt.across(), floatAt.up());
            return editor;
        }
        unfloat(Clip.PASTED);
        return pasted;
    }

    /** The tubes floating dropped, nothing pasted; nothing where none float. */
    void drop() {
        if (floating != null) {
            unfloat(Clip.NOT_PASTED);
        }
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
     * The mouse moved over the board, to a place in the design's pixels, Shift held or not: tubes floating move as far
     * as it has since they began to float, an arrow last moved them or it came back onto the board, snapped, finely
     * with Shift, held on the grid.
     */
    void pointed(Editor editor, double x, double y, boolean fine) {
        if (floating == null) {
            return;
        }
        if (pointerFrom == null) {
            pointerFrom = new double[] {x, y};
            floatFrom = floatAt;
            return;
        }
        int step = fine ? 1 : Editor.SNAP;
        int across = (int) Math.round((x - pointerFrom[0]) / step) * step;
        int up = (int) Math.round((y - pointerFrom[1]) / step) * step;
        floatTo(editor, new Editor.Offset(floatFrom.across() + across, floatFrom.up() + up));
    }

    /** The mouse gone off the board: tubes floating move on from where they stand once it is back. */
    void pointerLeft() {
        pointerFrom = null;
    }

    /** The tubes floating over the board to be pasted, where they stand and whether they paste there; none if none. */
    Optional<Floating> floating() {
        return floating == null ? Optional.empty()
            : Optional.of(new Floating(floating, floatAt.across(), floatAt.up(), floatFit));
    }

    /** What a clipboard key or a float last came to, once: none once said, or where nothing has since. */
    Optional<Clipping> clipped() {
        Optional<Clipping> said = Optional.ofNullable(clipped);
        clipped = null;
        return said;
    }
}
