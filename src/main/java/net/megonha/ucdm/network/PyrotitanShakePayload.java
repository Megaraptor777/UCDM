package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The ground shaking under Pyrotitan's blows (the Nuclear Dive, the Seismic Hammer, the boulder and the Supernova): the
 * camera of every player within {@code radius} blocks of {@code center} trembles for {@code ticks}, harder the closer.
 */
public record PyrotitanShakePayload(Vec3 center, float radius, float strength, int ticks) implements CustomPacketPayload {
    public static final Type<PyrotitanShakePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "pyrotitan_shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PyrotitanShakePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public PyrotitanShakePayload decode(RegistryFriendlyByteBuf buffer) {
            return new PyrotitanShakePayload(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readFloat(), buffer.readFloat(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, PyrotitanShakePayload value) {
            buffer.writeDouble(value.center.x); buffer.writeDouble(value.center.y); buffer.writeDouble(value.center.z);
            buffer.writeFloat(value.radius); buffer.writeFloat(value.strength); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<PyrotitanShakePayload> type() { return TYPE; }
}
