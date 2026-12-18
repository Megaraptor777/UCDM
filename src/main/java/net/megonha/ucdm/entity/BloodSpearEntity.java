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
 * A spear of black blood. Staged spears circle Scathrax (the orbit is derived from game time on both sides, so it stays
 * smooth); held spears are moved by Scathrax (when it fuses them into one); thrown spears fly straight. The great spear,
 * fused from all of them, is bigger, homes in on its target and tears through blocks on its way.
 */
public class BloodSpearEntity extends Entity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GREAT = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ORBIT_CENTER = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ORBIT_PHASE = SynchedEntityData.defineId(BloodSpearEntity.class, EntityDataSerializers.FLOAT);
    public static final int STAGED = 0, HELD = 1, FLYING = 2;
    static final double ORBIT_RADIUS = 2.6, ORBIT_SPEED = 0.18;
    public static final int TRAIL_LENGTH = 8;
    /** Client only: recent flight positions, newest first, for the blood trail. */
    public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private UUID owner, homingTarget;
    private float damage = 50;

    public BloodSpearEntity(EntityType<? extends BloodSpearEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, STAGED); builder.define(GREAT, false); builder.define(ORBIT_CENTER, -1); builder.define(ORBIT_PHASE, 0F);
    }
    /** {@code caster} is Scathrax or Sageki Kyiozaki (any {@link BloodCaster}). */
    public void setup(net.minecraft.world.entity.Mob caster, float damage, boolean great) { owner = caster.getUUID(); this.damage = damage; entityData.set(GREAT, great); }
    public boolean isGreat() { return entityData.get(GREAT); }
    public int state() { return entityData.get(STATE); }
    public void orbit(ScathraxEntity center, double phase) {
        entityData.set(STATE, STAGED); entityData.set(ORBIT_CENTER, center.getId()); entityData.set(ORBIT_PHASE, (float) phase); updateOrbit();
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
        if (!(center instanceof ScathraxEntity)) return;
        double angle = entityData.get(ORBIT_PHASE) + level().getGameTime() * ORBIT_SPEED;
        setPos(center.getX() + Math.cos(angle) * ORBIT_RADIUS, center.getY() + 4.2 + Math.sin(angle * 2) * 0.25, center.getZ() + Math.sin(angle) * ORBIT_RADIUS);
        yRotO = getYRot(); xRotO = getXRot();
        setYRot((float) Math.toDegrees(angle)); setXRot(-20);   // tips raised, circling like a crown of thorns
    }
    public void launch(Vec3 direction, LivingEntity target) {
        entityData.set(STATE, FLYING); setDeltaMovement(direction.normalize().scale(isGreat() ? 1.4 : 2.0));
        homingTarget = isGreat() && target != null ? target.getUUID() : null;
        aim(direction); hurtMarked = true;
    }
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
        if (state() != FLYING) return;
        Vec3 motion = getDeltaMovement();
        if (homingTarget != null && server.getEntity(homingTarget) instanceof LivingEntity target && target.isAlive()) {
            Vec3 desired = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(1.4);
            motion = motion.lerp(desired, 0.15); setDeltaMovement(motion); aim(motion);
        }
        Vec3 start = position(), end = start.add(motion);
        if (isGreat()) carve(server, end);
        else {
            var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (blockHit.getType() != HitResult.Type.MISS) { splash(server, blockHit.getLocation()); discard(); return; }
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
        if (tickCount > (isGreat() ? 200 : 120)) discard();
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
