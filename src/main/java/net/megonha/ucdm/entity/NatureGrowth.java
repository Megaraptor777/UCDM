package net.megonha.ucdm.entity;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.phys.AABB;

public final class NatureGrowth {
    private NatureGrowth() { }
    public static void aura(ServerLevel level, BlockPos origin) {
        var animals = level.getEntitiesOfClass(Animal.class, new AABB(origin).inflate(50),
                animal -> animal.isAlive() && animal.getAge() == 0 && animal.blockPosition().distSqr(origin) <= 2500);
        int births = 0;
        for (Animal animal : animals) {
            if (animal.getAge() != 0 || births >= 8) continue;
            for (Animal partner : animals) {
                if (partner == animal || partner.getAge() != 0 || partner.getType() != animal.getType() || animal.distanceToSqr(partner) > 64) continue;
                animal.setInLove(null); partner.setInLove(null);
                if (animal.canMate(partner)) { animal.spawnChildFromBreeding(level, partner); births++; break; }
            }
        }
        grow(level, origin, 50, 24, false);
    }

    public static void grow(ServerLevel level, BlockPos origin, int radius, int samples, boolean floralBomb) {
        var used = new HashSet<BlockPos>();
        int trees = 0;
        for (int i = 0; i < samples; i++) {
            int x = level.random.nextInt(radius * 2 + 1) - radius;
            int z = level.random.nextInt(radius * 2 + 1) - radius;
            if (x * x + z * z > radius * radius) continue;
            BlockPos column = origin.offset(x, 0, z);
            if (!level.hasChunkAt(column)) continue;
            // Find local ground below the aura/impact, including inside caves, rather than a roof in the heightmap.
            BlockPos surface = column.above(4);
            for (int down = 0; down < 64 && surface.getY() > level.getMinBuildHeight(); down++) {
                var state = level.getBlockState(surface);
                if (!state.isAir() && !state.canBeReplaced() && !state.is(BlockTags.LEAVES)) break;
                surface = surface.below();
            }
            if (Math.abs(surface.getY() - origin.getY()) > 64 || !used.add(surface) || level.getBlockEntity(surface) != null) continue;
            var ground = level.getBlockState(surface);
            if (ground.is(Blocks.BEDROCK) || ground.getDestroySpeed(level, surface) < 0 || ground.is(BlockTags.LOGS)) continue;
            if (!floralBomb && !ground.is(BlockTags.DIRT) && !ground.is(Blocks.MOSS_BLOCK)) continue;
            if (ground.isAir() || !ground.getFluidState().isEmpty()) continue;
            level.setBlockAndUpdate(surface, (floralBomb ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState());
            BlockPos plant = surface.above();
            if (!level.getBlockState(plant).canBeReplaced() || !level.getFluidState(plant).isEmpty()) continue;
            boolean treeNearby = floralBomb;
            if (!treeNearby && trees < 2 && i % 8 == 0) {
                for (BlockPos scan : BlockPos.betweenClosed(surface.offset(-5, 1, -5), surface.offset(5, 8, 5))) {
                    if (level.hasChunkAt(scan) && level.getBlockState(scan).is(BlockTags.LOGS)) { treeNearby = true; break; }
                }
            }
            if (trees < 2 && treeNearby && i % 8 == 0) {
                level.setBlockAndUpdate(plant, Blocks.OAK_SAPLING.defaultBlockState());
                SaplingBlock sapling = (SaplingBlock) Blocks.OAK_SAPLING;
                sapling.performBonemeal(level, level.random, plant, level.getBlockState(plant));
                if (level.getBlockState(plant).is(Blocks.OAK_SAPLING)) sapling.performBonemeal(level, level.random, plant, level.getBlockState(plant));
                trees++;
            } else {
                var vegetation = switch (i % 5) {
                    case 0 -> Blocks.DANDELION;
                    case 1 -> Blocks.POPPY;
                    case 2 -> Blocks.ALLIUM;
                    default -> Blocks.SHORT_GRASS;
                };
                if (vegetation.defaultBlockState().canSurvive(level, plant)) level.setBlockAndUpdate(plant, vegetation.defaultBlockState());
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, plant.getX() + 0.5, plant.getY() + 0.5, plant.getZ() + 0.5, 3, 0.3, 0.4, 0.3, 0);
        }
    }
}
