package dev.neonart.sign.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.tube.rules.AcrylicPanel;
import dev.neonart.tube.rules.Footprint;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * The metal a sign is held by, drawn with it, as boxes in its own space (in blocks: x to its right as seen from the
 * front, y up, z out from where a wall would be), all inside its blocks, fitted to its design so it never crosses a
 * tube (docs/backlog/28-acrylic-and-wire-frame.md):
 * <ul>
 * <li>On a board, a bracket's plates and arms, chains, a post's socket or a base's plinth, standing out of the
 * board only where no tube is, else sunk into it; no part's face level with the board's.</li>
 * <li>On a clear acrylic panel, stems, chains or arms reaching to the panel's cut edge, and on a wall, stand-offs
 * from the wall to the panel's back.</li>
 * <li>With no backing, a wire frame round the tubes, clipped to them ({@link WireFrame}), the mount reaching to
 * it.</li>
 * </ul>
 * A sign on a wall with a board or none, or in glass, has none; one against a pane has its wire frame alone, given as
 * in its blocks' middle and drawn over at the glass with the sign ({@link Mount#shift}).
 */
public final class MountParts {
    /** The color of the metal: a dark iron gray, as ARGB. */
    public static final int IRON = 0xFF34343A;
    /** The color of the chains, a little lighter, as ARGB. */
    public static final int CHAIN = 0xFF4E4E57;
    /** The color of an acrylic panel's stand-offs: brushed steel, as ARGB. */
    public static final int STEEL = 0xFF9DA3AD;
    /**
     * How far an acrylic panel on a wall stands off it, in pixels, on its stand-offs: so far that a bold tube on the
     * panel stands out no further than a sign's cells' depth ({@link SignCells#DEPTH}).
     */
    public static final float STANDOFF = 0.5F;
    /** How long a hanging sign's chains are, in pixels, down from the blocks over it, where nothing nearer holds. */
    static final float CHAIN_LENGTH = 3;
    /** Where a free sign's two faces meet, in pixels out from where a wall would be: the blocks' middle. */
    static final float MIDDLE = 8;
    // How far a part sunk into a board stands out each side of the middle, in pixels: within the board's half pixel.
    private static final float SUNK = 0.25F;
    // How far a bar standing out of a board does, past its face, never level with it.
    private static final float PROUD = 0.75F;
    private static final float PIXELS = Limits.PIXELS;
    // How far short of an acrylic panel the metal holding it stops, in pixels, so no face of the two lies in one plane.
    private static final float SHY = 0.05F;
    // How far a stand-off's cap stands proud of an acrylic panel's face, in pixels.
    private static final float CAP = 0.35F;
    // How far metal reaching an acrylic panel's cut overlaps it past where it meets it, in pixels, as a clamp does.
    private static final float CLAMPED = 0.3F;

    /** A box of metal from one corner to the other, in its color as ARGB. */
    public record Box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
    }

    private MountParts() {
    }

    /** The metal a sign of a design is held by as its mount has it. */
    public static List<Box> of(Mount mount, Design design) {
        if (mount == Mount.GLASS) {
            return List.of();
        }
        int width = design.width();
        int height = design.height();
        return switch (design.backing()) {
            case BOARD -> mount == Mount.WALL ? List.of() : boarded(mount, width, height, bothFaces(design));
            case ACRYLIC -> acrylic(mount, design);
            case NONE -> mount == Mount.WALL ? List.of() : framed(mount, design);
        };
    }

    // The pixels a board's tubes cover on either face: its own, and the back's, turned half round about the sign's
    // upright middle.
    private static Footprint bothFaces(Design design) {
        Footprint front = Footprint.of(design);
        return front.with(front.mirrored());
    }

    // On a board: each part where it holds today, standing out of the board where no tube is in its way, else sunk.
    private static List<Box> boarded(Mount mount, int width, int height, Footprint tubes) {
        float right = width * PIXELS;
        float top = height * PIXELS;
        float middle = (SignCells.clicked(width, height).col() + 0.5F) * PIXELS;
        List<Box> parts = new ArrayList<>();
        switch (mount) {
            case BRACKET_LEFT, BRACKET_RIGHT -> boardBracket(parts, mount == Mount.BRACKET_LEFT ? 0 : right,
                mount == Mount.BRACKET_LEFT ? 1 : -1, top, tubes);
            case HANGING -> {
                parts.add(fitted(tubes, 2, top - CHAIN_LENGTH - 1, 3, top, PROUD, CHAIN));
                parts.add(fitted(tubes, right - 3, top - CHAIN_LENGTH - 1, right - 2, top, PROUD, CHAIN));
            }
            case POST -> parts.add(fitted(tubes, middle - 2, 0, middle + 2, 3, 2, IRON));
            case BASE -> {
                parts.add(fitted(tubes, middle - 6, 0, middle + 6, 2, 3, IRON));
                parts.add(fitted(tubes, middle - 1, 2, middle + 1, 4, 1, IRON));
            }
            default -> { }
        }
        return List.copyOf(parts);
    }

    // A board's bracket: a plate on its wall and an arm along the board, near its top and its bottom.
    private static void boardBracket(List<Box> parts, float wall, int out, float top, Footprint tubes) {
        for (float y : new float[] {top - 3, 1}) {
            parts.add(fitted(tubes, wall, y, wall + out * 0.5F, y + 2, 2, IRON));
            parts.add(fitted(tubes, wall, y + 0.5F, wall + out * 4, y + 1.5F, PROUD, IRON));
        }
    }

    // A part from x1, y1 to x2, y2 in pixels, standing out so far each side of the middle where no tube's pixel lies
    // under it, else sunk into the board.
    private static Box fitted(Footprint tubes, float x1, float y1, float x2, float y2, float out, int argb) {
        boolean clear = !tubes.anyIn((int) Math.floor(Math.min(x1, x2)), (int) Math.floor(y1),
            (int) Math.ceil(Math.max(x1, x2)), (int) Math.ceil(y2));
        float half = clear ? out : SUNK;
        return box(x1, y1, MIDDLE - half, x2, y2, MIDDLE + half, argb);
    }

    // On a clear acrylic panel: stand-offs on a wall, or the mount reaching to the panel's cut edge.
    private static List<Box> acrylic(Mount mount, Design design) {
        Footprint panel = AcrylicPanel.reached(design);
        if (!panel.any()) {
            return mount == Mount.WALL ? List.of() : boarded(mount, design.width(), design.height(), panel);
        }
        List<Box> parts = new ArrayList<>();
        if (mount == Mount.WALL) {
            standoffs(parts, AcrylicPanel.whole(design), Footprint.of(design));
        } else {
            held(parts, mount, design, panel, panel);
        }
        return List.copyOf(parts);
    }

    // With no backing: the wire frame round the tubes, and the mount reaching to it, or to a tube where a side is
    // missing.
    private static List<Box> framed(Mount mount, Design design) {
        Footprint tubes = Footprint.of(design);
        if (!tubes.any()) {
            return boarded(mount, design.width(), design.height(), tubes);
        }
        WireFrame frame = WireFrame.of(design, tubes);
        List<Box> parts = new ArrayList<>(frame.boxes());
        held(parts, mount, design, tubes, frame.pixels().with(tubes));
        return List.copyOf(parts);
    }

    // Stand-offs from the wall through the panel, at its pixels nearest its four corners that no tube covers, each
    // with a polished cap on the panel's face, as a stand-off's bolt shows through clear acrylic.
    private static void standoffs(List<Box> parts, Footprint panel, Footprint tubes) {
        int[] bounds = panel.bounds();
        List<int[]> kept = new ArrayList<>();
        for (int[] corner : new int[][] {{bounds[0], bounds[1]}, {bounds[2], bounds[1]}, {bounds[0], bounds[3]},
            {bounds[2], bounds[3]}}) {
            int[] nearest = nearest(panel, tubes, corner);
            if (nearest != null && kept.stream().noneMatch(at -> at[0] == nearest[0] && at[1] == nearest[1])) {
                kept.add(nearest);
                float face = STANDOFF + TubeMesh.BOARD;
                parts.add(box(nearest[0], nearest[1], 0, nearest[0] + 1, nearest[1] + 1, face, STEEL));
                parts.add(box(nearest[0] + 0.125F, nearest[1] + 0.125F, face, nearest[0] + 0.875F, nearest[1] + 0.875F,
                    face + CAP, STEEL));
            }
        }
    }

    // The panel's pixel nearest a point, a pixel in from its edge, that no tube covers; none where every one is.
    @Nullable
    private static int[] nearest(Footprint panel, Footprint tubes, int[] point) {
        int[] best = null;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < panel.width() * panel.height(); i++) {
            int x = i % panel.width();
            int y = i / panel.width();
            boolean inside = panel.has(x, y) && panel.has(x - 1, y) && panel.has(x + 1, y)
                && panel.has(x, y - 1) && panel.has(x, y + 1);
            double distance = Math.hypot(x - point[0], y - point[1]);
            if (inside && !tubes.has(x, y) && distance < nearest) {
                nearest = distance;
                best = new int[] {x, y};
            }
        }
        return best;
    }

    /**
     * A free mount reaching from its support to the first pixel it holds by, past none it must keep out of (those it
     * holds by include them): a stem up from a post's socket or a base's plinth, chains down from the blocks over the
     * sign, or a bracket's arms out from its wall.
     */
    private static void held(List<Box> parts, Mount mount, Design design, Footprint keepOut, Footprint holds) {
        Reach reach = new Reach(design, keepOut);
        switch (mount) {
            case POST, BASE -> stood(parts, mount == Mount.POST, design, reach, holds);
            case HANGING -> hung(parts, holds, reach);
            case BRACKET_LEFT, BRACKET_RIGHT -> bracketed(parts, mount == Mount.BRACKET_LEFT, reach, holds);
            default -> { }
        }
    }

    /**
     * How far a mount reaches into the first pixel it holds by, in pixels: a wire frame's to the wire's middle; a
     * tube's through it, into its glass; an acrylic panel's through the pixel its smooth cut runs through, so it
     * meets the panel wherever in that pixel the cut runs, as a clamp holds its edge.
     */
    private record Reach(Design design, Footprint keepOut) {
        // Below, above, the left and the right: the side a mount comes into a pixel from.
        static final int BELOW = 0;
        static final int ABOVE = 1;
        static final int LEFT = 2;
        static final int RIGHT = 3;

        float into(int x, int y, int from) {
            if (!keepOut.has(x, y)) {
                return 0.5F;
            }
            boolean acrylic = design.backing() == Backing.ACRYLIC;
            return acrylic ? Math.min(1, AcrylicPanel.met(design, x, y, from) + CLAMPED) : 1;
        }

        // How far a foot stands short of what it keeps out of, so its top lies in no plane of the panel's cut.
        float shy() {
            return design.backing() == Backing.ACRYLIC ? SHY : 0;
        }
    }

    // A post's socket or a base's plinth under the clicked cell, as high as it stands clear of what it keeps out of,
    // and a stem from it up to the first pixel held.
    private static void stood(List<Box> parts, boolean post, Design design, Reach reach, Footprint holds) {
        Footprint keepOut = reach.keepOut();
        int middle = (int) ((SignCells.clicked(design.width(), design.height()).col() + 0.5F) * PIXELS);
        int column = column(holds, middle);
        int half = post ? 2 : 6;
        int deep = post ? 2 : 3;
        float footTop = Math.max(0, clearUp(keepOut, column - half, column + half + 1, post ? 3 : 2) - reach.shy());
        if (footTop > 0) {
            parts.add(box(column + 0.5F - half, 0, MIDDLE - deep, column + 0.5F + half, footTop, MIDDLE + deep,
                IRON));
        }
        int first = lowest(holds, column);
        if (first > footTop && first < holds.height()) {
            parts.add(box(column, footTop, MIDDLE - 0.5F, column + 1, first + reach.into(column, first, Reach.BELOW),
                MIDDLE + 0.5F, IRON));
        }
    }

    // Chains from the highest pixels held in the left and right thirds up to the blocks over the sign.
    private static void hung(List<Box> parts, Footprint holds, Reach reach) {
        int[] bounds = holds.bounds();
        int third = Math.max(0, (bounds[2] - bounds[0]) / 3);
        int left = highestOf(holds, bounds[0], bounds[0] + third);
        int right = highestOf(holds, bounds[2] - third, bounds[2]);
        for (int column : left == right ? new int[] {left} : new int[] {left, right}) {
            int first = highest(holds, column);
            if (first + 1 < holds.height()) {
                parts.add(box(column, first + 1 - reach.into(column, first, Reach.ABOVE), MIDDLE - 0.5F, column + 1,
                    holds.height(), MIDDLE + 0.5F, CHAIN));
            }
        }
    }

    // Arms from a bracket's wall to the pixels held nearest it in the upper and lower thirds, each on a plate against
    // the wall where it keeps clear of what the arms keep out of.
    private static void bracketed(List<Box> parts, boolean left, Reach reach, Footprint holds) {
        int[] bounds = holds.bounds();
        int third = Math.max(0, (bounds[3] - bounds[1]) / 3);
        int upper = nearestRow(holds, bounds[3] - third, bounds[3], left);
        int lower = nearestRow(holds, bounds[1], bounds[1] + third, left);
        for (int row : upper == lower ? new int[] {upper} : new int[] {upper, lower}) {
            arm(parts, left, row, reach, holds);
        }
    }

    private static void arm(List<Box> parts, boolean left, int row, Reach reach, Footprint holds) {
        int width = holds.width();
        int first = fromWall(holds, row, left);
        float wall = left ? 0 : width;
        if (left ? first > 0 : first < width - 1) {
            float into = reach.into(first, row, left ? Reach.LEFT : Reach.RIGHT);
            parts.add(box(wall, row, MIDDLE - 0.5F, left ? first + into : first + 1 - into, row + 1, MIDDLE + 0.5F,
                IRON));
        }
        int plateX = left ? 0 : width - 1;
        int plateBottom = Math.max(0, row - 1);
        int plateTop = Math.min(holds.height(), row + 2);
        if (!reach.keepOut().anyIn(plateX, plateBottom, plateX + 1, plateTop)) {
            parts.add(box(wall, plateBottom, MIDDLE - 2, wall + (left ? 0.5F : -0.5F), plateTop, MIDDLE + 2, IRON));
        }
    }

    // The column nearest the middle given that holds any pixel, so a stem never rises to nothing; the middle where
    // none does.
    private static int column(Footprint holds, int middle) {
        for (int step = 0; step < 2 * holds.width(); step++) {
            int column = middle + (step % 2 == 0 ? step / 2 : -(step / 2 + 1));
            if (column >= 0 && column < holds.width() && lowest(holds, column) < holds.height()) {
                return column;
            }
        }
        return middle;
    }

    // How high a foot so many pixels tall at most stands over the columns given before it would reach a pixel kept
    // out of.
    private static int clearUp(Footprint keepOut, int x1, int x2, int most) {
        for (int y = 0; y < most; y++) {
            if (keepOut.anyIn(x1, y, x2, y + 1)) {
                return y;
            }
        }
        return most;
    }

    // The lowest pixel held in a column; past the top where none is.
    private static int lowest(Footprint holds, int column) {
        for (int y = 0; y < holds.height(); y++) {
            if (holds.has(column, y)) {
                return y;
            }
        }
        return holds.height();
    }

    // The highest pixel held in a column; -1 where none is.
    private static int highest(Footprint holds, int column) {
        for (int y = holds.height() - 1; y >= 0; y--) {
            if (holds.has(column, y)) {
                return y;
            }
        }
        return -1;
    }

    // Of the columns from one to another, the one whose highest pixel held is highest, the first of those.
    private static int highestOf(Footprint holds, int from, int to) {
        int best = from;
        for (int column = from; column <= to; column++) {
            if (highest(holds, column) > highest(holds, best)) {
                best = column;
            }
        }
        return best;
    }

    // Of the rows from one to another, the one whose first pixel held from the wall is nearest it, the first of those.
    private static int nearestRow(Footprint holds, int from, int to, boolean left) {
        int best = from;
        for (int row = from; row <= to; row++) {
            int distance = left ? fromWall(holds, row, true) : holds.width() - 1 - fromWall(holds, row, false);
            int bestDistance = left ? fromWall(holds, best, true) : holds.width() - 1 - fromWall(holds, best, false);
            if (distance < bestDistance) {
                best = row;
            }
        }
        return best;
    }

    // The first pixel held in a row from the wall at the sign's left or right; the far side where none is.
    private static int fromWall(Footprint holds, int row, boolean left) {
        for (int step = 0; step < holds.width(); step++) {
            int x = left ? step : holds.width() - 1 - step;
            if (holds.has(x, row)) {
                return x;
            }
        }
        return left ? holds.width() : -1;
    }

    // A box between two corners given in pixels, in either order, kept in blocks.
    static Box box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        return new Box(Math.min(x1, x2) / PIXELS, Math.min(y1, y2) / PIXELS, Math.min(z1, z2) / PIXELS,
            Math.max(x1, x2) / PIXELS, Math.max(y1, y2) / PIXELS, Math.max(z1, z2) / PIXELS, argb);
    }
}
