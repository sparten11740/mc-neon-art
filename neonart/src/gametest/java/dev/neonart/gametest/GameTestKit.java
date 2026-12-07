package dev.neonart.gametest;

import java.util.function.Function;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * The GameTests' make-believe players, and the GameTest helper's calls that differ between Minecraft versions, so the
 * tests themselves never branch on one.
 */
final class GameTestKit {
    /**
     * The loader's make-believe server players, as its glue hands them to {@link NeonArtTests#all}: players the game
     * takes for real ones on the server, though none logs in.
     */
    static Function<ServerLevel, ServerPlayer> serverPlayers;

    private GameTestKit() {
    }

    /** The loader's make-believe player on the test's level, in a game mode, carrying nothing. */
    static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = serverPlayers.apply(helper.getLevel());
        player.setGameMode(mode);
        player.getInventory().clearContent();
        return player;
    }
}
