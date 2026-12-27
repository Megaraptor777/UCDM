package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
 * Frozen Ninja: a large spinning ice-and-coal throwing star. Like Penasyd's spears, it first circles Vankyu (staged),
 * then flies straight at the target; on contact it deals damage, applies Slowness III and sets the victim on fire.
 */
public class FrozenShurikenEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Boolean> STAGED = SynchedEntityData.defineId(FrozenShurikenEntity.class, EntityDataSerializers.BOOLEAN);
    // Staged stars circle their caster; both sides derive the orbit from game time, so the motion stays smooth on clients.
    private static final EntityDataAccessor<Integer> ORBIT_CENTER = SynchedEntityData.defineId(FrozenShurikenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ORBIT_PHASE = SynchedEntityData.defineId(FrozenShurikenEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ORBIT_HEIGHT = SynchedEntityData.defineId(FrozenShurikenEntity.class, EntityDataSerializers.FLOAT);
    static final double ORBIT_RADIUS = 4.2, ORBIT_SPEED = 0.18, SPEED = 1.6;
    static final int SLOWNESS_TICKS = 100, FIRE_SECONDS = 5;
    public static final int TRAIL_LENGTH = 8;
    /** Client only: recent flight positions, newest first, for the frost trail. */
    public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private UUID owner;
    private float damage = 75;

    public FrozenShurikenEntity(EntityType<? extends FrozenShurikenEntity> type, Level level) { super(type, level); setNoGravity(true); }
    void setOwner(VankyuEntity vankyu, float damage) { owner = vankyu.getUUID(); this.damage = damage; }
    public boolean isStaged() { return entityData.get(STAGED); }
    void orbit(VankyuEntity center, double phase, double height) {
        entityData.set(ORBIT_CENTER, center.getId()); entityData.set(ORBIT_PHASE, (float) phase); entityData.set(ORBIT_HEIGHT, (float) height);
        updateOrbit();
    }
    private void updateOrbit() {
        Entity center = level().getEntity(entityData.get(ORBIT_CENTER));
        if (!(center instanceof VankyuEntity) && owner != null && level() instanceof ServerLevel server && server.getEntity(owner) instanceof VankyuEntity vankyu) {
            center = vankyu; entityData.set(ORBIT_CENTER, vankyu.getId());   // ids change after a reload
        }
        if (!(center instanceof VankyuEntity)) return;
        double angle = entityData.get(ORBIT_PHASE) + level().getGameTime() * ORBIT_SPEED;
        double bob = Math.sin(angle * 2) * 0.2;
        setPos(center.getX() + Math.cos(angle) * ORBIT_RADIUS, center.getY() + entityData.get(ORBIT_HEIGHT) + bob, center.getZ() + Math.sin(angle) * ORBIT_RADIUS);
    }
    void launch(Vec3 direction) {
        entityData.set(STAGED, false); setDeltaMovement(direction.normalize().scale(SPEED)); hurtMarked = true;
        playSound(SoundEvents.TRIDENT_THROW.value(), 2, 0.5F);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STAGED, true); builder.define(ORBIT_CENTER, -1); builder.define(ORBIT_PHASE, 0F); builder.define(ORBIT_HEIGHT, 4.5F);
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
        if (isStaged()) { if ((caster == null || !caster.isAlive()) && tickCount > 100) discard(); return; }
        Vec3 start = position(), end = start.add(getDeltaMovement());
        var blockHit = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();
        LivingEntity nearest = null; double distance = Double.MAX_VALUE;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(1), entity -> canHit(caster, entity))) {
            var body = victim.getBoundingBox().inflate(0.6);   // a wide star: it catches anything within its spinning blades
            var contact = body.contains(start) ? java.util.Optional.of(start) : body.clip(start, end);
            if (contact.isPresent() && contact.get().distanceToSqr(start) < distance) { nearest = victim; distance = contact.get().distanceToSqr(start); }
        }
        setPos(end);
        if (nearest != null) {
            nearest.invulnerableTime = 0;
            if (nearest.hurt(damageSources().thrown(this, caster), damage)) {
                nearest.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWNESS_TICKS, 2), caster);
                nearest.igniteForSeconds(FIRE_SECONDS);
            }
            shatter(server); discard();
        } else if (blockHit.getType() != HitResult.Type.MISS || tickCount > 200) { shatter(server); discard(); }
    }
    private boolean canHit(Entity caster, LivingEntity entity) {
        if (!entity.isAlive() || entity instanceof VankyuEntity) return false;
        if (caster instanceof Mob boss) return BossTargeting.validVictim(boss, entity);
        return !(entity instanceof Player player) || !player.isCreative() && !player.isSpectator();
    }
    private void shatter(ServerLevel server) {
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.08);
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 10, 0.4, 0.4, 0.4, 0.04);
        playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.6F);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (owner != null) tag.putUUID("Owner", owner); tag.putFloat("Damage", damage); tag.putBoolean("Staged", isStaged()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner"); damage = tag.getFloat("Damage"); entityData.set(STAGED, tag.getBoolean("Staged")); }
}
