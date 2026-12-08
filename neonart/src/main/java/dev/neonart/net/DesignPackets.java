package dev.neonart.net;

import dev.neonart.Platform;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.mc.Mc;
import dev.neonart.net.rules.Edits;
import dev.neonart.sign.Signs;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * The packets the designer sends the server, registered through the platform: {@link EditHeldSign}, a design for the
 * Neon Sign in one of a player's hands, checked by {@link Edits} and saved into it on the server thread. Nothing the
 * designer does reaches the server before its Done.
 */
public final class DesignPackets {
    // Each player's last saved edit, by the server's tick, which counts on while /tick freeze stops the levels'.
    private static final Map<ServerPlayer, Long> LAST_SAVED = new WeakHashMap<>();

    /** A design for the Neon Sign in a player's main hand, or their off hand. */
    public record EditHeldSign(boolean offHand, Design design) implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<EditHeldSign> TYPE = new Type<>(Mc.id("edit_held_sign"));
        /** How it is written: the hand, and the design as a sign's item carries it, refused past the limits. */
        public static final StreamCodec<ByteBuf, EditHeldSign> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,
            EditHeldSign::offHand, DesignCodecs.STREAM_CODEC, EditHeldSign::design, EditHeldSign::new);

        /** The hand the sign is in. */
        public InteractionHand hand() {
            return offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        }

        @Override
        public Type<EditHeldSign> type() {
            return TYPE;
        }
    }

    private DesignPackets() {
    }

    /** Registers the designer's packets through the loader's platform. */
    public static void register(Platform platform) {
        platform.serverbound(EditHeldSign.TYPE, EditHeldSign.CODEC, DesignPackets::editHeldSign);
    }

    /**
     * Forgets a player's last saved edit, as if they had made none: for a player standing in for another, as the
     * GameTests' make-believe one does from test to test.
     */
    public static void forget(ServerPlayer player) {
        LAST_SAVED.remove(player);
    }

    /** Saves a design sent into the sign in the player's hand, where {@link Edits} takes it; what became of it. */
    public static Edits.Outcome editHeldSign(EditHeldSign edit, ServerPlayer player) {
        ItemStack stack = player.getItemInHand(edit.hand());
        //? if >=1.21.11 {
        /*long now = player.level().getServer().getTickCount();
        *///?} else
        long now = player.server.getTickCount();
        Edits.Outcome outcome = Edits.held(stack.is(Signs.item()), stack.get(Signs.designComponent()), edit.design(),
            now, LAST_SAVED.get(player));
        if (outcome == Edits.Outcome.SAVED) {
            stack.set(Signs.designComponent(), edit.design());
            LAST_SAVED.put(player, now);
        }
        return outcome;
    }
}
