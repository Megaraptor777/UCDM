package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Vortex Labs workstation: a white desk with a keyboard and a monitor scrolling violet code, in Nexus Drake's
 * colours. Its screen faces the player who places it; the model is taller than a block, the collision is the desk.
 */
public class VortexComputerBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<VortexComputerBlock> CODEC = simpleCodec(VortexComputerBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 9, 0, 16, 11, 16), Block.box(1, 0, 1, 15, 9, 15));
    public VortexComputerBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)); }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
}
