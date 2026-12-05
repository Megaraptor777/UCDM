package net.megonha.ucdm.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Original arm and finger pivots from the supplied model; beam casting holds the arms in this connected forward pose. */
public final class MonochromaticArmGeometry {
    private MonochromaticArmGeometry() { }
    public static Vec3 fingerPoint(boolean right) { return new Vec3(right ? -1.6053 : 1.6053, -0.4672, -12.6285); }
    public static Vec3 emitterModelPosition(boolean right) {
        Matrix4f pose = new Matrix4f().translate(0, 24 / 16F, 0)
                .translate(right ? 8 / 16F : -8 / 16F, -16 / 16F, -16 / 16F).rotateX(0.0436F)
                .translate(right ? 0.5F / 16 : -0.5F / 16, 0.4873F / 16, -16.506F / 16)
                .rotateZYX(right ? 1.5406F : -1.5406F, right ? 0.0853F : -0.0853F, 0.2038F);
        Vec3 point = fingerPoint(right);
        Vector3f transformed = pose.transformPosition(new Vector3f((float) point.x / 16, (float) point.y / 16, (float) point.z / 16));
        return new Vec3(transformed.x, transformed.y, transformed.z);
    }
    public static Vec3 worldPosition(MonochromaticEntity entity, boolean right, float partialTick) {
        Vec3 model = emitterModelPosition(right).add(0, -1.501, 0).multiply(-3, -3, 3);
        double angle = Math.toRadians(180 - Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot));
        Vec3 rotated = new Vec3(model.x * Math.cos(angle) + model.z * Math.sin(angle), model.y,
                -model.x * Math.sin(angle) + model.z * Math.cos(angle));
        return new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()), Mth.lerp(partialTick, entity.yOld, entity.getY()),
                Mth.lerp(partialTick, entity.zOld, entity.getZ())).add(rotated);
    }
}
