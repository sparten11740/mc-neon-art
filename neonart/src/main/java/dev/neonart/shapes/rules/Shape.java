package dev.neonart.shapes.rules;

import java.util.Arrays;
import java.util.List;

/**
 * The designer's ready shapes (F06), each a few tubes drawn on a little grid of its own, x across and y up as a
 * design's are, from 0 to its {@link #width} and {@link #height}: its strokes, each a run of key points, sharp corners
 * or smooth bends, open or closed into a loop, which {@link Shapes} scales into a box. Written as text: a stroke is "c"
 * (closed) or "o" (open) and its points, "x,y" each, a smooth one marked "~"; strokes are parted by " / ".
 */
public enum Shape {
    RECTANGLE(Category.FRAMES, "c 0,0 16,0 16,16 0,16"),
    ROUNDED_RECTANGLE(Category.FRAMES, "c 3,0 13,0 15,1~ 16,3 16,13 15,15~ 13,16 3,16 1,15~ 0,13 0,3 1,1~"),
    DOUBLE_RECTANGLE(Category.FRAMES, "c 0,0 16,0 16,16 0,16 / c 3,3 13,3 13,13 3,13"),
    CIRCLE(Category.FRAMES, "c 32,16~ 30,24~ 24,30~ 16,32~ 8,30~ 2,24~ 0,16~ 2,8~ 8,2~ 16,0~ 24,2~ 30,8~"),
    OVAL(Category.FRAMES, "c 32,10~ 30,15~ 24,19~ 16,20~ 8,19~ 2,15~ 0,10~ 2,5~ 8,1~ 16,0~ 24,1~ 30,5~"),
    HEXAGON(Category.FRAMES, "c 4,0 12,0 16,7 12,14 4,14 0,7"),
    DIAMOND(Category.FRAMES, "c 8,0 16,8 8,16 0,8"),
    OCTAGON(Category.FRAMES, "c 5,0 11,0 16,5 16,11 11,16 5,16 0,11 0,5"),
    BANNER(Category.FRAMES, "c 0,0 24,0 21,4 24,8 0,8 3,4"),
    SPEECH_BUBBLE(Category.FRAMES, Facing.ACROSS, "c 3,4 3,0 7,4 13,4 15,5~ 16,7 16,11 15,13~ 13,14 3,14 1,13~ 0,11 "
        + "0,7 1,5~"),
    HEART(Category.SYMBOLS, "c 8,0 0,10~ 3,16~ 8,13 13,16~ 16,10~"),
    STAR(Category.SYMBOLS, "c 15,29 19,18 30,18 21,11 24,0 15,7 6,0 9,11 0,18 11,18"),
    ARROW(Category.SYMBOLS, Facing.ACROSS, "o 0,5 16,5 / o 11,10 16,5 11,0"),
    CURVED_ARROW(Category.SYMBOLS, Facing.ACROSS, "o 0,0 2,6~ 7,10~ 16,10 / o 12,14 16,10 12,6"),
    U_TURN_ARROW(Category.SYMBOLS, Facing.ACROSS, "o 0,16 0,5 1,2~ 5,0~ 9,2~ 10,5 10,16 / o 6,12 10,16 14,12"),
    CHEVRON(Category.SYMBOLS, Facing.ACROSS, "c 0,16 6,16 14,8 6,0 0,0 8,8"),
    LIGHTNING_BOLT(Category.SYMBOLS, "c 6,16 0,7 5,7 3,0 12,10 7,10 10,16"),
    CRESCENT_MOON(Category.SYMBOLS, "c 12,16 4,14~ 0,8~ 4,2~ 12,0 7,4~ 6,8~ 7,12~"),
    SUN(Category.SYMBOLS, "c 23,16~ 22,20~ 20,22~ 16,23~ 12,22~ 10,20~ 9,16~ 10,12~ 12,10~ 16,9~ 20,10~ 22,12~ "
        + "/ c 32,16 26,20 27,27 20,26 16,32 12,26 5,27 6,20 0,16 6,12 5,5 12,6 16,0 20,6 27,5 26,12"),
    MUSIC_NOTE(Category.SYMBOLS, "c 0,2~ 3,0~ 7,1~ 8,3~ 5,5~ 1,4~ / o 8,3 8,16 / o 8,16 11,13~ 12,9"),
    COCKTAIL_GLASS(Category.SYMBOLS, "c 0,16 14,16 7,8 / o 7,8 7,0 / o 3,0 11,0"),
    COFFEE_CUP(Category.SYMBOLS, "c 0,10 12,10 11,3~ 9,0 3,0 1,3~ / o 12,8 15,7~ 15,4~ 11,3 / o 4,12 5,13~ 4,15 "
        + "/ o 8,12 9,13~ 8,15"),
    BEER_MUG(Category.SYMBOLS, "c 1,0 11,0 11,12 1,12 / o 11,10 15,10 15,3 11,3 / o 1,12 0,14~ 3,16~ 6,15~ 9,16~ "
        + "12,14~ 11,12"),
    PIZZA_SLICE(Category.SYMBOLS, "c 16,0 32,26 24,30~ 16,32~ 8,30~ 0,26 / o 2,22 16,26~ 30,22 "
        + "/ c 11,14~ 13,15~ 14,17~ 13,19~ 11,20~ 9,19~ 8,17~ 9,15~ / c 21,14~ 23,15~ 24,17~ 23,19~ 21,20~ 19,19~ "
        + "18,17~ 19,15~ / c 16,6~ 18,7~ 19,9~ 18,11~ 16,12~ 14,11~ 13,9~ 14,7~"),
    EYE(Category.SYMBOLS, "c 0,10 8,18~ 16,20~ 24,18~ 32,10 24,2~ 16,0~ 8,2~ / c 16,4~ 20,6~ 22,10~ 20,14~ 16,16~ "
        + "12,14~ 10,10~ 12,6~"),
    SMILEY(Category.SYMBOLS, "c 32,16~ 30,24~ 24,30~ 16,32~ 8,30~ 2,24~ 0,16~ 2,8~ 8,2~ 16,0~ 24,2~ 30,8~ "
        + "/ o 11,19 11,23 / o 21,19 21,23 / o 9,12 16,7~ 23,12"),
    SPARKLE(Category.SYMBOLS, "c 8,16 10,10~ 16,8 10,6~ 8,0 6,6~ 0,8 6,10~"),
    CROSS(Category.SYMBOLS, "c 5,0 11,0 11,5 16,5 16,11 11,11 11,16 5,16 5,11 0,11 0,5 5,5"),
    CHECK(Category.SYMBOLS, "o 0,6 5,0 16,12"),
    WAVE(Category.SYMBOLS, "o 0,4 4,8~ 8,4~ 12,0~ 16,4~ 20,8~ 24,4~ 28,0~ 32,4"),
    ZIGZAG(Category.SYMBOLS, "o 0,0 4,8 8,0 12,8 16,0"),
    SPIRAL(Category.SYMBOLS, "o 16,16 14,20~ 8,16~ 14,8~ 24,16~ 14,28~ 0,16~ 14,0"),
    CLOUD(Category.SYMBOLS, "c 5,0 27,0 32,5~ 28,10 26,16~ 19,20~ 12,17~ 10,14 4,13~ 0,7~"),
    FLAME(Category.SYMBOLS, "c 6,0~ 11,3~ 12,8~ 9,13~ 8,16 6,12~ 4,13 1,9~ 0,4~ / c 6,3~ 8,5~ 8,8~ 6,11 4,8~ 4,5~"),
    GEM(Category.SYMBOLS, "c 4,12 12,12 16,8 8,0 0,8 / o 0,8 16,8 / o 4,12 6,8 8,0 / o 12,12 10,8 8,0"),
    CROWN(Category.SYMBOLS, "c 0,0 16,0 16,12 12,6 8,14 4,6 0,12 / o 0,3 16,3"),
    SKULL(Category.SYMBOLS, "c 10,0 22,0 22,6 28,10~ 32,20~ 26,30~ 16,32~ 6,30~ 0,20~ 4,10~ 10,6 / c 10,14~ 13,15~ "
        + "14,18~ 13,21~ 10,22~ 7,21~ 6,18~ 7,15~ / c 22,14~ 25,15~ 26,18~ 25,21~ 22,22~ 19,21~ 18,18~ 19,15~ "
        + "/ c 16,14 18,10 14,10 / o 14,0 14,6 / o 18,0 18,6"),
    /** A straight line from the corner the drag began at to the one it reached, either way up. */
    STRAIGHT_LINE(Category.LINES, Facing.BOTH, "o 0,16 16,0"),
    ARC(Category.LINES, "o 0,0 5,11~ 16,16~ 27,11~ 32,0"),
    CORNER_BRACKET(Category.LINES, Facing.BOTH, "o 0,0 0,16 16,16"),
    UNDERLINE_SWASH(Category.LINES, "o 0,4 7,0~ 16,3~ 25,6~ 32,2");

    /** The shapes' groups, as the panel shows them. */
    public enum Category {
        /** Shapes round a sign's whole design or a part of it. */
        FRAMES,
        /** Pictures. */
        SYMBOLS,
        /** Lines and curves to join or underline. */
        LINES
    }

    /**
     * Which way a shape follows the drag that places it: one that points a way follows it across, mirrored where the
     * drag went leftward, so an arrow points the way it was dragged; a line, or a corner, follows it both ways, turned
     * over too where it went upward, so it begins at the corner the drag began at. The rest stand upright, as written,
     * whichever way the drag went: a check mark or a music note backwards is not one.
     */
    public enum Facing {
        /** As written, whichever way the drag went. */
        UPRIGHT,
        /** Mirrored by a drag leftward. */
        ACROSS,
        /** Mirrored by a drag leftward and turned over by one upward. */
        BOTH
    }

    /** A key point on a shape's grid: a sharp corner or a smooth bend. */
    public record Key(int x, int y, boolean sharp) {
    }

    /** A run of a shape's key points, open, or closed into a loop. */
    public record Stroke(List<Key> keys, boolean closed) {
        public Stroke {
            keys = List.copyOf(keys);
        }
    }

    private final Category category;
    private final Facing facing;
    private final List<Stroke> strokes;
    private final int width;
    private final int height;

    Shape(Category category, String strokes) {
        this(category, Facing.UPRIGHT, strokes);
    }

    Shape(Category category, Facing facing, String strokes) {
        this.category = category;
        this.facing = facing;
        this.strokes = parsed(strokes);
        this.width = this.strokes.stream().flatMap(stroke -> stroke.keys().stream()).mapToInt(Key::x).max().orElse(0);
        this.height = this.strokes.stream().flatMap(stroke -> stroke.keys().stream()).mapToInt(Key::y).max().orElse(0);
    }

    /** The panel's group the shape is shown in. */
    public Category category() {
        return category;
    }

    /** Which way the shape follows the drag that places it. */
    public Facing facing() {
        return facing;
    }

    /** The shape's strokes, in order. */
    public List<Stroke> strokes() {
        return strokes;
    }

    /** How far across the shape's own grid runs: its rightmost key point's x. */
    public int width() {
        return width;
    }

    /** How far up the shape's own grid runs: its topmost key point's y. */
    public int height() {
        return height;
    }

    // A shape's strokes, read from its text.
    private static List<Stroke> parsed(String text) {
        return Arrays.stream(text.split(" / ")).map(Shape::stroke).toList();
    }

    private static Stroke stroke(String text) {
        String[] words = text.trim().split(" +");
        if (!words[0].equals("c") && !words[0].equals("o")) {
            throw new IllegalArgumentException("a stroke neither closed (c) nor open (o): " + text);
        }
        return new Stroke(Arrays.stream(words).skip(1).map(Shape::key).toList(), words[0].equals("c"));
    }

    private static Key key(String word) {
        boolean smooth = word.endsWith("~");
        String[] xy = (smooth ? word.substring(0, word.length() - 1) : word).split(",");
        if (xy.length != 2) {
            throw new IllegalArgumentException("a key point not x,y: " + word);
        }
        return new Key(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]), !smooth);
    }
}
