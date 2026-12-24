package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Monochrome World, for one player: how many of the seven colours they have given back and how many ticks they still have
 * (0 ends it, with every colour back); {@code flash}: they did not make it in time.
 */
public record MonochromeWorldPayload(int entityId, int restored, int ticks, boolean flash) implements CustomPacketPayload {
    public static final Type<MonochromeWorldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "monochrome_world"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MonochromeWorldPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public MonochromeWorldPayload decode(RegistryFriendlyByteBuf buffer) {
            return new MonochromeWorldPayload(buffer.readVarInt(), buffer.readByte(), buffer.readVarInt(), buffer.readBoolean());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, MonochromeWorldPayload value) {
            buffer.writeVarInt(value.entityId); buffer.writeByte(value.restored); buffer.writeVarInt(value.ticks); buffer.writeBoolean(value.flash);
        }
    };
    @Override public Type<MonochromeWorldPayload> type() { return TYPE; }
}
