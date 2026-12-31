package net.megonha.ucdm.block;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.StegasEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Stegas stakes: splinters of its plates driven into a board. Whoever walks into them is held back and pricked (5 damage, twice a
 * second), and whoever falls on them, by as much more as they fell from; never a Stegas.
 */
public class StegasStakesBlock extends Block {
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stegas_stakes"));
    public static final float PRICK = 5, PER_BLOCK_FALLEN = 2;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 11, 16);

    public StegasStakesBlock(Properties properties) { super(properties); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP); }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, beside, level, pos, besidePos);
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity victim) || victim instanceof StegasEntity || victim.getY() > pos.getY() + 0.7) return;
        float fallen = victim.fallDistance;
        victim.makeStuckInBlock(state, new Vec3(0.55, 0.85, 0.55));
        if (level.isClientSide || !victim.isAlive()) return;
        boolean fell = fallen > 1.5F, moved = victim.xOld != victim.getX() || victim.zOld != victim.getZ() || victim.xo != victim.getX() || victim.zo != victim.getZ();
        if ((fell || moved || victim.tickCount % 20 == 0) && victim.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE)), PRICK + (fell ? PER_BLOCK_FALLEN * fallen : 0)))
            level.playSound(null, pos, UCDM.STEGAS_STAKES_PRICK.get(), SoundSource.BLOCKS, 0.9F, 0.9F + level.random.nextFloat() * 0.2F);
    }
}
