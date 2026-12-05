package net.megonha.ucdm.network;

import java.util.List;
import java.util.ArrayList;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record GoldBeamPayload(int entityId, int targetId, List<Vec3> origins, List<Vec3> ends) implements CustomPacketPayload {
    public GoldBeamPayload {
        origins = List.copyOf(origins); ends = List.copyOf(ends);
        if (origins.size() != 4 || ends.size() != 4) throw new IllegalArgumentException("Penasyd requires four beam arms");
    }
    public static final Type<GoldBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gold_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GoldBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        private Vec3 read(RegistryFriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
        @Override public GoldBeamPayload decode(RegistryFriendlyByteBuf b) {
            int entity = b.readVarInt(), target = b.readVarInt(); var origins = new ArrayList<Vec3>(); var ends = new ArrayList<Vec3>();
            for (int i = 0; i < 4; i++) origins.add(read(b)); for (int i = 0; i < 4; i++) ends.add(read(b));
            return new GoldBeamPayload(entity, target, origins, ends);
        }
        @Override public void encode(RegistryFriendlyByteBuf b, GoldBeamPayload p) {
            b.writeVarInt(p.entityId); b.writeVarInt(p.targetId);
            for (Vec3 point : p.origins) { b.writeDouble(point.x); b.writeDouble(point.y); b.writeDouble(point.z); }
            for (Vec3 point : p.ends) { b.writeDouble(point.x); b.writeDouble(point.y); b.writeDouble(point.z); }
        }
    };
    @Override public Type<GoldBeamPayload> type() { return TYPE; }
}
