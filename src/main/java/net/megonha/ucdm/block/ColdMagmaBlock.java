package net.megonha.ucdm.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cold magma: a blue magma block that freezes instead of burning. Standing on it deals four times the damage of
 * regular magma as freezing damage and applies Slowness III; sneaking cuts the damage back to that of normal magma.
 */
public class ColdMagmaBlock extends MagmaBlock {
    public static final MapCodec<MagmaBlock> CODEC = simpleCodec(ColdMagmaBlock::new);
    public static final float DAMAGE = 4, SNEAKING_DAMAGE = 1;
    public ColdMagmaBlock(Properties properties) { super(properties); }
    @Override public MapCodec<MagmaBlock> codec() { return CODEC; }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity living)) return;
        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        living.hurt(level.damageSources().freeze(), entity.isSteppingCarefully() ? SNEAKING_DAMAGE : DAMAGE);
    }
}
