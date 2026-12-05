package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Vankyu's ice cave: a huge, open underground chamber under cold biomes. A lumpy ellipsoid is hollowed out and lined
 * with ice, snow, coal, basalt and cold magma; the floor is flattened, icicles hang from the ceiling, basalt columns
 * hold it up, and Vankyu stands guard in the middle.
 * <p>
 * A feature may only write to the 3x3 chunks around the one being decorated, which would cap the cave at ~15 blocks
 * of radius. Instead every cave is fully defined by the world seed (centre, radii, shape, icicles), and each chunk it
 * crosses carves just its own columns, so the pieces join seamlessly whatever the cave's size.
 */
public class IceCaveFeature extends Feature<NoneFeatureConfiguration> {
    static final double SHELL = 1.25, WOBBLE = 0.12;
    /**
     * Spacing like vanilla structures: the world is split into regions of REGION x REGION chunks and only one chunk
     * per region, picked from the world seed, may hold a cave. Picks stay SEPARATION chunks clear of the region's far
     * edges, so caves in neighbouring regions are always at least SEPARATION chunks (256 blocks) apart.
     */
    public static final int REGION = 40, SEPARATION = 16;
    /** Height range of the cave centre, low enough that even the largest cave stays below the surface. */
    static final int MIN_CENTRE_Y = -30, MAX_CENTRE_Y = -12;
    private static final int SALT = 0x1CEC4FE;
    static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ice_cave_biomes"));
    public IceCaveFeature() { super(NoneFeatureConfiguration.CODEC); }

    /** Runs once per chunk in every overworld biome; carves the parts of nearby caves that fall inside this chunk. */
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level(); long seed = level.getSeed();
        ChunkPos chunk = new ChunkPos(context.origin());
        int regionX = Math.floorDiv(chunk.x, REGION), regionZ = Math.floorDiv(chunk.z, REGION);
        boolean carved = false;
        for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
            Cave cave = Cave.of(seed, regionX + ox, regionZ + oz);
            if (!cave.reaches(chunk) || !cave.allowed(level)) continue;
            cave.carve(level, chunk.getMinBlockX(), chunk.getMaxBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockZ());
            if (new ChunkPos(cave.center).equals(chunk)) cave.spawnGuard(level);
            carved = true;
        }
        return carved;
    }

    /** True only for the one chunk of its region chosen to hold a cave. */
    public static boolean isCaveChunk(long seed, int chunkX, int chunkZ) {
        return new ChunkPos(Cave.of(seed, Math.floorDiv(chunkX, REGION), Math.floorDiv(chunkZ, REGION)).center).equals(new ChunkPos(chunkX, chunkZ));
    }

    /** Builds a whole cave at once around a centre (used by tests and commands; world generation goes chunk by chunk). */
    public static boolean generate(WorldGenLevel level, BlockPos center, RandomSource random) {
        Cave cave = new Cave(center, random);
        if (center.getY() - cave.extentY <= level.getMinBuildHeight()) return false;
        cave.carve(level, center.getX() - cave.extentX, center.getX() + cave.extentX, center.getZ() - cave.extentZ, center.getZ() + cave.extentZ);
        cave.spawnGuard(level);
        return true;
    }

    static final class Cave {
        final BlockPos center;
        final int rx, ry, rz, floorY, extentX, extentY, extentZ;
        final float phaseA, phaseB, phaseC;
        final long blockSeed;
        private final RandomSource details;
        private Set<Long> columns;
        private Map<Long, int[]> icicles;

        static Cave of(long seed, int regionX, int regionZ) {
            WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
            random.setLargeFeatureWithSalt(seed, regionX, regionZ, SALT);
            int chunkX = regionX * REGION + random.nextInt(REGION - SEPARATION), chunkZ = regionZ * REGION + random.nextInt(REGION - SEPARATION);
            int y = MIN_CENTRE_Y + random.nextInt(MAX_CENTRE_Y - MIN_CENTRE_Y + 1);
            return new Cave(new BlockPos(chunkX * 16 + 8, y, chunkZ * 16 + 8), random);
        }
        Cave(BlockPos center, RandomSource random) {
            this.center = center;
            rx = 26 + random.nextInt(5); rz = 26 + random.nextInt(5); ry = 13 + random.nextInt(3);
            floorY = center.getY() - (int) (ry * 0.55);
            phaseA = random.nextFloat() * 6.28F; phaseB = random.nextFloat() * 6.28F; phaseC = random.nextFloat() * 6.28F;
            blockSeed = random.nextLong(); details = RandomSource.create(random.nextLong());
            extentX = (int) Math.ceil(rx * (SHELL + WOBBLE)); extentY = (int) Math.ceil(ry * (SHELL + WOBBLE)); extentZ = (int) Math.ceil(rz * (SHELL + WOBBLE));
        }

        double distance(int dx, int dy, int dz) {
            double wobble = WOBBLE * Mth.sin(dx * 0.7F + phaseA) * Mth.cos(dz * 0.6F + phaseB) + 0.08 * Mth.sin(dy * 0.9F + phaseC);
            return Math.sqrt(sq(dx / (double) rx) + sq(dy / (double) ry) + sq(dz / (double) rz)) + wobble;
        }
        boolean interior(int x, int y, int z) { return y > floorY && distance(x - center.getX(), y - center.getY(), z - center.getZ()) < 1; }
        boolean reaches(ChunkPos chunk) {
            return chunk.getMaxBlockX() >= center.getX() - extentX && chunk.getMinBlockX() <= center.getX() + extentX
                    && chunk.getMaxBlockZ() >= center.getZ() - extentZ && chunk.getMinBlockZ() <= center.getZ() + extentZ;
        }
        /**
         * Only under cold biomes (checked at the surface above the centre) and fully above the world's bottom. The
         * centre is usually outside the chunks this generation step may read, and asking the region for a biome there
         * crashes the server ("Requested chunk unavailable during world generation"), so the biome comes straight from
         * the world's biome source, without touching any chunk.
         */
        boolean allowed(WorldGenLevel level) {
            return center.getY() - extentY > level.getMinBuildHeight() + 2
                    && level.getUncachedNoiseBiome(QuartPos.fromBlock(center.getX()), QuartPos.fromBlock(64), QuartPos.fromBlock(center.getZ())).is(BIOMES);
        }

        void carve(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
            details();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = Math.max(minX, center.getX() - extentX); x <= Math.min(maxX, center.getX() + extentX); x++)
                for (int z = Math.max(minZ, center.getZ() - extentZ); z <= Math.min(maxZ, center.getZ() + extentZ); z++)
                    for (int y = center.getY() - extentY; y <= center.getY() + extentY; y++) {
                        BlockState state = stateAt(x, y, z); if (state == null) continue;
                        pos.set(x, y, z);
                        BlockState current = level.getBlockState(pos);
                        if (current.is(Blocks.BEDROCK) || current.getDestroySpeed(level, pos) < 0 || level.getBlockEntity(pos) != null) continue;
                        level.setBlock(pos, state, 2);
                    }
        }
        /** What belongs at a position, or null outside the cave. Block choice hashes the position, so every chunk agrees. */
        BlockState stateAt(int x, int y, int z) {
            double distance = distance(x - center.getX(), y - center.getY(), z - center.getZ());
            if (distance >= SHELL) return null;
            int roll = (int) Math.floorMod(Mth.getSeed(x, y, z) ^ blockSeed, 100L);
            if (distance < 1 && y > floorY) {
                long column = ChunkPos.asLong(x, z);
                if (columns.contains(column)) return Blocks.BASALT.defaultBlockState();
                int[] icicle = icicles.get(column);
                if (icicle != null && y >= icicle[0] && y <= icicle[1]) return (y == icicle[0] ? Blocks.ICE : Blocks.PACKED_ICE).defaultBlockState();
                return Blocks.AIR.defaultBlockState();
            }
            return distance < 1 && y == floorY ? floor(roll) : shell(roll);
        }
        /** Columns and icicles, computed once from the cave's own random so all chunks place them identically. */
        private void details() {
            if (columns != null) return;
            columns = new HashSet<>(); icicles = new HashMap<>();
            RandomSource random = RandomSource.create(blockSeed);
            for (int i = 0; i < 4; i++) {
                double angle = i * Math.PI / 2 + random.nextDouble();
                int bx = center.getX() + (int) (Math.cos(angle) * rx * 0.62), bz = center.getZ() + (int) (Math.sin(angle) * rz * 0.62);
                for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) columns.add(ChunkPos.asLong(bx + x, bz + z));
            }
            for (int i = 0; i < 70; i++) {
                int x = center.getX() + random.nextInt(rx * 2) - rx, z = center.getZ() + random.nextInt(rz * 2) - rz;
                if (Math.abs(x - center.getX()) < 7 && Math.abs(z - center.getZ()) < 7) continue;   // keep Vankyu's spot clear
                int top = center.getY() + extentY;
                while (top > floorY && !interior(x, top, z)) top--;
                int bottom = Math.max(top - 2 - random.nextInt(5), floorY + 9);   // never low enough to block Vankyu
                if (top > bottom) icicles.put(ChunkPos.asLong(x, z), new int[]{bottom, top});
            }
        }
        void spawnGuard(WorldGenLevel level) {
            var vankyu = UCDM.VANKYU.get().create(level.getLevel()); if (vankyu == null) return;
            vankyu.moveTo(center.getX() + 0.5, floorY + 1, center.getZ() + 0.5, details.nextFloat() * 360, 0);
            vankyu.setYHeadRot(vankyu.getYRot()); vankyu.setYBodyRot(vankyu.getYRot());
            level.addFreshEntity(vankyu);
        }
    }
    private static double sq(double value) { return value * value; }

    private static BlockState shell(int roll) {
        if (roll < 25) return Blocks.PACKED_ICE.defaultBlockState();
        if (roll < 40) return Blocks.ICE.defaultBlockState();
        if (roll < 50) return Blocks.BLUE_ICE.defaultBlockState();
        if (roll < 65) return Blocks.SNOW_BLOCK.defaultBlockState();
        if (roll < 75) return Blocks.COAL_BLOCK.defaultBlockState();
        if (roll < 90) return Blocks.BASALT.defaultBlockState();
        return UCDM.COLD_MAGMA.get().defaultBlockState();
    }
    private static BlockState floor(int roll) {
        if (roll < 35) return Blocks.SNOW_BLOCK.defaultBlockState();
        if (roll < 60) return Blocks.PACKED_ICE.defaultBlockState();
        if (roll < 70) return Blocks.ICE.defaultBlockState();
        if (roll < 85) return UCDM.COLD_MAGMA.get().defaultBlockState();
        if (roll < 95) return Blocks.BASALT.defaultBlockState();
        return Blocks.COAL_BLOCK.defaultBlockState();
    }
}
