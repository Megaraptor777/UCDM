package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A tentacle of black blood rising from a pool on a floor, wall or ceiling (its root faces {@code normal}). It lashes out
 * to its victim, seizes it (7 damage) and holds it in place for three seconds, then lets go and melts away.
 */
public class BloodTentacleEntity extends Entity {
    private static final EntityDataAccessor<Integer> NORMAL = SynchedEntityData.defineId(BloodTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(BloodTentacleEntity.class, EntityDataSerializers.INT);
    public static final int LATCH = 8, HOLD = 60, REACH = 10;
    private UUID owner;
    private float damage = 7;
    private Vec3 grip;

    public BloodTentacleEntity(EntityType<? extends BloodTentacleEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(NORMAL, Direction.UP.ordinal()); builder.define(TARGET, -1); }
    public void setup(ScathraxEntity caster, LivingEntity target, Direction normal, float damage) {
        owner = caster.getUUID(); entityData.set(TARGET, target.getId()); entityData.set(NORMAL, normal.ordinal()); this.damage = damage;
    }
    public Direction normal() { return Direction.values()[entityData.get(NORMAL)]; }
    public Entity tipTarget() { return level().getEntity(entityData.get(TARGET)); }
    public int lifetime() { return LATCH + HOLD + 10; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime() || !(server.getEntity(owner) instanceof ScathraxEntity caster) || !caster.isAlive()) { discard(); return; }
        if (!(tipTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        if (tickCount == LATCH) {
            if (target.distanceTo(this) > REACH || !BossTargeting.validVictim(caster, target)) { entityData.set(TARGET, -1); return; }
            target.invulnerableTime = 0;
            caster.harm(target, damage);
            grip = target.position();
            playSound(net.megonha.ucdm.UCDM.SCATHRAX_TENTACLE.get(), 2, 0.8F + random.nextFloat() * 0.3F);
        }
        if (tickCount > LATCH && grip != null) {
            if (tickCount > LATCH + HOLD) { entityData.set(TARGET, -1); return; }
            if (target instanceof ServerPlayer player) player.teleportTo(grip.x, grip.y, grip.z); else target.setPos(grip);
            target.setDeltaMovement(Vec3.ZERO); target.fallDistance = 0; target.hurtMarked = true;
            if (tickCount % 5 == 0)
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 4, 0.3, 0.4, 0.3, 0);
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
}
