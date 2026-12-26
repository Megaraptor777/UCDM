package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Cold blood, brewed with a Mogger's ice dust: whoever has it does not freeze and cannot be slowed down. */
public class ColdBloodEffect extends MobEffect {
    public ColdBloodEffect() { super(MobEffectCategory.BENEFICIAL, 0x7FDDF2); }

    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.getTicksFrozen() > 0) entity.setTicksFrozen(0);
        return true;
    }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return true; }

    /** Drunk while slowed down, it cures it. */
    @Override public void onEffectStarted(LivingEntity entity, int amplifier) {
        super.onEffectStarted(entity, amplifier);
        if (!entity.level().isClientSide) entity.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    static void onApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(MobEffects.MOVEMENT_SLOWDOWN) && event.getEntity().hasEffect(MonsterUpdate7.COLD_BLOOD)) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
}
