package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A giant spike of bone bursting out of the ground under Sageki Kyiozaki's prey: after its delay it shoots up in a few
 * ticks, impaling whoever stands over it (damage and paralysis), stands for two seconds and sinks back into the earth.
 */
public class BoneSpikeEntity extends Entity {
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(BoneSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(BoneSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(BoneSpikeEntity.class, EntityDataSerializers.FLOAT);
    public static final int RISE = 4, STAND = 40, SINK = 10, PARALYSIS = 60;
    private UUID owner;
    private float damage;
    private boolean domainOnly;
    private final Set<UUID> impaled = new HashSet<>();

    public BoneSpikeEntity(EntityType<? extends BoneSpikeEntity> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(DELAY, 0); builder.define(HEIGHT, 6F); builder.define(RADIUS, 0.9F); }
    public void setup(SagekiEntity caster, int delay, float height, float radius, float damage, boolean domainOnly) {
        owner = caster.getUUID(); this.damage = damage; this.domainOnly = domainOnly;
        entityData.set(DELAY, delay); entityData.set(HEIGHT, height); entityData.set(RADIUS, radius);
    }
    public int delay() { return entityData.get(DELAY); }
    public float height() { return entityData.get(HEIGHT); }
    public float radius() { return entityData.get(RADIUS); }
    public int lifetime() { return delay() + RISE + STAND + SINK; }
    /** 0..1: how far the spike stands out of the ground. */
    public float growth(float partial) {
        float t = tickCount + partial - delay();
        if (t <= 0) return 0;
        if (t < RISE) return t / RISE;
        return Math.min(1, Math.max(0, (lifetime() - delay() - t) / SINK));
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime() || !(server.getEntity(owner) instanceof SagekiEntity caster) || !caster.isAlive()) { discard(); return; }
        int t = tickCount - delay();
        if (t < 0 && tickCount % 3 == 0) {   // warning: the ground bubbles where it is about to burst
            BlockState ground = server.getBlockState(blockPosition().below());
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.BONE_BLOCK.defaultBlockState() : ground), getX(), getY() + 0.05, getZ(), 4, radius() * 0.6, 0.02, radius() * 0.6, 0.05);
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.1, getZ(), 2, radius() * 0.5, 0.02, radius() * 0.5, 0.01);
        }
        if (t == 0) {   // the ground cracks first
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(blockPosition().below()).isAir() ? Blocks.BONE_BLOCK.defaultBlockState() : server.getBlockState(blockPosition().below())),
                    getX(), getY() + 0.1, getZ(), 25, radius(), 0.1, radius(), 0.15);
        }
        if (t >= RISE - 1 && t <= RISE + 1) {   // impales whoever stands over it as it shoots up
            double r = radius() + 0.5;
            AABB column = new AABB(getX() - r, getY() - 0.5, getZ() - r, getX() + r, getY() + height(), getZ() + r);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, column, e -> BossTargeting.validVictim(caster, e) && !impaled.contains(e.getUUID())
                    && (!domainOnly || caster.insideDomain(e)))) {
                impaled.add(victim.getUUID());
                victim.invulnerableTime = 0;
                caster.harm(victim, damage);
                Paralysis.apply(victim, PARALYSIS);
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY(0.5), victim.getZ(), 20, 0.3, 0.5, 0.3, 0.15);
            }
            if (t == RISE) {
                playSound(SoundEvents.BONE_BLOCK_BREAK, 2, 0.5F + random.nextFloat() * 0.2F);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), getX(), getY() + height() * 0.5, getZ(), 15, 0.3, height() * 0.3, 0.3, 0.1);
            }
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
}
