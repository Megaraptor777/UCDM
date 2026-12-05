package net.megonha.ucdm.network;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * How far the player has studied each Field Guide species (met, photographed, killed); {@code discovered} names the
 * species that just reached {@code stage} (a FieldGuideDiscovery.Stage ordinal), or is empty for a plain sync.
 */
public record FieldGuideDiscoveryPayload(List<String> known, List<String> photographed, List<String> killed, String discovered, int stage) implements CustomPacketPayload {
    public static final Type<FieldGuideDiscoveryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "field_guide_discovery"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FieldGuideDiscoveryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FieldGuideDiscoveryPayload::known,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FieldGuideDiscoveryPayload::photographed,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FieldGuideDiscoveryPayload::killed,
            ByteBufCodecs.STRING_UTF8, FieldGuideDiscoveryPayload::discovered,
            ByteBufCodecs.VAR_INT, FieldGuideDiscoveryPayload::stage, FieldGuideDiscoveryPayload::new);
    @Override public Type<FieldGuideDiscoveryPayload> type() { return TYPE; }
}
