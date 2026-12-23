package net.megonha.ucdm.entity;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.phys.Vec3;

/** Pursue a valid boss target through short paths instead of giving up on one distant, partial path. */
public class LongRangeMeleeAttackGoal extends MeleeAttackGoal {
    private final BooleanSupplier canMove;
    private final double speed;
    private int pathCooldown, attackCooldown;
    private Vec3 waypoint;

    public LongRangeMeleeAttackGoal(PathfinderMob mob, double speed, BooleanSupplier canMove) {
        super(mob, speed, true);
        this.speed = speed; this.canMove = canMove;
    }

    @Override public boolean canUse() { return canPursue(); }
    @Override public boolean canContinueToUse() { return canPursue(); }
    private boolean canPursue() {
        LivingEntity target = mob.getTarget();
        return !mob.isNoAi() && canMove.getAsBoolean() && target != null && BossTargeting.keepsTracking(mob, target);
    }
    @Override public void start() { mob.setAggressive(true); pathCooldown = 0; attackCooldown = 0; waypoint = null; }
    @Override public void stop() { super.stop(); waypoint = null; }
    @Override public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) return;
        mob.getLookControl().setLookAt(target, 30, 30);
        if (attackCooldown > 0) attackCooldown--;
        if (--pathCooldown <= 0) {
            pathCooldown = 10;
            waypoint = nextWaypoint(mob, target);
            mob.getNavigation().moveTo(waypoint.x, waypoint.y, waypoint.z, speed);
        }
        if (mob.getNavigation().isDone() && waypoint != null && !mob.isWithinMeleeAttackRange(target)) {
            // A failed local path is not a reason to forget a target: keep steering with ordinary collisions.
            mob.getMoveControl().setWantedPosition(waypoint.x, waypoint.y, waypoint.z, speed);
            if (mob.horizontalCollision && mob.onGround() && mob.tickCount % 10 == 0) mob.getJumpControl().jump();
        }
        checkAndPerformAttack(target);
    }
    public static Vec3 nextWaypoint(PathfinderMob mob, LivingEntity target) {
        Vec3 horizontal = target.position().subtract(mob.position()).multiply(1, 0, 1);
        if (horizontal.lengthSqr() <= 16 * 16) return target.position();
        Vec3 desired = mob.position().add(horizontal.normalize().scale(16));
        if (mob.level() instanceof ServerLevel level) {
            Vec3 landing = BossMovement.nearbyLanding(level, mob, desired);
            if (landing != null) return landing;
        }
        return desired;
    }
    @Override protected boolean isTimeToAttack() { return attackCooldown == 0; }
    @Override protected void resetAttackCooldown() { attackCooldown = 20; }
}
