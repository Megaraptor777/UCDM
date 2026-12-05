package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A spherical force field closing around an entity for {@code ticks}: King Lurker's, his children's and his soldiers'. */
public record ForceFieldPayload(int entityId, int ticks, int color) implements CustomPacketPayload {
    public static final Type<ForceFieldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "force_field"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ForceFieldPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public ForceFieldPayload decode(RegistryFriendlyByteBuf buffer) {
            return new ForceFieldPayload(buffer.readVarInt(), buffer.readVarInt(), buffer.readInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ForceFieldPayload value) {
            buffer.writeVarInt(value.entityId); buffer.writeVarInt(value.ticks); buffer.writeInt(value.color);
        }
    };
    @Override public Type<ForceFieldPayload> type() { return TYPE; }
}
