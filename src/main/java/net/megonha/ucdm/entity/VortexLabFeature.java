package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.ServerRackBlock;
import net.megonha.ucdm.block.SupercomputerBlock;
import net.megonha.ucdm.block.VortexComputerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Vortex Labs: a white-and-violet research complex on the surface, built in Nexus Drake's colours (white concrete,
 * purple concrete, quartz and iron). Four entrances lead along two crossing corridors to the central hall, where the
 * supercomputer waits among server racks under a violet skylight. The four wings around it are a research lab, a
 * server room, a database vault and a computer room.
 * <p>
 * Labs are spread like vanilla structures, one candidate per {@link #REGION} x {@link #REGION} chunks and never less
 * than {@link #SEPARATION} chunks (640 blocks) apart. Like the boss caves, a lab is a pure function of the world seed,
 * so every chunk it crosses builds just its own columns and the pieces always meet.
 */
public class VortexLabFeature extends Feature<NoneFeatureConfiguration> {
    public static final int REGION = 100, SEPARATION = 40;
    /** Half the footprint, the main roof, the central hall's half-size and roof, and the deepest foundation. */
    public static final int HALF = 21, ROOF = 8, HALL = 9, HALL_ROOF = 13, CLEAR = 24, FOUNDATION = 32, FLATNESS = 10;
    private static final int SALT = 0x0A7E_C5DA;
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/vortex_lab"));
    public VortexLabFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level(); long seed = level.getSeed();
        ChunkPos chunk = new ChunkPos(context.origin());
        RandomState randomState = level.getLevel().getChunkSource().randomState();
        int regionX = Math.floorDiv(chunk.x, REGION), regionZ = Math.floorDiv(chunk.z, REGION);
        boolean built = false;
        for (int ox = -1; ox <= 0; ox++) for (int oz = -1; oz <= 0; oz++) {
            Lab lab = Lab.of(seed, regionX - ox, regionZ - oz);
            if (!lab.reaches(chunk) || !lab.allowed(level, context.chunkGenerator(), randomState)) continue;
            lab.build(level, chunk.getMinBlockX(), chunk.getMaxBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockZ());
            built = true;
        }
        return built;
    }

    /** Builds a whole lab with its floor at {@code center} (used by tests and commands). */
    public static Lab generate(WorldGenLevel level, BlockPos center) {
        Lab lab = new Lab(center.getX(), center.getZ(), center.getY());
        lab.build(level, center.getX() - HALF, center.getX() + HALF, center.getZ() - HALF, center.getZ() + HALF);
        return lab;
    }

    public static final class Lab {
        public final int x, z;
        int floorY;
        Lab(int x, int z, int floorY) { this.x = x; this.z = z; this.floorY = floorY; }

        static Lab of(long seed, int regionX, int regionZ) {
            WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
            random.setLargeFeatureWithSalt(seed, regionX, regionZ, SALT);
            int chunkX = regionX * REGION + random.nextInt(REGION - SEPARATION), chunkZ = regionZ * REGION + random.nextInt(REGION - SEPARATION);
            return new Lab(chunkX * 16 + 8, chunkZ * 16 + 8, Integer.MIN_VALUE);
        }
        public BlockPos supercomputer() { return new BlockPos(x, floorY + 1, z); }
        boolean reaches(ChunkPos chunk) {
            return chunk.getMaxBlockX() >= x - HALF && chunk.getMinBlockX() <= x + HALF && chunk.getMaxBlockZ() >= z - HALF && chunk.getMinBlockZ() <= z + HALF;
        }
        /**
         * On dry, fairly even land above sea level. Heights come from the generator's noise and the biome from the
         * biome source, so no chunk is read and every chunk of the lab reaches the same answer.
         */
        boolean allowed(net.minecraft.world.level.LevelHeightAccessor heights, ChunkGenerator generator, RandomState randomState) {
            int ground = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, randomState) - 1;
            if (ground <= generator.getSeaLevel() || ground + CLEAR >= heights.getMaxBuildHeight()) return false;
            for (int[] corner : new int[][]{{-18, -18}, {18, -18}, {-18, 18}, {18, 18}})
                if (Math.abs(generator.getBaseHeight(x + corner[0], z + corner[1], Heightmap.Types.WORLD_SURFACE_WG, heights, randomState) - 1 - ground) > FLATNESS) return false;
            Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(ground), QuartPos.fromBlock(z), randomState.sampler());
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return false;
            floorY = ground;
            return true;
        }

        void build(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int bx = Math.max(minX, x - HALF); bx <= Math.min(maxX, x + HALF); bx++)
                for (int bz = Math.max(minZ, z - HALF); bz <= Math.min(maxZ, z + HALF); bz++) {
                    int dx = bx - x, dz = bz - z;
                    // a white foundation down to solid ground, so the lab never floats over a dip
                    for (int dy = -1; dy >= -FOUNDATION; dy--) {
                        pos.set(bx, floorY + dy, bz);
                        BlockState below = level.getBlockState(pos);
                        if (!(below.canBeReplaced() || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS) || !below.getFluidState().isEmpty())) break;
                        level.setBlock(pos, Blocks.WHITE_CONCRETE.defaultBlockState(), 2);
                    }
                    for (int dy = 0; dy <= CLEAR; dy++) {
                        pos.set(bx, floorY + dy, bz);
                        if (level.isOutsideBuildHeight(pos)) break;
                        BlockState state = stateAt(dx, dy, dz);
                        if (level.getBlockState(pos).is(Blocks.BEDROCK)) continue;
                        if (state.getBlock() instanceof SupercomputerBlock && state.getValue(SupercomputerBlock.HALF) == DoubleBlockHalf.UPPER) continue;   // placed with the lower half
                        level.setBlock(pos, state, 2);
                        if (state.getBlock() instanceof SupercomputerBlock) level.setBlock(pos.above(), state.setValue(SupercomputerBlock.HALF, DoubleBlockHalf.UPPER), 2);
                        else if (state.getBlock() instanceof ChestBlock)
                            RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(Mth.getSeed(bx, floorY + dy, bz)), pos.immutable(), LOOT);
                    }
                }
        }
    }

    // --- the plan: what stands at (dx, dy, dz) from the centre of the floor ---

    static BlockState stateAt(int dx, int dy, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        boolean hall = ax <= HALL && az <= HALL;
        if (dy == 0) return floor(dx, dz, ax, az, hall);
        if (hall) return hall(dx, dy, dz, ax, az);
        if (dy == ROOF) return roof(ax, az);
        if (dy > ROOF) return Blocks.AIR.defaultBlockState();
        if (ax == HALF || az == HALF) return outerWall(dy, ax, az);
        boolean corridor = ax <= 2 || az <= 2;
        if (corridor) return corridor(dy, ax, az);
        if (ax == 3 || az == 3) return innerWall(dy, ax, az);
        return wing(dx, dy, dz, ax, az);
    }

    private static BlockState floor(int dx, int dz, int ax, int az, boolean hall) {
        if (hall) {
            int ring = Math.max(ax, az);
            if (ring == 3 || ring == HALL - 1) return Blocks.PURPLE_CONCRETE.defaultBlockState();
            return (ring <= 2 ? Blocks.QUARTZ_BRICKS : Blocks.SMOOTH_QUARTZ).defaultBlockState();
        }
        if ((ax == 0 || az == 0) && Math.max(ax, az) < HALF) return Blocks.PURPLE_CONCRETE.defaultBlockState();   // a violet line down each corridor
        if (ax <= 2 || az <= 2) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        return ((ax + az) % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE).defaultBlockState();
    }

    private static BlockState roof(int ax, int az) {
        if (ax < HALF && az < HALF && ax % 6 == 0 && az % 6 == 0) return Blocks.SEA_LANTERN.defaultBlockState();
        if ((ax == HALF || az == HALF)) return Blocks.PURPLE_CONCRETE.defaultBlockState();
        return Blocks.WHITE_CONCRETE.defaultBlockState();
    }

    private static BlockState outerWall(int dy, int ax, int az) {
        if (ax == HALF && az == HALF) return Blocks.IRON_BLOCK.defaultBlockState();
        int along = ax == HALF ? az : ax;
        if (along <= 1 && dy <= 3) return Blocks.AIR.defaultBlockState();                             // entrance
        if (along == 2 && dy <= 4 || along <= 2 && dy == 4) return Blocks.IRON_BLOCK.defaultBlockState();   // its iron frame
        if (dy == 5) return Blocks.PURPLE_CONCRETE.defaultBlockState();
        if ((dy == 2 || dy == 3) && along >= 5 && along <= HALF - 3 && along % 4 != 0) return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        if (dy == 1) return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        return Blocks.WHITE_CONCRETE.defaultBlockState();
    }

    private static BlockState corridor(int dy, int ax, int az) {
        int side = Math.min(ax, az);
        if (side == 2 && dy == ROOF - 1) return Blocks.QUARTZ_BRICKS.defaultBlockState();   // a cornice along the corridor
        return Blocks.AIR.defaultBlockState();
    }

    /** The walls between corridors and wings, with a doorway into each wing. */
    private static BlockState innerWall(int dy, int ax, int az) {
        int along = ax == 3 ? az : ax;
        if (ax == 3 && az == 3) return Blocks.IRON_BLOCK.defaultBlockState();
        if ((along == 14 || along == 15) && dy <= 3) return Blocks.AIR.defaultBlockState();
        if ((along == 13 || along == 16) && dy <= 4 || (along == 14 || along == 15) && dy == 4) return Blocks.IRON_BLOCK.defaultBlockState();
        if (dy == 5) return Blocks.PURPLE_CONCRETE.defaultBlockState();
        if ((dy == 2 || dy == 3) && along % 5 == 0 && along > 5) return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        return Blocks.WHITE_CONCRETE.defaultBlockState();
    }

    /** The central hall: quartz pillars, a ring of server racks around the supercomputer and a violet skylight. */
    private static BlockState hall(int dx, int dy, int dz, int ax, int az) {
        int ring = Math.max(ax, az);
        if (dy > HALL_ROOF) return Blocks.AIR.defaultBlockState();
        if (dy == HALL_ROOF) {
            if (ring <= 2) return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
            if (ring == 5 && (ax == 5) == (az == 5)) return Blocks.SEA_LANTERN.defaultBlockState();
            return (ring == HALL ? Blocks.PURPLE_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
        }
        if (ring == HALL) {
            int along = ax == HALL ? az : ax;
            if (along <= 1 && dy <= 3) return Blocks.AIR.defaultBlockState();                       // the four doors
            if (along <= 2 && (along == 2 || dy == 4) && dy <= 4) return Blocks.IRON_BLOCK.defaultBlockState();
            if (ax == HALL && az == HALL) return Blocks.IRON_BLOCK.defaultBlockState();
            if (dy == 5 || dy == 11) return Blocks.PURPLE_CONCRETE.defaultBlockState();
            if (dy >= 9 && dy <= 10 && along >= 3 && along <= 7 && along != 5) return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();   // clerestory
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if (dx == 0 && dz == 0) {
            if (dy == 1) return UCDM.SUPERCOMPUTER.get().defaultBlockState().setValue(SupercomputerBlock.FACING, Direction.SOUTH);
            if (dy == 2) return UCDM.SUPERCOMPUTER.get().defaultBlockState().setValue(SupercomputerBlock.FACING, Direction.SOUTH).setValue(SupercomputerBlock.HALF, DoubleBlockHalf.UPPER);
            if (dy == HALL_ROOF - 1) return Blocks.END_ROD.defaultBlockState();
            return Blocks.AIR.defaultBlockState();
        }
        if (ax == 6 && az == 6) {                                                                  // four pillars
            if (dy == 1 || dy == HALL_ROOF - 1) return Blocks.IRON_BLOCK.defaultBlockState();
            if (dy == 6) return Blocks.SEA_LANTERN.defaultBlockState();
            return Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }
        if (ring == 3 && dy <= 2 && !(dz == 3 && ax <= 1)) {                                     // racks around the core, open at the front
            if ((ax == 3 && az == 3)) return dy == 1 ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
            Direction inward = ax == 3 ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
            return rack(inward);
        }
        if (ring == 1 && dy == 1 && !(dz == 1 && ax == 0)) return Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState();   // a low violet fence
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * The four wings, each an L around the hall, mirrored into its quadrant. In local coordinates u = |dx|, v = |dz|:
     * part A runs along the x axis (u 10..20) and part B along z (u 4..9, v 10..20).
     */
    private static BlockState wing(int dx, int dy, int dz, int u, int v) {
        boolean east = dx > 0, south = dz > 0;
        Direction towardU = east ? Direction.WEST : Direction.EAST, towardV = south ? Direction.NORTH : Direction.SOUTH;
        boolean partA = u >= 10, partB = !partA;
        if (dy == ROOF - 1 && (u + v) % 7 == 0) return Blocks.END_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.EndRodBlock.FACING, Direction.DOWN);
        if (east && south) return research(dy, u, v, partA, towardU, towardV);
        if (east) return servers(dy, u, v, partA, partB, towardU, towardV, 2);
        if (!south) return database(dy, u, v, partA, partB, towardU, towardV);
        return computers(dy, u, v, partA, partB, towardU, towardV);
    }

    private static BlockState servers(int dy, int u, int v, boolean partA, boolean partB, Direction towardU, Direction towardV, int height) {
        if (dy > height) return Blocks.AIR.defaultBlockState();
        if (partA && u % 3 == 0 && u >= 12 && u <= 18 && v >= 5 && v <= 19 && v != 12) return rack(u % 6 == 0 ? towardU : towardU.getOpposite());
        if (partB && v % 3 == 0 && v >= 12 && v <= 18 && u >= 5 && u <= 8) return rack(v % 6 == 0 ? towardV : towardV.getOpposite());
        return Blocks.AIR.defaultBlockState();
    }

    /** Taller racks between chiseled quartz pillars, and a chest of backups. */
    private static BlockState database(int dy, int u, int v, boolean partA, boolean partB, Direction towardU, Direction towardV) {
        if (partA && u % 3 == 0 && u >= 12 && u <= 18 && (v == 5 || v == 19) || partB && v % 3 == 0 && v >= 12 && v <= 18 && (u == 5 && v != 12))
            return dy == 4 ? Blocks.SEA_LANTERN.defaultBlockState() : dy < ROOF ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (u == 20 && v == 20 && dy == 1) return chest(towardU);
        return servers(dy, u, v, partA, partB, towardU, towardV, 3);
    }

    /** Rows of workstations, each with a quartz stool before it. */
    private static BlockState computers(int dy, int u, int v, boolean partA, boolean partB, Direction towardU, Direction towardV) {
        if (dy != 1) return Blocks.AIR.defaultBlockState();
        if (partA && u % 3 == 0 && u >= 12 && u <= 18 && v >= 5 && v <= 19 && v % 2 == 1) return computer(towardU);
        if (partA && u % 3 == 2 && u >= 11 && u <= 17 && v >= 5 && v <= 19 && v % 2 == 1) return Blocks.QUARTZ_SLAB.defaultBlockState();
        if (partB && v % 3 == 0 && v >= 12 && v <= 18 && u >= 5 && u <= 8 && u % 2 == 1) return computer(towardV);
        if (partB && v % 3 == 2 && v >= 11 && v <= 17 && u >= 5 && u <= 8 && u % 2 == 1) return Blocks.QUARTZ_SLAB.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    /** Lab benches of quartz, brewing stands on iron, a cauldron, workstations along the far wall and two loot chests. */
    private static BlockState research(int dy, int u, int v, boolean partA, Direction towardU, Direction towardV) {
        if (partA && u >= 13 && u <= 14 && (v >= 6 && v <= 8 || v >= 16 && v <= 18)) return dy == 1 ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                : dy == 2 && v % 2 == 0 ? Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (partA && u == 17 && (v == 6 || v == 17)) return dy == 1 ? Blocks.IRON_BLOCK.defaultBlockState() : dy == 2 ? Blocks.BREWING_STAND.defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (dy != 1) return Blocks.AIR.defaultBlockState();
        if (partA && u == 20 && v >= 5 && v <= 19 && v % 3 == 0) return computer(towardU);
        if (partA && u == 11 && v == 19 || !partA && u == 6 && v == 20) return chest(!partA ? towardV : towardU);
        if (!partA && u == 5 && v == 12) return Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3);
        if (!partA && u == 8 && v >= 15 && v <= 17) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    private static BlockState rack(Direction facing) { return UCDM.VORTEX_SERVER_RACK.get().defaultBlockState().setValue(ServerRackBlock.FACING, facing); }
    private static BlockState computer(Direction facing) { return UCDM.VORTEX_COMPUTER.get().defaultBlockState().setValue(VortexComputerBlock.FACING, facing); }
    private static BlockState chest(Direction facing) { return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing); }

    /** The lab whose region holds {@code chunk}'s coordinates, if there is one there (used by the locate command). */
    public static Lab candidate(long seed, int regionX, int regionZ) { return Lab.of(seed, regionX, regionZ); }
    public static boolean allowed(Lab lab, net.minecraft.server.level.ServerLevel level) {
        return lab.allowed(level, level.getChunkSource().getGenerator(), level.getChunkSource().randomState());
    }
}
