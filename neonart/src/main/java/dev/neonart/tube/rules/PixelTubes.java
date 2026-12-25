package dev.neonart.tube.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.TubeMesh.Builder;
import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * A design's tubes drawn in the game's own pixels ({@link TubeMesh#inPixels}): every pixel whose middle lies on a tube
 * a small box standing off the wall, a thin tube one across and any thicker two, the one by the light whitened as the
 * middle of a smooth tube is. Where tubes cross, the later one's pixels cover the earlier's, none bent. Pixels alike
 * side by side are drawn as one quad, but for a tube whose light varies along it, each of whose pixels is lit alone.
 * An odd number of pixels across, a tube runs through their middles, half a pixel up and right of its own path
 * ({@link #paths}), and within the grid.
 */
final class PixelTubes {
    // How many pixels past the grid a tube may reach: half its width, from along the grid's edge.
    private static final int MARGIN = 1;
    // How far toward white the pixels of a thin tube are, and of a thicker one those by the light and those away.
    private static final float THIN_WHITE = 0.3F;
    private static final float LIT_WHITE = 0.58F;
    private static final float RIM_WHITE = 0.06F;
    // How far toward white an unlit tube's pixels by the light are.
    private static final float UNLIT_WHITE = 0.16F;
    // What an unlit tube's glass lies over where no board backs it: a wall half lit, once dimmed as unlit tubes are.
    private static final int BARE = 0xFFFFFFFF;
    // The way to the light in the sign's plane, up and to the left, a hair off the smooth tubes' own: that leans just 4
    // to 7, and by it a stroke leaning so would have neither side by the light, its pixels light and dark at random.
    private static final float LIGHT_X = -0.49F;
    private static final float LIGHT_Y = 0.872F;
    // How far off its axis a pixel's front stands, as a share of half its tube's width: as a smooth tube's flat glass
    // does, so the far half's back keeps clear of an acrylic panel's face behind it.
    private static final float FLAT = 0.866F;
    // How bright a pixel's sides are, facing down, right, up and left, near enough as the game shades a block's.
    private static final float[] SIDE_SHADES = {0.72F, 0.86F, 1F, 0.86F};
    private static final int[] SIDE_X = {0, 1, 0, -1};
    private static final int[] SIDE_Y = {-1, 0, 1, 0};

    private final Design design;
    private final int across;
    private final int up;
    // Each pixel's tube, none for a clear one; how far along that tube it lies; whether it is one by the light;
    // and how far off the wall its front stands, in pixels, no lower than an earlier tube's it covers.
    private final int[] tubes;
    private final float[] along;
    private final boolean[] bright;
    private final float[] front;

    private PixelTubes(Design design) {
        this.design = design;
        this.across = design.pixelsAcross() + 2 * MARGIN;
        this.up = design.pixelsUp() + 2 * MARGIN;
        this.tubes = new int[across * up];
        this.along = new float[across * up];
        this.bright = new boolean[across * up];
        this.front = new float[across * up];
        Arrays.fill(tubes, TubeMesh.NO_TUBE);
    }

    /**
     * The paths a design's tubes are drawn along in pixels, x and y in turn, from their own: a thin one's through the
     * middles of the pixels it covers, the grid's last ones where it runs along the grid's edge. Their glow lies round
     * the same.
     */
    static float[][] paths(Design design, float[][] own) {
        float[][] paths = new float[own.length][];
        for (int tube = 0; tube < own.length; tube++) {
            paths[tube] = own[tube].clone();
            for (int i = 0; width(design.tubes().get(tube)) % 2 == 1 && i < paths[tube].length; i++) {
                int size = i % 2 == 0 ? design.pixelsAcross() : design.pixelsUp();
                paths[tube][i] = Math.min(size, paths[tube][i] + 1) - 0.5F;
            }
        }
        return paths;
    }

    /** Draws a design's tubes along their paths in pixels, as {@link #paths} gives them. */
    static void draw(Design design, float[][] paths, Builder solid) {
        PixelTubes pixels = new PixelTubes(design);
        for (int tube = 0; tube < paths.length; tube++) {
            pixels.lay(tube, paths[tube]);
        }
        pixels.fronts(solid);
        for (int side = 0; side < SIDE_SHADES.length; side++) {
            pixels.sides(solid, side);
        }
    }

    /** How many pixels a tube is drawn across. */
    static int width(Tube tube) {
        return Math.round(tube.thickness().pixels());
    }

    // Lays a tube's pixels over those laid before: each whose middle lies nearer its path than half its width, as far
    // along it as the nearest part.
    private void lay(int place, float[] path) {
        Tube tube = design.tubes().get(place);
        int width = width(tube);
        float[] nearest = new float[across * up];
        Arrays.fill(nearest, width / 2F);
        float[] reached = TubePath.along(path, tube.closed());
        for (int from = 0; from + 1 < reached.length; from++) {
            int to = (from + 1) % (path.length / 2);
            float[] line = {path[2 * from] + MARGIN, path[2 * from + 1] + MARGIN, path[2 * to] + MARGIN,
                path[2 * to + 1] + MARGIN};
            int left = first(line[0], line[2], width);
            int wide = last(line[0], line[2], width, across) - left;
            int low = first(line[1], line[3], width);
            int high = last(line[1], line[3], width, up) - low;
            float length = Math.max(1e-6F, reached[reached.length - 1]);
            float[] shares = {reached[from] / length, reached[from + 1] / length};
            IntStream.range(0, wide * high).map(i -> (low + i / wide) * across + left + i % wide)
                .forEach(at -> near(place, at, line, shares, nearest));
        }
    }

    // Lays a pixel for a line of a tube, from one share along it to another, where its middle lies nearer the line than
    // the nearest before.
    private void near(int place, int at, float[] line, float[] shares, float[] nearest) {
        float x = at % across + 0.5F;
        float y = at / across + 0.5F;
        float on = Footprint.along(x, y, line);
        float offX = x - line[0] - on * (line[2] - line[0]);
        float offY = y - line[1] - on * (line[3] - line[1]);
        float off = (float) Math.hypot(offX, offY);
        if (off < nearest[at]) {
            nearest[at] = off;
            tubes[at] = place;
            along[at] = shares[0] + on * (shares[1] - shares[0]);
            int width = width(design.tubes().get(place));
            bright[at] = width > 1 && offX * LIGHT_X + offY * LIGHT_Y > 0;
            front[at] = Math.max(front[at], TubeMesh.AXIS + FLAT * width / 2);
        }
    }

    // The first and past the last pixels a line between two places may reach, held to the pixels there are.
    private static int first(float from, float to, int width) {
        return Math.max(0, (int) Math.floor(Math.min(from, to) - width / 2F));
    }

    private static int last(float from, float to, int width, int most) {
        return Math.min(most, (int) Math.ceil(Math.max(from, to) + width / 2F));
    }

    // Whether two pixels are drawn as one: of one tube, lit alike all along it, in one color, standing as far off the
    // wall; none off the grid.
    private boolean alike(int at, int i, int j) {
        int other = j * across + i;
        return i >= 0 && j >= 0 && i < across && j < up && tubes[other] == tubes[at] && bright[other] == bright[at]
            && front[other] == front[at] && !Effects.alongTube(design.tubes().get(tubes[at]).effect());
    }

    // The pixels' fronts, those alike drawn as rectangles, each as wide and then as high as it grows.
    private void fronts(Builder to) {
        boolean[] drawn = new boolean[tubes.length];
        for (int at = 0; at < tubes.length; at++) {
            if (tubes[at] == TubeMesh.NO_TUBE || drawn[at]) {
                continue;
            }
            int i = at % across;
            int j = at / across;
            int wide = 1;
            while (alike(at, i + wide, j) && !drawn[at + wide]) {
                wide++;
            }
            int high = 1;
            while (rowAlike(at, wide, high, drawn)) {
                high++;
            }
            for (int row = 0; row < high; row++) {
                Arrays.fill(drawn, at + row * across, at + row * across + wide, true);
            }
            float off = front[at];
            quad(to, at, 1, new float[][] {{i, j, off}, {i + wide, j, off}, {i + wide, j + high, off},
                {i, j + high, off}});
        }
    }

    // Whether a row of pixels so far above one, as many as it is grown wide, may be drawn with it.
    private boolean rowAlike(int at, int wide, int above, boolean[] drawn) {
        for (int i = 0; i < wide; i++) {
            if (!alike(at, at % across + i, at / across + above) || drawn[at + above * across + i]) {
                return false;
            }
        }
        return true;
    }

    // The pixels' sides facing one way, from their axis, or the front of a lower pixel beside, to their own front; a
    // row of pixels alike whose sides start alike drawn as one.
    private void sides(Builder to, int side) {
        boolean level = SIDE_Y[side] != 0;
        for (int at = 0; at < tubes.length; at++) {
            float back = back(at, side);
            if (Float.isNaN(back) || goesOn(at, -1, side, back)) {
                continue;
            }
            int run = 1;
            while (goesOn(at, run, side, back)) {
                run++;
            }
            float left = at % across + Math.max(0, SIDE_X[side]);
            float low = at / across + Math.max(0, SIDE_Y[side]);
            float[] first = {left, low};
            float[] last = {left + (level ? run : 0), low + (level ? 0 : run)};
            // Down and right run on counterclockwise round the pixel, up and left back.
            float[] start = side < 2 ? first : last;
            float[] until = side < 2 ? last : first;
            quad(to, at, SIDE_SHADES[side], new float[][] {{start[0], start[1], back}, {until[0], until[1], back},
                {until[0], until[1], front[at]}, {start[0], start[1], front[at]}});
        }
    }

    // Whether a pixel's side goes on in that of the pixel so many along it, both drawn as one.
    private boolean goesOn(int at, int on, int side, float back) {
        int i = at % across + (SIDE_Y[side] != 0 ? on : 0);
        int j = at / across + (SIDE_Y[side] != 0 ? 0 : on);
        return alike(at, i, j) && back(j * across + i, side) == back;
    }

    // How far off the wall a pixel's side starts to show, in pixels: at its axis, or at the front of the pixel beside;
    // not a number for a clear pixel, or where the one beside hides it.
    private float back(int at, int side) {
        if (tubes[at] == TubeMesh.NO_TUBE) {
            return Float.NaN;
        }
        int i = at % across + SIDE_X[side];
        int j = at / across + SIDE_Y[side];
        boolean none = i < 0 || j < 0 || i >= across || j >= up || tubes[j * across + i] == TubeMesh.NO_TUBE;
        float back = none ? TubeMesh.AXIS : front[j * across + i];
        return back < front[at] ? back : Float.NaN;
    }

    private void quad(Builder to, int at, float shade, float[][] points) {
        Tube tube = design.tubes().get(tubes[at]);
        int rgb = 0xFF000000 | tube.color();
        int lit = TubeLook.mixed(rgb, 0xFFFFFFFF, width(tube) == 1 ? THIN_WHITE : bright[at] ? LIT_WHITE : RIM_WHITE);
        int glass = TubeLook.over(TubeLook.glass(rgb, 0, 0, 1),
            design.backing() == Backing.BOARD ? TubeLook.BOARD_COLOR : BARE);
        int unlit = TubeLook.mixed(glass, 0xFFFFFFFF, bright[at] ? UNLIT_WHITE : 0);
        float[] corners = new float[12];
        for (int corner = 0; corner < 4; corner++) {
            float[] point = points[corner];
            System.arraycopy(TubeMesh.block(point[0] - MARGIN, point[1] - MARGIN, point[2]), 0, corners, 3 * corner, 3);
        }
        to.tube(tubes[at]);
        to.at(along[at]);
        to.quad(corners, evenly(TubeLook.shaded(lit, shade)), evenly(TubeLook.shaded(unlit, shade)));
    }

    // One color at each of a quad's corners.
    private static int[] evenly(int argb) {
        return new int[] {argb, argb, argb, argb};
    }
}
