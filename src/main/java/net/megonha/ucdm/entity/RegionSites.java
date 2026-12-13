package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;

import java.util.ArrayList;
import java.util.List;

/**
 * Small surface sites spread like vanilla structures (0.32.0): one candidate chunk per region, picked from the world
 * seed, and kept only if the generator's own noise (height and biome, no chunk read) allows it. Because the answer is a
 * pure function of the seed, {@code /ucdm locate} can find them without generating anything, and the world generation
 * builds them exactly there. Used by the Mogger dens and the Tattletoad villages.
 */
public final class RegionSites {
    /** A kind of site: its region and separation in chunks, its salt, its biomes and how far {@code locate} looks. */
    public record Kind(int region, int separation, int salt, TagKey<Biome> biomes, int maxWater, int maxAboveSea, int radius) { }

    public static final Kind MOGGER_DEN = new Kind(12, 4, 0x6D06_6E21, tag("frozen_biomes"), 0, 200, 16);
    public static final Kind TATTLETOAD_VILLAGE = new Kind(14, 5, 0x7A77_1E70, tag("tattletoad_hut_biomes"), 4, 6, 14);

    private RegionSites() { }
    private static TagKey<Biome> tag(String name) { return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("ucdm", name)); }

    /** The candidate chunk of a region. */
    public static ChunkPos candidate(long seed, Kind kind, int regionX, int regionZ) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
        random.setLargeFeatureWithSalt(seed, regionX, regionZ, kind.salt());
        return new ChunkPos(regionX * kind.region() + random.nextInt(kind.region() - kind.separation()),
                regionZ * kind.region() + random.nextInt(kind.region() - kind.separation()));
    }

    /**
     * Whether the candidate's centre suits the site: the right biome, at most {@code maxWater} blocks of water over the
     * ground (none for a dry site) and at most {@code maxAboveSea} blocks over the sea level.
     */
    public static boolean allowed(Kind kind, ChunkPos chunk, ChunkGenerator generator, RandomState randomState, LevelHeightAccessor heights) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, randomState);
        int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, randomState);
        if (surface - floor > kind.maxWater() || surface > generator.getSeaLevel() + kind.maxAboveSea()) return false;
        if (kind.maxWater() == 0 && surface <= generator.getSeaLevel()) return false;
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(surface), QuartPos.fromBlock(z), randomState.sampler());
        return biome.is(kind.biomes());
    }

    /** In world generation: whether this chunk is its region's candidate and the site is allowed. */
    public static boolean here(Kind kind, WorldGenLevel level, ChunkGenerator generator, ChunkPos chunk) {
        ChunkPos candidate = candidate(level.getSeed(), kind, Math.floorDiv(chunk.x, kind.region()), Math.floorDiv(chunk.z, kind.region()));
        return candidate.equals(chunk) && allowed(kind, chunk, generator, level.getLevel().getChunkSource().randomState(), level);
    }

    /** The centres of the sites of a kind around {@code from}, on the surface. */
    public static List<BlockPos> around(ServerLevel level, BlockPos from, Kind kind) {
        long seed = level.getSeed();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState randomState = level.getChunkSource().randomState();
        int regionX = Math.floorDiv(from.getX() >> 4, kind.region()), regionZ = Math.floorDiv(from.getZ() >> 4, kind.region());
        List<BlockPos> found = new ArrayList<>();
        for (int x = -kind.radius(); x <= kind.radius(); x++) for (int z = -kind.radius(); z <= kind.radius(); z++) {
            ChunkPos chunk = candidate(seed, kind, regionX + x, regionZ + z);
            if (!allowed(kind, chunk, generator, randomState, level)) continue;
            int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
            found.add(new BlockPos(cx, generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState), cz));
        }
        return found;
    }
}
