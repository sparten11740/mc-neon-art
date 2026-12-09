package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.design.rules.Design;
import dev.neonart.mc.Mc;
import dev.neonart.survival.SignCosts;
import dev.neonart.survival.rules.Bill;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
//? if >=26.2 {
/*import net.minecraft.advancements.triggers.CriteriaTriggers;
*///?} else
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The Neon Sign item: blank, or carrying a design as its {@code neonart:design} component, which used on a block hangs
 * the sign there, held as where it is used and how the player looks pick ({@link Mounting}, {@link SignPlacing}). Signs
 * with the same design stack. Its tooltip says the size of its design, as every sign is named alike; each version's
 * {@code NeonSignItem} adds it in that version's terms.
 */
public abstract class SignItem extends Item {
    /** The most signs in a stack. */
    public static final int STACK = 16;

    // Opens the designer for the sign in a hand, with the design it carries or none: the client's, as it starts.
    private static BiConsumer<InteractionHand, Design> designer = (hand, design) -> { };

    protected SignItem(Properties properties) {
        super(properties.stacksTo(STACK));
    }

    /** How the client opens the designer for the sign in a hand (docs/backlog/05-designer.md), set as it starts. */
    public static void designedWith(BiConsumer<InteractionHand, Design> opener) {
        designer = opener;
    }

    /**
     * Used in the air, or on a block while blank, a sign opens the designer on the client; each version's
     * {@code NeonSignItem} answers it as used, in that version's terms. Nothing changes until the designer's Done.
     */
    protected void openDesigner(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            designer.accept(hand, player.getItemInHand(hand).get(Signs.designComponent()));
        }
    }

    /**
     * Its name: Blank Neon Sign while it carries no design and Neon Sign once it does, as an empty map turns into a
     * map. The designer is what a blank one opens, not what it is.
     */
    @Override
    public Component getName(ItemStack stack) {
        return stack.has(Signs.designComponent()) ? super.getName(stack)
            : Component.translatable("item." + NeonArt.MOD_ID + ".neon_sign.empty");
    }

    /**
     * What a sign's tooltip says under its name: the size of its design's grid, the wall it needs, though no tube is
     * drawn on it yet (it hangs at that size, as a board where it has one), or, blank, that using it opens the
     * designer.
     */
    public static List<Component> described(ItemStack stack) {
        Design design = stack.get(Signs.designComponent());
        MutableComponent line = design == null
            ? Component.translatable("item." + NeonArt.MOD_ID + ".neon_sign.blank")
            : Component.translatable("item." + NeonArt.MOD_ID + ".neon_sign.size", design.width(), design.height());
        return List.of(line.withStyle(ChatFormatting.GRAY));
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
     * Used on a block, a sign with a design hangs before the face clicked, or says over the hotbar why it may not; a
     * blank sign used while sneaking on a hung sign copies its design ({@link #copied}), and otherwise passes the use
     * on to {@code use}, which opens the designer. Both sides check, so the hand swings only where the sign hangs; only
     * the server places, and tells of it as placing a block does, once for the whole sign at its anchor: to
     * advancements asking for a block placed, and to sculk sensors and wardens hearing it.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Design design = stack.get(Signs.designComponent());
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockState clicked = level.getBlockState(context.getClickedPos());
        if (design == null && player != null && player.isSecondaryUseActive()
            && clicked.getBlock() instanceof SignBlock) {
            Design placed = SignBlock.designAt(level, clicked, context.getClickedPos());
            return copied(level, player, context.getHand(), placed);
        }
        if (design == null) {
            return InteractionResult.PASS;
        }
        SignPlacing placing = SignPlacing.at(context.getClickedPos(), context.getClickedFace(), design,
            Mounting.clicked(clicked, context.getClickedFace(), context.getClickLocation(), player));
        Optional<Component> refusal = placing.refusal(level, player, stack);
        if (refusal.isPresent()) {
            if (!level.isClientSide() && player != null) {
                Mc.tell(player, refusal.get());
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            placing.place(level);
            BlockState anchor = level.getBlockState(placing.anchor());
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, placing.anchor(), stack);
            }
            level.gameEvent(GameEvent.BLOCK_PLACE, placing.anchor(), GameEvent.Context.of(player, anchor));
            stack.consume(1, player);
            SoundType sound = Signs.block().defaultBlockState().getSoundType();
            level.playSound(null, placing.anchor(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(),
                sound.getPitch());
        }
        return Mc.success(level);
    }

    /**
     * A hung sign's design copied into a blank sign in a hand, on the server, which reads the design itself: the sign
     * in hand takes it where it is alone, or one of a stack is taken and a sign carrying it given, or dropped where the
     * inventory is full; a player of infinite materials, as in creative, keeps the blank. A player paying for signs
     * pays the design's whole bill, as for a design drawn on a blank sign, or is told what they lack and nothing is
     * copied. Said over the hotbar. Nothing where the hung sign carries no design yet, the use passed on to open the
     * designer.
     */
    private static InteractionResult copied(Level level, Player player, InteractionHand hand, @Nullable Design placed) {
        if (placed == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            Bill lacking = player instanceof ServerPlayer paying ? SignCosts.paid(paying, Bill.of(placed)) : Bill.NONE;
            if (!lacking.isEmpty()) {
                Mc.tell(player, SignCosts.lacking(lacking));
                return Mc.success(level);
            }
            ItemStack stack = player.getItemInHand(hand);
            ItemStack copy = Signs.stackOf(placed);
            if (stack.getCount() == 1 && !player.hasInfiniteMaterials()) {
                player.setItemInHand(hand, copy);
            } else {
                stack.consume(1, player);
                Mc.give(player, copy);
            }
            Mc.tell(player, Component.translatable(NeonArt.MOD_ID + ".sign.copied"));
        }
        return Mc.success(level);
    }
}
