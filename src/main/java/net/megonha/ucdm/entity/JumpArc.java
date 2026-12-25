package net.megonha.ucdm.entity;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Working out, before it leaves the ground, whether a creature's jump gets where it is going (the great apes and the Chupacabra). */
final class JumpArc {
    private JumpArc() { }

    /** A jump of that upward speed that covers {@code flat} blocks and comes down {@code rise} above here, if its body fits all the way; null if not. It goes through the blocks that {@code passes}. */
    static Vec3 find(Mob mob, Vec3 way, double flat, double rise, double up, double fastest, Predicate<BlockState> passes) {
        double gravity = mob.getGravity(), y = 0, vy = up; int ticks = 0;
        while (ticks < 50) { y += vy; ticks++; vy = (vy - gravity) * 0.98; if (vy < 0 && y <= rise) break; }
        double top = 0, v = up; for (double h = 0; v > 0; v = (v - gravity) * 0.98) top = h += v;
        double speed = flat * 0.09 / (1 - Math.pow(0.91, ticks));
        if (top < rise + 0.3 || speed > fastest) return null;
        AABB box = mob.getBoundingBox().deflate(0.15, 0, 0.15).move(0, 0.1, 0); double x = 0, vx = speed; y = 0; vy = up;
        for (int i = 1; i <= ticks - 2; i++) {
            x += vx; y += vy; vx *= 0.91; vy = (vy - gravity) * 0.98;
            if (i % 2 == 0 && blocked(mob, box.move(way.x * x, y, way.z * x), passes)) return null;
        }
        return new Vec3(way.x * speed, up, way.z * speed);
    }
    private static boolean blocked(Mob mob, AABB box, Predicate<BlockState> passes) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = mob.level().getBlockState(pos);
            if (!state.isAir() && !passes.test(state) && state.getCollisionShape(mob.level(), pos).toAabbs().stream().anyMatch(part -> part.move(pos).intersects(box))) return true;
        }
        return false;
    }
    /** Solid ground at most {@code drop} blocks under that spot, and neither lava, fire nor deep water on it. */
    static boolean safeAt(Mob mob, Vec3 at, int drop) {
        var level = mob.level(); BlockPos pos = BlockPos.containing(at.x, at.y + 0.2, at.z);
        for (int i = 0; i <= drop; i++, pos = pos.below()) {
            var fluid = level.getFluidState(pos);
            if (fluid.is(FluidTags.LAVA) || fluid.is(FluidTags.WATER) && level.getFluidState(pos.below()).is(FluidTags.WATER)) return false;
            PathType type = WalkNodeEvaluator.getPathTypeStatic(mob, pos);
            if (type == PathType.DAMAGE_FIRE || type == PathType.DAMAGE_OTHER || type == PathType.LAVA) return false;
            if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) return !level.getFluidState(pos.below()).is(FluidTags.LAVA);
        }
        return false;
    }
}
