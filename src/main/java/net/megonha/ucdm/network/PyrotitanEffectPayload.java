package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Something of Pyrotitan's to draw for {@code ticks}, in one of his four fires. A jet or a chain leaves his {@code anchor}
 * (ElectroniteArcPayload's palms); a chain ends on the {@code target}. The rest lie in the world at {@code from}, {@code size}
 * blocks wide.
 */
public record PyrotitanEffectPayload(int kind, int caster, int anchor, int target, int fire, Vec3 from, Vec3 to, float size, int ticks) implements CustomPacketPayload {
    public static final int JET = 0,   // this tick's fire from one palm, sent as far as {@code to}
            CHAIN = 1,
            GEYSER_MARK = 2, GEYSER = 3,   // where a column of magma will come up; the column, as high as {@code to}
            DIVE_MARK = 4,   // where he will fall: it follows his prey until he dives
            ASH = 5,   // the cloud of the Gale of Ashes
            CRACKS = 6;   // the frozen lava splitting open in the four fires, before he bursts out
    public static final Type<PyrotitanEffectPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "pyrotitan_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PyrotitanEffectPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public PyrotitanEffectPayload decode(RegistryFriendlyByteBuf buffer) {
            return new PyrotitanEffectPayload(buffer.readByte(), buffer.readVarInt(), buffer.readByte(), buffer.readVarInt(), buffer.readByte(),
                    buffer.readVec3(), buffer.readVec3(), buffer.readFloat(), buffer.readVarInt());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, PyrotitanEffectPayload value) {
            buffer.writeByte(value.kind); buffer.writeVarInt(value.caster); buffer.writeByte(value.anchor); buffer.writeVarInt(value.target); buffer.writeByte(value.fire);
            buffer.writeVec3(value.from); buffer.writeVec3(value.to); buffer.writeFloat(value.size); buffer.writeVarInt(value.ticks);
        }
    };
    @Override public Type<PyrotitanEffectPayload> type() { return TYPE; }
}
