package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class MonochromaticSupremacy {
    private MonochromaticSupremacy() { }
    /** Demons, Elders, Anomalies, Guardians and Sentinels do not bow to him: only common creatures and unranked bosses do. */
    public static boolean exempt(Entity entity) { return BossCategory.of(entity) != null; }
    public static void rejectTargetChange(LivingChangeTargetEvent event) {
        if (!net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy")) return;
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || event.getNewAboutToBeSetTarget() == null || exempt(mob)) return;
        if (event.getNewAboutToBeSetTarget() instanceof MonochromaticEntity
                || mob.getPersistentData().getLong("UcdmMonoFearUntil") > mob.level().getGameTime()) event.setCanceled(true);
    }
    public static void beforeMobTick(EntityTickEvent.Pre event) {
        if (!net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy")) {
            event.getEntity().getPersistentData().remove("UcdmMonoFear");
            event.getEntity().getPersistentData().remove("UcdmMonoFearUntil"); return;
        }
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide && !exempt(mob)) {
            preventTarget(mob);
            if (mob.getPersistentData().getLong("UcdmMonoFearUntil") > mob.level().getGameTime()) {
                mob.setTarget(null); mob.setLastHurtByMob(null); mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }
    public static void afterMobTick(EntityTickEvent.Post event) {
        if (!net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy")) return;
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || exempt(mob)) return;
        preventTarget(mob);
        var data = mob.getPersistentData();
        if (!data.hasUUID("UcdmMonoFear")) return;
        var source = level.getEntity(data.getUUID("UcdmMonoFear"));
        if (!(source instanceof MonochromaticEntity) || !source.isAlive() || !mob.isAlive()
                || level.getGameTime() >= data.getLong("UcdmMonoFearUntil")) {
            data.remove("UcdmMonoFear"); data.remove("UcdmMonoFearUntil"); return;
        }
        mob.setTarget(null); mob.setLastHurtByMob(null);
        mob.getPersistentData().remove("UcdmGaiaSongTarget"); mob.getPersistentData().remove("UcdmGaiaSongUntil");
        Vec3 direction = mob.position().subtract(source.position()).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() < 0.01) direction = new Vec3(1, 0, 0);
        Vec3 destination = mob.position().add(direction.scale(16));
        mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.8);
        if (mob.getNavigation().isDone()) mob.getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, 1.8);
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        mob.setYRot(yaw); mob.setYHeadRot(yaw); mob.setYBodyRot(yaw);
    }
    private static void preventTarget(Mob mob) {
        if (mob.getTarget() instanceof MonochromaticEntity) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (mob.getLastHurtByMob() instanceof MonochromaticEntity) mob.setLastHurtByMob(null);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT))
            mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).filter(target -> target instanceof MonochromaticEntity)
                    .ifPresent(target -> mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET));
    }
    public static void forbidMobDamage(LivingIncomingDamageEvent event) {
        if (!net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy")) return;
        if (event.getEntity() instanceof MonochromaticEntity && event.getSource().getEntity() instanceof Mob attacker && !exempt(attacker)) event.setCanceled(true);
    }
    public static void flee(LivingEntity victim, MonochromaticEntity source) {
        if (!net.megonha.ucdm.Config.MONOCHROMATIC.passive("supremacy")) return;
        if (!(victim instanceof Mob mob) || exempt(mob)) return;
        mob.getPersistentData().putUUID("UcdmMonoFear", source.getUUID());
        mob.getPersistentData().putLong("UcdmMonoFearUntil", source.level().getGameTime() + 200);
        if (BossTargeting.isAggressor(mob, source)) mob.getPersistentData().remove("UcdmRevealedAggressor");
        mob.setTarget(null); mob.setLastHurtByMob(null);
    }
}
