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
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A design's clear acrylic panel (docs/backlog/28-acrylic-and-wire-frame.md): its tubes' pixels and a margin round
 * them, holes filled, drawn as faint faces and brighter cut edges a board's depth deep, its tubes' glow on its face.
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
    void thePanelsBoxesCoverItExactly() {
        for (Design template : Templates.ALL) {
            Footprint panel = AcrylicPanel.of(template);
            Footprint covered = Footprint.empty(panel.width(), panel.height());
            int pixels = 0;
            for (int[] box : panel.boxes()) {
                covered = covered.with(Footprint.box(panel.width(), panel.height(), box[0], box[1], box[2], box[3]));
                pixels += (box[2] - box[0]) * (box[3] - box[1]);
            }
            assertEquals(null, covered.differing(panel), "every pixel, none past it");
            assertEquals(panel.count(), pixels, "none twice");
        }
    }

    @Test
    void anAcrylicMeshHasItsPanelAndItsGlowOnThePanelsFace() {
        Design design = Design.blank(2, 1).withTube(across(4, 28, 8));
        TubeMesh none = TubeMesh.of(design);
        TubeMesh acrylic = TubeMesh.of(design.withBacking(Backing.ACRYLIC));
        assertEquals(0, none.layer(Layer.PANEL).count(), "no panel without one");
        Quads panel = acrylic.layer(Layer.PANEL);
        assertTrue(panel.count() > 0);
        assertEquals(0, acrylic.layer(Layer.BOARD).count(), "no board");
        float most = 0;
        for (int i = 2; i < panel.corners().length; i += 3) {
            most = Math.max(most, panel.corners()[i]);
        }
        assertEquals(TubeMesh.BOARD / 16, most, 1e-6, "the panel a board's depth deep");
        float glowAt = acrylic.layer(Layer.GLOW).corners()[2];
        assertTrue(glowAt > TubeMesh.BOARD / 16 && glowAt < TubeMesh.AXIS / 16, "the glow on the panel's face");
        assertTrue(acrylic.quads() <= TubeMesh.budget(design.withBacking(Backing.ACRYLIC)), "within its budget");
    }

    private static Tube across(int fromX, int toX, int y) {
        return Tube.open(PINK, List.of(Point.sharp(fromX, y), Point.sharp(toX, y)));
    }
}
