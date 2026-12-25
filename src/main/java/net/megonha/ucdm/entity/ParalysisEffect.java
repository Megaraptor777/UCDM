package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Paralysis as a potion effect (brewed from electric fins): while it lasts the creature is held in electric
 * paralysis (Paralysis), unable to move, jump or strike in melee. Its icon is textures/mob_effect/paralysis.png.
 */
public class ParalysisEffect extends MobEffect {
    public ParalysisEffect() { super(MobEffectCategory.HARMFUL, 0x7FD8FF); }
    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) { Paralysis.hold(entity, 6, false); return true; }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 5 == 0; }
}
