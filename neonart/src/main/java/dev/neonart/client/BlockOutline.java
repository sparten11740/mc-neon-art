package dev.neonart.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/**
 * What is drawn in place of the game's outline of the block the player aims at, for a frame: lines written into a
 * lines render type's consumer, from the pose the frame draws the outline in, which stands at the camera, at a place
 * in the world. Given each frame by what {@link ClientPlatform#replaceBlockOutline} is handed.
 */
@FunctionalInterface
public interface BlockOutline {
    void draw(PoseStack.Pose pose, VertexConsumer lines, Vec3 camera);
}
