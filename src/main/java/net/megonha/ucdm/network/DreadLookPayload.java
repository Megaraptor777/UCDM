package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DreadLookPayload(int bossId, int ticks) implements CustomPacketPayload {
    public static final Type<DreadLookPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dread_look"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DreadLookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DreadLookPayload::bossId, ByteBufCodecs.VAR_INT, DreadLookPayload::ticks, DreadLookPayload::new);
    @Override public Type<DreadLookPayload> type() { return TYPE; }
}
