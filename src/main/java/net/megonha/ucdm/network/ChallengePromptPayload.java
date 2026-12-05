package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ChallengePromptPayload() implements CustomPacketPayload {
    public static final Type<ChallengePromptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rust_challenge_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChallengePromptPayload> STREAM_CODEC = StreamCodec.unit(new ChallengePromptPayload());
    @Override public Type<ChallengePromptPayload> type() { return TYPE; }
}
