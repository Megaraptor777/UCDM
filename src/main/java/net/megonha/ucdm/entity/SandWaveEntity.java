package net.megonha.ucdm.entity;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sandstorm: a wave of sand seven blocks wide, in seven columns, that follows the ground. A wall two blocks high stops the columns
 * that meet it, and whoever stands behind it is safe.
 */
public class SandWaveEntity extends PenasydSpellEntity {
    /** One bit for each column that is still running, from its right to its left. */
    private static final EntityDataAccessor<Integer> COLUMNS = SynchedEntityData.defineId(SandWaveEntity.class, EntityDataSerializers.INT);
    public static final int WIDE = 7, HIGH = 5, LASTS = 32; private static final double SPEED = 1.2; private static final int ALL = (1 << WIDE) - 1;
    private final HashSet<LivingEntity> struck = new HashSet<>();
    public SandWaveEntity(EntityType<? extends SandWaveEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(COLUMNS, ALL); }
    public boolean runs(int column) { return (entityData.get(COLUMNS) >> column & 1) != 0; }
    void aim(Vec3 way) { setDeltaMovement(way.multiply(1, 0, 1).normalize().scale(SPEED)); setYRot((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90); yRotO = getYRot(); }

    private boolean solid(double x, double y, double z) { BlockPos pos = BlockPos.containing(x, y, z); return !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty(); }
    @Override protected void act(ServerLevel server) {
        Vec3 motion = getDeltaMovement(), forward = motion.multiply(1, 0, 1).normalize(), side = new Vec3(-forward.z, 0, forward.x), before = position();
        int columns = entityData.get(COLUMNS);
        for (int i = 0; i < WIDE; i++) for (int k = 1; k <= 2 && (columns >> i & 1) != 0; k++) {
            Vec3 at = before.add(side.scale(i - WIDE / 2)).add(motion.scale(k / 2.0));
            if (!solid(at.x, at.y + 0.5, at.z) || !solid(at.x, at.y + 1.5, at.z)) continue;
            columns &= ~(1 << i); sand(server, before.x + side.x * (i - WIDE / 2), before.y + 1.5, before.z + side.z * (i - WIDE / 2), 14, 0.3, 0.8, 0.1);
        }
        if (columns != entityData.get(COLUMNS)) { entityData.set(COLUMNS, columns); server.playSound(null, getX(), getY(), getZ(), SoundEvents.SAND_BREAK, getSoundSource(), 2, 0.7F); }
        if (columns == 0) { discard(); return; }
        Vec3 now = before.add(motion); double floor = ground(now.x, now.z);
        setPos(now.x, before.y + Mth.clamp(floor, -1, 1), now.z);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3), this::prey)) {
            Vec3 offset = victim.position().subtract(position()); double across = offset.dot(side), half = victim.getBbWidth() / 2;
            if (Math.abs(offset.dot(forward)) > 1 + half || offset.y < -victim.getBbHeight() - 0.5 || offset.y > HIGH) continue;
            boolean met = false; for (int i = 0; i < WIDE; i++) met |= (columns >> i & 1) != 0 && Math.abs(across - (i - WIDE / 2)) <= 0.5 + half * 0.6;
            if (met && struck.add(victim) && caster.wound(victim, "sandstorm")) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30));
        }
        sand(server, getX(), getY() + 0.3, getZ(), 10, 2, 0.2, 0.1);
        server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 2, getZ(), 4, 2, 1.5, 2, 0.02);
    }
}
