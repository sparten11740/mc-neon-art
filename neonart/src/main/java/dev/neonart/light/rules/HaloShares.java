package dev.neonart.light.rules;

import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit.Segment;
import java.util.List;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

/**
 * How strongly a sign's halo, its glow over the light it casts, is drawn: each of its glow's pictures ({@link
 * dev.neonart.tube.rules.PicturedGlow}) as a whole, the weaker the more its kind's lights show, those of its color,
 * effect and timing, and of its tube where the effect differs tube by tube or along one.
 */
public final class HaloShares {
    /**
     * How much of its halo a light keeps once it shows whole: a light renderer's light, spread
     * over a block and more, barely brightens the board near the tube, so the glow there is mostly kept. Picked by
     * measurement (Luminel 1.0.0-alpha.10, 13 Dec 2026): the least of 0.3, 0.45, 0.6, 0.75, 0.9 and 1 at which the
     * glow's first half block out from Shop Frame's corner, its light shown whole, comes within 10 of 255 of the look
     * without a light renderer, no pixel brighter than it: 9 short on 1.21.1-fabric and 10 on 26.3-neoforge, where
     * 0.75 falls 27 and 28 short and 1 runs over by 5 and 4.
     */
    public static final float KEEP = 0.9F;

    private HaloShares() {
    }

    /**
     * The strength a picture's halo is drawn at while so much of its lights shows, from 0 to 1: whole while none does,
     * {@link #KEEP} once they all do, whatever their effect.
     */
    public static float strength(float shown) {
        return 1 - shown * (1 - KEEP);
    }

    /**
     * How much of a kind's lights shows, from 0 to 1, the mean of what each does: of those among a sign's at a detail,
     * none for an empty stretch, of a color and a tube's effect and timing; none where none is of the kind, so its halo
     * stays whole.
     */
    public static float shown(List<Segment> lights, int color, Animation animation, int tube,
        IntToDoubleFunction shown) {
        return (float) IntStream.range(0, lights.size()).filter(i -> alike(lights.get(i), color, animation, tube))
            .mapToDouble(shown).average().orElse(0);
    }

    private static boolean alike(Segment light, int color, Animation animation, int tube) {
        return light != null && light.color() == color && light.stretch().animation().equals(animation)
            && (Effects.uniform(animation.effect()) || light.stretch().tube() == tube);
    }
}
