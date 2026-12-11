package dev.neonart.light.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.List;

/**
 * Which of a sign's lights each quad of its glow stands in for: the nearest light of its tube's color, effect and
 * timing, and of its tube where the effect differs tube by tube or along one, where one lies within a block of it, so
 * its halo fades out as that light fades in; none, where no such light lies that near, as for a piece of tube past the
 * most lights a sign casts, so its halo stays whole.
 */
public final class HaloShares {
    /** How far from a light, in pixels, a quad of its color may lie and stand in for it: a block. */
    static final double NEAR = Limits.PIXELS;
    /** The light a quad stands in for where it stands in for none. */
    public static final int NONE = -1;

    private HaloShares() {
    }

    /**
     * For each quad of a mesh's glow, in the sign's space in blocks, the index of the light it stands in for among
     * those given, in the sign's space in pixels, or {@link #NONE}; each tube's effect with its timing, in the design's
     * order.
     */
    public static int[] of(Quads glow, List<Segment> lights, List<Animation> animations) {
        int[] lightOf = new int[glow.count()];
        float[] corners = glow.corners();
        for (int quad = 0; quad < lightOf.length; quad++) {
            double x = 0;
            double y = 0;
            for (int corner = 0; corner < 4; corner++) {
                x += corners[12 * quad + 3 * corner];
                y += corners[12 * quad + 3 * corner + 1];
            }
            int tube = glow.tubes()[quad];
            lightOf[quad] = nearest(x / 4 * Limits.PIXELS, y / 4 * Limits.PIXELS, glow.colors()[4 * quad] & 0xFFFFFF,
                animations.get(tube), tube, lights);
        }
        return lightOf;
    }

    // The nearest light of a color and a tube's effect and timing to a point, in pixels, within NEAR of it, or NONE.
    private static int nearest(double x, double y, int color, Animation animation, int tube, List<Segment> lights) {
        int nearest = NONE;
        double least = NEAR;
        for (int i = 0; i < lights.size(); i++) {
            Segment light = lights.get(i);
            boolean alike = light.color() == color && light.stretch().animation().equals(animation)
                && (Effects.uniform(animation.effect()) || light.stretch().tube() == tube);
            double away = alike ? toSegment(x, y, light) : Double.MAX_VALUE;
            if (away <= least) {
                least = away;
                nearest = i;
            }
        }
        return nearest;
    }

    private static double toSegment(double x, double y, Segment light) {
        double dx = light.x2() - light.x1();
        double dy = light.y2() - light.y1();
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0
            : Math.max(0, Math.min(1, ((x - light.x1()) * dx + (y - light.y1()) * dy) / lengthSquared));
        return Math.hypot(x - light.x1() - t * dx, y - light.y1() - t * dy);
    }
}
