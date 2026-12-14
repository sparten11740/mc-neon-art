package dev.neonart.tube.rules;

import static dev.neonart.tube.rules.TubeMeshFixtures.PINK;
import static dev.neonart.tube.rules.TubeMeshFixtures.PX;
import static dev.neonart.tube.rules.TubeMeshFixtures.BLUE;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertCells;
import static dev.neonart.tube.rules.TubeMeshFixtures.corner;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Detail;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A design's mesh drawn plainer for a sign showing small: fewer faces, flat ends, a wider glow, fewer quads. */
class TubeDetailTest {
    private static final Design BAR = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
        Point.sharp(28, 8))));

    /** Plainer, a straight open tube is one flat band as wide as its glass, at the glass's front, and no glass. */
    @Test
    void aPlainerTubeIsOneBandAsWideAsItsGlass() {
        float radius = Thickness.REGULAR.pixels() / 2;
        for (Detail detail : List.of(Detail.PLAIN, Detail.FLAT)) {
            TubeMesh mesh = TubeMesh.of(BAR, TubeMesh.budget(BAR), detail);
            assertEquals(1, mesh.layer(Layer.SOLID).count(), detail + " band");
            assertEquals(0, mesh.layer(Layer.GLASS).count(), detail + " glass");
            assertEquals(radius * PX, width(mesh.layer(Layer.SOLID)) / 2, 1e-5, detail + " as wide as the glass");
            assertEquals((TubeMesh.AXIS + radius) * PX, depth(mesh.layer(Layer.SOLID)), 1e-5,
                detail + " at the glass's front");
        }
    }

    /**
     * Seen from the front, a plainer tube shows across its width on average what fine shows, within a twentieth in
     * each channel, lit over its glow and unlit over the dark: its tone kept as it turns plainer.
     */
    @Test
    void aPlainerTubeLooksOnAverageAsFineDoes() {
        int[] behind = {0xFF000000 | PINK, TubeLook.BOARD_COLOR};
        for (int unlit = 0; unlit < 2; unlit++) {
            int fine = across(TubeMesh.of(BAR), unlit == 1, behind[unlit]);
            for (Detail detail : List.of(Detail.PLAIN, Detail.FLAT)) {
                int plainer = across(TubeMesh.of(BAR, TubeMesh.budget(BAR), detail), unlit == 1, behind[unlit]);
                assertAlike(fine, plainer, detail + (unlit == 1 ? " unlit" : " lit"));
            }
        }
    }

    /** Plainer, a dot stays: an open tube's free ends cut flat as far past them as fine's rounded ends reach. */
    @Test
    void aPlainerTubesEndsReachAsFarAsFinesRoundedOnes() {
        Design dot = Design.blank(1, 1).withTube(Tube.open(PINK, List.of(Point.sharp(8, 8), Point.sharp(9, 8))));
        float radius = Thickness.REGULAR.pixels() / 2;
        for (Detail detail : List.of(Detail.PLAIN, Detail.FLAT)) {
            float[] spread = TubeMeshFixtures.across(TubeMesh.of(dot, TubeMesh.budget(dot), detail).layer(Layer.SOLID));
            assertEquals((8 - radius) * PX, spread[0], 1e-5, detail + " from");
            assertEquals((9 + radius) * PX, spread[1], 1e-5, detail + " to");
        }
    }

    /**
     * Flat, a chasing tube's lines are cut as short as fine's, a quarter of its band spacing, so its bands run forward
     * along its core: cut half a band, bands spaced 16 pixels or less stand still or run back between the corners.
     */
    @Test
    void aFlatChasingTubesLinesStayShort() {
        Design chase = Design.blank(4, 1).withTube(new Tube(List.of(Point.sharp(4, 8), Point.sharp(60, 8)), false,
            PINK, Thickness.REGULAR, Effect.CHASE, Timing.NONE));
        assertTrue(TubeMesh.of(chase, TubeMesh.budget(chase), Detail.FLAT).layer(Layer.SOLID).count() >= 56 / 4);
    }

    /** Plainer, two tubes crossing keep the bend fine draws there, their flat cores apart, never in one plane. */
    @Test
    void plainerCrossingTubesKeepTheirBend() {
        Design crossing = Design.blank(2, 2).withTubes(List.of(Tube.open(PINK, List.of(Point.sharp(2, 16),
            Point.sharp(30, 16))), Tube.open(BLUE, List.of(Point.sharp(16, 2), Point.sharp(16, 30)))));
        for (Detail detail : Detail.values()) {
            Quads solid = TubeMesh.of(crossing, TubeMesh.budget(crossing), detail).layer(Layer.SOLID);
            float[] depths = {depthAt(solid, 0, 16 * PX, 16 * PX), depthAt(solid, 1, 16 * PX, 16 * PX)};
            assertTrue(Math.abs(depths[0] - depths[1]) > PX / 2, detail + ": " + Arrays.toString(depths));
        }
    }

    /**
     * Plainer, two tubes lit alike, in one color and steady, cross unbent, their bands meeting in one plane as one
     * tube's would, which no frame tells apart; fine, bent over each other.
     */
    @Test
    void plainerAlikeTubesCrossUnbent() {
        Design crossing = Design.blank(2, 2).withTubes(List.of(Tube.open(PINK, List.of(Point.sharp(2, 16),
            Point.sharp(30, 16))), Tube.open(PINK, List.of(Point.sharp(16, 2), Point.sharp(16, 30)))));
        for (Detail detail : Detail.values()) {
            Quads solid = TubeMesh.of(crossing, TubeMesh.budget(crossing), detail).layer(Layer.SOLID);
            float[] depths = {depthAt(solid, 0, 16 * PX, 16 * PX), depthAt(solid, 1, 16 * PX, 16 * PX)};
            assertEquals(detail != Detail.FINE, Math.abs(depths[0] - depths[1]) < 1e-6,
                detail + ": " + Arrays.toString(depths));
        }
    }

    /**
     * Each plainer face of a straight tube and a smooth loop faces out of the wall, wound counterclockwise seen off it,
     * so none is culled from the front.
     */
    @Test
    void plainerFacesFaceOut() {
        Design loop = BAR.withTube(new Tube(List.of(Point.smooth(8, 2), Point.smooth(24, 2), Point.smooth(24, 14),
            Point.smooth(8, 14)), true, PINK, Thickness.REGULAR, Effect.STEADY, Timing.NONE));
        for (Detail detail : List.of(Detail.PLAIN, Detail.FLAT)) {
            TubeMesh mesh = TubeMesh.of(loop, TubeMesh.budget(loop), detail);
            for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
                assertFacesOut(mesh.layer(layer), detail + " " + layer);
            }
        }
    }

    // Two colors within a twentieth of each other in each channel.
    private static void assertAlike(int fine, int plainer, String what) {
        for (int shift = 0; shift < 24; shift += 8) {
            assertEquals(fine >> shift & 0xFF, plainer >> shift & 0xFF, 255 / 20, String.format(
                "%s: %06X against fine's %06X", what, plainer & 0xFFFFFF, fine & 0xFFFFFF));
        }
    }

    // Every quad of a layer wound counterclockwise seen off the wall, or edge-on.
    private static void assertFacesOut(Quads quads, String what) {
        for (int quad = 0; quad < quads.count(); quad++) {
            float[] a = corner(quads, quad, 0);
            float[] b = corner(quads, quad, 1);
            float[] c = corner(quads, quad, 2);
            float out = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
            assertTrue(out >= 0, what + " quad " + quad + " faces the wall");
        }
    }

    /** A see-through color over an opaque one shows each channel mixed by its alpha. */
    @Test
    void aSeeThroughColorOverAnotherMixesByItsAlpha() {
        assertEquals(0xFF000000, TubeLook.over(0x00FFFFFF, 0xFF000000));
        assertEquals(0xFFFFFFFF, TubeLook.over(0xFFFFFFFF, 0xFF000000));
        assertEquals(0xFF804020, TubeLook.over(0x80FF8040, 0xFF000000));
    }

    /** Plain, the glow's cells are two pixels across; flat, four. */
    @Test
    void aPlainerGlowIsSpacedWider() {
        Design open = Templates.ALL.get(0);
        assertCells(TubeMesh.of(open, TubeMesh.budget(open), Detail.PLAIN).glowCells(), 2);
        assertCells(TubeMesh.of(open, TubeMesh.budget(open), Detail.FLAT).glowCells(), 4);
    }

    /**
     * The templates drawn plain take about a quarter of the quads they take fine, and flat about a sixteenth; the
     * fullest sign, its tubes sampled at their coarsest fine and its crossings bent as fine bends them, a half and a
     * quarter, as fewer faces as each line has.
     */
    @Test
    void eachPlainerDetailTakesAboutItsShareOfTheQuads() {
        int[] templates = new int[Detail.values().length];
        for (Design design : Templates.ALL) {
            for (Detail detail : Detail.values()) {
                templates[detail.ordinal()] += drawn(TubeMesh.of(design, TubeMesh.budget(design), detail));
            }
        }
        assertTrue(templates[Detail.PLAIN.ordinal()] * 3 < templates[0], Arrays.toString(templates));
        assertTrue(templates[Detail.FLAT.ordinal()] * 12 < templates[0], Arrays.toString(templates));
        Design most = TubeBudgetTest.fullest();
        int fine = drawn(TubeMesh.of(most));
        int plain = drawn(TubeMesh.of(most, TubeMesh.budget(most), Detail.PLAIN));
        int flat = drawn(TubeMesh.of(most, TubeMesh.budget(most), Detail.FLAT));
        assertTrue(plain * 2 < fine, plain + " of " + fine);
        assertTrue(flat * 4 < fine, flat + " of " + fine);
    }

    // The quads the frame draws: the board, the tubes, and the glow's cells and pictures.
    private static int drawn(TubeMesh mesh) {
        return mesh.layer(Layer.BOARD).count() + mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count()
            + mesh.glowCells().count() + mesh.pictures().size();
    }

    // How far across its tube a layer's quads reach, in blocks: the spread of their corners' y, the tube along x.
    private static float width(Quads quads) {
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int corner = 0; corner < quads.corners().length / 3; corner++) {
            least = Math.min(least, quads.corners()[3 * corner + 1]);
            most = Math.max(most, quads.corners()[3 * corner + 1]);
        }
        return most - least;
    }

    // What a straight tube along x shows seen from the front, lit or unlit, on average across its width, halfway along
    // its first line: each layer's quads there from back to front over what lies behind, the solid hiding what is
    // behind it, the glass over it.
    private static int across(TubeMesh mesh, boolean unlit, int behind) {
        float radius = Thickness.REGULAR.pixels() / 2 * PX;
        float middle = 16 * PX;
        float at = 8 * PX;
        int[] seen = new int[200];
        for (int k = 0; k < seen.length; k++) {
            float y = at - radius + 2 * radius * (k + 0.5F) / seen.length;
            List<Over> covering = new ArrayList<>();
            for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
                covering.addAll(covering(mesh.layer(layer), middle, y, unlit, layer == Layer.SOLID));
            }
            covering.sort(Comparator.comparingDouble(Over::depth));
            int color = behind;
            for (Over each : covering) {
                color = each.solid() ? each.color() : TubeLook.over(each.color(), color);
            }
            seen[k] = color;
        }
        return TubeLook.mean(seen, seen.length);
    }

    /** A quad over a point seen from the front: its depth there, its color there, and whether it is solid. */
    private record Over(float depth, int color, boolean solid) {
    }

    // Each quad of a layer over a point of a tube along x, seen from the front, its color there as its corners mix it,
    // lit or unlit.
    private static List<Over> covering(Quads quads, float x, float y, boolean unlit, boolean solid) {
        List<Over> covering = new ArrayList<>();
        int[] colors = unlit ? quads.unlit() : quads.colors();
        for (int quad = 0; quad < quads.count(); quad++) {
            float[] a = corner(quads, quad, 0);
            float[] b = corner(quads, quad, 1);
            float[] d = corner(quads, quad, 3);
            float share = (y - a[1]) / (b[1] - a[1]);
            if (Math.min(a[0], d[0]) <= x && x <= Math.max(a[0], d[0]) && share >= 0 && share <= 1) {
                int color = TubeLook.mixed(colors[4 * quad], colors[4 * quad + 1], share);
                covering.add(new Over(a[2] + (b[2] - a[2]) * share, color, solid));
            }
        }
        return covering;
    }

    // How far off the wall a tube's core lies at its frontmost over a point, in blocks: the mean depth of the corners
    // of its quads whose corners lie round the point.
    private static float depthAt(Quads quads, int tube, float x, float y) {
        float front = -Float.MAX_VALUE;
        for (int quad = 0; quad < quads.count(); quad++) {
            float[] least = {Float.MAX_VALUE, Float.MAX_VALUE};
            float[] most = {-Float.MAX_VALUE, -Float.MAX_VALUE};
            float depth = 0;
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(quads, quad, corner);
                least = new float[] {Math.min(least[0], at[0]), Math.min(least[1], at[1])};
                most = new float[] {Math.max(most[0], at[0]), Math.max(most[1], at[1])};
                depth += at[2] / 4;
            }
            boolean over = least[0] <= x && x <= most[0] && least[1] <= y && y <= most[1];
            front = quads.tubes()[quad] == tube && over ? Math.max(front, depth) : front;
        }
        return front;
    }

    // How far off the wall a flat layer lies, in blocks: its first corner's.
    private static float depth(Quads quads) {
        return quads.corners()[2];
    }
}
