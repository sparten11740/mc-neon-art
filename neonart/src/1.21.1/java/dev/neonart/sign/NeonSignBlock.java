package dev.neonart.sign;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A neon sign's cell in Minecraft 1.21.1's terms: what {@link SignBlock} is on every version, with the overrides whose
 * signatures are this version's own, each handing the work to it.
 */
public final class NeonSignBlock extends SignBlock {
    private static final MapCodec<NeonSignBlock> CODEC = simpleCodec(NeonSignBlock::new);

    public NeonSignBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<NeonSignBlock> codec() {
        return CODEC;
    }

    /**
     * Goes, as air, when the block beside it that changed takes it out of its sign ({@link #stays}): the level then
     * drops what it drops and leaves its water. Under water, the water flows on.
     */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
        BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return stays(state, level, pos, direction, neighbour) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos,
        boolean movedByPiston) {
        neighborChanged(state, level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return picked(level, pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
        BlockHitResult hit) {
        return used(state, level, pos, player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        breaking(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
