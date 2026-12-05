package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pineapple bromeliad, planted from the Abacaxitos's pineapple on farmland. A rosette of spiky leaves grows for
 * eight stages (at half the speed of other crops), flowers, and ripens a golden pineapple in its centre. The plant
 * lives on: a click on a ripe one picks one or two pineapples and leaves the bromeliad to fruit again. Breaking it
 * gives back the pineapple it grew from, plus the fruit if ripe.
 */
public class PineappleBromeliadBlock extends CropBlock {
    public static final MapCodec<PineappleBromeliadBlock> CODEC = simpleCodec(PineappleBromeliadBlock::new);
    /** The stage a picked bromeliad falls back to: a full rosette without its fruit. */
    public static final int PICKED_AGE = 4;
    private static final VoxelShape[] SHAPES = {Block.box(4, 0, 4, 12, 4, 12), Block.box(3, 0, 3, 13, 6, 13), Block.box(2, 0, 2, 14, 8, 14),
            Block.box(2, 0, 2, 14, 9, 14), Block.box(1, 0, 1, 15, 10, 15), Block.box(1, 0, 1, 15, 11, 15), Block.box(1, 0, 1, 15, 12, 15), Block.box(1, 0, 1, 15, 14, 15)};

    public PineappleBromeliadBlock(Properties properties) { super(properties); }
    @Override public MapCodec<? extends CropBlock> codec() { return CODEC; }
    @Override protected ItemLike getBaseSeedId() { return UCDM.PINEAPPLE.get(); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[getAge(state)]; }

    /** Pineapples take their time: only every other growth tick counts. */
    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextBoolean()) super.randomTick(state, level, pos, random);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isMaxAge(state)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            Block.popResource(level, pos, new ItemStack(UCDM.PINEAPPLE.get(), 1 + level.random.nextInt(2)));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
            level.setBlock(pos, getStateForAge(PICKED_AGE), 2);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
