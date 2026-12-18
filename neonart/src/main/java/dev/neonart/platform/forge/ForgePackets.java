package dev.neonart.platform.forge;

import dev.neonart.NeonArt;
import dev.neonart.mc.Mc;
import dev.neonart.platform.forgelike.ClientReceivers;
import io.netty.handler.codec.DecoderException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Neon Art's packets on Forge 1.20.1, over one channel of its own that a client and a server agree on the version of:
 * one message each way, holding any of the packets that go that way after its id. A message for the other side, or
 * with an id no packet has, is refused as it is read. Each is handled on its side's main thread.
 */
public final class ForgePackets {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Mc.id("main"),
        () -> NeonArt.PROTOCOL, NeonArt.PROTOCOL::equals, NeonArt.PROTOCOL::equals);
    private static final Map<ResourceLocation, ToServer<?>> TO_SERVER = new HashMap<>();
    private static final Map<ResourceLocation, StreamCodec<? super RegistryFriendlyByteBuf, ?>> TO_CLIENT =
        new HashMap<>();

    static {
        CHANNEL.messageBuilder(ServerMessage.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder((message, buffer) -> write(message.payload(), buffer, id -> TO_SERVER.get(id).codec()))
            .decoder(buffer -> new ServerMessage(read(buffer, id -> codecOf(TO_SERVER.get(id)))))
            .consumerMainThread((message, context) -> logged(() -> onServer(message, context))).add();
        CHANNEL.messageBuilder(ClientMessage.class, 1, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((message, buffer) -> write(message.payload(), buffer, TO_CLIENT::get))
            .decoder(buffer -> new ClientMessage(read(buffer, TO_CLIENT::get)))
            .consumerMainThread((message, context) ->
                logged(() -> ClientReceivers.received(message.payload()))).add();
    }

    /** A packet a client sends the server. */
    private record ServerMessage(CustomPacketPayload payload) {
    }

    /** A packet the server sends a client. */
    private record ClientMessage(CustomPacketPayload payload) {
    }

    /** How a packet a client sends is written, and what the server does with it. */
    private record ToServer<T extends CustomPacketPayload>(StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
        BiConsumer<T, ServerPlayer> handler) {
        @SuppressWarnings("unchecked")
        void handle(CustomPacketPayload payload, ServerPlayer player) {
            handler.accept((T) payload, player);
        }
    }

    private ForgePackets() {
    }

    /** Takes a packet players' clients send, with what the server does with it. */
    static <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        TO_SERVER.put(type.id(), new ToServer<>(codec, handler));
    }

    /** Takes a packet the server sends players' clients, handled by what the client half gave for it. */
    static <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        TO_CLIENT.put(type.id(), codec);
    }

    /** Sends a player's client a packet. */
    static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ClientMessage(payload));
    }

    /** Sends the server a packet, from a client. */
    public static void sendToServer(CustomPacketPayload payload) {
        CHANNEL.sendToServer(new ServerMessage(payload));
    }

    // Runs what a packet does, logging what it throws, which Forge would drop without a word.
    private static void logged(Runnable handling) {
        try {
            handling.run();
        } catch (RuntimeException e) {
            NeonArt.LOG.error("A packet could not be handled", e);
        }
    }

    private static void onServer(ServerMessage message, Supplier<NetworkEvent.Context> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            TO_SERVER.get(message.payload().type().id()).handle(message.payload(), player);
        }
    }

    private static StreamCodec<? super RegistryFriendlyByteBuf, ?> codecOf(ToServer<?> packet) {
        return packet == null ? null : packet.codec();
    }

    // Writes a packet's id, then the packet as its codec has it.
    @SuppressWarnings("unchecked")
    private static void write(CustomPacketPayload payload, FriendlyByteBuf buffer,
        Function<ResourceLocation, StreamCodec<? super RegistryFriendlyByteBuf, ?>> codecs) {
        ResourceLocation id = payload.type().id();
        buffer.writeResourceLocation(id);
        ((StreamCodec<? super RegistryFriendlyByteBuf, CustomPacketPayload>) codecs.apply(id))
            .encode(new RegistryFriendlyByteBuf(buffer), payload);
    }

    // Reads a packet's id, then the packet by that id's codec; refused where no packet going this way has it.
    private static CustomPacketPayload read(FriendlyByteBuf buffer,
        Function<ResourceLocation, StreamCodec<? super RegistryFriendlyByteBuf, ?>> codecs) {
        ResourceLocation id = buffer.readResourceLocation();
        StreamCodec<? super RegistryFriendlyByteBuf, ?> codec = codecs.apply(id);
        if (codec == null) {
            throw new DecoderException("Neon Art has no packet " + id + " going this way");
        }
        return (CustomPacketPayload) codec.decode(new RegistryFriendlyByteBuf(buffer));
    }
}
