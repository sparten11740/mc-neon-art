package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.LightFit.Stretch;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * How much a sign's lights merged into fewer change the light on a white wall behind it, as a length in blocks: the
 * side of a square of wall that would differ as much turned from black to a full channel, so the root of the changes
 * squared, added up over the wall and its three channels. A length, so it shows smaller from farther off as the sign
 * does ({@link StreetDetail}). Short signs of one color change least; long ones gather their light in a spot, and ones
 * of several colors change the wall's, which counts threefold, as a new hue is seen sooner than more or less of the
 * same. Lit as Luminel lights a white wall (its lighting.glsl). A merged light goes on and off with its first part
 * alone ({@link DetailLevels}), so a sign whose tubes chase or blink is also looked at at moments of its effects, and
 * its largest change counts. Within a fifth, on the whole, of the change in pictures of steady signs from 12 and 32
 * blocks.
 */
final class MergeChange {
    // The wall looked at: so far past the sign's border, at every such step, in blocks.
    private static final double PAST = 4;
    private static final double STEP = 1;
    // How far a light reaches, in blocks, and how fast it falls off with the share of that squared; how far off the
    // wall it stands, by its tube's axis, and counts as standing besides, for how squarely it lights the wall; and how
    // bright a light is drawn: Luminel's own.
    private static final double REACH = 10;
    private static final double FALLOFF = 16;
    private static final double OFF_WALL = TubeMesh.AXIS / Limits.PIXELS;
    private static final double LIFT = 0.5;
    private static final double BRIGHTNESS = 0.6;
    // The moments looked at of a sign whose tubes don't all shine steady, the first with every light whole, and the
    // ticks between two of the rest: past the longest effect altogether, and in step with none.
    // A flickering tube stutters at random, so each has a moment of its own at its dimmest, whole at the others.
    private static final int MOMENTS = 24;
    private static final int APART = 11;
    private static final int CHANNELS = 3;
    // How many times a change of hue counts against one of brightness alone.
    private static final double HUE = 3;

    // The level's lights, and each one's color at each moment, channel by channel, for all it counts as.
    private final List<Segment> lights;
    private final double[][] colors;

    private MergeChange(List<Segment> level, float countsAs, int moments) {
        lights = level.stream().filter(Objects::nonNull).toList();
        colors = lights.stream().map(light -> colors(light, countsAs, moments)).toArray(double[][]::new);
    }

    /**
     * How much a level's lights, none for an empty stretch, each counting as so many, light a wall behind a design
     * otherwise than the finest, each counting as one, at the moment they do so most.
     */
    static double blocks(Design design, List<Segment> finest, List<Segment> level, float countsAs) {
        boolean steady = finest.stream().filter(Objects::nonNull)
            .allMatch(light -> light.stretch().animation().equals(Animation.STEADY));
        int moments = steady ? 1 : MOMENTS;
        MergeChange before = new MergeChange(finest, 1, moments);
        MergeChange after = new MergeChange(level, countsAs, moments);
        double[] squares = new double[moments];
        for (double y = -PAST; y <= design.height() + PAST; y += STEP) {
            for (double x = -PAST; x <= design.width() + PAST; x += STEP) {
                addSquares(squares, before.shownAt(x, y, moments), after.shownAt(x, y, moments));
            }
        }
        return Math.sqrt(Arrays.stream(squares).max().orElse(0)) * STEP;
    }

    // Adds up, for each moment, how far a place shows from what it showed before, squared: what lies along the color it
    // had, brighter or dimmer, as it is, and what lies across it, another hue, HUE times.
    private static void addSquares(double[] squares, double[] before, double[] after) {
        for (int moment = 0; moment < squares.length; moment++) {
            double change = 0;
            double along = 0;
            double had = 0;
            for (int at = CHANNELS * moment; at < CHANNELS * (moment + 1); at++) {
                change += (after[at] - before[at]) * (after[at] - before[at]);
                along += (after[at] - before[at]) * before[at];
                had += before[at] * before[at];
            }
            double brighter = had == 0 ? change : along * along / had;
            squares[moment] += brighter + HUE * HUE * (change - brighter);
        }
    }

    private static double[] colors(Segment light, float countsAs, int moments) {
        double[] colors = new double[CHANNELS * moments];
        for (int at = 0; at < colors.length; at++) {
            int moment = at / CHANNELS;
            double bright = brightness(light.stretch(), moment);
            colors[at] = BRIGHTNESS * light.share() * countsAs * bright
                * (light.cast() >> 16 - 8 * (at % CHANNELS) & 0xFF) / 0xFF;
        }
        return colors;
    }

    private static double brightness(Stretch stretch, int moment) {
        if (moment == 0) {
            return 1;
        }
        if (stretch.animation().effect() == Effect.FLICKER) {
            return moment == 1 + stretch.tube() % (MOMENTS - 1) ? Effects.FLICKER_LOW : 1;
        }
        return stretch.brightness(moment * APART, 0);
    }

    // How bright a place on the wall shows, in blocks from the sign's corner, at each moment, channel by channel: ever
    // less of more light.
    private double[] shownAt(double x, double y, int moments) {
        double[] shown = new double[CHANNELS * moments];
        for (int light = 0; light < colors.length; light++) {
            double reaching = reaching(lights.get(light), x, y);
            for (int at = 0; at < shown.length; at++) {
                shown[at] += reaching * colors[light][at];
            }
        }
        for (int at = 0; at < shown.length; at++) {
            shown[at] /= 1 + shown[at];
        }
        return shown;
    }

    // How much of a light reaches a place on the wall, by its nearest point.
    private static double reaching(Segment light, double x, double y) {
        double across = light.distanceTo(x * Limits.PIXELS, y * Limits.PIXELS) / Limits.PIXELS;
        double reached = Math.min(1, (across * across + OFF_WALL * OFF_WALL) / (REACH * REACH));
        double squarely = (OFF_WALL + LIFT) / Math.hypot(across, OFF_WALL + LIFT);
        return squarely * (1 - reached) * (1 - reached) / (1 + FALLOFF * reached);
    }
}
