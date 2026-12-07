package dev.neonart.sign;

import dev.neonart.design.rules.Design;
import dev.neonart.mc.Mc;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;

/**
 * The Neon Sign item: blank, or carrying a design as its {@code neonart:design} component, which used on a wall hangs
 * the sign there ({@link SignPlacing}). Signs with the same design stack.
 */
public class SignItem extends Item {
    /** The most signs in a stack. */
    public static final int STACK = 16;

    public SignItem(Properties properties) {
        super(properties.stacksTo(STACK));
    }

    /**
     * Kept out of shulker boxes and bundles: a box of signs each carrying a large design, a few boxes in an inventory,
     * would pass what a client takes in one packet, as written books once did.
     */
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    /**
     * Used on a block, a sign with a design hangs on the face clicked, or says over the hotbar why it may not; a blank
     * sign does nothing yet. Both sides check, so the hand swings only where the sign hangs; only the server places.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Design design = stack.get(Signs.designComponent());
        if (design == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        Player player = context.getPlayer();
        SignPlacing placing = SignPlacing.at(context.getClickedPos(), context.getClickedFace(), design);
        Optional<Component> refusal = placing.refusal(level, player, stack);
        if (refusal.isPresent()) {
            if (!level.isClientSide() && player != null) {
                Mc.tell(player, refusal.get());
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            placing.place(level);
            stack.consume(1, player);
            SoundType sound = Signs.block().defaultBlockState().getSoundType();
            level.playSound(null, placing.anchor(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(),
                sound.getPitch());
        }
        return Mc.success(level);
    }
}
