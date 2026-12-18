package dev.neonart.sign;

import dev.neonart.mc.Mc;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The Neon Sign item adding its tooltip, which these versions hand a line at a time, and opening the designer, in the
 * terms of Minecraft 1.21.11 to 26.x (see {@link SignItem#described} and {@link SignItem#openDesigner}).
 */
public final class NeonSignItem extends SignItem {
    public NeonSignItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        openDesigner(level, player, hand);
        return Mc.success(level);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
        Consumer<Component> tooltip, TooltipFlag flag) {
        described(stack).forEach(tooltip);
    }

    /** A sign from a world last saved by 1.20.1 ({@link SignDesigns}). */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, @Nullable EquipmentSlot slot) {
        SignDesigns.kept(stack);
    }
}
