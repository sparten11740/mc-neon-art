package dev.neonart.designer.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Where the designer's controls lie on a screen, grouped by what they act on, in the screen's units: along the top the
 * sign's own (its size, board, frame, how it answers redstone and the hours it is lit), the title or bill, then undo
 * and redo and the library; down the left a rail of the tools, Clear at its foot, away from Undo; down the right the
 * tube's look (the palette, the thicknesses, the effect, its delay and speed) and the text tool's letters (their font,
 * then their size); along the bottom the status line, then Done and Cancel; the stage for the canvas between. Each
 * group stands in a tray, with a gap of the panel between trays. The palette's fifteen swatches,
 * {@link #SWATCHES_ACROSS} to a row, are as large as the screen's height leaves room for, down to
 * {@link #SMALLEST_SWATCH}, centered in the inspector. The library panel opens on the stage: its Templates and Saved
 * tabs along its top, the templates' shelf under them; and on Saved, the name and Save under the tabs, the saved
 * designs' shelf under those. Where the inspector's column has room, its tube's controls and its text's stand as two
 * groups, each under a label, apart.
 */
public record DesignerLayout(Box size, Box board, Box frame, Box redstone, Box hours, Box undo, Box redo, Box library,
    List<Box> tools, Box clear, int swatch, Box palette, List<Box> strokes, Box effect, List<Box> timing,
    List<Box> groups, Box font, Box smaller,
    Box larger, Box room, Box templates, Box saved, Box templateShelf, Box name, Box save, Box shelf, Box status,
    int statusRows, Box done, Box cancel,
    int titleFrom, int titleTo, List<Box> trays) {
    /** The screen's edge kept clear. */
    public static final int PAD = 6;
    /** A button's height. */
    public static final int BUTTON = 20;
    /** The gap between the controls of a group. */
    public static final int GAP = 2;
    /** How far a tray reaches round the controls in it. */
    public static final int TRAY = 3;
    /** The gap between the groups of one tray. */
    public static final int SECTION = 4;
    /** The step between the status line's rows: two of them as high as a button. */
    public static final int HINT = 11;
    /** The smallest a palette's swatch is. */
    public static final int SMALLEST_SWATCH = 12;
    /** The largest a palette's swatch is: three to a row as wide as the inspector's least width. */
    public static final int LARGEST_SWATCH = 22;
    /** The swatches to a row: three, so fifteen fill five rows, each as large as the inspector leaves room for. */
    public static final int SWATCHES_ACROSS = 3;
    /** The palette's rows. */
    public static final int SWATCH_ROWS = (Palette.SWATCHES.size() + SWATCHES_ACROSS - 1) / SWATCHES_ACROSS;
    /** The least width of a screen whose rail shows its tools' names beside their icons. */
    public static final int NAMED_RAIL = 640;
    // The room between two trays: each one's reach and the panel's gap of two between.
    private static final int APART = 2 * TRAY + 2;
    // The font's line height.
    private static final int LINE = 9;
    // The narrowest a text button at the foot is, and the size button.
    private static final int FOOT_BUTTON = 56;
    // How far Done, the primary, stands from Cancel, in units: apart enough to read as its own.
    private static final int BESIDE_PRIMARY = 8;
    private static final int SIZE_BUTTON = 36;
    // The inspector's least width, which shows the thicknesses' icons.
    private static final int INSPECTOR = 70;
    // The library's name field at its widest, and how far Save stands beside it, in units: a name's room, with Save
    // close enough to read as its button.
    private static final int NAME_ACROSS = 160;
    private static final int BESIDE_NAME = 4;
    // A group's label in the inspector and the gap under it; how far the text's group stands under the tube's.
    private static final int LABEL_ROW = LINE + GAP;
    private static final int BETWEEN_GROUPS = 10;
    // What labeling the groups adds to the inspector's height: a label over each, the wider gap between them.
    private static final int GROUPING = 2 * LABEL_ROW + BETWEEN_GROUPS - SECTION;
    // The inspector's controls under the palette, as high as they stand: the thicknesses, the effect, its delay and
    // speed on a row of their own, the letters' font and their size's buttons, with the gaps between.
    private static final int UNDER_PALETTE = SECTION + BUTTON + GAP + BUTTON + GAP + BUTTON + SECTION + BUTTON + GAP
        + BUTTON;
    // As high, where the delay and the speed share the effect's row.
    private static final int SHARING = UNDER_PALETTE - GAP - BUTTON;

    /** A box on the screen, from its top left, so wide and high. */
    public record Box(int x, int y, int width, int height) {
        /** Its right edge, past its last unit. */
        public int right() {
            return x + width;
        }

        /** Its bottom edge, past its last unit. */
        public int bottom() {
            return y + height;
        }

        /** Its corners as left, top, right, bottom. */
        public int[] corners() {
            return new int[] {x, y, right(), bottom()};
        }

        /** Whether a place lies within it: on its left or top edge, short of its right and bottom. */
        public boolean contains(double atX, double atY) {
            return atX >= x && atX < right() && atY >= y && atY < bottom();
        }

        /** Whether it overlaps another. */
        public boolean overlaps(Box other) {
            return x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom();
        }

        /** The box reaching so far round it on every side. */
        public Box grown(int by) {
            return new Box(x - by, y - by, width + 2 * by, height + 2 * by);
        }
    }

    /**
     * The labels' widths a layout leaves room for, in the screen's units, in the player's language, each button as
     * wide as its face shows them ({@link ButtonFace#width}): the size button's widest label, Done's and Cancel's,
     * Save's, the widest tool's name, which the rail shows beside its icon on a screen at least {@link #NAMED_RAIL}
     * wide, and elsewhere a button's side, the icon alone; the library's wider tab's; the widest effect's name,
     * shown beside its icon on the effect button; the widest font's name, beside its sample letter on the font
     * button; and the board's word, the frame's, the widest redstone mode's name and the widest the hours lit read,
     * shown beside their icons on the top bar where the rail names its tools, so the bar keeps still as the mode
     * changes.
     */
    public record Widths(int size, int done, int cancel, int save, int rail, int tab, int effect, int font,
        int board, int frame, int mode, int hours) {
    }

    /**
     * The layout on a screen of a size, for labels so wide, the status line as many rows as its longest hint wraps to
     * at a width.
     */
    public static DesignerLayout fit(int width, int height, Widths widths, IntUnaryOperator statusRows) {
        int top = PAD;
        boolean named = width >= NAMED_RAIL;
        int rail = named ? ButtonFace.width(true, widths.rail()) : BUTTON;
        Box size = new Box(PAD, top, Math.max(SIZE_BUTTON, ButtonFace.width(false, widths.size())), BUTTON);
        Box board = new Box(size.right() + GAP, top, named ? ButtonFace.width(true, widths.board()) : BUTTON, BUTTON);
        Box frame = new Box(board.right() + GAP, top, named ? ButtonFace.width(true, widths.frame()) : BUTTON, BUTTON);
        Box redstone = new Box(frame.right() + GAP, top, named ? ButtonFace.width(true, widths.mode()) : BUTTON,
            BUTTON);
        Box hours = new Box(redstone.right() + GAP, top, named ? ButtonFace.width(true, widths.hours()) : BUTTON,
            BUTTON);
        Box library = new Box(width - PAD - BUTTON, top, BUTTON, BUTTON);
        Box redo = new Box(library.x() - APART - BUTTON, top, BUTTON, BUTTON);
        Box undo = new Box(redo.x() - GAP - BUTTON, top, BUTTON, BUTTON);
        int footTop = height - PAD - BUTTON;
        int cancelWidth = Math.max(FOOT_BUTTON, ButtonFace.width(false, widths.cancel()));
        int doneWidth = Math.max(FOOT_BUTTON, ButtonFace.width(false, widths.done()));
        Box cancel = new Box(width - PAD - cancelWidth, footTop, cancelWidth, BUTTON);
        Box done = new Box(cancel.x() - BESIDE_PRIMARY - doneWidth, footTop, doneWidth, BUTTON);
        int statusWidth = done.x() - APART - PAD;
        int rows = Math.max(1, statusRows.applyAsInt(statusWidth));
        int statusHeight = rows * HINT - (HINT - LINE);
        Box status = new Box(PAD, Math.min(footTop + (BUTTON - LINE) / 2, height - PAD - statusHeight), statusWidth,
            statusHeight);
        int middleTop = top + BUTTON + APART;
        // The inspector stands over Cancel, down to the foot's buttons; the rail and the stage over the status line.
        int inspectorBottom = footTop - APART;
        int middleBottom = Math.min(footTop, status.y()) - APART;
        // The delay and the speed on a row of their own where the column holds it with the smallest swatches;
        // otherwise beside the effect, its icon alone. The groups labeled where the column holds their labels too;
        // otherwise not, so the swatches keep their room.
        int column = inspectorBottom - middleTop;
        boolean apart = palette(SMALLEST_SWATCH) + UNDER_PALETTE <= column;
        int under = apart ? UNDER_PALETTE : SHARING;
        boolean grouped = palette(SMALLEST_SWATCH) + under + GROUPING <= column;
        int swatch = swatch(column - (grouped ? GROUPING : 0), under);
        int swatches = SWATCHES_ACROSS * swatch + (SWATCHES_ACROSS - 1) * GAP;
        int widest = Math.max(Math.max(INSPECTOR, ButtonFace.width(true, Math.max(widths.effect(), widths.font()))),
            swatches);
        // A unit wider where the palette would leave an odd unit over, so it stands in the column's middle exactly.
        int across = widest + (widest - swatches) % 2;
        int inspectorLeft = width - PAD - across;
        Box palette = new Box(inspectorLeft + (across - swatches) / 2, middleTop + (grouped ? LABEL_ROW : 0),
            swatches, palette(swatch));
        List<Box> strokes = row(inspectorLeft, palette.bottom() + SECTION, across, 3);
        List<Box> look = row(inspectorLeft, strokes.get(0).bottom() + GAP, across, 3);
        Box effect = apart ? new Box(inspectorLeft, look.get(0).y(), across, BUTTON) : look.get(0);
        List<Box> timing = apart ? row(inspectorLeft, effect.bottom() + GAP, across, 2) : look.subList(1, 3);
        Box textLabel = new Box(inspectorLeft, timing.get(0).bottom() + BETWEEN_GROUPS, across, LINE);
        List<Box> groups = grouped ? List.of(new Box(inspectorLeft, middleTop, across, LINE), textLabel) : List.of();
        Box font = new Box(inspectorLeft, grouped ? textLabel.y() + LABEL_ROW : timing.get(0).bottom() + SECTION,
            across, BUTTON);
        Box smaller = new Box(inspectorLeft, font.bottom() + GAP, BUTTON, BUTTON);
        Box larger = new Box(inspectorLeft + across - BUTTON, smaller.y(), BUTTON, BUTTON);
        List<Box> tools = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tools.add(new Box(PAD, middleTop + i * (BUTTON + GAP), rail, BUTTON));
        }
        Box clear = new Box(PAD, middleBottom - BUTTON, rail, BUTTON);
        int roomLeft = PAD + rail + TRAY + 2;
        Box room = new Box(roomLeft, middleTop - TRAY, inspectorLeft - TRAY - 2 - roomLeft,
            middleBottom - middleTop + 2 * TRAY);
        int tabWidth = Math.max(SIZE_BUTTON, ButtonFace.width(false, widths.tab()));
        Box templates = new Box(room.x() + TRAY, room.y() + TRAY, tabWidth, BUTTON);
        Box saved = new Box(templates.right() + GAP, templates.y(), tabWidth, BUTTON);
        Box templateShelf = new Box(room.x(), templates.bottom() + SECTION, room.width(),
            room.bottom() - templates.bottom() - SECTION);
        int saveWidth = Math.max(SIZE_BUTTON, ButtonFace.width(false, widths.save()));
        int nameWidth = Math.min(NAME_ACROSS, room.width() - 2 * TRAY - BESIDE_NAME - saveWidth);
        Box name = new Box(room.x() + TRAY, templateShelf.y(), nameWidth, BUTTON);
        Box save = new Box(name.right() + BESIDE_NAME, name.y(), saveWidth, BUTTON);
        Box shelf = new Box(room.x(), save.bottom() + SECTION, room.width(), room.bottom() - save.bottom() - SECTION);
        Box signs = span(size, hours);
        Box history = span(undo, redo);
        Box inspector = new Box(inspectorLeft, middleTop, across, inspectorBottom - middleTop);
        List<Box> trays = List.of(signs.grown(TRAY), history.grown(TRAY), library.grown(TRAY),
            span(tools.get(0), clear).grown(TRAY), inspector.grown(TRAY), span(done, cancel).grown(TRAY));
        return new DesignerLayout(size, board, frame, redstone, hours, undo, redo, library, List.copyOf(tools), clear,
            swatch, palette, strokes, effect, timing, groups, font, smaller, larger, room, templates, saved,
            templateShelf, name, save, shelf, status, rows, done, cancel, signs.right() + TRAY + PAD,
            history.x() - TRAY - PAD, trays);
    }

    /**
     * The top of a hint of so many lines on the status line: centered on Done as a button's label is, and held within
     * the status line where it has more rows than a button's height.
     */
    public int hintTop(int lines) {
        int block = (lines - 1) * HINT + LINE;
        return Math.max(status.y(), Math.min(done.y() + (BUTTON - block) / 2, status.bottom() - block));
    }

    /** A swatch's box in the palette, by its place in the palette's order. */
    public Box swatchBox(int index) {
        return new Box(palette.x() + index % SWATCHES_ACROSS * (swatch + GAP),
            palette.y() + index / SWATCHES_ACROSS * (swatch + GAP), swatch, swatch);
    }

    /**
     * Whether the effect's button is the column's width, its name beside its icon: where its delay and speed stand on
     * a row under it, not beside it.
     */
    public boolean effectNamed() {
        return timing.get(0).y() > effect.y();
    }

    /** Every box a control takes, for checking that none overlaps another or leaves the screen's edge. */
    public List<Box> controls() {
        List<Box> controls = new ArrayList<>(List.of(size, board, frame, redstone, hours, undo, redo, library, clear,
            effect, font, smaller, larger, done, cancel));
        controls.addAll(tools);
        controls.addAll(strokes);
        controls.addAll(timing);
        controls.add(palette);
        return controls;
    }

    // How high the palette stands with swatches so large.
    private static int palette(int swatch) {
        return SWATCH_ROWS * swatch + (SWATCH_ROWS - 1) * GAP;
    }

    // The largest swatch the inspector's controls, so high, fit under in a height, down to the smallest.
    private static int swatch(int height, int under) {
        for (int side = LARGEST_SWATCH; side > SMALLEST_SWATCH; side--) {
            if (palette(side) + under <= height) {
                return side;
            }
        }
        return SMALLEST_SWATCH;
    }

    // A row of buttons sharing a width, the last taking what is left over.
    private static List<Box> row(int x, int y, int width, int count) {
        int each = (width - (count - 1) * GAP) / count;
        List<Box> boxes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int left = x + i * (each + GAP);
            boxes.add(new Box(left, y, i == count - 1 ? x + width - left : each, BUTTON));
        }
        return List.copyOf(boxes);
    }

    // The box spanning two, the first its top left and the second its bottom right.
    private static Box span(Box first, Box last) {
        return new Box(first.x(), first.y(), last.right() - first.x(), last.bottom() - first.y());
    }
}
