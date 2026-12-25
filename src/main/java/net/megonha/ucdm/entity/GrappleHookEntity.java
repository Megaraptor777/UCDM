package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The grappling hook thrown by the {@link GrapplingHookItem}: a hook of Stonestake horn on a rope. It flies straight
 * and fast (up to about 40 blocks) and bites into the first block it hits; from then on the rope holds its owner, who
 * can swing on it and climb it. The rope's physics run in the owner's own game (see {@code GrappleClient}), where the
 * player's movement is decided; the server keeps the owner from taking fall damage while hanging and lets go when
 * the owner sneaks, dies, leaves or wanders too far off.
 * <p>The reinforced one, on a chain bound with Killer Kazuo tendons, reaches about 64 blocks and is also a harpoon: it bites
 * into creatures (not players, nor its owner's pets and mount), hurting them, and drags the light ones to its owner. Heavy
 * ones and bosses only take the blow.
 */
public class GrappleHookEntity extends Projectile {
    public static final double SPEED = 2.6, MAX_ROPE = 64;
    public static final int FLIGHT_TICKS = 16;
    public static final double REINFORCED_SPEED = 3.7, REINFORCED_ROPE = 96, PULL_SPEED = 1.0, PULL_TO = 2.5;
    public static final int REINFORCED_FLIGHT_TICKS = 19, PULL_TICKS = 60;
    public static final float HARPOON_DAMAGE = 8;
    /** Width times width times height of the biggest creature it can drag: a spider goes, a horse stays. */
    public static final double LIGHT = 2;
    private static final EntityDataAccessor<Boolean> REINFORCED = SynchedEntityData.defineId(GrappleHookEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> CAUGHT = SynchedEntityData.defineId(GrappleHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(GrappleHookEntity.class, EntityDataSerializers.BOOLEAN);
    private int flight, pulled;
    /** The rope's current length (kept where the physics run: in the owner's game, and on the server for the record). */
    public double ropeLength;

    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type, Level level) { super(type, level); noCulling = true; }
    public GrappleHookEntity(Level level, Player owner, boolean reinforced) {
        this(MonsterUpdate6.GRAPPLE_HOOK.get(), level);
        setOwner(owner); entityData.set(REINFORCED, reinforced);
        setPos(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
        shootFromRotation(owner, owner.getXRot(), owner.getYRot(), 0, (float) (reinforced ? REINFORCED_SPEED : SPEED), 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(STUCK, false).define(REINFORCED, false).define(CAUGHT, 0); }
    public boolean isReinforced() { return entityData.get(REINFORCED); }
    /** The creature on the hook, if any. */
    public Entity caught() { int id = entityData.get(CAUGHT); return id == 0 ? null : level().getEntity(id); }
    private double reach() { return isReinforced() ? REINFORCED_ROPE : MAX_ROPE; }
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
            if (!(owner instanceof Player player) || !player.isAlive() || player.level() != level() || player.distanceToSqr(this) > reach() * reach()
                    || (isStuck() || entityData.get(CAUGHT) != 0) && player.isShiftKeyDown()) { release(); return; }
            if (isStuck()) player.resetFallDistance();   // hanging on the rope is no fall
        }
        if (entityData.get(CAUGHT) != 0) {
            Entity prey = caught(); setDeltaMovement(Vec3.ZERO);
            if (prey != null) setPos(prey.getX(), prey.getY(0.6), prey.getZ());
            if (!level().isClientSide) drag(prey, owner);
        } else if (!isStuck()) {
            if (++flight > (isReinforced() ? REINFORCED_FLIGHT_TICKS : FLIGHT_TICKS)) { if (!level().isClientSide) release(); return; }
            Vec3 velocity = getDeltaMovement();
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (!level().isClientSide) stick(hit.getLocation()); else { setPos(hit.getLocation()); setDeltaMovement(Vec3.ZERO); }
            } else if (hit instanceof EntityHitResult on) {
                if (!level().isClientSide) harpoon(on.getEntity(), owner); else { setPos(hit.getLocation()); setDeltaMovement(Vec3.ZERO); }
            } else {
                setPos(position().add(velocity));
                setDeltaMovement(velocity.scale(0.99).add(0, -0.03, 0));
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide) net.megonha.ucdm.client.GrappleClient.hang(this);
        }
    }
    /** The harpoon goes in: it hurts, and what is light enough stays on the hook. */
    private void harpoon(Entity target, Entity owner) {
        boolean hurt = target.hurt(damageSources().thrown(this, owner), HARPOON_DAMAGE);
        if (owner instanceof Player player) player.getCooldowns().addCooldown(MonsterUpdate4.REINFORCED_GRAPPLING_HOOK.get(), 20);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.2, 0.2, 0.2, 0.2);
        if (hurt && target.isAlive() && light(target)) {
            entityData.set(CAUGHT, target.getId()); setPos(target.getX(), target.getY(0.6), target.getZ());
            playSound(SoundEvents.TRIDENT_HIT, 1, 0.8F); playSound(SoundEvents.CHAIN_PLACE, 1, 0.7F);
        } else { playSound(hurt ? SoundEvents.TRIDENT_HIT : SoundEvents.SHIELD_BLOCK, 1, 0.8F); release(); }
    }
    /** What it can drag: small creatures, on foot or riding nothing, and never a boss. */
    public static boolean light(Entity target) {
        return target instanceof Mob mob && !mob.isPassenger() && !WallBreaking.boss(mob) && mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1
                && mob.getBbWidth() * mob.getBbWidth() * mob.getBbHeight() <= LIGHT;
    }
    /** Hauls the catch in along the chain until it is at its owner's feet. */
    private void drag(Entity prey, Entity owner) {
        if (prey == null || !prey.isAlive() || owner == null || ++pulled > PULL_TICKS) { release(); return; }
        Vec3 to = owner.position().subtract(prey.position()); double left = to.length() - prey.getBbWidth() / 2;
        if (left <= PULL_TO) { prey.setDeltaMovement(Vec3.ZERO); prey.hurtMarked = true; release(); return; }
        Vec3 pull = to.normalize().scale(Math.min(PULL_SPEED, left * 0.4));
        prey.setDeltaMovement(pull.x, pull.y + (prey.horizontalCollision ? 0.42 : prey.onGround() ? 0.12 : 0.04), pull.z);   // it bumps over what is in the way
        prey.resetFallDistance(); prey.hurtMarked = true;
        if (pulled % 6 == 1) playSound(SoundEvents.CHAIN_STEP, 1, 0.8F);
    }
    /** Lets go: the hook is gone. */
    public void release() {
        if (!isRemoved()) level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.6F, 1.6F);
        discard();
    }
    @Override protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        if (!isReinforced() || !(target instanceof LivingEntity living) || !living.isAlive() || !living.isPickable() || target instanceof Player || target instanceof ArmorStand || owner == null) return false;
        return !target.isPassengerOfSameVehicle(owner) && !(target instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID()));
    }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
}
