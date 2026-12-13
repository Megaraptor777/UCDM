package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A banana sapling (from the Bananossauro), planted on grass, dirt or sand. Like a vanilla sapling it grows in two
 * steps, and then becomes a banana tree: a stem of six to nine blocks crowned with broad drooping leaves, with one or
 * two bunches of bananas hanging under them.
 */
public class BananaSaplingBlock extends BushBlock implements BonemealableBlock {
    public static final MapCodec<BananaSaplingBlock> CODEC = simpleCodec(BananaSaplingBlock::new);
    public static final IntegerProperty STAGE = BlockStateProperties.STAGE;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 14, 13);

    public BananaSaplingBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(STAGE, 0)); }
    @Override protected MapCodec<? extends BushBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(STAGE); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) { return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND); }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(7) == 0) advance(level, pos, state, random);
    }
    void advance(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (state.getValue(STAGE) == 0) level.setBlock(pos, state.cycle(STAGE), 4);
        else grow(level, pos, random);
    }

    /** Builds the tree if there is room; returns false (leaving the sapling) otherwise. */
    public static boolean grow(ServerLevel level, BlockPos pos, RandomSource random) { return build(level, pos, random); }

    /**
     * The banana tree (0.32.0: taller, a stem of six to nine blocks). Works both for a growing sapling and in world
     * generation: every leaf gets its real distance from the stem as it is placed, so nothing has to tick to keep them.
     */
    public static boolean build(net.minecraft.world.level.LevelAccessor level, BlockPos pos, RandomSource random) {
        int height = 6 + random.nextInt(4);
        for (int y = 1; y <= height + 2; y++) if (!level.getBlockState(pos.above(y)).canBeReplaced()) return false;
        BlockState stem = MonsterUpdate3.BANANA_STEM.get().defaultBlockState();
        BlockState leaves = MonsterUpdate3.BANANA_LEAVES.get().defaultBlockState();
        level.setBlock(pos, stem, 3);
        for (int y = 1; y < height; y++) level.setBlock(pos.above(y), stem, 3);
        BlockPos top = pos.above(height);
        java.util.Set<BlockPos> crown = new java.util.LinkedHashSet<>();
        crown.add(top); crown.add(top.above());
        // Broad fronds: out two to four blocks each way, the tip drooping below the last leaf (face to face, never
        // only corner to corner, or it would count as cut off and wither).
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int reach = 2 + random.nextInt(3);
            for (int i = 1; i <= reach; i++) crown.add(top.relative(dir, i));
            crown.add(top.relative(dir, reach).below());
            crown.add(top.relative(dir).relative(dir.getClockWise()));
        }
        // Distance from the stem, step by step through the crown (the top leaf sits on the stem: 1).
        java.util.Map<BlockPos, Integer> distance = new java.util.HashMap<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        distance.put(top, 1); queue.add(top);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = at.relative(dir);
                if (crown.contains(next) && !distance.containsKey(next)) { distance.put(next, distance.get(at) + 1); queue.add(next); }
            }
        }
        for (BlockPos leaf : crown)
            place(level, leaf, leaves.setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, Math.min(7, distance.getOrDefault(leaf, 7))));
        // One or two bunches hang under the fronds, right against the stem.
        int bunches = 1 + random.nextInt(2);
        for (Direction dir : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            if (bunches == 0) break;
            BlockPos at = top.below().relative(dir);
            if (level.getBlockState(at).canBeReplaced()) { level.setBlock(at, MonsterUpdate3.BANANA_BUNCH.get().defaultBlockState(), 3); bunches--; }
        }
        return true;
    }
    private static void place(net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockState state) { if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, state, 3); }

    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) { return true; }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) { return random.nextFloat() < 0.45F; }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) { advance(level, pos, state, random); }
}
