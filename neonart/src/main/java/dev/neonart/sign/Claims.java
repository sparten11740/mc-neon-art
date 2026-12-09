package dev.neonart.sign;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The claims each cell of a sign about to hang is asked of besides the game's own, as a block a player places: those of
 * the claim mods an integration heeds (dev.neonart.compat.protection). On Fabric a claim mod hears only the block
 * clicked, so a sign hung from outside a claim could reach into it; NeoForge's place event shows a claim mod every
 * cell, so nothing is heeded there. Asked on the server only, as it is the server that hangs a sign.
 */
public final class Claims {
    private static final List<Check> CHECKS = new CopyOnWriteArrayList<>();

    /** A claim mod's answer whether a player may place a block at a place in a level. */
    @FunctionalInterface
    public interface Check {
        /** Whether the player may place a block there. */
        boolean mayPlace(Level level, BlockPos pos, Player player);
    }

    private Claims() {
    }

    /** Heeds a claim mod's check from now on. */
    public static void heed(Check check) {
        CHECKS.add(check);
    }

    /** Whether every claim mod heeded lets a player place a block there: on a client always, as the server asks. */
    public static boolean mayPlace(Level level, BlockPos pos, Player player) {
        return level.isClientSide() || CHECKS.stream().allMatch(check -> check.mayPlace(level, pos, player));
    }
}
