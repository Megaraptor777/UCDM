package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Cosmic Transcendence, from Chemical U: while it lasts the bosses' damage cap does not hold against this player's
 * blows, whatever the weapon (UniversalRules#capped). Faint violet sparks circle the drinker.
 */
public class CosmicTranscendenceEffect extends MobEffect {
    public CosmicTranscendenceEffect() { super(MobEffectCategory.BENEFICIAL, 0x6A2BA8); }
    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level) {
            double a = entity.tickCount * 0.35;
            level.sendParticles(ParticleTypes.WITCH, entity.getX() + Math.cos(a) * 0.8, entity.getY() + 1.0, entity.getZ() + Math.sin(a) * 0.8, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, entity.getX() - Math.cos(a) * 0.8, entity.getY() + 1.4, entity.getZ() - Math.sin(a) * 0.8, 1, 0, 0, 0, 0);
        }
        return true;
    }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 4 == 0; }
}
