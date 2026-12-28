package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** How afraid of Kakareko the player is, 0 to 100 (see NightmareFear). */
public record FearPayload(int fear) implements CustomPacketPayload {
    public static final Type<FearPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nightmare_fear"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FearPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FearPayload::fear, FearPayload::new);
    @Override public Type<FearPayload> type() { return TYPE; }
}
