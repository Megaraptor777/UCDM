package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Mothok's ancient cave: a chamber a little larger than Vankyu's, with a floor of Mothok sand only and walls and
 * ceiling of Mothok stone only; the refined blocks (bricks, slabs, stairs, walls, chiselled) appear only in the ruined
 * buildings scattered over the floor (rooms, pillar circles, walls and altars) holding loot chests, and Mothok asleep
 * in the middle. Like the ice cave, each cave is defined by the seed and carved chunk by chunk, so it can be any size
 * and never reads or writes outside the chunk being generated.
 */
public class MothokCaveFeature extends Feature<NoneFeatureConfiguration> {
    static final double SHELL = 1.25, WOBBLE = 0.1;
    public static final int REGION = 48, SEPARATION = 16;
    static final int MIN_CENTRE_Y = -34, MAX_CENTRE_Y = -16, KEEP_CLEAR = 14;
    /** Never share space with an ice cave: skip when one is centred this close (in blocks). */
    static final int ICE_CAVE_GAP = 140;
    private static final int SALT = 0x307A0C;
    public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/mothok_ruins"));
    public MothokCaveFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level(); long seed = level.getSeed();
        ChunkPos chunk = new ChunkPos(context.origin());
        int regionX = Math.floorDiv(chunk.x, REGION), regionZ = Math.floorDiv(chunk.z, REGION);
        boolean carved = false;
        for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
            Cave cave = Cave.of(seed, regionX + ox, regionZ + oz);
            if (!cave.reaches(chunk) || !cave.allowed(level, seed)) continue;
            cave.carve(level, chunk.getMinBlockX(), chunk.getMaxBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockZ());
            if (new ChunkPos(cave.center).equals(chunk)) cave.spawnGuard(level);
            carved = true;
        }
        return carved;
    }

    public static boolean isCaveChunk(long seed, int chunkX, int chunkZ) {
        return new ChunkPos(Cave.of(seed, Math.floorDiv(chunkX, REGION), Math.floorDiv(chunkZ, REGION)).center).equals(new ChunkPos(chunkX, chunkZ));
    }
    /** Builds a whole cave at once around a centre (tests); world generation goes chunk by chunk. */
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
        private Set<Long> pillars;
        private Map<Long, BlockState> ruins;
        private Set<Long> chests;

        static Cave of(long seed, int regionX, int regionZ) {
            WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
            random.setLargeFeatureWithSalt(seed, regionX, regionZ, SALT);
            int chunkX = regionX * REGION + random.nextInt(REGION - SEPARATION), chunkZ = regionZ * REGION + random.nextInt(REGION - SEPARATION);
            int y = MIN_CENTRE_Y + random.nextInt(MAX_CENTRE_Y - MIN_CENTRE_Y + 1);
            return new Cave(new BlockPos(chunkX * 16 + 8, y, chunkZ * 16 + 8), random);
        }
        Cave(BlockPos center, RandomSource random) {
            this.center = center;
            rx = 32 + random.nextInt(5); rz = 32 + random.nextInt(5); ry = 15 + random.nextInt(3);
            floorY = center.getY() - (int) (ry * 0.55);
            phaseA = random.nextFloat() * 6.28F; phaseB = random.nextFloat() * 6.28F; phaseC = random.nextFloat() * 6.28F;
            blockSeed = random.nextLong(); details = RandomSource.create(random.nextLong());
            extentX = (int) Math.ceil(rx * (SHELL + WOBBLE)); extentY = (int) Math.ceil(ry * (SHELL + WOBBLE)); extentZ = (int) Math.ceil(rz * (SHELL + WOBBLE));
        }
        double distance(int dx, int dy, int dz) {
            double wobble = WOBBLE * Mth.sin(dx * 0.5F + phaseA) * Mth.cos(dz * 0.45F + phaseB) + 0.06 * Mth.sin(dy * 0.8F + phaseC);
            return Math.sqrt(sq(dx / (double) rx) + sq(dy / (double) ry) + sq(dz / (double) rz)) + wobble;
        }
        boolean interior(int x, int y, int z) { return y > floorY && distance(x - center.getX(), y - center.getY(), z - center.getZ()) < 1; }
        boolean reaches(ChunkPos chunk) {
            return chunk.getMaxBlockX() >= center.getX() - extentX && chunk.getMinBlockX() <= center.getX() + extentX
                    && chunk.getMaxBlockZ() >= center.getZ() - extentZ && chunk.getMinBlockZ() <= center.getZ() + extentZ;
        }
        /** Any overworld biome, above the world's bottom, and well away from any ice cave. Reads no chunks. */
        boolean allowed(WorldGenLevel level, long seed) {
            if (center.getY() - extentY <= level.getMinBuildHeight() + 2) return false;
            int iceX = Math.floorDiv(center.getX() >> 4, IceCaveFeature.REGION), iceZ = Math.floorDiv(center.getZ() >> 4, IceCaveFeature.REGION);
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                BlockPos ice = IceCaveFeature.Cave.of(seed, iceX + ox, iceZ + oz).center;
                if (Math.abs(ice.getX() - center.getX()) < ICE_CAVE_GAP && Math.abs(ice.getZ() - center.getZ()) < ICE_CAVE_GAP) return false;
            }
            return true;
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
                        if (chests.contains(pos.asLong()))
                            RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(blockSeed ^ pos.asLong()), pos.immutable(), CHEST_LOOT);
                    }
        }
        BlockState stateAt(int x, int y, int z) {
            double distance = distance(x - center.getX(), y - center.getY(), z - center.getZ());
            if (distance >= SHELL) return null;
            if (distance < 1 && y > floorY) {
                BlockState ruin = ruins.get(BlockPos.asLong(x, y, z));
                if (ruin != null) return ruin;
                if (pillars.contains(ChunkPos.asLong(x, z))) return (y % 4 == 0 ? UCDM.CHISELED_MOTHOK_BRICKS : UCDM.MOTHOK_BRICKS).get().defaultBlockState();
                return Blocks.AIR.defaultBlockState();
            }
            // The floor (all the way down to the shell) is Mothok sand only; walls and ceiling are Mothok stone only.
            // Refined blocks (bricks, slabs, stairs, walls, chiselled) belong to the ruins and pillars alone.
            if (distance < 1) return UCDM.MOTHOK_SAND.get().defaultBlockState();
            return stone();
        }
        private static BlockState stone() { return UCDM.MOTHOK_STONE.get().defaultBlockState(); }

        /** Pillars and ruins, from the cave's own random so every chunk places them identically. */
        private void details() {
            if (pillars != null) return;
            pillars = new HashSet<>(); ruins = new HashMap<>(); chests = new HashSet<>();
            RandomSource random = RandomSource.create(blockSeed);
            for (int i = 0; i < 4; i++) {
                double angle = i * Math.PI / 2 + Math.PI / 4 + random.nextDouble() * 0.4;
                int bx = center.getX() + (int) (Math.cos(angle) * rx * 0.66), bz = center.getZ() + (int) (Math.sin(angle) * rz * 0.66);
                for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) pillars.add(ChunkPos.asLong(bx + x, bz + z));
            }
            List<BlockPos> sites = new ArrayList<>();
            int count = 6 + random.nextInt(3);
            for (int attempt = 0; attempt < 60 && sites.size() < count; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2, radius = KEEP_CLEAR + 3 + random.nextDouble() * (rx * 0.66 - KEEP_CLEAR - 6);
                BlockPos site = new BlockPos(center.getX() + (int) (Math.cos(angle) * radius), floorY + 1, center.getZ() + (int) (Math.sin(angle) * radius * rz / rx));
                if (sites.stream().anyMatch(other -> other.distManhattan(site) < 13)) continue;
                if (pillars.stream().anyMatch(column -> Math.abs(ChunkPos.getX(column) - site.getX()) < 6 && Math.abs(ChunkPos.getZ(column) - site.getZ()) < 6)) continue;
                sites.add(site);
            }
            for (int i = 0; i < sites.size(); i++) {
                Ruin builder = new Ruin(sites.get(i), Direction.from2DDataValue(random.nextInt(4)), random);
                switch (i % 4) {
                    case 0 -> builder.room();
                    case 1 -> builder.pillarCircle();
                    case 2 -> builder.wall();
                    default -> builder.altar();
                }
            }
        }

        /** Places the blocks of one ruin in the cave's maps, in local coordinates rotated to face a random side. */
        private final class Ruin {
            final BlockPos origin; final Direction facing; final RandomSource random;
            Ruin(BlockPos origin, Direction facing, RandomSource random) { this.origin = origin; this.facing = facing; this.random = random; }
            private BlockPos at(int right, int up, int forward) {
                Direction side = facing.getClockWise();
                return origin.relative(side, right).relative(facing, forward).above(up);
            }
            private void put(int right, int up, int forward, BlockState state) {
                BlockPos pos = at(right, up, forward);
                if (interior(pos.getX(), pos.getY(), pos.getZ())) ruins.put(pos.asLong(), state);
            }
            private void chest(int right, int forward, Direction facingOut) {
                BlockPos pos = at(right, 0, forward);
                if (!interior(pos.getX(), pos.getY(), pos.getZ())) return;
                ruins.put(pos.asLong(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facingOut));
                chests.add(pos.asLong());
            }
            private BlockState bricks() { return (random.nextInt(5) == 0 ? UCDM.CHISELED_MOTHOK_BRICKS : UCDM.MOTHOK_BRICKS).get().defaultBlockState(); }
            private BlockState slab() { return UCDM.MOTHOK_BRICK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM); }
            private BlockState stairs(Direction direction) { return UCDM.MOTHOK_BRICK_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, direction); }

            /** A roofless 9x9 room with crumbling walls, a doorway, a tiled floor and a chest. */
            void room() {
                for (int r = -4; r <= 4; r++) for (int f = -4; f <= 4; f++) {
                    boolean edge = Math.abs(r) == 4 || Math.abs(f) == 4;
                    if (!edge) { if (random.nextInt(3) > 0) put(r, 0, f, slab()); continue; }
                    if (f == -4 && Math.abs(r) <= 1) continue;   // doorway
                    int height = 1 + random.nextInt(4);
                    for (int up = 0; up < height; up++) put(r, up, f, bricks());
                    if (random.nextInt(3) == 0) put(r, height, f, slab());
                }
                chest(2, 2, facing.getOpposite());
            }
            /** Five ruined columns in a circle with brick walls on top, and a chest at the centre. */
            void pillarCircle() {
                for (int i = 0; i < 5; i++) {
                    double angle = i * Math.PI * 2 / 5;
                    int r = (int) Math.round(Math.cos(angle) * 4), f = (int) Math.round(Math.sin(angle) * 4), height = 2 + random.nextInt(5);
                    for (int up = 0; up < height; up++) put(r, up, f, up % 3 == 2 ? UCDM.CHISELED_MOTHOK_BRICKS.get().defaultBlockState() : UCDM.MOTHOK_BRICKS.get().defaultBlockState());
                    if (random.nextBoolean()) put(r, height, f, UCDM.MOTHOK_BRICK_WALL.get().defaultBlockState());
                }
                chest(0, 0, facing);
            }
            /** A long, broken wall topped with brick walls, a chest sheltered behind it. */
            void wall() {
                for (int r = -5; r <= 5; r++) {
                    int height = 2 + random.nextInt(2) - (Math.abs(r) == 5 ? 1 : 0);
                    if (random.nextInt(6) == 0) continue;   // a collapsed gap
                    for (int up = 0; up < height; up++) put(r, up, 0, bricks());
                    if (random.nextBoolean()) put(r, height, 0, UCDM.MOTHOK_BRICK_WALL.get().defaultBlockState());
                }
                put(-2, 0, 1, stairs(facing)); put(3, 0, 1, slab());
                chest(0, 1, facing);
            }
            /** A stepped altar: a brick platform with stairs on every side and a chest on the chiselled top. */
            void altar() {
                for (int r = -2; r <= 2; r++) for (int f = -2; f <= 2; f++) {
                    boolean rim = Math.abs(r) == 2 || Math.abs(f) == 2;
                    if (!rim) { put(r, 0, f, UCDM.MOTHOK_BRICKS.get().defaultBlockState()); continue; }
                    Direction out = Math.abs(f) == 2 ? (f > 0 ? facing : facing.getOpposite()) : (r > 0 ? facing.getClockWise() : facing.getCounterClockWise());
                    put(r, 0, f, (Math.abs(r) == 2 && Math.abs(f) == 2) ? UCDM.MOTHOK_BRICKS.get().defaultBlockState() : stairs(out.getOpposite()));
                }
                put(0, 1, 0, UCDM.CHISELED_MOTHOK_BRICKS.get().defaultBlockState());
                for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()})
                    put(side == facing.getClockWise() ? 1 : -1, 1, 0, slab());
                BlockPos top = at(0, 2, 0);
                if (interior(top.getX(), top.getY(), top.getZ())) {
                    ruins.put(top.asLong(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing.getOpposite()));
                    chests.add(top.asLong());
                }
            }
        }

        void spawnGuard(WorldGenLevel level) {
            var mothok = UCDM.MOTHOK.get().create(level.getLevel()); if (mothok == null) return;
            mothok.moveTo(center.getX() + 0.5, floorY + 1, center.getZ() + 0.5, details.nextFloat() * 360, 0);
            mothok.setYHeadRot(mothok.getYRot()); mothok.setYBodyRot(mothok.getYRot());
            mothok.fallAsleep();
            level.addFreshEntity(mothok);
        }
    }
    private static double sq(double value) { return value * value; }
}
