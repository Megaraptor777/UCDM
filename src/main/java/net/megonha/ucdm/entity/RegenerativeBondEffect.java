package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/**
 * Regenerative Bond, Scathrax's contamination: while it lasts, every point of health the victim would regenerate is
 * stolen and sent to the Scathrax that inflicted it, so the victim cannot heal at all.
 */
public class RegenerativeBondEffect extends MobEffect {
    static final String SOURCE = "UcdmBondSource";
    public RegenerativeBondEffect() { super(MobEffectCategory.HARMFUL, 0x5A0010); }

    static void apply(LivingEntity victim, ScathraxEntity source, int ticks) {
        if (victim.addEffect(new MobEffectInstance(UCDM.REGENERATIVE_BOND, ticks, 0, false, true, true), source))
            victim.getPersistentData().putUUID(SOURCE, source.getUUID());
        else if (victim.hasEffect(UCDM.REGENERATIVE_BOND)) victim.getPersistentData().putUUID(SOURCE, source.getUUID());
    }

    public static void onHeal(LivingHealEvent event) {
        LivingEntity victim = event.getEntity();
        if (!victim.hasEffect(UCDM.REGENERATIVE_BOND)) return;
        event.setCanceled(true);
        if (!(victim.level() instanceof ServerLevel server) || !victim.getPersistentData().hasUUID(SOURCE)) return;
        if (server.getEntity(victim.getPersistentData().getUUID(SOURCE)) instanceof ScathraxEntity scathrax && scathrax.isAlive()) {
            scathrax.heal(event.getAmount());
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 4, 0.3, 0.3, 0.3, 0.05);
        }
    }
}
