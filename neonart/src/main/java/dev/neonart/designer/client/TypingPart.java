package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.neonart.design.DesignClips;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Gestures.TypingKey;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.HollowTubes;
import dev.neonart.designer.rules.Typing;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Line;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Text typed on the board with the text tool (docs/backlog/22-lettering.md), as the screen shows it: where a click
 * would put a caret, the text where it stands, outlined, unlit where it doesn't set, with its caret steady while typing
 * and blinking after; the line read out once typing pauses; the typing keys and Ctrl+V; and why the text won't set.
 * The text itself, and where it stands, are {@link Gestures}'.
 */
final class TypingPart {
    // How long the caret shows steady after typing, and then how long it shows and hides in turn, in milliseconds.
    private static final long CARET_STEADY = 500;
    private static final long CARET_BLINK = 500;
    // How far a caret lying wholly past the grid's room shows as a dashed stub at its edge, in the screen's units.
    private static final int CARET_STUB = 5;
    // How long typing pauses before the narrator reads the line, in milliseconds.
    private static final long NARRATION_PAUSE = 400;
    private final DesignerHost host;
    // The system's clipboard, whose first line Ctrl+V types.
    private final GameClipboard clipboard;
    // The line in hand's fit last asked, and the editor and point it was asked for.
    private Fit fit = Fit.SET;
    @Nullable
    private Editor fitEditor;
    @Nullable
    private Point fitPoint;
    // Which way the text typed doesn't fit the grid, as last asked, and the editor it was asked for.
    private Editor.OffGrid offGrid = Editor.OffGrid.SIDE;
    @Nullable
    private Editor offGridEditor;
    // Whether the line's shortest letters stand taller than the grid, as last asked, and the editor it was asked for.
    private boolean tooTall;
    @Nullable
    private Editor tooTallEditor;
    // Where a click would put a caret, as last worked out, and the editor, mouse's place and text's place it was
    // worked out for: text that doesn't set is laid out whole to place it.
    @Nullable
    private Point mark;
    @Nullable
    private Editor markEditor;
    @Nullable
    private Point markFrom;
    private Optional<Point> markTyped = Optional.empty();
    // Where text typed on the board stands and whether it sets there (x,y,fit), or else where a click would put a
    // caret (x,y,caret), as last drawn, for the play tests.
    private String letteringSaid = "";
    // How text typed on the board shows, for the editor and the place it was worked out for, as finding where its
    // glass would press takes a while on a full design.
    private TypingLook typingLook;
    // When the text typed on the board or its caret last changed, for the caret to show steady while typing and blink
    // after, and for the narrator to read the line once typing pauses; whether it has read it since.
    private long typingChangedAt;
    private boolean typingNarrated = true;

    /** Typing on a screen's board, Ctrl+V typing from the system's clipboard. */
    TypingPart(DesignerHost host, GameClipboard clipboard) {
        this.host = host;
        this.clipboard = clipboard;
    }

    /** Every hint typing may say, for the room the status line keeps: why text isn't set, each way, and waiting. */
    static Stream<Component> hints() {
        return Stream.of(Arrays.stream(Fit.values()).filter(fit -> fit != Fit.SET)
            .map(fit -> refusal(fit, Line.NONE, Editor.OffGrid.SIDE)), Arrays.stream(Fit.values())
            .map(TypingPart::waitingHint), Stream.of(Labels.of("clip.typing"), Labels.of("clip.first_line"),
            Labels.said("clip.line_full", Typing.LINE_LENGTH), Labels.of("hint.text.off_grid.smallest"),
            Labels.of("hint.text.off_grid.lines"), Labels.of("hint.text.off_grid.lines.smallest"),
            Labels.of("hint.text.off_grid.letters"), Labels.of("hint.text.off_grid.letters.smallest")))
            .flatMap(hints -> hints);
    }

    /**
     * Why the text typed on the board won't set where it stands, or why text waiting for the text tool under another
     * wasn't placed, or that it would be now; with nothing typed yet, that its letters are too tall for the grid where
     * even its shortest are; none where it sets, or nothing is typed and its shortest letters fit.
     */
    Optional<Component> refusal(Editor editor) {
        return refusedAt(editor).map(fit -> refusal(fit, editor.line(), offGridOf(editor)))
            .or(() -> tooTallBlank(editor)).or(() -> waiting(editor));
    }

    /** Characters typed: on the board while text is typed there; whether they were. */
    boolean typed(String characters) {
        if (!host.gestures().type(characters)) {
            return false;
        }
        changed();
        return true;
    }

    /**
     * Where text typed on the board stands and whether it sets there (x,y,fit), or else where a click would put a
     * caret (x,y,caret), as last drawn, for the play tests.
     */
    String report() {
        return letteringSaid;
    }

    /** Where the text typed stands and its caret's line and column (x,y,row,column) while it is typed; else empty. */
    String caretReport() {
        Gestures gestures = host.gestures();
        return gestures.typingAt().map(at -> at.x() + "," + at.y() + "," + gestures.typing().row() + ","
            + gestures.typing().column()).orElse("");
    }

    // Why the text typed on the board isn't set, said under the grid: off the grid, whether a line alone is too tall
    // for it, the lines together, or a line too wide, and where that is in a font already at its smallest, above the
    // lettering's, saying so, and to pick another font.
    private static Component refusal(Fit fit, Line line, Editor.OffGrid way) {
        boolean smallest = line.height() == line.style().smallest()
            && line.style().smallest() > Lettering.HEIGHTS.get(0);
        if (fit == Fit.OFF_GRID && way == Editor.OffGrid.LETTERS) {
            return Labels.of(smallest ? "hint.text.off_grid.letters.smallest" : "hint.text.off_grid.letters");
        }
        if (fit == Fit.OFF_GRID && way == Editor.OffGrid.LINES) {
            return Labels.of(smallest ? "hint.text.off_grid.lines.smallest" : "hint.text.off_grid.lines");
        }
        if (fit == Fit.OFF_GRID && smallest) {
            return Labels.of("hint.text.off_grid.smallest");
        }
        return fit == Fit.PAST_LIMITS ? Labels.said("hint.text.past_limits", Limits.MAX_TUBES,
            Limits.MAX_POINTS) : Labels.of("hint.text." + fit.name());
    }

    // Why the text typed on the board waiting for the text tool wasn't placed, or that it would be now, said under the
    // grid.
    private static Component waitingHint(Fit fit) {
        return fit == Fit.PAST_LIMITS ? Labels.said("hint.text.waiting.past_limits",
            Limits.MAX_TUBES, Limits.MAX_POINTS) : Labels.of("hint.text.waiting." + fit.name());
    }

    /** The design shown while text is typed on the board at a place, the text set in it where it sets. */
    Design shown(Editor editor, Point at) {
        return typingLook(editor, at).shown();
    }

    // How text typed on the board at a place shows: worked out again only for another editor or place.
    private TypingLook typingLook(Editor editor, Point at) {
        if (typingLook == null || editor != typingLook.editor() || !at.equals(typingLook.at())) {
            typingLook = new TypingLook(editor, at, editor.typingShown(at), editor.typingTubes(at));
        }
        return typingLook;
    }

    /**
     * How text typed on the board shows, for an editor and the place its first line's top left stands: the design
     * with it set where it sets, and its tubes, drawn unlit where it doesn't.
     */
    private record TypingLook(Editor editor, Point at, Design shown, List<Tube> tubes) {
    }

    // Text typed on the board waiting for the text tool while another is in hand, said: why it wasn't placed, or that
    // it would be now.
    private Optional<Component> waiting(Editor editor) {
        return host.gestures().isTyping() ? Optional.empty()
            : host.gestures().typedAt().map(at -> waitingHint(fitAt(editor, at)));
    }

    // Why the text typed on the board won't set where it stands, if it won't: none while nothing but spaces is typed.
    private Optional<Fit> refusedAt(Editor editor) {
        Fit fit = host.gestures().typingAt().map(at -> fitAt(editor, at)).orElse(Fit.SET);
        boolean refused = fit != Fit.SET && !(fit == Fit.EMPTY && host.gestures().typing().isBlank());
        return refused ? Optional.of(fit) : Optional.empty();
    }

    // With nothing typed yet, that even the line's shortest letters are too tall for the grid, as a line of them would
    // be: to make the letters smaller, or at the font's smallest, to pick another. Asked again only for another editor,
    // as it lays a letter out.
    private Optional<Component> tooTallBlank(Editor editor) {
        if (!host.gestures().isTyping() || !host.gestures().typing().isBlank()) {
            return Optional.empty();
        }
        if (editor != tooTallEditor) {
            tooTall = editor.lettersTooTall();
            tooTallEditor = editor;
        }
        return tooTall ? Optional.of(refusal(Fit.OFF_GRID, editor.line(), Editor.OffGrid.LETTERS)) : Optional.empty();
    }

    // Which way the text typed doesn't fit the grid: asked again only for another editor, as it lays the text out.
    private Editor.OffGrid offGridOf(Editor editor) {
        if (editor != offGridEditor) {
            offGrid = editor.letteringOffGrid();
            offGridEditor = editor;
        }
        return offGrid;
    }

    // Whether the text typed sets with its top left at a point, or why not: asked again only for another editor or
    // point, as finding where its glass would press takes a while on a full design and a frame asks more than once.
    private Fit fitAt(Editor editor, Point at) {
        if (editor != fitEditor || !at.equals(fitPoint)) {
            fit = editor.letteringFit(at);
            fitEditor = editor;
            fitPoint = at;
        }
        return fit;
    }

    /**
     * Where a click would put a caret on the board: the point snapped under the mouse, finely with Shift, placed as the
     * text typed that doesn't set would be, moved there, or as a new line would be, while the text tool is in hand and
     * nothing lies over the grid, a menu as little as a panel, as a click there would shut it; null otherwise. Worked
     * out again only for another editor, point or text's place.
     */
    @Nullable
    Point caretAt(Grid grid, double mouseX, double mouseY) {
        Editor editor = host.gestures().editor();
        boolean over = editor.tool() == Tool.TEXT && host.stageClear()
            && grid.contains(mouseX, mouseY, DesignerHost.REACH);
        if (!over) {
            return null;
        }
        Point at = Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), host.hasShift());
        Optional<Point> typed = host.gestures().typedAt();
        if (editor != markEditor || !at.equals(markFrom) || !typed.equals(markTyped)) {
            mark = refusedAt(editor).isPresent() ? editor.letteringPlace(at, host.gestures().typing().row())
                : editor.writing("").letteringPlace(at);
            markEditor = editor;
            markFrom = at;
            markTyped = typed;
        }
        return mark;
    }

    /**
     * Where a click would put a caret on the board, marked; and the text typed there, the box its key points reach
     * outlined, in spark where it sets and dashed where it doesn't, kept within the grid's room, off the columns beside
     * it, the text itself drawn unlit where it doesn't set, with its caret in the next tube's color, steady while
     * typing and blinking after. Text waiting for the text tool while another is in hand is drawn unlit, without one.
     */
    void draw(GuiGraphics graphics, Grid grid, Editor editor, @Nullable Point hovered) {
        Optional<Point> typedAt = host.gestures().typedAt();
        letteringSaid = typedAt.map(at -> at.x() + "," + at.y() + ","
            + fitAt(editor, at).name().toLowerCase(Locale.ROOT))
            .orElse(hovered == null ? "" : hovered.x() + "," + hovered.y() + ",caret");
        if (hovered != null) {
            BoardMarks.marker(graphics, grid.heldAcross(grid.screenX(hovered.x()), 0),
                grid.heldDown(grid.screenY(hovered.y()), 0), true);
        }
        if (typedAt.isEmpty()) {
            return;
        }
        Point at = typedAt.get();
        boolean typing = host.gestures().isTyping();
        boolean sets = typing && fitAt(editor, at) == Fit.SET;
        int pad = grid.scale() + 1;
        editor.letteringBox(at).ifPresent(box -> BoardMarks.outlineWithin(graphics, host.controls().room().corners(),
            new int[] {grid.screenX(box.left()) - pad, grid.screenY(box.top()) - pad, grid.screenX(box.right()) + pad,
                grid.screenY(box.bottom()) + pad},
            sets));
        if (!sets) {
            int[] room = host.controls().room().corners();
            Paint.fill(graphics, HollowTubes.of(grid, typingLook(editor, at).tubes()).stream()
                .filter(fill -> fill.x0() >= room[0] && fill.y0() >= room[1] && fill.x1() <= room[2]
                    && fill.y1() <= room[3])
                .toList());
        }
        long now = DesignerKeys.now();
        if (typing && (now - typingChangedAt < CARET_STEADY || now / CARET_BLINK % 2 == 0)) {
            drawCaret(graphics, grid, editor, at);
        }
    }

    // The caret of text typed on the board, its first line's top left at a place: a line the letters' height, where
    // Lettering puts it after the glyph before it ({@link Lettering#caret}), in the next tube's color; kept within the
    // grid's room, as the letters drawn unlit are, cut where it runs past it, and where it lies wholly past its top or
    // bottom, a short dashed stub in the refusal's color at that edge, so it still shows where typing goes.
    private void drawCaret(GuiGraphics graphics, Grid grid, Editor editor, Point at) {
        Typing typing = host.gestures().typing();
        Lettering.Style style = editor.line().style();
        int height = editor.line().height();
        int top = at.y() - typing.row() * Lettering.leading(style, height);
        double caret = Lettering.caret(style, typing.lines().get(typing.row()), typing.column(), height);
        int[] room = host.controls().room().corners();
        int x = Math.max(room[0], Math.min(room[2] - 1, grid.screenX(at.x() + caret)));
        int y0 = Math.max(room[1], Math.min(room[3], grid.screenY(top)));
        int y1 = Math.max(room[1], Math.min(room[3], grid.screenY(top - height)));
        if (y1 > y0) {
            Paint.fill(graphics, List.of(new Chrome.Fill(x, y0, x + 1, y1, 0xFF000000 | editor.color())));
            return;
        }
        boolean below = y0 == room[3];
        List<Chrome.Fill> stub = new ArrayList<>();
        for (int dash = 0; dash < CARET_STUB; dash += 2) {
            int y = below ? room[3] - 1 - dash : room[1] + dash;
            stub.add(new Chrome.Fill(x, y, x + 1, y + 1, Chrome.REFUSED));
        }
        Paint.fill(graphics, stub);
    }

    /**
     * The line typed on the board read out once typing pauses, with how far into it the caret stands, as the game's
     * fields are read.
     */
    void narrate() {
        if (typingNarrated || DesignerKeys.now() - typingChangedAt < NARRATION_PAUSE) {
            return;
        }
        typingNarrated = true;
        if (host.gestures().isTyping()) {
            Typing typing = host.gestures().typing();
            String line = typing.lines().get(typing.row());
            host.say(Labels.said("typing.narration", line, typing.column(), line.length()));
        }
    }

    /** A caret put by a click, nothing typed there yet: it shows steady a while, as a caret moved does. */
    void caretPut() {
        typingChangedAt = DesignerKeys.now();
    }

    /**
     * The text typed on the board or its caret changed: the caret shows steady a while, and the narrator reads anew.
     */
    void changed() {
        typingChangedAt = DesignerKeys.now();
        typingNarrated = false;
    }

    /**
     * A key while text is typed on the board: a typing key edits it or moves its caret, and Escape sets it and undo
     * throws it away, as Gestures has them. Every other key but Tab is taken too, doing nothing, so a button in focus
     * takes no Space or Enter; a key doing nothing, as Shift alone, leaves the caret's blink and the narrator be.
     */
    boolean keyed(int key, @Nullable String typed, boolean shortcut, boolean shift) {
        Optional<TypingKey> typing = shortcut ? Optional.empty() : Gestures.typingKeyOf(DesignerKeys.named(key));
        Optional<Key> gesture = Gestures.keyOf(DesignerKeys.named(key), typed, shortcut, shift);
        if (gesture.equals(Optional.of(Key.PASTE))) {
            pasted();
            return true;
        }
        boolean took = typing.isPresent() ? host.gestures().typingKey(typing.get())
            : gesture.isPresent() && host.gestures().key(gesture.get(), shift);
        if (took) {
            changed();
        }
        return key != InputConstants.KEY_TAB;
    }

    // Ctrl+V while text is typed on the board: as much of the clipboard's first line as the line has room for typed
    // at the caret, the hint saying where some of it, or the lines after it, were left out; tubes copied type nothing,
    // the hint saying to paste them with Edit.
    private void pasted() {
        String text = clipboard.text();
        if (DesignClips.unclip(text).isPresent()) {
            host.refuse(Labels.of("clip.typing"));
            return;
        }
        String[] lines = text.split("\\R", -1);
        Typing before = host.gestures().typing();
        int left = host.gestures().typePasted(lines[0]);
        if (!host.gestures().typing().equals(before)) {
            changed();
        }
        if (left > 0) {
            host.tell(Labels.said("clip.line_full", Typing.LINE_LENGTH));
        } else if (Arrays.stream(lines).skip(1).anyMatch(line -> !line.isBlank())) {
            host.tell(Labels.of("clip.first_line"));
        }
    }
}
