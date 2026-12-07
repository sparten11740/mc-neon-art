package dev.neonart.sign;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** The Neon Sign item adding its tooltip in the terms of Minecraft 1.21.1 (see {@link SignItem#described}). */
public final class NeonSignItem extends SignItem {
    public NeonSignItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
        TooltipFlag flag) {
        tooltip.addAll(described(stack));
    }
}
