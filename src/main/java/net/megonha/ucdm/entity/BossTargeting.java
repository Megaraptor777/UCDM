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
                && (!(victim instanceof MonochromaticEntity) || MonochromaticSupremacy.exempt(boss) || !net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy"))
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
        if (switchToVisiblePlayer(boss, level) || boss.getTarget() != null) return;
        LivingEntity nearest = null;
        double distance = TRACKING_RANGE * TRACKING_RANGE;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(TRACKING_RANGE), e -> canTrack(boss, e))) {
            double candidateDistance = boss.distanceToSqr(candidate);
            if (candidateDistance < distance) { nearest = candidate; distance = candidateDistance; }
        }
        boss.setTarget(nearest);
        if (nearest != null) remember(boss, nearest);
    }

    /** Frightened by Monochromatic's supremacy or by Vankyu's Anti-Will Aura. */
    public static boolean afraid(Mob boss) {
        return boss.getPersistentData().getLong("UcdmMonoFearUntil") > boss.level().getGameTime() || VankyuAura.afraid(boss);
    }

    /** Whether it can notice this victim now: that takes seeing it, or having been hurt by it. */
    public static boolean canTrack(Mob boss, LivingEntity victim) {
        return inReach(boss, victim) && (boss.hasLineOfSight(victim) || isRevealed(boss, victim));
    }
    private static boolean inReach(Mob boss, LivingEntity victim) {
        return victim.level() == boss.level() && validVictim(boss, victim) && boss.distanceToSqr(victim) <= TRACKING_RANGE * TRACKING_RANGE;
    }

    // --- Memory of the prey: hiding behind a tree or a wall is no escape from a boss that has already seen you ---
    /** Other creatures are given up after 10 s out of sight, or it would spend its life after a cow in some cave. */
    static final int CREATURE_MEMORY = 200;
    /** With its player hidden for 5 s, another one in plain sight takes over as the prey. */
    static final int SWITCH_AFTER = 100;
    static final String SEEN = "UcdmSeenTarget", SEEN_AT = "UcdmSeenTargetAt";

    /** Whether it keeps going after this victim: a player it has seen is never forgotten, even through walls, within the tracking range. */
    public static boolean keepsTracking(Mob boss, LivingEntity victim) {
        return inReach(boss, victim) && (hasSeen(boss, victim) && (victim instanceof Player || hiddenTicks(boss) <= CREATURE_MEMORY) || canTrack(boss, victim));
    }
    private static boolean hasSeen(Mob boss, Entity victim) {
        var data = boss.getPersistentData();
        return data.hasUUID(SEEN) && data.getUUID(SEEN).equals(victim.getUUID());
    }
    private static long hiddenTicks(Mob boss) { return boss.level().getGameTime() - boss.getPersistentData().getLong(SEEN_AT); }
    private static void remember(Mob boss, LivingEntity victim) {
        boss.getPersistentData().putUUID(SEEN, victim.getUUID());
        boss.getPersistentData().putLong(SEEN_AT, boss.level().getGameTime());
    }
    /** Its player has been hiding for a while and another stands in plain sight: that one becomes the target. */
    public static boolean switchToVisiblePlayer(Mob boss, ServerLevel level) {
        if (!(boss.getTarget() instanceof Player current) || !hasSeen(boss, current) || hiddenTicks(boss) < SWITCH_AFTER) return false;
        Player nearest = null;
        for (Player player : level.players())
            if (player != current && canTrack(boss, player) && (nearest == null || boss.distanceToSqr(player) < boss.distanceToSqr(nearest))) nearest = player;
        if (nearest == null) return false;
        boss.setTarget(nearest); remember(boss, nearest);
        return true;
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
        if (current == null) return;
        if (canTrack(boss, current)) remember(boss, current);
        else if (!keepsTracking(boss, current)) {
            boss.setTarget(null);
            boss.getNavigation().stop();
        }
    }
}
