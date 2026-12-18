package dev.neonart.sign;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Neon Sign item adding its tooltip, and opening the designer, in the terms of Minecraft 1.20.1 (see
 * {@link SignItem#described} and {@link SignItem#openDesigner}).
 */
public final class NeonSignItem extends SignItem {
    public NeonSignItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        openDesigner(level, player, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
        TooltipFlag flag) {
        tooltip.addAll(described(stack));
    }

    /**
     * A sign ctrl-picked in creative mode comes with its block entity's data copied onto it and a "(+NBT)" under its
     * name, the design twice over; in an inventory it becomes a sign like any other of its design, and stacks with it.
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide() && BlockItem.getBlockEntityData(stack) != null) {
            stack.removeTagKey(BlockItem.BLOCK_ENTITY_TAG);
            stack.removeTagKey(ItemStack.TAG_DISPLAY);
        }
    }
}
