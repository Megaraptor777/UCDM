package net.megonha.ucdm.network;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Penasyd's four beams: the palms they leave, where they meet, and where the one they make of it ends. */
public record GoldBeamPayload(int entityId, List<Vec3> origins, Vec3 meet, Vec3 end) implements CustomPacketPayload {
    public GoldBeamPayload {
        origins = List.copyOf(origins);
        if (origins.size() != 4) throw new IllegalArgumentException("Penasyd requires four beam arms");
    }
    public static final Type<GoldBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "gold_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GoldBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public GoldBeamPayload decode(RegistryFriendlyByteBuf b) {
            int entity = b.readVarInt(); var origins = new ArrayList<Vec3>(); for (int i = 0; i < 4; i++) origins.add(b.readVec3());
            return new GoldBeamPayload(entity, origins, b.readVec3(), b.readVec3());
        }
        @Override public void encode(RegistryFriendlyByteBuf b, GoldBeamPayload p) { b.writeVarInt(p.entityId); p.origins.forEach(b::writeVec3); b.writeVec3(p.meet); b.writeVec3(p.end); }
    };
    @Override public Type<GoldBeamPayload> type() { return TYPE; }
}
