package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Tells a client that a creature carries the mark of Rocket Tyrant's necromancy, so it draws it in black and white.
 * Minecraft only sends a mob's effects to whoever rides it, so the mark has to travel on its own: when the creature
 * rises and whenever a player starts seeing it.
 */
public record NecromancyMarkPayload(int entityId) implements CustomPacketPayload {
    public static final Type<NecromancyMarkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "necromancy_mark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NecromancyMarkPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public NecromancyMarkPayload decode(RegistryFriendlyByteBuf buffer) { return new NecromancyMarkPayload(buffer.readVarInt()); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, NecromancyMarkPayload value) { buffer.writeVarInt(value.entityId); }
    };
    @Override public Type<NecromancyMarkPayload> type() { return TYPE; }
}
