package dev.neonart.light;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.effects.EffectClock;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.Signs;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Each sign's light, cast through a light renderer where one is installed (Luminel's, by its integration under
 * {@code dev.neonart.compat}): the lights {@link LightFit} fits to its design, placed in the world along its tubes'
 * axis ({@link SignSpace}), in their colors, facing out of its wall, standing in for the game light its blocks give and
 * reaching as far, each as bright as the stretch of its tube it lies along is by that tube's effect then, snapping from
 * tick to tick where the effect snaps ({@link dev.neonart.effects.rules.Effects#snaps}) and eased between ticks
 * otherwise. Handed over whole each client tick of the sign, in view or not, so its light goes on falling on what is in
 * view though the sign is not, and goes soon after the sign stops ticking. A sign casts only while it is lit, holds a
 * design and stands in the client's own level, never a contraption's: otherwise, and once it is gone, its lights are
 * let go. Fitted again only when its design changes. With no light renderer nothing is fitted, handed over or ticked.
 * Client main thread only.
 */
public final class SignLights {
    /** What casts the signs' lights: a light renderer's integration. */
    public interface Renderer {
        /**
         * Casts a sign's lights this client tick, in its level, the client's own (typed {@code Object}, as a renderer's
         * API may name nothing of the game's): each whole, by its key, in place of what it cast last.
         */
        void cast(Object sign, Object level, List<Placed> lights);

        /** Lets a sign's lights go, each fading out: the sign gone, its tubes all taken away, or in another level. */
        void gone(Object sign);

        /**
         * How strongly a light the sign cast shows in the frame being drawn, by its key, from 0 to 1, so its halo is
         * drawn as strongly as it does not: 0 from a renderer that cannot tell, so the halo shows whole.
         */
        default float shown(Object sign, Placed light) {
            return 0;
        }
    }

    /**
     * A light's key among its sign's: its color, its tubes' effect, and its rank among that color's lights of that
     * effect, longest first.
     */
    public record Key(int color, Effect effect, int rank) {
        /** A steady light's key. */
        public Key(int color, int rank) {
            this(color, Effect.STEADY, rank);
        }
    }

    /**
     * A sign's light in the world, in blocks: from one end to the other along its tubes' axis, facing out of the wall
     * (level, its length one), its color as RGB, the game light it stands in for and its share of that light among the
     * sign's lights crossing the same cells ({@link dev.neonart.light.rules.StandInShares}), its key among the
     * sign's lights, how bright it is now, from 0 to 1, and whether it is eased between ticks.
     */
    public record Placed(Key key, double x1, double y1, double z1, double x2, double y2, double z2, double facingX,
        double facingZ, int color, int light, float share, float intensity, boolean smooth) {
        /** A light lit whole, eased between ticks: a steady tube's. */
        public Placed(Key key, double x1, double y1, double z1, double x2, double y2, double z2, double facingX,
            double facingZ, int color, int light, float share) {
            this(key, x1, y1, z1, x2, y2, z2, facingX, facingZ, color, light, share, 1, true);
        }

        /** The same light at another brightness. */
        public Placed withIntensity(float brightness) {
            return new Placed(key, x1, y1, z1, x2, y2, z2, facingX, facingZ, color, light, share, brightness, smooth);
        }
    }

    /** The light renderer that casts nothing, as where none is installed. */
    private static final Renderer NONE = new Renderer() {
        @Override
        public void cast(Object sign, Object level, List<Placed> lights) {
        }

        @Override
        public void gone(Object sign) {
        }
    };

    /**
     * A sign's lights as last cast: its design's fit in hand, and the lights cast until it lands, from its anchor,
     * facing its way; as fitted in its own space, and as placed in the world lit whole, in the same order.
     */
    private record Cast(Building<List<Segment>> fitting, BlockPos anchor, Direction facing, List<Segment> fitted,
        List<Placed> lights) {
        // Whether every light is of steady tubes, so it is cast lit whole each tick.
        boolean steady() {
            return fitted.stream().allMatch(segment -> segment.stretch().effect() == Effect.STEADY);
        }

        // The lights as bright as their stretches are for the tick the coming frames draw.
        List<Placed> at(long drawn) {
            return lit(lights, fitted, drawn, anchor.asLong());
        }
    }

    private static final Map<SignBlockEntity, Cast> CAST = new WeakHashMap<>();
    // Each sign's lights as last handed over, as bright as they were then, and the tick they were set for.
    private static final Map<SignBlockEntity, Lit> LIT = new WeakHashMap<>();
    private static volatile Renderer renderer = NONE;
    private static volatile Supplier<Object> clientLevel = () -> null;

    private SignLights() {
    }

    /** A sign's lights as last handed over, and the tick the frames after drew them for. */
    private record Lit(long drawn, List<Placed> lights) {
    }

    /** Casts the signs' lights through a light renderer from now on, in place of none: as the client starts. */
    public static void castThrough(Renderer lights) {
        renderer = lights;
    }

    /** Tells the signs which level is the client's own, the only one whose signs cast: as the client starts. */
    public static void inLevel(Supplier<Object> level) {
        clientLevel = level;
    }

    /** Whether a light renderer is installed, so the signs tick on the client to cast through it. */
    public static boolean casts() {
        return renderer != NONE;
    }

    /**
     * Casts a sign's lights for this client tick, or lets them go where it casts none. Whether its anchor's cell is lit
     * says nothing: that cell may have no tube through it while the sign's others do. A design is fitted on the game's
     * background workers, as its mesh is built (a large one takes milliseconds); until its fit lands, the sign casts
     * what it cast before, or nothing.
     */
    public static void tick(SignBlockEntity sign) {
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || level != clientLevel.get() || design == null) {
            gone(sign);
            return;
        }
        Direction facing = sign.getBlockState().getValue(SignBlock.FACING);
        BlockPos anchor = sign.getBlockPos();
        Cast was = CAST.get(sign);
        Building<List<Segment>> fitting = Building.of(was == null ? null : was.fitting(), design, LightFit::fit,
            Util.backgroundExecutor(), "fit a neon sign's lights");
        List<Segment> fitted = Objects.requireNonNullElse(fitting.latest(), List.of());
        Cast cast = was;
        if (was == null || was.fitted() != fitted || !was.anchor().equals(anchor) || was.facing() != facing) {
            cast = new Cast(fitting, anchor, facing, fitted, placed(anchor, facing, fitted));
            CAST.put(sign, cast);
        } else if (was.fitting() != fitting) {
            cast = new Cast(fitting, anchor, facing, fitted, was.lights());
            CAST.put(sign, cast);
        }
        if (!cast.lights().isEmpty()) {
            long drawn = EffectClock.drawn(level);
            List<Placed> lit = cast.steady() ? cast.lights() : cast.at(drawn);
            LIT.put(sign, new Lit(drawn, lit));
            renderer.cast(sign, level, lit);
        } else if (was != null && !was.lights().isEmpty()) {
            // Its tubes all taken away: what it cast let go, once.
            LIT.remove(sign);
            renderer.gone(sign);
        }
    }

    /**
     * Lights as bright as their stretches are for the tick the coming frames draw ({@link EffectClock#drawn}): a
     * snapping light as it is at that tick, as it is drawn as set from the next frame; an eased light as it is a tick
     * later, as the renderer eases toward what it is set to over the next tick, so it runs from one tick's brightness
     * to the next's as the frames draw its tube. The lights in order with the segments they were placed from; a sign at
     * a place, packed as a long.
     */
    static List<Placed> lit(List<Placed> lights, List<Segment> fitted, long drawn, long place) {
        List<Placed> lit = new ArrayList<>(lights.size());
        for (int i = 0; i < lights.size(); i++) {
            Placed light = lights.get(i);
            long ticks = light.smooth() ? drawn + 1 : drawn;
            lit.add(light.withIntensity(fitted.get(i).stretch().brightness(ticks, place)));
        }
        return lit;
    }

    /** Lets a sign's lights go, where it cast any: gone from its level, or in another level. */
    public static void gone(SignBlockEntity sign) {
        LIT.remove(sign);
        if (CAST.remove(sign) != null) {
            renderer.gone(sign);
        }
    }

    /** Every sign casting its lights now. */
    public static Set<SignBlockEntity> casting() {
        return Collections.unmodifiableSet(CAST.keySet());
    }

    /** The lights a sign cast last, none where it casts none. */
    public static List<Placed> castBy(SignBlockEntity sign) {
        Cast cast = CAST.get(sign);
        return cast == null ? List.of() : cast.lights();
    }

    /** The lights a sign cast last, as bright as they were then; none where it casts none. */
    public static List<Placed> litBy(SignBlockEntity sign) {
        Lit lit = LIT.get(sign);
        return lit == null ? List.of() : lit.lights();
    }

    /** The tick the lights a sign cast last were set for, the tick the frames after drew; -1 where it casts none. */
    public static long litFor(SignBlockEntity sign) {
        Lit lit = LIT.get(sign);
        return lit == null ? -1 : lit.drawn();
    }

    /** The lights a sign cast last as fitted in its own space, in pixels, in the order cast; none if it casts none. */
    public static List<Segment> fittedBy(SignBlockEntity sign) {
        Cast cast = CAST.get(sign);
        return cast == null ? List.of() : cast.fitted();
    }

    /** How strongly a light a sign cast shows in the frame being drawn, from 0 to 1. */
    public static float shown(SignBlockEntity sign, Placed light) {
        return renderer.shown(sign, light);
    }

    /** A design's lights as fitted, as a sign anchored at a place, facing a way, casts them in the world. */
    static List<Placed> placed(BlockPos anchor, Direction facing, List<Segment> fitted) {
        double axis = TubeMesh.AXIS / Limits.PIXELS;
        return fitted.stream().map(segment -> placed(anchor, facing, segment, axis)).toList();
    }

    private static Placed placed(BlockPos anchor, Direction facing, Segment segment, double axis) {
        Vec3 one = SignSpace.inWorld(anchor, facing, segment.x1() / Limits.PIXELS, segment.y1() / Limits.PIXELS,
            axis);
        Vec3 other = SignSpace.inWorld(anchor, facing, segment.x2() / Limits.PIXELS, segment.y2() / Limits.PIXELS,
            axis);
        Effect effect = segment.stretch().effect();
        return new Placed(new Key(segment.color(), effect, segment.rank()), one.x, one.y, one.z, other.x, other.y,
            other.z, facing.getStepX(), facing.getStepZ(), segment.color(), Signs.LIGHT, segment.share(), 1,
            !Effects.snaps(effect));
    }
}
