package net.megonha.ucdm.ritual;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The visible rainbow of Monochromatic's summoning ({@link RainbowCall}). It carries no logic of its own: on the
 * server it stands halfway between the player it appeared for and the rainbow's foot (so it is always inside loaded,
 * tracked ground) and tells the clients where the foot is, which way the arc rises and when it fades. On the client
 * it follows the local player around (see {@code RainbowRenderer.follow}), so renderers that cull entities by the
 * section they stand in (Sodium) never hide it; the arc itself is drawn from the foot's absolute position. It goes
 * away when its rainbow is spent or expires.
 */
public class RainbowEntity extends Entity {
    private static final EntityDataAccessor<BlockPos> FOOT = SynchedEntityData.defineId(RainbowEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> ARC_YAW = SynchedEntityData.defineId(RainbowEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> UNTIL = SynchedEntityData.defineId(RainbowEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(RainbowEntity.class, EntityDataSerializers.INT);
    // The foot's exact coordinates, on the server (the clients get its block).
    private double footX, footZ;

    public RainbowEntity(EntityType<? extends RainbowEntity> type, Level level) {
        super(type, level);
        noPhysics = true; setNoGravity(true); setInvulnerable(true);
    }

    /** Stands it between {@code fromX, fromZ} (the player) and the foot, at ground height {@code footY}. */
    public void place(double fromX, double fromY, double fromZ, double footX, double footY, double footZ, float yaw, long until, int life) {
        this.footX = footX; this.footZ = footZ;
        moveTo((fromX + footX) / 2, fromY, (fromZ + footZ) / 2, 0, 0);
        entityData.set(FOOT, BlockPos.containing(footX, footY, footZ)); entityData.set(ARC_YAW, yaw);
        entityData.set(UNTIL, until); entityData.set(LIFE, life);
    }

    public double footX() { return entityData.get(FOOT).getX() + 0.5; }
    public double footZ() { return entityData.get(FOOT).getZ() + 0.5; }
    public float footY() { return entityData.get(FOOT).getY(); }
    public float arcYaw() { return entityData.get(ARC_YAW); }
    public long until() { return entityData.get(UNTIL); }
    public int life() { return entityData.get(LIFE); }
    /** Whether this is the picture of the rainbow whose foot is at {@code x, z}. */
    public boolean shows(double x, double z) { return Math.abs(footX - x) < 0.01 && Math.abs(footZ - z) < 0.01; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FOOT, BlockPos.ZERO).define(ARC_YAW, 0F).define(UNTIL, 0L).define(LIFE, 1);
    }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && tickCount % 20 == 0
                && (server.getGameTime() >= until() || RainbowCall.active(server).stream().noneMatch(r -> shows(r.x(), r.z())))) discard();
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return true; }
    @Override public AABB getBoundingBoxForCulling() {
        double x = footX(), z = footZ(), y = footY(), reach = 240;
        return new AABB(x - reach, y - 8, z - reach, x + reach, y + 130, z + reach);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        footX = tag.getDouble("FootX"); footZ = tag.getDouble("FootZ");
        entityData.set(FOOT, BlockPos.containing(footX, tag.getFloat("FootY"), footZ)); entityData.set(ARC_YAW, tag.getFloat("Yaw"));
        entityData.set(UNTIL, tag.getLong("Until")); entityData.set(LIFE, Math.max(1, tag.getInt("Life")));
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("FootX", footX); tag.putDouble("FootZ", footZ); tag.putFloat("FootY", footY());
        tag.putFloat("Yaw", arcYaw()); tag.putLong("Until", until()); tag.putInt("Life", life());
    }
}
