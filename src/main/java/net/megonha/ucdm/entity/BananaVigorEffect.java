package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** What the banana shake gives: the healing of the Bananosaurus, a health point a second, which fire stops just as it stops its own. */
public class BananaVigorEffect extends MobEffect {
    /** Until when the drinker, burnt, will not heal. */
    static final String BURNT = "UcdmVigorBurnt";
    public BananaVigorEffect() { super(MobEffectCategory.BENEFICIAL, 0xF2C62E); }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 10 == 0; }
    @Override public boolean applyEffectTick(LivingEntity drinker, int amplifier) {
        if (!(drinker.level() instanceof ServerLevel server)) return true;
        long now = server.getGameTime();
        if (drinker.isOnFire()) { drinker.getPersistentData().putLong(BURNT, now + BananosaurusEntity.SCORCH_TICKS); server.sendParticles(ParticleTypes.SMOKE, drinker.getX(), drinker.getY(0.7), drinker.getZ(), 3, 0.25, 0.3, 0.25, 0.01); return true; }
        if (now >= drinker.getPersistentData().getLong(BURNT) && drinker.getHealth() < drinker.getMaxHealth()) {
            drinker.heal(0.5F * (amplifier + 1)); server.sendParticles(ParticleTypes.HAPPY_VILLAGER, drinker.getX(), drinker.getY(0.6), drinker.getZ(), 1, 0.3, 0.4, 0.3, 0);
        }
        return true;
    }
}
