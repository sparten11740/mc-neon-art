package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** An acrylic panel's cut edge: walls all the way round its cut, as deep as it is thick, facing out. */
class AcrylicEdgeTest {
    private static final int PINK = 0xFF2D95;
    private static final int CYAN = 0x00E5FF;

    private static Quads edge(Design design) {
        return TubeMesh.of(design.withBacking(Backing.ACRYLIC)).panelEdge();
    }

    private static Tube across(int color, int fromX, int toX, int y) {
        return Tube.open(color, List.of(Point.sharp(fromX, y), Point.sharp(toX, y)));
    }

    /** Each wall ends where another starts, so no gap shows, and stands from the panel's back to its face. */
    @Test
    void theWallsCloseRoundThePanelAsDeepAsItIsThick() {
        for (Design design : List.of(Templates.HELLO, Templates.ARROW, Templates.COCKTAILS)) {
            float[] at = edge(design).corners();
            for (int wall = 0; wall < at.length; wall += 12) {
                assertEquals((TubeMesh.BOARD - AcrylicPanel.DEPTH) / 16, at[wall + 2], 1e-6, "from its back");
                assertEquals(TubeMesh.BOARD / 16, at[wall + 8], 1e-6, "to its face");
                assertEquals(1, startingAt(at, at[wall + 3], at[wall + 4]),
                    "one wall starts where wall " + wall / 12 + " ends");
            }
        }
    }

    private static int startingAt(float[] at, float x, float y) {
        int starting = 0;
        for (int wall = 0; wall < at.length; wall += 12) {
            starting += at[wall] == x && at[wall + 1] == y ? 1 : 0;
        }
        return starting;
    }

    /** A line's edge runs the margin off its glass all round, its walls wound to face out. */
    @Test
    void theWallsFollowTheCutAndFaceOut() {
        Tube line = across(PINK, 10, 40, 12);
        float out = line.thickness().pixels() / 2 + AcrylicPanel.MARGIN;
        float[] at = edge(Design.blank(3, 2).withTube(line)).corners();
        for (int wall = 0; wall < at.length; wall += 12) {
            float x = 8 * (at[wall] + at[wall + 3]);
            float y = 8 * (at[wall + 1] + at[wall + 4]);
            float fromX = x - Math.max(10, Math.min(40, x));
            float fromY = y - 12;
            assertEquals(out, Math.hypot(fromX, fromY), 0.15, "the margin off the glass at " + x + ", " + y);
            float outX = at[wall + 4] - at[wall + 1];
            float outY = at[wall] - at[wall + 3];
            assertTrue(outX * fromX + outY * fromY > 0, "facing out at " + x + ", " + y);
        }
    }

    /** Each wall is of the tube nearest it, and in its color, so it lights and goes dark with it. */
    @Test
    void eachWallTakesTheNearestTubesLight() {
        Quads edge = edge(Design.blank(3, 3).withTube(across(PINK, 8, 40, 8)).withTube(across(CYAN, 8, 40, 40)));
        for (int wall = 0; wall < edge.count(); wall++) {
            boolean low = edge.corners()[12 * wall + 1] < 1.5F;
            assertEquals(low ? 0 : 1, edge.tubes()[wall], "the nearer tube's");
            int red = edge.colors()[4 * wall] >> 16 & 0xFF;
            int green = edge.colors()[4 * wall] >> 8 & 0xFF;
            assertTrue(low ? red > green : green > red, "in its color");
        }
    }

    /** A closed border's last side, back to its first point, gives the walls beside it their light as its others do. */
    @Test
    void aBordersClosingSideLightsItsWalls() {
        Tube border = Tube.loop(PINK, List.of(Point.sharp(6, 6), Point.sharp(42, 6), Point.sharp(42, 42),
            Point.sharp(6, 42)));
        Quads edge = edge(Design.blank(3, 3).withTube(border).withTube(across(CYAN, 12, 36, 24)));
        for (int wall = 0; wall < edge.count(); wall++) {
            assertEquals(0, edge.tubes()[wall], "the border's, all round");
        }
    }

    /** Each wall lies as far along its tube as the place nearest it, so a chase runs along the edge too. */
    @Test
    void theWallsLieAlongTheirTube() {
        Quads edge = edge(Design.blank(3, 2).withTube(across(PINK, 8, 40, 12)));
        for (int wall = 0; wall < edge.count(); wall++) {
            float middle = 8 * (edge.corners()[12 * wall] + edge.corners()[12 * wall + 3]);
            float share = Math.max(0, Math.min(1, (middle - 8) / 32));
            assertEquals(share, edge.along()[4 * wall], 0.02, "at " + middle);
        }
    }

    /** A coarse mesh on acrylic samples its tubes as closely as one with no backing: the edge costs them nothing. */
    @Test
    void theEdgeTakesNothingFromACoarseMeshsTubes() {
        Design design = Templates.HELLO.withBacking(Backing.NONE);
        int budget = MeshBudget.coarseBudget(TubeMesh.budget(design), TubeMesh.of(design).quads());
        int plain = TubeMesh.of(design, budget).layer(Layer.SOLID).count();
        int acrylic = TubeMesh.of(design.withBacking(Backing.ACRYLIC), budget + 2).layer(Layer.SOLID).count();
        // A few more or less, as crossing tubes bend otherwise in front of a panel.
        assertEquals(plain, acrylic, 0.05 * plain, "about as many quads of its tubes");
    }

    /** However crowded a design, its panel's edge keeps within its walls, traced in good time. */
    @Test
    void theFullestEdgeKeepsWithinItsWalls() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < 64; tube++) {
            int x = 6 + tube % 16 * 8;
            int y = 6 + tube / 16 * 11;
            tubes.add(Tube.open(PINK, List.of(Point.sharp(x, y), Point.sharp(x + 1, y + 1))));
        }
        Design most = Design.blank(8, 3).withTubes(tubes);
        AcrylicCut cut = AcrylicCut.of(most, AcrylicPanel.MARGIN, AcrylicPanel.STEP);
        long start = System.nanoTime();
        List<float[]> loops = AcrylicEdge.loops(cut, 0.05F);
        long millis = (System.nanoTime() - start) / 1_000_000;
        int walls = loops.stream().mapToInt(loop -> loop.length / 2).sum();
        System.out.println(loops.size() + " loops, " + walls + " walls, " + millis + " ms; Hello's "
            + edge(Templates.HELLO).count() + ", Cocktails' " + edge(Templates.COCKTAILS).count());
        assertTrue(walls > 0 && walls <= AcrylicEdge.MOST_WALLS, walls + " walls");
        assertTrue(millis < 2000, millis + " ms");
    }
}
