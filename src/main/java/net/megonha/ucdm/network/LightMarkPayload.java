package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Light drawn on the world ahead of one of Monochromatic's blows (or Made In Sauron's), for {@code ticks}: where his meteor, a spear of light or an
 * echo's blow will land ({@code from}, {@code radius}), or the path of a light-speed charge ({@code from} to {@code to}).
 */
public record LightMarkPayload(int kind, Vec3 from, Vec3 to, float radius, int ticks) implements CustomPacketPayload {
    public static final int METEOR = 0, SPEAR = 1, DASH = 2, ECHO = 3,
            EMBER = 4;   // Made In Sauron: where a meteor, his leap or his quake will strike
    public static final Type<LightMarkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "light_mark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LightMarkPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public LightMarkPayload decode(RegistryFriendlyByteBuf buffer) {
            return new LightMarkPayload(buffer.readByte(), buffer.readVec3(), buffer.readVec3(), buffer.readFloat(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, LightMarkPayload value) {
            buffer.writeByte(value.kind); buffer.writeVec3(value.from); buffer.writeVec3(value.to); buffer.writeFloat(value.radius); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<LightMarkPayload> type() { return TYPE; }
}
