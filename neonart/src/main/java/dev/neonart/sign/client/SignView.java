package dev.neonart.sign.client;

import dev.neonart.light.SignLights;
import dev.neonart.light.rules.ViewCone;
import dev.neonart.sign.SignBlockEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * The signs as the camera sees them, for their detail: from the camera's place, and in the cone round its picture
 * ({@link ViewCone}) that the field of view setting and the window's shape make, the same on every loader whatever
 * each culls before drawing. The setting is taken widened as far as the game widens it, half again as the player
 * flies and sprints, so no sign at the picture's edge is left out then. A sign is seen where its bounds, grown by
 * how far its light reaches, cross the cone, as the light renderer ranks lights in sight by what they light: a sign
 * just behind the camera lighting what it sees is seen, and its detail checked with the rest. Client main thread only.
 */
public final class SignView implements SignLights.View {
    // The most the game widens the field of view setting, as the player flies and sprints, and the widest a cone is.
    private static final double MOST_WIDENED = 1.5;
    private static final double WIDEST = 179;

    @Override
    public Vec3 eye() {
        return position(camera());
    }

    @Override
    public boolean sees(SignBlockEntity sign) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = camera();
        Vec3 eye = position(camera);
        Vector3fc ahead = ahead(camera);
        double aspect = minecraft.getWindow().getWidth() / (double) Math.max(1, minecraft.getWindow().getHeight());
        double fov = Math.min(minecraft.options.fov().get() * MOST_WIDENED, WIDEST);
        ViewCone cone = ViewCone.of(eye.x, eye.y, eye.z, ahead.x(), ahead.y(), ahead.z(), fov, aspect);
        AABB bounds = SignDrawing.bounds(sign);
        Vec3 center = bounds.getCenter();
        double radius = Math.sqrt(bounds.getXsize() * bounds.getXsize() + bounds.getYsize() * bounds.getYsize()
            + bounds.getZsize() * bounds.getZsize()) / 2 + SignLights.reach();
        return cone.sees(center.x, center.y, center.z, radius);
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

    /** The way the camera looks, named forwardVector from 1.21.11. */
    private static Vector3fc ahead(Camera camera) {
        //? if >=1.21.11 {
        /*return camera.forwardVector();
        *///?} else
        return camera.getLookVector();
    }
}
