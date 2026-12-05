package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record SolarBeamPayload(int entityId, int targetId, Vec3 start, Vec3 end) implements CustomPacketPayload {
    public static final Type<SolarBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "solar_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SolarBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public SolarBeamPayload decode(RegistryFriendlyByteBuf buffer) {
            return new SolarBeamPayload(buffer.readVarInt(), buffer.readVarInt(), new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, SolarBeamPayload value) {
            buffer.writeVarInt(value.entityId());
            buffer.writeVarInt(value.targetId());
            buffer.writeDouble(value.start.x); buffer.writeDouble(value.start.y); buffer.writeDouble(value.start.z);
            buffer.writeDouble(value.end.x); buffer.writeDouble(value.end.y); buffer.writeDouble(value.end.z);
        }
    };
    @Override public Type<SolarBeamPayload> type() { return TYPE; }
}
