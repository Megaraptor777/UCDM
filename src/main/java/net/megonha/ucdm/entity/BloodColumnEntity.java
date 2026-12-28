package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A column of hardened blood in the Black Tide: something to stand on, until it softens, shakes and melts. */
public class BloodColumnEntity extends ScathraxSpellEntity {
    private static final EntityDataAccessor<Float> TALL = SynchedEntityData.defineId(BloodColumnEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MELTS = SynchedEntityData.defineId(BloodColumnEntity.class, EntityDataSerializers.INT);
    /** Half its width, and how far above the tide's own ground its top is: one jump. */
    public static final double HALF = 1.25, ABOVE = 1.15;
    public static final int RISE = 16, WARNING = 24, MELT = 14;
    public BloodColumnEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(TALL, 1F); builder.define(MELTS, 200); }
    void setup(float tall, int melts) { entityData.set(TALL, tall); entityData.set(MELTS, melts); live(melts + MELT); }
    /** The tick it starts to give way. */
    public int melts() { return entityData.get(MELTS); }
    void melt() { if (melts() > tickCount) { entityData.set(MELTS, tickCount); live(tickCount + MELT); } }
    public double height(float age) {
        double up = Math.clamp(age / RISE, 0, 1), down = Math.clamp((age - melts()) / MELT, 0, 1);
        return entityData.get(TALL) * (1 - (1 - up) * (1 - up)) * (1 - down * down);
    }
    /** 0 while it is sound, up to 1 as it is about to melt. */
    public float shaking(float age) { return (float) Math.clamp((age - melts() + WARNING) / WARNING, 0, 1); }
    @Override protected AABB makeBoundingBox() { double tall = entityData == null ? 0 : height(tickCount); return new AABB(getX() - HALF, getY(), getZ() - HALF, getX() + HALF, getY() + Math.max(0.01, tall), getZ() + HALF); }
    @Override public boolean canBeCollidedWith() { return !isRemoved() && height(tickCount) > 0.15; }
    @Override public void tick() {
        double before = getBoundingBox().maxY; super.tick(); if (isRemoved()) return;
        setBoundingBox(makeBoundingBox()); double lift = getBoundingBox().maxY - before; if (lift <= 0) return;
        for (Entity rider : level().getEntities(this, getBoundingBox(), entity -> entity instanceof LivingEntity && !(entity instanceof ScathraxEntity) && entity.isControlledByLocalInstance()))   // it carries up whoever it comes out under
            rider.move(MoverType.SHULKER, new Vec3(0, Math.max(0, getBoundingBox().maxY - rider.getY()), 0));
    }
    @Override protected void act(ServerLevel server) {
        if (tickCount == 1) playSound(UCDM.SCATHRAX_SPIKE.get(), 2, 0.6F);
        if (tickCount == melts() - WARNING || tickCount == melts() - WARNING / 2) playSound(net.minecraft.sounds.SoundEvents.SLIME_BLOCK_BREAK, 2, 0.5F);
        if (tickCount == melts()) playSound(UCDM.SCATHRAX_SPLASH.get(), 2.5F, 0.8F);
        if (shaking(tickCount) > 0 && tickCount % 3 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + height(tickCount), getZ(), 5, HALF * 0.6, 0.05, HALF * 0.6, 0);
    }
}
