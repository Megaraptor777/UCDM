package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What a skill of Kakareko leaves in the world for a while: the endless hole, the tar, the eyes in the dark, its dagger and the
 * lights of the nightmare. It is never saved, and it does not outlive the one who cast it.
 */
public abstract class KakarekoSpellEntity extends Entity {
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(KakarekoSpellEntity.class, EntityDataSerializers.INT);
    @Nullable protected KakarekoEntity caster;
    protected KakarekoSpellEntity(EntityType<?> type, Level level) { super(type, level); noPhysics = true; }

    /** Makes one, its own, for that many ticks. */
    static <T extends KakarekoSpellEntity> T cast(EntityType<T> type, KakarekoEntity kakareko, Vec3 at, float yaw, int life) {
        T spell = type.create(kakareko.level());
        if (spell == null) return null;
        spell.caster = kakareko; spell.live(life);
        spell.moveTo(at.x, at.y, at.z, yaw, 0);
        return spell;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LIFE, 40); }
    public int life() { return entityData.get(LIFE); }
    protected void live(int ticks) { entityData.set(LIFE, ticks); }
    /** How far it is into its last so many ticks, 0 to 1. */
    public float fading(float partial, int over) { return Math.clamp(1 - (life() - tickCount - partial) / over, 0, 1); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= life()) { discard(); return; }
        if (caster == null || caster.isRemoved() || !caster.isAlive()) { if (life() > tickCount + 8) live(tickCount + 8); return; }
        act(server);
    }
    /** What it does each tick, on the server, while Kakareko lives. */
    protected abstract void act(ServerLevel server);
    protected boolean prey(LivingEntity victim) { return caster != null && caster.prey(victim); }
    /** Hurts them as much as that skill says, more inside the nightmare. */
    protected boolean wound(LivingEntity victim, String skill) { return victim.hurt(damageSources().mobAttack(caster), KakarekoEntity.skill(skill) * caster.power()); }

    /** How high the ground is at that place, from its own feet (for what lies on the ground). */
    public double ground(double x, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy >= -2; dy--) {
            pos.set(x, getY() + dy, z);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty()) return dy == 1 ? 0 : pos.getY() + shape.max(Direction.Axis.Y) - getY();
        }
        return 0;
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
