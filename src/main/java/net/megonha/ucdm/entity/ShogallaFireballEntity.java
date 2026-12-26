package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shogalla's fireball: it explodes where it hits, 20 damage and fire to everything within 3 blocks (never a Shogalla),
 * and sets flames where it lands. The blast also blows a crater, like a creeper's (power 3), when mob griefing allows;
 * it knocks back everyone but Shogallas.
 */
public class ShogallaFireballEntity extends Fireball {
    public ShogallaFireballEntity(EntityType<? extends ShogallaFireballEntity> type, Level level) { super(type, level); }
    public ShogallaFireballEntity(EntityType<? extends ShogallaFireballEntity> type, LivingEntity owner, Vec3 movement, Level level) { super(type, owner, movement, level); }

    /** The explosion breaks blocks and pushes, but its damage is the fireball's own, and it never pushes a Shogalla. */
    private static final ExplosionDamageCalculator CRATER = new ExplosionDamageCalculator() {
        @Override public boolean shouldDamageEntity(Explosion explosion, Entity entity) { return false; }
        @Override public float getKnockbackMultiplier(Entity entity) { return entity instanceof ShogallaEntity ? 0 : 1; }
    };

    /** It burns on its own: the flat flame the game draws over burning things would cover the ball. */
    @Override public boolean isOnFire() { return false; }
    @Override protected boolean canHitEntity(Entity entity) { return super.canHitEntity(entity) && !(entity instanceof ShogallaEntity); }
    /** The blast, centred where it hit: everything within reach of it (but Shogallas) takes the damage and catches fire. */
    public int explode(Vec3 at) {
        int hit = 0;
        double r = ShogallaEntity.FIREBALL_RADIUS;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
                e -> e.isAlive() && !(e instanceof ShogallaEntity) && e.getBoundingBox().distanceToSqr(at) <= r * r)) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().fireball(this, getOwner()), ShogallaEntity.FIREBALL_DAMAGE)) { victim.igniteForSeconds(5); hit++; }
        }
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30, r / 2, r / 3, r / 2, 0.05);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 12, r / 2, r / 3, r / 2, 0.02);
        }
        // The crater, the knockback, the sound and the big puff: a real explosion that hurts no one (the damage is above).
        level().explode(this, damageSources().fireball(this, getOwner()), CRATER, at.x, at.y, at.z, (float) r, false, Level.ExplosionInteraction.MOB,
                ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
        return hit;
    }
    @Override protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide || !(getOwner() == null || net.neoforged.neoforge.event.EventHooks.canEntityGrief(level(), getOwner()))) return;
        BlockPos pos = result.getBlockPos().relative(result.getDirection());
        if (level().isEmptyBlock(pos)) level().setBlockAndUpdate(pos, BaseFireBlock.getState(level(), pos));
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) { explode(result.getLocation()); discard(); }
    }
}
