package net.megonha.ucdm.network;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * One of Electronite's energy lines (a lightning bolt, a turret tracer, the crown laser, the taser or a harpoon rope) or
 * one of Scathrax's jets of black blood, or one of Nexus Drake's violet lines (chest laser, drone beam, tracer).
 * The client starts it at the animated anchor on the model (hand, chest, crown, turret or mechanical arm) when it has
 * one, falling back to {@code start}; it ends at the live target entity when {@code targetId} is valid, else at {@code end}.
 */
public record ElectroniteArcPayload(int casterId, int kind, int anchor, int targetId, Vec3 start, Vec3 end, int ticks) implements CustomPacketPayload {
    public static final int LIGHTNING_BLUE = 0, LIGHTNING_YELLOW = 1, TRACER = 2, LASER = 3, TASER = 4, HARPOON = 5, BLOOD_JET = 6,
            VIOLET_LASER = 7, VIOLET_BEAM = 8, VIOLET_TRACER = 9, POISON_JET = 10, VINE_ROPE = 11, GAMMA_RAY = 12, DEATH_RAY = 13, TELEKINESIS = 14, GOLEM_LASER = 15, GOLEM_LASER_BIG = 16,
            FLAME_JET = 17, MAYFLY_STREAK = 18,
            ABSORB_BEAM = 23,   // Rocket Tyrant's Absorption Ray
            AERO_BEAM = 24,   // Aerocolossus's Ocular Energy Ray
            SAURON_JET = 25,   // Made In Sauron's flamethrower
            GOLD_THREAD = 26, GOLD_RAY = 27;   // Xal'thurion: where a cut will pass, and the second of the Five Signs
    /** King Lurker's forehead holds three anchors, one per Gamma Ray beam, so the three beams never replace each other. */
    public static final int NONE = 0, RIGHT_HAND = 1, LEFT_HAND = 2, CHEST = 3, CROWN = 4, RIGHT_TURRET = 5, LEFT_TURRET = 6, ARM_TIP = 7, FOREHEAD = 8,
            EYE = 11, TELEKINESIS_ANCHOR = 17, GOLEM_EYE = 21, SAURO_MOUTH = 22,
            PYRO_RIGHT_HAND = 23, PYRO_LEFT_HAND = 24, ROCKET_HAND = 25, AERO_EYE = 26, SAURON_MOUTH = 27, SAURON_RIGHT_HAND = 28, SAURON_LEFT_HAND = 29, PALM = 30;   // Xal'thurion: six eye anchors (11-16), and one telekinesis line per held victim (17-20)
    public static final Type<ElectroniteArcPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "electronite_arc"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ElectroniteArcPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public ElectroniteArcPayload decode(RegistryFriendlyByteBuf buffer) {
            return new ElectroniteArcPayload(buffer.readVarInt(), buffer.readByte(), buffer.readByte(), buffer.readVarInt(),
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readByte());
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ElectroniteArcPayload value) {
            buffer.writeVarInt(value.casterId); buffer.writeByte(value.kind); buffer.writeByte(value.anchor); buffer.writeVarInt(value.targetId);
            buffer.writeDouble(value.start.x); buffer.writeDouble(value.start.y); buffer.writeDouble(value.start.z);
            buffer.writeDouble(value.end.x); buffer.writeDouble(value.end.y); buffer.writeDouble(value.end.z);
            buffer.writeByte(value.ticks);
        }
    };
    @Override public Type<ElectroniteArcPayload> type() { return TYPE; }
}
