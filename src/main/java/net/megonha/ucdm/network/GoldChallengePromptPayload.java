package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GoldChallengePromptPayload() implements CustomPacketPayload {
    public static final Type<GoldChallengePromptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gold_challenge_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GoldChallengePromptPayload> STREAM_CODEC = StreamCodec.unit(new GoldChallengePromptPayload());
    @Override public Type<GoldChallengePromptPayload> type() { return TYPE; }
}
