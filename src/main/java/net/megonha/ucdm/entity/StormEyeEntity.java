package net.megonha.ucdm.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Eye of the Storm: sand closes in on the fight for ten seconds, and only in its eye, which wanders slowly, can one stand. Its
 * wall is seen drawing in for two seconds before it hurts anyone.
 */
public class StormEyeEntity extends PenasydSpellEntity {
    /** How wide the eye is, how wide the storm starts and how far from the eye it is felt. */
    public static final double RADIUS = 6.5, WIDE = 22, FELT = 40;
    /** Ticks it takes to gather, how long it blows, and how long it takes to settle; and how often it hurts. */
    public static final int GATHER = 40, BLOWS = 200, SETTLE = 20, EVERY = 10;
    /** Blocks per tick. */
    static final double SPEED = 0.085; private static final double LEASH = 13;
    private Vec3 origin, way;
    public StormEyeEntity(EntityType<?> type, Level level) { super(type, level); }

    /** How far from its middle its wall is now. */
    public double wall(float partial) { float k = Math.min(1, (tickCount + partial) / GATHER); return RADIUS + (WIDE - RADIUS) * (1 - k * k * (3 - 2 * k)); }
    public boolean blowing() { return tickCount >= GATHER && tickCount < GATHER + BLOWS; }
    public boolean outside(LivingEntity victim, float partial) {
        double far = victim.position().subtract(getPosition(partial)).horizontalDistance();
        return far > wall(partial) && far <= FELT && Math.abs(victim.getY() - getY()) < 14;
    }
    @Override protected void act(ServerLevel server) {
        if (origin == null) { origin = position(); way = Vec3.directionFromRotation(0, random.nextFloat() * 360); }
        if (tickCount % 20 == 1 && tickCount < GATHER + BLOWS) server.playSound(null, getX(), getY() + 2, getZ(), SoundEvents.ELYTRA_FLYING, getSoundSource(), 1.3F, 0.55F);
        if (!blowing()) return;
        Vec3 next = position().add(way.scale(SPEED)), back = origin.subtract(next).multiply(1, 0, 1);
        double floor = getY() + ground(next.x, next.z);
        // it bends its way little by little, turns back at the end of its leash, and does not climb
        if (back.length() > LEASH && way.dot(back) < 0) way = back.normalize().yRot((random.nextFloat() - 0.5F) * 1.6F);
        else way = way.yRot((random.nextFloat() - 0.5F) * 0.12F);
        setPos(next.x, getY() + net.minecraft.util.Mth.clamp(floor - getY(), -0.25, 0.25), next.z);
        if (tickCount % EVERY != 0) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(FELT, 14, FELT), this::prey)) {
            if (!outside(victim, 0)) continue;
            Vec3 motion = victim.getDeltaMovement(); boolean marked = victim.hurtMarked; victim.invulnerableTime = 0;
            caster.wound(victim, "eye_of_the_storm"); victim.setDeltaMovement(motion); victim.hurtMarked = marked;   // it scours, but whoever runs for the eye keeps running
        }
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(WIDE, 12, WIDE); }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 96 * 96; }
}
