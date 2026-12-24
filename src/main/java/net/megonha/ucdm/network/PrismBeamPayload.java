package net.megonha.ucdm.network;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Monochromatic's Living Prism on one tick: the ray from his hands, off each mirror of light, to where it dies. */
public record PrismBeamPayload(int entityId, List<Vec3> points) implements CustomPacketPayload {
    public static final Type<PrismBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "prism_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PrismBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public PrismBeamPayload decode(RegistryFriendlyByteBuf buffer) {
            int entity = buffer.readVarInt(), size = Math.min(8, buffer.readByte());
            List<Vec3> points = new ArrayList<>();
            for (int i = 0; i < size; i++) points.add(buffer.readVec3());
            return new PrismBeamPayload(entity, points);
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, PrismBeamPayload value) {
            buffer.writeVarInt(value.entityId); buffer.writeByte(value.points.size());
            for (Vec3 point : value.points) buffer.writeVec3(point);
        }
    };
    @Override public Type<PrismBeamPayload> type() { return TYPE; }
}
