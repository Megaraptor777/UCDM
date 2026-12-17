package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DryoskelChallengePromptPayload() implements CustomPacketPayload {
    public static final Type<DryoskelChallengePromptPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_challenge_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DryoskelChallengePromptPayload> STREAM_CODEC = StreamCodec.unit(new DryoskelChallengePromptPayload());
    @Override public Type<DryoskelChallengePromptPayload> type() { return TYPE; }
}
