package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import javax.annotation.Nullable;

/**
 * A design's clear acrylic panel (docs/backlog/28-acrylic-and-wire-frame.md): cut smooth round its tubes with a
 * margin ({@link AcrylicCut}), as custom neon is cut, any hole in it closed, lying where a board would, its tubes
 * standing on its face. Drawn as real acrylic looks: one picture on its face and again on its back, with the glow's
 * ({@link TubeMesh.Picture}), all but clear, a polished rim along its cut catching the light; and between them the
 * walls of its cut edge ({@link AcrylicEdge}), so it shows as thick as it is from the side.
 */
public final class AcrylicPanel {
    /** How far the panel reaches past the tubes' glass, in pixels. */
    public static final float MARGIN = 2;
    /**
     * How thick the panel is, in pixels, back from its face, which lies where a board's does: as thick as leaves it
     * just clear of a wall it stands off, and within the metal that holds its edge.
     */
    public static final float DEPTH = 0.9F;
    /** The panel's color, as RGB: a cool white. */
    static final int COLOR = 0xF2F8FF;
    /**
     * How strongly its face shows beside its rim, 0 to 255: all but clear, as acrylic is seen face on; a tenth of the
     * rim's at least, as from 26.4 a picture's texels less than a tenth opaque are dropped.
     */
    static final int FACE = 26;
    /**
     * How strongly its picture is drawn on its face, 0 to 1, its rim along the cut as a polished edge catches the
     * light; and on its back, fainter, seen through the panel.
     */
    public static final float STRENGTH = 0.34F;
    public static final float BACK_STRENGTH = 0.2F;
    // How far apart the picture's points lie, in pixels: fine enough that its rim and cut show smooth.
    static final float STEP = 0.25F;
    // How far in from the cut the rim is brightest, and how far either side of that it fades out, in pixels: wider
    // than the picture's points lie apart, so a point lies near its brightest wherever the cut runs.
    private static final float RIM_IN = 0.3F;
    private static final float RIM_WIDE = 0.35F;
    // How far either side of the cut the picture fades from the panel to nothing, in pixels, so its cut shows smooth.
    private static final float SOFT = 0.2F;

    // The panel last cut finely and its design, as meshes and the metal ask for one design's panel in turn, for the
    // pixels metal keeps out of, where it meets the panel, and the picture; and the panel last cut a pixel at a time,
    // as the bill and the designer ask for it on each edit, quickly. Shared by the threads they are built on, each cut
    // whole before it is kept.
    @Nullable
    private static volatile Cut last;
    @Nullable
    private static volatile Cut lastQuick;

    private AcrylicPanel() {
    }

    /**
     * The pixels a design's panel reaches into at all, as its bill and the designer count them: cut a pixel at a time,
     * quickly, as they ask on each edit.
     */
    public static Footprint of(Design design) {
        Cut cut = lastQuick;
        if (cut == null || cut.design() != design) {
            cut = Cut.of(design, 1);
            lastQuick = cut;
        }
        return cut.touched();
    }

    /** The pixels a design's panel reaches into at all, cut finely, as the metal holding it keeps out of them. */
    public static Footprint reached(Design design) {
        return cut(design).touched();
    }

    /** The pixels wholly in a design's panel, as stand-offs are set into. */
    public static Footprint whole(Design design) {
        return cut(design).whole();
    }

    /**
     * How far into a pixel of a design's panel, coming in from below, above, the left or the right (0 to 3), its cut
     * is met all the way across the pixel, in pixels: where metal as wide as the pixel, reaching it from that side,
     * meets the acrylic its whole width.
     */
    public static float met(Design design, int x, int y, int from) {
        return cut(design).pixels().met(x, y, from);
    }

    /** How many of a design's blocks its panel reaches into, as the bill counts its glass panes. */
    public static int blocks(Design design) {
        return of(design).blocks();
    }

    private static Cut cut(Design design) {
        Cut cut = last;
        if (cut == null || cut.design() != design) {
            cut = Cut.of(design, STEP);
            last = cut;
        }
        return cut;
    }

    /** A design, the panel cut for it, and the pixels that cut reaches into and holds whole. */
    private record Cut(Design design, AcrylicCut pixels, Footprint touched, Footprint whole) {
        static Cut of(Design design, float step) {
            AcrylicCut pixels = AcrylicCut.of(design, MARGIN, step);
            return new Cut(design, pixels, pixels.touched(), pixels.whole());
        }
    }

    /**
     * A design's panel as a picture over its whole sign, of no tube, on its face, the glow in front of it and the tubes
     * on that: each point as strong as the face where inside the cut, at its strongest along the rim just in from it,
     * fading to nothing across it; drawn at {@link #STRENGTH}, and again on its back at {@link #BACK_STRENGTH}.
     */
    static TubeMesh.Picture picture(Design design) {
        AcrylicCut cut = cut(design).pixels();
        int across = cut.width() + 1;
        int up = cut.height() + 1;
        byte[] alpha = new byte[across * up];
        for (int i = 0; i < alpha.length; i++) {
            alpha[i] = (byte) strength(cut.at(i % across, i / across));
        }
        return new TubeMesh.Picture(-1, COLOR, 0, 0, STEP, across, up, alpha, TubeMesh.BOARD);
    }

    /** Draws the walls of a design's panel's cut edge, followed so many times less closely than close up. */
    static void edge(TubeMesh.Builder walls, Design design, float coarser) {
        AcrylicEdge.draw(walls, design, cut(design).pixels(), TubeMesh.BOARD - DEPTH, TubeMesh.BOARD, coarser);
    }

    /** How strongly the panel shows, 0 to 255, at a point so far past its cut, in pixels, less than nought inside. */
    static int strength(float past) {
        float inside = Math.max(0, Math.min(1, (SOFT - past) / (2 * SOFT)));
        float rim = Math.max(0, 1 - Math.abs(past + RIM_IN) / RIM_WIDE);
        return Math.round(inside * (FACE + (255 - FACE) * rim));
    }
}
