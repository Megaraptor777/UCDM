package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Anti-Will Aura: frightened mobs stop fighting Vankyu and run away from him until the fear wears off. */
public final class VankyuAura {
    static final String SOURCE = "UcdmVankyuFear", UNTIL = "UcdmVankyuFearUntil";
    private VankyuAura() { }

    static void frighten(Mob mob, VankyuEntity source, int ticks) {
        var data = mob.getPersistentData();
        data.putUUID(SOURCE, source.getUUID()); data.putLong(UNTIL, source.level().getGameTime() + ticks);
        if (BossTargeting.isAggressor(mob, source)) data.remove("UcdmRevealedAggressor");
        mob.setTarget(null); mob.setLastHurtByMob(null); mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }
    public static boolean afraid(Mob mob) { return mob.getPersistentData().getLong(UNTIL) > mob.level().getGameTime(); }

    public static void rejectTargetChange(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide && afraid(mob)
                && event.getNewAboutToBeSetTarget() instanceof VankyuEntity) event.setCanceled(true);
    }

    public static void afterMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        var data = mob.getPersistentData();
        if (!data.hasUUID(SOURCE)) return;
        var source = level.getEntity(data.getUUID(SOURCE));
        if (!(source instanceof VankyuEntity) || !source.isAlive() || !mob.isAlive() || level.getGameTime() >= data.getLong(UNTIL)) {
            data.remove(SOURCE); data.remove(UNTIL); return;
        }
        if (mob.getTarget() instanceof VankyuEntity) mob.setTarget(null);
        if (mob.getLastHurtByMob() instanceof VankyuEntity) mob.setLastHurtByMob(null);
        if (mob.tickCount % 10 != 0 && !mob.getNavigation().isDone()) return;
        Vec3 away = mob.position().subtract(source.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
        Vec3 destination = mob.position().add(away.scale(16));
        mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.8);
        if (mob.getNavigation().isDone()) mob.getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, 1.8);
    }
}
