package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Royal Saurophaganax's projectiles. A fireball (Bolas de Fogo) flies straight and fast: 35 damage to what it hits,
 * then it explodes. A magma ball (Chuva de Magma) falls out of the sky: 400 damage to everything where it lands, an
 * explosion, and its burning debris leaves magma blocks and fire scattered around the crater.
 */
public class SaurophaganaxFireballEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> MAGMA = SynchedEntityData.defineId(SaurophaganaxFireballEntity.class, EntityDataSerializers.BOOLEAN);
    static final double GRAVITY = 0.07, MAGMA_RADIUS = 3.5;
    static final float FIREBALL_POWER = 2.5F, MAGMA_POWER = 3.5F;
    private int life;

    public SaurophaganaxFireballEntity(EntityType<? extends SaurophaganaxFireballEntity> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(MAGMA, false); }
    void setup(Entity owner, boolean magma, Vec3 velocity) { setOwner(owner); entityData.set(MAGMA, magma); setDeltaMovement(velocity); }
    public boolean isMagma() { return entityData.get(MAGMA); }

    @Override public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement();
        if (level().isClientSide) {   // a trail of fire (and, for the magma, dripping lava and smoke)
            level().addParticle(ParticleTypes.FLAME, getRandomX(0.5), getRandomY(), getRandomZ(0.5), -velocity.x * 0.1, -velocity.y * 0.1, -velocity.z * 0.1);
            if (isMagma()) {
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 0, 0.05, 0);
                if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.DRIPPING_LAVA, getRandomX(0.6), getY(), getRandomZ(0.6), 0, 0, 0);
            } else if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 0, 0.02, 0);
        } else {
            if (++life > 200) { impact((ServerLevel) level(), null); return; }
            if (isMagma() && life == 2) playSound(UCDM.SAUROPHAGANAX_MAGMA_FALL.get(), 3, 0.9F + random.nextFloat() * 0.2F);
        }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !level().isClientSide) { impact((ServerLevel) level(), hit instanceof EntityHitResult entity ? entity.getEntity() : null); return; }
        setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
        setDeltaMovement(isMagma() ? velocity.add(0, -GRAVITY, 0) : velocity);
    }
    @Override protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || entity instanceof SaurophaganaxFireballEntity || entity instanceof ScorchingSunEntity) return false;
        return !(getOwner() instanceof LivingEntity owner && entity instanceof LivingEntity living && (living == owner || DryoskelRules.allied(owner, living)));
    }
    private boolean validVictim(LivingEntity victim) {
        Entity owner = getOwner();
        return victim != owner && victim.isAlive() && (!(owner instanceof Mob mob) || BossTargeting.validVictim(mob, victim));
    }
    void impact(ServerLevel server, Entity struck) {
        if (isRemoved()) return;
        Entity owner = getOwner();
        LivingEntity attacker = owner instanceof LivingEntity living ? living : null;
        if (isMagma()) {
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(MAGMA_RADIUS + 1),
                    e -> validVictim(e) && e.distanceToSqr(this) <= Math.pow(MAGMA_RADIUS + e.getBbWidth(), 2))) {
                victim.invulnerableTime = 0;
                if (victim.hurt(damageSources().mobProjectile(this, attacker), SaurophaganaxEntity.magmaDamage())) victim.igniteForSeconds(6);
            }
            server.explode(owner, getX(), getY(), getZ(), MAGMA_POWER, true, Level.ExplosionInteraction.MOB);
            debris(server);
            server.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 30, 1.5, 0.5, 1.5, 0.5);
            playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 4, 0.9F + random.nextFloat() * 0.2F);
        } else {
            if (struck instanceof LivingEntity victim && validVictim(victim)) {
                victim.invulnerableTime = 0;
                if (victim.hurt(damageSources().mobProjectile(this, attacker), SaurophaganaxEntity.fireballDamage())) victim.igniteForSeconds(5);
            }
            server.explode(owner, getX(), getY(), getZ(), FIREBALL_POWER, true, Level.ExplosionInteraction.MOB);
        }
        discard();
    }
    /** Burning debris: magma blocks set into the ground and patches of fire scattered within 5 blocks of the impact. */
    int debris(ServerLevel server) {
        int placed = 0;
        BlockPos middle = blockPosition();
        for (int i = 0; i < 14; i++) {
            BlockPos column = middle.offset(random.nextInt(11) - 5, 3, random.nextInt(11) - 5);
            for (int dy = 0; dy < 8; dy++) {
                BlockPos pos = column.below(dy), below = pos.below();
                if (!server.getBlockState(pos).isAir() || !server.hasChunkAt(below)) continue;
                BlockState ground = server.getBlockState(below);
                if (ground.isAir()) continue;
                if (random.nextBoolean() && server.getBlockEntity(below) == null && ElectroniteEntity.breakable(server, below, ground) && ground.isCollisionShapeFullBlock(server, below)) {
                    server.setBlockAndUpdate(below, Blocks.MAGMA_BLOCK.defaultBlockState()); placed++;
                } else if (BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) { server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos)); placed++; }
                break;
            }
        }
        return placed;
    }
    @Override public boolean isOnFire() { return false; }
    @Override public boolean isNoGravity() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Life", life); tag.putBoolean("Magma", isMagma()); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); life = tag.getInt("Life"); entityData.set(MAGMA, tag.getBoolean("Magma")); }
}
