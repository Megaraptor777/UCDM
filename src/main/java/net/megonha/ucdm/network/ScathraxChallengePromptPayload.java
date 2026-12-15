package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ScathraxChallengePromptPayload() implements CustomPacketPayload {
    public static final Type<ScathraxChallengePromptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "scathrax_challenge_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScathraxChallengePromptPayload> STREAM_CODEC = StreamCodec.unit(new ScathraxChallengePromptPayload());
    @Override public Type<ScathraxChallengePromptPayload> type() { return TYPE; }
}
