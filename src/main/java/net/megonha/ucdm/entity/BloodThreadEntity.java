package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** Transfusion: a thread of blood from the heart of his prey to his own. It snaps twelve blocks away from him, and one blow cuts it. */
public class BloodThreadEntity extends ScathraxSpellEntity {
    private static final EntityDataAccessor<Integer> FROM = SynchedEntityData.defineId(BloodThreadEntity.class, EntityDataSerializers.INT), TO = SynchedEntityData.defineId(BloodThreadEntity.class, EntityDataSerializers.INT);
    public static final double SNAPS = 12; public static final int LASTS = 120, EVERY = 10;
    private final BloodJoint[] joints = new BloodJoint[6];
    public BloodThreadEntity(EntityType<?> type, Level level) {
        super(type, level); for (int i = 0; i < joints.length; i++) joints[i] = new BloodJoint(this);
        setId(ENTITY_COUNTER.getAndAdd(joints.length + 1) + 1);   // the joints take the ids after its own
    }
    @Override public void setId(int id) { super.setId(id); if (joints != null) for (int i = 0; i < joints.length; i++) joints[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return joints; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FROM, -1); builder.define(TO, -1); }
    void bind(LivingEntity victim) { entityData.set(FROM, victim.getId()); entityData.set(TO, caster.getId()); }
    @Nullable public LivingEntity victim() { return level().getEntity(entityData.get(FROM)) instanceof LivingEntity living ? living : null; }
    @Nullable public ScathraxEntity drinker() { return level().getEntity(entityData.get(TO)) instanceof ScathraxEntity scathrax ? scathrax : null; }
    /** Its two ends: in the chest of its victim and in his. */
    @Nullable public Vec3[] ends(float partial) {
        LivingEntity victim = victim(); ScathraxEntity drinker = drinker(); if (victim == null || drinker == null) return null;
        return new Vec3[]{victim.getPosition(partial).add(0, victim.getBbHeight() * 0.62, 0), drinker.getPosition(partial).add(drinker.chest().subtract(drinker.position()))};
    }
    @Override public void tick() {
        super.tick(); Vec3[] ends = ends(1); if (ends == null) return;
        Vec3 along = ends[1].subtract(ends[0]); double length = along.length(); along = along.normalize();
        for (int i = 0; i < joints.length; i++) joints[i].put(ends[0].add(along.scale(Math.min(Math.max(0.5, length - 1.4), 1.3 + i * 0.8))));   // near its victim, who has to reach it
    }
    @Override protected void act(ServerLevel server) {
        LivingEntity victim = victim();
        if (victim == null || !victim.isAlive() || victim.level() != level() || !prey(victim)) { snap(server); return; }
        setPos(victim.position());
        if (caster.flatDistance(victim) > SNAPS) { snap(server); return; }
        if (tickCount % EVERY != 0) return;
        if (caster.scald(victim, "transfusion")) caster.heal(ScathraxEntity.skill("transfusion"));
        playSound(SoundEvents.WARDEN_HEARTBEAT, 1.6F, 1.2F);
    }
    private void snap(ServerLevel server) {
        Vec3[] ends = ends(1); if (ends != null) for (int i = 0; i <= 10; i++) { Vec3 at = ends[0].lerp(ends[1], i / 10.0); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02); }
        playSound(UCDM.SCATHRAX_SPLASH.get(), 2, 1.4F); playSound(SoundEvents.LEASH_KNOT_BREAK, 2, 0.6F); discard();
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || amount <= 0 || !(source.getEntity() instanceof LivingEntity striker) || caster == null || !prey(striker)) return false;
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.8F); snap(server); return true;
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(SNAPS + 2, 8, SNAPS + 2); }
}
