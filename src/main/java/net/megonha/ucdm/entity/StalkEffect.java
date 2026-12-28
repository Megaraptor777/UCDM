package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * An Arkarnis's stealth, brewed with its hide: whoever has it is translucent, and monsters only notice them from half as far. Hurting
 * anyone puts an end to it.
 */
public class StalkEffect extends MobEffect {
    /** Changes nothing: only players know their own effects, but everyone around is told of these, and so may see through them. */
    private static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stalk");
    /** Of how far monsters notice anyone else. */
    public static final double NOTICED = 0.5;
    public StalkEffect() { super(MobEffectCategory.BENEFICIAL, 0x3A2438); addAttributeModifier(Attributes.MOVEMENT_SPEED, MARK, 0, AttributeModifier.Operation.ADD_VALUE); }

    /** On both sides. */
    public static boolean has(LivingEntity entity) { var speed = entity.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(MARK); }
    static void onSeen(LivingEvent.LivingVisibilityEvent event) { if (event.getLookingEntity() instanceof Enemy && event.getEntity().hasEffect(MonsterUpdate3.STALK)) event.modifyVisibility(NOTICED); }
    static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof Player player) || event.getEntity() == player || !(player.level() instanceof ServerLevel level) || !player.removeEffect(MonsterUpdate3.STALK)) return;
        level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.5), player.getZ(), 24, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, player.blockPosition(), UCDM.ARKARNIS_UNVEIL.get(), SoundSource.PLAYERS, 1, 1);
    }
}
