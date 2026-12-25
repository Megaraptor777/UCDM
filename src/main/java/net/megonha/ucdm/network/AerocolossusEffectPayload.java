package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Something of Aerocolossus's to draw for {@code ticks}, {@code size} blocks across from its middle, at {@code from} or on the way {@code to}. */
public record AerocolossusEffectPayload(int kind, int caster, Vec3 from, Vec3 to, float size, int ticks) implements CustomPacketPayload {
    public static final int RING = 0,   // a ring of air opening round {@code from}; {@code to} is the way it faces
            BLADE_LEVEL = 2, BLADE_UPRIGHT = 3,   // a blade of air flying along it
            DOWNBURST_MARK = 4, DOWNBURST = 5,   // the circle on the ground; the column of air that comes down on it from {@code to}
            CRACKS = 6,   // the ground splitting before it bursts out
            SCREAM = 7,   // the cone of its scream
            VACUUM = 8, VACUUM_BOOM = 9,   // the sphere it empties, round its body; and all that air coming back
            CLOUD_EYE = 10;   // the giant eye that opens in the clouds and looks at {@code to}
    public static final Type<AerocolossusEffectPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "aerocolossus_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AerocolossusEffectPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public AerocolossusEffectPayload decode(RegistryFriendlyByteBuf buffer) {
            return new AerocolossusEffectPayload(buffer.readByte(), buffer.readVarInt(), buffer.readVec3(), buffer.readVec3(), buffer.readFloat(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, AerocolossusEffectPayload value) {
            buffer.writeByte(value.kind); buffer.writeVarInt(value.caster); buffer.writeVec3(value.from); buffer.writeVec3(value.to); buffer.writeFloat(value.size); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<AerocolossusEffectPayload> type() { return TYPE; }
}
