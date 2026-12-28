package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A spike of black blood bursting out of a floor, wall or ceiling along {@code direction}: it shoots out in a few
 * ticks after a short delay (impaling whatever stands in its line), stands dripping, then melts back into its pool.
 */
public class BloodSpikeEntity extends Entity implements Owned {
    @Override public UUID bossId() { return owner; }
    private static final EntityDataAccessor<Integer> DIRECTION = SynchedEntityData.defineId(BloodSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(BloodSpikeEntity.class, EntityDataSerializers.INT);
    public static final int RISE = 4, STAND = 26, SINK = 10;
    public static final float LENGTH = 4.5F;
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(BloodSpikeEntity.class, EntityDataSerializers.FLOAT);
    private UUID owner;
    /** Whoever a spike of the same cast has already hurt: the others spare them. */
    private java.util.Set<UUID> spared = new java.util.HashSet<>();
    private float damage = 90;

    public BloodSpikeEntity(EntityType<? extends BloodSpikeEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(DIRECTION, Direction.UP.ordinal()); builder.define(DELAY, 0); builder.define(SIZE, 1F); }
    public void setup(LivingEntity caster, Direction direction, int delay, float damage) {
        owner = caster.getUUID(); entityData.set(DIRECTION, direction.ordinal()); entityData.set(DELAY, delay); this.damage = damage;
    }
    void size(float size) { entityData.set(SIZE, size); }
    void together(java.util.Set<UUID> spared) { this.spared = spared; }
    public float size() { return entityData.get(SIZE); }
    public Direction direction() { return Direction.values()[entityData.get(DIRECTION)]; }
    public int delay() { return entityData.get(DELAY); }
    public int lifetime() { return delay() + RISE + STAND + SINK; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime()) { discard(); return; }
        if (tickCount == delay() + RISE && server.getEntity(owner) instanceof net.minecraft.world.entity.Mob caster && caster instanceof BloodCaster blood) {
            Vec3 axis = Vec3.atLowerCornerOf(direction().getNormal()), tip = position().add(axis.scale(LENGTH * size()));
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), tip).inflate(0.6 * size()), e -> BossTargeting.validVictim(caster, e))) {
                if (!spared.add(victim.getUUID())) continue;
                victim.invulnerableTime = 0;
                blood.harm(victim, damage);
                victim.setDeltaMovement(victim.getDeltaMovement().add(axis.scale(0.6 * size()))); victim.hurtMarked = true;
            }
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY(), getZ(), 20, 0.4, 0.4, 0.4, 0.2);
            server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, tip.x, tip.y, tip.z, 3, 0.2, 0.2, 0.2, 0.1);
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
