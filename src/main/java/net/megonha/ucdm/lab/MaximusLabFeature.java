package net.megonha.ucdm.lab;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MadeInSauronEntity;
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
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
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
 * The Laboratório Maximus: an old brick-and-stone-brick lab on the surface, smaller than the Vortex Labs, lit by
 * redstone lamps and barred with iron. A corridor runs from the entrance (west) between four rooms (a storeroom, a
 * chemistry lab, a workshop and an office, each with a loot chest) to the tall cryogenic chamber at the far end (east).
 * There a big table holds the chamber's computer; boxes, junk and odds and ends lie everywhere; and against the far
 * wall stands a glass cage frozen on the inside, where Made In Sauron sleeps (see {@link MaximusLab}).
 * <p>
 * Placed like the Vortex Labs: one candidate per {@link #REGION} x {@link #REGION} chunks, never less than
 * {@link #SEPARATION} chunks apart, a pure function of the world seed, each chunk building only its own columns.
 */
public class MaximusLabFeature extends Feature<NoneFeatureConfiguration> {
    public static final int REGION = 80, SEPARATION = 30;
    /** The footprint (x from WEST to EAST, z within ±HALF_Z), the low roof, the chamber's west wall and roof, the cage. */
    public static final int WEST = -17, EAST = 17, HALF_Z = 12, ROOF = 6, CHAMBER = 4, CHAMBER_ROOF = 14, CLEAR = 18, FOUNDATION = 24, FLATNESS = 8;
    /**
     * The cage, long from north to south: Made In Sauron's model is some 16 blocks from snout to tail and 8 up to
     * the horns, so it stands lengthwise inside, 6 x 19 x 10 blocks inside, facing north.
     */
    public static final int CAGE_MIN_X = 9, CAGE_MAX_X = 16, CAGE_HALF_Z = 10, CAGE_ROOF = 11;
    private static final int SALT = 0x5A0_2077;
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/maximus_lab"));
    /** Where the four rooms' chests stand (dx, dz from the centre of the floor) and which way they face. */
    public static final int[][] CHESTS = {{-16, -10}, {-9, 11}, {3, -11}, {3, 11}};
    public MaximusLabFeature() { super(NoneFeatureConfiguration.CODEC); }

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

    /** Builds a whole lab with its floor at {@code center} (used by tests). */
    public static Lab generate(WorldGenLevel level, BlockPos center) {
        Lab lab = new Lab(center.getX(), center.getZ(), center.getY());
        lab.build(level, center.getX() + WEST, center.getX() + EAST, center.getZ() - HALF_Z, center.getZ() + HALF_Z);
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
        /** Where the frozen Made In Sauron stands: across the middle of the cage, forward of it to leave room for the tail. */
        public BlockPos cage() { return new BlockPos(x + (CAGE_MIN_X + CAGE_MAX_X + 1) / 2, floorY + 1, z - 3); }
        boolean reaches(ChunkPos chunk) {
            return chunk.getMaxBlockX() >= x + WEST && chunk.getMinBlockX() <= x + EAST && chunk.getMaxBlockZ() >= z - HALF_Z && chunk.getMinBlockZ() <= z + HALF_Z;
        }
        /** On dry, fairly even land above sea level, decided from the generator's noise alone (no chunk is read). */
        boolean allowed(LevelHeightAccessor heights, ChunkGenerator generator, RandomState randomState) {
            int ground = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, randomState) - 1;
            if (ground <= generator.getSeaLevel() || ground + CLEAR >= heights.getMaxBuildHeight()) return false;
            for (int[] corner : new int[][]{{WEST, -HALF_Z}, {EAST, -HALF_Z}, {WEST, HALF_Z}, {EAST, HALF_Z}})
                if (Math.abs(generator.getBaseHeight(x + corner[0], z + corner[1], Heightmap.Types.WORLD_SURFACE_WG, heights, randomState) - 1 - ground) > FLATNESS) return false;
            Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(ground), QuartPos.fromBlock(z), randomState.sampler());
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return false;
            floorY = ground;
            return true;
        }

        void build(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int bx = Math.max(minX, x + WEST); bx <= Math.min(maxX, x + EAST); bx++)
                for (int bz = Math.max(minZ, z - HALF_Z); bz <= Math.min(maxZ, z + HALF_Z); bz++) {
                    int dx = bx - x, dz = bz - z;
                    for (int dy = -1; dy >= -FOUNDATION; dy--) {   // a stone-brick foundation down to solid ground
                        pos.set(bx, floorY + dy, bz);
                        BlockState below = level.getBlockState(pos);
                        if (!(below.canBeReplaced() || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS) || !below.getFluidState().isEmpty())) break;
                        level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), 2);
                    }
                    if (floorLamp(dx, dz)) level.setBlock(pos.set(bx, floorY - 1, bz), Blocks.REDSTONE_BLOCK.defaultBlockState(), 2);   // powers the lamp above
                    for (int dy = 0; dy <= CLEAR; dy++) {
                        pos.set(bx, floorY + dy, bz);
                        if (level.isOutsideBuildHeight(pos) || level.getBlockState(pos).is(Blocks.BEDROCK)) continue;
                        BlockState state = stateAt(dx, dy, dz);
                        level.setBlock(pos, state, 2);
                        if (state.getBlock() instanceof ChestBlock)
                            RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(Mth.getSeed(bx, floorY + dy, bz)), pos.immutable(), LOOT);
                    }
                }
            BlockPos cage = cage();
            if (cage.getX() >= minX && cage.getX() <= maxX && cage.getZ() >= minZ && cage.getZ() <= maxZ) {
                MadeInSauronEntity sauron = UCDM.SAURON.get().create(level.getLevel());
                if (sauron == null) return;
                // Centred between the cage's side walls, its snout 5 blocks ahead and its tail 11 behind, both clear of the glass.
                sauron.moveTo(cage.getX(), cage.getY(), cage.getZ() + 0.5, 180, 0);
                sauron.setYHeadRot(180); sauron.setYBodyRot(180);
                sauron.freeze();
                level.addFreshEntity(sauron);
            }
        }
    }

    // --- the plan: what stands at (dx, dy, dz) from the centre of the floor ---

    static BlockState stateAt(int dx, int dy, int dz) {
        int az = Math.abs(dz);
        if (dy == 0) return floor(dx, dz);
        if (dx >= CHAMBER) return chamber(dx, dy, dz, az);
        if (dy == ROOF) return lamp(dx, dz) ? litLamp() : Blocks.STONE_BRICKS.defaultBlockState();
        if (dy == ROOF + 1) return lamp(dx, dz) ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();   // the lamps' power, hidden in the roof
        if (dy == ROOF + 2) return Blocks.STONE_BRICK_SLAB.defaultBlockState();
        if (dy > ROOF) return Blocks.AIR.defaultBlockState();
        if (dx == WEST || az == HALF_Z) return outerWall(dy, dx == WEST ? az : dx - WEST, dx == WEST && az <= 1, dx != WEST);
        if (az <= 2) return Blocks.AIR.defaultBlockState();                                   // the corridor
        if (az == 3) return innerWall(dx, dy);
        if (dx == -7) return partition(dy, az);
        return room(dx, dy, dz, az);
    }

    private static BlockState litLamp() { return Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true); }
    /** Ceiling lamps of the corridor and the rooms. */
    static boolean lamp(int dx, int dz) {
        if (dz == 0) return dx % 4 == 2 || dx % 4 == -2;
        return Math.abs(dz) == 7 && (dx == -14 || dx == -10 || dx == -4 || dx == 0);
    }
    /** Lamps set into the chamber's floor, each over a redstone block. */
    static boolean floorLamp(int dx, int dz) {
        return dx == 6 && dz == -6 || dx == 8 && dz == 1 || dx == 8 && Math.abs(dz) == 9;
    }

    private static BlockState floor(int dx, int dz) {
        if (floorLamp(dx, dz)) return litLamp();
        if (dx >= CAGE_MIN_X && dx <= CAGE_MAX_X && Math.abs(dz) <= CAGE_HALF_Z)               // the cage's iron base around packed ice
            return dx == CAGE_MIN_X || dx == CAGE_MAX_X || Math.abs(dz) == CAGE_HALF_Z ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
        if (Math.abs(dz) <= 2 && dx < CHAMBER && dz == 0) return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();   // a line down the corridor
        return ((dx * 3 + dz * 5) % 7 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
    }

    /** Brick walls on a stone-brick base and cornice, stone-brick pilasters every five blocks, iron-barred windows. */
    private static BlockState outerWall(int dy, int along, boolean entrance, boolean alongX) {
        if (entrance) return dy <= 3 ? Blocks.AIR.defaultBlockState() : Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        if (along % 5 == 0 || dy == 1 || dy == ROOF - 1) return Blocks.STONE_BRICKS.defaultBlockState();
        if ((dy == 2 || dy == 3) && along % 5 == 2 && along <= (alongX ? 17 : 10)) return bars(alongX);   // never in a corner
        return Blocks.BRICKS.defaultBlockState();
    }

    /** Between the corridor and the rooms: a doorway into each room and iron-barred windows. */
    private static BlockState innerWall(int dx, int dy) {
        boolean door = dx == -12 || dx == -11 || dx == -2 || dx == -1;
        if (door && dy <= 3) return Blocks.AIR.defaultBlockState();
        if (door || dx == -13 || dx == -10 || dx == -3 || dx == 0 || dy == 1 || dy == ROOF - 1) return Blocks.STONE_BRICKS.defaultBlockState();
        if ((dy == 2 || dy == 3) && (dx == -15 || dx == -5 || dx == 2)) return bars(true);   // each in the middle of its stretch of wall
        return Blocks.BRICKS.defaultBlockState();
    }

    private static BlockState partition(int dy, int az) {
        if (dy == 1 || dy == ROOF - 1) return Blocks.STONE_BRICKS.defaultBlockState();
        if ((dy == 2 || dy == 3) && az == 7) return bars(false);
        return Blocks.BRICKS.defaultBlockState();
    }

    /** The four rooms, each with a loot chest: a storeroom (NW), a chemistry lab (SW), a workshop (NE) and an office (SE). */
    private static BlockState room(int dx, int dy, int dz, int az) {
        for (int[] chest : CHESTS)
            if (dx == chest[0] && dz == chest[1]) return dy == 1 ? chest(chest[1] < 0 ? (chest[0] == -16 ? Direction.EAST : Direction.SOUTH) : (chest[0] == -9 ? Direction.NORTH : Direction.NORTH)) : Blocks.AIR.defaultBlockState();
        boolean west = dx < -7, north = dz < 0;
        if (west && north) {   // storeroom: rows of barrels along the walls
            if (dz == -11 && dx <= -9 && dy <= (dx % 2 == 0 ? 2 : 1)) return barrel(Direction.SOUTH);
            if (dx == -16 && dz >= -9 && dz <= -5 && dy == 1) return barrel(Direction.EAST);
        } else if (west) {     // chemistry lab: a bench with brewing stands, a cauldron
            if (dz == 11 && dx >= -16 && dx <= -12) return dy == 1 ? slab() : dy == 2 && dx % 2 == 0 ? Blocks.BREWING_STAND.defaultBlockState() : Blocks.AIR.defaultBlockState();
            if (dx == -16 && dz == 7 && dy == 1) return Blocks.CAULDRON.defaultBlockState();
            if (dx == -9 && dz == 7 && dy == 1) return Blocks.COMPOSTER.defaultBlockState();
        } else if (north) {    // workshop: smithing table, a battered anvil, a grindstone, iron
            if (dz == -11 && dy == 1) {
                if (dx == -6) return Blocks.SMITHING_TABLE.defaultBlockState();
                if (dx == -4) return Blocks.DAMAGED_ANVIL.defaultBlockState();
                if (dx == -2) return Blocks.IRON_BLOCK.defaultBlockState();
                if (dx == 0) return Blocks.BLAST_FURNACE.defaultBlockState();
            }
            if (dx == 3 && dz == -6 && dy <= 2) return barrel(Direction.WEST);
        } else {               // office: bookshelves, a desk with a lantern, a stool
            if (dz == 11 && dx >= -6 && dx <= 0 && dy <= 3) return Blocks.BOOKSHELF.defaultBlockState();
            if (dx == 2 && dz >= 6 && dz <= 8) return dy == 1 ? slab() : dy == 2 && dz == 7 ? Blocks.LANTERN.defaultBlockState() : Blocks.AIR.defaultBlockState();
            if (dx == 1 && dz == 7 && dy == 1) return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** The tall cryogenic chamber at the far end. */
    private static BlockState chamber(int dx, int dy, int dz, int az) {
        if (dy == CHAMBER_ROOF) return roofLamp(dx, dz) ? litLamp() : Blocks.STONE_BRICKS.defaultBlockState();
        if (dy == CHAMBER_ROOF + 1) return roofLamp(dx, dz) ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
        if (dy == CHAMBER_ROOF + 2) return Blocks.STONE_BRICK_SLAB.defaultBlockState();
        if (dy > CHAMBER_ROOF) return Blocks.AIR.defaultBlockState();
        if (dx == CHAMBER) {   // the wall to the corridor, with the doorway at its end
            if (az <= 1 && dy <= 3) return Blocks.AIR.defaultBlockState();
            if (az <= 1 && dy == 4 || az == 2 && dy <= 4) return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            return chamberWall(dy, az, false);
        }
        if (dx == EAST) return chamberWall(dy, az, false);
        if (az == HALF_Z) return chamberWall(dy, dx - CHAMBER, true);
        // The cage: frosted cryogenic glass on an iron frame, with chains holding it from the ceiling.
        boolean inCageX = dx >= CAGE_MIN_X && dx <= CAGE_MAX_X, inCage = inCageX && az <= CAGE_HALF_Z;
        if (inCage && dy <= CAGE_ROOF) {
            boolean edgeX = dx == CAGE_MIN_X || dx == CAGE_MAX_X, edgeZ = az == CAGE_HALF_Z;
            if (dy == CAGE_ROOF) return edgeX || edgeZ ? Blocks.IRON_BLOCK.defaultBlockState() : cryo();
            if (edgeX && edgeZ) return Blocks.IRON_BLOCK.defaultBlockState();
            if (edgeX || edgeZ) return cryo();
            if (dy == 1 && (dx == CAGE_MIN_X + 1 || dx == CAGE_MAX_X - 1 || az == CAGE_HALF_Z - 1)) return Blocks.SNOW.defaultBlockState();   // frost on the cage floor
            return Blocks.AIR.defaultBlockState();
        }
        if (dy > CAGE_ROOF && (dx == CAGE_MIN_X + 1 || dx == CAGE_MAX_X - 1) && (az == 2 || az == 7)) return Blocks.CHAIN.defaultBlockState();
        // The big table with the computer, a stool before it, and clutter on it.
        if (dx >= 6 && dx <= 7 && dz >= 3 && dz <= 9) {
            if (dy == 1) return dx == 6 && dz == 6 ? computer() : slab();
            if (dy == 2) {
                if (dx == 7 && dz == 8) return Blocks.LANTERN.defaultBlockState();
                if (dx == 7 && dz == 4) return Blocks.BREWING_STAND.defaultBlockState();
                if (dx == 6 && dz == 3) return Blocks.POTTED_DEAD_BUSH.defaultBlockState();
                if (dx == 7 && dz == 6) return Blocks.CANDLE.defaultBlockState();
            }
            return Blocks.AIR.defaultBlockState();
        }
        if (dx == 5 && dz == 6 && dy == 1) return Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        // Boxes, junk and odds and ends everywhere.
        if (dy <= 2 && clutterBarrel(dx, dz, dy)) return barrel(dx % 2 == 0 ? Direction.UP : Direction.NORTH);
        if (dy == 2 && dx == 16 && dz == -11) return Blocks.CANDLE.defaultBlockState();
        if (dy == 1) {
            if (dx == 5 && dz == 10 || dx == 12 && dz == 11) return Blocks.COMPOSTER.defaultBlockState();
            if (dx == 8 && dz == -10) return Blocks.DAMAGED_ANVIL.defaultBlockState();
            if (dx == 8 && dz == -8 || dx == 5 && dz == 4) return Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.NORTH);
            if (dx == 6 && dz == -9) return Blocks.CAULDRON.defaultBlockState();
            if (dx == 16 && dz == 0) return Blocks.SCAFFOLDING.defaultBlockState();
        }
        if (dy <= 2 && dz == -11 && (dx == 12 || dx == 14)) return Blocks.BOOKSHELF.defaultBlockState();
        if (dy == CHAMBER_ROOF - 1 && (dx == 5 && az == 11 || dx == 16 && az == 11)) return Blocks.COBWEB.defaultBlockState();
        if (dy >= 10 && dx == 8 && az == 8) return Blocks.CHAIN.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }
    private static boolean roofLamp(int dx, int dz) { return Math.abs(dz) < HALF_Z && (dx == 6 || dx == 12 || dx == 16 && Math.abs(dz) >= 6) && Math.abs(dz) % 4 == 0; }
    private static boolean clutterBarrel(int dx, int dz, int dy) {
        return dy == 1 && (dx == 5 && (dz == -11 || dz == -10) || dx == 6 && dz == -11 || dx == 16 && (dz == 10 || dz == 11 || dz == -10) || dx == 15 && (dz == 11 || dz == -11) || dx == 16 && dz == -11)
                || dy == 2 && (dx == 5 && dz == -11 || dx == 16 && dz == 11);
    }
    private static BlockState chamberWall(int dy, int along, boolean alongX) {
        if (along % 5 == 0 || dy == 1 || dy == ROOF - 1 || dy == CHAMBER_ROOF - 1) return Blocks.STONE_BRICKS.defaultBlockState();
        if (dy >= 8 && dy <= 10 && along % 5 == 2 && along <= (alongX ? 11 : 10)) return bars(alongX);
        return Blocks.BRICKS.defaultBlockState();
    }

    /**
     * Iron bars joined to the wall they sit in (worldgen places blocks without updating their neighbours, so the
     * connections are set here): along x they reach east and west, along z north and south.
     */
    static BlockState bars(boolean alongX) {
        return Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, alongX).setValue(IronBarsBlock.WEST, alongX)
                .setValue(IronBarsBlock.NORTH, !alongX).setValue(IronBarsBlock.SOUTH, !alongX);
    }
    private static BlockState cryo() { return MaximusLab.CRYO_GLASS.get().defaultBlockState(); }
    private static BlockState computer() { return MaximusLab.COMPUTER.get().defaultBlockState().setValue(MaximusComputerBlock.FACING, Direction.WEST); }   // the screen faces whoever sits at it
    private static BlockState slab() { return Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP); }
    private static BlockState barrel(Direction facing) { return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing); }
    private static BlockState chest(Direction facing) { return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing); }

    /** The candidate lab of a region (used by the locate command). */
    public static Lab candidate(long seed, int regionX, int regionZ) { return Lab.of(seed, regionX, regionZ); }
    public static boolean allowed(Lab lab, net.minecraft.server.level.ServerLevel level) {
        return lab.allowed(level, level.getChunkSource().getGenerator(), level.getChunkSource().randomState());
    }
}
