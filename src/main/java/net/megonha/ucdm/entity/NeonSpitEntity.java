package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The neon a Sauronyx spits: it hurts and poisons who it hits, and leaves a {@link NeonPuddleEntity} on the ground under where it bursts. */
public class NeonSpitEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> RUSTED = SynchedEntityData.defineId(NeonSpitEntity.class, EntityDataSerializers.BOOLEAN);
    /** Blocks a tick. */
    public static final double SPEED = 0.95, GRAVITY = 0.05;
    private float damage = 12.5F;

    public NeonSpitEntity(EntityType<? extends NeonSpitEntity> type, Level level) { super(type, level); }
    NeonSpitEntity(Level level, SauronyxEntity owner, float damage) { super(MonsterUpdate8.NEON_SPIT.get(), owner, level); this.damage = damage; entityData.set(RUSTED, owner.rusted()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(RUSTED, false); }
    public boolean rusted() { return entityData.get(RUSTED); }
    @Override protected double getDefaultGravity() { return GRAVITY; }

    /** Sends it off so that it comes down right there. */
    void aim(Vec3 at) {
        Vec3 to = at.subtract(position()); int ticks = Math.max(4, (int) Math.round(to.horizontalDistance() / SPEED)); double a = 0, b = 0, va = 1, vb = 0;
        for (int t = 0; t < ticks; t++) { a += va; b += vb; va *= 0.99; vb = vb * 0.99 - GRAVITY; }
        setDeltaMovement(to.x / a, (to.y - b) / a, to.z / a); hasImpulse = true;
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) { if (tickCount > 100) discard(); return; }
        for (int i = 0; i < 3; i++) level().addParticle(SauronyxEntity.drops(rusted(), 1.3F), getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0, 0);
    }
    @Override protected boolean canHitEntity(Entity entity) { return !(entity instanceof SauronyxEntity) && !(entity instanceof BodyPart part && part.getParent() instanceof SauronyxEntity) && super.canHitEntity(entity); }
    @Override protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        Entity victim = hit.getEntity() instanceof BodyPart part ? part.getParent() : hit.getEntity();
        if (victim instanceof LivingEntity living && living.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity owner ? owner : null), damage))
            living.addEffect(new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, SauronyxEntity.VENOM_TICKS, 0), getOwner());
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = result.getLocation();
        server.sendParticles(SauronyxEntity.drops(rusted(), 2), at.x, at.y + 0.2, at.z, 40, 0.7, 0.35, 0.7, 0);
        playSound(UCDM.SAURONYX_SPLASH.get(), 1.3F, 0.9F + random.nextFloat() * 0.2F);
        HitResult ground = server.clip(new ClipContext(at.add(0, 0.3, 0), at.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (ground.getType() == HitResult.Type.BLOCK && server.getFluidState(net.minecraft.core.BlockPos.containing(ground.getLocation().add(0, 0.1, 0))).isEmpty())
            server.addFreshEntity(new NeonPuddleEntity(server, ground.getLocation(), getOwner() instanceof LivingEntity owner ? owner : null, rusted()));
        discard();
    }
}
