package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Opens (or refreshes) the supercomputer terminal: the current lock, how the last answer went and the stored energy. */
public record SupercomputerScreenPayload(BlockPos pos, int stage, Component prompt, Component feedback, boolean reveal, int energy) implements CustomPacketPayload {
    public static final Type<SupercomputerScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "supercomputer_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SupercomputerScreenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SupercomputerScreenPayload::pos,
            ByteBufCodecs.VAR_INT, SupercomputerScreenPayload::stage,
            ComponentSerialization.TRUSTED_STREAM_CODEC, SupercomputerScreenPayload::prompt,
            ComponentSerialization.TRUSTED_STREAM_CODEC, SupercomputerScreenPayload::feedback,
            ByteBufCodecs.BOOL, SupercomputerScreenPayload::reveal,
            ByteBufCodecs.VAR_INT, SupercomputerScreenPayload::energy,
            SupercomputerScreenPayload::new);
    @Override public Type<SupercomputerScreenPayload> type() { return TYPE; }
}
