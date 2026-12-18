package dev.neonart.mc.packet;

import net.minecraft.resources.ResourceLocation;

/** A packet of Neon Art's own, as the game's own {@code CustomPacketPayload}, after 1.20.1, has one. */
public interface CustomPacketPayload {
    /** The packet's type. */
    Type<? extends CustomPacketPayload> type();

    /** A type of packet, by its id. */
    record Type<T extends CustomPacketPayload>(ResourceLocation id) {
    }
}
