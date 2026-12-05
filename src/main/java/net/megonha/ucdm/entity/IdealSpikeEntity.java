package net.megonha.ucdm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * A giant black-and-cyan spike of Ideal Spikes. Purely visual (Lord Golem applies the damage as it erupts): it bursts
 * out of the ground, stands with its cyan seams glowing and sinks back before vanishing.
 */
public class IdealSpikeEntity extends Entity {
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(IdealSpikeEntity.class, EntityDataSerializers.FLOAT);
    public static final int RISE = 4, HOLD = 34, LIFETIME = 44;
    public IdealSpikeEntity(EntityType<? extends IdealSpikeEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(SIZE, 1F); }
    void setup(float size, float yaw) { entityData.set(SIZE, size); setYRot(yaw); }
    public float size() { return entityData.get(SIZE); }
    @Override public void tick() { super.tick(); if (!level().isClientSide && tickCount >= LIFETIME) discard(); }
    /** How far out of the ground the spike is, from 0 (buried) to 1 (fully erupted). */
    public float extension(float partial) {
        float age = tickCount + partial;
        if (age < RISE) return age / RISE;
        if (age < HOLD) return 1;
        return Math.max(0, 1 - (age - HOLD) / (LIFETIME - HOLD));
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
