package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A design's clear acrylic panel (docs/backlog/28-acrylic-and-wire-frame.md): cut smooth a margin round its tubes,
 * holes closed, the pixels it reaches into billed and kept clear of metal, drawn as an all but clear face and cut
 * edges catching the tubes' light, a board's depth deep, its tubes' glow on its face.
 */
class AcrylicPanelTest {
    private static final int PINK = 0xFF2D95;

    @Test
    void aTubeCoversThePixelsItsGlassTouches() {
        Footprint line = Footprint.of(Design.blank(2, 1).withTube(across(4, 20, 8)));
        assertTrue(line.has(4, 8) && line.has(19, 8) && line.has(12, 7), "along it");
        assertFalse(line.has(12, 11) || line.has(12, 4), "not far off it");
        assertFalse(line.has(26, 8), "not past its end");
    }

    @Test
    void thePanelFollowsTheOutlineWithAMarginItsHolesFilled() {
        Tube ring = Tube.loop(PINK, List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(28, 28),
            Point.sharp(4, 28)));
        Design design = Design.blank(2, 2).withTube(ring);
        Footprint panel = AcrylicPanel.of(design);
        assertTrue(panel.has(16, 16), "the middle of the ring, a hole, filled");
        assertTrue(panel.has(2, 16), "the margin outside the ring");
        assertFalse(panel.has(0, 16), "but no further");
        Footprint line = AcrylicPanel.of(Design.blank(3, 2).withTube(across(4, 44, 8)));
        assertTrue(line.has(24, 10) && !line.has(24, 12), "a line's panel a strip, cut to it");
        assertEquals(3, line.blocks(), "the three blocks of its row");
    }

    @Test
    void anAcrylicMeshHasItsPanelsFaceItsEdgeAndItsGlowOnThePanelsFace() {
        Design design = Design.blank(2, 1).withTube(across(4, 28, 8));
        TubeMesh none = TubeMesh.of(design);
        TubeMesh acrylic = TubeMesh.of(design.withBacking(Backing.ACRYLIC));
        assertEquals(null, none.panel(), "no panel without one");
        TubeMesh.Picture panel = acrylic.panel();
        assertTrue(panel != null);
        assertEquals(0, acrylic.layer(Layer.BOARD).count(), "no board");
        assertEquals(32, (panel.across() - 1) * panel.step(), 1e-6, "over the whole sign");
        assertEquals(TubeMesh.BOARD, panel.at(), 1e-6, "on the panel's face, under the tubes");
        float glowAt = acrylic.layer(Layer.GLOW).corners()[2];
        assertTrue(glowAt > TubeMesh.BOARD / 16 && glowAt < TubeMesh.AXIS / 16, "the glow on the panel's face");
        int walls = acrylic.panelEdge().count();
        assertEquals(0, none.panelEdge().count(), "no edge without a panel");
        assertTrue(walls > 8 && walls < 64, "a line's edge, its ends round, in few walls: " + walls);
        assertEquals(none.quads() + 2 + walls, acrylic.quads(), "its face, its back and its edge more");
        assertTrue(acrylic.quads() <= TubeMesh.budget(design.withBacking(Backing.ACRYLIC)), "within its budget");
    }

    private static Tube across(int fromX, int toX, int y) {
        return Tube.open(PINK, List.of(Point.sharp(fromX, y), Point.sharp(toX, y)));
    }

    /**
     * The picture shows the cut smooth, the margin off the glass all round a line's sides and its rounded ends, as a
     * laser cuts it, not along the pixels' edges: all but clear inside, brightest along a rim just in from the cut,
     * nothing past it.
     */
    @Test
    void thePictureShowsTheCutTheMarginOffTheGlassAllRound() {
        Tube line = across(10, 40, 12);
        TubeMesh.Picture panel = AcrylicPanel.picture(Design.blank(3, 2).withTube(line));
        float out = line.thickness().pixels() / 2 + AcrylicPanel.MARGIN;
        for (float angle = 0; angle < 2 * Math.PI; angle += 0.1F) {
            // Out from the line's nearest point, round its ends as well as off its sides.
            float fromX = Math.cos(angle) < 0 ? 10 : Math.cos(angle) > 0 ? 40 : 25;
            float cutX = fromX + (float) Math.cos(angle) * out;
            float cutY = 12 + (float) Math.sin(angle) * out;
            assertTrue(strength(panel, cutX, cutY, -0.75F, angle) >= AcrylicPanel.FACE, "inside, at " + angle);
            assertTrue(strength(panel, cutX, cutY, -0.3F, angle) > 255 / 3, "the rim, at " + angle);
            assertTrue(strength(panel, cutX, cutY, 0.5F, angle) <= 2, "all but nothing just past it, at " + angle);
            assertEquals(0, strength(panel, cutX, cutY, 1, angle), "nothing a pixel past it, at " + angle);
        }
        assertEquals(AcrylicPanel.FACE, panel.alphaAt(100, 48), "all but clear inside, over the line");
    }

    // The picture's strength, smoothed between its points as its texture is drawn, at a point so far out past the
    // cut, at an angle, from a point on the cut.
    private static int strength(TubeMesh.Picture panel, float cutX, float cutY, float past, float angle) {
        float x = (cutX + (float) Math.cos(angle) * past) / panel.step();
        float y = (cutY + (float) Math.sin(angle) * past) / panel.step();
        int i = (int) x;
        int j = (int) y;
        float u = x - i;
        float v = y - j;
        float low = panel.alphaAt(i, j) * (1 - u) + panel.alphaAt(i + 1, j) * u;
        float high = panel.alphaAt(i, j + 1) * (1 - u) + panel.alphaAt(i + 1, j + 1) * u;
        return Math.round(low * (1 - v) + high * v);
    }

    /** A closed hole leaves no rim behind: the panel all but clear where the hole was, the rim only round the cut. */
    @Test
    void aClosedHoleLeavesNoRim() {
        List<Point> square = List.of(Point.sharp(6, 6), Point.sharp(42, 6), Point.sharp(42, 42), Point.sharp(6, 42));
        Design ring = Design.blank(3, 3).withTube(Tube.loop(PINK, square));
        TubeMesh.Picture panel = AcrylicPanel.picture(ring);
        int row = Math.round(24 / panel.step());
        for (int i = Math.round(12 / panel.step()); i <= Math.round(36 / panel.step()); i++) {
            assertEquals(AcrylicPanel.FACE, panel.alphaAt(i, row), "only the face where the hole was, at " + i);
        }
    }

    /** Metal coming into a pixel from below meets a sloping cut the whole pixel's width: at its further edge. */
    @Test
    void metalMeetsASlopingCutItsWholeWidth() {
        Design slope = Design.blank(3, 2).withTube(Tube.open(PINK, List.of(Point.sharp(4, 26), Point.sharp(44, 6))));
        AcrylicCut cut = AcrylicCut.of(slope, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        Footprint touched = cut.touched();
        int x = 24;
        int y = 0;
        while (!touched.has(x, y)) {
            y++;
        }
        float met = cut.met(x, y, 0);
        assertTrue(met > 0 && met <= 1, "met within the pixel: " + met);
        for (float across = 0; across <= 1; across += 0.25F) {
            int i = Math.round((x + across) / AcrylicPanel.STEP);
            int j = (int) Math.ceil((y + met) / AcrylicPanel.STEP - 1e-3);
            assertTrue(cut.inside(i, j), "the panel reached all across the pixel, at " + across);
        }
    }

    /** The fullest design's panel is cut in good time, as the bill and the designer cut it on each edit. */
    @Test
    void theFullestPanelIsCutQuickly() {
        List<Tube> tubes = new java.util.ArrayList<>();
        for (int tube = 0; tube < 64; tube++) {
            List<Point> points = new java.util.ArrayList<>();
            for (int i = 0; i < 16; i++) {
                points.add(Point.smooth(i % 2 == 1 ? 127 : 1, 2 + (i / 2 * 7 + tube) % 44));
            }
            tubes.add(Tube.open(PINK, points));
        }
        Design most = Design.blank(8, 3).withTubes(tubes);
        AcrylicCut.of(most, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        long start = System.nanoTime();
        AcrylicCut.of(most, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        long micros = (System.nanoTime() - start) / 1000;
        AcrylicCut.of(most, AcrylicPanel.MARGIN, 1);
        start = System.nanoTime();
        AcrylicCut.of(most, AcrylicPanel.MARGIN, 1);
        long quick = (System.nanoTime() - start) / 1000;
        System.out.println("cut the fullest panel in " + micros + " µs finely, " + quick + " µs a pixel at a time; "
            + "Hello's finely in " + timed(Templates.HELLO) + " µs");
        // Bounds far past what an idle machine takes (46 ms and 5 ms), as the gate tests every node at once: they
        // catch a cut gone many times slower, not a busy machine.
        assertTrue(micros < 1_000_000, micros + " µs");
        assertTrue(quick < 200_000, "quick enough for each edit: " + quick + " µs");
    }

    private static long timed(Design design) {
        AcrylicCut.of(design, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        long start = System.nanoTime();
        AcrylicCut.of(design, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        return (System.nanoTime() - start) / 1000;
    }
}
