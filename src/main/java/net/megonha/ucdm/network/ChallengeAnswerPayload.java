package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ChallengeAnswerPayload(boolean accepted) implements CustomPacketPayload {
    public static final Type<ChallengeAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rust_challenge_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ChallengeAnswerPayload::accepted, ChallengeAnswerPayload::new);
    @Override public Type<ChallengeAnswerPayload> type() { return TYPE; }
}
