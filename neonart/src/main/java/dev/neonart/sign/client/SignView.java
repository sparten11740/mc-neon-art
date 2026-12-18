package dev.neonart.sign.client;

//? if <1.21.11 {
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
//?}
import dev.neonart.light.SignLights;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where the signs are seen from, for their detail: the camera's place, which orders the signs nearest first and moves
 * their first holds back, and how much a pixel of the window spans from it, which draws a sign far off coarser. Which
 * signs are in sight the light renderer says, as it ranks lights at its cap. Client main thread only.
 */
public final class SignView implements SignLights.View {
    @Override
    public Vec3 eye() {
        return position(camera());
    }

    /**
     * How many blocks a pixel of the window spans a block off the camera, up and down, by the field of view the level
     * is drawn with; asked for as the level is drawn. Not a number where the level is drawn other than in perspective
     * then, as a shader pack's shadows are.
     */
    public double pixelSpan() {
        return 2 * halfView() / Math.max(1, Minecraft.getInstance().getWindow().getHeight());
    }

    // The tangent of half the field of view the level is drawn with, up and down: the camera's own from 26.1; on
    // 1.21.11, which keeps it to itself, the player's setting as the game turns it, through a spyglass, by speed and
    // the effects' scale, short of another mod's zoom; before, the level's projection's own, as the level is drawn,
    // not a number where it is no perspective (its fourth row's third column 0, not -1).
    private static double halfView() {
        //? if >=26.1 {
        /*return Math.tan(Math.toRadians(camera().getFov()) / 2);
        *///?} else if >=1.21.11 {
        /*Minecraft game = Minecraft.getInstance();
        double fov = game.options.fov().get();
        if (game.getCameraEntity() instanceof net.minecraft.client.player.AbstractClientPlayer player) {
            fov *= player.getFieldOfViewModifier(game.options.getCameraType().isFirstPerson(),
                game.options.fovEffectScale().get().floatValue());
        }
        return Math.tan(Math.toRadians(fov) / 2);
        *///?} else {
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        return projection.m23() == 0 ? Double.NaN : 1 / projection.m11();
        //?}
    }

    /**
     * Whether the frame's view takes in a box, by the camera's culling view from 26.1, which the game sets before it
     * asks the renderers what to draw. The game leaves out no block entity drawn wherever it is by its view, only
     * NeoForge does, so on Fabric a sign behind the camera was drawn every frame and its mesh held. Taken in always
     * before 26.1, where the camera keeps no culling view: Fabric's renderer culls by its own before 1.21.9, and on
     * 1.21.11 Fabric still draws a sign out of view.
     */
    public static boolean inView(AABB box) {
        //? if >=26.1 {
        /*return camera().getCullFrustum().isVisible(box);
        *///?} else
        return true;
    }

    /** The camera the frames are drawn from, named mainCamera from 26.2. */
    private static Camera camera() {
        //? if >=26.2 {
        /*return Minecraft.getInstance().gameRenderer.mainCamera();
        *///?} else
        return Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    /** The camera's place, named position from 1.21.11. */
    private static Vec3 position(Camera camera) {
        //? if >=1.21.11 {
        /*return camera.position();
        *///?} else
        return camera.getPosition();
    }
}
