package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * What a skill of Penasyd leaves in the world for a while: his web, the sand that sinks or swells, false gold, spears out of the
 * sky and the storm. It is never saved, and it does not outlive the one who cast it.
 */
public abstract class PenasydSpellEntity extends Entity implements Owned {
    /** Fine gold dust, for what happens right in front of somebody's eyes. */
    static final net.minecraft.core.particles.DustParticleOptions DUST = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.82F, 0.2F), 0.8F);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(PenasydSpellEntity.class, EntityDataSerializers.INT);
    @Nullable protected PenasydEntity caster;
    protected PenasydSpellEntity(EntityType<?> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }

    /** Makes one, his own, for that many ticks. */
    @Nullable static <T extends PenasydSpellEntity> T cast(ServerLevel server, EntityType<T> type, PenasydEntity penasyd, Vec3 at, int life) {
        T spell = type.create(server); if (spell == null) return null;
        spell.caster = penasyd; spell.live(life); spell.moveTo(at.x, at.y, at.z, 0, 0);
        server.addFreshEntity(spell); return spell;
    }
    @Override public UUID bossId() { return caster == null ? null : caster.getUUID(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(LIFE, 40); }
    public int life() { return entityData.get(LIFE); }
    protected void live(int ticks) { entityData.set(LIFE, ticks); }
    /** How far it is into its last so many ticks, 0 to 1. */
    public float fading(float partial, int over) { return Math.clamp(1 - (life() - tickCount - partial) / over, 0, 1); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) { show(); return; }
        if (tickCount >= life()) { discard(); return; }
        if (caster == null || caster.isRemoved() || !caster.isAlive()) { if (life() > tickCount + 8) live(tickCount + 8); return; }
        act(server);
    }
    /** What it does each tick, on the server, while Penasyd lives. */
    protected abstract void act(ServerLevel server);
    /** And what it does on each client. */
    protected void show() { }
    protected boolean prey(LivingEntity victim) { return caster != null && caster.prey(victim); }

    /** How high the ground is at that place, from its own feet (for what lies on the ground). */
    public double ground(double x, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -3; dy--) {
            pos.set(x, getY() + dy, z);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty()) return dy == 2 ? 0 : pos.getY() + shape.max(Direction.Axis.Y) - getY();
        }
        return 0;
    }
    /** Grains of whatever sand he commands. */
    static void sand(ServerLevel server, double x, double y, double z, int amount, double wide, double high, double speed) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), x, y, z, amount, wide, high, wide, speed);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
