package net.megonha.ucdm.entity;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Endless Fall: a black hole widens under its prey for a second. Who is still over it falls in, comes out of the sky and is hurt
 * when they reach the ground; the fall itself does nothing, however high it was.
 */
public class NightmareHoleEntity extends KakarekoSpellEntity {
    public static final double RADIUS = 2;
    /** Ticks of warning, and those it stays open after that. */
    public static final int WARNING = 20, OPEN = 10;
    /** From how high they come out, if there is room. */
    static final double HEIGHT = 22;
    /** Whoever fell in, and for how long they have been falling. */
    private final Map<LivingEntity, Integer> falling = new HashMap<>();
    public NightmareHoleEntity(EntityType<?> type, Level level) { super(type, level); }

    @Override protected void act(ServerLevel server) {
        if (tickCount < WARNING) {
            if (tickCount % 2 == 0) server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.1, getZ(), 3, RADIUS * 0.4, 0.02, RADIUS * 0.4, 0.03);
            return;
        }
        if (tickCount < WARNING + OPEN) {
            if (tickCount == WARNING) server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), getSoundSource(), 1.6F, 0.4F);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS, 1.2, RADIUS), this::prey))
                if (!falling.containsKey(victim) && victim.position().subtract(position()).horizontalDistance() <= RADIUS) swallow(server, victim);
        }
        falling.entrySet().removeIf(entry -> landed(server, entry));
        if (falling.isEmpty() && tickCount >= WARNING + OPEN + 8) discard();
    }
    private void swallow(ServerLevel server, LivingEntity victim) {
        server.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY() + 0.5, victim.getZ(), 30, 0.4, 0.5, 0.4, 0.05);
        Vec3 head = victim.position().add(0, victim.getBbHeight(), 0);
        double up = server.clip(new ClipContext(head, head.add(0, HEIGHT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, victim)).getLocation().y - head.y - 0.4;
        victim.stopRiding();
        if (up > 0) victim.teleportTo(victim.getX(), victim.getY() + up, victim.getZ());
        victim.setDeltaMovement(0, -0.9, 0); victim.hurtMarked = true; victim.fallDistance = 0;
        falling.put(victim, 0);
        server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 1.6F, 0.5F);
        server.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY() + 1.5, victim.getZ(), 40, 0.8, 0.2, 0.8, 0.05);
    }
    private boolean landed(ServerLevel server, Map.Entry<LivingEntity, Integer> fall) {
        LivingEntity victim = fall.getKey(); int ticks = fall.getValue() + 1; fall.setValue(ticks);
        victim.fallDistance = 0;
        if (!victim.isAlive() || victim.isRemoved() || victim.level() != server) return true;
        if (ticks < 5 || !victim.onGround() && !victim.isInWater()) return false;
        wound(victim, "endless_fall");
        server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_BIG_FALL, getSoundSource(), 1.6F, 0.6F);
        server.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY() + 0.1, victim.getZ(), 24, 0.6, 0.05, 0.6, 0.08);
        return true;
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2, 1.5, 2); }
}
