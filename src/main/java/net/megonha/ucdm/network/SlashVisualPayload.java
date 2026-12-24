package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record SlashVisualPayload(Vec3 origin, Vec3 direction, float reach, float halfWidth, boolean vertical, boolean circular, int style, float roll) implements CustomPacketPayload {
    /** Palettes: Zasworder's white-rimmed black tear, Scathrax's crimson-rimmed black blood, or Xal'thurion's gold-rimmed black cut. */
    public static final int VOID = 0, BLOOD = 1, DEMON = 2;
    /** Sageki Kyiozaki's Invisible Dimensional Cuts: no blade is seen, only a faint seam left in the air where it passed. */
    public static final int INVISIBLE = 3;
    /** A ring as wide as Zasworder's Primordial Slash opens slowly, one tick at a time, and hurts where it is seen to pass. */
    public static final int WIDE_RING_TICKS = 25;
    public boolean wide() { return circular && reach > 30; }
    /** {@code roll} turns the blade round its path, in radians, on top of lying flat or standing ({@code vertical}). */
    public SlashVisualPayload(Vec3 origin, Vec3 direction, float reach, float halfWidth, boolean vertical, boolean circular, int style) { this(origin, direction, reach, halfWidth, vertical, circular, style, 0); }
    public static final Type<SlashVisualPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "slash_visual"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SlashVisualPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public SlashVisualPayload decode(RegistryFriendlyByteBuf buffer) {
            Vec3 origin = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            Vec3 direction = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            return new SlashVisualPayload(origin, direction, buffer.readFloat(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean(), buffer.readByte(), buffer.readFloat());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, SlashVisualPayload value) {
            buffer.writeDouble(value.origin.x); buffer.writeDouble(value.origin.y); buffer.writeDouble(value.origin.z);
            buffer.writeDouble(value.direction.x); buffer.writeDouble(value.direction.y); buffer.writeDouble(value.direction.z);
            buffer.writeFloat(value.reach); buffer.writeFloat(value.halfWidth);
            buffer.writeBoolean(value.vertical); buffer.writeBoolean(value.circular); buffer.writeByte(value.style); buffer.writeFloat(value.roll);
        }
    };
    @Override public Type<SlashVisualPayload> type() { return TYPE; }
}
