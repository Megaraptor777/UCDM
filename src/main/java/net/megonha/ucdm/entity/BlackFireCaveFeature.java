package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.BlackFireRuneBlock;
import net.megonha.ucdm.block.SealedRockBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Black Fire Rock Cave, deep under the overworld: a hall half the size of Vankyu's ice cave, hollowed out of
 * blackstone and deepslate, with the totem in its middle (blackstone carved with purple and white runes around the
 * rock Rocket Tyrant is sealed in, and the four seals of the four mages around it). Three rooms open off it through
 * short corridors: a store of empty barrels, a room of chests (cobblestone, deepslate and blackstone, and in one of
 * them the carbon transformer's blueprint) and a library whose lectern tells of the necromancer.
 * <p>
 * Like Vankyu's cave, everything is defined by the world seed and each chunk builds only its own columns (and the
 * containers standing in them), so the pieces join seamlessly.
 */
public class BlackFireCaveFeature extends Feature<NoneFeatureConfiguration> {
    public static final int REGION = 32, SEPARATION = 12, MIN_CENTRE_Y = -46, MAX_CENTRE_Y = -30;
    static final int RX = 14, RY = 7, RZ = 14, ROOM_DEPTH = 7, ROOM_HALF = 4, ROOM_HEIGHT = 5, CORRIDOR_HALF = 1, CORRIDOR_HEIGHT = 4;
    static final double SHELL = 1.2;
    private static final int SALT = 0xB1AC4F1;
    public static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/black_fire_cave")),
            VAULT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chests/black_fire_cave_vault"));
    public BlackFireCaveFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level(); long seed = level.getSeed();
        ChunkPos chunk = new ChunkPos(context.origin());
        int regionX = Math.floorDiv(chunk.x, REGION), regionZ = Math.floorDiv(chunk.z, REGION);
        boolean built = false;
        for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
            Cave cave = Cave.of(seed, regionX + ox, regionZ + oz);
            if (!cave.reaches(chunk) || !cave.allowed(level)) continue;
            cave.build(level, chunk.getMinBlockX(), chunk.getMaxBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockZ());
            built = true;
        }
        return built;
    }
    /** Builds a whole cave around a centre at once (tests and commands; world generation goes chunk by chunk). */
    public static Cave generate(WorldGenLevel level, BlockPos center, RandomSource random) {
        Cave cave = new Cave(center, random);
        cave.build(level, center.getX() - Cave.EXTENT, center.getX() + Cave.EXTENT, center.getZ() - Cave.EXTENT, center.getZ() + Cave.EXTENT);
        return cave;
    }

    enum Kind { STORE, VAULT, LIBRARY }
    /** A room off the hall: its direction from the centre and what it holds. */
    record Room(Direction side, Kind kind) { }

    public static final class Cave {
        static final int EXTENT = RX + 4 + ROOM_DEPTH + 3;
        public final BlockPos center;
        public final int floorY;
        final List<Room> rooms = new ArrayList<>();
        final float phaseA, phaseB;
        final long blockSeed;

        static Cave of(long seed, int regionX, int regionZ) {
            WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
            random.setLargeFeatureWithSalt(seed, regionX, regionZ, SALT);
            int chunkX = regionX * REGION + random.nextInt(REGION - SEPARATION), chunkZ = regionZ * REGION + random.nextInt(REGION - SEPARATION);
            int y = MIN_CENTRE_Y + random.nextInt(MAX_CENTRE_Y - MIN_CENTRE_Y + 1);
            return new Cave(new BlockPos(chunkX * 16 + 8, y, chunkZ * 16 + 8), random);
        }
        Cave(BlockPos center, RandomSource random) {
            this.center = center;
            floorY = center.getY() - 3;
            phaseA = random.nextFloat() * 6.28F; phaseB = random.nextFloat() * 6.28F;
            blockSeed = random.nextLong();
            List<Direction> sides = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
            sides.remove(random.nextInt(4));   // three rooms, the fourth side left blank
            List<Kind> kinds = new ArrayList<>(List.of(Kind.STORE, Kind.VAULT, Kind.LIBRARY));
            for (Direction side : sides) rooms.add(new Room(side, kinds.remove(random.nextInt(kinds.size()))));
        }
        /** Where the sealed rock stands: the heart of the totem. */
        public BlockPos sealedRock() { return new BlockPos(center.getX(), floorY + 3, center.getZ()); }
        boolean reaches(ChunkPos chunk) {
            return chunk.getMaxBlockX() >= center.getX() - EXTENT && chunk.getMinBlockX() <= center.getX() + EXTENT
                    && chunk.getMaxBlockZ() >= center.getZ() - EXTENT && chunk.getMinBlockZ() <= center.getZ() + EXTENT;
        }
        boolean allowed(WorldGenLevel level) { return floorY - 3 > level.getMinBuildHeight() + 2; }

        double hall(int dx, int dy, int dz) {
            double wobble = 0.08 * Mth.sin(dx * 0.6F + phaseA) * Mth.cos(dz * 0.55F + phaseB);
            return Math.sqrt(sq(dx / (double) RX) + sq(dy / (double) RY) + sq(dz / (double) RZ)) + wobble;
        }

        void build(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = Math.max(minX, center.getX() - EXTENT); x <= Math.min(maxX, center.getX() + EXTENT); x++)
                for (int z = Math.max(minZ, center.getZ() - EXTENT); z <= Math.min(maxZ, center.getZ() + EXTENT); z++)
                    for (int y = floorY - 2; y <= center.getY() + RY + 2; y++) {
                        BlockState state = stateAt(x, y, z); if (state == null) continue;
                        pos.set(x, y, z);
                        BlockState current = level.getBlockState(pos);
                        if (current.is(Blocks.BEDROCK) || current.getDestroySpeed(level, pos) < 0 && !(current.getBlock() instanceof SealedRockBlock) || level.getBlockEntity(pos) != null) continue;
                        level.setBlock(pos, state, 2);
                    }
            furnish(level, minX, maxX, minZ, maxZ);
        }

        /** What belongs at a position, or null outside the cave; block choices hash the position, so every chunk agrees. */
        BlockState stateAt(int x, int y, int z) {
            int dx = x - center.getX(), dz = z - center.getZ(), roll = (int) Math.floorMod(Mth.getSeed(x, y, z) ^ blockSeed, 100L);
            BlockState totem = totem(dx, y - floorY, dz);
            if (totem != null) return totem;
            for (Room room : rooms) {
                BlockState part = room(room, dx, y, dz, roll);
                if (part != null) return part;
            }
            double distance = hall(dx, y - center.getY(), dz);
            if (distance >= SHELL) return null;
            if (distance < 1 && y > floorY) {
                if (y == center.getY() + RY - 2 && Math.floorMod(dx, 7) == 3 && Math.floorMod(dz, 7) == 3 && hall(dx, y + 1 - center.getY(), dz) >= 1)
                    return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
                return Blocks.AIR.defaultBlockState();
            }
            if (distance < 1 && y == floorY) return (Math.floorMod(dx + dz, 2) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState();
            return shell(roll);
        }
        /** The totem: a carved base, the column of runes around the sealed rock, and the four seals of the four mages. */
        BlockState totem(int dx, int h, int dz) {
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && h == 1) return Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
            if (dx == 0 && dz == 0) {
                if (h == 2) return BossUpdate.PURPLE_RUNE.get().defaultBlockState();
                if (h == 3) return BossUpdate.SEALED_ROCK.get().defaultBlockState();
                if (h == 4) return BossUpdate.WHITE_RUNE.get().defaultBlockState();
                if (h == 5) return Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
            }
            if (Math.abs(dx) == 5 && Math.abs(dz) == 5) {
                if (h == 1 || h == 2) return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                if (h == 3) return (dx * dz > 0 ? BossUpdate.PURPLE_RUNE : BossUpdate.WHITE_RUNE).get().defaultBlockState();
            }
            return null;
        }
        /** The room on one side: its box (and walls), with the corridor that joins it to the hall. */
        BlockState room(Room room, int dx, int y, int dz, int roll) {
            Direction side = room.side();
            int along = dx * side.getStepX() + dz * side.getStepZ(), across = dx * side.getStepZ() - dz * side.getStepX(), h = y - floorY;
            int start = RX + 3, end = start + ROOM_DEPTH;
            boolean inRoom = along > start && along <= end && Math.abs(across) <= ROOM_HALF && h >= 1 && h <= ROOM_HEIGHT;
            boolean roomShell = along >= start && along <= end + 1 && Math.abs(across) <= ROOM_HALF + 1 && h >= 0 && h <= ROOM_HEIGHT + 1;
            boolean inCorridor = along >= RX - 3 && along <= start && Math.abs(across) <= CORRIDOR_HALF && h >= 1 && h <= CORRIDOR_HEIGHT;
            boolean corridorShell = along >= RX - 1 && along <= start && Math.abs(across) <= CORRIDOR_HALF + 1 && h >= 0 && h <= CORRIDOR_HEIGHT + 1;
            if (inCorridor) return Blocks.AIR.defaultBlockState();
            if (inRoom) {
                if (room.kind() == Kind.LIBRARY && Math.abs(across) == ROOM_HALF && h <= 3 && along != start + 1) return Blocks.BOOKSHELF.defaultBlockState();
                if (h == ROOM_HEIGHT && along == start + ROOM_DEPTH / 2 + 1 && across == 0) return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
                return Blocks.AIR.defaultBlockState();
            }
            if (roomShell || corridorShell) {
                if (h == 0) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                if (h >= ROOM_HEIGHT + 1 || !roomShell && h >= CORRIDOR_HEIGHT + 1) return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                return (roll < 55 ? Blocks.POLISHED_BLACKSTONE_BRICKS : roll < 80 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
            }
            return null;
        }
        /** A position inside a room, in the room's own terms (along: away from the hall; across: to its right). */
        BlockPos roomPos(Room room, int along, int across, int h) {
            Direction side = room.side();
            int start = RX + 3;
            return new BlockPos(center.getX() + side.getStepX() * (start + along) + side.getStepZ() * across,
                    floorY + h, center.getZ() + side.getStepZ() * (start + along) - side.getStepX() * across);
        }
        /** The containers standing in this chunk: barrels, chests (one holding the blueprint) and the lectern with its book. */
        void furnish(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
            RandomSource random = RandomSource.create(blockSeed);
            for (Room room : rooms) {
                Direction back = room.side().getOpposite();
                switch (room.kind()) {
                    case STORE -> {
                        for (int along = 2; along <= ROOM_DEPTH; along += 2) for (int sign : new int[]{-1, 1}) {
                            BlockPos pos = roomPos(room, along, sign * (ROOM_HALF - 1), 1);
                            Direction facing = sign > 0 ? room.side().getCounterClockWise() : room.side().getClockWise();
                            place(level, pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing), minX, maxX, minZ, maxZ);
                        }
                    }
                    case VAULT -> {
                        int index = 0;
                        for (int along : new int[]{3, 5, 7}) {
                            BlockPos pos = roomPos(room, along, index == 1 ? 0 : (index == 0 ? -(ROOM_HALF - 1) : ROOM_HALF - 1), 1);
                            if (inside(pos, minX, maxX, minZ, maxZ)) {
                                level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, back), 2);
                                RandomizableContainer.setBlockEntityLootTable(level, random, pos, index == 1 ? VAULT : CHEST);
                            }
                            index++;
                        }
                    }
                    case LIBRARY -> {
                        BlockPos pos = roomPos(room, ROOM_DEPTH / 2 + 1, 0, 1);
                        if (inside(pos, minX, maxX, minZ, maxZ)) {
                            level.setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, back).setValue(LecternBlock.HAS_BOOK, true), 2);
                            if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) lectern.setBook(lore());
                        }
                    }
                }
            }
        }
        private static void place(WorldGenLevel level, BlockPos pos, BlockState state, int minX, int maxX, int minZ, int maxZ) {
            if (inside(pos, minX, maxX, minZ, maxZ)) level.setBlock(pos, state, 2);
        }
        private static boolean inside(BlockPos pos, int minX, int maxX, int minZ, int maxZ) {
            return pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ;
        }
    }

    /** The book on the library's lectern: the story of the necromancer and the seal (its pages follow the reader's language). */
    public static ItemStack lore() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 1; i <= 4; i++) pages.add(Filterable.passThrough(Component.translatable("book.ucdm.rocket_tyrant.page" + i)));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Rocket Tyrant"), "Os Quatro Clãs", 0, pages, true));
        return book;
    }
    private static double sq(double value) { return value * value; }
    private static BlockState shell(int roll) {
        if (roll < 30) return Blocks.BLACKSTONE.defaultBlockState();
        if (roll < 50) return Blocks.DEEPSLATE.defaultBlockState();
        if (roll < 65) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        if (roll < 75) return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        if (roll < 85) return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        if (roll < 93) return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        return Blocks.GILDED_BLACKSTONE.defaultBlockState();
    }
}
