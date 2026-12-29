package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A Giga Lurker's venom on the ground, whether it spat it, bled it or somebody threw a flask of it: for eight seconds it burns and
 * poisons whoever steps in it, whoever put it there too, but for the Giga Lurkers. It is not saved.
 */
public class VenomPoolEntity extends Entity {
    static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.34F, 0.64F, 0.08F), 2);
    public static final int LIFE = 160;
    public static final double RADIUS = 3.2;
    public static final float DAMAGE = 2;
    @Nullable private LivingEntity owner;

    public VenomPoolEntity(EntityType<? extends VenomPoolEntity> type, Level level) { super(type, level); noPhysics = true; }
    /** On the ground under that point, at most eight blocks below it; none over water or a chasm. */
    @Nullable public static VenomPoolEntity spill(ServerLevel level, Vec3 at, @Nullable LivingEntity owner) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int down = 0; down <= 8; down++) {
            pos.set(at.x, at.y + 0.3 - down, at.z);
            if (!level.getFluidState(pos).isEmpty()) return null;
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            VenomPoolEntity pool = new VenomPoolEntity(MonsterUpdate4.VENOM_POOL.get(), level); pool.setPos(at.x, pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z); pool.owner = owner;
            level.addFreshEntity(pool); return pool;
        }
        return null;
    }
    /** Drops of it, flying all around. */
    static void splash(ServerLevel level, Vec3 at, double wide) {
        level.sendParticles(VENOM, at.x, at.y + 0.3, at.z, 90, wide * 0.6, 0.6, wide * 0.6, 0.1);
        level.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y + 0.3, at.z, 50, wide * 0.4, 0.4, wide * 0.4, 0.3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    /** How far it has spread, 0 to 1: it splashes out at once, and dries up at the end. */
    public float spread(float partial) { float t = tickCount + partial; return Math.min(1, Math.min((t + 1) / 6, Math.max(0, LIFE - t) / 24)); }

    @Override public void tick() {
        super.tick();
        double r = RADIUS * spread(0);
        if (level().isClientSide) {
            if (random.nextInt(2) == 0) { double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * r; level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.ITEM_SLIME : VENOM, getX() + Math.cos(a) * d, getY() + 0.1, getZ() + Math.sin(a) * d, 0, 0.08, 0); }
            return;
        }
        if (tickCount >= LIFE) { discard(); return; }
        if (tickCount % 10 != 5) return;
        DamageSource venom = damageSources().indirectMagic(this, owner);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.1, 0.5, 0.1), e -> e.isAlive() && !(e instanceof GigaLurkerEntity) && e.getY() < getY() + 0.7)) {
            double near = r + victim.getBbWidth() / 2;
            if (victim.position().subtract(position()).horizontalDistanceSqr() >= near * near) continue;
            int spared = victim.invulnerableTime; victim.invulnerableTime = 0;   // it neither waits for other blows nor stands in their way
            if (victim.hurt(venom, DAMAGE)) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), owner);
            victim.invulnerableTime = spared;
        }
    }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
