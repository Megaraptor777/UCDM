package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ChromaticBeamGeometry {
    private ChromaticBeamGeometry() { }
    public static Vec3 visualEnd(Level level, Vec3 origin, Vec3 target) {
        Vec3 delta = target.subtract(origin), direction = delta.normalize();
        double range = Math.min(128, delta.length()); Vec3 last = origin;
        for (int i = 0; i <= Math.ceil(range * 2); i++) {
            Vec3 point = origin.add(direction.scale(Math.min(range, i * 0.5))); BlockPos pos = BlockPos.containing(point);
            if (!level.hasChunkAt(pos)) return last;
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return point;
            last = point;
        }
        return origin.add(direction.scale(range));
    }
}
