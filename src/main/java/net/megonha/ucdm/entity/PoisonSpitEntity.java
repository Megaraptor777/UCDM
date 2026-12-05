package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/** A glob of the Grim Lurker's venom: arcs slightly, hurts and poisons whatever it splashes. Drawn only with particles. */
public class PoisonSpitEntity extends ThrowableProjectile {
    private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.35F, 0.85F, 0.2F), 1.3F);
    static final float DAMAGE = 6;
    /** The Giga Lurker spits far bigger globs: more damage and a stronger poison. */
    private float damage = DAMAGE;
    private int poison = 1;

    public PoisonSpitEntity(EntityType<? extends ThrowableProjectile> type, Level level) { super(type, level); }
    public PoisonSpitEntity(Level level, LivingEntity owner) { super(UCDM.POISON_SPIT.get(), owner, level); }

    PoisonSpitEntity strength(float damage, int poison) { this.damage = damage; this.poison = poison; return this; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected double getDefaultGravity() { return 0.02; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 3; i++)
                level().addParticle(VENOM, getRandomX(0.3), getRandomY(), getRandomZ(0.3), 0, 0, 0);
            if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 0, 0, 0);
        } else if (tickCount > 100) discard();
    }

    @Override protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() == getOwner()) return;
        if (hit.getEntity() instanceof LivingEntity victim
                && victim.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity owner ? owner : null), damage))
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 160, poison), getOwner());
    }

    @Override protected void onHit(HitResult result) {
        if (result instanceof EntityHitResult entityHit && entityHit.getEntity() == getOwner()) return;
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(VENOM, getX(), getY(), getZ(), 16, 0.3, 0.3, 0.3, 0);
            server.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.05);
            playSound(SoundEvents.SLIME_SQUISH_SMALL, 1, 0.7F);
            discard();
        }
    }
}
