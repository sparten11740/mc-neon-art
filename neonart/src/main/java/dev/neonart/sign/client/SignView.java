package dev.neonart.sign.client;

import dev.neonart.light.SignLights;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Where the signs are seen from, for their detail: the camera's place, which orders the signs nearest first and moves
 * their first holds back. Which signs are in sight the light renderer says, as it ranks lights at its cap. Client main
 * thread only.
 */
public final class SignView implements SignLights.View {
    @Override
    public Vec3 eye() {
        return position(camera());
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
