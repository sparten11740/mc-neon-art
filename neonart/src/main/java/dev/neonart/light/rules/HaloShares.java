package dev.neonart.light.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.List;

/**
 * Which of a sign's lights each quad of its glow stands in for, so its halo fades out as that light fades in: the
 * nearest light of its kind (its tube's color, effect and timing, and its tube where the effect differs tube by tube
 * or along one) at the detail the sign casts, however far, where one lies within a block of it at the sign's finest
 * detail. Each level's lights stand in for every lit cell of the sign, crossing them or boxed (DetailLevels), so a
 * sign cut to fewer lights fades its glow with them as at its finest. None where no light of its kind lies that near
 * at the finest detail, as for a piece of tube past the most lights a sign casts, nor where its kind has no light at
 * the detail cast, so its halo stays whole.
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
     * those cast, in the sign's space in pixels, or {@link #NONE}; the sign's lights at its finest detail, the same
     * where it casts that; each tube's effect with its timing, in the design's order.
     */
    public static int[] of(Quads glow, List<Segment> lights, List<Segment> finest, List<Animation> animations) {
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
            double px = x / 4 * Limits.PIXELS;
            double py = y / 4 * Limits.PIXELS;
            int color = glow.colors()[4 * quad] & 0xFFFFFF;
            Animation animation = animations.get(tube);
            boolean near = nearest(px, py, color, animation, tube, finest, NEAR) != NONE;
            lightOf[quad] = near ? nearest(px, py, color, animation, tube, lights, Double.MAX_VALUE) : NONE;
        }
        return lightOf;
    }

    // The nearest light of a color and a tube's effect and timing to a point, in pixels, within a reach of it, or NONE.
    private static int nearest(double x, double y, int color, Animation animation, int tube, List<Segment> lights,
        double reach) {
        int nearest = NONE;
        double least = reach;
        for (int i = 0; i < lights.size(); i++) {
            Segment light = lights.get(i);
            boolean alike = light.color() == color && light.stretch().animation().equals(animation)
                && (Effects.uniform(animation.effect()) || light.stretch().tube() == tube);
            double away = alike ? toSegment(x, y, light) : Double.MAX_VALUE;
            if (alike && away <= least) {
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
