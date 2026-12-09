package dev.neonart.compat.protection;

import dev.neonart.Platform;
import dev.neonart.sign.Claims;
import eu.pb4.common.protection.api.CommonProtection;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
//? if >=26.1 {
/*import net.minecraft.server.players.NameAndId;
*///?} else
import com.mojang.authlib.GameProfile;

/**
 * Claims through the Common Protection API, which most Fabric claim mods implement: each cell of a sign about to hang
 * is asked of it as a block the player places ({@link Claims}), so a claim refuses a sign reaching into it from
 * outside, as NeoForge's place event lets it. Entered by {@link dev.neonart.compat.Compat} by name where the API is
 * loaded. The API's call is linked as it enters, so an API of other signatures (1.0.0 names a player by a GameProfile
 * up to 1.21.x, 2.0.0 by a NameAndId on 26.x) fails there, with a warning, rather than as a sign hangs.
 */
public final class CommonProtectionClaims implements Consumer<Platform> {
    /** The API's question whether a player may place a block, as it asks it. */
    @FunctionalInterface
    private interface Asks {
        /** Whether the player, named so, may place a block there. */
        //? if >=26.1 {
        /*boolean canPlace(Level level, BlockPos pos, NameAndId who, @Nullable Player player);
        *///?} else
        boolean canPlace(Level level, BlockPos pos, GameProfile who, @Nullable Player player);
    }

    @Override
    public void accept(Platform platform) {
        Asks asks = CommonProtection::canPlaceBlock;
        Claims.heed((level, pos, player) -> asks.canPlace(level, pos, who(player), player));
    }

    //? if >=26.1 {
    /*// A player as the API names one.
    private static NameAndId who(Player player) {
        return player.nameAndId();
    }
    *///?} else {
    // A player as the API names one.
    private static GameProfile who(Player player) {
        return player.getGameProfile();
    }
    //?}
}
