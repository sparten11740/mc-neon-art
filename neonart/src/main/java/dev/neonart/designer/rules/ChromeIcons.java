package dev.neonart.designer.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.shapes.rules.Frames;
import java.util.List;

/**
 * The designer's chrome's icons: 1 unit pixel art of {@link #GLYPH} square, each with an ink shadow a unit down and
 * right as the chrome's text has, in a row per tint, as one picture for one texture, drawn a texel to a unit. What an
 * icon draws, its glyph and its shadow, leaves as many clear rows of its {@link #CELL} above as below, and as many
 * columns left as right, as a label's capitals and their shadow stand in a button's middle, so a cell centered in a
 * button centers its icon exactly: a glyph spans an odd count of rows and of columns. A
 * control's icon is in the label's color for its state, spark where it is selected, as a selected label is, the light
 * pink kept for the rim and bars round it; never in a swatch's color.
 */
public final class ChromeIcons implements Picture {
    /** An icon's side, in texels. */
    public static final int GLYPH = 9;
    /** An icon's cell, its shadow included, in texels. */
    public static final int CELL = GLYPH + 1;
    // The tints, a row each: a label's, a selected control's, a disabled one's.
    private static final List<Integer> TINTS = List.of(Chrome.TEXT, Chrome.SPARK, Chrome.DISABLED);
    private static final ChromeIcons PAINTED = new ChromeIcons();
    // The delays' dials, by the twelfths of the cycle each shows.
    private static final List<Icon> DELAYS = List.of(Icon.DELAY_0, Icon.DELAY_1, Icon.DELAY_2, Icon.DELAY_3,
        Icon.DELAY_4, Icon.DELAY_5, Icon.DELAY_6, Icon.DELAY_7, Icon.DELAY_8, Icon.DELAY_9, Icon.DELAY_10,
        Icon.DELAY_11);
    private final int[] pixels = new int[width() * height()];

    /** An icon, by its glyph's rows from the top, a lit texel an X. */
    public enum Icon {
        DRAW("......XX.", ".....X..X", "....X..X.", "...X..X..", "..X..X...", ".X..X....", ".XXX.....", "XX.......",
            "X........"),
        EDIT("..X......", "..XX.....", "..XXX....", "..XXXX...", "..XXXXX..", "..XXX....", "..X.XX...", ".....XX..",
            "......X.."),
        SHAPES(".........", ".XX...XX.", "X..X.X..X", "X...X...X", ".X.....X.", "..X...X..", "...X.X...", "....X....",
            "........."),
        TEXT("XXXXXXXXX", "X...X...X", "....X....", "....X....", "....X....", "....X....", "....X....", "....X....",
            "...XXX..."),
        UNDO("..X......", ".XX......", "XXXXXXX..", ".XX....X.", "..X.....X", "........X", "........X", ".......X.",
            "....XXX.."),
        REDO("......X..", "......XX.", "..XXXXXXX", ".X....XX.", "X.....X..", "X........", "X........", ".X.......",
            "..XXX...."),
        CLEAR("...XXX...", "XXXXXXXXX", ".........", ".XXXXXXX.", ".X.X.X.X.", ".X.X.X.X.", ".X.X.X.X.", ".X.X.X.X.",
            ".XXXXXXX."),
        THIN(".........", ".........", ".........", ".........", ".XXXXXXX.", ".........", ".........", ".........",
            "........."),
        REGULAR(".........", ".........", ".........", ".XXXXXXX.", ".XXXXXXX.", ".XXXXXXX.", ".........", ".........",
            "........."),
        BOLD(".........", ".........", ".XXXXXXX.", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", ".........",
            "........."),
        BOARD("XXXXXXXXX", "X.......X", "X.X...X.X", "X.......X", "X.......X", "X.......X", "X.X...X.X", "X.......X",
            "XXXXXXXXX"),
        // The backings: a clear acrylic panel cut round a tube, and a wire frame clipped to one.
        ACRYLIC("..XXXXX..", ".X.....X.", "X.......X", "X..X.X..X", "X.X.X.X.X", "X.......X", "X.......X", ".X.....X.",
            "..XXXXX.."),
        WIRE_FRAME("XXXXXXXXX", "X...X...X", "X...X...X", "X.XXXXX.X", "X.......X", "X.XXXXX.X", "X...X...X",
            "X...X...X", "XXXXXXXXX"),
        // The effects, as each lights a tube: those over time a tube's brightness along the time, over a dotted line
        // for dark, a pulse never down to it; those running along a tube an arrow, chase's in bands, write-on's lit
        // up to its head and dark past it.
        STEADY(".........", "XXXXXXXXX", ".........", ".........", ".........", ".........", ".........", "X.X.X.X.X",
            "........."),
        FLICKER(".........", "XXXXX.XXX", "....X.X..", "....X.X..", "....X.X..", "....X.X..", "....X.X..", "X.X.XXX.X",
            "........."),
        BLINK(".........", "XXX...XXX", "..X...X..", "..X...X..", "..X...X..", "..X...X..", "..X...X..", "X.XXXXX.X",
            "........."),
        PULSE(".........", "..XX.....", ".X..X....", "X...X....", ".....X..X", "......XX.", ".........", "X.X.X.X.X",
            "........."),
        CHASE(".........", ".........", "......X..", ".......X.", "XX.XX.XXX", ".......X.", "......X..", ".........",
            "........."),
        WRITE_ON(".........", ".........", "....X....", "....XX...", "XXXXXXX.X", "....XX...", "....X....", ".........",
            "........."),
        // A delay, the share of its cycle a tube is set back, as a dial filled clockwise from its top by that share:
        // none an empty dial, eleven twelfths all but its last wedge.
        DELAY_0("...XXX...", ".XX...XX.", ".X.....X.", "X.......X", "X.......X", "X.......X", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        DELAY_1("...XXX...", ".XX.XXXX.", ".X..XX.X.", "X...X...X", "X...X...X", "X.......X", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        DELAY_2("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XX..X", "X...X...X", "X.......X", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        DELAY_3("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X.......X", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        DELAY_4("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X.....XXX", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        DELAY_5("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X....XXXX", ".X....XX.", ".XX...XX.",
            "...XXX..."),
        DELAY_6("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X...XXXXX", ".X..XXXX.", ".XX.XXXX.",
            "...XXX..."),
        DELAY_7("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X...XXXXX", ".X.XXXXX.", ".XXXXXXX.",
            "...XXX..."),
        DELAY_8("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "X...XXXXX", "X..XXXXXX", ".XXXXXXX.", ".XXXXXXX.",
            "...XXX..."),
        DELAY_9("...XXX...", ".XX.XXXX.", ".X..XXXX.", "X...XXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", ".XXXXXXX.",
            "...XXX..."),
        DELAY_10("...XXX...", ".XX.XXXX.", ".X..XXXX.", "XXX.XXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", ".XXXXXXX.",
            "...XXX..."),
        DELAY_11("...XXX...", ".XX.XXXX.", ".XX.XXXX.", "XXXXXXXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", ".XXXXXXX.",
            "...XXX..."),
        // The speeds, as a gauge's needle: back for slow, up for normal, forward for fast.
        SLOW(".........", ".........", "...XXX...", ".XX...XX.", ".XX....X.", "X..X....X", "X...X...X", ".........",
            "........."),
        NORMAL(".........", ".........", "...XXX...", ".XX.X.XX.", ".X..X..X.", "X...X...X", "X...X...X", ".........",
            "........."),
        FAST(".........", ".........", "...XXX...", ".XX...XX.", ".X....XX.", "X....X..X", "X...X...X", ".........",
            "........."),
        // The letters' height stepped down and up: shorter than the thin thickness's line, so the two never read alike.
        SMALLER(".........", ".........", ".........", ".........", "..XXXXX..", ".........", ".........", ".........",
            "........."),
        LARGER(".........", ".........", "....X....", "....X....", "..XXXXX..", "....X....", "....X....", ".........",
            "........."),
        // The lettering's styles, each a sample letter: the Tube style's A, round-cornered on top as its own is;
        // Script's looped l, slanted, led in and flicked out.
        TUBE_LETTERS(".........", "..XXXXX..", ".X.....X.", ".X.....X.", ".X.....X.", ".XXXXXXX.", ".X.....X.",
            ".X.....X.", "........."),
        SCRIPT_LETTERS(".....XX..", "....X..X.", "....X..X.", "...X..X..", "...X.X...", "..XXX....", ".X.X.....",
            "X..X...X.", "....XXX.."),
        // The ways of answering redstone, each a torch: lit; lit with a spark beside its foot, as it follows the
        // signal; dark with that spark, as it goes out on one. The dark one stands a unit up and right, its ink as near
        // its cell's middle as a mark an even number of units wide can.
        ALWAYS_ON(".X.....X.", "...XXX...", "X..XXX..X", "...XXX...", "....X....", "....X....", "....X....",
            "....X....", "....X...."),
        ON_WHILE_POWERED(".X.....X.", "...XXX...", "X..XXX..X", "...XXX...", "....X....", "....X....", ".X..X....",
            "XXX.X....", ".X..X...."),
        OFF_WHILE_POWERED("....XXX..", "....X.X..", "....XXX..", ".....X...", ".....X...", ".....X...", "..X..X...",
            ".XXX.X...", "..X..X..."),
        LIBRARY(".........", "XXXX.....", "X...X....", "X....XXXX", "X.......X", "X.......X", "X.......X", "XXXXXXXXX",
            "........."),
        SAVE("....X....", "....X....", "....X....", "..X.X.X..", "...XXX...", "....X....", "X.......X", "X.......X",
            "XXXXXXXXX"),
        // The hours a sign is lit: a clock with hands, not a filled wedge, so it never reads as a delay's dial.
        CLOCK("...XXX...", ".XX...XX.", ".X..X..X.", "X...X...X", "X...XXX.X", "X.......X", ".X.....X.", ".XX...XX.",
            "...XXX..."),
        // The marks round the day's dial: the sun at noon, the moon at midnight, and half the sun on the horizon at
        // dawn and dusk, an arrow over it rising and setting.
        SUN("....X....", ".X.....X.", "...XXX...", "..XXXXX..", "X.XXXXX.X", "..XXXXX..", "...XXX...", ".X.....X.",
            "....X...."),
        MOON("....XXX..", "..XXX....", "..XX.....", ".XX......", ".XX......", ".XX......", "..XX.....", "..XXX....",
            "....XXX.."),
        SUNRISE("....X....", "...XXX...", "..X.X.X..", "....X....", ".........", "...XXX...", "..XXXXX..", "..XXXXX..",
            "XXXXXXXXX"),
        SUNSET("....X....", "..X.X.X..", "...XXX...", "....X....", ".........", "...XXX...", "..XXXXX..", "..XXXXX..",
            "XXXXXXXXX"),
        // The frames round a sign, each its outline in small: none a ring struck through; a straight frame the board's
        // edge without its screws; the waves and zigzags along the top and foot alone, so they read at this size;
        // deco's corners stepped in two pixels, as a step of one reads as rounded at this size.
        NO_FRAME("...XXX...", ".XX...XX.", ".X....XX.", "X....X..X", "X...X...X", "X..X....X", ".XX....X.",
            ".XX...XX.", "...XXX..."),
        FRAME_STRAIGHT("XXXXXXXXX", "X.......X", "X.......X", "X.......X", "X.......X", "X.......X", "X.......X",
            "X.......X", "XXXXXXXXX"),
        FRAME_ROUNDED("..XXXXX..", ".X.....X.", "X.......X", "X.......X", "X.......X", "X.......X", "X.......X",
            ".X.....X.", "..XXXXX.."),
        FRAME_DOUBLE("XXXXXXXXX", "X.......X", "X.XXXXX.X", "X.X...X.X", "X.X...X.X", "X.X...X.X", "X.XXXXX.X",
            "X.......X", "XXXXXXXXX"),
        FRAME_WAVY(".XX...XX.", "X..XXX..X", "X.......X", "X.......X", "X.......X", "X.......X", "X.......X",
            "X..XXX..X", ".XX...XX."),
        FRAME_ZIGZAG("X...X...X", "XX.X.X.XX", "X.X...X.X", "X.......X", "X.......X", "X.......X", "X.X...X.X",
            "XX.X.X.XX", "X...X...X"),
        FRAME_SCALLOPED(".XX...XX.", "X..X.X..X", "X...X...X", "X.......X", "X.......X", "X.......X", "X...X...X",
            "X..X.X..X", ".XX...XX."),
        FRAME_DASHED("XX.XXX.XX", "X.......X", ".........", "X.......X", "X.......X", "X.......X", ".........",
            "X.......X", "XX.XXX.XX"),
        FRAME_DECO("..XXXXX..", "..X...X..", "XXX...XXX", "X.......X", "X.......X", "X.......X", "XXX...XXX",
            "..X...X..", "..XXXXX..");

        private final List<String> rows;

        Icon(String... rows) {
            this.rows = List.of(rows);
        }

        /** Whether the glyph's texel at a place, from its top left, is lit. */
        public boolean lit(int x, int y) {
            return x >= 0 && y >= 0 && x < GLYPH && y < GLYPH && rows.get(y).charAt(x) == 'X';
        }

        /** The glyph's rows from the top, a lit texel an X. */
        public List<String> rows() {
            return rows;
        }
    }

    private ChromeIcons() {
        for (Icon icon : Icon.values()) {
            for (int tint = 0; tint < TINTS.size(); tint++) {
                paint(icon, u(icon), tint * CELL, TINTS.get(tint));
            }
        }
    }

    /** The icon showing how an effect lights a tube. */
    public static Icon of(Effect effect) {
        return switch (effect) {
            case STEADY -> Icon.STEADY;
            case FLICKER -> Icon.FLICKER;
            case BLINK -> Icon.BLINK;
            case PULSE -> Icon.PULSE;
            case CHASE -> Icon.CHASE;
            case WRITE_ON -> Icon.WRITE_ON;
        };
    }

    /** The dial showing a delay, in twelfths of a cycle, as the share of the cycle it sets a tube back. */
    public static Icon delay(int twelfths) {
        return DELAYS.get(twelfths);
    }

    /** The gauge showing a speed. */
    public static Icon of(Speed speed) {
        return switch (speed) {
            case SLOW -> Icon.SLOW;
            case NORMAL -> Icon.NORMAL;
            case FAST -> Icon.FAST;
        };
    }

    /** The sample letter showing a lettering style. */
    public static Icon of(Lettering.Style style) {
        return switch (style) {
            case TUBE -> Icon.TUBE_LETTERS;
            case SCRIPT -> Icon.SCRIPT_LETTERS;
        };
    }

    /** The icon showing what stands behind a design's tubes. */
    public static Icon of(Backing backing) {
        return switch (backing) {
            case BOARD -> Icon.BOARD;
            case ACRYLIC -> Icon.ACRYLIC;
            case NONE -> Icon.WIRE_FRAME;
        };
    }

    /** The torch showing how a sign answers redstone. */
    public static Icon of(Switching switching) {
        return switch (switching) {
            case ALWAYS_ON -> Icon.ALWAYS_ON;
            case ON_WHILE_POWERED -> Icon.ON_WHILE_POWERED;
            case OFF_WHILE_POWERED -> Icon.OFF_WHILE_POWERED;
        };
    }

    /** The mark of the day's dial at a quarter. */
    public static Icon of(DayDial.Mark mark) {
        return switch (mark) {
            case SUN -> Icon.SUN;
            case MOON -> Icon.MOON;
            case SUNRISE -> Icon.SUNRISE;
            case SUNSET -> Icon.SUNSET;
        };
    }

    /** The outline showing a frame's style. */
    public static Icon of(Frames.Style style) {
        return switch (style) {
            case STRAIGHT -> Icon.FRAME_STRAIGHT;
            case ROUNDED -> Icon.FRAME_ROUNDED;
            case DOUBLE -> Icon.FRAME_DOUBLE;
            case WAVY -> Icon.FRAME_WAVY;
            case ZIGZAG -> Icon.FRAME_ZIGZAG;
            case SCALLOPED -> Icon.FRAME_SCALLOPED;
            case DASHED -> Icon.FRAME_DASHED;
            case DECO -> Icon.FRAME_DECO;
        };
    }

    /** Every icon in every tint, painted once. */
    public static ChromeIcons of() {
        return PAINTED;
    }

    /** The left of an icon's cell, in texels. */
    public static int u(Icon icon) {
        return icon.ordinal() * CELL;
    }

    /** The top of the row of icons tinted for a control's state, in texels. */
    public static int v(Chrome.State state) {
        int tint = switch (state) {
            case SELECTED -> 1;
            case DISABLED -> 2;
            default -> 0;
        };
        return tint * CELL;
    }

    // An icon's cell painted at a place: its shadow in ink, then its glyph over it in a tint.
    private void paint(Icon icon, int left, int top, int tint) {
        for (int y = 0; y < CELL; y++) {
            for (int x = 0; x < CELL; x++) {
                int argb = icon.lit(x, y) ? tint : icon.lit(x - 1, y - 1) ? Chrome.INK : 0;
                pixels[(top + y) * width() + left + x] = argb;
            }
        }
    }

    @Override
    public int width() {
        return Icon.values().length * CELL;
    }

    @Override
    public int height() {
        return TINTS.size() * CELL;
    }

    @Override
    public int[] pixels() {
        return pixels;
    }
}
