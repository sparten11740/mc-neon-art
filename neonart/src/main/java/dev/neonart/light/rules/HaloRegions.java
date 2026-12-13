package dev.neonart.light.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Which of a sign's lights each part of its glow pictures stands in for ({@link Picture}), for its halo drawn over a
 * light renderer's light: each picture cut into rectangles of its grid's cells, every cell standing in for the light
 * its quad of the glow does ({@link HaloShares}), so the halo fades rectangle by rectangle exactly as it did cell by
 * cell. A cell no glow shows in, clear on the picture, joins a rectangle running through it along its row, or none.
 * Cut once for a sign's mesh and lights; each frame only sets each rectangle's strength.
 */
public final class HaloRegions {
    /**
     * A rectangle of a picture's grid, from a point across and up to another, its cells between them standing in for a
     * light, by its index among the sign's, or {@link HaloShares#NONE}.
     */
    public record Region(int left, int bottom, int right, int top, int light) {
    }

    /**
     * A sign's glow cut for its pictures: each picture's rectangles, in the pictures' order, and for each quad of its
     * glow the picture drawing it, by its place, or -1 for one drawn as a cell.
     */
    public record Cut(List<List<Region>> regions, int[] pictureOf) {
    }

    // A cell no quad of the glow is drawn in: no glow shows there.
    private static final int EMPTY = Integer.MIN_VALUE;

    private HaloRegions() {
    }

    /**
     * A sign's glow's pictures cut into rectangles: the glow's quads, as cells, the light each stands in for, and the
     * pictures, whose quads are those of the picture's group's first tube.
     */
    public static Cut of(Quads glow, int[] lightOf, List<Picture> pictures) {
        Map<Integer, Integer> pictureOf = new HashMap<>();
        for (int p = 0; p < pictures.size(); p++) {
            pictureOf.put(pictures.get(p).tube(), p);
        }
        int[][] cells = new int[pictures.size()][];
        for (int p = 0; p < cells.length; p++) {
            cells[p] = new int[(pictures.get(p).across() - 1) * (pictures.get(p).up() - 1)];
            Arrays.fill(cells[p], EMPTY);
        }
        int[] pictured = new int[glow.count()];
        Arrays.fill(pictured, -1);
        float[] corners = glow.corners();
        for (int quad = 0; quad < glow.count(); quad++) {
            Integer p = pictureOf.get(glow.tubes()[quad]);
            if (p == null) {
                continue;
            }
            pictured[quad] = p;
            Picture picture = pictures.get(p);
            int i = cell(middle(corners, quad, 0), picture.left(), picture.step());
            int j = cell(middle(corners, quad, 1), picture.bottom(), picture.step());
            cells[p][j * (picture.across() - 1) + i] = lightOf[quad];
        }
        List<List<Region>> regions = new ArrayList<>();
        for (int p = 0; p < cells.length; p++) {
            regions.add(rectangles(cells[p], pictures.get(p).across() - 1, pictures.get(p).up() - 1));
        }
        return new Cut(List.copyOf(regions), pictured);
    }

    /**
     * The strength the halo standing in for a light is drawn at, by its index, at the strengths each of a sign's
     * lights' halos stand at: whole for none, and never past whole.
     */
    public static float strength(int light, float[] strengths) {
        return light == HaloShares.NONE ? 1 : Math.min(1, strengths[light]);
    }

    /**
     * The rectangles of a picture so many points across and up drawn at the strengths each of a sign's lights' halos
     * stand at: those at any strength; or the whole picture as one, where its rectangles all stand at one, as a whole
     * color group left out past a light renderer's cap or fading in together does, none where that is none.
     */
    public static List<Region> drawn(List<Region> cut, float[] strengths, int across, int up) {
        if (cut.isEmpty()) {
            return cut;
        }
        int light = cut.getFirst().light();
        float first = strength(light, strengths);
        if (cut.stream().allMatch(region -> strength(region.light(), strengths) == first)) {
            return first > 0 ? List.of(new Region(0, 0, across - 1, up - 1, light)) : List.of();
        }
        return cut.stream().filter(region -> strength(region.light(), strengths) > 0).toList();
    }

    /**
     * The middle of a quad's corners along an axis, in blocks: inside its cell however far its corners are held in
     * from the cell's edges, as an edge cell's are where the grid reaches past the glow's reach
     * ({@link dev.neonart.tube.rules.TubeMesh#REACH}).
     */
    private static float middle(float[] corners, int quad, int axis) {
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int corner = 0; corner < 4; corner++) {
            least = Math.min(least, corners[12 * quad + 3 * corner + axis]);
            most = Math.max(most, corners[12 * quad + 3 * corner + axis]);
        }
        return (least + most) / 2;
    }

    // The cell of a grid from its first point, its points so many pixels apart, a place in blocks lies in.
    private static int cell(float at, float first, float step) {
        return (int) Math.floor((at * Limits.PIXELS - first) / step);
    }

    // A grid's cells, so many across and up, each standing in for a light or empty, as rectangles: each row's runs of
    // cells standing in for one light, then runs alike in the rows over one another joined.
    private static List<Region> rectangles(int[] cells, int across, int up) {
        List<Region> done = new ArrayList<>();
        List<Region> open = List.of();
        for (int j = 0; j < up; j++) {
            List<Region> under = new ArrayList<>(open);
            List<Region> next = new ArrayList<>();
            for (Region run : runs(cells, across, j)) {
                next.add(joined(run, under));
            }
            done.addAll(under);
            open = next;
        }
        done.addAll(open);
        return List.copyOf(done);
    }

    // A row's runs of cells standing in for one light, each from its first cell to its last, an empty cell between
    // two of its own joining it.
    private static List<Region> runs(int[] cells, int across, int j) {
        List<Region> runs = new ArrayList<>();
        int i = 0;
        while (i < across) {
            int light = cells[j * across + i];
            int end = light == EMPTY ? i + 1 : runEnd(cells, across, j, i);
            if (light != EMPTY) {
                runs.add(new Region(i, j, end, j + 1, light));
            }
            i = end;
        }
        return runs;
    }

    // Past the last cell of a run from a cell along its row standing in for the same light, empty cells between.
    private static int runEnd(int[] cells, int across, int j, int i) {
        int light = cells[j * across + i];
        int end = i + 1;
        for (int k = i + 1; k < across && (cells[j * across + k] == light || cells[j * across + k] == EMPTY); k++) {
            end = cells[j * across + k] == light ? k + 1 : end;
        }
        return end;
    }

    // A row's run joined to the rectangle alike ending just under it, taken from those, or the run alone.
    private static Region joined(Region run, List<Region> under) {
        for (Iterator<Region> each = under.iterator(); each.hasNext();) {
            Region region = each.next();
            if (region.left() == run.left() && region.right() == run.right() && region.light() == run.light()) {
                each.remove();
                return new Region(run.left(), region.bottom(), run.right(), run.top(), run.light());
            }
        }
        return run;
    }
}
