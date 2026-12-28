package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Negative Pulse: a ring that runs along the ground from his feet, ten blocks every way. It hurts and throws back whoever
 * has their feet on the ground as it passes; a jump clears it.
 */
public class NegativePulseEntity extends RocketSpellEntity {
    public static final double RANGE = 10, SPEED = 0.5;
    /** Ticks it needs to run its whole range, and those it lingers, fading. */
    public static final int RUN = (int) (RANGE / SPEED), FADE = 5;
    private final Set<UUID> struck = new HashSet<>();
    public NegativePulseEntity(EntityType<?> type, Level level) { super(type, level); }
    public static double front(float ticks) { return Math.clamp(ticks * SPEED, 0, RANGE); }

    @Override protected void act(ServerLevel server) {
        if (tickCount > RUN) return;
        double from = front(tickCount - 1), to = front(tickCount);
        for (int i = 0; i < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            server.sendParticles(ParticleTypes.SQUID_INK, getX() + Math.cos(a) * to, getY() + 0.15, getZ() + Math.sin(a) * to, 1, 0.1, 0.02, 0.1, 0.01);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(to + 1, 3, to + 1), this::prey)) {
            Vec3 off = victim.position().subtract(position()).multiply(1, 0, 1);
            double far = off.length();
            if (far - 0.4 > to || far + 0.4 < from || struck.contains(victim.getUUID()) || !grounded(victim)) continue;
            Vec3 knee = new Vec3(0, 0.4, 0);
            if (level().clip(new ClipContext(position().add(knee), victim.position().add(knee), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
            struck.add(victim.getUUID());
            if (!victim.hurt(damageSources().mobAttack(caster), caster.skill("negative_pulse"))) continue;
            Vec3 out = far < 0.1 ? Vec3.directionFromRotation(0, caster.getYRot()) : off.normalize();
            victim.push(out.x * 0.9, 0.3, out.z * 0.9); victim.hurtMarked = true;
        }
    }
    /** Whether its feet are on the ground, or within a hand of it. */
    private static boolean grounded(LivingEntity victim) {
        return victim.onGround() || !victim.level().noCollision(victim, victim.getBoundingBox().move(0, -0.3, 0));
    }
    /** Client: the height of the ground there, near its own, for the ring to run over it. */
    public double ground(double x, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -3; dy--) {
            pos.set(x, getY() + dy, z);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty()) { double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) - getY(); return dy == 2 ? 0 : top; }
        }
        return 0;
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(RANGE + 1, 3, RANGE + 1); }
}
