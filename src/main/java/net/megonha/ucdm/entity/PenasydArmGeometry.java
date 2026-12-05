package net.megonha.ucdm.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class PenasydArmGeometry {
    public static final Vec3 EMITTER_PIXELS = new Vec3(0, 24.5, -2);
    private static final float[][] ARMS = {
        {-12, -69, -8, 0, 0.3927F, -2.0866F, 25.6194F, 1},
        {12, -69, -8, 0, -0.3927F, 2.0866F, 25.6194F, 1},
        {-9, -62, -10, -0.1745F, 0.3054F, -0.3208F, 24.8694F, 1.1656F},
        {9, -62, -10, -0.1745F, -0.3054F, 0.3208F, 24.8694F, 1.1656F}
    };
    private PenasydArmGeometry() { }
    public static Vec3 modelPosition(int index) {
        float[] a = ARMS[index];
        var matrix = new Matrix4f().translate(0, 24 / 16F, 9 / 16F)
                .translate(a[0] / 16, a[1] / 16, a[2] / 16).rotateZYX(a[4], 0, a[3] - (float) Math.PI / 2)
                .translate(a[5] / 16, a[6] / 16, a[7] / 16).rotateX(-0.7854F);
        Vector3f p = matrix.transformPosition(new Vector3f((float) EMITTER_PIXELS.x / 16, (float) EMITTER_PIXELS.y / 16, (float) EMITTER_PIXELS.z / 16));
        return new Vec3(p.x, p.y, p.z);
    }
    public static Vec3 worldPosition(PenasydEntity entity, int index, float partial) {
        Vec3 local = modelPosition(index).add(0, -1.501, 0).multiply(-1, -1, 1);
        double angle = Math.toRadians(180 - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot));
        Vec3 rotated = new Vec3(local.x * Math.cos(angle) + local.z * Math.sin(angle), local.y, -local.x * Math.sin(angle) + local.z * Math.cos(angle));
        return new Vec3(Mth.lerp(partial, entity.xOld, entity.getX()), Mth.lerp(partial, entity.yOld, entity.getY()), Mth.lerp(partial, entity.zOld, entity.getZ())).add(rotated);
    }
}
