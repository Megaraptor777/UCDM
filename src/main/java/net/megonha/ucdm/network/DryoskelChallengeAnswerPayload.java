package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DryoskelChallengeAnswerPayload(boolean accepted) implements CustomPacketPayload {
    public static final Type<DryoskelChallengeAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_challenge_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DryoskelChallengeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DryoskelChallengeAnswerPayload::accepted, DryoskelChallengeAnswerPayload::new);
    @Override public Type<DryoskelChallengeAnswerPayload> type() { return TYPE; }
}
