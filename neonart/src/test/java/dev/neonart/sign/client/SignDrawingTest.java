package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.client.OverLight;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Plane;
import dev.neonart.sign.client.SignDrawing.CellLights;
import dev.neonart.sign.client.SignDrawing.Held;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.MountParts;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.light.rules.HaloRegions;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignSpace;
import dev.neonart.tube.rules.TubeLook;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.AcrylicPanel;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A sign's frame turns its own space to the wall it hangs on: its x to its right as the player faces it, its y up, its
 * z out from the wall, its anchor cell's lower left corner where the block's is, and by a turn alone, never a mirror,
 * so the solid layer's quads, which the game culls by their winding, still face out.
 */
class SignDrawingTest {
    /** Full brightness as a vertex's light: block and sky light both 15. */
    private static final int FULL_BRIGHT = 0xF000F0;

    @Test
    void aSignsSpaceTurnsToTheWayItLies() {
        for (Lie lie : lies()) {
            Matrix4f frame = SignDrawing.frame(new Matrix4f(), lie);
            Direction right = lie.right();
            Direction up = lie.up();
            Direction out = lie.out();
            assertAlong(frame, new Vector3f(1, 0, 0), right.getStepX(), right.getStepY(), right.getStepZ(),
                lie + "'s right");
            assertAlong(frame, new Vector3f(0, 1, 0), up.getStepX(), up.getStepY(), up.getStepZ(), lie + "'s up");
            assertAlong(frame, new Vector3f(0, 0, 1), out.getStepX(), out.getStepY(), out.getStepZ(), lie + "'s out");
            assertEquals(1, frame.determinant(), 1e-5, lie + " mirrors");
        }
    }

    @Test
    void aSignsCornerStaysInItsAnchorsBlock() {
        for (Lie lie : lies()) {
            Vector3f middle = SignDrawing.frame(new Matrix4f(), lie).transformPosition(new Vector3f(0.5F, 0.5F, 0.5F));
            assertEquals(0.5F, middle.x, 1e-5, lie + " moves the block's middle");
            assertEquals(0.5F, middle.y, 1e-5, lie + " moves the block's middle");
            assertEquals(0.5F, middle.z, 1e-5, lie + " moves the block's middle");
        }
    }

    // Every way a sign lies: each of the four facings on each plane.
    private static List<Lie> lies() {
        List<Lie> lies = new ArrayList<>();
        for (Plane plane : Plane.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                lies.add(new Lie(facing, plane));
            }
        }
        return lies;
    }

    /** The renderer places a sign's corners where SignSpace says they are in the world, its anchor anywhere. */
    @Test
    void aSignIsDrawnWhereItsSpaceLiesInTheWorld() {
        BlockPos anchor = new BlockPos(-37, 64, 1021);
        for (Lie lie : lies()) {
            Matrix4f frame = SignDrawing.frame(new Matrix4f().translation(anchor.getX(), anchor.getY(),
                anchor.getZ()), lie);
            for (float[] point : new float[][] {{0, 0, 0}, {3, 2, 0.1F}, {1.25F, 0.5F, 0.09375F}}) {
                Vector3f drawn = frame.transformPosition(new Vector3f(point[0], point[1], point[2]));
                Vec3 lit = SignSpace.inWorld(anchor, lie, point[0], point[1], point[2]);
                assertEquals(lit.x, drawn.x, 1e-3, lie + " x");
                assertEquals(lit.y, drawn.y, 1e-3, lie + " y");
                assertEquals(lit.z, drawn.z, 1e-3, lie + " z");
            }
        }
    }

    /**
     * A free sign on a board is drawn twice, back to back in its blocks' middle, the back turned half round about the
     * sign's upright middle, never mirrored: a point at its left, out from its wall, lands at its right, as far behind.
     */
    @Test
    void aFreeSignIsDrawnBackToBackInItsBlocksMiddle() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Lie lie = Lie.upright(facing);
            Matrix4f own = SignDrawing.frame(new Matrix4f(), lie);
            assertEquals(List.of(own), SignDrawing.frames(new Matrix4f(), held(lie, Mount.WALL, 3, 2, Backing.BOARD)));
            List<Matrix4f> frames = SignDrawing.frames(new Matrix4f(), held(lie, Mount.HANGING, 3, 2, Backing.BOARD));
            assertEquals(2, frames.size());
            Vector3f front = frames.get(0).transformPosition(new Vector3f(0, 1, 0.1F));
            Vector3f back = frames.get(1).transformPosition(new Vector3f(0, 1, 0.1F));
            assertWhere(own, front, 0, 1, 0.6F, facing + "'s front");
            assertWhere(own, back, 3, 1, 0.4F, facing + "'s back");
            assertEquals(1, frames.get(1).determinant(), 1e-5, facing + "'s back mirrors");
        }
    }

    /**
     * A free sign with no board is its tubes alone in the open, their axis in its blocks' middle: drawn in two frames
     * mirrored through it, every core's quad facing out from the middle on its side, so the cores are whole and the
     * game, culling by winding, keeps each seen from its side; read from behind the other way round, as glass is. No
     * glow, as nothing stands behind the tubes, nor halos.
     */
    @Test
    void aFreeSignWithNoBoardIsItsTubesWholeInTheOpen() {
        Held held = held(Lie.upright(Direction.SOUTH), Mount.HANGING, 2, 1, Backing.NONE);
        Matrix4f own = SignDrawing.frame(new Matrix4f(), Lie.upright(Direction.SOUTH));
        List<Matrix4f> frames = SignDrawing.frames(new Matrix4f(), held);
        float axis = TubeMesh.AXIS / 16;
        assertWhere(own, frames.get(0).transformPosition(new Vector3f(1, 0.5F, axis + 0.05F)), 1, 0.5F, 0.55F, "front");
        assertWhere(own, frames.get(1).transformPosition(new Vector3f(1, 0.5F, axis + 0.05F)), 1, 0.5F, 0.45F, "back");
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        int[] sides = new int[2];
        for (Matrix4f frame : frames) {
            List<Corner> solid = new ArrayList<>();
            SignDrawing.drawSolid(Corner.recording(solid), frame, mesh, CellLights.all(1, 1, FULL_BRIGHT),
                Brightness.STEADY);
            for (int quad = 0; quad < solid.size() / 4; quad++) {
                Vector3f[] in = inOwn(own, solid.subList(4 * quad, 4 * quad + 4));
                Vector3f normal = new Vector3f(in[1]).sub(in[0]).cross(new Vector3f(in[2]).sub(in[0]));
                boolean out = new Vector3f(in[0]).add(in[1]).add(in[2]).add(in[3]).z / 4 > 0.5F;
                sides[out ? 0 : 1] += Math.abs(normal.z) > 1e-6 ? 1 : 0;
                assertTrue(Math.abs(normal.z) < 1e-6 || normal.z > 0 == out, "core quad " + quad + " faces in");
            }
        }
        assertTrue(sides[0] > 0 && sides[0] == sides[1], "halves of the cores: " + Arrays.toString(sides));
        assertFalse(held.glows(), "glowing on nothing");
        assertTrue(held(Lie.upright(Direction.SOUTH), Mount.HANGING, 2, 1, Backing.BOARD).glows(), "on a board");
        assertTrue(held(Lie.upright(Direction.SOUTH), Mount.WALL, 2, 1, Backing.NONE).glows(), "on its wall");
    }

    /**
     * Where two tubes cross on a free sign with no board, on acrylic or on none, the second frame draws the far half
     * bent as the near half is: each quad behind its near one by a tube's width at most, not bent the other way.
     */
    @Test
    void crossingTubesStayWholeOnAFreeSignWithNoBoard() {
        Design crossed = Design.blank(2, 1).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8))),
            Tube.open(0xFFE81A, List.of(Point.sharp(16, 2), Point.sharp(16, 14)))));
        float width = crossed.tubes().get(0).thickness().pixels() / 16;
        for (Backing backing : List.of(Backing.ACRYLIC, Backing.NONE)) {
            TubeMesh mesh = TubeMesh.of(crossed.withBacking(backing));
            List<Matrix4f> frames = SignDrawing.frames(new Matrix4f(),
                held(Lie.upright(Direction.SOUTH), Mount.HANGING, 2, 1, backing));
            float[] near = tubeDepths(mesh, frames.get(0));
            float[] far = tubeDepths(mesh, frames.get(1));
            for (int quad = 0; quad < near.length; quad++) {
                float apart = near[quad] - far[quad];
                assertTrue(apart > -1e-5F && apart < width + 1e-5F, backing + ": far quad " + quad + " lies " + apart
                    + " behind its near one, of a tube " + width + " wide");
            }
        }
    }

    /**
     * An open sign's glass is drawn apart from its other see-through layers, both halves of each tube, for a render
     * type that writes depth; one with a wall or a board behind it has its glass among them.
     */
    @Test
    void anOpenSignsGlassIsDrawnApart() {
        Lie lie = Lie.upright(Direction.SOUTH);
        for (Backing backing : Backing.values()) {
            Design design = Templates.ARROW.withBacking(backing);
            TubeMesh mesh = TubeMesh.of(design);
            int glass = mesh.layer(Layer.GLASS).count();
            Held wall = held(lie, Mount.WALL, design.width(), design.height(), backing);
            Held free = held(lie, Mount.HANGING, design.width(), design.height(), backing);
            assertFalse(wall.open(), "its wall behind it");
            assertEquals(backing != Backing.BOARD, free.open(), "open behind but on a board: " + backing);
            int edge = mesh.panelEdge().count();
            assertEquals(edge + glass, seeThrough(wall, mesh, Brightness.STEADY), "on a wall, " + backing);
            assertEquals(edge + (free.open() ? 0 : 2 * glass), seeThrough(free, mesh, Brightness.STEADY),
                "hanging, " + backing);
            assertEquals(glass, seeThrough(wall, mesh, Brightness.DARK), "no panel's edge while dark, " + backing);
            List<Corner> apart = new ArrayList<>();
            SignDrawing.drawOpenGlass(Corner.recording(apart), new Matrix4f(), free, mesh, Brightness.STEADY);
            assertEquals(2 * glass, apart.size() / 4, "both halves, " + backing);
        }
    }

    // How many quads a sign's see-through layers are drawn with, its glow left out.
    private static int seeThrough(Held held, TubeMesh mesh, Brightness lit) {
        List<Corner> drawn = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(drawn), new Matrix4f(), held, mesh, true, lit, false);
        return drawn.size() / 4;
    }

    // How far out the middle of each quad of a mesh's cores and then its glass lies, drawn in a frame, in blocks.
    private static float[] tubeDepths(TubeMesh mesh, Matrix4f frame) {
        List<Corner> drawn = new ArrayList<>();
        SignDrawing.drawSolid(Corner.recording(drawn), frame, mesh, CellLights.all(1, 1, FULL_BRIGHT),
            Brightness.STEADY);
        List<Corner> seeThrough = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(seeThrough), frame, mesh, true, Brightness.STEADY);
        // A panel's edge, drawn before the glass in the frame that draws the panel, left out.
        int edge = SignDrawing.mirrors(frame) ? 0 : 4 * mesh.panelEdge().count();
        drawn.addAll(seeThrough.subList(edge, seeThrough.size()));
        Matrix4f own = SignDrawing.frame(new Matrix4f(), Lie.upright(Direction.SOUTH));
        float[] depths = new float[drawn.size() / 4];
        for (int quad = 0; quad < depths.length; quad++) {
            for (Vector3f corner : inOwn(own, drawn.subList(4 * quad, 4 * quad + 4))) {
                depths[quad] += corner.z / 4;
            }
        }
        return depths;
    }

    /**
     * An acrylic sign's panel stands off its wall on stand-offs; free, the panel lies in the blocks' middle, the first
     * frame drawing it, its tubes' near half and their glow on it, the second, mirrored through their axis, only their
     * far half.
     */
    @Test
    void anAcrylicSignStandsOffItsWallOrHoldsItsPanelInTheMiddle() {
        Lie lie = Lie.upright(Direction.SOUTH);
        Matrix4f own = SignDrawing.frame(new Matrix4f(), lie);
        List<Matrix4f> wall = SignDrawing.frames(new Matrix4f(), held(lie, Mount.WALL, 2, 1, Backing.ACRYLIC));
        assertEquals(1, wall.size());
        assertWhere(own, wall.get(0).transformPosition(new Vector3f(1, 0.5F, 0)), 1, 0.5F,
            MountParts.STANDOFF / 16, "the panel's back on its stand-offs");
        Held free = held(lie, Mount.HANGING, 2, 1, Backing.ACRYLIC);
        List<Matrix4f> frames = SignDrawing.frames(new Matrix4f(), free);
        float back = 0.5F - (TubeMesh.BOARD - AcrylicPanel.DEPTH / 2) / 16;
        assertWhere(own, frames.get(0).transformPosition(new Vector3f(1, 0.5F, 0)), 1, 0.5F, back, "the panel");
        float axis = TubeMesh.AXIS / 16;
        assertWhere(own, frames.get(1).transformPosition(new Vector3f(1, 0.5F, axis)), 1, 0.5F, back + axis,
            "the far halves' axis on the near halves'");
        assertTrue(frames.get(1).determinant() < 0, "mirrored");
        assertTrue(free.glows() && free.glowsIn(0) && !free.glowsIn(1), "glowing on the panel, once");
    }

    // A quad's four corners drawn, in a sign's own space, its frame given.
    private static Vector3f[] inOwn(Matrix4f own, List<Corner> corners) {
        Matrix4f back = new Matrix4f(own).invert();
        return corners.stream().map(corner -> back.transformPosition(corner.at())).toArray(Vector3f[]::new);
    }

    /** The metal's faces are wound counterclockwise seen from outside, so the game, culling by winding, keeps them. */
    @Test
    void theMetalsFacesFaceOut() {
        Box box = new Box(0.1F, 0.2F, 0.3F, 0.5F, 0.7F, 0.6F, MountParts.IRON);
        float[] faces = SignDrawing.boxFaces(box);
        Vector3f middle = new Vector3f(0.3F, 0.45F, 0.45F);
        assertEquals(6 * 4 * 3, faces.length);
        for (int face = 0; face < 6; face++) {
            Vector3f[] corners = new Vector3f[4];
            for (int corner = 0; corner < 4; corner++) {
                int at = 3 * (4 * face + corner);
                corners[corner] = new Vector3f(faces[at], faces[at + 1], faces[at + 2]);
            }
            Vector3f normal = new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[2]).sub(corners[0]));
            Vector3f out = new Vector3f(corners[0]).add(corners[2]).mul(0.5F).sub(middle);
            assertTrue(normal.dot(out) > 0, "face " + face + " faces in");
        }
    }

    /** The back of a free sign meets its cells' light as seen from behind, each row the other way round. */
    @Test
    void theBackMeetsTheCellsLightMirrored() {
        CellLights lights = new CellLights(3, 2, new int[] {1, 2, 3, 4, 5, 6});
        assertEquals(List.of(3, 2, 1, 6, 5, 4), Arrays.stream(lights.mirrored().packed()).boxed().toList());
        assertEquals(3, lights.mirrored().at(0.5F, 0.5F));
    }

    // Where a point drawn lies in a sign's own space, its frame given.
    private static void assertWhere(Matrix4f own, Vector3f drawn, float x, float y, float z, String what) {
        Vector3f in = new Matrix4f(own).invert().transformPosition(new Vector3f(drawn));
        assertEquals(x, in.x, 1e-5, what + " x");
        assertEquals(y, in.y, 1e-5, what + " y");
        assertEquals(z, in.z, 1e-5, what + " z");
    }

    private static void assertAlong(Matrix4f frame, Vector3f way, int x, int y, int z, String what) {
        Vector3f turned = frame.transformDirection(way);
        assertEquals(x, turned.x, 1e-5, what);
        assertEquals(y, turned.y, 1e-5, what);
        assertEquals(z, turned.z, 1e-5, what);
    }
    /**
     * A layer written over a light renderer's light: each quad at its strength, its alpha scaled by it, those at none
     * left out, and none begun once the batch has no room.
     */
    @Test
    void aHaloIsWrittenAtEachQuadsStrengthWhileThereIsRoom() {
        Quads glow = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8))))).layer(Layer.GLOW);
        List<Integer> written = new ArrayList<>();
        assertTrue(SignDrawing.drawFaded(batch(Integer.MAX_VALUE, written), new Matrix4f(), glow,
            quad -> quad % 2 == 0 ? 0 : 0.5F, Brightness.STEADY), "room for all of it");
        assertEquals(4 * (glow.count() / 2), written.size(), "the odd quads only, four corners each");
        assertEquals(TubeLook.faded(glow.colors()[4], 0.5F), written.get(0), "the second quad's first corner");
        assertEquals(0x24FF2D95, TubeLook.faded(0x48FF2D95, 0.5F), "its alpha halved");
        written.clear();
        assertFalse(SignDrawing.drawFaded(batch(2, written), new Matrix4f(), glow, quad -> 1, Brightness.STEADY),
            "out of room");
        assertEquals(4 * 2, written.size(), "two whole quads, then none begun");
    }

    /**
     * A sign's board drawn cell by cell, each quad at the light the world gives the cell it lies in; its cores, glow
     * and glass at full brightness, whatever the world's light.
     */
    @Test
    void theBoardIsLitByEachCellsLightAndTheTubesAtFullBrightness() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withBacking(Backing.BOARD).withTube(Tube.open(0xFF2D95,
            List.of(Point.sharp(4, 8), Point.sharp(28, 8)))));
        int left = 0xA000A0;
        int right = 0x500050;
        List<Corner> solid = new ArrayList<>();
        SignDrawing.drawSolid(Corner.recording(solid), new Matrix4f(), mesh,
            new CellLights(2, 1, new int[] {left, right}), Brightness.STEADY);
        int board = mesh.layer(Layer.BOARD).count();
        assertEquals(4 * (board + mesh.layer(Layer.SOLID).count()), solid.size());
        for (int quad = 0; quad < board; quad++) {
            List<Corner> corners = solid.subList(4 * quad, 4 * quad + 4);
            double x = corners.stream().mapToDouble(Corner::x).average().orElseThrow();
            int light = x < 1 ? left : right;
            assertTrue(corners.stream().allMatch(corner -> corner.light() == light), "board quad " + quad);
        }
        assertTrue(solid.subList(4 * board, solid.size()).stream().allMatch(corner -> corner.light() == FULL_BRIGHT),
            "the cores at full brightness");
        List<Corner> seeThrough = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(seeThrough), new Matrix4f(), mesh, false, Brightness.STEADY);
        assertEquals(4 * (mesh.glowCells().count() + mesh.layer(Layer.GLASS).count()), seeThrough.size());
        assertTrue(seeThrough.stream().allMatch(corner -> corner.light() == FULL_BRIGHT), "glow and glass");
    }

    /**
     * A switched-off sign drawn dark, whatever its tubes' effects: its board as built in its cells' light, every core
     * and pane of glass dulled to unlit glass, and no glow at all.
     */
    @Test
    void aSwitchedOffSignIsDrawnDarkWithNoGlow() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withBacking(Backing.BOARD).withTube(Tube.open(0xFF2D95,
            List.of(Point.sharp(4, 4), Point.sharp(28, 4))).withEffect(Effect.PULSE)));
        List<Corner> solid = new ArrayList<>();
        List<Corner> seeThrough = new ArrayList<>();
        SignDrawing.drawSolid(Corner.recording(solid), new Matrix4f(), mesh, CellLights.all(2, 1, FULL_BRIGHT),
            Brightness.DARK);
        SignDrawing.drawSeeThrough(Corner.recording(seeThrough), new Matrix4f(), mesh, false, Brightness.DARK);
        List<Integer> expected = new ArrayList<>();
        for (Layer layer : List.of(Layer.BOARD, Layer.SOLID)) {
            Quads quads = mesh.layer(layer);
            for (int corner = 0; corner < 4 * quads.count(); corner++) {
                int argb = quads.colors()[corner];
                expected.add(layer == Layer.BOARD ? argb : TubeLook.dimmed(argb, 0));
            }
        }
        assertEquals(expected, solid.stream().map(Corner::argb).toList(), "the board as built, the cores dulled");
        Quads glass = mesh.layer(Layer.GLASS);
        assertEquals(4 * glass.count(), seeThrough.size(), "the glass alone, no glow");
        for (int corner = 0; corner < seeThrough.size(); corner++) {
            assertEquals(TubeLook.dimmed(glass.unlit()[corner], 0), seeThrough.get(corner).argb(), "glass " + corner);
        }
    }

    /**
     * A blinking tube drawn as built while it is on, and while it is off, its core dulled and its glass turned to its
     * unlit look and dulled, its glow gone, its halo too; its steady neighbor as built throughout.
     */
    @Test
    void aTubeIsDrawnAsBrightAsItsEffectHasIt() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 4),
            Point.sharp(28, 4))).withEffect(Effect.BLINK)).withTube(Tube.open(0x40E0FF, List.of(Point.sharp(4, 12),
            Point.sharp(28, 12)))));
        Brightness on = Brightness.at(mesh.animations(), mesh.lengths(), 1, 0, 0);
        Brightness off = Brightness.at(mesh.animations(), mesh.lengths(), Effects.BLINK + 1, 0, 0);
        List<Corner> lit = new ArrayList<>();
        List<Corner> unlit = new ArrayList<>();
        SignDrawing.drawSolid(Corner.recording(lit), new Matrix4f(), mesh, CellLights.all(2, 1, FULL_BRIGHT), on);
        SignDrawing.drawSeeThrough(Corner.recording(lit), new Matrix4f(), mesh, false, on);
        SignDrawing.drawSolid(Corner.recording(unlit), new Matrix4f(), mesh, CellLights.all(2, 1, FULL_BRIGHT), off);
        SignDrawing.drawSeeThrough(Corner.recording(unlit), new Matrix4f(), mesh, false, off);
        List<Integer> built = new ArrayList<>();
        List<Integer> dimmed = new ArrayList<>();
        assertEquals(0, mesh.glowCells().count(), "both tubes lit alike, their glows pictures");
        for (Layer layer : List.of(Layer.SOLID, Layer.GLASS)) {
            Quads quads = mesh.layer(layer);
            for (int corner = 0; corner < 4 * quads.count(); corner++) {
                int argb = quads.colors()[corner];
                boolean blinking = quads.tubes()[corner / 4] == 0;
                built.add(argb);
                dimmed.add(!blinking ? argb : TubeLook.dimmed(quads.unlit()[corner], 0));
            }
        }
        assertEquals(built, lit.stream().map(Corner::argb).toList(), "on: as built");
        assertEquals(dimmed, unlit.stream().map(Corner::argb).toList(), "off: dulled");
        Held held = held(Lie.upright(Direction.SOUTH), Mount.WALL, 2, 1, Backing.NONE);
        assertEquals(List.of(0xFFFF2D95, 0xFF40E0FF), picturesDrawn(held, mesh, on), "on: both glows, whole");
        assertEquals(List.of(0xFF40E0FF), picturesDrawn(held, mesh, off), "off: the blinking glow gone");
        Lie south = Lie.upright(Direction.SOUTH);
        assertEquals(List.of(), picturesDrawn(held(south, Mount.HANGING, 2, 1, Backing.NONE), mesh, on, false),
            "hung free without a board: nothing behind its tubes to glow on");
        assertEquals(List.of(0xFFFF2D95, 0xFFFF2D95, 0xFF40E0FF, 0xFF40E0FF), picturesDrawn(held(south, Mount.HANGING,
            2, 1, Backing.BOARD), mesh, on, false), "hung free on a board: twice");
        assertEquals(List.of(0xFFFF2D95, 0xFF40E0FF), picturesDrawn(held(south, Mount.HANGING, 2, 1, Backing.ACRYLIC),
            mesh, on, false), "hung free on acrylic: once, on the panel, seen through it from behind");
        assertEquals(List.of(), picturesDrawn(held, mesh, on, true), "drawn over a light renderer's light instead");
        assertEquals(0xFF4D0E2D, TubeLook.dimmed(0xFFFF2D95, 0), "unlit glass: three tenths of its color");
        List<Integer> halo = new ArrayList<>();
        SignDrawing.drawFaded(batch(Integer.MAX_VALUE, halo), new Matrix4f(), mesh.layer(Layer.GLOW), quad -> 1, off);
        Quads glow = mesh.layer(Layer.GLOW);
        for (int corner = 0; corner < halo.size(); corner++) {
            boolean blinking = glow.tubes()[corner / 4] == 0;
            assertEquals(blinking ? 0 : glow.colors()[corner] >>> 24, halo.get(corner) >>> 24, "halo corner " + corner);
        }
    }

    /**
     * A sign's glow lit alike is one quad a picture, from its grid's first point to its last, on its texture from its
     * first point's texel's middle to its last's, inside the clear texel round them, in its color, as bright as its
     * tube, wound the other way in a mirroring frame.
     */
    @Test
    void aPictureIsOneQuadOverItsGridOnItsTexelsMiddles() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        Picture picture = mesh.pictures().get(0);
        List<Corner> corners = new ArrayList<>();
        SignDrawing.drawPicture(Corner.recording(corners), new Matrix4f(), picture, 0.5F);
        float left = picture.left() / 16;
        float right = (picture.left() + (picture.across() - 1) * picture.step()) / 16;
        float bottom = picture.bottom() / 16;
        float top = (picture.bottom() + (picture.up() - 1) * picture.step()) / 16;
        float[] u = {1.5F / (picture.across() + 2), (picture.across() + 0.5F) / (picture.across() + 2)};
        float[] v = {(picture.up() + 0.5F) / (picture.up() + 2), 1.5F / (picture.up() + 2)};
        List<Corner> expected = List.of(new Corner(left, bottom, picture.at() / 16, FULL_BRIGHT, 0x80FF2D95, u[0],
            v[0]), new Corner(right, bottom, picture.at() / 16, FULL_BRIGHT, 0x80FF2D95, u[1], v[0]),
            new Corner(right, top, picture.at() / 16, FULL_BRIGHT, 0x80FF2D95, u[1], v[1]),
            new Corner(left, top, picture.at() / 16, FULL_BRIGHT, 0x80FF2D95, u[0], v[1]));
        assertEquals(expected, corners);
        int[] first = GlowPictures.texel(picture.across(), picture.up(), 0, 0);
        int[] last = GlowPictures.texel(picture.across(), picture.up(), picture.across() - 1, picture.up() - 1);
        assertEquals(first[0] + 0.5F, u[0] * (picture.across() + 2), 1e-4F, "the first point's texel's middle");
        assertEquals(first[1] + 0.5F, v[0] * (picture.up() + 2), 1e-4F);
        assertEquals(last[0] + 0.5F, u[1] * (picture.across() + 2), 1e-4F, "the last point's");
        assertEquals(last[1] + 0.5F, v[1] * (picture.up() + 2), 1e-4F);
        List<Corner> mirrored = new ArrayList<>();
        SignDrawing.drawPicture(Corner.recording(mirrored), new Matrix4f().scale(1, 1, -1), picture, 0.5F);
        assertEquals(List.of(expected.get(0).u(), expected.get(3).u(), expected.get(2).u(), expected.get(1).u()),
            mirrored.stream().map(Corner::u).toList(), "mirrored, wound the other way");
        assertEquals(List.of(expected.get(0).v(), expected.get(3).v(), expected.get(2).v(), expected.get(1).v()),
            mirrored.stream().map(Corner::v).toList());
    }

    /**
     * Where a renderer draws no pictures, as from 26.3 while the game's Improved Transparency is on, the see-through
     * layer draws the whole glow as cells, its pictured cells too, at full brightness, a steady tube's as built; else
     * none, a chasing tube's glow a picture too; the glass alone where the glow goes over a light renderer's light.
     */
    @Test
    void aRendererThatDrawsNoPicturesDrawsTheWholeGlowAsCells() {
        TubeMesh mesh = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))).withTube(Tube.open(0x40E0FF, List.of(Point.sharp(4, 2), Point.sharp(28, 2)))
            .withEffect(Effect.CHASE)));
        Quads glow = mesh.layer(Layer.GLOW);
        assertFalse(mesh.pictures().isEmpty(), "the steady tube's glow is a picture");
        Brightness lit = Brightness.at(mesh.animations(), mesh.lengths(), 1, 0, 0);
        List<Corner> asPictures = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(asPictures), new Matrix4f(), mesh, false, lit, false);
        assertEquals(4 * mesh.layer(Layer.GLASS).count(), asPictures.size(), "the glass alone, the glow pictures");
        Held wall = held(Lie.upright(Direction.SOUTH), Mount.WALL, 2, 1, Backing.NONE);
        assertEquals(2, picturesDrawn(wall, mesh, lit).size(), "a picture for the steady tube and one for the chase");
        List<Corner> asCells = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(asCells), new Matrix4f(), mesh, false, lit, true);
        assertEquals(4 * (glow.count() + mesh.layer(Layer.GLASS).count()), asCells.size(), "every glow cell");
        assertTrue(asCells.stream().allMatch(corner -> corner.light() == FULL_BRIGHT));
        long steady = IntStream.range(0, glow.count()).filter(quad -> glow.tubes()[quad] == 0).count();
        assertTrue(steady > 0, "the steady tube's cells among them");
        for (int corner = 0; corner < 4 * glow.count(); corner++) {
            if (glow.tubes()[corner / 4] == 0) {
                assertEquals(glow.colors()[corner], asCells.get(corner).argb(), "the steady tube's glow, as built");
            }
        }
        List<Corner> glassAlone = new ArrayList<>();
        SignDrawing.drawSeeThrough(Corner.recording(glassAlone), new Matrix4f(), mesh, true, lit, true);
        assertEquals(4 * mesh.layer(Layer.GLASS).count(), glassAlone.size(), "the glass alone over the light");
    }

    /**
     * A rectangle of a picture's grid drawn over a light renderer's light is one quad on the picture's texture from its
     * first point to its last, at their texels' middles, as the whole picture's quad has them; in its color as bright
     * as its strength; none where the batch has no room.
     */
    @Test
    void aPicturesRectangleOverTheLightIsAQuadOnItsTexture() {
        Picture picture = TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8))))).pictures().get(0);
        List<Corner> whole = new ArrayList<>();
        SignDrawing.drawPicture(Corner.recording(whole), new Matrix4f(), picture, 0.5F);
        List<float[]> over = new ArrayList<>();
        List<String> textures = new ArrayList<>();
        OverLight.Batch batch = new OverLight.Batch() {
            @Override
            public boolean room(int quads) {
                return true;
            }

            @Override
            public void corner(float dx, float dy, float dz, int argb) {
                throw new AssertionError("a picture's quad is on its texture");
            }

            @Override
            public OverLight.Textured on(String texture) {
                textures.add(texture);
                return (dx, dy, dz, u, v, argb) -> over.add(new float[] {dx, dy, dz, u, v, argb});
            }
        };
        GlowPictures.Tile texture = new GlowPictures.Tile(Mc.id("glow/0"), GlowPictures.Area.WHOLE);
        assertTrue(SignDrawing.drawRegionFaded(batch, new Matrix4f(), picture, texture,
            new HaloRegions.Region(0, 0, picture.across() - 1, picture.up() - 1, 0), 0.5F));
        assertEquals(List.of("neonart:glow/0"), textures);
        for (int corner = 0; corner < 4; corner++) {
            Corner as = whole.get(corner);
            assertArrayEquals(new float[] {as.x(), as.y(), as.z(), as.u(), as.v(), 0x80FF2D95}, over.get(corner),
                "corner " + corner + " as the whole picture's");
        }
        over.clear();
        SignDrawing.drawRegionFaded(batch, new Matrix4f(), picture, texture, new HaloRegions.Region(2, 1, 5, 3, 0), 1);
        float step = picture.step() / 16;
        assertEquals(picture.left() / 16 + 2 * step, over.get(0)[0], 1e-5F, "from its first point");
        assertEquals(picture.bottom() / 16 + step, over.get(0)[1], 1e-5F);
        assertEquals(3.5F / (picture.across() + 2), over.get(0)[3], 1e-6F, "at its texel's middle");
        assertEquals((picture.up() - 0.5F) / (picture.up() + 2), over.get(0)[4], 1e-6F);
        assertEquals(picture.left() / 16 + 5 * step, over.get(2)[0], 1e-5F, "to its last");
        assertEquals(picture.bottom() / 16 + 3 * step, over.get(2)[1], 1e-5F);
        over.clear();
        GlowPictures.Area tile = new GlowPictures.Area(0.25F, 0.5F, 0.25F, 0.5F);
        SignDrawing.drawRegionFaded(batch, new Matrix4f(), picture, new GlowPictures.Tile(Mc.id("glow/1"), tile),
            new HaloRegions.Region(2, 1, 5, 3, 0), 1);
        assertEquals(0.25F + 0.25F * 3.5F / (picture.across() + 2), over.get(0)[3], 1e-6F, "on its tile");
        assertEquals(0.5F + 0.5F * (picture.up() - 0.5F) / (picture.up() + 2), over.get(0)[4], 1e-6F);
        assertEquals(0.25F + 0.25F * 6.5F / (picture.across() + 2), over.get(2)[3], 1e-6F, "its last on its tile");
        assertEquals(0.5F + 0.5F * (picture.up() - 2.5F) / (picture.up() + 2), over.get(2)[4], 1e-6F);
        assertFalse(SignDrawing.drawRegionFaded(batch(0, new ArrayList<>()), new Matrix4f(), picture, texture,
            new HaloRegions.Region(2, 1, 5, 3, 0), 1), "no room");
    }

    // Textures made nowhere, with room for every step.
    private static GlowPictures textures() {
        return new GlowPictures(new GlowPictures.Textures() {
            @Override
            public void make(ResourceLocation id, int width, int height, byte[] alpha) {
            }

            @Override
            public void release(ResourceLocation id) {
            }
        }, Long.MAX_VALUE, Long.MAX_VALUE);
    }

    // The colors a sign's pictures are drawn in, a picture a quad, on whatever texture.
    private static List<Integer> picturesDrawn(Held held, TubeMesh mesh, Brightness lit) {
        return picturesDrawn(held, mesh, lit, false);
    }

    private static List<Integer> picturesDrawn(Held held, TubeMesh mesh, Brightness lit, boolean glowOverLight) {
        List<Corner> corners = new ArrayList<>();
        SignDrawing.drawPictures((texture, writing) -> writing.write(new Matrix4f(), Corner.recording(corners)), held,
            mesh, glowOverLight, lit, false, textures());
        return IntStream.range(0, corners.size() / 4).mapToObj(quad -> corners.get(4 * quad).argb()).toList();
    }

    // A batch with room for so many quads, keeping the colors of the corners written to it.
    private static OverLight.Batch batch(int room, List<Integer> written) {
        return new OverLight.Batch() {
            @Override
            public boolean room(int quads) {
                return written.size() / 4 + quads <= room;
            }

            @Override
            public void corner(float dx, float dy, float dz, int argb) {
                written.add(argb);
            }

            @Override
            public OverLight.Textured on(String texture) {
                return (dx, dy, dz, u, v, argb) -> written.add(argb);
            }
        };
    }

    /**
     * An acrylic panel is one picture, on its back and on its face, its depth apart: drawn whatever its glow goes over,
     * none while every tube is dark; on a wall once each; free, once each where the render type culls no face, and
     * again wound the other way in the same plane where it does, so it shows from behind.
     */
    @Test
    void anAcrylicPanelsBackAndFaceShowFromWhereverTheyAreSeen() {
        Design design = Templates.ARROW.withBacking(Backing.ACRYLIC);
        TubeMesh mesh = TubeMesh.of(design);
        Lie lie = Lie.upright(Direction.SOUTH);
        Held wall = held(lie, Mount.WALL, design.width(), design.height(), Backing.ACRYLIC);
        Held hanging = held(lie, Mount.HANGING, design.width(), design.height(), Backing.ACRYLIC);
        List<Corner> once = panelsDrawn(wall, mesh, Brightness.STEADY, true);
        assertEquals(2, once.size() / 4, "once each on a wall");
        assertEquals(AcrylicPanel.DEPTH / 16, once.get(4).z() - once.get(0).z(), 1e-6F, "the back its depth behind");
        assertTrue(once.get(0).z() > 0, "clear of the wall");
        assertEquals(0, panelsDrawn(wall, mesh, Brightness.DARK, false).size(), "none while dark");
        assertEquals(2, panelsDrawn(hanging, mesh, Brightness.STEADY, false).size() / 4, "once each, nothing culled");
        List<Corner> both = panelsDrawn(hanging, mesh, Brightness.STEADY, true);
        assertEquals(4, both.size() / 4, "both ways where the render type culls");
        for (int corner = 0; corner < 4; corner++) {
            assertEquals(both.get(corner).z(), both.get(4 + corner).z(), 1e-6F, "in the same plane");
        }
        assertEquals(both.get(0).x(), both.get(4).x(), 1e-6F, "its first corner where it was");
        assertEquals(both.get(1).x(), both.get(7).x(), 1e-6F, "the rest wound the other way");
    }

    // The corners of a sign's acrylic panel as drawn, a picture a quad.
    private static List<Corner> panelsDrawn(Held held, TubeMesh mesh, Brightness lit, boolean culled) {
        List<Corner> corners = new ArrayList<>();
        SignDrawing.drawPanel((texture, writing) -> writing.write(new Matrix4f(), Corner.recording(corners)), held,
            mesh, lit, culled, textures());
        return corners;
    }

    // How a sign is held, by no metal.
    private static Held held(Lie lie, Mount mount, int width, int height, Backing backing) {
        return new Held(lie, mount, width, height, backing, List.of());
    }
}
