package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A pool of black blood spread over a floor, wall or ceiling (its {@code normal} points away from the surface). Scathrax
 * opens them as portals and as the mouths its spikes and tentacles burst from; every victim it kills leaves one behind,
 * marked absorbable, which Scathrax drains to heal or raises as a husk ({@link BloodHuskEntity}).
 */
public class BloodPoolEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Integer> NORMAL = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ABSORBABLE = SynchedEntityData.defineId(BloodPoolEntity.class, EntityDataSerializers.BOOLEAN);
    static final DustParticleOptions BLACK_BLOOD = new DustParticleOptions(new Vector3f(0.12F, 0.0F, 0.02F), 1.6F);
    /** On whoever is struck: fine, or it would cover the eyes of a player at every blow. */
    static final DustParticleOptions FINE_BLOOD = new DustParticleOptions(new Vector3f(0.3F, 0.0F, 0.04F), 0.6F);
    private UUID owner;
    /** Who died here (its type, body and strength), for the husk that may rise from it; and until which tick it is kept for that. */
    private CompoundTag victim;
    private int reservedUntil, bubbleUntil;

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
    void remember(LivingEntity victim, int reserved) { this.victim = BloodHuskEntity.describe(victim); reservedUntil = tickCount + reserved; }
    @Nullable CompoundTag victim() { return victim; }
    /** Scathrax is keeping it to raise its victim: he does not drink from it meanwhile. */
    boolean reserved() { return tickCount < reservedUntil; }
    /** Something is about to come out: it boils for that many ticks. */
    void bubble(int ticks) { bubbleUntil = tickCount + ticks; }
    /** Drained by whoever drinks a share of it: the pool shrinks and finally dries up. */
    public void shrink(float factor) {
        float next = radius() * factor;
        if (next < 0.35F) discard(); else entityData.set(RADIUS, next);
    }
    /** How much there is for Scathrax to drink in it. */
    private float blood;
    void fill(float blood) { this.blood = blood; }
    /** Drained by Scathrax: the pool shrinks and finally dries up. Returns how much of it he got. */
    float drink(float most) {
        float got = Math.min(blood, most); blood -= got;
        if (blood <= 0.01F) discard(); else entityData.set(RADIUS, radius() * (float) Math.sqrt(blood / (blood + got)));
        return got;
    }

    @Override public void tick() {
        super.tick();
        if (tickCount >= life()) { discard(); return; }
        if (level() instanceof ServerLevel server && tickCount % 6 == 0) {
            float r = radius();
            server.sendParticles(BLACK_BLOOD, getX(), getY() + 0.1, getZ(), 2, r * 0.5, 0.05, r * 0.5, 0);
        }
        if (level() instanceof ServerLevel server && tickCount <= bubbleUntil) {
            Vec3 out = Vec3.atLowerCornerOf(normal().getNormal()); double r = radius() * 0.45;
            for (int i = 0; i < 4; i++) {
                double x = random.nextGaussian() * r, y = random.nextGaussian() * r, z = random.nextGaussian() * r;
                Vec3 at = position().add(out.x == 0 ? x : out.x * 0.1, out.y == 0 ? y : out.y * 0.1, out.z == 0 ? z : out.z * 0.1);
                server.sendParticles(i == 0 ? ParticleTypes.BUBBLE_POP : BLACK_BLOOD, at.x, at.y, at.z, 0, out.x, out.y, out.z, i == 0 ? 0.05 : 0.18 + random.nextDouble() * 0.2);
            }
            if (tickCount % 4 == 0) playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1.5F, 0.5F + random.nextFloat() * 0.3F);
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
}
