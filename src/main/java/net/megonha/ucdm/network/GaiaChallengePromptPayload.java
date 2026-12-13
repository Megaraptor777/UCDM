package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GaiaChallengePromptPayload() implements CustomPacketPayload {
    public static final Type<GaiaChallengePromptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gaia_challenge_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GaiaChallengePromptPayload> STREAM_CODEC = StreamCodec.unit(new GaiaChallengePromptPayload());
    @Override public Type<GaiaChallengePromptPayload> type() { return TYPE; }
}
