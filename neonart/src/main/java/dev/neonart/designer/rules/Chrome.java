package dev.neonart.designer.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * How the designer's chrome is drawn, as fills of the screen's units, the same on every version: a night scene lit by
 * the mod's own light, in the identity's colors for hue 340. The screen is a plum panel; controls stand in trays of the
 * night's ground, each with a 1 unit ink border whose corner units are left out, as the icons' outlines are rounded;
 * pictures (the canvas, swatches, cells) keep square corners. The light pink marks state only: the one picked of
 * several glows behind, in at most two flat bands, with a light rim and a lit bar along its foot, like a tube; a toggle
 * that is on keeps its raised face, lit only along its foot.
 */
public final class Chrome {
    /** The screen's panel, over the world, nearly opaque, so what lies behind never changes what reads on it. */
    public static final int BACKDROP = 0xF2260F1F;
    /** The panel's plum, opaque: a popup's, and a disabled control's face. */
    public static final int PANEL = 0xFF260F1F;
    /** The night's ground: the trays the controls stand in, and the stage round the canvas. */
    public static final int GROUND = 0xFF1D0616;
    /** The outline on everything. */
    public static final int INK = 0xFF12040E;
    /** A control's face. */
    public static final int RAISED = 0xFF341A2C;
    /** A control's face under the mouse. */
    public static final int HOVER = 0xFF44233A;
    /** The canvas's bezel and a control's lit top edge. */
    public static final int RULE = 0xFF4F3345;
    /** The lit top edge under the mouse, a step up from the rule. */
    public static final int RULE_LIT = 0xFF5A3D50;
    /** The glow behind what is selected, and a selected control's face. */
    public static final int POOL = 0xFF551C45;
    /** The glow's outer band. */
    public static final int POOL_DIM = 0xFF3D1232;
    /** The mod's own light: what is selected, and in progress. */
    public static final int LIGHT = 0xFFFF5CB4;
    /** The tube at full flash: selected labels, keyboard focus, a chosen swatch's ring. */
    public static final int SPARK = 0xFFFFD9EE;
    /** Labels and readouts. */
    public static final int TEXT = 0xFFF2E3EC;
    /** Hints, section labels, placeholders and an idle field's border. */
    public static final int MUTED = 0xFFA991A1;
    /** A disabled control's label. */
    public static final int DISABLED = 0xFF7C6675;
    /** The title, as the wordmark's accent. */
    public static final int ACCENT = 0xFFFFA2E9;
    /** What is refused, dashed: a warm off-white, never pink or red. */
    public static final int REFUSED = 0xFFFFE8C8;
    /** The canvas's block lines, the accent faint, lightening what lies under them. */
    public static final int BLOCK_LINE = 0x28FFA2E9;
    /** The canvas's snapping lines, fainter. */
    public static final int SNAP_LINE = 0x10FFA2E9;
    /** How far a dash and the gap after it run, in the screen's units. */
    public static final int DASH = 2;
    /** How far a selection bracket's spark runs along each side from its corner, in the screen's units. */
    public static final int BRACKET = 3;
    /** How far selection brackets stand outside the box they mark, their ink's outer edge, in the screen's units. */
    public static final int BRACKET_OUT = 3;

    private Chrome() {
    }

    /** A control's state, as its face shows it. */
    public enum State {
        IDLE, HOVER, SELECTED, DISABLED
    }

    /** A box filled on the screen, from its top left up to its bottom right, as ARGB. */
    public record Fill(int x0, int y0, int x1, int y1, int argb) {
    }

    /** A control's state: disabled while it is inactive, selected while it is chosen, else under the mouse or idle. */
    public static State state(boolean active, boolean chosen, boolean hovered) {
        if (!active) {
            return State.DISABLED;
        }
        return chosen ? State.SELECTED : hovered ? State.HOVER : State.IDLE;
    }

    /** The color a control's label is drawn in, in a state. */
    public static int label(State state) {
        return label(state, false);
    }

    /**
     * A button's label in a state, the primary's in the title's accent while idle or under the mouse, as Done is: pink
     * nowhere else marks a state, so it reads as the way out, not as chosen.
     */
    public static int label(State state, boolean primary) {
        return switch (state) {
            case SELECTED -> SPARK;
            case DISABLED -> DISABLED;
            default -> primary ? ACCENT : TEXT;
        };
    }

    /**
     * Where a line of the game's text goes in a box so many units high, its top: its capitals and the shadow a unit
     * under them in the box's middle, as the game sets a button's message. The font's line counts the room under its
     * letters' tails too, so halving what it leaves of the box would set the capitals a unit high.
     */
    public static int textTop(int top, int height, int lineHeight) {
        return top + (height - lineHeight) / 2 + 1;
    }

    /**
     * A button of a size at a place: an ink border without its corners round its face, a lit top edge on an idle or
     * hovered one; a selected one a light rim inside the ink and a lit bar of two along its foot, its {@link #glow}
     * drawn apart; a disabled one sunk, flat; and a spark ring outside it while the keyboard's focus is on it.
     */
    public static List<Fill> button(int x, int y, int width, int height, State state, boolean focused) {
        return button(x, y, width, height, state, false, focused);
    }

    /**
     * A button as {@link #button(int, int, int, int, State, boolean)} draws it, a toggle that is on lit along its foot
     * by a bar of two, its face idle or hovered still, with no glow or rim: on, rather than picked of several.
     */
    public static List<Fill> button(int x, int y, int width, int height, State state, boolean on, boolean focused) {
        List<Fill> fills = new ArrayList<>();
        int x1 = x + width;
        int y1 = y + height;
        int face = switch (state) {
            case HOVER -> HOVER;
            case SELECTED -> POOL;
            case DISABLED -> PANEL;
            default -> RAISED;
        };
        fills.addAll(box(x, y, x1, y1, INK, face));
        if (state == State.IDLE || state == State.HOVER) {
            fills.add(new Fill(x + 1, y + 1, x1 - 1, y + 2, state == State.HOVER ? RULE_LIT : RULE));
        }
        if (state == State.SELECTED) {
            fills.addAll(lit(x + 1, y + 1, x1 - 1, y1 - 1));
        } else if (on && state != State.DISABLED) {
            fills.add(new Fill(x + 1, y1 - 3, x1 - 1, y1 - 1, LIGHT));
        }
        if (focused) {
            fills.addAll(ring(x - 1, y - 1, x1 + 1, y1 + 1, SPARK, true));
        }
        return fills;
    }

    /**
     * A text field's well: sunk in ink, its border muted, or spark while it has the keyboard; lit as a selected
     * control is, with a bar along its foot and its {@link #glow} drawn apart, while its tool is in hand.
     */
    public static List<Fill> field(int x, int y, int width, int height, boolean focused, boolean lit) {
        List<Fill> fills = new ArrayList<>();
        int x1 = x + width;
        int y1 = y + height;
        fills.addAll(box(x, y, x1, y1, focused ? SPARK : MUTED, INK));
        if (lit) {
            fills.add(new Fill(x + 1, y1 - 3, x1 - 1, y1 - 1, LIGHT));
        }
        return fills;
    }

    /**
     * The glow round a selected control or a lit field of a size at a place, in two bands of the pool, their corners
     * left out: drawn apart, under every control at once, so that no control's focus ring lies under a neighbor's glow.
     */
    public static List<Fill> glow(int x, int y, int width, int height) {
        int x1 = x + width;
        int y1 = y + height;
        List<Fill> fills = new ArrayList<>(ring(x - 2, y - 2, x1 + 2, y1 + 2, POOL_DIM, true));
        fills.addAll(ring(x - 1, y - 1, x1 + 1, y1 + 1, POOL, true));
        return fills;
    }

    /** A tray the controls of a group stand in, from its top left up to its bottom right: the night's ground in ink. */
    public static List<Fill> tray(int x0, int y0, int x1, int y1) {
        return box(x0, y0, x1, y1, INK, GROUND);
    }

    /** A panel over the rest, as a popup is, from its top left up to its bottom right: the panel's plum in ink. */
    public static List<Fill> popup(int x0, int y0, int x1, int y1) {
        return box(x0, y0, x1, y1, INK, PANEL);
    }

    /**
     * A box with a border of one round a face, from its top left up to its bottom right, the border's corner units left
     * out.
     */
    public static List<Fill> box(int x0, int y0, int x1, int y1, int border, int face) {
        List<Fill> fills = new ArrayList<>(ring(x0, y0, x1, y1, border, true));
        fills.add(new Fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, face));
        return fills;
    }

    /**
     * An outline of one, from its top left up to its bottom right, its corner units left out where it is cut, as round
     * a control, or kept, as round a picture.
     */
    public static List<Fill> ring(int x0, int y0, int x1, int y1, int argb, boolean cut) {
        int in = cut ? 1 : 0;
        return List.of(new Fill(x0 + in, y0, x1 - in, y0 + 1, argb), new Fill(x0 + in, y1 - 1, x1 - in, y1, argb),
            new Fill(x0, y0 + 1, x0 + 1, y1 - 1, argb), new Fill(x1 - 1, y0 + 1, x1, y1 - 1, argb));
    }

    /**
     * Square rings round a picture, from its top left up to its bottom right, the first color innermost, each the next
     * one out: a chosen swatch's ink, spark and ink, which show on warm white and on black alike.
     */
    public static List<Fill> rings(int x0, int y0, int x1, int y1, int... argbs) {
        List<Fill> fills = new ArrayList<>();
        for (int i = 0; i < argbs.length; i++) {
            fills.addAll(ring(x0 - i, y0 - i, x1 + i, y1 + i, argbs[i], false));
        }
        return fills;
    }

    /**
     * A point's handle, centered on it, one size on every shape and drawn over the tube: a corner's a solid square of
     * the color in a square ink edge, a smooth point's a ring of the color round a window onto the tube, in an ink edge
     * with its corners cut, as round a control: its kind shows in its outline whatever the tube's color.
     */
    public static List<Fill> handle(int x, int y, int argb, boolean sharp) {
        if (!sharp) {
            List<Fill> fills = new ArrayList<>(ring(x - 2, y - 2, x + 2, y + 2, argb, false));
            fills.addAll(ring(x - 3, y - 3, x + 3, y + 3, INK, true));
            return fills;
        }
        return List.of(new Fill(x - 3, y - 3, x + 3, y + 3, INK), new Fill(x - 2, y - 2, x + 2, y + 2, argb));
    }

    /**
     * Brackets round what is selected, outside a box from its top left up to its bottom right: a chosen picture's
     * ink, spark and ink rings cut down to their corners, a spark L at each with arms of {@link #BRACKET} from its
     * corner, in ink on both sides and capped in ink, so they read over a bright glow and leave the tube showing.
     */
    public static List<Fill> brackets(int x0, int y0, int x1, int y1) {
        // The top left one: its ink, the spark's arms over it, each spark unit of an arm from the corner out.
        List<Fill> corner = List.of(new Fill(x0 - BRACKET_OUT, y0 - BRACKET_OUT, x0 + BRACKET - 1, y0, INK),
            new Fill(x0 - BRACKET_OUT, y0, x0, y0 + BRACKET - 1, INK),
            new Fill(x0 - BRACKET_OUT + 1, y0 - BRACKET_OUT + 1, x0 + BRACKET - 2, y0 - 1, SPARK),
            new Fill(x0 - BRACKET_OUT + 1, y0 - 1, x0 - 1, y0 + BRACKET - 2, SPARK));
        List<Fill> fills = new ArrayList<>();
        for (Fill fill : corner) {
            Fill across = across(fill, x0 + x1);
            fills.addAll(List.of(fill, across, down(fill, y0 + y1), down(across, y0 + y1)));
        }
        return fills;
    }

    // A fill mirrored left for right across a span, given the sum of its two edges.
    private static Fill across(Fill fill, int sum) {
        return new Fill(sum - fill.x1(), fill.y0(), sum - fill.x0(), fill.y1(), fill.argb());
    }

    // A fill mirrored top for bottom across a span, given the sum of its two edges.
    private static Fill down(Fill fill, int sum) {
        return new Fill(fill.x0(), sum - fill.y1(), fill.x1(), sum - fill.y0(), fill.argb());
    }

    /**
     * A dashed outline, from its top left up to its bottom right, as round what is refused: dashes of {@link #DASH}
     * with as much between, laid along each side from both its corners, so every corner is lit and each side mirrors
     * about its middle, where what is left over of a side not a whole number of dashes and gaps lies.
     */
    public static List<Fill> dashed(int x0, int y0, int x1, int y1, int argb) {
        List<Fill> fills = new ArrayList<>();
        for (Run run : dashes(x1 - x0)) {
            fills.add(new Fill(x0 + run.from(), y0, x0 + run.to(), y0 + 1, argb));
            fills.add(new Fill(x0 + run.from(), y1 - 1, x0 + run.to(), y1, argb));
        }
        for (Run run : dashes(y1 - y0)) {
            int from = Math.max(y0 + run.from(), y0 + 1);
            int to = Math.min(y0 + run.to(), y1 - 1);
            if (from < to) {
                fills.add(new Fill(x0, from, x0 + 1, to, argb));
                fills.add(new Fill(x1 - 1, from, x1, to, argb));
            }
        }
        return fills;
    }

    /**
     * A dashed line, two units thick in an ink edge, from one place to another, as a refused stroke: dashes of
     * {@link #DASH} steps along its longer way with as much between, laid from both its ends, so both are lit. The ink
     * goes under every dash first, so it shows on warm white and on black alike.
     */
    public static List<Fill> dashedLine(int x0, int y0, int x1, int y1, int argb) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        List<Fill> ink = new ArrayList<>();
        List<Fill> lit = new ArrayList<>();
        for (Run run : dashes(steps + 1)) {
            for (int i = run.from(); i < run.to(); i++) {
                float share = steps == 0 ? 0 : (float) i / steps;
                ink.add(step(x0, x1, y0, y1, share, 2, INK));
                lit.add(step(x0, x1, y0, y1, share, 1, argb));
            }
        }
        ink.addAll(lit);
        return ink;
    }

    // The square of a line from one place to another at a share along it, reaching as far either way from it.
    private static Fill step(int x0, int x1, int y0, int y1, float share, int reach, int argb) {
        int x = x0 + Math.round((x1 - x0) * share);
        int y = y0 + Math.round((y1 - y0) * share);
        return new Fill(x - reach, y - reach, x + reach, y + reach, argb);
    }

    /**
     * Where a click is refused, from its top left up to its bottom right: a dashed outline in {@link #REFUSED}
     * between ink rings just outside and inside it, so it shows on warm white and on black alike.
     */
    public static List<Fill> refusedMark(int x0, int y0, int x1, int y1) {
        List<Fill> fills = new ArrayList<>(ring(x0 - 1, y0 - 1, x1 + 1, y1 + 1, INK, false));
        fills.addAll(ring(x0 + 1, y0 + 1, x1 - 1, y1 - 1, INK, false));
        fills.addAll(dashed(x0, y0, x1, y1, REFUSED));
        return fills;
    }

    /**
     * The dashes along a side of a length, in units, from its start: a unit lit where it lies within a dash of the
     * nearer end. A sign's preview in the world dashes its lines so too, in its pixels.
     */
    public static List<Run> dashes(int length) {
        List<Run> runs = new ArrayList<>();
        int from = -1;
        for (int i = 0; i <= length; i++) {
            boolean lit = i < length && Math.min(i, length - 1 - i) % (2 * DASH) < DASH;
            if (lit && from < 0) {
                from = i;
            } else if (!lit && from >= 0) {
                runs.add(new Run(from, i));
                from = -1;
            }
        }
        return runs;
    }

    // A selected control's light inside its ink, from the face's top left up to its bottom right: a rim along the top
    // and sides, and a bar of two along the foot in its place.
    private static List<Fill> lit(int x0, int y0, int x1, int y1) {
        return List.of(new Fill(x0, y0, x1, y0 + 1, LIGHT), new Fill(x0, y0 + 1, x0 + 1, y1 - 2, LIGHT),
            new Fill(x1 - 1, y0 + 1, x1, y1 - 2, LIGHT), new Fill(x0, y1 - 2, x1, y1, LIGHT));
    }

    /** A run of units along a side, from its start up to its end. */
    public record Run(int from, int to) {
    }
}
