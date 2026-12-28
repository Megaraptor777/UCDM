package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/** What a Sauronyx spat, on the ground: for some seconds, thermojurassic venom to whoever steps in it, except its kind. It is not saved. */
public class NeonPuddleEntity extends Entity {
    private static final EntityDataAccessor<Boolean> RUSTED = SynchedEntityData.defineId(NeonPuddleEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int LIFE = 120, VENOM = 50;
    public static final double RADIUS = 1.8;
    @Nullable private LivingEntity owner;

    public NeonPuddleEntity(EntityType<? extends NeonPuddleEntity> type, Level level) { super(type, level); noPhysics = true; }
    NeonPuddleEntity(Level level, Vec3 at, @Nullable LivingEntity owner, boolean rusted) { this(MonsterUpdate8.NEON_PUDDLE.get(), level); setPos(at); this.owner = owner; entityData.set(RUSTED, rusted); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(RUSTED, false); }
    public boolean rusted() { return entityData.get(RUSTED); }
    /** How far it has spread, 0 to 1: it splashes out at once, and dries up at the end. */
    public float spread(float partial) { float t = tickCount + partial; return Math.min(1, Math.min((t + 1) / 5, Math.max(0, LIFE - t) / 16)); }

    @Override public void tick() {
        super.tick();
        double r = RADIUS * spread(0);
        if (level().isClientSide) {
            if (random.nextInt(3) == 0) { double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * r; level().addParticle(SauronyxEntity.drops(rusted(), 0.9F), getX() + Math.cos(a) * d, getY() + 0.08, getZ() + Math.sin(a) * d, 0, 0.12, 0); }
            return;
        }
        if (tickCount >= LIFE) { discard(); return; }
        if (tickCount % 5 != 0) return;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.1, 0.5, 0.1), e -> e.isAlive() && !(e instanceof SauronyxEntity) && e.getY() < getY() + 0.6)) {
            double near = r + victim.getBbWidth() / 2; MobEffectInstance venom = new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, VENOM, 0);
            if (victim.position().subtract(position()).horizontalDistanceSqr() < near * near && victim.canBeAffected(venom) && (!victim.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM) || tickCount % 20 == 0)) victim.addEffect(venom, owner);
        }
    }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
