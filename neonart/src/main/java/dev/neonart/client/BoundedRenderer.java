package dev.neonart.client;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * A block entity renderer that says the box round all it draws, as NeoForge asks its renderers, so a loader whose
 * game draws it wherever it is (as {@code shouldRenderOffScreen} asks) can still leave it out where the frame's view
 * misses that box.
 */
public interface BoundedRenderer<T extends BlockEntity> {
    /** The box round all a block entity is drawn as, in the world's coordinates. */
    AABB getRenderBoundingBox(T blockEntity);
}
