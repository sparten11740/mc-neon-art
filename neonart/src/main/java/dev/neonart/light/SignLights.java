package dev.neonart.light;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.effects.EffectClock;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.DetailLevels;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares.CellBox;
import dev.neonart.light.rules.SignDetail;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.tube.rules.TubeMesh;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Each sign's light, cast through a light renderer where one is installed (Luminel's, by its integration under
 * {@code dev.neonart.compat}): the lights {@link DetailLevels} fits to its design at the detail the renderer's cap on
 * lights a frame leaves it ({@link SignDetail}: 8, 4, 2 or 1, checked every 10 client ticks over the signs in the
 * camera's view, the nearest first), placed in the world along its tubes' axis ({@link SignSpace}), in their colors,
 * facing out of its wall, standing in for the game light its blocks give and reaching as far, each as bright as the
 * stretch of its tube it lies along is by that tube's effect then, snapping from tick to tick where the effect snaps
 * ({@link dev.neonart.effects.rules.Effects#snaps}) and eased between ticks otherwise, and kept by its stretch's key.
 * Handed over whole each client tick of the sign, in view or not, so its light goes on falling on what is in view
 * though the sign is not, and goes soon after the sign stops ticking. A sign casts only while it is lit, holds a design
 * and stands in the client's own level, never a contraption's: otherwise, and once it is gone, its lights are let go,
 * and it comes back at its most detail, or at 4 under a cap of fewer than 64 lights. Fitted again only when its design
 * changes. With no light renderer nothing is fitted, handed over or ticked. Client main thread only.
 */
public final class SignLights {
    /** Client ticks between two checks of the signs' detail. */
    static final int CHECK_EVERY = 10;
    // How far the camera moves, in blocks, before the signs' first holds come back.
    private static final double MOVED = 16;
    // A cap on lights a frame under which a sign starts at half its detail.
    private static final int FEW_LIGHTS = 64;
    // The first hold before a sign's detail probes back up, in ticks, and the steps signs side by side are set apart.
    private static final int FIRST_HOLD = 40;
    private static final int HOLD_STEP = 10;
    private static final int HOLD_STEPS = 4;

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
         * drawn the stronger the less it does ({@code HaloShares.strength}): 0 from a renderer that cannot tell, so the
         * halo shows whole.
         */
        default float shown(Object sign, int key) {
            return 0;
        }

        /**
         * Whether a light the sign cast, by its key, was left out of the frame drawn for the renderer's cap on lights a
         * frame: never from a renderer without one.
         */
        default boolean pastCap(Object sign, int key) {
            return false;
        }

        /**
         * Whether a light the sign cast, by its key, was in sight in the last frame drawn, as the renderer ranks lights
         * at its cap: every light from a renderer that cannot tell.
         */
        default boolean inSight(Object sign, int key) {
            return true;
        }

        /** The most lights the renderer draws a frame, all mods' together: no cap from a renderer without one. */
        default int maxLights() {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * A sign's light in the world, in blocks: its stretch's key among the sign's lights, its tubes' effect, from one
     * end to the other along its tubes' axis, facing out of its front (its length one), or none (0, 0, 0) for a
     * free sign, which lights both ways from its middle between its two faces' tubes, its color as RGB, the
     * game light it stands in for and its share of that light among the sign's lights standing in for the same cells
     * ({@link dev.neonart.light.rules.StandInShares}), how bright it is now, from 0 to 1, whether it is eased between
     * ticks, the blocks it stands in for besides those it lies in, some or all of its sign's cells ({@link CellBox}),
     * its share then counting in each of them, null for none, and how many lights it counts as, as one standing in for
     * several lights' worth of light does, one for itself alone.
     */
    public record Placed(int key, Effect effect, double x1, double y1, double z1, double x2, double y2, double z2,
        double facingX, double facingY, double facingZ, int color, int light, float share, float intensity,
        boolean smooth, @Nullable BoundingBox box, float countsAs) {
        /** A steady tube's light, lit whole, eased between ticks, standing in for the blocks it lies in alone. */
        public Placed(int key, double x1, double y1, double z1, double x2, double y2, double z2, double facingX,
            double facingY, double facingZ, int color, int light, float share) {
            this(key, Effect.STEADY, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light, share, 1, true,
                null, 1);
        }

        /** The same light at another brightness. */
        public Placed withIntensity(float brightness) {
            return new Placed(key, effect, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light,
                share, brightness, smooth, box, countsAs);
        }

        /** The same light kept by another key. */
        public Placed withKey(int other) {
            return new Placed(other, effect, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light,
                share, intensity, smooth, box, countsAs);
        }

        /** The same light standing in for the blocks of a box besides its own, or for its own alone for none. */
        public Placed withBox(@Nullable BoundingBox blocks) {
            return new Placed(key, effect, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light,
                share, intensity, smooth, blocks, countsAs);
        }

        /** The same light counting as so many lights. */
        public Placed withCountsAs(float count) {
            return new Placed(key, effect, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light,
                share, intensity, smooth, box, count);
        }
    }

    /** Where the signs are seen from, for their detail: the camera's place. */
    public interface View {
        /** Where the camera is. */
        Vec3 eye();
    }

    /** The view of no camera, as before the client starts: from the world's origin. */
    private static final View EVERYWHERE = () -> Vec3.ZERO;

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
     * A sign's lights as last fitted: its design's levels in hand, and the levels cast until they land, from its
     * anchor, lying its way, held by its mount; each level's lights, most first, placed in the world lit whole stretch
     * by stretch (none for an empty stretch), and as fitted in its own space, the empty stretches left out; whether
     * every light is of steady tubes, so it is cast lit whole each tick.
     */
    record Cast(@Nullable Building<DetailLevels> fitting, BlockPos anchor, Lie lie, Mount mount,
        @Nullable DetailLevels levels, List<List<Placed>> placed, List<List<Segment>> fitted, boolean steady) {
        // The light of a stretch of so many, as bright as its stretch is for the tick the frames draw; none for an
        // empty stretch.
        @Nullable
        Placed at(int stretches, int stretch, long drawn) {
            Placed light = placed.get(level(stretches)).get(stretch);
            return light == null || steady ? light : lit(light, levels.fitted(stretches, stretch), drawn,
                anchor.asLong());
        }

        // The lights of so many stretches as fitted, in stretch order, the empty ones left out.
        List<Segment> fittedAt(int stretches) {
            return fitted.get(level(stretches));
        }

        // Whether it casts any light.
        boolean lights() {
            return !fitted.get(level(1)).isEmpty();
        }

        // The same lights with another fit in hand.
        Cast fitting(Building<DetailLevels> other) {
            return new Cast(other, anchor, lie, mount, levels, placed, fitted, steady);
        }
    }

    /**
     * A sign's side of its detail: what fits each stretch's light from its cast, and the group of lights it sets,
     * through the renderer. It holds its sign weakly, as the maps it lies in do.
     */
    private static final class Lamps implements SignDetail.Group<Placed>, SignDetail.Tubes<Placed> {
        private final WeakReference<SignBlockEntity> sign;

        Lamps(SignBlockEntity sign) {
            this.sign = new WeakReference<>(sign);
        }

        @Override
        public Placed fitted(int stretches, int stretch) {
            SignBlockEntity at = sign.get();
            Cast cast = at == null ? null : CAST.get(at);
            return cast == null || at.getLevel() == null ? null : cast.at(stretches, stretch,
                EffectClock.drawn(at.getLevel()));
        }

        @Override
        public boolean pastCap(int key) {
            SignBlockEntity at = sign.get();
            return at != null && renderer.pastCap(at, key);
        }

        @Override
        public boolean inSight(int key) {
            SignBlockEntity at = sign.get();
            return at != null && renderer.inSight(at, key);
        }

        @Override
        public float shown(int key) {
            SignBlockEntity at = sign.get();
            return at == null ? 0 : renderer.shown(at, key);
        }

        @Override
        public void set(Map<Integer, Placed> lights) {
            SignBlockEntity at = sign.get();
            Cast cast = at == null ? null : CAST.get(at);
            SignDetail<Placed> detail = at == null ? null : DETAIL.get(at);
            if (cast == null || detail == null || at.getLevel() == null) {
                return;
            }
            List<Placed> keyed = new ArrayList<>(lights.size());
            lights.forEach((key, light) -> keyed.add(light.withKey(key)));
            LIT.put(at, new Lit(EffectClock.drawn(at.getLevel()), keyed, cast.fittedAt(detail.stretches()),
                cast.fittedAt(SignDetail.MOST)));
            renderer.cast(at, at.getLevel(), keyed);
        }
    }

    private static final Map<SignBlockEntity, Cast> CAST = new WeakHashMap<>();
    private static final Map<SignBlockEntity, SignDetail<Placed>> DETAIL = new WeakHashMap<>();
    // The signs a play test holds at a detail of its own (neonart:detail), left out of the checks against the cap.
    private static final Map<SignBlockEntity, Integer> PINNED = new WeakHashMap<>();
    // Each sign's lights as last handed over, as bright as they were then, the tick they were set for, and as fitted.
    private static final Map<SignBlockEntity, Lit> LIT = new WeakHashMap<>();
    private static volatile Renderer renderer = NONE;
    private static volatile Supplier<Object> clientLevel = () -> null;
    private static volatile View view = EVERYWHERE;
    // The client ticks in which signs ticked, and whether any has in this one.
    private static long clientTicks;
    private static boolean signsTicked;
    // Where the camera stood and the renderer's cap as the signs' first holds last came back.
    @Nullable
    private static Vec3 heldFrom;
    private static int heldCap;

    private SignLights() {
    }

    /**
     * A sign's lights as last handed over, the tick the frames after drew them for, and as fitted, in order; and as
     * fitted at its finest detail, from the same fit.
     */
    private record Lit(long drawn, List<Placed> lights, List<Segment> fitted, List<Segment> finest) {
    }

    /** Casts the signs' lights through a light renderer from now on, in place of none: as the client starts. */
    public static void castThrough(Renderer lights) {
        renderer = lights;
    }

    /** Tells the signs which level is the client's own, the only one whose signs cast: as the client starts. */
    public static void inLevel(Supplier<Object> level) {
        clientLevel = level;
    }

    /** What casts the signs' lights now, as told; casting nothing before a light renderer is. */
    public static Renderer renderer() {
        return renderer;
    }

    /** Tells the signs where they are seen from, for their detail: as the client starts. */
    public static void seenThrough(View camera) {
        view = camera;
    }

    /** Whether a light renderer is installed, so the signs tick on the client to cast through it. */
    public static boolean casts() {
        return renderer != NONE;
    }

    /**
     * Casts a sign's lights for this client tick, or lets them go where it casts none, as where it is switched off.
     * Whether its anchor's cell is lit says nothing: that cell may have no tube through it while the sign's others do.
     * A design is fitted on the game's background workers, as its mesh is built (a large one takes milliseconds); until
     * its fit lands, the sign casts what it cast before, or nothing.
     */
    public static void tick(SignBlockEntity sign) {
        signsTicked = true;
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || level != clientLevel.get() || design == null || !sign.switchedOn()) {
            gone(sign);
            return;
        }
        Lie lie = SignBlock.lieOf(sign.getBlockState());
        Mount mount = sign.mount();
        BlockPos anchor = sign.getBlockPos();
        Cast was = CAST.get(sign);
        Building<DetailLevels> fitting = Building.of(was == null ? null : was.fitting(), design, DetailLevels::of,
            Util.backgroundExecutor(), "fit a neon sign's lights");
        DetailLevels levels = fitting.latest();
        Cast cast = was;
        if (was == null || was.levels() != levels || !was.anchor().equals(anchor) || !was.lie().equals(lie)
            || was.mount() != mount) {
            cast = cast(fitting, anchor, lie, mount, levels);
            CAST.put(sign, cast);
        } else if (was.fitting() != fitting) {
            cast = was.fitting(fitting);
            CAST.put(sign, cast);
        }
        if (cast.lights()) {
            DETAIL.computeIfAbsent(sign, SignLights::detail).tick();
        } else if (was != null && was.lights()) {
            // Its tubes all taken away: what it cast let go, once, and its detail with it.
            LIT.remove(sign);
            DETAIL.remove(sign);
            renderer.gone(sign);
        }
    }

    /**
     * A light as bright as its stretch is for the tick the coming frames draw ({@link EffectClock#drawn}): a snapping
     * light as it is at that tick, as it is drawn as set from the next frame; an eased light as it is a tick later, as
     * the renderer eases toward what it is set to over the next tick, so it runs from one tick's brightness to the
     * next's as the frames draw its tube. The light with the segment it was placed from; a sign at a place, packed as a
     * long.
     */
    static Placed lit(Placed light, Segment fitted, long drawn, long place) {
        long ticks = light.smooth() ? drawn + 1 : drawn;
        return light.withIntensity(fitted.stretch().brightness(ticks, place));
    }

    /** Lets a sign's lights go, where it cast any: gone from its level, or in another level. */
    public static void gone(SignBlockEntity sign) {
        LIT.remove(sign);
        DETAIL.remove(sign);
        PINNED.remove(sign);
        if (CAST.remove(sign) != null) {
            renderer.gone(sign);
        }
    }

    /** Every sign casting its lights now. */
    public static Set<SignBlockEntity> casting() {
        return Collections.unmodifiableSet(CAST.keySet());
    }

    /** The lights a sign cast last, each by its key, as bright as they were then; none where it casts none. */
    public static List<Placed> castBy(SignBlockEntity sign) {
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
        Lit lit = LIT.get(sign);
        return lit == null ? List.of() : lit.fitted();
    }

    /**
     * The lights of the fit a sign cast last at its finest detail, in its own space, in pixels, in stretch order: those
     * it casts where it casts that; none if it casts none.
     */
    public static List<Segment> finestBy(SignBlockEntity sign) {
        Lit lit = LIT.get(sign);
        return lit == null ? List.of() : lit.finest();
    }

    /**
     * A sign's lights at a detail of its own, 8, 4, 2 or 1 stretches, as its cast places them, whatever detail it casts
     * at now: for a play test laying them out. None before they land.
     */
    public static List<Placed> lightsAt(SignBlockEntity sign, int stretches) {
        Cast cast = CAST.get(sign);
        return cast == null ? List.of() : cast.placed().get(level(stretches)).stream().filter(Objects::nonNull)
            .toList();
    }

    /** How many stretches a sign's lights are fitted to now, 8, 4, 2 or 1; 0 where it casts none. */
    public static int detailOf(SignBlockEntity sign) {
        SignDetail<Placed> detail = DETAIL.get(sign);
        return detail == null ? 0 : detail.stretches();
    }

    /** How many of the lights a sign cast last the renderer left out for its cap on lights a frame. */
    public static int cappedOf(SignBlockEntity sign) {
        return (int) castBy(sign).stream().filter(light -> renderer.pastCap(sign, light.key())).count();
    }

    /** How strongly a light a sign cast shows in the frame being drawn, from 0 to 1. */
    public static float shown(SignBlockEntity sign, Placed light) {
        return renderer.shown(sign, light.key());
    }

    /** How far out from where a wall would be a free sign's lights lie, in blocks: its blocks' middle. */
    private static final double FREE_DEPTH = 0.5;

    /** A light as fitted, as a sign on a wall anchored at a place, lying a way, casts it in the world, lit whole. */
    public static Placed placed(BlockPos anchor, Lie lie, Segment segment) {
        return placed(anchor, lie, Mount.WALL, segment);
    }

    /**
     * A light as fitted, as a sign anchored at a place, lying a way, held by a mount, casts it in the world, lit
     * whole: along its tubes' axis, facing out of the wall, or for a free sign in the blocks' middle between its two
     * faces' tubes, facing no way, so it lights both sides.
     */
    public static Placed placed(BlockPos anchor, Lie lie, Mount mount, Segment segment) {
        boolean free = mount.twoSided();
        double depth = free ? FREE_DEPTH : TubeMesh.AXIS / Limits.PIXELS;
        Vec3 one = SignSpace.inWorld(anchor, lie, segment.x1() / Limits.PIXELS, segment.y1() / Limits.PIXELS,
            depth);
        Vec3 other = SignSpace.inWorld(anchor, lie, segment.x2() / Limits.PIXELS, segment.y2() / Limits.PIXELS,
            depth);
        Effect effect = segment.stretch().animation().effect();
        Direction out = lie.out();
        return new Placed(0, effect, one.x, one.y, one.z, other.x, other.y, other.z, free ? 0 : out.getStepX(),
            free ? 0 : out.getStepY(), free ? 0 : out.getStepZ(), segment.color(), Signs.LIGHT, segment.share(), 1,
            !Effects.snaps(effect), null, 1);
    }

    /** The blocks a sign of a design anchored at a place, lying a way, takes: its cells, corner to corner. */
    public static BoundingBox cellsOf(BlockPos anchor, Lie lie, Design design) {
        return cellsOf(anchor, lie, new CellBox(0, 0, design.width() - 1, design.height() - 1));
    }

    // The blocks of a box on a sign's grid, the sign anchored at a place, lying a way: its cells, corner to corner.
    private static BoundingBox cellsOf(BlockPos anchor, Lie lie, CellBox box) {
        return BoundingBox.fromCorners(SignSpace.cellPos(anchor, lie, new Cell(box.minCol(), box.minRow())),
            SignSpace.cellPos(anchor, lie, new Cell(box.maxCol(), box.maxRow())));
    }

    /**
     * A sign's lights at every detail of its levels, placed from its anchor lying its way, held by its mount; none
     * before they land.
     */
    static Cast cast(@Nullable Building<DetailLevels> fitting, BlockPos anchor, Lie lie, Mount mount,
        @Nullable DetailLevels levels) {
        List<List<Placed>> placed = new ArrayList<>();
        List<List<Segment>> fitted = new ArrayList<>();
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            List<Segment> level = new ArrayList<>();
            placed.add(placedLevel(anchor, lie, mount, levels, stretches, level));
            fitted.add(List.copyOf(level));
        }
        boolean steady = fitted.stream().flatMap(List::stream).allMatch(light -> light.stretch().animation().effect()
            == Effect.STEADY);
        return new Cast(fitting, anchor, lie, mount, levels, List.copyOf(placed), List.copyOf(fitted), steady);
    }

    // A level's lights placed stretch by stretch, none for an empty one, each counting as the lights it stands for,
    // in its box where it has one, each fitted one added to those given.
    private static List<Placed> placedLevel(BlockPos anchor, Lie lie, Mount mount,
        @Nullable DetailLevels levels, int stretches, List<Segment> fitted) {
        List<Placed> placed = new ArrayList<>(stretches);
        float counts = levels == null ? 1 : levels.countsAs(stretches);
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment segment = levels == null ? null : levels.fitted(stretches, stretch);
            CellBox cells = levels == null ? null : levels.box(stretches, stretch);
            BoundingBox box = cells == null ? null : cellsOf(anchor, lie, cells);
            placed.add(segment == null ? null
                : placed(anchor, lie, mount, segment).withBox(box).withCountsAs(counts));
            if (segment != null) {
                fitted.add(segment);
            }
        }
        return Collections.unmodifiableList(placed);
    }

    // A level's place among a cast's, from the most stretches to one.
    private static int level(int stretches) {
        return Integer.numberOfTrailingZeros(SignDetail.MOST / stretches);
    }

    /**
     * After each client tick: every 10, the detail of each sign casting in the client's level, the nearest first, each
     * sign let be where none of its lights is in sight; each sign's first hold given back as the camera moves 16 blocks
     * or the renderer's cap changes. Counted in the client's own ticks in which signs ticked: not by the level's time,
     * which follows the server's and jumps, nor while the game is paused or its ticks frozen, when no sign ticks and
     * none of its lights changes, so no check changes them unseen.
     */
    public static void clientTick() {
        if (!signsTicked) {
            return;
        }
        signsTicked = false;
        clientTicks++;
        if (clientTicks % CHECK_EVERY != 0 || DETAIL.isEmpty()) {
            return;
        }
        Vec3 from = view.eye();
        int cap = renderer.maxLights();
        if (heldFrom == null || cap != heldCap || from.distanceToSqr(heldFrom) >= MOVED * MOVED) {
            heldFrom = from;
            heldCap = cap;
            DETAIL.values().forEach(SignDetail::holdAnew);
        }
        Object level = clientLevel.get();
        List<SignDetail<Placed>> nearestFirst = DETAIL.entrySet().stream()
            .filter(entry -> entry.getKey().getLevel() == level && !PINNED.containsKey(entry.getKey()))
            .sorted(Comparator.comparingDouble(entry -> entry.getKey().getBlockPos().distToCenterSqr(from)))
            .map(Map.Entry::getValue).toList();
        SignDetail.checkAll(nearestFirst, clientTicks);
    }

    // A sign's detail, at its most or at half under a low cap, or where a play test pinned it; its first hold set apart
    // from its neighbors' by its place.
    private static SignDetail<Placed> detail(SignBlockEntity sign) {
        Lamps lamps = new Lamps(sign);
        Integer pinned = PINNED.get(sign);
        int stretches = pinned != null ? pinned
            : renderer.maxLights() < FEW_LIGHTS ? SignDetail.MOST / 2 : SignDetail.MOST;
        return new SignDetail<>(lamps, lamps, firstHold(sign.getBlockPos()), stretches, clientTicks);
    }

    /**
     * Holds a sign's lights at a detail of 8, 4, 2 or 1 stretches for a play test, its own lights cast and its halo
     * drawn over them as at any detail, but left out of the checks against the cap; or, for 0, lets its detail follow
     * the cap again, from where a new sign's starts. Its detail made afresh as it next ticks either way. The pin lasts
     * while the sign casts: one switched off, without a design, gone or laid out by the light trials forgets it.
     */
    public static void pin(SignBlockEntity sign, int stretches) {
        if (stretches != 0 && !List.of(1, 2, 4, SignDetail.MOST).contains(stretches)) {
            throw new IllegalArgumentException("no detail of " + stretches + " stretches");
        }
        if (stretches == 0) {
            PINNED.remove(sign);
        } else {
            PINNED.put(sign, stretches);
        }
        DETAIL.remove(sign);
    }

    /**
     * A sign's first hold, 40, 50, 60 or 70 ticks, mixed from its place, so signs in a row probe apart at any spacing
     * along any axis: a block's packed place keeps only its height and z's sign in its low bits, so they alone set a
     * hold taken from them.
     */
    static int firstHold(BlockPos place) {
        return FIRST_HOLD + HOLD_STEP * Math.floorMod(Effects.seed(place.asLong(), 0), HOLD_STEPS);
    }
}
