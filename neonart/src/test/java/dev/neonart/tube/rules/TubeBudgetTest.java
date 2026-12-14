package dev.neonart.tube.rules;

import static dev.neonart.tube.rules.TubeMeshFixtures.BLUE;
import static dev.neonart.tube.rules.TubeMeshFixtures.PINK;
import static dev.neonart.tube.rules.TubeMeshFixtures.across;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertCells;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertWithinSign;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * The quads a design takes within the budget: the fullest sign's tubes kept to their allowance, the budget growing
 * with the blocks, and a crowded design sampled coarser before its glow is spaced wider.
 */
class TubeBudgetTest {
    // Eight bold curls crowding one block.
    private static Design curls() {
        return curls(1, 1);
    }

    // Eight bold curls crowding each block of a sign so many blocks across and up.
    private static Design curls(int width, int height) {
        List<Tube> tubes = new ArrayList<>();
        for (int block = 0; block < width * height; block++) {
            for (int tube = 0; tube < 8; tube++) {
                tubes.add(curl(16 * (block % width), 16 * (block / width), tube));
            }
        }
        return Design.blank(width, height).withTubes(tubes);
    }

    // The nth of eight bold curls crowding the block whose corner is at a place.
    private static Tube curl(int x, int y, int nth) {
        List<Point> points = IntStream.range(0, 8)
            .mapToObj(i -> Point.smooth(x + (i % 2 == 0 ? 2 : 14), y + 1 + nth + i % 3)).toList();
        return new Tube(points, false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
    }

    // The most points a design holds, as bold tubes lit with an effect, zigzagging across an 8×3 board.
    private static Design zigzags(Effect effect) {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_POINTS / Limits.MAX_TUBES; i++) {
                points.add(Point.smooth(i % 2 == 0 ? 1 : 127, 2 + (i / 2 * 7 + tube) % 44));
            }
            tubes.add(new Tube(points, false, PINK, Thickness.BOLD, effect, Timing.NONE));
        }
        return Design.blank(8, 3).withBacking(Backing.BOARD).withTubes(tubes);
    }

    // The fullest sign: 64 bold tubes lit steady, of 16 smooth points each, zigzagging over 8 by 3 blocks.
    static Design fullest() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < 64; tube++) {
            int first = tube;
            tubes.add(new Tube(IntStream.range(0, 16).mapToObj(i -> new Point(i % 2 == 1 ? 127 : 1,
                2 + ((i / 2) * 7 + first) % 44, false)).toList(), false, PINK, Thickness.BOLD, Effect.STEADY,
                Timing.NONE));
        }
        return Design.blank(8, 3).withBacking(Backing.BOARD).withTubes(tubes);
    }

    /**
     * The fullest sign, 64 bold tubes zigzagging over 8 by 3 blocks, draws its tubes within their own allowance, as
     * it was drawn while its glow shared their budget: sampled at the coarsest, each crossing bent, its glow's cells a
     * pixel apart, as no coarser glow makes room for tubes.
     */
    @Test
    void theFullestSignsTubesKeepToTheirAllowanceAndItsGlowStaysFine() {
        TubeMesh mesh = TubeMesh.of(fullest());
        int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
        assertTrue(drawn <= 8_529, drawn + " tube quads, no more than while its glow shared their budget");
        assertEquals(1_629 * 5, drawn, "each piece one line, bent at its first 64 crossings, as it was");
        assertTrue(mesh.layer(Layer.GLOW).count() > mesh.layer(Layer.GLASS).count(),
            "its glow summed a pixel apart, not coarsened for tubes no coarser glow helps");
    }

    /**
     * No size of sign is drawn along fewer lines than while its glow shared its tubes' budget: eight bold curls a
     * block, over 1, 2, 4 and 8 blocks, along 102, 197, 404 and 628 lines then, five quads each, as their ends are
     * buried in each other.
     */
    @Test
    void noSizeOfSignIsDrawnAlongFewerLinesThanWhileItsGlowSharedTheBudget() {
        int[][] sizes = {{1, 1, 102}, {2, 1, 197}, {2, 2, 404}, {4, 2, 628}};
        for (int[] size : sizes) {
            TubeMesh mesh = TubeMesh.of(curls(size[0], size[1]));
            int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
            assertTrue(drawn >= 5 * size[2], size[0] + "x" + size[1] + ": " + drawn + " tube quads");
        }
    }

    /**
     * A mesh's bytes are its quads' as held, each quad's four corners and how far along its tube each lies, their
     * colors and its tube, 84 bytes, the glow's cells drawn as quads among them, with each tube's length, a byte for
     * each point of each glow picture, the halo's too, and for one drawn in steps a byte for each point of each step
     * and a float for each point, how far along its tube it lies.
     */
    @Test
    void aMeshsBytesAreItsQuadsAsHeld() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))).withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4), Point.sharp(28, 4)))
            .withEffect(Effect.CHASE)));
        Picture picture = mesh.pictures().getFirst();
        Picture chasing = mesh.halo().pictures().get(1);
        assertEquals((mesh.quads() + mesh.glowCells().count()) * 84L + mesh.layer(Layer.GLASS).count() * 4L
            * Integer.BYTES + 2 * 4 + picture.across() * picture.up() + chasing.across() * chasing.up() * (1
            + Float.BYTES), mesh.bytes(), "its glass's unlit colors too, and none of its halo's steps");
    }

    /**
     * A design's budget is 558 quads a block for its tubes and 7 a pixel of its edge, for a frame, 8,529 at most;
     * a cell of glow for each pixel of it and the 10 round it its glow reaches, and 21 a pixel of its edge, for a
     * frame's; and its board's quads, where it has one.
     */
    @Test
    void theBudgetGrowsWithTheBlocksUpToTheMost() {
        assertEquals(558 + 7 * 64 + 36 * 36 + 21 * 64, TubeMesh.budget(Design.blank(1, 1)));
        assertEquals(2_232 + 7 * 128 + 52 * 52 + 21 * 128, TubeMesh.budget(Design.blank(2, 2)));
        assertEquals(8_529 + 116 * 84 + 21 * 320, TubeMesh.budget(Design.blank(6, 4)));
        assertEquals(8_529 + 148 * 68 + 21 * 352, TubeMesh.budget(Design.blank(8, 3)));
        assertEquals(4_464 + 7 * 192, TubeMesh.tubeAllowance(Design.blank(4, 2)));
        assertEquals(8_529, TubeMesh.tubeAllowance(Design.blank(4, 4)));
    }

    /**
     * A design whose tubes pass their allowance at their finest sampling, its glow's points a pixel apart, is sampled
     * coarser before they are spaced wider: eight bold curls crowding a block, at their finest on a sign of 4 by 4.
     */
    @Test
    void aCrowdedDesignIsSampledCoarserBeforeItsGlowIsSpacedWider() {
        TubeMesh finest = TubeMesh.of(Design.blank(4, 4).withTubes(curls().tubes()));
        TubeMesh mesh = TubeMesh.of(curls());
        int tubes = finest.layer(Layer.SOLID).count() + finest.layer(Layer.GLASS).count();
        assertTrue(tubes > TubeMesh.tubeAllowance(curls()), tubes + " tube quads at its finest");
        int drawn = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
        assertTrue(drawn <= TubeMesh.tubeAllowance(curls()), drawn + " tube quads");
        assertTrue(mesh.quads() <= TubeMesh.budget(curls()), mesh.quads() + " quads");
        assertTrue(mesh.layer(Layer.GLASS).count() < finest.layer(Layer.GLASS).count(), "sampled coarser");
        assertTrue(mesh.layer(Layer.GLASS).count() > 8 * 7 * 3, "finer than each piece one line");
        assertCells(mesh.layer(Layer.GLOW), 1);
    }

    /** A design whose glow passes its budget at any sampling has its glow's points spaced wider: two pixels apart. */
    @Test
    void aDesignWhoseGlowPassesItsBudgetHasItsGlowSpacedWider() {
        Design open = Templates.OPEN;
        TubeMesh mesh = TubeMesh.of(open, TubeMesh.of(open).layer(Layer.GLOW).count());
        assertTrue(mesh.quads() <= TubeMesh.of(open).layer(Layer.GLOW).count(), mesh.quads() + " quads");
        assertCells(mesh.layer(Layer.GLOW), 2);
    }

    /** The most quads a design can take stay within its budget, its tubes all steady, all blinking or all pulsing. */
    @Test
    void theMostQuadsADesignCanTakeStayWithinTheBudget() {
        for (Effect effect : List.of(Effect.STEADY, Effect.BLINK, Effect.PULSE)) {
            Design zigzags = zigzags(effect);
            assertEquals(Limits.MAX_POINTS, zigzags.pointCount());
            TubeMesh mesh = TubeMesh.of(zigzags);
            assertTrue(mesh.quads() <= TubeMesh.budget(zigzags), effect + ": " + mesh.quads() + " quads");
            assertTrue(mesh.quads() > 7 * (Limits.MAX_POINTS - Limits.MAX_TUBES), mesh.quads() + " quads, too few");
            assertWithinSign(zigzags, mesh, Crossovers.MOST_OUT);
        }
    }
}
