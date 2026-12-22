package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import javax.annotation.Nullable;

/**
 * A design's clear acrylic panel (docs/backlog/28-acrylic-and-wire-frame.md): cut to its tubes' outline with a margin,
 * as custom neon is cut, any hole in it filled, as thick as a board and lying where a board would, its tubes standing
 * on its face. Drawn see-through, its faces faint and its cut edges catching more light, as acrylic's do.
 */
public final class AcrylicPanel {
    /** How far the panel reaches past the tubes' glass, in pixels. */
    public static final float MARGIN = 2;
    /** The panel's faces' color, as ARGB: a faint cool white. */
    static final int FACE = 0x1AE6F0FF;
    /** Its cut edges' color, as ARGB: brighter, as an acrylic edge catches the light. */
    static final int EDGE = 0x66F2F8FF;

    private AcrylicPanel() {
    }

    // The panel last cut and its design, as a mesh's budget asks for one design's panel over and over; shared by the
    // threads meshes are built on, each cut whole before it is kept.
    @Nullable
    private static volatile Cut last;

    /** The pixels a design's panel covers: its tubes' and those within the margin of them, holes filled. */
    public static Footprint of(Design design) {
        Cut cut = last;
        if (cut == null || cut.design() != design) {
            cut = new Cut(design, Footprint.of(design).grown(MARGIN).filled());
            last = cut;
        }
        return cut.panel();
    }

    /** A design and the panel cut for it. */
    private record Cut(Design design, Footprint panel) {
    }

    /** How many of a design's blocks its panel reaches into, as the bill counts its glass panes. */
    public static int blocks(Design design) {
        return of(design).blocks();
    }

    /** How many quads a panel is drawn as: its faces' boxes, back and front, and its edges. */
    static int quads(Footprint panel) {
        return 2 * panel.boxes().size() + edges(panel, null);
    }

    // Writes a panel's quads, its back on the wall and its face a board's depth off it, then its edges.
    static void build(TubeMesh.Builder to, Footprint panel) {
        float face = TubeMesh.BOARD;
        for (int[] box : panel.boxes()) {
            to.quad(rect(box[0], box[1], box[2], box[3], face), FACE);
            to.quad(rect(box[0], box[1], box[2], box[3], 0), FACE);
        }
        edges(panel, to);
    }

    // A flat rectangle at a depth, in the sign's space, from pixel corners.
    private static float[] rect(float x1, float y1, float x2, float y2, float z) {
        return TubeMesh.corners(TubeMesh.block(x1, y1, z), TubeMesh.block(x2, y1, z), TubeMesh.block(x2, y2, z),
            TubeMesh.block(x1, y2, z));
    }

    // The panel's cut edges, each run of pixels along one side with nothing past it a quad from its back to its face;
    // written where given a builder; how many.
    private static int edges(Footprint panel, @Nullable TubeMesh.Builder to) {
        int count = 0;
        for (int side = 0; side < 4; side++) {
            int lines = side < 2 ? panel.height() : panel.width();
            for (int line = 0; line < lines; line++) {
                count += edges(panel, side, line, to);
            }
        }
        return count;
    }

    // The cut edges along one line of pixels on one side, written where given a builder; how many.
    private static int edges(Footprint panel, int side, int line, @Nullable TubeMesh.Builder to) {
        int length = side < 2 ? panel.width() : panel.height();
        int count = 0;
        int from = -1;
        for (int at = 0; at <= length; at++) {
            boolean open = at < length && open(panel, side, line, at);
            if (open && from < 0) {
                from = at;
            } else if (!open && from >= 0) {
                count++;
                write(to, edge(side, line, from, at, TubeMesh.BOARD));
                from = -1;
            }
        }
        return count;
    }

    private static void write(@Nullable TubeMesh.Builder to, float[] quad) {
        if (to != null) {
            to.quad(quad, EDGE);
        }
    }

    // Whether a pixel is the panel's with nothing past one side of it: below, above, left or right.
    private static boolean open(Footprint panel, int side, int line, int at) {
        int x = side < 2 ? at : line;
        int y = side < 2 ? line : at;
        int[][] past = {{x, y - 1}, {x, y + 1}, {x - 1, y}, {x + 1, y}};
        return panel.has(x, y) && !panel.has(past[side][0], past[side][1]);
    }

    // The quad along a run of one side's open pixels, from the panel's back to its face.
    private static float[] edge(int side, int line, int from, int to, float face) {
        float level = side == 0 || side == 2 ? line : line + 1;
        if (side < 2) {
            return TubeMesh.corners(TubeMesh.block(from, level, 0), TubeMesh.block(to, level, 0),
                TubeMesh.block(to, level, face), TubeMesh.block(from, level, face));
        }
        return TubeMesh.corners(TubeMesh.block(level, from, 0), TubeMesh.block(level, to, 0),
            TubeMesh.block(level, to, face), TubeMesh.block(level, from, face));
    }
}
