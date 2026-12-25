package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** One of the two pits Zasworder goes through: it opens on the ground at {@code center} and shuts {@code ticks} later. */
public record RustPortalPayload(Vec3 center, float radius, int ticks) implements CustomPacketPayload {
    public static final Type<RustPortalPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rust_portal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RustPortalPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public RustPortalPayload decode(RegistryFriendlyByteBuf buffer) {
            return new RustPortalPayload(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readFloat(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, RustPortalPayload value) {
            buffer.writeDouble(value.center.x); buffer.writeDouble(value.center.y); buffer.writeDouble(value.center.z);
            buffer.writeFloat(value.radius); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<RustPortalPayload> type() { return TYPE; }
}
