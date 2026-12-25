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
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Planted Seed: three blows in a row from Dryoskel leave a seed under the skin. Water or rain washes it out and milk kills it; if its
 * ten seconds run out it sprouts, holds its host still and feeds on it for him.
 */
public class PlantedSeedEffect extends MobEffect {
    static final String SOWER = "UcdmSeedSower";
    static final int TICKS = 200;
    public PlantedSeedEffect() { super(MobEffectCategory.HARMFUL, 0x54BE34); }

    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 5 == 0; }
    @Override public boolean applyEffectTick(LivingEntity host, int amplifier) {
        if (!(host.level() instanceof ServerLevel server)) return true;
        if (host.isInWaterRainOrBubble()) {
            server.sendParticles(ParticleTypes.SPLASH, host.getX(), host.getY() + host.getBbHeight() * 0.7, host.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
            server.playSound(null, host.getX(), host.getY(), host.getZ(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.8F, 1.4F);
            return false;
        }
        if (host.tickCount % 20 < 5) {   // it beats under the skin
            server.sendParticles(DryoskelEntity.VENOM, host.getX(), host.getY() + host.getBbHeight() * 0.6, host.getZ(), 5, 0.2, 0.2, 0.2, 0);
            server.playSound(null, host.getX(), host.getY(), host.getZ(), SoundEvents.AZALEA_PLACE, SoundSource.HOSTILE, 0.8F, 0.6F);
        }
        return true;
    }
    static void plant(LivingEntity host, DryoskelEntity sower) {
        if (host.hasEffect(UCDM.PLANTED_SEED) || !host.addEffect(new MobEffectInstance(UCDM.PLANTED_SEED, TICKS, 0, false, true, true), sower)) return;
        host.getPersistentData().putUUID(SOWER, sower.getUUID());
        host.level().playSound(null, host.getX(), host.getY(), host.getZ(), SoundEvents.CROP_PLANTED, SoundSource.HOSTILE, 2, 0.5F);
    }
    /** Nobody washed it out in time. */
    public static void expired(MobEffectEvent.Expired event) {
        LivingEntity host = event.getEntity(); var data = host.getPersistentData();
        if (event.getEffectInstance() == null || !event.getEffectInstance().is(UCDM.PLANTED_SEED) || !(host.level() instanceof ServerLevel server) || !data.hasUUID(SOWER)) return;
        if (host.isAlive() && server.getEntity(data.getUUID(SOWER)) instanceof DryoskelEntity sower && sower.isAlive() && BossTargeting.validVictim(sower, host)) DryoskelGrowthEntity.sprout(server, sower, host);
        data.remove(SOWER);
    }
}
