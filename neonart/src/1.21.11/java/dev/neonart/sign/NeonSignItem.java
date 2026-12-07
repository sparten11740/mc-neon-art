package dev.neonart.sign;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The Neon Sign item adding its tooltip in the terms of Minecraft 1.21.11 to 26.x, which hand it a line at a time
 * (see {@link SignItem#described}).
 */
public final class NeonSignItem extends SignItem {
    public NeonSignItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
        Consumer<Component> tooltip, TooltipFlag flag) {
        described(stack).forEach(tooltip);
    }
}
