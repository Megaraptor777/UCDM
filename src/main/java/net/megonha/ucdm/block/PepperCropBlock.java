package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.megonha.ucdm.entity.MonsterUpdate5;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Peppers, planted from the Pipimentox's pepper on farmland like carrots: an upright plant with paired leaves that
 * flowers white and then hangs long red peppers; a ripe one drops one to four peppers (more with Fortune).
 */
public class PepperCropBlock extends CropBlock {
    public static final MapCodec<PepperCropBlock> CODEC = simpleCodec(PepperCropBlock::new);
    private static final VoxelShape[] SHAPES = new VoxelShape[8];
    static { for (int age = 0; age < 8; age++) SHAPES[age] = Block.box(0, 0, 0, 16, 2 + age * 12 / 7, 16); }

    public PepperCropBlock(Properties properties) { super(properties); }
    @Override public MapCodec<? extends CropBlock> codec() { return CODEC; }
    @Override protected ItemLike getBaseSeedId() { return MonsterUpdate5.PEPPER.get(); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[getAge(state)]; }
}
