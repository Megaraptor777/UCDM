package net.megonha.ucdm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * A stone spike of Territorial Spikes. Purely visual (Mothok applies the damage as each spike erupts): it bursts out
 * of the ground, stands for a moment and sinks back before vanishing.
 */
public class MothokSpikeEntity extends Entity {
    public static final int RISE = 4, HOLD = 24, LIFETIME = 34;
    public MothokSpikeEntity(EntityType<? extends MothokSpikeEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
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
