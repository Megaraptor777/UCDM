package net.megonha.ucdm.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cryogenic glass: the frosted walls of the cage in the Laboratório Maximus's chamber, frozen on the inside. It is as
 * fragile as glass and drops nothing; break any pane (by hand, an explosion, anything) and the chamber fails: the
 * frozen Made In Sauron inside wakes up and the whole cage shatters.
 */
public class CryoGlassBlock extends TransparentBlock {
    public CryoGlassBlock(Properties properties) { super(properties); }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (level instanceof ServerLevel server && !newState.is(this)) MaximusLab.release(server, pos, null);
    }

    /** Frost drifting inside the cage. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0)
            level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, -0.01, 0);
    }
}
