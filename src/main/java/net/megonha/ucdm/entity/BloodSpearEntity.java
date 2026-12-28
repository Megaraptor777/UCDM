package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A spear of black blood. Staged spears stand between Scathrax's antlers (both sides know where those are, so they follow
 * them smoothly); held spears are moved by whoever holds them (when he fuses them into one); thrown spears fly straight. Those
 * of Scathrax that miss stay stuck in the ground until he calls them back, through whoever is on the way. The great spear,
 * fused from all of them, is bigger and homes in on its target; Sageki's tears through blocks on its way, and Scathrax's breaks
 * on them, or on a blow.
 */
public class BloodSpearEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GREAT = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.BOOLEAN);
    /** Scathrax's great spear can be hit, and breaks. */
    private static final EntityDataAccessor<Boolean> BRITTLE = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ORBIT_CENTER = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ORBIT_PHASE = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.FLOAT);
    public static final int STAGED = 0, HELD = 1, FLYING = 2, STUCK = 3, RETURNING = 4, CALLED = 5;
    static final int STUCK_TICKS = 300;
    public static final int TRAIL_LENGTH = 8;
    /** Client only: recent flight positions, newest first, for the blood trail. */
    public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private UUID owner, homingTarget;
    private float damage = 50;
    private int since;
    private final java.util.Set<UUID> pierced = new java.util.HashSet<>();

    public BloodSpearEntity(EntityType<? extends BloodSpearEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, STAGED); builder.define(GREAT, false); builder.define(BRITTLE, false); builder.define(ORBIT_CENTER, -1); builder.define(ORBIT_PHASE, 0F);
    }
    /** {@code caster} is Scathrax or Sageki Kyiozaki (any {@link BloodCaster}). */
    public void setup(net.minecraft.world.entity.Mob caster, float damage, boolean great) { owner = caster.getUUID(); this.damage = damage; entityData.set(GREAT, great); entityData.set(BRITTLE, great && caster instanceof ScathraxEntity); if (caster instanceof ScathraxEntity) entityData.set(ORBIT_CENTER, caster.getId()); }
    public boolean isGreat() { return entityData.get(GREAT); }
    public int state() { return entityData.get(STATE); }
    /** Waits between his antlers, at that place of the fan: from -1, his left, to 1. */
    public void orbit(ScathraxEntity center, double slot) {
        entityData.set(STATE, STAGED); entityData.set(ORBIT_CENTER, center.getId()); entityData.set(ORBIT_PHASE, (float) slot); updateOrbit();
    }
    public void hold() { entityData.set(STATE, HELD); }
    /** Held spears are steered by Scathrax; they keep pointing at where they go. */
    public void moveHeld(Vec3 to) {
        Vec3 step = to.subtract(position());
        if (step.lengthSqr() > 1e-4) aim(step);
        setPos(to);
    }
    private void updateOrbit() {
        Entity center = level().getEntity(entityData.get(ORBIT_CENTER));
        if (!(center instanceof ScathraxEntity scathrax)) return;
        Vec3 at = scathrax.antlers(entityData.get(ORBIT_PHASE)); setPos(at.x, at.y, at.z); aim(scathrax.thorn(entityData.get(ORBIT_PHASE)));
    }
    public void launch(Vec3 direction, LivingEntity target) {
        entityData.set(STATE, FLYING); since = tickCount; setDeltaMovement(direction.normalize().scale(speed()));
        homingTarget = isGreat() && target != null ? target.getUUID() : null;
        aim(direction); hurtMarked = true;
    }
    private double speed() { return !isGreat() ? 2.0 : entityData.get(BRITTLE) ? 1.15 : 1.4; }   // the one that can be shattered gives time for it
    /** Still in the ground, but a thread of blood joins it to him already: it is about to come back. */
    void call() { if (state() == STUCK) { entityData.set(STATE, CALLED); since = tickCount; } }
    @javax.annotation.Nullable public ScathraxEntity caller() { return state() == CALLED && level().getEntity(entityData.get(ORBIT_CENTER)) instanceof ScathraxEntity scathrax ? scathrax : null; }
    /** Pulled out of the ground, back to the hands that threw it. */
    void recall() { if (state() == STUCK || state() == CALLED) { entityData.set(STATE, RETURNING); since = tickCount; pierced.clear(); } }
    /** Held spears can be turned to face their prey before they fly. */
    public void point(Vec3 direction) { if (direction.lengthSqr() > 1.0E-6) aim(direction); }
    private void aim(Vec3 direction) {
        yRotO = getYRot(); xRotO = getXRot();
        setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setXRot((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
    }

    @Override public void tick() {
        super.tick();
        if (state() == STAGED) updateOrbit();
        if (!(level() instanceof ServerLevel server)) {
            if (state() == FLYING) { trail.addFirst(position()); while (trail.size() > TRAIL_LENGTH) trail.removeLast(); } else trail.clear();
            return;
        }
        if (owner == null || !(server.getEntity(owner) instanceof net.minecraft.world.entity.Mob caster) || !(caster instanceof BloodCaster blood) || !caster.isAlive()) { discard(); return; }
        if (state() == STUCK) {
            if (tickCount - since > STUCK_TICKS) { splash(server, position()); discard(); }
            else if (tickCount % 12 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.4, getZ(), 2, 0.1, 0.3, 0.1, 0);
            return;
        }
        if (state() == CALLED) { if (tickCount - since > 40) { entityData.set(STATE, STUCK); since = tickCount; } return; }   // he was broken off
        if (state() == RETURNING) { comeBack(server, caster, blood); return; }
        if (state() != FLYING) return;
        Vec3 motion = getDeltaMovement();
        if (homingTarget != null && server.getEntity(homingTarget) instanceof LivingEntity target && target.isAlive()) {
            Vec3 desired = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(speed());
            motion = motion.lerp(desired, 0.15); setDeltaMovement(motion); aim(motion);
        }
        Vec3 start = position(), end = start.add(motion);
        if (isGreat() && !entityData.get(BRITTLE)) carve(server, end);
        else {
            var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (blockHit.getType() != HitResult.Type.MISS) {
                splash(server, blockHit.getLocation());
                if (!isGreat() && caster instanceof ScathraxEntity scathrax) {   // it stays there, point down, until he wants it back
                    setPos(blockHit.getLocation().subtract(motion.normalize().scale(0.9))); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
                    entityData.set(STATE, STUCK); since = tickCount; scathrax.stuck(this);
                } else discard();
                return;
            }
        }
        double reach = isGreat() ? 1.2 : 0.4;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(reach + 1), e -> BossTargeting.validVictim(caster, e))) {
            var body = victim.getBoundingBox().inflate(reach);
            if (body.contains(start) || body.clip(start, end).isPresent()) {
                victim.invulnerableTime = 0;
                blood.harm(victim, damage);
                splash(server, victim.position().add(0, victim.getBbHeight() / 2, 0));
                discard(); return;
            }
        }
        setPos(end);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY(), getZ(), isGreat() ? 6 : 2, 0.15, 0.15, 0.15, 0);
        if (tickCount - since > (isGreat() ? 200 : 120)) discard();
    }
    /** Straight to his chest through flesh, once through each one on the way; a wall breaks it. */
    private void comeBack(ServerLevel server, net.minecraft.world.entity.Mob caster, BloodCaster blood) {
        Vec3 start = position(), home = caster instanceof ScathraxEntity scathrax ? scathrax.chest() : caster.getEyePosition(), way = home.subtract(start);
        if (way.length() < 2 || tickCount - since > 60) { splash(server, start); discard(); return; }
        Vec3 motion = way.normalize().scale(Math.min(way.length(), 0.6 + (tickCount - since) * 0.25)), end = start.add(motion);
        if (server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) { splash(server, start); discard(); return; }
        setDeltaMovement(motion); aim(motion);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1.5), e -> !pierced.contains(e.getUUID()) && BossTargeting.validVictim(caster, e))) {
            var body = victim.getBoundingBox().inflate(0.45);
            if (!body.contains(start) && body.clip(start, end).isEmpty()) continue;
            pierced.add(victim.getUUID()); victim.invulnerableTime = 0; blood.harm(victim, damage);
            victim.push(motion.x * 0.25, 0.15, motion.z * 0.25); victim.hurtMarked = true; splash(server, victim.position().add(0, victim.getBbHeight() / 2, 0));
        }
        setPos(end); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0);
    }
    // --- The great spear can be struck out of the air ---
    @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) { return entityData.get(BRITTLE) ? net.minecraft.world.entity.EntityDimensions.scalable(1.9F, 1.9F) : super.getDimensions(pose); }
    @Override protected AABB makeBoundingBox() { return entityData.get(BRITTLE) ? AABB.ofSize(position(), 1.9, 1.9, 1.9) : super.makeBoundingBox(); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (BRITTLE.equals(key)) refreshDimensions(); }
    @Override public boolean isPickable() { return entityData.get(BRITTLE) && !isRemoved(); }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || !isPickable() || source.getEntity() == null || source.getEntity().getUUID().equals(owner) || source.getEntity() instanceof BloodHuskEntity || amount <= 0) return false;
        splash(server, position()); playSound(net.minecraft.sounds.SoundEvents.GLASS_BREAK, 3, 0.5F); playSound(net.minecraft.sounds.SoundEvents.TRIDENT_HIT_GROUND, 3, 0.5F);
        server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 40, 0.8, 0.8, 0.8, 0.5);
        discard(); if (server.getEntity(owner) instanceof ScathraxEntity scathrax) scathrax.shattered(); return true;
    }
    /** The great spear bores a tunnel of 3x3 blocks through anything but bedrock and unbreakable blocks. */
    private void carve(ServerLevel server, Vec3 at) {
        BlockPos center = BlockPos.containing(at);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (owner != null && server.getEntity(owner) instanceof SagekiEntity sageki && sageki.domainProtects(pos, state)) continue;   // never through his own domain
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this);
        }
    }
    private void splash(ServerLevel server, Vec3 at) {
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y, at.z, isGreat() ? 80 : 20, 0.6, 0.6, 0.6, 0.3);
        if (isGreat()) server.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.5, 0.5, 0.5, 0);
        playSound(net.megonha.ucdm.UCDM.SCATHRAX_SPLASH.get(), isGreat() ? 3 : 1.5F, isGreat() ? 0.6F : 1.1F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
}
