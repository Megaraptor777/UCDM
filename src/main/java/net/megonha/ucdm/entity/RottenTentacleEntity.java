package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A rotten black tentacle stretched from a body to a victim: from Sageki Kyiozaki's back (his Rotten Tentacles, which
 * whip, seize or shove) or from an Amalgam (pulling a small animal into its flesh). The root follows its owner every
 * frame; the tip lashes out to the victim in {@link #REACH_TICKS} and then does what its mode says.
 */
public class RottenTentacleEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(RottenTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(RottenTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(RottenTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(RottenTentacleEntity.class, EntityDataSerializers.INT);
    public static final int WHIP = 0, GRAB = 1, PUSH = 2, PULL = 3;
    public static final int REACH_TICKS = 10, HOLD = 60, RANGE = 22;
    private float damage;
    private Vec3 grip;
    private boolean struck;

    public RottenTentacleEntity(EntityType<? extends RottenTentacleEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1); builder.define(TARGET, -1); builder.define(MODE, WHIP); builder.define(SLOT, 0);
    }
    public void setup(Mob owner, LivingEntity target, int mode, int slot, float damage) {
        entityData.set(OWNER, owner.getId()); entityData.set(TARGET, target.getId()); entityData.set(MODE, mode); entityData.set(SLOT, slot);
        this.damage = damage;
        Vec3 root = root(owner, slot, 1); moveTo(root.x, root.y, root.z);
    }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
    public Entity tipTarget() { return level().getEntity(entityData.get(TARGET)); }
    public int mode() { return entityData.get(MODE); }
    public int slot() { return entityData.get(SLOT); }
    public int lifetime() {
        return switch (mode()) { case GRAB -> REACH_TICKS + HOLD + 10; case PULL -> REACH_TICKS + 70; default -> REACH_TICKS + 14; };
    }
    /** 0..1: how far the tip has reached toward the victim (it lashes out, then withdraws at the end). */
    public float extension(float partial) {
        float t = tickCount + partial;
        return Math.max(0, Math.min(Math.min(1, t / REACH_TICKS), (lifetime() - t) / 8F));
    }

    /** Where the tentacle grows out of its owner: four points on Sageki's back, or the two arms of an Amalgam. */
    public static Vec3 root(Entity owner, int slot, float partial) {
        float yaw = owner instanceof LivingEntity living ? net.minecraft.util.Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) : owner.getYRot();
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), right = Vec3.directionFromRotation(0, yaw + 90);
        double side, up, forward;
        if (owner instanceof AmalgamEntity) { side = slot % 2 == 0 ? 1.7 : -1.7; up = 2.6; forward = 0.4; }
        else { side = (slot % 2 == 0 ? 1 : -1) * (slot < 2 ? 0.7 : 1.1); up = slot < 2 ? 4.4 : 3.9; forward = slot < 2 ? 0.4 : -0.6; }
        return owner.getPosition(partial).add(right.scale(side)).add(0, up, 0).add(ahead.scale(forward));
    }

    @Override public void tick() {
        super.tick();
        Entity ownerEntity = owner();
        if (ownerEntity != null) { Vec3 root = root(ownerEntity, slot(), 1); setPos(root); }
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime() || !(ownerEntity instanceof Mob owner) || !owner.isAlive()) { discard(); return; }
        if (!(tipTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        if (tickCount == REACH_TICKS) {
            if (target.distanceTo(this) > RANGE) { entityData.set(TARGET, -1); return; }
            struck = true; grip = target.position();
            switch (mode()) {
                case WHIP -> {
                    hit(owner, target, damage);
                    Vec3 side = Vec3.directionFromRotation(0, owner.yBodyRot + 90).scale(random.nextBoolean() ? 1.2 : -1.2);
                    target.setDeltaMovement(target.getDeltaMovement().add(side.x, 0.4, side.z)); target.hurtMarked = true;
                }
                case PUSH -> {
                    hit(owner, target, damage);
                    Vec3 away = target.position().subtract(owner.position()).multiply(1, 0, 1);
                    away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : away.normalize();
                    target.setDeltaMovement(away.x * 3.2, 0.8, away.z * 3.2); target.hurtMarked = true;
                }
                case GRAB -> { hit(owner, target, damage); grip = target.position().add(0, 1.5, 0); }
                default -> { }
            }
            playSound(net.megonha.ucdm.UCDM.SCATHRAX_TENTACLE.get(), 2, 0.6F + random.nextFloat() * 0.2F);
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, target.getX(), target.getY(0.5), target.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
        }
        if (!struck || tickCount <= REACH_TICKS) return;
        if (mode() == GRAB && grip != null && tickCount <= REACH_TICKS + HOLD) {   // held in the air, squeezed every half second
            if (target instanceof ServerPlayer player) player.teleportTo(grip.x, grip.y, grip.z); else target.setPos(grip);
            target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
            if ((tickCount - REACH_TICKS) % 10 == 0) hit(owner, target, damage);
            if (tickCount % 4 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, target.getX(), target.getY(0.5), target.getZ(), 3, 0.3, 0.4, 0.3, 0);
        }
        if (mode() == PULL) {   // dragged into the Amalgam's flesh
            Vec3 into = owner.position().add(0, owner.getBbHeight() * 0.4, 0);
            Vec3 step = into.subtract(target.position());
            if (step.length() < owner.getBbWidth() * 0.5 + 1.2) {
                if (owner instanceof AmalgamEntity amalgam) amalgam.absorb(target);
                discard(); return;
            }
            Vec3 next = target.position().add(step.normalize().scale(Math.min(step.length(), 0.45)));
            target.setPos(next); target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
            if (tickCount % 5 == 0) server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
    }
    private void hit(Mob owner, LivingEntity target, float amount) {
        if (amount <= 0 || !BossTargeting.validVictim(owner, target)) return;
        target.invulnerableTime = 0;
        if (owner instanceof BloodCaster caster) caster.harm(target, amount); else target.hurt(damageSources().mobAttack(owner), amount);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
}
