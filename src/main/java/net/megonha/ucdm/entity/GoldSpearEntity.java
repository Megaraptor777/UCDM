package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class GoldSpearEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Boolean> STAGED = SynchedEntityData.defineId(GoldSpearEntity.class, EntityDataSerializers.BOOLEAN);
    // Staged spears circle their caster; both sides derive the orbit from game time, so the motion stays smooth on clients.
    private static final EntityDataAccessor<Integer> ORBIT_CENTER = SynchedEntityData.defineId(GoldSpearEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ORBIT_PHASE = SynchedEntityData.defineId(GoldSpearEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORBIT_HEIGHT = SynchedEntityData.defineId(GoldSpearEntity.class, EntityDataSerializers.FLOAT);
    /** The hand (0 to 3) that has caught it to throw it, or -1 while it circles. */
    private static final EntityDataAccessor<Integer> HAND = SynchedEntityData.defineId(GoldSpearEntity.class, EntityDataSerializers.INT);
    static final double ORBIT_RADIUS = 3.2, ORBIT_SPEED = 0.22, SPEED = 2;
    public static final int TRAIL_LENGTH = 7;
    /** Client only: recent flight positions, newest first, for the golden trail. */
    public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    /** Ticks since a hand called it. */
    private int held;
    private UUID owner;
    private float damage = 10;
    public GoldSpearEntity(EntityType<? extends GoldSpearEntity> type, Level level) { super(type, level); setNoGravity(true); }
    public void setOwner(PenasydEntity penasyd) { owner = penasyd.getUUID(); damage = penasyd.scaledDamage(PenasydEntity.skill("gold_spear")); }
    public boolean hasPenasydOwner() { return owner != null; }
    public boolean isStaged() { return entityData.get(STAGED); }
    public void setStaged(boolean value) { entityData.set(STAGED, value); }
    public void orbit(PenasydEntity center, double phase, double height) {
        entityData.set(ORBIT_CENTER, center.getId()); entityData.set(ORBIT_PHASE, (float) phase); entityData.set(ORBIT_HEIGHT, (float) height);
        updateOrbit();
    }
    private void updateOrbit() {
        Entity center = level().getEntity(entityData.get(ORBIT_CENTER));
        if (!(center instanceof PenasydEntity) && owner != null && level() instanceof ServerLevel server && server.getEntity(owner) instanceof PenasydEntity penasyd) {
            center = penasyd; entityData.set(ORBIT_CENTER, penasyd.getId());   // ids change after a reload
        }
        if (!(center instanceof PenasydEntity boss)) return;
        if (entityData.get(HAND) >= 0) {   // it leaps to the hand in 4 ticks and then stays in it, however fast the arm swings
            Vec3 at = position().lerp(boss.armEmitter(entityData.get(HAND), 1), 1.0 / Math.max(1, 4 - held++));
            setPos(at.x, at.y, at.z); yRotO = getYRot(); xRotO = getXRot();
            setYRot(net.minecraft.util.Mth.rotLerp(0.5F, getYRot(), boss.yBodyRot)); setXRot(0);
            return;
        }
        double angle = entityData.get(ORBIT_PHASE) + level().getGameTime() * ORBIT_SPEED;
        double bob = Math.sin(angle * 2) * 0.15;
        setPos(center.getX() + Math.cos(angle) * ORBIT_RADIUS, center.getY() + entityData.get(ORBIT_HEIGHT) + bob, center.getZ() + Math.sin(angle) * ORBIT_RADIUS);
        // Point along the direction of travel around the circle.
        yRotO = getYRot(); xRotO = getXRot();
        setYRot((float) Math.toDegrees(angle)); setXRot(0);
    }
    /** Called to a hand, which will throw it a few ticks later. */
    public void hold(int hand) { entityData.set(HAND, hand); }
    public void launch(Vec3 direction) {
        setStaged(false); setDeltaMovement(direction.normalize().scale(SPEED));
        setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setXRot((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()))); hurtMarked = true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STAGED, true); builder.define(ORBIT_CENTER, -1); builder.define(ORBIT_PHASE, 0F); builder.define(ORBIT_HEIGHT, 3.5F); builder.define(HAND, -1);
    }
    @Override public void tick() {
        super.tick();
        if (isStaged()) updateOrbit();
        if (!(level() instanceof ServerLevel server)) {
            if (isStaged()) trail.clear();
            else { trail.addFirst(position()); while (trail.size() > TRAIL_LENGTH) trail.removeLast(); }
            return;
        }
        Entity caster = owner == null ? null : server.getEntity(owner);
        if (isStaged()) { if (tickCount > 10 && (!(caster instanceof PenasydEntity penasyd) || !penasyd.isAlive() || penasyd.cast() != PenasydEntity.SPEARS)) discard(); return; }
        Vec3 start = position(), end = start.add(getDeltaMovement());
        var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();
        LivingEntity nearest = null; double distance = Double.MAX_VALUE;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1), entity -> caster instanceof PenasydEntity penasyd ? penasyd.prey(entity)
                : entity.isAlive() && !(entity instanceof PenasydEntity) && (!(entity instanceof Player p) || !p.isCreative() && !p.isSpectator()))) {
            var body = victim.getBoundingBox().inflate(0.25);
            var contact = body.contains(start) ? java.util.Optional.of(start) : body.clip(start, end);
            if (contact.isPresent() && contact.get().distanceToSqr(start) < distance) { nearest = victim; distance = contact.get().distanceToSqr(start); }
        }
        setPos(end);
        if (nearest != null) { nearest.invulnerableTime = 0; nearest.hurt(damageSources().thrown(this, caster), damage); discard(); }
        else if (blockHit.getType() != HitResult.Type.MISS || tickCount > 240) discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage); tag.putBoolean("Staged", isStaged()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage"); setStaged(tag.getBoolean("Staged")); }
}
