package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A Megahorn's fist, fired on a jet of flame: it steers a little toward its prey and bursts on contact. */
public class MegahornMissileEntity extends Projectile {
    static final double SPEED = 0.9;
    public static final float HIT_DAMAGE = 18, BLAST_POWER = 1.6F;
    private static final EntityDataAccessor<Boolean> RIGHT = SynchedEntityData.defineId(MegahornMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private LivingEntity homing;
    private int life;

    public MegahornMissileEntity(EntityType<? extends MegahornMissileEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(RIGHT, true); }
    /** Which of its fists this is. */
    public boolean isRight() { return entityData.get(RIGHT); }
    void setRight(boolean right) { entityData.set(RIGHT, right); }
    void launch(Vec3 direction, LivingEntity target) {
        setDeltaMovement(direction.normalize().scale(SPEED)); homing = target;
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        setYRot(yaw); yRotO = yaw;
    }

    @Override public void tick() {
        super.tick();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !level().isClientSide) { onHit(hit); return; }
        Vec3 velocity = getDeltaMovement();
        if (homing != null && homing.isAlive() && life > 3) {   // it veers gently, so it can still be outrun
            Vec3 toward = homing.position().add(0, homing.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(SPEED);
            velocity = velocity.scale(0.9).add(toward.scale(0.1)).normalize().scale(SPEED);
            setDeltaMovement(velocity);
        }
        setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
        ProjectileUtil.rotateTowardsMovement(this, 0.5F);
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.FLAME, getX() - velocity.x * 0.5, getY() - velocity.y * 0.5, getZ() - velocity.z * 0.5, 0, 0, 0);
            level().addParticle(ParticleTypes.SMOKE, getX() - velocity.x, getY() - velocity.y, getZ() - velocity.z, 0, 0.01, 0);
        } else if (++life > 100) explode();
    }
    @Override protected boolean canHitEntity(Entity entity) {
        if (entity instanceof net.neoforged.neoforge.entity.PartEntity<?> part) entity = part.getParent();   // a part of its owner is its owner
        if (!super.canHitEntity(entity) || entity instanceof MegahornMissileEntity) return false;
        return !(getOwner() instanceof LivingEntity owner && entity instanceof LivingEntity living && (living == owner || DryoskelRules.allied(owner, living)));
    }
    @Override protected void onHitEntity(EntityHitResult result) {
        Entity owner = getOwner();
        result.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity living ? living : null), HIT_DAMAGE);
        explode();
    }
    @Override protected void onHitBlock(BlockHitResult result) { super.onHitBlock(result); explode(); }
    /** The burst: a small explosion that breaks no blocks (its owner and its owner's side are spared by the usual rules). */
    void explode() {
        if (isRemoved() || !(level() instanceof ServerLevel server)) return;
        server.explode(this, getX(), getY(), getZ(), BLAST_POWER, Level.ExplosionInteraction.NONE);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 14, 0.3, 0.3, 0.3, 0.08);
        discard();
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putBoolean("Right", isRight()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); life = tag.getInt("Life"); setRight(!tag.contains("Right") || tag.getBoolean("Right")); }
}
