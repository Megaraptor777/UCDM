package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Desktop to server: one action of the UCDM computer's system ({@code kind}, with its arguments). */
public record ComputerActionPayload(BlockPos pos, String kind, CompoundTag args) implements CustomPacketPayload {
    public static final Type<ComputerActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "computer_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComputerActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public ComputerActionPayload decode(RegistryFriendlyByteBuf buffer) { return new ComputerActionPayload(buffer.readBlockPos(), buffer.readUtf(32), buffer.readNbt()); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ComputerActionPayload value) { buffer.writeBlockPos(value.pos); buffer.writeUtf(value.kind, 32); buffer.writeNbt(value.args); }
    };
    @Override public Type<ComputerActionPayload> type() { return TYPE; }
}
