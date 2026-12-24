package net.megonha.ucdm.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Where Gaia's jaws are, in the animation under way: her Solar Ray and her Floral Bombs come out of them. */
public final class GaiaHeadGeometry {
    /** The jaws inside the head bone, in model pixels from its pivot (BOCA in Recursos/gaia/exportar_modelo.py). */
    public static final Vec3 MOUTH_PIXELS = new Vec3(0, 3, -27);
    private GaiaHeadGeometry() { }

    /** How many degrees further down than in the animation she turns the head to face a target {@code pitch} degrees below her. */
    public static float aim(MaterNaturaGaiaEntity gaia, float pitch, float partialTick) {
        if (!gaia.isSpitting()) return 0;
        return Mth.clamp(pitch - GaiaPaths.of(gaia.animation()).aim(), -25, 40) * Mth.clamp(gaia.animationTicks(partialTick) / 10F, 0, 1);
    }

    /** The jaws, in blocks to her right, up and ahead of her feet. */
    static Vec3 mouth(MaterNaturaGaiaEntity gaia, float partialTick) {
        String name = gaia.animation() == null ? gaia.stance() : gaia.animation();
        float tick = gaia.animation() == null ? name.equals("andar") ? gaia.strideTicks(partialTick) : gaia.tickCount + partialTick : gaia.animationTicks(partialTick);
        GaiaPaths.Path path = GaiaPaths.of(name);
        Vec3 mouth = path.at(path.mouth(), tick), neck = path.at(path.neck(), tick), snout = mouth.subtract(neck);
        double down = Math.toRadians(aim(gaia, Mth.lerp(partialTick, gaia.xRotO, gaia.getXRot()), partialTick)), sin = Math.sin(down), cos = Math.cos(down);
        return neck.add(snout.x, snout.y * cos - snout.z * sin, snout.z * cos + snout.y * sin);
    }

    static Vec3 mouthInWorld(MaterNaturaGaiaEntity gaia, float partialTick) {
        Vec3 at = mouth(gaia, partialTick);
        return new Vec3(Mth.lerp(partialTick, gaia.xOld, gaia.getX()), Mth.lerp(partialTick, gaia.yOld, gaia.getY()), Mth.lerp(partialTick, gaia.zOld, gaia.getZ()))
                .add(BodyPart.offset(Mth.rotLerp(partialTick, gaia.yBodyRotO, gaia.yBodyRot), at.x, at.y, at.z));
    }
}
