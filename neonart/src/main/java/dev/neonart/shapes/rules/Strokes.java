package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * Tubes written as text, as the ready shapes and the lettering's glyphs are, each on a little grid of its own, x across
 * and y up as a design's are: a stroke is "c" (closed) or "o" (open) and its key points, "x,y" each, a smooth bend
 * marked "~"; strokes are parted by " / ". Made into tubes by placing each key point on a design's grid: a stroke the
 * placing leaves too few points for a tube, as one too small for the pixels, is left out.
 */
public final class Strokes {
    private Strokes() {
    }

    /** A key point on a grid: a sharp corner or a smooth bend. */
    public record Key(int x, int y, boolean sharp) {
    }

    /** A run of key points, open, or closed into a loop. */
    public record Stroke(List<Key> keys, boolean closed) {
        public Stroke {
            keys = List.copyOf(keys);
        }
    }

    /** Strokes read from their text. */
    public static List<Stroke> parsed(String text) {
        return Arrays.stream(text.split(" / ")).map(Strokes::stroke).toList();
    }

    /**
     * The tubes strokes make, each key point placed on a design's grid as given, in a color and thickness, steady: one
     * for each stroke left in.
     */
    public static List<Tube> placed(List<Stroke> strokes, Function<Key, Point> place, int color, Thickness thickness) {
        List<Tube> tubes = new ArrayList<>();
        for (Stroke stroke : strokes) {
            List<Point> points = Tube.withoutRepeats(stroke.keys().stream().map(place).toList(), stroke.closed());
            if (points.size() >= (stroke.closed() ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS)) {
                tubes.add(new Tube(points, stroke.closed(), color, thickness, Effect.STEADY, Timing.NONE));
            }
        }
        return List.copyOf(tubes);
    }

    /** The rightmost key point's x of strokes, 0 for none. */
    public static int right(List<Stroke> strokes) {
        return strokes.stream().flatMap(stroke -> stroke.keys().stream()).mapToInt(Key::x).max().orElse(0);
    }

    /** The topmost key point's y of strokes, 0 for none. */
    public static int top(List<Stroke> strokes) {
        return strokes.stream().flatMap(stroke -> stroke.keys().stream()).mapToInt(Key::y).max().orElse(0);
    }

    private static Stroke stroke(String text) {
        String[] words = text.trim().split(" +");
        if (!words[0].equals("c") && !words[0].equals("o")) {
            throw new IllegalArgumentException("a stroke neither closed (c) nor open (o): " + text);
        }
        return new Stroke(Arrays.stream(words).skip(1).map(Strokes::key).toList(), words[0].equals("c"));
    }

    /**
     * A place on a figure's grid, at so many steps of its whole, scaled between two edges in pixels and snapped to the
     * nearer edge's nearest pixel, a tie going to the edge: points either side of the middle stay as far from it, so a
     * figure symmetric on its grid comes out symmetric, and a curve's points halfway between pixels keep it full
     * rather than drawing it in. A place past either end scales on past that edge; on a grid of no steps, every place
     * is the low edge.
     */
    public static int scaled(int at, int of, int low, int high) {
        if (of == 0) {
            return low;
        }
        return at * 2 <= of ? low + fromEdge(at, of, high - low) : high - fromEdge(of - at, of, high - low);
    }

    private static int fromEdge(int at, int of, int across) {
        return (int) Math.ceil((double) at * across / of - 0.5);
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
