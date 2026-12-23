package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.rules.HaloRegions.Cut;
import dev.neonart.light.rules.HaloRegions.Region;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * A glow picture's halo is cut into rectangles of its cells, each standing in for the light its cells' quads stand in
 * for, so it fades over a light renderer's light rectangle by rectangle exactly as it did cell by cell.
 */
class HaloRegionsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    /**
     * A frame round a sign eight blocks wide, a light along each side: its one picture is cut by its four lights, in
     * far fewer rectangles than its glow has cells.
     */
    @Test
    void aFramesPictureIsCutByItsLights() {
        Design frame = Design.blank(8, 2).withTube(Tube.loop(PINK, List.of(Point.sharp(4, 4), Point.sharp(124, 4),
            Point.sharp(124, 28), Point.sharp(4, 28))));
        List<Region> regions = cutOf(frame).regions().get(0);
        assertEquals(4, regions.stream().map(Region::light).distinct().count(), "standing in for its four lights");
        int cells = TubeMesh.of(frame).layer(Layer.GLOW).count();
        assertTrue(regions.size() * 10 < cells, regions.size() + " rectangles for " + cells + " cells");
    }

    /**
     * Every template, and a design mixing colors, effects and a chasing tube: each cell drawn of a picture lies in
     * exactly one of its rectangles, standing in for its quad's light; a chasing tube's cells are drawn as cells.
     */
    @Test
    void everyCellOfAPictureLiesInOneRectangleStandingInForItsLight() {
        List<Design> designs = new ArrayList<>(Templates.NAMED.stream().map(Templates.Template::design).toList());
        designs.add(Design.blank(4, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 6), Point.sharp(60, 6), Point.sharp(60, 26))),
            Tube.open(BLUE, List.of(Point.sharp(4, 12), Point.sharp(40, 28))).withEffect(Effect.BLINK),
            Tube.open(BLUE, List.of(Point.sharp(8, 20), Point.sharp(30, 20))).withEffect(Effect.CHASE))));
        for (Design design : designs) {
            assertCutMatchesCells(design);
        }
    }

    /**
     * A tube by a sign's edge, its glow's points 4 pixels apart, as a coarse mesh has them: its grid reaches past the
     * edge further than the glow's quads are held to, so an edge cell's quad is held in from its edge; each still lies
     * in its own cell, standing in for its light.
     */
    @Test
    void aCoarseEdgeCellLiesInItsOwnCell() {
        Design edge = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(1, 1), Point.sharp(30, 1),
            Point.sharp(30, 14))));
        int budget = TubeMesh.budget(edge);
        while (TubeMesh.of(edge, budget).halo().pictures().get(0).step() < 4) {
            budget = budget * 3 / 4;
        }
        TubeMesh coarse = TubeMesh.of(edge, budget);
        Picture picture = coarse.halo().pictures().get(0);
        assertEquals(4, picture.step(), "points 4 pixels apart");
        assertTrue(picture.left() < -TubeMesh.REACH * 16, "its grid reaching past where the quads are held");
        assertCutMatchesCells(coarse, LightFit.fit(edge));
    }

    /**
     * A picture whose rectangles all stand at one strength is drawn as one quad over its whole grid, none at none;
     * else each rectangle at any strength, a light standing in for none whole.
     */
    @Test
    void aPictureAtOneStrengthIsDrawnWhole() {
        List<Region> cut = List.of(new Region(0, 0, 3, 2, 0), new Region(3, 0, 6, 2, 1),
            new Region(6, 0, 9, 2, HaloShares.NONE));
        assertEquals(List.of(new Region(0, 0, 9, 4, 0)), HaloRegions.drawn(cut, new float[] {1, 1}, 10, 5),
            "every light left out, as the light that stands for none: whole");
        assertEquals(List.of(), HaloRegions.drawn(cut.subList(0, 2), new float[] {0, 0}, 10, 5), "all shown: none");
        assertEquals(List.of(new Region(0, 0, 9, 4, 0)),
            HaloRegions.drawn(cut.subList(0, 2), new float[] {0.4F, 0.4F}, 10, 5), "fading in together: whole");
        assertEquals(List.of(cut.get(0), cut.get(2)), HaloRegions.drawn(cut, new float[] {0.5F, 0}, 10, 5),
            "one fading, one shown, one standing in for none");
        assertEquals(1, HaloRegions.strength(HaloShares.NONE, new float[0]));
        assertEquals(1, HaloRegions.strength(0, new float[] {1.5F}), "never past whole");
    }

    private static Cut cutOf(Design design) {
        TubeMesh mesh = TubeMesh.of(design);
        Quads glow = mesh.layer(Layer.GLOW);
        List<LightFit.Segment> lights = LightFit.fit(design);
        return HaloRegions.of(glow, HaloShares.of(glow, lights, lights, mesh.animations()), mesh.halo().pictures());
    }

    private static void assertCutMatchesCells(Design design) {
        assertCutMatchesCells(TubeMesh.of(design), LightFit.fit(design));
    }

    private static void assertCutMatchesCells(TubeMesh mesh, List<LightFit.Segment> lights) {
        Quads glow = mesh.layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, lights, mesh.animations());
        Cut cut = HaloRegions.of(glow, lightOf, mesh.halo().pictures());
        List<Picture> pictures = mesh.halo().pictures();
        Set<String> taken = new HashSet<>();
        for (int quad = 0; quad < glow.count(); quad++) {
            int tube = glow.tubes()[quad];
            int p = IntStream.range(0, pictures.size()).filter(each -> pictures.get(each).tube() == tube).findFirst()
                .orElse(-1);
            assertEquals(p, cut.pictureOf()[quad], "quad " + quad + " drawn by its tube's picture, where it has one");
            if (p < 0) {
                continue;
            }
            Picture picture = pictures.get(p);
            int i = (int) Math.floor((mean(glow, quad, 0) * 16 - picture.left()) / picture.step());
            int j = (int) Math.floor((mean(glow, quad, 1) * 16 - picture.bottom()) / picture.step());
            assertTrue(taken.add(p + ":" + i + "," + j), "quad " + quad + " alone in its cell " + i + "," + j);
            List<Region> holding = cut.regions().get(p).stream().filter(region -> region.left() <= i
                && i < region.right() && region.bottom() <= j && j < region.top()).toList();
            assertEquals(1, holding.size(), "quad " + quad + "'s cell " + i + "," + j + " in one rectangle");
            assertEquals(lightOf[quad], holding.get(0).light(), "quad " + quad + " standing in for its light");
        }
        cut.regions().forEach(HaloRegionsTest::assertApart);
    }

    private static void assertApart(List<Region> regions) {
        for (int a = 0; a < regions.size(); a++) {
            for (int b = a + 1; b < regions.size(); b++) {
                assertTrue(apart(regions.get(a), regions.get(b)), regions.get(a) + " and " + regions.get(b));
            }
        }
    }

    // The mean of a quad's corners along an axis, in blocks: inside its cell.
    private static float mean(Quads quads, int quad, int axis) {
        float sum = 0;
        for (int corner = 0; corner < 4; corner++) {
            sum += quads.corners()[12 * quad + 3 * corner + axis];
        }
        return sum / 4;
    }

    private static boolean apart(Region a, Region b) {
        return a.right() <= b.left() || b.right() <= a.left() || a.top() <= b.bottom() || b.top() <= a.bottom();
    }
}
