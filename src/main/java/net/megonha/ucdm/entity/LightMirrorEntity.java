package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the three mirrors of solid light of Monochromatic's Living Prism: it turns his ray to the next one until it is broken or he stops. */
public class LightMirrorEntity extends Entity {
    /** Which of the three it is, for its colour. */
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(LightMirrorEntity.class, EntityDataSerializers.INT);
    private MonochromaticEntity owner;
    private float health = Config.MONOCHROMATIC.skill("mirror_health");

    public LightMirrorEntity(EntityType<? extends LightMirrorEntity> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }
    void setOwner(MonochromaticEntity owner, int index) { this.owner = owner; entityData.set(INDEX, index); }
    public int index() { return entityData.get(INDEX); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(INDEX, 0); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (owner == null || !owner.isAlive() || !owner.isConjuringPrism()) shatter(false);
    }
    /** Turns its face halfway between where the light comes from and where it goes. */
    void face(Vec3 from, Vec3 to) {
        Vec3 heart = heart(), normal = from.subtract(heart).normalize().add(to.subtract(heart).normalize());
        if (normal.lengthSqr() < 1e-3) return;
        setYRot((float) Math.toDegrees(Math.atan2(normal.z, normal.x)) - 90);
        setXRot((float) -Math.toDegrees(Math.atan2(normal.y, normal.horizontalDistance())));
    }
    public Vec3 heart() { return position().add(0, getBbHeight() / 2, 0); }
    void shatter(boolean broken) {
        if (isRemoved() || !(level() instanceof ServerLevel server)) return;
        Vec3 at = heart();
        server.sendParticles(MonochromaticEntity.dust(index() / 3F, 2), at.x, at.y, at.z, 40, 0.8, 1.2, 0.8, 0.1);
        server.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, broken ? 40 : 12, 0.7, 1.1, 0.7, 0.12);
        server.playSound(null, at.x, at.y, at.z, broken ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2, broken ? 0.7F : 1.4F);
        discard();
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || source.getEntity() instanceof MonochromaticEntity || amount <= 0) return false;
        health -= amount;
        level().playSound(null, getX(), getY() + 2, getZ(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.HOSTILE, 1.5F, 0.8F + random.nextFloat() * 0.4F);
        if (health <= 0) shatter(true);
        return true;
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
