package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.client.Vertices;
import dev.neonart.sign.client.SignDrawing.Held;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A sign's glass, as it is held, placed from its anchor's block once, for the depth drawn under its halo
 * ({@link GlassDepth}): each frame then writes only each corner's place, moved by where the anchor lies from the
 * camera, instead of placing, coloring and lighting every quad again, which cost a wall of 24 signs 1.2 ms a frame.
 * Kept as long as its mesh is, for each way of holding it. Render thread only.
 */
public final class GlassShell {
    /**
     * The glass quads placed in a frame at most, in all its frames, about 0.4 ms: past them a sign's glass waits for a
     * later frame, so a frame turning many meshes anew, as joining a world or the meshes' cap swapping them coarse or
     * fine, does not place them all at once. A sign's glass is placed whole, even past them, where none was before it.
     */
    public static final int PLACED_A_FRAME = 8_192;
    // The glass placed, for each mesh, for each way of holding it; let go with the mesh.
    private static final Map<TubeMesh, Map<Held, GlassShell>> PLACED = new WeakHashMap<>();
    // The glass quads placed this frame so far.
    private static int placing;

    // Each corner's x, y and z from the anchor block's corner, four to a quad, in the order drawn.
    private final float[] corners;
    // How far the glass stands out of its frame, in blocks.
    private final float out;

    private GlassShell(float[] corners, float out) {
        this.corners = corners;
        this.out = out;
    }

    /** How far the glass stands out of its frame ({@link SignDrawing#frames}), in blocks. */
    public float out() {
        return out;
    }

    /**
     * The bytes the glass placed takes now, left out of the meshes' cap ({@link dev.neonart.tube.rules.MeshBudget}),
     * as it is placed only for signs whose halo is drawn over a light renderer's light or after a shader pack: 12 a
     * corner, 48 a glass quad in each of its frames, less than its mesh's glass takes for each.
     */
    public static long bytes() {
        long bytes = 0;
        for (Map<Held, GlassShell> ways : PLACED.values()) {
            for (GlassShell shell : ways.values()) {
                bytes += shell.size();
            }
        }
        return bytes;
    }

    // The bytes this glass placed takes.
    long size() {
        return 4L * corners.length;
    }

    /** Starts a frame's placing anew ({@link #PLACED_A_FRAME}). */
    public static void nextFrame() {
        placing = 0;
    }

    /**
     * A mesh's glass held so, placed the first time asked and kept with the mesh; or null where it is not placed yet
     * and the frame has placed as much as it may ({@link #PLACED_A_FRAME}).
     */
    @Nullable
    public static GlassShell of(TubeMesh mesh, Held heldBy) {
        Held held = heldBy.shape();
        Map<Held, GlassShell> ways = PLACED.computeIfAbsent(mesh, placed -> new HashMap<>());
        GlassShell shell = ways.get(held);
        if (shell == null && placing < PLACED_A_FRAME) {
            shell = place(mesh, held);
            placing += shell.corners.length / 12;
            ways.put(held, shell);
        }
        return shell;
    }

    /**
     * Places a mesh's glass held so, from its anchor's block, in each of its frames ({@link SignDrawing#frames}), wound
     * the other way in a frame that mirrors, as its color is drawn.
     */
    static GlassShell place(TubeMesh mesh, Held held) {
        List<Matrix4f> frames = SignDrawing.frames(new Matrix4f(), held);
        float[] corners = new float[frames.size() * mesh.layer(Layer.GLASS).count() * 12];
        int k = 0;
        for (Matrix4f frame : frames) {
            k = place(SignDrawing.tubes(mesh, Layer.GLASS, frame), frame, corners, k);
        }
        float out = 0;
        float[] own = mesh.layer(Layer.GLASS).corners();
        for (int z = 2; z < 12 * mesh.layer(Layer.GLASS).count(); z += 3) {
            out = Math.max(out, own[z]);
        }
        return new GlassShell(corners, out);
    }

    // Places a layer's quads in a frame, into corners from a place in them on; the place past the last.
    private static int place(TubeMesh.Quads quads, Matrix4f frame, float[] corners, int k) {
        float[] from = quads.corners();
        boolean mirrored = SignDrawing.mirrors(frame);
        Vector3f at = new Vector3f();
        for (int c = 0; c < 4 * quads.count(); c++) {
            int i = SignDrawing.corner(c / 4, c % 4, mirrored);
            frame.transformPosition(from[3 * i], from[3 * i + 1], from[3 * i + 2], at);
            corners[k++] = at.x;
            corners[k++] = at.y;
            corners[k++] = at.z;
        }
        return k;
    }

    /**
     * Writes the glass's corners, their places alone, its anchor block's corner lying so far from the camera, each
     * at a share of its way from the camera.
     */
    public void draw(VertexConsumer to, float dx, float dy, float dz, float share) {
        for (int k = 0; k < corners.length; k += 3) {
            Vertices.place(to, (corners[k] + dx) * share, (corners[k + 1] + dy) * share, (corners[k + 2] + dz) * share);
        }
    }
}
