package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Bloodbone: bone soaked in black blood, the shell of Sageki Kyiozaki's Ideal Form. Nothing breaks it (no tool, no
 * explosion, no boss). It exists only while a domain holds it: every few seconds each block checks for a Sageki with
 * his domain open nearby, and crumbles away if there is none (a shell left behind by an unloaded or vanished domain).
 */
public class BloodboneBlock extends Block {
    private static final int CHECK = 100;
    public BloodboneBlock(Properties properties) { super(properties); }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide) level.scheduleTick(pos, this, CHECK + level.random.nextInt(20));
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean held = !level.getEntitiesOfClass(SagekiEntity.class, new AABB(pos).inflate(SagekiEntity.DOMAIN_RADIUS + 4), SagekiEntity::domainOpen).isEmpty();
        if (held) level.scheduleTick(pos, this, CHECK);
        else level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}
