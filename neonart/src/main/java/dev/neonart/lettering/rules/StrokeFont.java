package dev.neonart.lettering.rules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Numbers;
import dev.neonart.lettering.rules.Lettering.Placed;
import dev.neonart.lettering.rules.Lettering.Spot;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A single-line font, as the generator converts one (tools/resources/fonts.mjs) into assets/neonart/lettering: each
 * glyph its advance and its strokes, the points a pen passes, in units with the capitals {@link #cap} high, y up from
 * the baseline. Set at a height, its strokes are scaled to it, each welded onto a run of its word where one of its
 * ends meets one of the run's (a script's letters join so, into as few tubes as its pen lifts allow), simplified to
 * the fewest points that keep within {@link #TOLERANCE} of the font's own, each point snapped to a whole pixel, and
 * kept sharp only at its ends and where it turns more than {@link #CORNER} degrees, so the tube's own bend draws its
 * curves.
 */
public final class StrokeFont {
    /** How far a simplified stroke may stray from the font's own, in pixels. */
    public static final double TOLERANCE = 0.4;
    /** How far a point turns, in degrees, past which it is a corner rather than a bend. */
    public static final double CORNER = 60;
    // How close one of a stroke's ends comes to one of a run's, in pixels, for the two to be welded into one tube.
    private static final double WELD = 1;
    // Where the converted fonts lie among the mod's resources.
    private static final String FOLDER = "/assets/neonart/lettering/";

    private final int cap;
    private final int descent;
    private final int space;
    private final Map<Integer, Glyph> glyphs;

    /** A glyph: how far it moves the pen on, and its strokes, each its points as x, y after each other. */
    record Glyph(int advance, List<int[]> strokes) {
        Glyph {
            strokes = List.copyOf(strokes);
        }

        // How far left of the pen its strokes reach, in units: a j's or an f's descender swinging back under the
        // letter before; none for a glyph that stays right of it.
        int overhang() {
            int left = 0;
            for (int[] stroke : strokes) {
                for (int i = 0; i < stroke.length; i += 2) {
                    left = Math.min(left, stroke[i]);
                }
            }
            return -left;
        }
    }

    private StrokeFont(int cap, int descent, int space, Map<Integer, Glyph> glyphs) {
        this.cap = cap;
        this.descent = descent;
        this.space = space;
        this.glyphs = Map.copyOf(glyphs);
    }

    /** The font converted under an id, read from the mod's resources. */
    public static StrokeFont load(String id) {
        try (InputStream in = StrokeFont.class.getResourceAsStream(FOLDER + id + ".json")) {
            if (in == null) {
                throw new IllegalArgumentException("no lettering font " + id);
            }
            return read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A font as the generator writes one. */
    static StrokeFont read(JsonObject font) {
        Map<Integer, Glyph> glyphs = new HashMap<>();
        for (Map.Entry<String, JsonElement> each : font.getAsJsonObject("glyphs").entrySet()) {
            JsonObject glyph = each.getValue().getAsJsonObject();
            List<int[]> strokes = new ArrayList<>();
            glyph.getAsJsonArray("strokes").forEach(stroke -> strokes.add(stroke.getAsJsonArray().asList().stream()
                .mapToInt(JsonElement::getAsInt).toArray()));
            glyphs.put(each.getKey().codePointAt(0), new Glyph(glyph.get("advance").getAsInt(), strokes));
        }
        return new StrokeFont(font.get("cap").getAsInt(), font.get("descent").getAsInt(), font.get("space").getAsInt(),
            glyphs);
    }

    /** Whether the font draws a character. */
    public boolean draws(int codePoint) {
        return glyphs.containsKey(codePoint);
    }

    /**
     * How far a line set at a height moves the pen on, in pixels: its glyphs' advances, a space's for a character not
     * drawn.
     */
    public double pen(String line, int height) {
        return units(line) * height / (double) cap;
    }

    /**
     * How far right of a line's left its pen starts, set at a height, in pixels: as far as its strokes reach left of
     * their pens, so a line starting with a j's descender swinging back has the j's loop at its left, not off it.
     */
    public double indent(String line, int height) {
        int pen = 0;
        int overhang = 0;
        for (int codePoint : line.codePoints().toArray()) {
            Glyph glyph = glyphs.get(codePoint);
            overhang = Math.max(overhang, glyph == null ? 0 : glyph.overhang() - pen);
            pen += glyph == null ? space : glyph.advance();
        }
        return overhang * height / (double) cap;
    }

    /** How far below the baseline the font's descenders reach, as a share of its capitals' height. */
    public double depth() {
        return -descent / (double) cap;
    }

    // How far a line moves the pen on, in the font's units.
    private int units(String line) {
        return line.codePoints().map(codePoint -> glyphs.containsKey(codePoint) ? glyphs.get(codePoint).advance()
            : space).sum();
    }

    /**
     * A line's runs of points set at a height, its capitals' top at y and its left at x, its pen starting its {@link
     * #indent} right of that: its glyphs' strokes scaled, each welded onto a run of its word that one of its ends
     * meets ({@link #weld}), each run simplified, snapped and its corners found, and a run holding more points than a
     * tube split at the join nearest its middle.
     * A character the font does not draw moves the pen on as a space does, and ends the word. The places may lie off
     * the grid, for a line that would.
     */
    List<Placed> placed(String line, int height, int x, int y) {
        double scale = height / (double) cap;
        int baseline = y - height;
        double left = x + indent(line, height);
        List<Run> runs = new ArrayList<>();
        int word = 0;
        int pen = 0;
        for (int codePoint : line.codePoints().toArray()) {
            Glyph glyph = glyphs.get(codePoint);
            if (glyph == null || glyph.strokes().isEmpty()) {
                pen += glyph == null ? space : glyph.advance();
                word = runs.size();
                continue;
            }
            for (int[] stroke : glyph.strokes()) {
                weld(runs, word, scaled(stroke, left + pen * scale, baseline, scale));
            }
            pen += glyph.advance();
        }
        List<Placed> placed = new ArrayList<>();
        runs.forEach(run -> run.split(placed, true));
        return placed;
    }

    // A stroke's points in pixels, unsnapped: its x, y in units scaled, from the pen's place and the baseline.
    private static List<double[]> scaled(int[] stroke, double left, int baseline, double scale) {
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i + 1 < stroke.length; i += 2) {
            points.add(new double[] {left + stroke[i] * scale, baseline + stroke[i + 1] * scale});
        }
        return points;
    }

    /**
     * Adds a stroke to the runs: welded onto the latest open run of its word, from a place in the runs on, that one of
     * its ends meets at one of the run's, turned round where that takes it; else a run of its own. So a letter's exit
     * runs on into the next one's entry whatever order the font draws their strokes in: an i's dot drawn before its
     * stem, a t's bar after it.
     */
    private static void weld(List<Run> runs, int word, List<double[]> stroke) {
        for (int i = runs.size() - 1; i >= word; i--) {
            if (runs.get(i).welded(stroke)) {
                return;
            }
        }
        runs.add(new Run(new ArrayList<>(stroke), new ArrayList<>()));
    }

    private static double distance(double[] one, double[] other) {
        return Math.hypot(one[0] - other[0], one[1] - other[1]);
    }

    /** Strokes welded into one run of points in pixels, unsnapped, with where each weld joined them. */
    private record Run(List<double[]> points, List<Integer> joins) {
        // Whether the run closes on itself, ending where it began.
        boolean closed() {
            return points.size() > 3 && distance(points.get(0), points.get(points.size() - 1)) <= WELD;
        }

        // Whether a stroke was welded on, at the run's end or its start, turned round where that takes it: never onto
        // a run closed on itself.
        boolean welded(List<double[]> stroke) {
            if (closed()) {
                return false;
            }
            double[] start = points.get(0);
            double[] end = points.get(points.size() - 1);
            double[] first = stroke.get(0);
            double[] last = stroke.get(stroke.size() - 1);
            if (distance(end, first) <= WELD || distance(end, last) <= WELD) {
                List<double[]> on = distance(end, first) <= WELD ? stroke : reversed(stroke);
                joins.add(points.size() - 1);
                points.addAll(on.subList(1, on.size()));
                return true;
            }
            if (distance(start, last) <= WELD || distance(start, first) <= WELD) {
                List<double[]> before = distance(start, last) <= WELD ? stroke : reversed(stroke);
                int shift = before.size() - 1;
                joins.replaceAll(join -> join + shift);
                joins.add(0, shift);
                points.addAll(0, before.subList(0, shift));
                return true;
            }
            return false;
        }

        // The run placed, as a loop where it closes on itself and may, as a whole run does and a piece of one doesn't:
        // split at its joins while it holds more points than a tube, each piece made spots; a loop too long for a tube
        // opened and split as a run is.
        void split(List<Placed> placed, boolean mayClose) {
            boolean closed = mayClose && closed();
            List<Spot> spots = spots(closed ? points.subList(0, points.size() - 1) : points, closed);
            if (spots.size() <= Limits.MAX_TUBE_POINTS) {
                placed.add(new Placed(spots, closed));
                return;
            }
            int middle = points.size() / 2;
            int cut = joins.stream().filter(join -> join > 0 && join < points.size() - 1)
                .min((one, other) -> Math.abs(one - middle) - Math.abs(other - middle)).orElse(middle);
            new Run(new ArrayList<>(points.subList(0, cut + 1)), joins.stream().filter(join -> join < cut).toList())
                .split(placed, false);
            new Run(new ArrayList<>(points.subList(cut, points.size())), joins.stream().filter(join -> join > cut)
                .map(join -> join - cut).toList()).split(placed, false);
        }
    }

    /**
     * Points in pixels made spots: simplified within {@link #TOLERANCE}, snapped to whole pixels, repeats dropped, and
     * each sharp at an open run's ends and where it turns past {@link #CORNER}, smooth elsewhere.
     */
    static List<Spot> spots(List<double[]> points, boolean closed) {
        List<int[]> snapped = new ArrayList<>();
        for (double[] point : simplified(points, TOLERANCE)) {
            int[] at = {(int) Math.floor(point[0] + 0.5), (int) Math.floor(point[1] + 0.5)};
            if (snapped.isEmpty() || !Arrays.equals(snapped.get(snapped.size() - 1), at)) {
                snapped.add(at);
            }
        }
        int n = snapped.size();
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean end = !closed && (i == 0 || i == n - 1);
            boolean sharp = end || n > 2 && turn(snapped.get((i + n - 1) % n), snapped.get(i), snapped.get((i + 1) % n))
                > CORNER;
            spots.add(new Spot(snapped.get(i)[0], snapped.get(i)[1], sharp));
        }
        return spots;
    }

    // A stroke run the other way.
    private static List<double[]> reversed(List<double[]> stroke) {
        List<double[]> turned = new ArrayList<>(stroke);
        Collections.reverse(turned);
        return turned;
    }

    // How far a path turns at a point between two others, in degrees: 0 running straight on, 180 turning back.
    private static double turn(int[] before, int[] at, int[] after) {
        double ux = at[0] - before[0];
        double uy = at[1] - before[1];
        double vx = after[0] - at[0];
        double vy = after[1] - at[1];
        double lengths = Math.hypot(ux, uy) * Math.hypot(vx, vy);
        return lengths == 0 ? 0 : Math.toDegrees(Math.acos(Numbers.clamp((ux * vx + uy * vy) / lengths, -1, 1)));
    }

    // Points simplified (Ramer-Douglas-Peucker) to the fewest that keep within a tolerance of the rest, ends kept.
    private static List<double[]> simplified(List<double[]> points, double tolerance) {
        if (points.size() < 3) {
            return points;
        }
        double[] first = points.get(0);
        double[] last = points.get(points.size() - 1);
        double farthest = 0;
        int at = 0;
        for (int i = 1; i < points.size() - 1; i++) {
            double away = fromLine(points.get(i), first, last);
            if (away > farthest) {
                farthest = away;
                at = i;
            }
        }
        if (farthest <= tolerance) {
            return List.of(first, last);
        }
        List<double[]> kept = new ArrayList<>(simplified(points.subList(0, at + 1), tolerance));
        kept.remove(kept.size() - 1);
        kept.addAll(simplified(points.subList(at, points.size()), tolerance));
        return kept;
    }

    // How far a point lies from the line through two others, or from the first where they lie on one spot.
    private static double fromLine(double[] point, double[] from, double[] to) {
        double length = distance(from, to);
        return length == 0 ? distance(point, from) : Math.abs((to[1] - from[1]) * (point[0] - from[0])
            - (to[0] - from[0]) * (point[1] - from[1])) / length;
    }
}
