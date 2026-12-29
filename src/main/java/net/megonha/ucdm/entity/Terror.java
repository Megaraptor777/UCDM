package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.megonha.ucdm.network.TerrorPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Terror: monsters that heard a Giga Lurker roar, or its horn, drop what they were doing and run from where it came from, trembling,
 * for some seconds. Not saved: it is over when they are unloaded.
 */
public final class Terror {
    private record Fright(Entity from, int until) { }
    private static final Map<PathfinderMob, Fright> FRIGHTS = new WeakHashMap<>();
    private Terror() { }

    /** Frightens every such monster that near to {@code from}, for that many ticks; how many there were. */
    public static int spread(ServerLevel level, Entity from, double range, int ticks, Predicate<PathfinderMob> who) {
        var heard = level.getEntitiesOfClass(PathfinderMob.class, from.getBoundingBox().inflate(range), mob -> mob != from && mob.isAlive() && !mob.isPassenger() && mob.distanceToSqr(from) <= range * range && who.test(mob));
        for (PathfinderMob mob : heard) {
            FRIGHTS.put(mob, new Fright(from, mob.tickCount + ticks));
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof Run)) mob.goalSelector.addGoal(0, new Run(mob));
            forget(mob);
            PacketDistributor.sendToPlayersTrackingEntity(mob, new TerrorPayload(mob.getId(), ticks));
        }
        return heard.size();
    }
    /** Whether it is running for its life. */
    public static boolean terrified(PathfinderMob mob) { Fright fright = FRIGHTS.get(mob); return fright != null && mob.tickCount < fright.until && !fright.from.isRemoved(); }

    private static void forget(PathfinderMob mob) {
        mob.setTarget(null); mob.setAggressive(false);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET); mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
    }

    static class Run extends Goal {
        private final PathfinderMob mob;
        Run(PathfinderMob mob) { this.mob = mob; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET)); }
        @Override public boolean canUse() { return terrified(mob); }
        @Override public boolean isInterruptable() { return false; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { mob.stopUsingItem(); mob.getNavigation().stop(); }
        @Override public void tick() {
            forget(mob);
            Fright fright = FRIGHTS.get(mob);
            if (fright == null || !mob.getNavigation().isDone() && mob.tickCount % 20 != 0) return;
            for (int tries = 0; tries < 4; tries++) {
                Vec3 to = DefaultRandomPos.getPosAway(mob, 16, 7, fright.from.position());
                if (to != null && to.distanceToSqr(fright.from.position()) > mob.distanceToSqr(fright.from) && mob.getNavigation().moveTo(to.x, to.y, to.z, 1.45)) return;
            }
        }
        @Override public void stop() { mob.getNavigation().stop(); FRIGHTS.remove(mob); }
    }
}
