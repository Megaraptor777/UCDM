package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.Config;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Everything Electronite throws or launches: grenades, TNT, bombs, the purple shockwave grenade, homing missiles and the
 * giant refrigerator. All of them burst on contact with a block or a creature; the refrigerator can also be held above
 * Electronite's head before the throw.
 */
public class ElectroniteOrdnanceEntity extends Projectile {
    public static final int GRENADE = 0, TNT = 1, BOMB = 2, SHOCK = 3, MISSILE = 4, FRIDGE = 5;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ElectroniteOrdnanceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(ElectroniteOrdnanceEntity.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.7F, 0.3F, 1F), 2.5F);
    private UUID homingTarget;
    private Vec3 aimOffset = Vec3.ZERO;
    private int flightTicks;

    public ElectroniteOrdnanceEntity(EntityType<? extends ElectroniteOrdnanceEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(KIND, GRENADE); builder.define(HELD, false); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (KIND.equals(key)) refreshDimensions(); }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return switch (kind()) { case FRIDGE -> EntityDimensions.scalable(4, 8); case BOMB, TNT -> EntityDimensions.scalable(1, 1); default -> EntityDimensions.scalable(0.6F, 0.6F); };
    }
    public int kind() { return entityData.get(KIND); }
    public boolean isHeld() { return entityData.get(HELD); }
    private ElectroniteEntity electronite() { return getOwner() instanceof ElectroniteEntity owner ? owner : null; }

    public void setup(ElectroniteEntity owner, int kind) { setOwner(owner); entityData.set(KIND, kind); refreshDimensions(); }
    /** The refrigerator waits above Electronite's raised hands until it is thrown. */
    public void hold(ElectroniteEntity owner) { setup(owner, FRIDGE); entityData.set(HELD, true); setNoGravity(true); followHolder(owner); }
    /** A ballistic arc that lands on {@code target}; heavier ordnance flies flatter and slower. */
    public void launchAt(Vec3 target, double speed) {
        entityData.set(HELD, false); setNoGravity(false);
        Vec3 delta = target.subtract(position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z), time = Math.max(6, horizontal / speed), g = gravity();
        setDeltaMovement(delta.x / time, delta.y / time + 0.5 * g * time, delta.z / time);
        orient(getDeltaMovement());
    }
    /** Missiles leave the back straight up, then turn and home in on the target with a deliberate error. */
    public void launchMissile(Vec3 upward, LivingEntity target) {
        homingTarget = target.getUUID(); setNoGravity(true);
        aimOffset = new Vec3(random.nextGaussian() * 1.6, random.nextGaussian() * 0.6, random.nextGaussian() * 1.6);
        setDeltaMovement(upward); orient(upward);
    }
    private double gravity() { return kind() == FRIDGE ? 0.08 : kind() == MISSILE ? 0 : 0.06; }
    private void orient(Vec3 motion) {
        double horizontal = motion.horizontalDistance();
        setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG)); setXRot((float) (Mth.atan2(motion.y, horizontal) * Mth.RAD_TO_DEG));
        yRotO = getYRot(); xRotO = getXRot();
    }
    private void followHolder(ElectroniteEntity owner) {
        Vec3 spot = owner.position().add(0, owner.getBbHeight() + 0.05, 0);   // just over the crown, resting on the raised hands
        setPos(spot); setDeltaMovement(Vec3.ZERO); setYRot(owner.yBodyRot); yRotO = getYRot(); setXRot(0);
    }

    @Override public void tick() {
        if (isHeld()) {
            ElectroniteEntity owner = electronite();
            if (owner == null || !owner.isAlive()) { if (!level().isClientSide) discard(); return; }
            followHolder(owner); super.baseTick(); return;
        }
        super.tick();
        flightTicks++;
        Vec3 motion = getDeltaMovement();
        if (kind() == MISSILE) {
            if (flightTicks > 12 && level() instanceof ServerLevel server && homingTarget != null && server.getEntity(homingTarget) instanceof LivingEntity target && target.isAlive()) {
                Vec3 desired = target.position().add(0, target.getBbHeight() * 0.5, 0).add(aimOffset).subtract(position()).normalize().scale(1.1);
                motion = motion.lerp(desired, 0.12);
            }
            level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            level().addParticle(ParticleTypes.FLAME, getX() - motion.x * 0.5, getY() - motion.y * 0.5, getZ() - motion.z * 0.5, 0, 0, 0);
        } else {
            motion = motion.add(0, -gravity(), 0);
            if (kind() == BOMB || kind() == TNT) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 0, 0.05, 0);
            if (kind() == SHOCK) level().addParticle(PURPLE, getX(), getY(), getZ(), 0, 0, 0);
        }
        setDeltaMovement(motion);
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) { onHit(hit); return; }
        setPos(position().add(motion));
        if (kind() == MISSILE) orient(motion); else { setYRot(getYRot() + (kind() == FRIDGE ? 4 : 20)); setXRot(getXRot() + (kind() == FRIDGE ? 2 : 15)); }
        if (!level().isClientSide && (flightTicks > 240 || getY() < level().getMinBuildHeight() - 16)) detonate();
    }
    @Override protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof ElectroniteEntity) && !(entity instanceof ElectroniteOrdnanceEntity)
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    @Override protected void onHitEntity(EntityHitResult result) {
        if (kind() == FRIDGE && result.getEntity() instanceof LivingEntity victim && electronite() != null) {
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().thrown(this, electronite()), Config.ELECTRONITE.skill("refrigerator"));
        }
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) detonate();
    }
    private void detonate() {
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        float power = switch (kind()) {
            case GRENADE -> Config.ELECTRONITE.skill("grenade_power"); case TNT -> Config.ELECTRONITE.skill("tnt_power");
            case BOMB -> Config.ELECTRONITE.skill("bomb_power"); case MISSILE -> Config.ELECTRONITE.skill("missile_power");
            case FRIDGE -> 2; default -> 0;
        };
        ElectroniteEntity owner = electronite();
        if (owner != null && owner.isOverloaded()) power *= 1.2F;   // Overload: 20% more reach (the damage doubling is applied on hit)
        if (kind() == SHOCK) shockwave(server, owner);
        else if (power > 0) server.explode(this, getX(), getY(), getZ(), power, kind() == BOMB, Level.ExplosionInteraction.MOB);
        discard();
    }
    /** The purple grenade's wave throws everything around it away from Electronite. */
    private void shockwave(ServerLevel server, ElectroniteEntity owner) {
        double radius = 7 * (owner != null && owner.isOverloaded() ? 1.2 : 1);
        Vec3 origin = owner != null ? owner.position() : position();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), e -> e.isAlive() && e.distanceToSqr(this) <= radius * radius
                && !(e instanceof ElectroniteEntity) && !(e instanceof Player player && (player.isCreative() || player.isSpectator())))) {
            Vec3 away = victim.position().subtract(origin).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? victim.position().subtract(position()).multiply(1, 0, 1) : away;
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            victim.invulnerableTime = 0;
            victim.hurt(owner != null ? damageSources().indirectMagic(this, owner) : damageSources().magic(), Config.ELECTRONITE.skill("shockwave_grenade"));
            victim.setDeltaMovement(away.scale(2.4).add(0, 0.7, 0)); victim.hurtMarked = true;
        }
        server.sendParticles(PURPLE, getX(), getY() + 0.5, getZ(), 120, radius * 0.5, 0.6, radius * 0.5, 0);
        server.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.5, getZ(), 60, radius * 0.4, 0.4, radius * 0.4, 0.2);
        server.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        playSound(net.megonha.ucdm.UCDM.ELECTRONITE_SHOCK.get(), 4, 1); playSound(SoundEvents.WARDEN_SONIC_BOOM, 2, 1.4F);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Kind", kind()); tag.putBoolean("Held", isHeld()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); entityData.set(KIND, tag.getInt("Kind"));
        if (tag.getBoolean("Held")) discard();   // a held refrigerator only makes sense during the throw
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }
}
