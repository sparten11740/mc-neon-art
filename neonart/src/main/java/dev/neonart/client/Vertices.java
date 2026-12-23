package dev.neonart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3fc;
//? if <1.21.1 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix3f;
import org.joml.Vector3f;
*///?}

/** Vertices written as each version's consumers take them. */
public final class Vertices {
    private Vertices() {
    }

    /**
     * Writes a vertex as the game's entities have theirs: its place, its color as ARGB, where it lies on its texture,
     * its light as the game packs it and its normal ({@link #normal}), under no overlay.
     */
    public static void entity(VertexConsumer to, float x, float y, float z, int argb, float u, float v, int light,
        Vector3fc normal) {
        //? if >=1.21.1 {
        // In one call, which the game's buffers write straight to memory, not element by element.
        to.addVertex(x, y, z, argb, u, v, OverlayTexture.NO_OVERLAY, light, normal.x(), normal.y(), normal.z());
        //?} else {
        /*to.vertex(x, y, z).color(argb).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
            .normal(normal.x(), normal.y(), normal.z()).endVertex();
        *///?}
    }

    /** Writes a vertex that is its place alone. */
    public static void place(VertexConsumer to, float x, float y, float z) {
        //? if >=1.21.1 {
        to.addVertex(x, y, z);
        //?} else
        /*to.vertex(x, y, z).endVertex();*/
    }

    /** Writes an end of a line, in a color as ARGB, its normal the way the line runs, turned by a pose. */
    public static void line(VertexConsumer to, PoseStack.Pose pose, Vector3fc at, Vector3fc way, int argb) {
        //? if >=1.21.1 {
        to.addVertex(at.x(), at.y(), at.z()).setColor(argb).setNormal(pose, way.x(), way.y(), way.z());
        //?} else {
        /*to.vertex(at.x(), at.y(), at.z()).color(argb).normal(pose.normal(), way.x(), way.y(), way.z()).endVertex();
        *///?}
    }

    /**
     * A normal along the world's axes as the level's vertices have it: the same from 1.20.5, whose shaders light the
     * level in the world's axes, and before turned as the camera is, as they lit it in the camera's. Worked out once
     * for what is drawn with it.
     */
    public static Vector3fc normal(Vector3fc world) {
        //? if >=1.21.1 {
        return world;
        //?} else {
        /*return new Matrix3f(RenderSystem.getInverseViewRotationMatrix()).transpose().transform(new Vector3f(world));
        *///?}
    }
}
