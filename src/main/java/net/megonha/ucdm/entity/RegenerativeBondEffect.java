package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/**
 * Regenerative Bond, Scathrax's contamination: while it lasts, half of whatever health the victim would regenerate is
 * stolen and sent to the Scathrax that inflicted it. Water washes it off.
 */
public class RegenerativeBondEffect extends MobEffect {
    static final String SOURCE = "UcdmBondSource";
    public RegenerativeBondEffect() { super(MobEffectCategory.HARMFUL, 0x5A0010); }

    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 5 == 0; }
    /** In water the black blood comes off: false takes the effect away. */
    @Override public boolean applyEffectTick(LivingEntity victim, int amplifier) {
        if (!victim.isInWater()) return true;
        if (victim.level() instanceof ServerLevel server) {
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + 0.4, victim.getZ(), 24, 0.5, 0.3, 0.5, 0.02);
            server.sendParticles(ParticleTypes.SPLASH, victim.getX(), victim.getY() + victim.getBbHeight() * 0.7, victim.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
            server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8F, 1.4F);
        }
        return false;
    }

    static void apply(LivingEntity victim, ScathraxEntity source, int ticks) {
        if (victim.addEffect(new MobEffectInstance(UCDM.REGENERATIVE_BOND, ticks, 0, false, true, true), source))
            victim.getPersistentData().putUUID(SOURCE, source.getUUID());
        else if (victim.hasEffect(UCDM.REGENERATIVE_BOND)) victim.getPersistentData().putUUID(SOURCE, source.getUUID());
    }

    public static void onHeal(LivingHealEvent event) {
        LivingEntity victim = event.getEntity();
        if (!victim.hasEffect(UCDM.REGENERATIVE_BOND)) return;
        float stolen = event.getAmount() / 2; event.setAmount(event.getAmount() - stolen);
        if (!(victim.level() instanceof ServerLevel server) || !victim.getPersistentData().hasUUID(SOURCE)) return;
        if (server.getEntity(victim.getPersistentData().getUUID(SOURCE)) instanceof ScathraxEntity scathrax && scathrax.isAlive()) {
            scathrax.heal(stolen);
            server.sendParticles(BloodPoolEntity.FINE_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.45, victim.getZ(), 4, 0.3, 0.3, 0.3, 0.05);
        }
    }
}
