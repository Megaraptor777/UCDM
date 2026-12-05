package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to desktop: the whole state of a UCDM computer's system, and the feedback line of the last action (or empty). */
public record ComputerStatePayload(BlockPos pos, CompoundTag state, String feedback) implements CustomPacketPayload {
    public static final Type<ComputerStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "computer_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComputerStatePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public ComputerStatePayload decode(RegistryFriendlyByteBuf buffer) { return new ComputerStatePayload(buffer.readBlockPos(), buffer.readNbt(), buffer.readUtf(64)); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ComputerStatePayload value) { buffer.writeBlockPos(value.pos); buffer.writeNbt(value.state); buffer.writeUtf(value.feedback, 64); }
    };
    @Override public Type<ComputerStatePayload> type() { return TYPE; }
}
