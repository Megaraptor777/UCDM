package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SolarBeamGeometry {
    public static final double MAX_RANGE = 64;
    private SolarBeamGeometry() { }

    public static Vec3 limitEnd(Vec3 start, Vec3 target) {
        Vec3 difference = target.subtract(start);
        return difference.lengthSqr() > MAX_RANGE * MAX_RANGE ? start.add(difference.normalize().scale(MAX_RANGE)) : target;
    }

    /** Match the server's strong-block stopping rule without performing client-side destruction. */
    public static Vec3 visualEnd(Level level, Vec3 start, Vec3 target) {
        Vec3 desired = limitEnd(start, target), difference = desired.subtract(start);
        double length = difference.length();
        Vec3 direction = difference.normalize(), last = start;
        for (int i = 0; i <= Math.ceil(length * 2); i++) {
            Vec3 point = start.add(direction.scale(Math.min(length, i * 0.5)));
            BlockPos pos = BlockPos.containing(point);
            if (!level.hasChunkAt(pos)) return last;
            var state = level.getBlockState(pos);
            if (!state.isAir() && state.isSolidRender(level, pos)) {
                float hardness = state.getDestroySpeed(level, pos);
                if (state.is(Blocks.BEDROCK) || hardness < 0 || hardness > 3 || level.getBlockEntity(pos) != null) return point;
            }
            last = point;
        }
        return desired;
    }

    /** Always perpendicular, including when the beam points straight at the camera. */
    public static Vec3 widthAxis(Vec3 direction) {
        Vec3 axis = Math.abs(direction.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        return direction.cross(axis).normalize();
    }
}
