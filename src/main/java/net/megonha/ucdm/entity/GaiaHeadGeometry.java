package net.megonha.ucdm.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Coordinates from the supplied Blockbench head, expressed in model pixels. */
public final class GaiaHeadGeometry {
    public static final Vec3 EMITTER_PIXELS = new Vec3(0, -3.7196, -12.6527);
    private GaiaHeadGeometry() { }

    public static float clampSolarPitch(float pitch) { return Mth.clamp(pitch, -8, 8); }
    public static float clampSolarYaw(float yaw) { return Mth.clamp(yaw, -35, 35); }

    public static Vec3 solarEmitterModelPosition(float ageInTicks, float headYaw, float headPitch) {
        // Keep the connected flight pose, excluding the attack's large head translations and added 15-degree tilt.
        return emitterModelPosition(ageInTicks, -1, clampSolarYaw(headYaw), clampSolarPitch(headPitch));
    }

    public static Vec3 emitterModelPosition(float ageInTicks, float attackSeconds, float headYaw, float headPitch) {
        double phase = (ageInTicks % 20) / 20.0;
        double triangle = phase <= 0.5 ? phase * 2 : (1 - phase) * 2;
        double flyRotation = 10 + triangle * 2.5;
        double flyZ = 26 - triangle * 2;
        double attackRotation = 0, attackY = 0, attackZ = 0;
        if (attackSeconds >= 0) {
            double first = Math.min(1, attackSeconds / 0.25);
            double second = Math.max(0, Math.min(1, (attackSeconds - 0.25) / 0.25));
            attackRotation = attackSeconds <= 0.25 ? 2.5 + first * 5 : 7.5 + second * 7.5;
            attackY = attackSeconds <= 0.25 ? 9 - first * 22 : -13 + second * 13;
            attackZ = attackSeconds <= 0.25 ? 12 - first * 26 : -14 + second * 14;
        }
        Vec3 muzzle = rotateX(EMITTER_PIXELS, 0.1745 + Math.toRadians(flyRotation + attackRotation + headPitch));
        muzzle = rotateY(muzzle, Math.toRadians(headYaw));
        // root -> gaia (0,8,7) -> animated head (0,-34.5,-19.5).
        return muzzle.add(0, 8 - 34.5 - 5 - attackY, 7 - 19.5 + flyZ + attackZ).scale(1.0 / 16);
    }

    public static Vec3 modelToWorld(MaterNaturaGaiaEntity gaia, Vec3 modelPosition, float partialTick) {
        float bodyYaw = Mth.rotLerp(partialTick, gaia.yBodyRotO, gaia.yBodyRot);
        // LivingEntityRenderer's feet offset, mirrored model axes, and Gaia's 3x renderer scale.
        Vec3 local = modelPosition.add(0, -1.501, 0).multiply(-3, -3, 3);
        local = rotateY(local, Math.toRadians(180 - bodyYaw));
        Vec3 position = new Vec3(Mth.lerp(partialTick, gaia.xOld, gaia.getX()), Mth.lerp(partialTick, gaia.yOld, gaia.getY()), Mth.lerp(partialTick, gaia.zOld, gaia.getZ()));
        return position.add(local);
    }

    private static Vec3 rotateX(Vec3 point, double angle) {
        double sine = Math.sin(angle), cosine = Math.cos(angle);
        return new Vec3(point.x, point.y * cosine - point.z * sine, point.y * sine + point.z * cosine);
    }
    private static Vec3 rotateY(Vec3 point, double angle) {
        double sine = Math.sin(angle), cosine = Math.cos(angle);
        return new Vec3(point.x * cosine + point.z * sine, point.y, -point.x * sine + point.z * cosine);
    }
}
