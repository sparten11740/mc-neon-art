package dev.neonart.sign;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Neon Sign item adding its tooltip, and opening the designer, in the terms of Minecraft 1.21.1 (see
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
        TooltipFlag flag) {
        tooltip.addAll(described(stack));
    }

    /** A sign from a world last saved by 1.20.1 ({@link SignDesigns}). */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        SignDesigns.kept(stack);
    }
}
