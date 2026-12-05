package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record ChromaticBeamPayload(int entityId, int targetId, Vec3 left, Vec3 right, Vec3 leftEnd, Vec3 rightEnd) implements CustomPacketPayload {
    public static final Type<ChromaticBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chromatic_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChromaticBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        private Vec3 read(RegistryFriendlyByteBuf buffer) { return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()); }
        private void write(RegistryFriendlyByteBuf buffer, Vec3 point) { buffer.writeDouble(point.x); buffer.writeDouble(point.y); buffer.writeDouble(point.z); }
        @Override public ChromaticBeamPayload decode(RegistryFriendlyByteBuf buffer) {
            return new ChromaticBeamPayload(buffer.readVarInt(), buffer.readVarInt(), read(buffer), read(buffer), read(buffer), read(buffer));
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ChromaticBeamPayload payload) {
            buffer.writeVarInt(payload.entityId); buffer.writeVarInt(payload.targetId);
            write(buffer, payload.left); write(buffer, payload.right); write(buffer, payload.leftEnd); write(buffer, payload.rightEnd);
        }
    };
    @Override public Type<ChromaticBeamPayload> type() { return TYPE; }
}
