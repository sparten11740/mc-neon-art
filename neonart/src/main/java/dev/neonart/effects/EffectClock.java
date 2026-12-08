package dev.neonart.effects;

import net.minecraft.world.level.Level;

/**
 * The game's clock as a sign's ticker reads it for its effects: the tick the frames after this client tick draw. A
 * client tick ticks its level's block entities before it moves the level's clock on (Minecraft.tick, then
 * ClientLevel.tick, on every version), so a ticker reads the clock a tick behind the frames that follow, which draw at
 * the clock moved on and their share of the next tick.
 */
public final class EffectClock {
    private EffectClock() {
    }

    /** The tick the frames after this client tick draw, read in a block entity's ticker. */
    public static long drawn(Level level) {
        return level.getGameTime() + 1;
    }
}
