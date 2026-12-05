package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Thorn Barrage: a sharp stone thorn. Like Penasyd's spears, it first circles the upper part of Mothok's body (staged,
 * pointing outward), then flies straight at the target and breaks on whatever it hits.
 */
public class MothokThornEntity extends Entity {
    private static final EntityDataAccessor<Boolean> STAGED = SynchedEntityData.defineId(MothokThornEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ORBIT_CENTER = SynchedEntityData.defineId(MothokThornEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ORBIT_PHASE = SynchedEntityData.defineId(MothokThornEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORBIT_HEIGHT = SynchedEntityData.defineId(MothokThornEntity.class, EntityDataSerializers.FLOAT);
    static final double ORBIT_RADIUS = 2.8, ORBIT_SPEED = 0.12, SPEED = 1.8;
    private UUID owner;
    private float damage = 50;

    public MothokThornEntity(EntityType<? extends MothokThornEntity> type, Level level) { super(type, level); setNoGravity(true); }
    void setOwner(MothokEntity mothok, float damage) { owner = mothok.getUUID(); this.damage = damage; }
    public boolean isStaged() { return entityData.get(STAGED); }
    void orbit(MothokEntity center, double phase, double height) {
        entityData.set(ORBIT_CENTER, center.getId()); entityData.set(ORBIT_PHASE, (float) phase); entityData.set(ORBIT_HEIGHT, (float) height);
        updateOrbit();
    }
    /** Both sides derive the orbit from game time, so the circling stays smooth on clients. Staged thorns point outward. */
    private void updateOrbit() {
        Entity center = level().getEntity(entityData.get(ORBIT_CENTER));
        if (!(center instanceof MothokEntity) && owner != null && level() instanceof ServerLevel server && server.getEntity(owner) instanceof MothokEntity mothok) {
            center = mothok; entityData.set(ORBIT_CENTER, mothok.getId());
        }
        if (!(center instanceof MothokEntity)) return;
        double angle = entityData.get(ORBIT_PHASE) + level().getGameTime() * ORBIT_SPEED;
        setPos(center.getX() + Math.cos(angle) * ORBIT_RADIUS, center.getY() + entityData.get(ORBIT_HEIGHT) + Math.sin(angle * 3) * 0.15, center.getZ() + Math.sin(angle) * ORBIT_RADIUS);
        yRotO = getYRot(); xRotO = getXRot();
        setYRot((float) Math.toDegrees(Math.atan2(Math.sin(angle), Math.cos(angle))) - 90); setXRot(-20);
    }
    void launch(Vec3 direction) {
        entityData.set(STAGED, false); setDeltaMovement(direction.normalize().scale(SPEED)); hurtMarked = true;
        yRotO = getYRot(); xRotO = getXRot();
        setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setXRot((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
        playSound(SoundEvents.TRIDENT_THROW.value(), 1.5F, 0.6F);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STAGED, true); builder.define(ORBIT_CENTER, -1); builder.define(ORBIT_PHASE, 0F); builder.define(ORBIT_HEIGHT, 5.5F);
    }
    @Override public void tick() {
        super.tick();
        if (isStaged()) updateOrbit();
        if (!(level() instanceof ServerLevel server)) return;
        Entity caster = owner == null ? null : server.getEntity(owner);
        if (isStaged()) { if ((caster == null || !caster.isAlive()) && tickCount > 100) discard(); return; }
        Vec3 start = position(), end = start.add(getDeltaMovement());
        var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();
        LivingEntity nearest = null; double distance = Double.MAX_VALUE;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1), entity -> canHit(caster, entity))) {
            var body = victim.getBoundingBox().inflate(0.3);
            var contact = body.contains(start) ? java.util.Optional.of(start) : body.clip(start, end);
            if (contact.isPresent() && contact.get().distanceToSqr(start) < distance) { nearest = victim; distance = contact.get().distanceToSqr(start); }
        }
        setPos(end);
        if (nearest != null) { nearest.invulnerableTime = 0; nearest.hurt(damageSources().thrown(this, caster), damage); shatter(server); discard(); }
        else if (blockHit.getType() != HitResult.Type.MISS || tickCount > 200) { shatter(server); discard(); }
    }
    private boolean canHit(Entity caster, LivingEntity entity) {
        if (!entity.isAlive() || entity instanceof MothokEntity) return false;
        if (caster instanceof Mob boss) return BossTargeting.validVictim(boss, entity);
        return !(entity instanceof Player player) || !player.isCreative() && !player.isSpectator();
    }
    private void shatter(ServerLevel server) {
        server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        playSound(SoundEvents.POINTED_DRIPSTONE_LAND, 1.2F, 0.8F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage); tag.putBoolean("Staged", isStaged()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage"); entityData.set(STAGED, tag.getBoolean("Staged")); }
}
