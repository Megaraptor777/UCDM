package net.megonha.ucdm.entity;

import java.util.UUID;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What a skill of a boss leaves in the world for a while. It is never saved, and it does not outlive the one who cast it. */
public abstract class BossSpellEntity<C extends Mob> extends Entity implements Owned {
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(BossSpellEntity.class, EntityDataSerializers.INT);
    @Nullable protected C caster;
    protected BossSpellEntity(EntityType<?> type, Level level) { super(type, level); setNoGravity(true); noPhysics = true; }

    /** Makes one, his own, for that many ticks. */
    @Nullable static <C extends Mob, T extends BossSpellEntity<C>> T conjure(ServerLevel server, EntityType<T> type, C caster, Vec3 at, int life) {
        T spell = type.create(server); if (spell == null) return null;
        spell.caster = caster; spell.live(life); spell.moveTo(at.x, at.y, at.z, 0, 0);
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
    /** What it does each tick, on the server, while its caster lives. */
    protected abstract void act(ServerLevel server);
    /** And what it does on each client. */
    protected void show() { }
    protected abstract boolean prey(LivingEntity victim);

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
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
