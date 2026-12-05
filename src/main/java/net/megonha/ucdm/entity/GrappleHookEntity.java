package net.megonha.ucdm.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The grappling hook thrown by the {@link GrapplingHookItem}: a hook of Stonestake horn on a rope. It flies straight
 * and fast (up to about 40 blocks) and bites into the first block it hits; from then on the rope holds its owner, who
 * can swing on it and climb it. The rope's physics run in the owner's own game (see {@code GrappleClient}), where the
 * player's movement is decided; the server keeps the owner from taking fall damage while hanging and lets go when
 * the owner sneaks, dies, leaves or wanders too far off.
 */
public class GrappleHookEntity extends Projectile {
    public static final double SPEED = 2.6, MAX_ROPE = 64;
    public static final int FLIGHT_TICKS = 16;
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(GrappleHookEntity.class, EntityDataSerializers.BOOLEAN);
    private int flight;
    /** The rope's current length (kept where the physics run: in the owner's game, and on the server for the record). */
    public double ropeLength;

    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type, Level level) { super(type, level); noCulling = true; }
    public GrappleHookEntity(Level level, Player owner) {
        this(MonsterUpdate6.GRAPPLE_HOOK.get(), level);
        setOwner(owner);
        setPos(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
        shootFromRotation(owner, owner.getXRot(), owner.getYRot(), 0, (float) SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(STUCK, false); }
    public boolean isStuck() { return entityData.get(STUCK); }
    /** Bites into the block at {@code at}: from now on the rope holds. */
    public void stick(Vec3 at) {
        setPos(at); setDeltaMovement(Vec3.ZERO);
        entityData.set(STUCK, true);
        if (getOwner() != null) ropeLength = getOwner().position().add(0, getOwner().getBbHeight() * 0.6, 0).distanceTo(at);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1, 1.3F);
    }

    @Override public void tick() {
        super.tick();
        Entity owner = getOwner();
        if (!level().isClientSide) {
            if (!(owner instanceof Player player) || !player.isAlive() || player.level() != level() || player.distanceToSqr(this) > MAX_ROPE * MAX_ROPE
                    || isStuck() && player.isShiftKeyDown()) { release(); return; }
            if (isStuck()) player.resetFallDistance();   // hanging on the rope is no fall
        }
        if (!isStuck()) {
            if (++flight > FLIGHT_TICKS) { if (!level().isClientSide) release(); return; }
            Vec3 velocity = getDeltaMovement();
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (!level().isClientSide) stick(hit.getLocation()); else { setPos(hit.getLocation()); setDeltaMovement(Vec3.ZERO); }
            } else {
                setPos(position().add(velocity));
                setDeltaMovement(velocity.scale(0.99).add(0, -0.03, 0));
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide) net.megonha.ucdm.client.GrappleClient.hang(this);
        }
    }
    /** Lets go: the hook is gone. */
    public void release() {
        if (!isRemoved()) level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.6F, 1.6F);
        discard();
    }
    @Override protected boolean canHitEntity(Entity target) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
}
