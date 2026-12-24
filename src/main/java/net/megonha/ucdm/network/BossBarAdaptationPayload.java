package net.megonha.ucdm.network;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** What Made In Sauron has adapted to, two bits a kind of damage (see MadeInSauronEntity.ADAPTS), for the icons under his boss bar. */
public record BossBarAdaptationPayload(UUID id, int levels) implements CustomPacketPayload {
    public static final Type<BossBarAdaptationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "boss_bar_adaptation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BossBarAdaptationPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BossBarAdaptationPayload::id, ByteBufCodecs.VAR_INT, BossBarAdaptationPayload::levels, BossBarAdaptationPayload::new);
    @Override public Type<BossBarAdaptationPayload> type() { return TYPE; }
}
