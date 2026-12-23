package net.megonha.ucdm.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A ball of mud hurled by the Terrachio: the small one hits for 7.8, the big one for 14.3 and slows its victim for a few
 * seconds. Either bursts into a spatter of mud on whatever it hits; it never hurts another Terrachio.
 */
public class MudBallEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> BIG = SynchedEntityData.defineId(MudBallEntity.class, EntityDataSerializers.BOOLEAN);

    public MudBallEntity(EntityType<? extends MudBallEntity> type, Level level) { super(type, level); }
    public MudBallEntity(Level level, LivingEntity owner, boolean big) {
        super(MonsterUpdate11.MUD_BALL.get(), owner, level);
        entityData.set(BIG, big);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(BIG, false); }
    public boolean isBig() { return entityData.get(BIG); }
    public float damage() { return isBig() ? TerrachioEntity.BIG_MUD : TerrachioEntity.SMALL_MUD; }
    @Override protected double getDefaultGravity() { return 0.04; }

    /** A Terrachio, or the hitbox of its tail. */
    private static boolean golem(net.minecraft.world.entity.Entity entity) { return entity instanceof TerrachioEntity || entity instanceof BodyPart part && part.getParent() instanceof TerrachioEntity; }
    @Override protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (golem(hit.getEntity())) return;
        if (hit.getEntity().hurt(damageSources().thrown(this, getOwner()), damage()) && isBig() && hit.getEntity() instanceof LivingEntity victim)
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), getOwner());
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (result instanceof EntityHitResult hit && golem(hit.getEntity())) return;
        if (!level().isClientSide) {
            level().broadcastEntityEvent(this, (byte) 3);
            playSound(SoundEvents.MUD_BREAK, isBig() ? 1.4F : 1, isBig() ? 0.7F : 1.1F);
            discard();
        }
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 3) { super.handleEntityEvent(id); return; }
        BlockParticleOption mud = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState());
        for (int i = 0; i < (isBig() ? 24 : 12); i++)
            level().addParticle(mud, getX(), getY(), getZ(), (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.25, (random.nextDouble() - 0.5) * 0.3);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putBoolean("Big", isBig()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); entityData.set(BIG, tag.getBoolean("Big")); }
}
