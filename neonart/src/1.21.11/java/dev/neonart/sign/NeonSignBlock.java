package dev.neonart.sign;

//? if <26.3
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A neon sign's cell in the terms of Minecraft 1.21.11 to 26.x: what {@link SignBlock} is on every version, with the
 * overrides whose signatures are these versions' own, each handing the work to it.
 */
public final class NeonSignBlock extends SignBlock {
    //? if <26.3
    private static final MapCodec<NeonSignBlock> CODEC = simpleCodec(NeonSignBlock::new);

    public NeonSignBlock(Properties properties) {
        super(properties);
    }

    //? if <26.3 {
    @Override
    protected MapCodec<NeonSignBlock> codec() {
        return CODEC;
    }
    //?}

    /**
     * Goes, as air, when the block beside it that changed takes it out of its sign ({@link #stays}): the level then
     * drops what it drops and leaves its water. Under water, the water flows on.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
        Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return stays(state, level, pos, direction, neighbour) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour,
        @Nullable Orientation orientation, boolean movedByPiston) {
        neighborChanged(state, level, pos);
    }

    /** Picked, on the server since 1.21.4, with or without its data alike: the design is what the sign is. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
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
