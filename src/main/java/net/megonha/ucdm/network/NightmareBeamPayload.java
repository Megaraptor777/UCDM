package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** One tick of Kakareko's eye laser: caster, target and the server-side origin/end used as a fallback. */
public record NightmareBeamPayload(int entityId, int targetId, Vec3 origin, Vec3 end) implements CustomPacketPayload {
    public static final Type<NightmareBeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "nightmare_beam"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NightmareBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        private Vec3 read(RegistryFriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
        private void write(RegistryFriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
        @Override public NightmareBeamPayload decode(RegistryFriendlyByteBuf b) { return new NightmareBeamPayload(b.readVarInt(), b.readVarInt(), read(b), read(b)); }
        @Override public void encode(RegistryFriendlyByteBuf b, NightmareBeamPayload p) { b.writeVarInt(p.entityId); b.writeVarInt(p.targetId); write(b, p.origin); write(b, p.end); }
    };
    @Override public Type<NightmareBeamPayload> type() { return TYPE; }
}
