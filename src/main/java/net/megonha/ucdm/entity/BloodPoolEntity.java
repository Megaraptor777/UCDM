package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * A pool of black blood spread over a floor, wall or ceiling (its {@code normal} points away from the surface). Scathrax
 * opens them as portals and as the mouths its spikes and tentacles burst from; every victim it kills leaves one behind,
 * marked absorbable, which Scathrax drains to heal.
 */
public class BloodPoolEntity extends Entity {
    private static final EntityDataAccessor<Integer> NORMAL = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ABSORBABLE = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.BOOLEAN);
    static final DustParticleOptions BLACK_BLOOD = new DustParticleOptions(new Vector3f(0.12F, 0.0F, 0.02F), 1.6F);
    private UUID owner;

    public BloodPoolEntity(EntityType<? extends BloodPoolEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(NORMAL, Direction.UP.ordinal()); builder.define(RADIUS, 1.5F); builder.define(LIFE, 60); builder.define(ABSORBABLE, false);
    }
    public BloodPoolEntity setup(Direction normal, float radius, int life, boolean absorbable, Entity owner) {
        entityData.set(NORMAL, normal.ordinal()); entityData.set(RADIUS, radius); entityData.set(LIFE, life); entityData.set(ABSORBABLE, absorbable);
        if (owner != null) this.owner = owner.getUUID();
        return this;
    }
    public Direction normal() { return Direction.values()[entityData.get(NORMAL)]; }
    public float radius() { return entityData.get(RADIUS); }
    public int life() { return entityData.get(LIFE); }
    public boolean absorbable() { return entityData.get(ABSORBABLE); }
    public UUID owner() { return owner; }
    /** Drained by Scathrax: the pool shrinks and finally dries up. */
    public void shrink(float factor) {
        float next = radius() * factor;
        if (next < 0.35F) discard(); else entityData.set(RADIUS, next);
    }

    @Override public void tick() {
        super.tick();
        if (tickCount >= life()) { discard(); return; }
        if (level() instanceof ServerLevel server && tickCount % 6 == 0) {
            float r = radius();
            server.sendParticles(BLACK_BLOOD, getX(), getY() + 0.1, getZ(), 2, r * 0.5, 0.05, r * 0.5, 0);
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
}
