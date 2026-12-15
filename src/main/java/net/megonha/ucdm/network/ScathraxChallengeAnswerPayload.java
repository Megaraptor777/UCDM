package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ScathraxChallengeAnswerPayload(boolean accepted) implements CustomPacketPayload {
    public static final Type<ScathraxChallengeAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "scathrax_challenge_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScathraxChallengeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ScathraxChallengeAnswerPayload::accepted, ScathraxChallengeAnswerPayload::new);
    @Override public Type<ScathraxChallengeAnswerPayload> type() { return TYPE; }
}
