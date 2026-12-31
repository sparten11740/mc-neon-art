package dev.neonart.light;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.effects.EffectClock;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.DetailLevels;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares.CellBox;
import dev.neonart.light.rules.SignDetail;
import dev.neonart.light.rules.StreetDetail;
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
 * lights a frame leaves it among the signs in view ({@link StreetDetail}: 8, 4, 2 or 1, checked every 10 client ticks),
 * placed in the world along its tubes' axis ({@link SignSpace}), in their colors, facing out of its wall, standing in
 * for the game light its blocks give and reaching as far, each as bright as the stretch of its tube it lies along is by
 * that tube's effect then, snapping from tick to tick where the effect snaps
 * ({@link dev.neonart.effects.rules.Effects#snaps}) and eased between ticks otherwise, and kept by its stretch's key.
 * Handed over whole each client tick of the sign, in view or not, so its light goes on falling on what is in view
 * though the sign is not, and goes soon after the sign stops ticking. A sign casts only while it is lit, holds a design
 * and stands in the client's own level, never a contraption's: otherwise, and once it is gone, its lights are let go,
 * and it comes back at the detail the street leaves it then. Fitted again only when its design changes. With no light
 * renderer nothing is fitted, handed over or ticked. Client main thread only.
 */
public final class SignLights {
    /** Client ticks between two checks of the signs' detail. */
    static final int CHECK_EVERY = 10;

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

        /** The same light standing in for another share of its cells' light. */
        public Placed withShare(float other) {
            return new Placed(key, effect, x1, y1, z1, x2, y2, z2, facingX, facingY, facingZ, color, light,
                other, intensity, smooth, box, countsAs);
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
     * by stretch (none for an empty stretch); the finest as fitted in its own space, the empty stretches left out;
     * whether every light is of steady tubes, so it is cast lit whole each tick.
     */
    record Cast(@Nullable Building<DetailLevels> fitting, BlockPos anchor, Lie lie, Mount mount,
        @Nullable DetailLevels levels, List<List<Placed>> placed, List<Segment> finest, boolean steady) {
        // The light of a stretch of so many, as bright as its stretch is for the tick the frames draw; none for an
        // empty stretch.
        @Nullable
        Placed at(int stretches, int stretch, long drawn) {
            Placed light = placed.get(level(stretches)).get(stretch);
            return light == null || steady ? light : lit(light, levels.fitted(stretches, stretch), drawn,
                anchor.asLong());
        }

        // Whether it casts any light.
        boolean lights() {
            return !finest.isEmpty();
        }

        // The same lights with another fit in hand.
        Cast fitting(Building<DetailLevels> other) {
            return new Cast(other, anchor, lie, mount, levels, placed, finest, steady);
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
        public Placed part(Placed light, float part) {
            return light.withShare(light.share() * part);
        }

        @Override
        public boolean inSight(int key) {
            SignBlockEntity at = sign.get();
            return at != null && renderer.inSight(at, key);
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
            int now = (int) cast.placed().get(level(detail.stretches())).stream().filter(Objects::nonNull).count();
            LIT.put(at, new Lit(EffectClock.drawn(at.getLevel()), List.copyOf(keyed.subList(0, now)), cast,
                detail.levels()));
            renderer.cast(at, at.getLevel(), keyed);
        }
    }

    private static final Map<SignBlockEntity, Cast> CAST = new WeakHashMap<>();
    private static final Map<SignBlockEntity, SignDetail<Placed>> DETAIL = new WeakHashMap<>();
    // The signs a play test holds at a detail of its own (neonart:detail), left out of the street's checks.
    private static final Map<SignBlockEntity, Integer> PINNED = new WeakHashMap<>();
    // Each sign's lights as last handed over, as bright as they were then, their tick, and what cast them.
    private static final Map<SignBlockEntity, Lit> LIT = new WeakHashMap<>();
    private static volatile Renderer renderer = NONE;
    private static volatile Supplier<Object> clientLevel = () -> null;
    private static volatile View view = EVERYWHERE;
    // The client ticks in which signs ticked, and whether any has in this one.
    private static long clientTicks;
    private static boolean signsTicked;
    // The street's detail and the client's level it is of: made afresh for another, whose signs start whole.
    private static StreetDetail street = new StreetDetail();
    private static WeakReference<Object> streetLevel = new WeakReference<>(null);

    private SignLights() {
    }

    /**
     * A sign's lights as last handed over, those of the level it is cut into: the tick the frames after drew them for,
     * the cast they are from, and each level cast, both while it fades from one to another.
     */
    private record Lit(long drawn, List<Placed> lights, Cast cast, List<SignDetail.Level> levels) {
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
     * next's as the frames draw its tube; as much dimmer as its detail's lights are. The light with the segment it was
     * placed from; a sign at a place, packed as a long.
     */
    static Placed lit(Placed light, Segment fitted, long drawn, long place) {
        long ticks = light.smooth() ? drawn + 1 : drawn;
        return light.withIntensity(light.intensity() * fitted.stretch().brightness(ticks, place));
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

    /**
     * The lights a sign cast last, each by its key, as bright as they were then; none where it casts none. While its
     * detail fades from one level to another, those of the other.
     */
    public static List<Placed> castBy(SignBlockEntity sign) {
        Lit lit = LIT.get(sign);
        return lit == null ? List.of() : lit.lights();
    }

    /** The tick the lights a sign cast last were set for, the tick the frames after drew; -1 where it casts none. */
    public static long litFor(SignBlockEntity sign) {
        Lit lit = LIT.get(sign);
        return lit == null ? -1 : lit.drawn();
    }

    /**
     * How much of the light a sign casts for its tubes of a color, an effect and timing, and a tube, shows in the frame
     * being drawn, from 0 to 1 ({@link HaloShares#shown}): while it fades from one detail to another, of both, each for
     * its part.
     */
    public static float shown(SignBlockEntity sign, int color, Animation animation, int tube) {
        Lit lit = LIT.get(sign);
        float shown = 0;
        for (SignDetail.Level level : lit == null ? List.<SignDetail.Level>of() : lit.levels()) {
            int[] keys = level.keys();
            shown += level.part() * HaloShares.shown(lit.cast().levels().at(keys.length), color, animation, tube,
                stretch -> renderer.shown(sign, keys[stretch]));
        }
        return shown;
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

    // How far inside its blocks a free sign's lights lie at the least, in blocks, so a light standing in for its cells'
    // own lies in one of them where the sign hangs past them, against a pane.
    private static final double INSIDE = 1 / 16.0;

    /** A light as fitted, as a sign on a wall anchored at a place, lying a way, casts it in the world, lit whole. */
    public static Placed placed(BlockPos anchor, Lie lie, Segment segment) {
        return placed(anchor, lie, Mount.WALL, segment);
    }

    /**
     * A light as fitted, as a sign anchored at a place, lying a way, held by a mount, casts it in the world, lit
     * whole: along its tubes' axis, facing out of the wall, or for a free sign in its slab's middle between its two
     * faces' tubes, held inside its blocks, facing no way, so it lights both sides.
     */
    public static Placed placed(BlockPos anchor, Lie lie, Mount mount, Segment segment) {
        boolean free = mount.twoSided();
        double depth = free ? Math.max(INSIDE, Math.min(1 - INSIDE, mount.slab().middle() / Limits.PIXELS))
            : TubeMesh.AXIS / Limits.PIXELS;
        Vec3 one = SignSpace.inWorld(anchor, lie, segment.x1() / Limits.PIXELS, segment.y1() / Limits.PIXELS,
            depth);
        Vec3 other = SignSpace.inWorld(anchor, lie, segment.x2() / Limits.PIXELS, segment.y2() / Limits.PIXELS,
            depth);
        Effect effect = segment.stretch().animation().effect();
        Direction out = lie.out();
        return new Placed(0, effect, one.x, one.y, one.z, other.x, other.y, other.z, free ? 0 : out.getStepX(),
            free ? 0 : out.getStepY(), free ? 0 : out.getStepZ(), segment.cast(), Signs.LIGHT, segment.share(), 1,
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
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            placed.add(placedLevel(anchor, lie, mount, levels, stretches));
        }
        List<Segment> finest = levels == null ? List.of() : levels.finest();
        boolean steady = finest.stream().allMatch(light -> light.stretch().animation().effect() == Effect.STEADY);
        return new Cast(fitting, anchor, lie, mount, levels, List.copyOf(placed), finest, steady);
    }

    // A level's lights placed stretch by stretch, none for an empty one, each counting as the lights it stands for, as
    // bright as the level's shine, in its box where it has one.
    private static List<Placed> placedLevel(BlockPos anchor, Lie lie, Mount mount,
        @Nullable DetailLevels levels, int stretches) {
        List<Placed> placed = new ArrayList<>(stretches);
        float counts = levels == null ? 1 : levels.countsAs(stretches);
        float brightness = levels == null ? 1 : levels.brightness(stretches);
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment segment = levels == null ? null : levels.fitted(stretches, stretch);
            CellBox cells = levels == null ? null : levels.box(stretches, stretch);
            BoundingBox box = cells == null ? null : cellsOf(anchor, lie, cells);
            placed.add(segment == null ? null
                : placed(anchor, lie, mount, segment).withBox(box).withCountsAs(counts).withIntensity(brightness));
        }
        return Collections.unmodifiableList(placed);
    }

    // A level's place among a cast's, from the most stretches to one.
    private static int level(int stretches) {
        return Integer.numberOfTrailingZeros(SignDetail.MOST / stretches);
    }

    /**
     * After each client tick: every 10, the detail of every sign casting in the client's level but the pinned ones, set
     * together ({@link StreetDetail}). Counted in the client's own ticks in which signs ticked, not by the level's
     * time, which follows the server's and jumps: while the game's ticks are frozen, or it is paused, no sign ticks and
     * none changes.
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
        Object level = clientLevel.get();
        street().check(DETAIL.entrySet().stream()
            .filter(entry -> entry.getKey().getLevel() == level && !PINNED.containsKey(entry.getKey()))
            .map(entry -> new StreetDetail.Sign(entry.getValue(), CAST.get(entry.getKey()).levels(),
                blocksOff(entry.getKey()))).toList(), renderer.maxLights(), clientTicks);
    }

    private static StreetDetail street() {
        Object level = clientLevel.get();
        if (streetLevel.get() != level) {
            street = new StreetDetail();
            streetLevel = new WeakReference<>(level);
        }
        return street;
    }

    // How many blocks off the camera a sign is, by the nearest point of all it draws.
    private static double blocksOff(SignBlockEntity sign) {
        return Math.sqrt(sign.bounds().distanceToSqr(view.eye()));
    }

    // A sign's detail, its lights fitted: at as many as the street leaves it now, or as a play test pinned it at.
    private static SignDetail<Placed> detail(SignBlockEntity sign) {
        Lamps lamps = new Lamps(sign);
        Integer pinned = PINNED.get(sign);
        int stretches = pinned != null ? pinned
            : street().fewest(CAST.get(sign).levels(), blocksOff(sign));
        return new SignDetail<>(lamps, lamps, stretches, clientTicks);
    }

    /**
     * Holds a sign's lights at a detail of 8, 4, 2 or 1 stretches for a play test, its own lights cast and its halo
     * drawn over them as at any detail, but left out of the street's checks; or, for 0, lets its detail follow the
     * street again, from where a new sign's starts. Its detail made afresh as it next ticks either way. The pin lasts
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
}
