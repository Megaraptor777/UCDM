package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Curved Dagger: held in its hand, thrown in a straight line, turning in the air at the end of it (or at a wall) and flying
 * back to the hand. It cuts each of its prey once on the way out and once on the way back.
 */
public class CurvedDaggerEntity extends KakarekoSpellEntity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CurvedDaggerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(CurvedDaggerEntity.class, EntityDataSerializers.INT);
    public static final int HELD = 0, OUT = 1, RETURNING = 2, CAUGHT = 3;
    /** How far it goes, in how many ticks, and how many it is seen in the hand once caught. */
    static final double REACH = 18; static final int FLIGHT = 20; private static final int STOWED = 8;
    private Vec3 from = Vec3.ZERO, way = Vec3.ZERO;
    private int ticks;
    private double speed, drop, far;
    private final Set<LivingEntity> cut = new HashSet<>();
    public CurvedDaggerEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, HELD); builder.define(HOLDER, 0); }
    public int state() { return entityData.get(STATE); }
    /** Whose hand it is in, on the client. */
    public KakarekoEntity holder() { return level().getEntity(entityData.get(HOLDER)) instanceof KakarekoEntity kakareko ? kakareko : null; }
    /** Ticks it takes to get that far on its way out. */
    static double flight(double far) { return FLIGHT * (1 - Math.sqrt(1 - Math.min(0.95, far / REACH))); }
    boolean back() { return state() == CAUGHT; }
    /** Throws it at that place: down to its height by the time it gets there, and level from then on, so that it does not dig into the ground. */
    void fly(Vec3 at) {
        from = getBoundingBox().getCenter(); Vec3 to = at.subtract(from), flat = new Vec3(to.x, 0, to.z);
        way = flat.lengthSqr() < 0.01 ? caster.getLookAngle().multiply(1, 0, 1).normalize() : flat.normalize(); drop = to.y; far = Math.max(1, flat.length());
        ticks = 0; entityData.set(STATE, OUT);
    }

    @Override protected void act(ServerLevel server) {
        if (entityData.get(HOLDER) != caster.getId()) entityData.set(HOLDER, caster.getId());
        ticks++;
        double half = getBbHeight() / 2; Vec3 hand = caster.palm(1);
        if (state() == HELD || state() == CAUGHT) {
            setPos(hand.x, hand.y - half, hand.z);
            if (state() == CAUGHT && ticks >= STOWED || caster.cast() != KakarekoEntity.DAGGER) discard();
            return;
        }
        Vec3 at = getBoundingBox().getCenter(), next;
        if (state() == OUT) {   // slower and slower, until it stands still in the air
            double k = Math.min(1, ticks / (double) FLIGHT), gone = REACH * (1 - (1 - k) * (1 - k)); next = from.add(way.scale(gone)).add(0, drop * Math.min(1, gone / far), 0);
            var wall = server.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean stopped = wall.getType() != HitResult.Type.MISS;
            if (stopped) { next = wall.getLocation().subtract(way.scale(0.4)); server.playSound(null, next.x, next.y, next.z, SoundEvents.TRIDENT_HIT_GROUND, getSoundSource(), 1.8F, 0.7F); }
            if (stopped || k >= 1) { entityData.set(STATE, RETURNING); ticks = 0; speed = 0.1; cut.clear(); }
        } else {
            speed = Math.min(1.5, speed + 0.09); Vec3 to = hand.subtract(at);
            if (to.length() <= speed + 0.4 || ticks > 80) { entityData.set(STATE, CAUGHT); ticks = 0; next = hand; }
            else next = at.add((to.horizontalDistance() > 5 ? to.multiply(1, 0, 1) : to).normalize().scale(speed));   // as low as it went, and up to the hand at the end
        }
        AABB path = new AABB(at, next).inflate(0.8);
        setPos(next.x, next.y - half, next.z);
        if (tickCount % 4 == 0) server.playSound(null, next.x, next.y, next.z, SoundEvents.PLAYER_ATTACK_SWEEP, getSoundSource(), 0.9F, 0.55F);
        final Vec3 there = next;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, path, this::prey)) {
            AABB body = victim.getBoundingBox().inflate(0.45);
            if (cut.contains(victim) || !body.contains(there) && !body.contains(at) && body.clip(at, there).isEmpty()) continue;
            cut.add(victim); victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobProjectile(this, caster), KakarekoEntity.skill("curved_dagger") * caster.power()))
                server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
        }
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2); }
}
