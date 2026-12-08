package dev.neonart.compat.blockpilot.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;

/**
 * Other ways a hung sign's light could be laid out, tried in place of its own in a play test, for the light renderer's
 * question whether a large board of many tubes is lit as well by fewer lights: each straight across its tubes' width,
 * facing out of the wall as the sign's own do, one at mid height, one low (at a sixth of the tubes' height), two at a
 * quarter and three quarters at 0.6 of their brightness, four at the eighths at 0.25, or one through the middle of each
 * block row at full brightness, so every cell's game light is stood in for. Each stands in for its share
 * of the game light of the cells it crosses, as the sign's own lights do ({@link StandInShares}), in the first tube's
 * color. Laid between the signs and the light renderer, so the sign's detail goes on as it does but for what is cast;
 * its halo given way whole, as to its own light drawn whole. The sign is cast afresh as a layout is set or cleared.
 * Client main thread only.
 */
final class LightTrials implements SignLights.Renderer {
    private static final Map<SignBlockEntity, Layout> TRIED = new WeakHashMap<>();
    private final SignLights.Renderer lights;

    /**
     * A layout: how bright each of its lights is, and where each lies, a fraction of the tubes' height up; none for
     * one through each block row.
     */
    enum Layout {
        MIDDLE(1, 0.5F),
        LOW(1, 1 / 6F),
        TWO(0.6F, 0.25F, 0.75F),
        FOUR(0.25F, 0.125F, 0.375F, 0.625F, 0.875F),
        ROWS(1);

        private final float intensity;
        private final float[] heights;

        Layout(float intensity, float... heights) {
            this.intensity = intensity;
            this.heights = heights;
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

    @Override
    public float reach(int level) {
        return lights.reach(level);
    }

    // A sign's lights in a layout: across its tubes' width at each height, sharing its cells' light, numbered in turn.
    private static List<Placed> laidOut(SignBlockEntity sign, Layout layout) {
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
        for (int blockRow = 0; layout.heights.length == 0 && blockRow < design.height(); blockRow++) {
            heights.add((blockRow + 0.5F) * Limits.PIXELS);
        }
        List<Segment> across = new ArrayList<>();
        for (float y : heights) {
            across.add(new Segment(left, y, right, y, color, across.size(), 1));
        }
        List<Segment> shared = StandInShares.shared(design, across);
        List<Placed> placed = new ArrayList<>();
        for (Segment light : shared) {
            placed.add(SignLights.placed(sign.getBlockPos(), sign.getBlockState().getValue(SignBlock.FACING), light)
                .withKey(placed.size()).withIntensity(layout.intensity));
        }
        return placed;
    }
}
