package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** What the broth of a Snakarrot's greens gives: it cures poison, and no poison takes hold while it lasts. */
@EventBusSubscriber(modid = UCDM.MODID)
public class AntidoteEffect extends MobEffect {
    public AntidoteEffect() { super(MobEffectCategory.BENEFICIAL, 0x5DB052); }
    @Override public void onEffectStarted(LivingEntity entity, int amplifier) { entity.removeEffect(MobEffects.POISON); }

    @SubscribeEvent public static void refuse(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(MobEffects.POISON) && event.getEntity().hasEffect(UCDM.ANTIDOTE)) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
}
