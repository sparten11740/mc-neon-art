package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Plane;
import dev.neonart.sign.client.SignDrawing.Held;
import dev.neonart.sign.rules.Mount;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/** The glass placed once for its depth under a halo: where it lies, and kept. */
class GlassShellTest {
    // Where the anchor's block lies from the camera, each way, as from a camera far out in the world.
    private static final float DX = -1234.25F;
    private static final float DY = 7.5F;
    private static final float DZ = 873.75F;

    /**
     * Each way a sign is held, on a wall or hung, on a board or bare (hung bare, its two frames mirror), lying each
     * way and facing each way: every template's glass placed once writes the corners its glass alone is drawn at, in
     * the same order, so in the same winding.
     */
    @Test
    void theGlassPlacedOnceLiesWhereItsColorIsDrawn() {
        for (Design design : Templates.ALL) {
            TubeMesh mesh = TubeMesh.of(design);
            for (Held held : ways(design)) {
                assertPlacedWhereDrawn(mesh, held, "template " + Templates.ALL.indexOf(design) + " " + held);
            }
        }
    }

    // Each way a design can be held: upright, on the floor or the ceiling, facing each way, on a wall or hung, on a
    // board or bare.
    private static List<Held> ways(Design design) {
        List<Held> ways = new ArrayList<>();
        for (Plane plane : Plane.values()) {
            for (Direction facing : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                Lie lie = new Lie(facing, plane);
                ways.add(held(lie, Mount.WALL, design.width(), design.height(), Backing.BOARD));
                ways.add(held(lie, Mount.WALL, design.width(), design.height(), Backing.NONE));
                ways.add(held(lie, Mount.HANGING, design.width(), design.height(), Backing.BOARD));
                ways.add(held(lie, Mount.HANGING, design.width(), design.height(), Backing.NONE));
            }
        }
        return ways;
    }

    // Asserts a mesh's glass held so, placed once, writes the corners its glass alone is drawn at, in the same order.
    private static void assertPlacedWhereDrawn(TubeMesh mesh, Held held, String what) {
        List<Corner> drawn = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(drawn), new Matrix4f().translation(DX, DY, DZ), held, mesh, true,
            Brightness.STEADY, false);
        if (held.open()) {
            SignDrawing.drawOpenGlass(Corner.recording(drawn), new Matrix4f().translation(DX, DY, DZ), held, mesh,
                Brightness.STEADY);
        }
        List<Corner> placed = new ArrayList<>();
        GlassShell.place(mesh, held).draw(Corner.recording(placed), DX, DY, DZ);
        assertEquals(drawn.size(), placed.size(), what);
        assertEquals(SignDrawing.frames(new Matrix4f(), held).size() * mesh.layer(Layer.GLASS).count() * 4,
            placed.size(), what);
        for (int i = 0; i < drawn.size(); i++) {
            assertEquals(0, drawn.get(i).at().distance(placed.get(i).at()), 2e-3, what + " corner " + i);
        }
    }

    /** A mesh's glass is placed once for each way of holding it, and again for another way, its bytes counted. */
    @Test
    void theGlassIsPlacedOnceForEachWayOfHoldingIt() {
        Design design = Templates.ALL.get(0);
        TubeMesh mesh = TubeMesh.of(design);
        Held wall = held(Lie.upright(Direction.NORTH), Mount.WALL, design.width(), design.height(), Backing.BOARD);
        Held hung = held(Lie.upright(Direction.NORTH), Mount.HANGING, design.width(), design.height(), Backing.NONE);
        GlassShell.nextFrame();
        assertSame(GlassShell.of(mesh, wall), GlassShell.of(mesh, wall));
        assertSame(GlassShell.of(mesh, wall), GlassShell.of(mesh,
            held(Lie.upright(Direction.NORTH), Mount.WALL, design.width(), design.height(), Backing.BOARD)));
        GlassShell.nextFrame();
        assertNotSame(GlassShell.of(mesh, wall), GlassShell.of(mesh, hung));
        GlassShell.nextFrame();
        assertNotSame(GlassShell.of(mesh, wall), GlassShell.of(TubeMesh.of(design), wall));
        GlassShell bare = GlassShell.of(mesh, hung);
        assertEquals(2 * 48L * mesh.layer(Layer.GLASS).count(), bare.size(), "hung bare: two frames");
        assertTrue(GlassShell.bytes() >= GlassShell.of(mesh, wall).size() + bare.size(), "both counted");
    }

    /**
     * A frame places glass while it has placed fewer quads than it may, each sign's whole, the next frame the rest:
     * signs of the first template's glass, so many as reach the most, then one more the frame after.
     */
    @Test
    void aFramePlacesSoMuchGlassAndTheNextTheRest() {
        Design design = Templates.ALL.get(0);
        Held wall = held(Lie.upright(Direction.NORTH), Mount.WALL, design.width(), design.height(), Backing.BOARD);
        int each = TubeMesh.of(design).layer(Layer.GLASS).count();
        int fit = (GlassShell.PLACED_A_FRAME + each - 1) / each;
        List<TubeMesh> meshes = IntStream.range(0, fit + 2).mapToObj(any -> TubeMesh.of(design)).toList();
        GlassShell.nextFrame();
        long placed = meshes.stream().filter(mesh -> GlassShell.of(mesh, wall) != null).count();
        assertEquals(fit, placed, each + " glass quads a sign");
        assertNull(GlassShell.of(meshes.get(fit), wall), "the frame has placed as much as it may");
        GlassShell.nextFrame();
        assertNotNull(GlassShell.of(meshes.get(fit), wall), "placed the frame after");
        assertNotNull(GlassShell.of(meshes.get(0), wall), "kept");
    }

    // How a sign is held, by no metal.
    private static Held held(Lie lie, Mount mount, int width, int height, Backing backing) {
        return new Held(lie, mount, width, height, backing, List.of());
    }
}
