package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * A tentacle of black blood rising from a pool on a floor, wall or ceiling (its root faces {@code normal}). It lashes out
 * to its victim, seizes it (7 damage) and holds it in place for three seconds, then lets go and melts away. It can be cut:
 * its victim, or anyone else, may strike it anywhere along its length to set the victim free.
 */
public class BloodTentacleEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Integer> NORMAL = SynchedEntityData.defineId(BloodTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(BloodTentacleEntity.class, EntityDataSerializers.INT);
    public static final int LATCH = 8, HOLD = 60, REACH = 10;
    /** Where along it each of its hitboxes is, from the root (0) to the tip (1). */
    private static final float[] JOINTS = {0.12F, 0.3F, 0.48F, 0.66F, 0.82F, 0.95F};
    private final Joint[] joints = new Joint[JOINTS.length];
    private UUID owner;
    private float damage = 7, health = 20;
    private Vec3 grip;

    public BloodTentacleEntity(EntityType<? extends BloodTentacleEntity> type, Level level) {
        super(type, level); noPhysics = true; setNoGravity(true);
        for (int i = 0; i < joints.length; i++) joints[i] = new Joint(this);
        setId(ENTITY_COUNTER.getAndAdd(joints.length + 1) + 1);   // the joints take the ids after its own
    }
    @Override public void setId(int id) { super.setId(id); if (joints != null) for (int i = 0; i < joints.length; i++) joints[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return joints; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(NORMAL, Direction.UP.ordinal()); builder.define(TARGET, -1); }
    public void setup(ScathraxEntity caster, LivingEntity target, Direction normal, float damage) {
        owner = caster.getUUID(); entityData.set(TARGET, target.getId()); entityData.set(NORMAL, normal.ordinal()); this.damage = damage; health = ScathraxEntity.skill("tentacle_health");
    }
    public Direction normal() { return Direction.values()[entityData.get(NORMAL)]; }
    public Entity tipTarget() { return level().getEntity(entityData.get(TARGET)); }
    public int lifetime() { return LATCH + HOLD + 10; }
    /** Whether it has that victim in its grip now. */
    boolean grips(LivingEntity victim) { return grip != null && entityData.get(TARGET) == victim.getId(); }

    /** How far out it is at that age, from 0 in the pool to 1 at its victim. */
    public float extension(float age) { return Math.min(Math.min(1, age / LATCH), Math.max(0, (lifetime() - age) / 8)); }
    /** The curve it makes from its root, at that age, for the renderer and its own hitboxes. */
    public Vec3[] curve(int segments, float age, float partial) {
        Vec3 here = getPosition(partial), normal = Vec3.atLowerCornerOf(normal().getNormal()); Entity target = tipTarget();
        Vec3 reach = target == null ? normal.scale(3).add(Mth.sin(age * 0.2F) * 1.2, 0, Mth.cos(age * 0.17F) * 1.2) : target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0).subtract(here);
        Vec3 tip = reach.scale(extension(age)), control = normal.scale(Math.max(2, tip.length() * 0.6)).add(Mth.sin(age * 0.3F) * 0.6, 0, Mth.cos(age * 0.27F) * 0.6);
        Vec3 a = Math.abs(normal.y) > 0.9 ? new Vec3(1, 0, 0) : normal.cross(new Vec3(0, 1, 0)).normalize(), b = normal.cross(a).normalize();
        Vec3[] path = new Vec3[segments + 1];
        for (int s = 0; s <= segments; s++) {
            float u = s / (float) segments;
            double writhe = Math.sin(u * 10 - age * 0.5) * 0.15 * Math.sin(Math.PI * u);   // a slow writhing wave along it
            path[s] = control.scale(2 * u * (1 - u)).add(tip.scale(u * u)).add(a.scale(writhe)).add(b.scale(Math.cos(u * 8 - age * 0.4) * 0.1 * Math.sin(Math.PI * u)));
        }
        return path;
    }

    @Override public void tick() {
        super.tick();
        Vec3[] curve = curve(50, tickCount, 1);
        for (int i = 0; i < joints.length; i++) joints[i].put(position().add(curve[(int) (JOINTS[i] * 50)]));
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime() || !(server.getEntity(owner) instanceof ScathraxEntity caster) || !caster.isAlive()) { discard(); return; }
        if (!(tipTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        if (tickCount == LATCH) {
            if (target.distanceTo(this) > REACH || caster.holds(target) || !BossTargeting.validVictim(caster, target)) { entityData.set(TARGET, -1); return; }
            target.invulnerableTime = 0;
            caster.harm(target, damage);
            grip = target.position();
            playSound(UCDM.SCATHRAX_TENTACLE.get(), 2, 0.8F + random.nextFloat() * 0.3F);
        }
        if (tickCount > LATCH && grip != null) {
            if (tickCount > LATCH + HOLD || caster.holds(target)) { entityData.set(TARGET, -1); grip = null; return; }
            if (target instanceof ServerPlayer player) player.teleportTo(grip.x, grip.y, grip.z); else target.setPos(grip);
            target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
            if (tickCount % 5 == 0)
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 4, 0.3, 0.4, 0.3, 0);
        }
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || amount <= 0 || source.getEntity() == null || source.getEntity().getUUID().equals(owner) || source.getEntity() instanceof BloodHuskEntity) return false;
        boolean cut = (health -= amount) <= 0; Vec3[] curve = curve(12, tickCount, 1);
        for (Vec3 at : curve) server.sendParticles(cut ? BloodPoolEntity.BLACK_BLOOD : ScathraxEntity.BLOOD, getX() + at.x, getY() + at.y, getZ() + at.z, cut ? 6 : 1, 0.15, 0.15, 0.15, 0.08);
        playSound(cut ? UCDM.SCATHRAX_SPLASH.get() : SoundEvents.SLIME_BLOCK_HIT, 2, cut ? 1.2F : 0.6F);
        if (cut) { playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.8F); discard(); }
        return true;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }

    /** One stretch of it that can be struck. */
    private static final class Joint extends PartEntity<BloodTentacleEntity> {
        private static final EntityDimensions SIZE = EntityDimensions.scalable(0.8F, 0.8F);
        Joint(BloodTentacleEntity owner) { super(owner); noPhysics = true; refreshDimensions(); }
        void put(Vec3 at) { xo = xOld = getX(); yo = yOld = getY(); zo = zOld = getZ(); setPos(at.x, at.y - 0.4, at.z); }
        @Override public EntityType<?> getType() { return EntityType.MARKER; }
        @Override public EntityDimensions getDimensions(Pose pose) { return SIZE; }
        @Override public boolean isPickable() { return !getParent().isRemoved(); }
        @Override public boolean is(Entity entity) { return this == entity || getParent() == entity; }
        @Override public boolean hurt(DamageSource source, float amount) { return getParent().hurt(source, amount); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
        @Override protected void readAdditionalSaveData(CompoundTag tag) { }
        @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    }
}
