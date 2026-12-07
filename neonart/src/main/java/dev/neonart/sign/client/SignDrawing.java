package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.design.rules.Design;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * How a sign is drawn, all but what differs between versions, which each version's {@code NeonSignRenderer} adds: how
 * it is handed its block entity and the consumers it draws into. The pose that turns a sign's own space
 * ({@link TubeMesh}) to the wall it hangs on; its quads written into those consumers, flat, on a white texture, at full
 * brightness with their normal up, which the entity shader lights fully, so they keep their colors at midnight and at
 * noon: the board and the cores into a solid layer, the glow and then the glass over it into a see-through one, which
 * writes no depth and culls nothing, so they need no sorting among themselves; and the box round the blocks it covers.
 */
public final class SignDrawing {
    /** The texture every layer is drawn on: white, its color all in its vertices. */
    public static final ResourceLocation WHITE = Mc.id("textures/misc/white.png");

    /** What takes the corners of quads, four to a quad, each where it is drawn, in its color as ARGB. */
    @FunctionalInterface
    private interface Corners {
        void corner(float x, float y, float z, int argb);
    }

    private SignDrawing() {
    }

    /**
     * The pose of a sign's own space, from the pose of its anchor's block: a sign facing south, its right to the east,
     * stands in the block as its space does; facing any other way, it is turned about the block's middle by the
     * quarter turns that take south to it.
     */
    public static Matrix4f frame(Matrix4f anchor, Direction facing) {
        return new Matrix4f(anchor).translate(0.5F, 0, 0.5F).rotateY(turn(facing)).translate(-0.5F, 0, -0.5F);
    }

    /** The turn about the vertical, in radians, that takes a sign facing south to one facing a way. */
    static float turn(Direction facing) {
        return switch (facing) {
            case NORTH -> (float) Math.PI;
            case EAST -> (float) (Math.PI / 2);
            case WEST -> (float) (-Math.PI / 2);
            default -> 0;
        };
    }

    /** Draws a sign's solid layer, its board and its tubes' cores, placed by its frame, into a solid render type's. */
    public static void drawSolid(VertexConsumer to, Matrix4f frame, TubeMesh mesh) {
        draw(mesh.layer(Layer.SOLID), frame, vertices(to));
    }

    /** Draws a sign's see-through layers, placed by its frame, into a see-through render type's: glow, then glass. */
    public static void drawSeeThrough(VertexConsumer to, Matrix4f frame, TubeMesh mesh) {
        Corners corners = vertices(to);
        draw(mesh.layer(Layer.GLOW), frame, corners);
        draw(mesh.layer(Layer.GLASS), frame, corners);
    }

    /** Corners written into a consumer as vertices on the white texture, at full brightness, their normal up. */
    private static Corners vertices(VertexConsumer to) {
        return (x, y, z, argb) -> to.addVertex(x, y, z).setColor(argb).setUv(0, 0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** Writes a layer of a mesh's quads into corners, each corner placed by a pose. */
    private static void draw(TubeMesh.Quads quads, Matrix4f pose, Corners to) {
        float[] corners = quads.corners();
        int[] colors = quads.colors();
        Vector3f at = new Vector3f();
        for (int i = 0; i < colors.length; i++) {
            pose.transformPosition(corners[3 * i], corners[3 * i + 1], corners[3 * i + 2], at);
            to.corner(at.x, at.y, at.z, colors[i]);
        }
    }

    /**
     * The box round every block a sign covers, for a loader that culls its renderer by one: its anchor's block alone
     * where it carries no design.
     */
    public static AABB bounds(SignBlockEntity sign) {
        BlockPos anchor = sign.getBlockPos();
        Design design = sign.design();
        if (design == null) {
            return new AABB(anchor);
        }
        Direction facing = sign.getBlockState().getValue(SignBlock.FACING);
        BlockPos far = anchor.relative(SignBlock.right(facing), design.width() - 1).above(design.height() - 1);
        return new AABB(anchor).minmax(new AABB(far));
    }
}
