package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A design drawn in the game's own pixels: its tubes, glow and acrylic on whole pixels, each covered once. */
class PixelTubesTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D95FF;

    private static Tube bar(int color, Thickness thickness, Point from, Point to) {
        return Tube.open(color, List.of(from, to)).withThickness(thickness);
    }

    // The tube whose front covers each pixel, by its x and then its y, each front quad's corners on whole pixels and
    // no pixel covered twice.
    private static Map<String, Integer> fronts(TubeMesh mesh) {
        Quads solid = mesh.layer(Layer.SOLID);
        Map<String, Integer> covered = new TreeMap<>();
        for (int quad = 0; quad < solid.count(); quad++) {
            int[] box = box(solid, quad);
            if (box == null) {
                continue;
            }
            int wide = box[2] - box[0];
            for (int i = 0; i < wide * (box[3] - box[1]); i++) {
                String at = (box[0] + i % wide) + "," + (box[1] + i / wide);
                assertEquals(null, covered.put(at, solid.tubes()[quad]), "covered once: " + at);
            }
        }
        return covered;
    }

    // A front quad's box in pixels, counterclockwise from its lower left as seen from the front; none for a side.
    private static int[] box(Quads quads, int quad) {
        float[] at = new float[12];
        for (int i = 0; i < 12; i++) {
            at[i] = quads.corners()[12 * quad + i] * Limits.PIXELS;
        }
        if (at[2] != at[5] || at[2] != at[8]) {
            return null;
        }
        for (int i : new int[] {0, 1, 6, 7}) {
            assertEquals(Math.round(at[i]), at[i], 1e-4F, "on a whole pixel");
        }
        assertTrue(at[0] < at[6] && at[1] < at[7] && at[3] == at[6] && at[4] == at[1], "faces out");
        return new int[] {Math.round(at[0]), Math.round(at[1]), Math.round(at[6]), Math.round(at[7])};
    }

    // A quad's color, the same at each of its corners.
    private static int color(Quads quads, int quad) {
        int[] corners = Arrays.copyOfRange(quads.colors(), 4 * quad, 4 * quad + 4);
        assertEquals(1, Arrays.stream(corners).distinct().count(), "one color all over");
        return corners[0];
    }

    // The front covering a pixel, by its place among the quads; -1 for none.
    private static int frontAt(Quads solid, int x, int y) {
        for (int quad = 0; quad < solid.count(); quad++) {
            int[] box = box(solid, quad);
            if (box != null && box[0] <= x && x < box[2] && box[1] <= y && y < box[3]) {
                return quad;
            }
        }
        return -1;
    }

    private static int colorAt(Quads solid, int x, int y) {
        return color(solid, frontAt(solid, x, y));
    }

    /** A thin tube is a pixel across, any thicker two, its upper row by the light whiter; each front one color. */
    @Test
    void aTubeIsOneOrTwoPixelsAcross() {
        for (Thickness thickness : Thickness.values()) {
            TubeMesh mesh = TubeMesh.inPixels(Design.blank(2, 1).withTube(
                bar(PINK, thickness, Point.sharp(4, 8), Point.sharp(20, 8))));
            Map<String, Integer> fronts = fronts(mesh);
            assertTrue(fronts.containsKey("10,8"), thickness + " above its line");
            assertEquals(thickness != Thickness.THIN, fronts.containsKey("10,7"), thickness + " below it");
            assertTrue(!fronts.containsKey("10,9") && !fronts.containsKey("10,6"), thickness + " no wider");
            assertEquals(0, mesh.layer(Layer.GLASS).count(), "no glass");
            if (thickness != Thickness.THIN) {
                Quads solid = mesh.layer(Layer.SOLID);
                assertTrue(green(colorAt(solid, 10, 8)) > green(colorAt(solid, 10, 7)) + 60,
                    thickness + " whiter by the light");
            }
        }
    }

    /** A thin tube nearly level is unbroken: a pixel in every column, each touching the last. */
    @Test
    void aThinTubeNearlyLevelIsUnbroken() {
        for (int to = 12; to <= 30; to++) {
            Map<String, Integer> fronts = fronts(TubeMesh.inPixels(Design.blank(2, 1).withTube(
                bar(PINK, Thickness.THIN, Point.sharp(2, 8), Point.sharp(to, 9)))));
            for (int x = 2; x <= to; x++) {
                assertTrue(fronts.containsKey(x + ",8") || fronts.containsKey(x + ",9"), "to " + to + " at " + x);
            }
        }
    }

    /** A thin tube along the grid's edge covers the grid's last pixels, none past them. */
    @Test
    void aThinTubeOnTheEdgeStaysOnTheGrid() {
        Map<String, Integer> fronts = fronts(TubeMesh.inPixels(Design.blank(1, 1).withTube(
            bar(PINK, Thickness.THIN, Point.sharp(16, 2), Point.sharp(16, 16)))));
        assertTrue(fronts.containsKey("15,8") && fronts.containsKey("15,15"));
        assertTrue(fronts.keySet().stream().noneMatch(at -> at.startsWith("16,") || at.endsWith(",16")));
    }

    /** Where two tubes cross, the later one's pixels show, and the earlier one's go on past them. */
    @Test
    void theLaterTubeCoversTheEarlier() {
        Tube level = bar(PINK, Thickness.REGULAR, Point.sharp(2, 8), Point.sharp(14, 8));
        Tube upright = bar(BLUE, Thickness.REGULAR, Point.sharp(8, 2), Point.sharp(8, 14));
        for (boolean uprightLast : new boolean[] {true, false}) {
            Map<String, Integer> fronts = fronts(TubeMesh.inPixels(Design.blank(1, 1)
                .withTubes(uprightLast ? List.of(level, upright) : List.of(upright, level))));
            assertEquals(1, fronts.get("8,8"));
            assertEquals(uprightLast ? 0 : 1, fronts.get("10,8"));
            assertEquals(uprightLast ? 1 : 0, fronts.get("8,10"));
        }
    }

    /**
     * Every front is closed round by sides, each facing out: from the tubes' axis, or from the front of a lower pixel
     * beside, up to its own, none drawn between two pixels alike high.
     */
    @Test
    void sidesCloseTheTubesRound() {
        Design steps = Design.blank(1, 1).withTubes(List.of(
            bar(PINK, Thickness.THIN, Point.sharp(2, 8), Point.sharp(14, 8)),
            bar(BLUE, Thickness.BOLD, Point.sharp(8, 2), Point.sharp(8, 14))));
        for (Design design : Stream.concat(Stream.of(steps), Templates.ALL.stream()).toList()) {
            Quads solid = TubeMesh.inPixels(design).layer(Layer.SOLID);
            Map<String, Float> heights = heights(solid);
            double open = 0;
            for (Map.Entry<String, Float> pixel : heights.entrySet()) {
                String[] at = pixel.getKey().split(",");
                for (int[] way : new int[][] {{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
                    open += Math.max(0, pixel.getValue() - heightAt(heights, Integer.parseInt(at[0]) + way[0],
                        Integer.parseInt(at[1]) + way[1]));
                }
            }
            assertEquals(open, sides(solid, heights), 0.05);
        }
    }

    // How far off the wall the front covering each pixel stands, in pixels, by its x and then its y.
    private static Map<String, Float> heights(Quads solid) {
        Map<String, Float> heights = new TreeMap<>();
        for (int quad = 0; quad < solid.count(); quad++) {
            int[] box = box(solid, quad);
            for (int i = 0; box != null && i < (box[2] - box[0]) * (box[3] - box[1]); i++) {
                int wide = box[2] - box[0];
                heights.put((box[0] + i % wide) + "," + (box[1] + i / wide),
                    solid.corners()[12 * quad + 2] * Limits.PIXELS);
            }
        }
        return heights;
    }

    // As far as heights has a pixel; the tubes' axis for a clear one.
    private static float heightAt(Map<String, Float> heights, int x, int y) {
        return heights.getOrDefault(x + "," + y, TubeMesh.AXIS);
    }

    // How much the sides drawn cover together, in square pixels, each a side of a pixel higher than the one beyond it.
    private static double sides(Quads solid, Map<String, Float> heights) {
        double drawn = 0;
        for (int quad = 0; quad < solid.count(); quad++) {
            if (box(solid, quad) == null) {
                float[] at = Arrays.copyOfRange(solid.corners(), 12 * quad, 12 * quad + 9);
                float dx = at[3] - at[0];
                float dy = at[4] - at[1];
                float length = Math.abs(dx) + Math.abs(dy);
                float deep = at[8] - at[5];
                drawn += Limits.PIXELS * length * Limits.PIXELS * Math.abs(deep);
                // Wound counterclockwise as seen from outside: out is along its first edge crossed with its second.
                float outX = dy / length * Math.signum(deep) / 2;
                float outY = -dx / length * Math.signum(deep) / 2;
                // The middle of its first pixel's edge.
                float x = at[0] * Limits.PIXELS + dx / length / 2;
                float y = at[1] * Limits.PIXELS + dy / length / 2;
                assertTrue(heightAt(heights, (int) Math.floor(x - outX), (int) Math.floor(y - outY))
                    > heightAt(heights, (int) Math.floor(x + outX), (int) Math.floor(y + outY)), "faces out");
            }
        }
        return drawn;
    }

    /** The light falls from up and to the left: on an upright tube's left, and on what faces up more than down. */
    @Test
    void theLightFallsFromUpAndLeft() {
        Quads upright = TubeMesh.inPixels(Design.blank(1, 1).withTube(
            bar(PINK, Thickness.REGULAR, Point.sharp(8, 2), Point.sharp(8, 14)))).layer(Layer.SOLID);
        assertTrue(green(colorAt(upright, 7, 8)) > green(colorAt(upright, 8, 8)) + 60, "left");
        Quads thin = TubeMesh.inPixels(Design.blank(1, 1).withTube(
            bar(PINK, Thickness.THIN, Point.sharp(2, 8), Point.sharp(14, 8)))).layer(Layer.SOLID);
        int[] level = IntStream.range(0, thin.count()).filter(quad -> box(thin, quad) == null
            && thin.corners()[12 * quad + 1] == thin.corners()[12 * quad + 4])
            .boxed().sorted((a, b) -> Float.compare(thin.corners()[12 * a + 1], thin.corners()[12 * b + 1]))
            .mapToInt(quad -> green(color(thin, quad))).toArray();
        assertEquals(2, level.length);
        assertTrue(level[1] > level[0] + 10, "up");
    }

    /** A stroke leaning just as the smooth tubes' light does has one light side and one dark, no pixel at random. */
    @Test
    void aStrokeLeaningAsTheLightIsShadedEvenly() {
        Quads solid = TubeMesh.inPixels(Design.blank(1, 1).withTube(
            bar(PINK, Thickness.BOLD, Point.sharp(12, 1), Point.sharp(4, 15)))).layer(Layer.SOLID);
        for (int at = 3 * 16; at < 13 * 16; at++) {
            int x = at % 16;
            int y = at / 16;
            // How far right of the stroke the pixel's middle lies.
            float right = x + 0.5F - (12 - (y + 0.5F - 1) * 4 / 7);
            if (frontAt(solid, x, y) >= 0 && Math.abs(right) > 0.01F) {
                assertEquals(right > 0, green(colorAt(solid, x, y)) > 130, "at " + x + "," + y);
            }
        }
    }

    /** Unlit, a tube is dull glass, drawn far darker than lit, and lighter where no dark board lies behind it. */
    @Test
    void anUnlitTubeIsDullGlass() {
        Design bare = Design.blank(1, 1).withTube(bar(PINK, Thickness.REGULAR, Point.sharp(2, 8), Point.sharp(14, 8)));
        Quads solid = TubeMesh.inPixels(bare).layer(Layer.SOLID);
        Quads onBoard = TubeMesh.inPixels(bare.withBacking(Backing.BOARD)).layer(Layer.SOLID);
        for (int corner = 0; corner < solid.colors().length; corner++) {
            assertTrue(green(TubeLook.dimmed(solid.unlit()[corner], 0)) < green(solid.colors()[corner]));
            assertTrue(green(solid.unlit()[corner]) > green(onBoard.unlit()[corner]) + 40);
            assertEquals(solid.colors()[corner], onBoard.colors()[corner], "lit alike");
        }
    }

    /** A thin tube drawn as one pixel, its ends both held to the grid's last, still has a place along itself. */
    @Test
    void aTubeOfOnePixelLiesSomewhereAlongItself() {
        Quads solid = TubeMesh.inPixels(Design.blank(1, 1).withTube(bar(PINK, Thickness.THIN, Point.sharp(15, 8),
            Point.sharp(16, 8)).withEffect(Effect.CHASE))).layer(Layer.SOLID);
        assertTrue(solid.count() > 0);
        for (float along : solid.along()) {
            assertTrue(along >= 0 && along <= 1, "" + along);
        }
    }

    private static int green(int argb) {
        return argb >> 8 & 0xFF;
    }

    /**
     * Each pixel of a tube whose light varies along it is lit alone, all of it as far along, from its start to its end;
     * one flickering, alike all along it, is drawn as a steady one is.
     */
    @Test
    void aChaseRunsPixelByPixel() {
        Tube chase = bar(PINK, Thickness.REGULAR, Point.sharp(4, 8), Point.sharp(20, 8)).withEffect(Effect.CHASE);
        TubeMesh mesh = TubeMesh.inPixels(Design.blank(2, 1).withTube(chase));
        Quads solid = mesh.layer(Layer.SOLID);
        int fronts = 0;
        for (int quad = 0; quad < solid.count(); quad++) {
            float along = solid.along()[4 * quad];
            for (int corner = 1; corner < 4; corner++) {
                assertEquals(along, solid.along()[4 * quad + corner]);
            }
            int[] box = box(solid, quad);
            if (box != null) {
                fronts++;
                assertEquals(Math.max(0, Math.min(1, (box[0] + 0.5F - 4) / 16)), along, 1e-4F, "at " + box[0]);
            }
        }
        assertEquals(fronts(mesh).size(), fronts);
        assertEquals(TubeMesh.inPixels(Design.blank(2, 1).withTube(chase.withEffect(Effect.STEADY))).quads(),
            TubeMesh.inPixels(Design.blank(2, 1).withTube(chase.withEffect(Effect.FLICKER))).quads());
    }

    /** The glow's points lie in the middle of pixels, each drawn as one, as bright as the smooth glow there. */
    @Test
    void theGlowIsSquarePixels() {
        Design design = Design.blank(2, 1).withTube(bar(PINK, Thickness.REGULAR, Point.sharp(4, 8),
            Point.sharp(20, 8)));
        TubeMesh mesh = TubeMesh.inPixels(design);
        Picture glow = mesh.picturedGlow().pictures().get(0);
        assertTrue(glow.pixels());
        assertEquals(1, glow.step());
        assertEquals(0.5F, glow.left() - (float) Math.floor(glow.left()));
        assertEquals(0.5F, glow.bottom() - (float) Math.floor(glow.bottom()));
        Quads cells = mesh.layer(Layer.GLOW);
        int lit = 0;
        for (int at = 0; at < glow.alpha().length; at++) {
            if (glow.alpha()[at] != 0) {
                assertEquals(glow.alpha()[at] & 0xFF, color(cells, lit) >>> 24, "as its texel");
                assertEquals(glow.left() - 0.5F + at % glow.across(), cells.corners()[12 * lit] * Limits.PIXELS, 1e-3F);
                assertEquals(glow.bottom() - 0.5F + at / glow.across(), cells.corners()[12 * lit + 1] * Limits.PIXELS,
                    1e-3F);
                lit++;
            }
        }
        assertEquals(lit, cells.count(), "a cell for each pixel glowing");
        int i = Math.round(12.5F - glow.left());
        Picture smooth = TubeMesh.of(design).picturedGlow().pictures().get(0);
        int j = Math.round(5.5F - glow.bottom());
        int x = Math.round(12 - smooth.left());
        int y = Math.round(5 - smooth.bottom());
        float round = (smooth.alphaAt(x, y) + smooth.alphaAt(x + 1, y) + smooth.alphaAt(x, y + 1)
            + smooth.alphaAt(x + 1, y + 1)) / 4F;
        assertEquals(round, glow.alphaAt(i, j), 4, "as the smooth glow round it");
    }

    /** A thin tube's glow lies evenly either side of the pixels it covers. */
    @Test
    void aThinTubesGlowLiesRoundItsPixels() {
        Picture glow = TubeMesh.inPixels(Design.blank(2, 1).withTube(bar(PINK, Thickness.THIN, Point.sharp(16, 2),
            Point.sharp(16, 14)))).picturedGlow().pictures().get(0);
        int column = Math.round(16.5F - glow.left());
        int row = Math.round(8.5F - glow.bottom());
        assertEquals(glow.alphaAt(column - 1, row), glow.alphaAt(column + 1, row));
        assertTrue(glow.alphaAt(column, row) > glow.alphaAt(column + 1, row));
    }

    /** Only a sign crowded with tubes each glowing alone glows in wider squares, as keeps it near its budget. */
    @Test
    void onlyACrowdedSignGlowsInWiderSquares() {
        for (Design design : Templates.ALL) {
            assertTrue(TubeMesh.inPixels(design).picturedGlow().pictures().stream().allMatch(each -> each.step() == 1));
        }
        Design crowded = Design.blank(6, 4).withTubes(IntStream.range(0, Limits.MAX_TUBES)
            .mapToObj(i -> bar(PINK, Thickness.REGULAR, Point.sharp(i, 0), Point.sharp(95 - i, 64))
                .withEffect(Effect.CHASE)).toList());
        TubeMesh mesh = TubeMesh.inPixels(crowded);
        assertEquals(4, mesh.picturedGlow().pictures().get(0).step());
        assertTrue(mesh.layer(Layer.GLOW).count() < 2 * TubeMesh.budget(crowded), "" + mesh.layer(Layer.GLOW).count());
    }

    /** A thin tube over a thicker one stands no lower than it where they cross; no tube reaches an acrylic's face. */
    @Test
    void aLaterTubeIsNotSunkIntoAnEarlier() {
        Quads solid = TubeMesh.inPixels(Design.blank(1, 1).withTubes(List.of(
            bar(BLUE, Thickness.BOLD, Point.sharp(8, 2), Point.sharp(8, 14)),
            bar(PINK, Thickness.THIN, Point.sharp(2, 8), Point.sharp(14, 8))))).layer(Layer.SOLID);
        assertEquals(heightAt(solid, 8, 5), heightAt(solid, 8, 8));
        assertTrue(heightAt(solid, 4, 8) < heightAt(solid, 8, 8));
        assertTrue(2 * TubeMesh.AXIS - heightAt(solid, 8, 5) > TubeMesh.BOARD + 0.1F, "mirrored");
    }

    // How far off the wall the front covering a pixel stands, in pixels.
    private static float heightAt(Quads solid, int x, int y) {
        return solid.corners()[12 * frontAt(solid, x, y) + 2] * Limits.PIXELS;
    }

    /** An acrylic panel's pixels are its picture's, its walls round them on whole pixels, the panel to their left. */
    @Test
    void theAcrylicIsCutAlongPixels() {
        TubeMesh mesh = TubeMesh.inPixels(Design.blank(2, 1).withBacking(Backing.ACRYLIC).withTube(
            bar(PINK, Thickness.REGULAR, Point.sharp(8, 8), Point.sharp(20, 8))));
        Picture panel = mesh.panel();
        Quads walls = mesh.panelEdge();
        int edges = 0;
        for (int j = 0; j < panel.up(); j++) {
            for (int i = 0; i < panel.across(); i++) {
                edges += in(panel, i, j) != in(panel, i + 1, j) ? 1 : 0;
                edges += in(panel, i, j) != in(panel, i, j + 1) ? 1 : 0;
            }
        }
        float drawn = 0;
        int dimmest = IntStream.range(0, walls.count()).map(wall -> walls.colors()[4 * wall + 2] >>> 24).min()
            .orElseThrow();
        int brightest = 0;
        for (int wall = 0; wall < walls.count(); wall++) {
            float x1 = walls.corners()[12 * wall] * Limits.PIXELS;
            float y1 = walls.corners()[12 * wall + 1] * Limits.PIXELS;
            float x2 = walls.corners()[12 * wall + 3] * Limits.PIXELS;
            float y2 = walls.corners()[12 * wall + 4] * Limits.PIXELS;
            float length = Math.abs(x2 - x1) + Math.abs(y2 - y1);
            drawn += length;
            float leftX = (x1 + x2) / 2 - (y2 - y1) / length / 2;
            float leftY = (y1 + y2) / 2 + (x2 - x1) / length / 2;
            assertTrue(in(panel, (int) Math.floor(leftX), (int) Math.floor(leftY)), "the panel to its left");
            int face = walls.colors()[4 * wall + 2] >>> 24;
            brightest = Math.max(brightest, face);
            assertTrue(y1 != y2 || x2 < x1 || face == dimmest, "none facing down catches the light");
        }
        assertTrue(brightest > dimmest + 40, "one facing up does");
        assertEquals(edges, drawn, 1e-3F);
        assertTrue(edges > 0);
        Picture thin = TubeMesh.inPixels(Design.blank(2, 1).withBacking(Backing.ACRYLIC).withTube(
            bar(PINK, Thickness.THIN, Point.sharp(16, 4), Point.sharp(16, 12)))).panel();
        for (int off = 1; off < 8; off++) {
            assertEquals(thin.alphaAt(16 - off, 8), thin.alphaAt(16 + off, 8), "even round a thin tube");
        }
    }

    private static boolean in(Picture panel, int i, int j) {
        return i >= 0 && j >= 0 && i < panel.across() && j < panel.up() && panel.alphaAt(i, j) != 0;
    }

    /** No template takes more quads for its tubes in pixels than their allowance. */
    @Test
    void theTemplatesKeepWithinTheirAllowance() {
        for (Design design : Templates.ALL) {
            int drawn = TubeMesh.inPixels(design).layer(Layer.SOLID).count();
            assertTrue(drawn <= TubeMesh.tubeAllowance(design), drawn + " quads");
        }
    }
}
