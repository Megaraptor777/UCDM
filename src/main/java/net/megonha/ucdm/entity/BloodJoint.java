package net.megonha.ucdm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** One stretch of a tentacle or of a thread of blood that can be struck. */
final class BloodJoint extends PartEntity<Entity> {
    private static final EntityDimensions SIZE = EntityDimensions.scalable(0.8F, 0.8F);
    BloodJoint(Entity owner) { super(owner); noPhysics = true; refreshDimensions(); }
    void put(Vec3 at) { xo = xOld = getX(); yo = yOld = getY(); zo = zOld = getZ(); setPos(at.x, at.y - 0.4, at.z); }
    @Override public EntityType<?> getType() { return EntityType.MARKER; }
    @Override public EntityDimensions getDimensions(Pose pose) { return SIZE; }
    @Override public boolean isPickable() { return !getParent().isRemoved(); }
    @Override public boolean is(Entity entity) { return this == entity || getParent() == entity; }
    @Override public boolean hurt(DamageSource source, float amount) { return getParent().hurt(source, amount); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
