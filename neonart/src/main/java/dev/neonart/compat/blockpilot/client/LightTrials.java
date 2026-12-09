package dev.neonart.compat.blockpilot.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.SignDetail;
import dev.neonart.light.rules.StandInShares;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Other ways a hung sign's light could be laid out, tried in place of its own in a play test, for the light renderer's
 * question whether a large board of many tubes is lit as well by fewer lights: each straight across its tubes' width,
 * facing out of the wall as the sign's own do, one at mid height, one low (at a sixth of the tubes' height), two at a
 * quarter and three quarters at 0.6 of their brightness, four at the eighths at 0.25, one through the middle of each
 * block row at full brightness, so every cell's game light is stood in for, or one along the edge between each pair of
 * block rows, which stands in for both, as a light along a cell's edge does. Each stands in for its share of the game
 * light of the cells it crosses, as the sign's own lights do ({@link StandInShares}), in the first tube's color. Or,
 * standing in for every cell of the sign, its box ({@link SignLights#cellsOf}), each light for its share by length of
 * them all: one across at mid height, two across at a quarter and three quarters, or one upright through the tubes'
 * middle from their lowest point to their highest, so it shines on what is above and below the sign from its ends, at
 * full brightness. Or, for the light renderer's question whether a light should count as several (countsAs), the sign's
 * own lights at a detail of its own: the finest, or its far one, each far light whole or stacked, as many copies at one
 * point as the finest lights' shares it stands for add up to (or half as many), each at its share, at full brightness
 * or at half; or its two or four lights a level or two nearer, each stacked so, the two at full brightness or at half;
 * or each of those lights alone, counting as the copies it would stack (Luminel 1.0.0-alpha.5).
 * Laid between the signs and the light renderer, so the sign's detail goes on as it does but for what is cast; its halo
 * given way whole, as to its own light drawn whole. The sign is cast afresh as a layout is set or cleared. Client main
 * thread only.
 */
final class LightTrials implements SignLights.Renderer {
    private static final Map<SignBlockEntity, Layout> TRIED = new WeakHashMap<>();
    private final SignLights.Renderer lights;

    /**
     * A layout: how bright each of its lights is, how many block rows each stands in for (0 where they lie by the
     * tubes' height instead), whether each stands in for the sign's every cell, and where each lies, a fraction of
     * the tubes' height up; or the detail of the sign's own lights it takes (0 for none), how many copies of each it
     * stacks, as a part of the finest lights' shares it stands for (0 for one copy), and whether each lies alone
     * counting as that many instead.
     */
    enum Layout {
        MIDDLE(1, 0, false, false, 0.5F),
        LOW(1, 0, false, false, 1 / 6F),
        TWO(0.6F, 0, false, false, 0.25F, 0.75F),
        FOUR(0.25F, 0, false, false, 0.125F, 0.375F, 0.625F, 0.875F),
        ROWS(1, 1, false, false),
        EDGES(1, 2, false, false),
        BOX1(1, 0, true, false, 0.5F),
        BOX2(1, 0, true, false, 0.25F, 0.75F),
        BOXV(1, 0, true, true),
        FINEST(SignDetail.MOST, 0, 1),
        FINEST_DIM(SignDetail.MOST, 0, 0.5F),
        FAR(1, 0, 1),
        STACKED(1, 1, 1),
        TWO_STACKED(2, 1, 1),
        FOUR_STACKED(4, 1, 1),
        STACKED_DIM(1, 1, 0.5F),
        TWO_STACKED_DIM(2, 1, 0.5F),
        HALF_STACKED(1, 0.5F, 1),
        COUNTED(1, 1, 1, true),
        TWO_COUNTED(2, 1, 1, true),
        FOUR_COUNTED(4, 1, 1, true),
        COUNTED_DIM(1, 1, 0.5F, true),
        TWO_COUNTED_DIM(2, 1, 0.5F, true),
        HALF_COUNTED(1, 0.5F, 1, true);

        private final float intensity;
        private final int rowsEach;
        private final boolean boxed;
        private final boolean upright;
        private final float[] heights;
        private final int detail;
        private final float stacked;
        private final boolean counted;

        Layout(float intensity, int rowsEach, boolean boxed, boolean upright, float... heights) {
            this.intensity = intensity;
            this.rowsEach = rowsEach;
            this.boxed = boxed;
            this.upright = upright;
            this.heights = heights;
            this.detail = 0;
            this.stacked = 0;
            this.counted = false;
        }

        Layout(int detail, float stacked, float intensity) {
            this(detail, stacked, intensity, false);
        }

        Layout(int detail, float stacked, float intensity, boolean counted) {
            this.intensity = intensity;
            this.rowsEach = 0;
            this.boxed = false;
            this.upright = false;
            this.heights = new float[0];
            this.detail = detail;
            this.stacked = stacked;
            this.counted = counted;
        }

        /** Every name a play test may write: the sign's own, then each layout's. */
        static String[] names() {
            return Stream.concat(Stream.of("own"), Arrays.stream(values()).map(layout -> layout.name()
                .toLowerCase(Locale.ROOT))).toArray(String[]::new);
        }

        /** The layout of a name, as a play test writes it; null for the sign's own, or a name of none. */
        @Nullable
        static Layout named(String name) {
            for (Layout layout : values()) {
                if (layout.name().toLowerCase(Locale.ROOT).equals(name)) {
                    return layout;
                }
            }
            return null;
        }
    }

    private LightTrials(SignLights.Renderer lights) {
        this.lights = lights;
    }

    /** A sign's light laid out so from now, or as its own again for none; laid between the signs and the renderer. */
    static void lay(SignBlockEntity sign, @Nullable Layout layout) {
        if (!(SignLights.renderer() instanceof LightTrials)) {
            SignLights.castThrough(new LightTrials(SignLights.renderer()));
        }
        if (layout == null) {
            TRIED.remove(sign);
        } else {
            TRIED.put(sign, layout);
        }
        SignLights.gone(sign);
    }

    @Override
    public void cast(Object sign, Object level, List<Placed> cast) {
        Layout layout = TRIED.get(sign);
        lights.cast(sign, level, layout == null ? cast : laidOut((SignBlockEntity) sign, layout));
    }

    @Override
    public void gone(Object sign) {
        lights.gone(sign);
    }

    @Override
    public float shown(Object sign, int key) {
        return TRIED.containsKey(sign) ? 1 : lights.shown(sign, key);
    }

    @Override
    public boolean pastCap(Object sign, int key) {
        return !TRIED.containsKey(sign) && lights.pastCap(sign, key);
    }

    @Override
    public boolean inSight(Object sign, int key) {
        return lights.inSight(sign, key);
    }

    @Override
    public int maxLights() {
        return lights.maxLights();
    }

    // A sign's lights in a layout: across its tubes' width at each height, sharing its cells' light, numbered in turn.
    private static List<Placed> laidOut(SignBlockEntity sign, Layout layout) {
        if (layout.detail > 0) {
            return ownLaidOut(sign, layout);
        }
        Design design = sign.design();
        if (design == null || design.tubes().isEmpty()) {
            return List.of();
        }
        List<Point> points = design.tubes().stream().map(Tube::points).flatMap(List::stream).toList();
        int left = points.stream().mapToInt(Point::x).min().orElse(0);
        int right = points.stream().mapToInt(Point::x).max().orElse(0);
        int low = points.stream().mapToInt(Point::y).min().orElse(0);
        int high = points.stream().mapToInt(Point::y).max().orElse(0);
        int color = design.tubes().get(0).color();
        List<Float> heights = new ArrayList<>();
        for (float height : layout.heights) {
            heights.add(low + height * (high - low));
        }
        for (int first = 0; layout.rowsEach > 0 && first < design.height(); first += layout.rowsEach) {
            heights.add((first + Math.min(layout.rowsEach, design.height() - first) / 2F) * Limits.PIXELS);
        }
        List<Segment> across = new ArrayList<>();
        for (float y : heights) {
            across.add(new Segment(left, y, right, y, color, across.size(), 1));
        }
        if (layout.upright) {
            across.add(new Segment((left + right) / 2F, low, (left + right) / 2F, high, color, 0, 1));
        }
        List<Segment> shared = layout.boxed ? StandInShares.boxed(across) : StandInShares.shared(design, across);
        Direction facing = sign.getBlockState().getValue(SignBlock.FACING);
        BoundingBox box = layout.boxed ? SignLights.cellsOf(sign.getBlockPos(), facing, design) : null;
        List<Placed> placed = new ArrayList<>();
        for (Segment light : shared) {
            placed.add(SignLights.placed(sign.getBlockPos(), facing, light).withKey(placed.size())
                .withIntensity(layout.intensity).withBox(box));
        }
        return placed;
    }

    /**
     * A sign's own lights at a layout's detail, at its brightness, each repeated where the layout stacks them: as many
     * copies at one point as the finest level's shares add up to over its own level's, times the layout's part (all,
     * or half), rounded, at least one, the same for each; so, as a light lights by its share, the level's copies light
     * as much as the finest lights, each light its own part. Where the layout counts them instead, each lies once,
     * counting as that many copies, unrounded. Each light's own count let go first, so copies stack its plain light and
     * the far layout is it alone. Each kept by its own key in turn.
     */
    private static List<Placed> ownLaidOut(SignBlockEntity sign, Layout layout) {
        List<Placed> level = SignLights.lightsAt(sign, layout.detail);
        double finest = SignLights.lightsAt(sign, SignDetail.MOST).stream().mapToDouble(Placed::share).sum();
        double here = Math.max(1e-6, level.stream().mapToDouble(Placed::share).sum());
        List<Placed> laid = new ArrayList<>();
        for (Placed light : level) {
            double times = layout.stacked == 0 ? 1 : layout.stacked * finest / here;
            Placed lit = light.withIntensity(light.intensity() * layout.intensity).withCountsAs(1);
            if (layout.counted) {
                laid.add(lit.withKey(laid.size()).withCountsAs((float) Math.max(1, times)));
                continue;
            }
            for (long copy = 0; copy < Math.max(1, Math.round(times)); copy++) {
                laid.add(lit.withKey(laid.size()));
            }
        }
        return laid;
    }
}
