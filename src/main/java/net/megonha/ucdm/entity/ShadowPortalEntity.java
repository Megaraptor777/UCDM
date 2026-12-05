package net.megonha.ucdm.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A shadow portal: a black pool flat on the ground, rimmed with purple and white, that Rocket Tyrant sinks into and
 * rises from. It opens, lasts a moment and closes again; it does nothing by itself.
 */
public class ShadowPortalEntity extends Entity {
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(ShadowPortalEntity.class, EntityDataSerializers.INT);
    public ShadowPortalEntity(EntityType<?> type, Level level) { super(type, level); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LIFE, 40); }
    public int life() { return entityData.get(LIFE); }

    static ShadowPortalEntity open(ServerLevel server, Vec3 at, int life) {
        var portal = BossUpdate.SHADOW_PORTAL.get().create(server);
        if (portal == null) return null;
        portal.entityData.set(LIFE, life);
        portal.moveTo(at.x, at.y + 0.02, at.z);
        server.addFreshEntity(portal);
        return portal;
    }
    /** How open it is, 0 to 1: it opens over the first 6 ticks and closes over the last 8. */
    public float openness(float partial) {
        float age = tickCount + partial, life = life();
        return Math.max(0, Math.min(1, Math.min(age / 6F, (life - age) / 8F)));
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.REVERSE_PORTAL, getX() + random.nextGaussian() * 0.6, getY() + 0.1, getZ() + random.nextGaussian() * 0.6, 0, 0.05, 0);
            return;
        }
        if (tickCount >= life()) discard();
    }
    @Override public boolean isPickable() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { entityData.set(LIFE, Math.max(1, tag.getInt("Life"))); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { tag.putInt("Life", life()); }
}
