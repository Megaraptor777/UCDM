package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Carbonized, left by Royal Saurophaganax's flamethrower: the creature is charred black, keeps burning (unless it is in
 * water), sheds ash and smoke and moves 25% slower. Its icon is textures/mob_effect/carbonized.png.
 */
public class CarbonizedEffect extends MobEffect {
    public CarbonizedEffect() {
        super(MobEffectCategory.HARMFUL, 0x2A2424);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath("ucdm", "effect.carbonized"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.isInWaterRainOrBubble() && entity.getRemainingFireTicks() < 20) entity.igniteForSeconds(2);
        if (entity.level() instanceof ServerLevel server) {
            server.sendParticles(SaurophaganaxEntity.ASH, entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ(), 4, entity.getBbWidth() * 0.4, entity.getBbHeight() * 0.3, entity.getBbWidth() * 0.4, 0);
            server.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + entity.getBbHeight(), entity.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
        }
        return true;
    }
    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % 10 == 0; }
}
