package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import dev.neonart.NeonArt;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignPlacing;
import eu.pb4.common.protection.api.CommonProtection;
import eu.pb4.common.protection.api.ProtectionProvider;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//? if >=26.1 {
/*import net.minecraft.server.players.NameAndId;
*///?} else
import com.mojang.authlib.GameProfile;

/**
 * Claims through the Common Protection API on Fabric (docs/backlog/16-claims-on-fabric.md), asked as a claim mod
 * implementing it answers: a make-believe claim over one block, the far cell of a 2×2 sign clicked onto the wall from
 * outside it, refuses the sign with the reason the game's own protection gives, nothing placed and the sign kept; a
 * claim beside the sign's cells lets it hang. A real claim mod does not start in development (one bundling the API
 * fails there for want of the libraries it nests), so this one stands in. On Fabric nodes only, built with the API.
 */
final class ClaimGameTests {
    /** Every test, by name. */
    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
        "a claim refuses a sign reaching into it", ClaimGameTests::refusedReachingIn,
        "a sign beside a claim hangs", ClaimGameTests::hangsBeside);

    private ClaimGameTests() {
    }

    /** A make-believe claim mod's claim over one block, in which nobody may place a block. */
    private record Claim(BlockPos block) implements ProtectionProvider {
        @Override
        public boolean isProtected(Level level, BlockPos pos) {
            return pos.equals(block);
        }

        @Override
        public boolean isAreaProtected(Level level, AABB area) {
            return area.contains(Vec3.atCenterOf(block));
        }

        @Override
        //? if >=26.1 {
        /*public boolean canPlaceBlock(Level level, BlockPos pos, NameAndId who, @Nullable Player player) {
        *///?} else
        public boolean canPlaceBlock(Level level, BlockPos pos, GameProfile who, @Nullable Player player) {
            return !pos.equals(block);
        }
    }

    /** The wall built, a claim made over the far cell, and a 2×2 sign clicked onto the wall at the anchor. */
    private static void refusedReachingIn(GameTestHelper helper) {
        SignGameTests.wall(helper);
        ResourceLocation claim = claimed(helper, SignGameTests.FAR_CELL);
        try {
            ServerPlayer player = GameTestKit.player(helper, GameType.SURVIVAL);
            Optional<Component> refusal = SignPlacing.at(helper.absolutePos(SignGameTests.CLICK), Direction.NORTH,
                SignGameTests.TWO_BY_TWO).refusal(helper.getLevel(), player, ItemStack.EMPTY);
            check(refusal.equals(Optional.of(Component.translatable(NeonArt.MOD_ID + ".sign.refused.not_allowed"))),
                "a claim over a cell should refuse the sign as the game's protection does, not with " + refusal);
            ItemStack left = SignGameTests.hang(helper, player, SignGameTests.TWO_BY_TWO, SignGameTests.CLICK,
                Direction.NORTH);
            check(left.getCount() == 1, "a refused sign was used up");
            SignGameTests.CELLS.forEach(cell -> check(!SignGameTests.isCell(helper, cell), "a cell placed at " + cell));
        } finally {
            CommonProtection.remove(claim);
        }
        helper.succeed();
    }

    /** The wall built, a claim made over the block beside the far cell, and the same sign hung whole. */
    private static void hangsBeside(GameTestHelper helper) {
        SignGameTests.wall(helper);
        ResourceLocation claim = claimed(helper, SignGameTests.FAR_CELL.west());
        try {
            SignGameTests.hang(helper, GameTestKit.player(helper, GameType.SURVIVAL), SignGameTests.TWO_BY_TWO,
                SignGameTests.CLICK, Direction.NORTH);
            SignGameTests.checkHangs(helper, SignGameTests.CELLS, Direction.NORTH);
        } finally {
            CommonProtection.remove(claim);
        }
        helper.succeed();
    }

    // A claim over a block of the test's site, registered under an id of its own until it is removed.
    private static ResourceLocation claimed(GameTestHelper helper, BlockPos block) {
        BlockPos at = helper.absolutePos(block);
        ResourceLocation id = Mc.id("gametest_claim_" + at.getX() + "_" + at.getY() + "_" + at.getZ());
        CommonProtection.register(id, new Claim(at));
        return id;
    }
}
