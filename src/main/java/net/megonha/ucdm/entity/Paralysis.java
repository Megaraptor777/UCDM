package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Electric paralysis from Electronite's taser and Electromagnetic Pulse. It is not a potion effect, so it reaches
 * everything (bosses included): movement, jumping and flight are cancelled through attribute modifiers, which also
 * reach the player's client, and a paralysed creature cannot strike in melee until it wears off.
 */
public final class Paralysis {
    static final String UNTIL = "UcdmParalyzedUntil", SONIC = "UcdmParalysisSonic";
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "electric_paralysis");
    private Paralysis() { }

    public static void apply(LivingEntity victim, int ticks) { apply(victim, ticks, false); }
    /** Sonic paralysis (Aerocolossus's scream) is the same stillness, shown by stunned stars instead of sparks. */
    public static void apply(LivingEntity victim, int ticks, boolean sonic) { hold(victim, shortened(victim, ticks), sonic); }

    /** The Jungle King's Bracelet, anywhere in the inventory: every paralysis lasts half as long. */
    public static boolean braced(LivingEntity victim) {
        return victim instanceof Player player && player.getInventory().contains(stack -> stack.is(MonsterUpdate4.JUNGLE_KING_BRACELET.get()));
    }
    private static int shortened(LivingEntity victim, int ticks) {
        if (ticks < 2 || !braced(victim)) return ticks;
        if (victim.level() instanceof ServerLevel level && !paralyzed(victim)) {
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, victim.getX(), victim.getY(0.6), victim.getZ(), 24, 0.5, 0.6, 0.5, 0.05);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
        }
        return (ticks + 1) / 2;
    }
    private static boolean halving;
    /** The same for the paralysis that comes as a potion effect. */
    public static void shorten(MobEffectEvent.Applicable event) {
        MobEffectInstance effect = event.getEffectInstance(); LivingEntity victim = event.getEntity();
        if (halving || victim.level().isClientSide || effect == null || !effect.is(UCDM.PARALYSIS) || effect.isInfiniteDuration() || victim.hasEffect(UCDM.PARALYSIS) || !braced(victim)) return;
        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        halving = true;
        try { victim.addEffect(new MobEffectInstance(effect.getEffect(), shortened(victim, effect.getDuration()), effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon())); }
        finally { halving = false; }
    }
    static void hold(LivingEntity victim, int ticks, boolean sonic) {
        if (sonic && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()))) victim.getPersistentData().putBoolean(SONIC, true);
        else if (!sonic) victim.getPersistentData().remove(SONIC);
        if (victim instanceof ElectroniteEntity || victim instanceof BogarasEntity || victim instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        long until = victim.level().getGameTime() + ticks;
        victim.getPersistentData().putLong(UNTIL, Math.max(until, victim.getPersistentData().getLong(UNTIL)));
        for (var attribute : new AttributeInstance[]{victim.getAttribute(Attributes.MOVEMENT_SPEED), victim.getAttribute(Attributes.JUMP_STRENGTH), victim.getAttribute(Attributes.FLYING_SPEED)})
            if (attribute != null && !attribute.hasModifier(MODIFIER))
                attribute.addTransientModifier(new AttributeModifier(MODIFIER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (victim instanceof Mob mob) mob.getNavigation().stop();
        victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0); victim.hurtMarked = true;
    }
    public static boolean paralyzed(LivingEntity entity) { return entity.getPersistentData().getLong(UNTIL) > entity.level().getGameTime(); }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living) || !(living.level() instanceof ServerLevel level) || !living.getPersistentData().contains(UNTIL)) return;
        if (!paralyzed(living)) { release(living); return; }
        if (living instanceof Mob mob) mob.getNavigation().stop();
        living.setDeltaMovement(0, Math.min(0, living.getDeltaMovement().y), 0);
        if (level.getGameTime() % 4 == 0)
            level.sendParticles(living.getPersistentData().getBoolean(SONIC) ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.ELECTRIC_SPARK, living.getX(), living.getY() + living.getBbHeight() * 0.6, living.getZ(), 4,
                    living.getBbWidth() * 0.4, living.getBbHeight() * 0.3, living.getBbWidth() * 0.4, 0.05);
    }
    static void release(LivingEntity living) {
        living.getPersistentData().remove(UNTIL); living.getPersistentData().remove(SONIC);
        for (var attribute : new AttributeInstance[]{living.getAttribute(Attributes.MOVEMENT_SPEED), living.getAttribute(Attributes.JUMP_STRENGTH), living.getAttribute(Attributes.FLYING_SPEED)})
            if (attribute != null) attribute.removeModifier(MODIFIER);
    }
    /** A paralysed attacker's melee strikes do nothing. */
    public static void blockMelee(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && attacker == event.getSource().getEntity() && paralyzed(attacker)) event.setCanceled(true);
    }
}
