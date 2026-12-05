package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** An answer typed on the supercomputer terminal; checked by the server. */
public record SupercomputerAnswerPayload(BlockPos pos, String answer) implements CustomPacketPayload {
    public static final Type<SupercomputerAnswerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "supercomputer_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SupercomputerAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SupercomputerAnswerPayload::pos,
            ByteBufCodecs.stringUtf8(64), SupercomputerAnswerPayload::answer,
            SupercomputerAnswerPayload::new);
    @Override public Type<SupercomputerAnswerPayload> type() { return TYPE; }
}
