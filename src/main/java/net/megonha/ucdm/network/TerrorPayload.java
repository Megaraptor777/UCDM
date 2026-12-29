package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** That monster is terrified: for so many ticks it is drawn trembling. */
public record TerrorPayload(int entity, int ticks) implements CustomPacketPayload {
    public static final Type<TerrorPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terror"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerrorPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, TerrorPayload::entity, ByteBufCodecs.VAR_INT, TerrorPayload::ticks, TerrorPayload::new);
    @Override public Type<TerrorPayload> type() { return TYPE; }
}
