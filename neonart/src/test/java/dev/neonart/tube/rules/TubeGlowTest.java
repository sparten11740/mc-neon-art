package dev.neonart.tube.rules;

import static dev.neonart.tube.rules.TubeMeshFixtures.BLUE;
import static dev.neonart.tube.rules.TubeMeshFixtures.PINK;
import static dev.neonart.tube.rules.TubeMeshFixtures.PX;
import static dev.neonart.tube.rules.TubeMeshFixtures.assertEveryGlowFacesOut;
import static dev.neonart.tube.rules.TubeMeshFixtures.corner;
import static dev.neonart.tube.rules.TubeMeshFixtures.dot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.EffectSteps;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * A sign's glow on the wall: no spikes at a sharp tip, no folds inside a tight ring, held once or as pictures where
 * tubes are lit alike, fading to nothing at its reach and adding up without going solid.
 */
class TubeGlowTest {
    // Each corner of one of the glow's cells as opaque as the picture's point there; one.
    private static int assertCellOnPicture(Quads glow, int quad, Picture picture) {
        for (int corner = 0; corner < 4; corner++) {
            float[] at = corner(glow, quad, corner);
            int i = Math.round((at[0] / PX - picture.left()) / picture.step());
            int j = Math.round((at[1] / PX - picture.bottom()) / picture.step());
            assertEquals(glow.colors()[4 * quad + corner] >>> 24, picture.alphaAt(i, j), "cell " + quad);
            assertEquals(picture.at() * PX, at[2], 1e-6F);
        }
        return 1;
    }

    // The glow's cells of two tubes 4 pixels apart, lit with an effect, the first pink and the second in a color.
    private static int glowCells(Effect effect, int color) {
        return glowCells(effect, color, Timing.NONE, Timing.NONE);
    }

    // As above, the first tube with one timing and the second with another.
    private static int glowCells(Effect effect, int color, Timing first, Timing second) {
        Tube low = new Tube(List.of(Point.sharp(4, 6), Point.sharp(28, 6)), false, PINK, Thickness.REGULAR, effect,
            first);
        Tube high = new Tube(List.of(Point.sharp(4, 10), Point.sharp(28, 10)), false, color, Thickness.REGULAR, effect,
            second);
        return TubeMesh.of(Design.blank(2, 1).withTube(low).withTube(high)).layer(Layer.GLOW).count();
    }

    /** How far a point lies from a closed polyline through points, in pixels. */
    private static float toLoop(float x, float y, List<Point> points) {
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            Point a = points.get(i);
            Point b = points.get((i + 1) % points.size());
            float dx = b.x() - a.x();
            float dy = b.y() - a.y();
            float t = Math.max(0, Math.min(1, ((x - a.x()) * dx + (y - a.y()) * dy) / (dx * dx + dy * dy)));
            nearest = Math.min(nearest, (float) Math.hypot(x - (a.x() + t * dx), y - (a.y() + t * dy)));
        }
        return nearest;
    }

    /**
     * A star's glow rounds off at its tips: no cell of it reaches farther from the star's tube than its reach and a
     * cell's diagonal, where a glow drawn out along each corner's miter would throw a spike off each tip.
     */
    @Test
    void aSharpTipsGlowDoesNotSpike() {
        Tube star = Shapes.filled(Shape.STAR, Shapes.centered(Shape.STAR, 48, 28), 0xFFE81A, Thickness.REGULAR).get(0);
        Quads glow = TubeMesh.of(Design.blank(3, 2).withTube(star)).layer(Layer.GLOW);
        float reach = star.thickness().pixels() / 2 + TubeLook.GLOW + (float) Math.sqrt(2) + 1e-3F;
        for (int quad = 0; quad < glow.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                float[] at = corner(glow, quad, corner);
                float away = toLoop(at[0] / PX, at[1] / PX, star.points());
                assertTrue(away <= reach, "glow quad " + quad + " reaches " + away + " px off the star");
            }
        }
    }

    /** A small ring, a dot or a letter's bowl, tighter than its glow reaches: none of its glow folds over. */
    @Test
    void theGlowInsideATightRingDoesNotFoldOver() {
        for (int radius = 2; radius <= 6; radius++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * i / 4;
                points.add(Point.smooth(16 + (int) Math.round(radius * Math.cos(angle)),
                    16 + (int) Math.round(radius * Math.sin(angle))));
            }
            for (Thickness thickness : Thickness.values()) {
                Tube ring = new Tube(Tube.withoutRepeats(points, true), true, PINK, thickness, Effect.STEADY,
                    Timing.NONE);
                assertEveryGlowFacesOut(TubeMesh.of(Design.blank(2, 2).withTube(ring)), "a " + thickness
                    + " ring of radius " + radius + ": ");
            }
        }
        Tube s = new Tube(List.of(Point.sharp(20, 4), Point.smooth(8, 6), Point.smooth(10, 14), Point.smooth(20, 18),
            Point.smooth(22, 26), Point.sharp(10, 28)), false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
        assertEveryGlowFacesOut(TubeMesh.of(Design.blank(2, 2).withTube(s)), "an S: ");
    }

    /**
     * Where no tube's glow is a picture in the frame's pass, as where every tube chases, its cells drawn as quads are
     * its glow, held and counted once; its halo's picture, drawn in steps, with each step and how far along its tube
     * each point lies.
     */
    @Test
    void aGlowWithoutPicturesIsHeldOnce() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4),
            Point.sharp(28, 4))).withEffect(Effect.CHASE)));
        assertEquals(List.of(), mesh.pictures());
        assertSame(mesh.layer(Layer.GLOW), mesh.glowCells());
        Picture chasing = mesh.halo().pictures().getFirst();
        assertEquals(mesh.quads() * 84L + mesh.layer(Layer.GLASS).count() * 4L * Integer.BYTES + 4
            + chasing.across() * chasing.up() * (1 + EffectSteps.CHASE_STEPS + Float.BYTES), mesh.bytes());
    }

    /**
     * The glow of tubes lit alike in one color is one picture, its points' alphas those of its cells' corners, and is
     * left out of the cells drawn as quads; a chasing tube's glow, lit along it, stays cells.
     */
    @Test
    void tubesLitAlikeGlowAsAPictureAndAChasingOneAsCells() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))).withTube(Tube.open(PINK, List.of(Point.sharp(4, 12), Point.sharp(28, 12))))
            .withTube(Tube.open(BLUE, List.of(Point.sharp(4, 4), Point.sharp(28, 4))).withEffect(Effect.CHASE)));
        assertEquals(1, mesh.pictures().size(), "the two steady pink tubes' one picture");
        Picture picture = mesh.pictures().getFirst();
        assertEquals(0, picture.tube());
        assertEquals(PINK & 0xFFFFFF, picture.color());
        Quads glow = mesh.layer(Layer.GLOW);
        Quads cells = mesh.glowCells();
        assertTrue(cells.count() > 0 && IntStream.range(0, cells.count()).allMatch(quad -> cells.tubes()[quad] == 2),
            "only the chasing tube's glow drawn as cells");
        assertEquals(glow.count(), cells.count() + IntStream.range(0, glow.count())
            .filter(quad -> glow.tubes()[quad] == 0).count(), "every cell either the picture's or drawn as one");
        int matched = 0;
        for (int quad = 0; quad < glow.count(); quad++) {
            matched += glow.tubes()[quad] == 0 ? assertCellOnPicture(glow, quad, picture) : 0;
        }
        assertTrue(matched > 0);
    }

    /**
     * A tube's glow fades to nothing at its reach, round its ends as along its sides: its corners that far out from its
     * axis or farther clear, so no edge shows where it stops, and those 3 pixels inside it still lit.
     */
    @Test
    void aTubesGlowFadesToNothingAtItsReach() {
        TubeMesh mesh = TubeMesh.of(Design.blank(4, 2).withTube(Tube.open(PINK, List.of(Point.sharp(16, 16),
            Point.sharp(48, 16)))));
        Quads glow = mesh.layer(Layer.GLOW);
        float reach = (Thickness.REGULAR.pixels() / 2 + TubeLook.GLOW) / Limits.PIXELS;
        int clear = 0;
        int lit = 0;
        for (int corner = 0; corner < 4 * glow.count(); corner++) {
            float x = glow.corners()[3 * corner];
            float y = glow.corners()[3 * corner + 1];
            double out = Math.hypot(x - Math.max(1, Math.min(3, x)), y - 1);
            boolean shows = glow.colors()[corner] >>> 24 > 0;
            assertTrue(out < reach || !shows, "corner " + corner + ", " + out + " blocks out");
            assertTrue(out > reach - 3 * PX || shows, "corner " + corner + ", " + out + " blocks out");
            clear += out >= reach ? 1 : 0;
            lit += out < reach - 3 * PX && x < 1 ? 1 : 0;
        }
        assertTrue(clear > 0 && lit > 0, "corners past its reach and lit round its end");
    }

    /**
     * Inside a ring tighter than its glow's reach, the light from all round it adds up, so its middle glows more than
     * a straight tube's glow as far out, but never solid: at most {@code 0.8} opaque, even inside a bold dot, its
     * color kept.
     */
    @Test
    void insideATightRingItsGlowAddsUpWithoutGoingSolid() {
        Tube ring = new Tube(List.of(Point.smooth(4, 8), Point.smooth(8, 12), Point.smooth(12, 8), Point.smooth(8, 4)),
            true, PINK, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
        Quads glow = TubeMesh.of(Design.blank(1, 1).withTube(ring)).layer(Layer.GLOW);
        int middle = IntStream.range(0, glow.count()).filter(quad -> corner(glow, quad, 0)[0] == 0.5F
            && corner(glow, quad, 0)[1] == 0.5F).findFirst().orElseThrow();
        float straight = TubeLook.glow(4 - Thickness.REGULAR.pixels() / 2);
        assertTrue(glow.colors()[4 * middle] >>> 24 > 2 * 0xFF * straight, "the middle lit from all round");
        Tube dot = new Tube(List.of(Point.smooth(6, 8), Point.smooth(8, 10), Point.smooth(10, 8), Point.smooth(8, 6)),
            true, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE);
        for (Tube each : List.of(ring, dot)) {
            int[] colors = TubeMesh.of(Design.blank(1, 1).withTube(each)).layer(Layer.GLOW).colors();
            assertTrue(Arrays.stream(colors).allMatch(argb -> argb >>> 24 <= Math.round(0.8F * 0xFF)), "not solid");
            assertTrue(Arrays.stream(colors).allMatch(argb -> (argb & 0xFFFFFF) == PINK), "pink throughout");
        }
    }

    /**
     * Tubes lit alike in one color, steady, blinking or pulsing, glow as one: in as many cells as steady ones. Tubes
     * each lit their own way, flickering, glow apart, as do tubes blinking in two colors.
     */
    @Test
    void tubesLitAlikeInOneColorGlowAsOneAndOthersApart() {
        int steady = glowCells(Effect.STEADY, PINK);
        assertEquals(steady, glowCells(Effect.BLINK, PINK), "blinking");
        assertEquals(steady, glowCells(Effect.PULSE, PINK), "pulsing");
        assertTrue(glowCells(Effect.FLICKER, PINK) > steady * 3 / 2, "flickering, apart");
        assertTrue(glowCells(Effect.BLINK, BLUE) > steady * 3 / 2, "blinking pink and blue, apart");
        Timing half = new Timing(Timing.STEPS / 2, Speed.NORMAL);
        assertTrue(glowCells(Effect.BLINK, PINK, Timing.NONE, half) > steady * 3 / 2, "blinking half a cycle apart");
        assertEquals(steady, glowCells(Effect.BLINK, PINK, half, half), "blinking, both set back alike");
        assertEquals(steady, glowCells(Effect.STEADY, PINK, Timing.NONE, half), "steady, its timing showing nothing");
    }
}
