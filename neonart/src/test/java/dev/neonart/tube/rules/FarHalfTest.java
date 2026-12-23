package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh.Detail;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * The far half of tubes with no board behind them, drawn mirrored through their axis: whole with the near half where
 * tubes cross, each tube clear of the other from both sides, and none in an acrylic panel. A tube along the sign is
 * crossed at the middle of both by one up it, in front.
 */
class FarHalfTest {
    /** Two tubes crossing, one under the other, each so thick, on a backing. */
    private record Crossed(Backing backing, Thickness under, Thickness over) {
        TubeMesh mesh() {
            return TubeMesh.of(crossed(backing, under, over));
        }
    }

    // Every pair of thicknesses crossing, on a backing.
    private static List<Crossed> pairs(Backing backing) {
        return Arrays.stream(Thickness.values()).flatMap(under -> Arrays.stream(Thickness.values())
            .map(over -> new Crossed(backing, under, over))).toList();
    }

    private static Design crossed(Backing backing, Thickness under, Thickness over) {
        return Design.blank(2, 1).withBacking(backing).withTubes(List.of(
            tube(0xFF2D95, under, Point.sharp(4, 8), Point.sharp(28, 8)),
            tube(0xFFE81A, over, Point.sharp(16, 2), Point.sharp(16, 14))));
    }

    private static Tube tube(int color, Thickness thickness, Point from, Point to) {
        return new Tube(List.of(from, to), false, color, thickness, Effect.STEADY, Timing.NONE);
    }

    /** At the crossing the tube in front lies before the other, seen from the front and, its far half, from behind. */
    @Test
    void eachTubeClearsTheOtherFromBothSides() {
        for (Backing backing : List.of(Backing.ACRYLIC, Backing.NONE)) {
            for (Crossed pair : pairs(backing)) {
                TubeMesh mesh = pair.mesh();
                assertTrue(least(near(mesh, 1)) > most(near(mesh, 0)), pair + ", from the front");
                assertTrue(least(far(mesh, 1)) > most(far(mesh, 0)), pair + ", from behind");
            }
        }
    }

    /** Neither half of a crossing tube dips into the acrylic panel behind it, seen from behind through the panel. */
    @Test
    void noTubeDipsIntoItsAcrylicPanel() {
        for (Crossed pair : pairs(Backing.ACRYLIC)) {
            TubeMesh mesh = pair.mesh();
            float deepest = Math.min(least(far(mesh, 0)), least(far(mesh, 1)));
            assertTrue(deepest >= TubeMesh.BOARD - 1e-4F, pair + " reaches " + deepest + ", its panel's face at "
                + TubeMesh.BOARD);
        }
    }

    /** The far half is the near half's own quads where no tube bends, or a board hides it; else only its corners. */
    @Test
    void theFarHalfIsHeldOnlyWhereItDiffers() {
        Design straight = Design.blank(2, 1).withTube(tube(0xFF2D95, Thickness.REGULAR, Point.sharp(4, 8),
            Point.sharp(28, 8)));
        for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
            TubeMesh plain = TubeMesh.of(straight);
            assertSame(plain.layer(layer), plain.farHalf(layer), layer + " of a straight tube");
            TubeMesh boarded = TubeMesh.of(crossed(Backing.BOARD, Thickness.REGULAR, Thickness.REGULAR));
            assertSame(boarded.layer(layer), boarded.farHalf(layer), layer + " on a board");
            for (Detail detail : Detail.values()) {
                Design design = crossed(Backing.NONE, Thickness.REGULAR, Thickness.REGULAR);
                TubeMesh mesh = TubeMesh.of(design, TubeMesh.budget(design), detail);
                assertEquals(mesh.layer(layer).corners().length, mesh.farHalf(layer).corners().length,
                    detail + " " + layer);
                assertSame(mesh.layer(layer).colors(), mesh.farHalf(layer).colors(), detail + " " + layer);
            }
        }
        TubeMesh mesh = TubeMesh.of(crossed(Backing.NONE, Thickness.REGULAR, Thickness.REGULAR));
        int tubes = mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
        int pictures = mesh.pictures().stream().mapToInt((Picture each) -> each.across() * each.up()).sum();
        assertEquals((mesh.quads() + mesh.glowCells().count()) * 84L + mesh.layer(Layer.GLASS).count() * 16L
            + 2 * 4 + pictures + tubes * 48L, mesh.bytes(), "the far half's corners counted");
    }

    // How far off the wall a tube's near half's glass and core lie at the crossing, corner by corner, in pixels.
    private static float[] near(TubeMesh mesh, int tube) {
        return depths(mesh.layer(Layer.GLASS), mesh.layer(Layer.SOLID), tube, false);
    }

    // The same of its far half, as the frame mirrored through the tubes' axis draws it.
    private static float[] far(TubeMesh mesh, int tube) {
        return depths(mesh.farHalf(Layer.GLASS), mesh.farHalf(Layer.SOLID), tube, true);
    }

    private static float[] depths(Quads glass, Quads core, int tube, boolean mirrored) {
        List<Float> depths = new ArrayList<>();
        for (Quads quads : List.of(glass, core)) {
            IntStream.range(0, 4 * quads.count())
                .filter(corner -> quads.tubes()[corner / 4] == tube && atTheMiddle(quads, corner / 4))
                .mapToObj(corner -> quads.corners()[3 * corner + 2] * 16)
                .forEach(z -> depths.add(mirrored ? 2 * TubeMesh.AXIS - z : z));
        }
        float[] found = new float[depths.size()];
        for (int i = 0; i < found.length; i++) {
            found[i] = depths.get(i);
        }
        assertTrue(found.length > 0, "tube " + tube + " at the crossing");
        return found;
    }

    // Whether a quad reaches the middle of its tube, where the other crosses it.
    private static boolean atTheMiddle(Quads quads, int quad) {
        float least = 1;
        float most = 0;
        for (int corner = 4 * quad; corner < 4 * quad + 4; corner++) {
            least = Math.min(least, quads.along()[corner]);
            most = Math.max(most, quads.along()[corner]);
        }
        return least <= 0.5F + 1e-4F && most >= 0.5F - 1e-4F;
    }

    private static float least(float[] depths) {
        float least = Float.MAX_VALUE;
        for (float depth : depths) {
            least = Math.min(least, depth);
        }
        return least;
    }

    private static float most(float[] depths) {
        float most = -Float.MAX_VALUE;
        for (float depth : depths) {
            most = Math.max(most, depth);
        }
        return most;
    }
}
