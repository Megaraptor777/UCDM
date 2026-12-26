package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The Sukito's ice cube: hits for 5, slows and chills its victim, and shatters into shards. */
public class IceCubeEntity extends ThrowableItemProjectile {
    static final float DAMAGE = 5;

    public IceCubeEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) { super(type, level); }
    public IceCubeEntity(Level level, LivingEntity owner) { super(UCDM.ICE_CUBE.get(), owner, level); }
    @Override protected Item getDefaultItem() { return Items.ICE; }
    @Override protected double getDefaultGravity() { return SukitoEntity.ICE_GRAVITY; }
    /** From here on it is this that is drawn, and no longer what its thrower holds. */
    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) { super.recreateFromPacket(packet); if (getOwner() instanceof SukitoEntity sukito) sukito.thrown = true; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(2) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0, 0);
    }
    @Override protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() == getOwner() || !(hit.getEntity() instanceof LivingEntity victim)) return;
        if (victim.hurt(damageSources().thrown(this, getOwner()), DAMAGE)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), getOwner());
            if (victim.canFreeze()) victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 40, victim.getTicksFrozen() + 80));
        }
    }
    @Override protected void onHit(HitResult result) {
        if (result instanceof EntityHitResult entityHit && entityHit.getEntity() == getOwner()) return;
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            shatter(server, position().add(0, getBbHeight() * 0.5, 0), this);
            discard();
        }
    }
    static void shatter(ServerLevel server, Vec3 at, Entity from) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at.x, at.y, at.z, 16, 0.15, 0.15, 0.15, 0.1);
        from.playSound(SoundEvents.GLASS_BREAK, 0.8F, 1.4F);
    }
}
