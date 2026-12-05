package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GoldChallengeAnswerPayload(boolean accepted) implements CustomPacketPayload {
    public static final Type<GoldChallengeAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gold_challenge_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GoldChallengeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, GoldChallengeAnswerPayload::accepted, GoldChallengeAnswerPayload::new);
    @Override public Type<GoldChallengeAnswerPayload> type() { return TYPE; }
}
