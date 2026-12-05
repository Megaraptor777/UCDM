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
 * Strawberries, planted from the Morangoceratops's strawberry on farmland like carrots: a low bush that flowers
 * white and then hangs red berries; a ripe one drops one to four strawberries (more with Fortune).
 */
public class StrawberryCropBlock extends CropBlock {
    public static final MapCodec<StrawberryCropBlock> CODEC = simpleCodec(StrawberryCropBlock::new);
    private static final VoxelShape[] SHAPES = new VoxelShape[8];
    static { for (int age = 0; age < 8; age++) SHAPES[age] = Block.box(0, 0, 0, 16, 2 + age, 16); }

    public StrawberryCropBlock(Properties properties) { super(properties); }
    @Override public MapCodec<? extends CropBlock> codec() { return CODEC; }
    @Override protected ItemLike getBaseSeedId() { return MonsterUpdate5.STRAWBERRY.get(); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[getAge(state)]; }
}
