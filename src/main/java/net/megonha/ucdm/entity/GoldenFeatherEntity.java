package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One of the golden feathers of Aerocolossus's Rain of Feathers. It flies straight to where it was sent and stays stuck there;
 * when its guardian calls, it trembles, tears itself out and flies back to its tail, cutting whoever stands in between.
 */
public class GoldenFeatherEntity extends Entity {
    public static final int FLYING = 0, STUCK = 1, STIRRING = 2, RETURNING = 3;
    static final double SPEED = 2.2, RETURN_SPEED = 1.7; static final int LIFE = 200;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(GoldenFeatherEntity.class, EntityDataSerializers.INT);
    private AerocolossusEntity owner;
    private float damage;
    private final Set<UUID> struck = new HashSet<>();

    public GoldenFeatherEntity(EntityType<? extends GoldenFeatherEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(STATE, FLYING); }
    public int state() { return entityData.get(STATE); }

    void shoot(AerocolossusEntity owner, Vec3 from, Vec3 goal, float damage) {
        this.owner = owner; this.damage = damage;
        moveTo(from.x, from.y, from.z); fly(goal.subtract(from), SPEED);
    }
    private void fly(Vec3 way, double speed) {
        way = way.lengthSqr() < 1.0E-4 ? new Vec3(0, -1, 0) : way.normalize();
        setDeltaMovement(way.scale(speed));
        setYRot((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90); setXRot((float) -Math.toDegrees(Math.asin(way.y)));
    }
    void stir() { if (state() == STUCK) entityData.set(STATE, STIRRING); }
    void recall() { if (isRemoved()) return; struck.clear(); entityData.set(STATE, RETURNING); playSound(SoundEvents.TRIDENT_THROW.value(), 1.2F, 1.5F); }

    @Override public void tick() {
        super.tick();
        int state = state();
        if (!(level() instanceof ServerLevel server)) {
            if (state == FLYING || state == RETURNING) level().addParticle(AerocolossusEntity.GOLD, getX(), getY(), getZ(), 0, 0, 0);
            else if (random.nextInt(12) == 0) level().addParticle(ParticleTypes.WAX_ON, getRandomX(0.8), getY() + 0.3, getRandomZ(0.8), 0, 0.5, 0);
            return;
        }
        if (owner == null || !owner.isAlive() || tickCount > LIFE) { discard(); return; }
        if (state == STUCK || state == STIRRING) { setDeltaMovement(Vec3.ZERO); return; }
        Vec3 from = position();
        if (state == RETURNING) {
            Vec3 tail = owner.on("cauda"), way = tail.subtract(from);
            if (way.length() < RETURN_SPEED + 1) { discard(); return; }
            fly(way, RETURN_SPEED);
        }
        Vec3 to = from.add(getDeltaMovement());
        if (state == FLYING) {
            var ground = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (ground.getType() == HitResult.Type.BLOCK) {
                to = ground.getLocation(); entityData.set(STATE, STUCK);
                server.playSound(null, to.x, to.y, to.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1, 1.4F);
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), e -> BossTargeting.validVictim(owner, e))) {
            if (struck.contains(victim.getUUID()) || victim.getBoundingBox().inflate(0.35).clip(from, to).isEmpty() && !victim.getBoundingBox().inflate(0.35).contains(from)) continue;
            struck.add(victim.getUUID()); victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().thrown(this, owner), damage)) server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        }
        setPos(to); hasImpulse = true;
    }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
