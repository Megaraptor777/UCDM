package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloodbone: bone soaked in black blood, the shell of Sageki Kyiozaki's Ideal Form. Nothing breaks it (no tool, no
 * explosion, no boss). It exists only while a domain holds it: every few seconds each block checks that the open domain it
 * is part of still stands, however far across it Sageki is, and crumbles away if not (a shell left behind by an unloaded
 * or vanished domain).
 */
public class BloodboneBlock extends Block {
    private static final int CHECK = 100;
    public BloodboneBlock(Properties properties) { super(properties); }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide) level.scheduleTick(pos, this, CHECK + level.random.nextInt(20));
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (SagekiEntity.holdsShell(level, pos)) level.scheduleTick(pos, this, CHECK);
        else level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}
