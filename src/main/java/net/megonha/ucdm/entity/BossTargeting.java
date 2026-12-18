package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

public final class BossTargeting {
    public static final int TRACKING_RANGE = 512;
    private BossTargeting() { }

    public static boolean validVictim(Mob boss, LivingEntity victim) {
        return victim.isAlive() && victim.getType() != boss.getType() && !DryoskelRules.serves(victim, boss) && !XalthurionRules.bowsTo(boss, victim)
                && !SagekiRules.allied(boss, victim)
                && (!BossCategory.sameFamily(boss, victim) || isAggressor(boss, victim))
                && (!(victim instanceof MonochromaticEntity) || !net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy"))
                && (victim instanceof Mob || victim instanceof Player)
                && (!aquatic(victim) || isAggressor(boss, victim))
                && (!(boss instanceof NexusDrakeEntity || boss instanceof NexusDroneEntity) || !(victim instanceof NexusDrakeEntity || victim instanceof NexusDroneEntity))
                && (!(boss instanceof MaterNaturaGaiaEntity) || victim instanceof Player || isAggressor(boss, victim))
                && (!(boss instanceof ElectroniteEntity) || victim instanceof Player || isAggressor(boss, victim))
                && (!(boss instanceof PyrotitanEntity) || victim instanceof Player || isAggressor(boss, victim))
                && (!(boss instanceof AerocolossusEntity) || victim instanceof Player || isAggressor(boss, victim))
                && (!(boss instanceof MonochromaticEntity) || victim instanceof Player || victim instanceof Enemy || isAggressor(boss, victim))
                && (!(victim instanceof Player player) || (!player.isCreative() && !player.isSpectator()));
    }

    /**
     * Fish, squid, dolphins, axolotls, turtles, guardians and the like: bosses leave them alone (unless one hits them
     * first), since chasing them dragged the bosses into rivers and lakes where they got stuck hunting.
     */
    public static boolean aquatic(LivingEntity entity) {
        return entity instanceof WaterAnimal || entity instanceof Guardian || entity.getType().is(EntityTypeTags.AQUATIC);
    }

    public static void acquire(Mob boss, ServerLevel level) {
        if (boss.isNoAi()) return;
        if (afraid(boss)) { boss.setTarget(null); return; }
        validateCurrent(boss);
        LivingEntity current = boss.getTarget();
        if (current != null) return;
        LivingEntity nearest = null;
        double distance = TRACKING_RANGE * TRACKING_RANGE;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(TRACKING_RANGE), e -> canTrack(boss, e))) {
            double candidateDistance = boss.distanceToSqr(candidate);
            if (candidateDistance < distance) { nearest = candidate; distance = candidateDistance; }
        }
        boss.setTarget(nearest);
    }

    /** Frightened by Monochromatic's supremacy or by Vankyu's Anti-Will Aura. */
    public static boolean afraid(Mob boss) {
        return boss.getPersistentData().getLong("UcdmMonoFearUntil") > boss.level().getGameTime() || VankyuAura.afraid(boss);
    }

    public static boolean canTrack(Mob boss, LivingEntity victim) {
        return victim.level() == boss.level() && validVictim(boss, victim)
                && boss.distanceToSqr(victim) <= TRACKING_RANGE * TRACKING_RANGE && boss.hasLineOfSight(victim);
    }

    public static boolean canSee(Mob boss, Entity target) {
        if (target.level() != boss.level() || boss.distanceToSqr(target) > TRACKING_RANGE * TRACKING_RANGE) return false;
        if (isRevealed(boss, target)) return true;
        // LivingEntity.hasLineOfSight hard-codes 128 blocks, independently of FOLLOW_RANGE.
        return boss.level().clip(new ClipContext(boss.getEyePosition(), target.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }

    public static void revealAggressor(Mob boss, DamageSource source) {
        if (source.getEntity() instanceof LivingEntity attacker && attacker != boss && attacker.isAlive()) {
            boss.getPersistentData().putUUID("UcdmRevealedAggressor", attacker.getUUID());
            if (validVictim(boss, attacker)) boss.setTarget(attacker);
        }
    }

    public static boolean isRevealed(Mob boss, Entity target) {
        var data = boss.getPersistentData();
        return isAggressor(boss, target)
                || data.hasUUID("UcdmGaiaSongTarget") && data.getUUID("UcdmGaiaSongTarget").equals(target.getUUID())
                && boss.level().getGameTime() < data.getLong("UcdmGaiaSongUntil");
    }

    public static boolean isAggressor(Mob boss, Entity target) {
        var data = boss.getPersistentData();
        return data.hasUUID("UcdmRevealedAggressor") && data.getUUID("UcdmRevealedAggressor").equals(target.getUUID());
    }

    public static void validateCurrent(Mob boss) {
        if (boss.isNoAi()) return;
        if (afraid(boss)) { boss.setTarget(null); return; }
        LivingEntity current = boss.getTarget();
        if (current != null && !canTrack(boss, current)) {
            boss.setTarget(null);
            boss.getNavigation().stop();
        }
    }
}
