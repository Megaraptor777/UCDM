package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What a skill of Rocket Tyrant leaves in the world for a while: the hands of a grave, a rib of his bone wall, his
 * negative orb and his negative pulse. It is never saved, and it does not outlive him.
 */
public abstract class RocketSpellEntity extends Entity {
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(RocketSpellEntity.class, EntityDataSerializers.INT);
    @Nullable protected RocketTyrantEntity caster;
    protected RocketSpellEntity(EntityType<?> type, Level level) { super(type, level); noPhysics = true; }

    /** Puts one in the world, his, for that many ticks. */
    static <T extends RocketSpellEntity> T cast(EntityType<T> type, RocketTyrantEntity rocket, Vec3 at, float yaw, int life) {
        T spell = type.create(rocket.level());
        if (spell == null) return null;
        spell.caster = rocket; spell.live(life);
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
    /** What it does each tick, on the server, while he lives. */
    protected abstract void act(ServerLevel server);
    /** Whether this creature is on his side. */
    protected boolean his(@Nullable Entity entity) { return entity != null && (entity == caster || caster != null && entity instanceof Mob mob && DryoskelRules.serves(mob, caster)); }
    /** Whether his skills may touch it. */
    protected boolean prey(LivingEntity victim) { return caster != null && caster.prey(victim); }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
