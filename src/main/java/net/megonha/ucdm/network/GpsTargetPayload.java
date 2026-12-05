package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the GPS target the player follows (an empty tag when there is none), for the arrow on the HUD. */
public record GpsTargetPayload(CompoundTag target) implements CustomPacketPayload {
    public static final Type<GpsTargetPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gps_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GpsTargetPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public GpsTargetPayload decode(RegistryFriendlyByteBuf buffer) { return new GpsTargetPayload(buffer.readNbt()); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, GpsTargetPayload value) { buffer.writeNbt(value.target); }
    };
    @Override public Type<GpsTargetPayload> type() { return TYPE; }
}
