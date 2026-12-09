package dev.neonart.survival;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.mc.Mc;
import dev.neonart.survival.rules.Bill;
import dev.neonart.survival.rules.Payment;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Who pays for Neon Signs (docs/backlog/20-paying-for-signs.md), and paying: a player not in creative, where the game
 * rule neonart:free_signs leaves signs their costs in the level they stand in, pays each saved edit's bill from their
 * inventory ({@link PlayerPurse}). Each player's client is told whether signs are free where they stand
 * ({@link FreeSigns}) as they join, and as that changes, by the rule or by their going to another level, so the
 * designer shows a bill only where one is paid.
 */
public final class SignCosts {
    /** The game rule's name, in Neon Art's namespace: `/gamerule neonart:free_signs true` makes signs free. */
    public static final String RULE = "free_signs";
    // Whether signs are free where each player stands, as their client was last told.
    private static final Map<ServerPlayer, Boolean> TOLD = new WeakHashMap<>();
    // The game rule, by level, once registered.
    private static Predicate<ServerLevel> freeIn = level -> false;

    /** Whether signs are free in the level a player stands in, for their client to know. */
    public record FreeSigns(boolean free) implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<FreeSigns> TYPE = new Type<>(Mc.id("free_signs"));
        /** How it is written: whether signs are free. */
        public static final StreamCodec<ByteBuf, FreeSigns> CODEC = ByteBufCodecs.BOOL.map(FreeSigns::new,
            FreeSigns::free);

        @Override
        public Type<FreeSigns> type() {
            return TYPE;
        }
    }

    private SignCosts() {
    }

    /** Registers the game rule, the packet telling clients of it and the tick that tells them, through the platform. */
    public static void register(Platform platform) {
        freeIn = platform.booleanRule(RULE, false);
        platform.clientbound(FreeSigns.TYPE, FreeSigns.CODEC);
        platform.everyTick(server -> tell(platform, server));
    }

    /** Whether a player pays for what Neon Signs take: not in creative, nor where the game rule makes them free. */
    public static boolean pays(ServerPlayer player) {
        return !player.isCreative() && !freeIn.test(level(player));
    }

    /**
     * Pays a bill from a player's inventory, where they pay: what they lack, nothing changing hands, or none, the bill
     * taken and what it gives back put away or dropped.
     */
    public static Bill paid(ServerPlayer player, Bill bill) {
        return pays(player) ? Payment.pay(bill, new PlayerPurse(player)) : Bill.NONE;
    }

    /**
     * What a player is told of a bill they lack some of: each item missing and how many, as 2 × Glass Pane, with the
     * player's language's word between two.
     */
    public static Component lacking(Bill lacking) {
        MutableComponent items = Component.empty();
        Component between = Component.empty();
        for (Map.Entry<String, Integer> item : lacking.items().entrySet()) {
            Component name = new ItemStack(Mc.item(item.getKey())).getHoverName();
            items.append(between).append(Component.translatable(NeonArt.MOD_ID + ".sign.lacking_item",
                item.getValue(), name));
            between = Component.translatable(NeonArt.MOD_ID + ".sign.lacking_between");
        }
        return Component.translatable(NeonArt.MOD_ID + ".sign.refused.lacking", items);
    }

    // Tells each player's client whether signs are free where they stand, where that is news to it.
    private static void tell(Platform platform, MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean free = freeIn.test(level(player));
            if (!Objects.equals(TOLD.put(player, free), free)) {
                platform.sendToPlayer(player, new FreeSigns(free));
            }
        }
    }

    // The level a player stands in, which on the server is a server's level.
    private static ServerLevel level(ServerPlayer player) {
        return (ServerLevel) player.level();
    }
}
