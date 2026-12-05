package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A translucent sphere of energy expanding from {@code center} to {@code radius} blocks over the first half of
 * {@code ticks}, then fading: Electronite's lilac Electromagnetic Pulse and Made In Sauron's blue push / red pull.
 */
public record EnergySpherePayload(Vec3 center, float radius, int color, int ticks) implements CustomPacketPayload {
    public static final Type<EnergySpherePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "energy_sphere"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnergySpherePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public EnergySpherePayload decode(RegistryFriendlyByteBuf buffer) {
            return new EnergySpherePayload(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readFloat(), buffer.readInt(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, EnergySpherePayload value) {
            buffer.writeDouble(value.center.x); buffer.writeDouble(value.center.y); buffer.writeDouble(value.center.z);
            buffer.writeFloat(value.radius); buffer.writeInt(value.color); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<EnergySpherePayload> type() { return TYPE; }
}
