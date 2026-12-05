package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to desktop: the map app's picture (packed vanilla map colours) around a point, at a scale. */
public record ComputerMapPayload(BlockPos pos, int x, int z, int scale, byte[] pixels) implements CustomPacketPayload {
    public static final Type<ComputerMapPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "computer_map"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComputerMapPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public ComputerMapPayload decode(RegistryFriendlyByteBuf buffer) {
            return new ComputerMapPayload(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readByteArray(1 << 16));
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ComputerMapPayload value) {
            buffer.writeBlockPos(value.pos); buffer.writeVarInt(value.x); buffer.writeVarInt(value.z); buffer.writeVarInt(value.scale); buffer.writeByteArray(value.pixels);
        }
    };
    @Override public Type<ComputerMapPayload> type() { return TYPE; }
}
