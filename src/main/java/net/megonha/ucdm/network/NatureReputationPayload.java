package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The player's current natural reputation (0 to 100), shown by the client as a bar above the hotbar. */
public record NatureReputationPayload(int value) implements CustomPacketPayload {
    public static final Type<NatureReputationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nature_reputation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NatureReputationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NatureReputationPayload::value, NatureReputationPayload::new);
    @Override public Type<NatureReputationPayload> type() { return TYPE; }
}
