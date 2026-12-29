package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** What a Giga Lurker spits: a ball of venom as big as a player is wide and tall, that bursts on whatever it hits, over all who are around, and leaves a pool. */
public class VenomBallEntity extends ThrowableProjectile {
    public static final double RADIUS = 3.5;
    static final float SPEED = 1.35F;
    static final double GRAVITY = 0.035;

    public VenomBallEntity(EntityType<? extends VenomBallEntity> type, Level level) { super(type, level); }
    VenomBallEntity(Level level, LivingEntity owner) { this(MonsterUpdate4.VENOM_BALL.get(), level); setOwner(owner); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected double getDefaultGravity() { return GRAVITY; }
    /** Thrown so that it falls right there, that far from it. */
    void lob(Vec3 way) {
        double ticks = Math.max(1, way.length() / SPEED), slowed = (1 - Math.pow(0.99, ticks)) / 0.01;   // the air stops a hundredth of it each tick
        setDeltaMovement(way.x / slowed, (way.y + GRAVITY * ticks * ticks * 0.5) / slowed, way.z / slowed); hasImpulse = true;
    }
    @Override protected boolean canHitEntity(Entity target) {
        if (target instanceof PartEntity<?> part) target = part.getParent();
        return !(target instanceof GigaLurkerEntity) && target != getOwner() && target.canBeHitByProjectile();
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) level().addParticle(i == 0 ? ParticleTypes.ITEM_SLIME : VenomPoolEntity.VENOM, getRandomX(0.45), getRandomY(), getRandomZ(0.45), 0, -0.03, 0);
        } else if (tickCount > 120) discard();
    }
    /** Whether blocks stand between that and all of it: its middle, its head and its feet. */
    private boolean sheltered(Vec3 from, LivingEntity victim) {
        for (double part : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * part, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return false;
        return true;
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        Vec3 at = result.getLocation().subtract(getDeltaMovement().normalize().scale(0.2)); LivingEntity owner = getOwner() instanceof LivingEntity living ? living : null;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(at.subtract(position())).inflate(RADIUS), e -> e.isAlive() && !(e instanceof GigaLurkerEntity) && !e.isSpectator() && e.getBoundingBox().distanceToSqr(at) <= RADIUS * RADIUS && !sheltered(at.add(0, 0.3, 0), e))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobProjectile(this, owner), GigaLurkerEntity.SPIT_DAMAGE) && !(victim instanceof Player p && p.isCreative())) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 2), owner);
        }
        server.playSound(null, at.x, at.y, at.z, UCDM.VENOM_BURST.get(), SoundSource.HOSTILE, 2.4F, 0.95F + random.nextFloat() * 0.1F);
        VenomPoolEntity.splash(server, at, 1.6);
        VenomPoolEntity.spill(server, at, owner);
        discard();
    }
}
