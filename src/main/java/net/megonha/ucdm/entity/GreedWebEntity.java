package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Web of Greed: its threads creep over the ground for a second and a half and then draw tight, cutting whoever stands on
 * them, and again whoever comes back to it. It sticks: whoever walks on it is slow, and a jump is free of it. It never touches items.
 */
public class GreedWebEntity extends PenasydSpellEntity {
    private static final ResourceLocation STUCK = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "greed_web");
    public static final double RADIUS = GreedWebGeometry.MAX_RADIUS;
    /** Ticks of warning, how long it stays after that, and those it takes to come undone. */
    public static final int WARNING = 30, LASTS = 160, FADE = 12;
    private final Set<LivingEntity> stuck = new HashSet<>();
    /** The ground under it, measured once: it does not move. */
    private double[] floor;
    public GreedWebEntity(EntityType<? extends GreedWebEntity> type, Level level) { super(type, level); }

    public static boolean holds(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(STUCK); }
    /** Whether they stand on it, at most a step above its threads. */
    private boolean on(LivingEntity victim, double above) {
        double up = victim.getY() - getY() - ground(victim.getX(), victim.getZ());
        return up > -1 && up <= above && victim.position().subtract(position()).horizontalDistance() <= RADIUS + victim.getBbWidth() / 2;
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount < WARNING) {
            if (tickCount % 6 == 1) server.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_STEP, getSoundSource(), 1.6F, 0.6F + tickCount * 0.02F);
            return;
        }
        var around = server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS, 3, RADIUS), this::prey);
        if (tickCount == WARNING) {
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, getSoundSource(), 3, 0.5F);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, getSoundSource(), 2, 1.4F);
            for (int i = 0; i < 28; i++) { double a = i * 2.4, r = RADIUS * Math.sqrt((i + 0.5) / 28), x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r; server.sendParticles(LightAreaEffects.GOLD, x, getY() + ground(x, z) + 0.3, z, 1, 0.2, 0.1, 0.2, 0); }
            for (LivingEntity victim : around) if (on(victim, 0.6)) caster.wound(victim, "greed_web");
        }
        Set<LivingEntity> now = new HashSet<>();
        if (tickCount < life() - FADE) for (LivingEntity victim : around) if (victim.onGround() && on(victim, 0.6)) now.add(victim);
        stuck.removeIf(victim -> { if (now.contains(victim)) return false; free(victim); return true; });
        for (LivingEntity victim : now) {
            var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED);
            if (!stuck.add(victim)) continue;
            if (tickCount > WARNING) caster.wound(victim, "greed_web");   // it cuts again whoever steps on it again
            if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(STUCK, -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
    /** How high the ground is at that place of the web, for whoever draws it. */
    public double floor(double x, double z) {
        int n = 37, half = n / 2;
        if (floor == null) { floor = new double[n * n]; for (int i = 0; i < n * n; i++) floor[i] = ground(getX() + (i % n - half) * 0.5, getZ() + (i / n - half) * 0.5); }
        return floor[Math.clamp(Math.round(x * 2) + half, 0, n - 1) + n * Math.clamp(Math.round(z * 2) + half, 0, n - 1)];
    }
    private static void free(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.removeModifier(STUCK); }
    @Override public void remove(RemovalReason reason) { stuck.forEach(GreedWebEntity::free); stuck.clear(); super.remove(reason); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1, 3, 1); }
}
