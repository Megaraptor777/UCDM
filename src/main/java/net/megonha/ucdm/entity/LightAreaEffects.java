package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Queue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class LightAreaEffects {
    public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1, 0.82F, 0.2F), 2);
    public static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.55F, 0.9F, 1), 2);
    private LightAreaEffects() { }
    public static void queueSphere(BlockPos center, int radius, Queue<BlockPos> queue) {
        int squared = radius * radius;
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) for (int z = -radius; z <= radius; z++)
            if (x * x + y * y + z * z <= squared) queue.add(center.offset(x, y, z));
    }
    public static void breakBatch(ServerLevel level, Entity source, Queue<BlockPos> queue, int limit) {
        for (int i = 0; i < limit && !queue.isEmpty(); i++) {
            BlockPos pos = queue.remove();
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(level, pos) >= 0) level.destroyBlock(pos, false, source);
        }
    }
    public static void goldenSphere(ServerLevel level, Vec3 center, int radius) {
        for (int plane = 0; plane < 3; plane++) for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36, first = Math.cos(a) * radius, second = Math.sin(a) * radius;
            Vec3 point = center.add(plane == 0 ? 0 : first, plane == 1 ? 0 : (plane == 0 ? first : second), plane == 2 ? 0 : second);
            level.sendParticles(GOLD, point.x, point.y, point.z, 2, 0.2, 0.2, 0.2, 0);
        }
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 150, radius * 0.7, radius * 0.7, radius * 0.7, 0.04);
    }
    public static void whiteHole(ServerLevel level, Vec3 center, double phase) {
        double radius = Math.max(0.15, 4 * (1 - phase));
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6 + phase * Math.PI * 4;
            Vec3 point = center.add(Math.cos(angle) * radius, Math.sin(angle) * radius, Math.sin(angle * 2) * radius * 0.4);
            level.sendParticles(i % 2 == 0 ? GOLD : BLUE, point.x, point.y, point.z, 2, 0.1, 0.1, 0.1, 0);
        }
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 20, radius * 0.3, radius * 0.3, radius * 0.3, 0.03);
    }
    public static void scatterLights(ServerLevel level, BlockPos center, int radius, int samples) {
        var columns = new HashSet<BlockPos>();
        int placed = 0;
        for (int attempt = 0; attempt < samples * 4 && placed < samples; attempt++) {
            int x = level.random.nextInt(radius * 2 + 1) - radius, z = level.random.nextInt(radius * 2 + 1) - radius;
            if (x * x + z * z > radius * radius) continue;
            BlockPos column = center.offset(x, 0, z);
            if (!level.hasChunkAt(column) || !columns.add(column)) continue;
            BlockPos surface = column.above(12);
            for (int down = 0; down < 64 && surface.getY() > level.getMinBuildHeight() && level.getBlockState(surface).canBeReplaced(); down++) surface = surface.below();
            BlockPos position = surface.above();
            if (!level.isEmptyBlock(position) || level.getBlockState(surface).canBeReplaced()) continue;
            var block = switch (placed % 20) {
                case 14, 15, 16, 17 -> Blocks.SEA_LANTERN;
                case 18 -> Blocks.TORCH;
                case 19 -> Blocks.LANTERN;
                default -> Blocks.GLOWSTONE;
            };
            var state = block.defaultBlockState();
            if (state.canSurvive(level, position)) { level.setBlockAndUpdate(position, state); placed++; }
        }
    }
}
