package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A Tattletoad village: three or four mangrove huts on stilts over the swamp, around a square platform with lanterns,
 * each joined to it by a boardwalk, all floors three blocks over the water. A ladder goes down from the platform.
 * Each hut is 9 by 9 with walls four blocks high and a doorway three blocks high (the toads stand 2.4 blocks tall),
 * facing the platform; inside it has a hanging lantern, a barrel (a few fish and lily pads) and a cauldron of water.
 * One to three Tattletoads live in each hut.
 */
public class TattletoadHutFeature extends Feature<NoneFeatureConfiguration> {
    /** Half the width of a hut's walls (9 by 9), the height of its walls, how high the floors stand over the water. */
    public static final int HALF = 4, WALL = 4, RAISE = 3;
    /** How far each hut's centre is from the platform's, and half the width of the platform (5 by 5). */
    public static final int SPACING = 10, PLAZA = 2;
    public TattletoadHutFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        // One village per region, at the candidate chunk's middle (RegionSites), so /ucdm locate finds it.
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(context.origin());
        if (!RegionSites.here(RegionSites.TATTLETOAD_VILLAGE, level, context.chunkGenerator(), chunk)) return false;
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        BlockPos origin = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
        List<BlockPos> huts = village(level, origin.above(RAISE - 1), random, true);
        if (huts.isEmpty()) return false;
        BlockPos center = origin.above(RAISE - 1);
        for (BlockPos hut : huts) {
            int toads = 1 + random.nextInt(3);
            for (int i = 0; i < toads; i++) {
                TattletoadEntity toad = MonsterUpdate11.TATTLETOAD.get().create(level.getLevel());
                if (toad == null) continue;
                toad.moveTo(hut.getX() + 0.5 + random.nextInt(5) - 2, hut.getY() + 1, hut.getZ() + 0.5 + random.nextInt(5) - 2, random.nextFloat() * 360, 0);
                toad.finalizeSpawn(level, level.getCurrentDifficultyAt(hut), MobSpawnType.STRUCTURE, null);
                toad.setPersistenceRequired();
                toad.restrictTo(center, 22);
                level.addFreshEntity(toad);
            }
        }
        return true;
    }

    /** Whether a floor at {@code floorY} can stand over (x, z): ground or shallow water below it, not a hill or deep lake. */
    private static boolean site(WorldGenLevel level, int x, int z, int floorY) {
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        if (ground > floorY - 1 || floorY - ground > 9) return false;
        BlockState base = level.getBlockState(new BlockPos(x, ground - 1, z));
        return base.is(BlockTags.DIRT) || base.is(Blocks.MUD) || base.is(Blocks.CLAY) || base.is(BlockTags.SAND) || base.is(Blocks.GRAVEL);
    }

    /**
     * The village around a platform at {@code center}: the platform, and a hut with a boardwalk on three or four of
     * its sides (where the ground allows, if {@code checkSites}). Returns the huts' floor centres.
     */
    public static List<BlockPos> village(WorldGenLevel level, BlockPos center, RandomSource random, boolean checkSites) {
        List<Direction> sides = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        net.minecraft.Util.shuffle(sides, random);
        int wanted = 3 + random.nextInt(2);
        List<BlockPos> huts = new ArrayList<>();
        for (Direction side : sides) {
            if (huts.size() == wanted) break;
            BlockPos hut = center.relative(side, SPACING);
            if (checkSites && !site(level, hut.getX(), hut.getZ(), hut.getY())) continue;
            build(level, hut, side.getOpposite());
            // The boardwalk, three wide, from the platform's edge to the doorway.
            for (int d = PLAZA + 1; d < SPACING - HALF; d++) for (int w = -1; w <= 1; w++)
                deck(level, center.relative(side, d).relative(side.getClockWise(), w), w == 0 && d == (PLAZA + SPACING - HALF) / 2);
            huts.add(hut);
        }
        if (huts.isEmpty()) return huts;
        // The platform, with a lantern on a post at each corner.
        for (int x = -PLAZA; x <= PLAZA; x++) for (int z = -PLAZA; z <= PLAZA; z++)
            deck(level, center.offset(x, 0, z), Math.abs(x) == PLAZA && Math.abs(z) == PLAZA);
        for (int x : new int[] {-PLAZA, PLAZA}) for (int z : new int[] {-PLAZA, PLAZA}) {
            level.setBlock(center.offset(x, 1, z), Blocks.MANGROVE_FENCE.defaultBlockState(), 2);
            level.setBlock(center.offset(x, 2, z), Blocks.LANTERN.defaultBlockState(), 2);
        }
        // A ladder from the platform down to the water, on the outside of a corner stilt (between two huts).
        BlockPos post = center.offset(PLAZA, 0, PLAZA);
        BlockPos rung = post.south();
        for (int i = 0; i < 16; i++, rung = rung.below()) {
            if (i > 0 && !open(level, rung)) break;
            level.setBlock(rung, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH).setValue(LadderBlock.WATERLOGGED, !level.getFluidState(rung).isEmpty()), 2);
        }
        return huts;
    }

    private static boolean open(WorldGenLevel level, BlockPos pos) { return level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty(); }
    private static boolean clearable(WorldGenLevel level, BlockPos pos) { return open(level, pos) || level.getBlockState(pos).is(BlockTags.LEAVES); }
    /** One block of boardwalk: planks, room above it to walk, and a stilt under it if asked (down to the ground). */
    private static void deck(WorldGenLevel level, BlockPos pos, boolean stilt) {
        level.setBlock(pos, Blocks.MANGROVE_PLANKS.defaultBlockState(), 2);
        for (int y = 1; y <= 3; y++) if (clearable(level, pos.above(y))) level.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), 2);
        if (stilt) stilt(level, pos.below());
    }
    private static void stilt(WorldGenLevel level, BlockPos pos) {
        for (int i = 0; i < 16 && open(level, pos); i++, pos = pos.below()) level.setBlock(pos, Blocks.MANGROVE_LOG.defaultBlockState(), 2);
    }

    /** One hut, its floor centred on {@code floor}, its doorway facing {@code door}; the stilts reach down to solid ground. */
    public static void build(WorldGenLevel level, BlockPos floor, Direction door) {
        BlockState planks = Blocks.MANGROVE_PLANKS.defaultBlockState(), log = Blocks.MANGROVE_LOG.defaultBlockState();
        BlockState slab = Blocks.MANGROVE_SLAB.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        // The stilts: at the corners and the middle of each side, down to the first solid block (through water and mud).
        for (int x : new int[] {-HALF, 0, HALF}) for (int z : new int[] {-HALF, 0, HALF})
            if (x != 0 || z != 0) stilt(level, floor.offset(x, -1, z));
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            boolean corner = Math.abs(x) == HALF && Math.abs(z) == HALF, wall = Math.abs(x) == HALF || Math.abs(z) == HALF;
            level.setBlock(floor.offset(x, 0, z), planks, 2);
            for (int y = 1; y <= WALL; y++) level.setBlock(floor.offset(x, y, z), corner ? log : wall ? planks : air, 2);
            level.setBlock(floor.offset(x, WALL + 1, z), planks, 2);   // the ceiling
        }
        // The roof: a rim of slabs over the eaves and a smaller step of slabs on top.
        for (int x = -HALF - 1; x <= HALF + 1; x++) for (int z = -HALF - 1; z <= HALF + 1; z++) {
            if (Math.abs(x) == HALF + 1 || Math.abs(z) == HALF + 1) level.setBlock(floor.offset(x, WALL + 1, z), slab.setValue(SlabBlock.TYPE, SlabType.TOP), 2);
            if (Math.abs(x) <= HALF - 1 && Math.abs(z) <= HALF - 1) level.setBlock(floor.offset(x, WALL + 2, z), slab, 2);
        }
        // The doorway, three blocks high, and a window two wide on each other side.
        for (int y = 1; y <= 3; y++) level.setBlock(floor.relative(door, HALF).above(y), air, 2);
        for (Direction side : new Direction[] {door.getClockWise(), door.getCounterClockWise(), door.getOpposite()}) {
            BlockPos middle = floor.relative(side, HALF).above(2);
            for (int w : new int[] {-1, 1}) level.setBlock(middle.relative(side.getClockWise(), w), Blocks.MANGROVE_FENCE.defaultBlockState(), 2);
        }
        // A step of planks outside the doorway, so it opens onto the boardwalk even on its own.
        level.setBlock(floor.relative(door, HALF + 1), planks, 2);
        for (int y = 1; y <= 3; y++) if (clearable(level, floor.relative(door, HALF + 1).above(y))) level.setBlock(floor.relative(door, HALF + 1).above(y), air, 2);
        // Inside: a lantern under the ceiling, a barrel and a cauldron of water in the back corners.
        level.setBlock(floor.above(WALL), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
        Direction back = door.getOpposite();
        BlockPos barrel = floor.relative(back, HALF - 1).relative(back.getClockWise(), HALF - 1).above();
        level.setBlock(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), 2);
        if (level.getBlockEntity(barrel) instanceof BarrelBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.COD, 3));
            chest.setItem(4, new ItemStack(Items.SALMON, 2));
            chest.setItem(13, new ItemStack(Items.LILY_PAD, 4));
        }
        level.setBlock(floor.relative(back, HALF - 1).relative(back.getCounterClockWise(), HALF - 1).above(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), 2);
    }
}
