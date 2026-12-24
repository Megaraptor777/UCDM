package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** How far the Rusted Sword has rusted an Iron Golem: 0 clean, 5 all over, 6 cracking open. */
public record RustedGolemPayload(int golem, int stage) implements CustomPacketPayload {
    public static final Type<RustedGolemPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rusted_golem"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RustedGolemPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RustedGolemPayload::golem, ByteBufCodecs.VAR_INT, RustedGolemPayload::stage, RustedGolemPayload::new);
    @Override public Type<RustedGolemPayload> type() { return TYPE; }
}
