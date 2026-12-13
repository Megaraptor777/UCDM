package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GaiaChallengeAnswerPayload(boolean accepted) implements CustomPacketPayload {
    public static final Type<GaiaChallengeAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gaia_challenge_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GaiaChallengeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, GaiaChallengeAnswerPayload::accepted, GaiaChallengeAnswerPayload::new);
    @Override public Type<GaiaChallengeAnswerPayload> type() { return TYPE; }
}
