package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A Mogger den: a little dome of packed snow on the frozen surface, hollow inside, with a floor of packed ice, a low
 * doorway, a snow layer drifting in and two or three Moggers living in it.
 */
public class MoggerDenFeature extends Feature<NoneFeatureConfiguration> {
    public static final int RADIUS = 3;
    public MoggerDenFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        // One den per region, at the candidate chunk's middle (RegionSites), so /ucdm locate finds it.
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(context.origin());
        if (!RegionSites.here(RegionSites.MOGGER_DEN, level, context.chunkGenerator(), chunk)) return false;
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        BlockPos origin = new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
        build(level, origin, Direction.Plane.HORIZONTAL.getRandomDirection(random));
        int moggers = 2 + random.nextInt(2);
        for (int i = 0; i < moggers; i++) {
            MoggerEntity mogger = MonsterUpdate7.MOGGER.get().create(level.getLevel());
            if (mogger == null) continue;
            mogger.moveTo(origin.getX() + 0.5 + random.nextInt(3) - 1, origin.getY() + 0.1, origin.getZ() + 0.5 + random.nextInt(3) - 1, random.nextFloat() * 360, 0);
            mogger.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), MobSpawnType.STRUCTURE, null);
            mogger.setPersistenceRequired();
            level.addFreshEntity(mogger);
        }
        return true;
    }

    /** The dome (radius 3, hollow), its ice floor and a doorway facing {@code door}. */
    public static void build(WorldGenLevel level, BlockPos origin, Direction door) {
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            double flat = Math.sqrt(x * x + z * z);
            if (flat > RADIUS + 0.5) continue;
            level.setBlock(origin.offset(x, -1, z), Blocks.PACKED_ICE.defaultBlockState(), 2);   // the floor
            for (int y = 0; y <= RADIUS; y++) {
                double d = Math.sqrt(x * x + y * y * 1.2 + z * z);   // a little squashed, closed at the top
                BlockPos pos = origin.offset(x, y, z);
                if (d <= RADIUS + 0.5 && d > RADIUS - 0.6) level.setBlock(pos, Blocks.SNOW_BLOCK.defaultBlockState(), 2);
                else if (d <= RADIUS - 0.6) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // The doorway: two blocks high through the wall on one side, with a drift of snow at its threshold.
        for (int step = RADIUS - 1; step <= RADIUS + 1; step++)
            for (int y = 0; y <= 1; y++) level.setBlock(origin.relative(door, step).above(y), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(origin.relative(door, RADIUS - 1), Blocks.SNOW.defaultBlockState(), 2);
        level.setBlock(origin.relative(door.getOpposite(), 1).above(0), Blocks.BLUE_ICE.defaultBlockState(), 2);   // a lump of blue ice at the back
    }
}
