package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Thermojurassic venom, from the Sauronyx's bite and from potions brewed with its teeth: a poison three times as strong
 * as the vanilla one (3 damage at the poison's pace, 25 ticks halved for each level), and unlike it, it can kill.
 */
public class ThermojurassicVenomEffect extends MobEffect {
    public static final float DAMAGE = 3;
    public ThermojurassicVenomEffect() { super(MobEffectCategory.HARMFUL, 0xE0641E); }

    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        PrimordialEnergy.hurt(entity, entity.damageSources().magic(), DAMAGE, Release.POISON);
        return true;
    }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        int interval = 25 >> amplifier;
        return interval <= 0 || duration % interval == 0;
    }
}
