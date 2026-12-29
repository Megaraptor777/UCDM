package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Negative Orb: a sphere of dark that grows between his hands and then drifts slowly after his prey for five seconds.
 * Strike it, or shoot it, and it flies back at him, hurting him more than it would have hurt them.
 */
public class NegativeOrbEntity extends RocketSpellEntity {
    /** 0 while it grows in his hands, 1 after his prey, 2 on its way back to him. */
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(NegativeOrbEntity.class, EntityDataSerializers.INT);
    public static final int HELD = 0, HUNTING = 1, RETURNED = 2, FLIGHT = 100;
    static final double SPEED = 0.2, BACK = 0.75;
    private Vec3 way = Vec3.ZERO;
    @Nullable private LivingEntity target, striker;
    public NegativeOrbEntity(EntityType<?> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STATE, HELD); }
    public int state() { return entityData.get(STATE); }

    /** It leaves his hands after that prey, towards where they are heading. */
    void release(LivingEntity prey) { release(prey, prey.position()); }
    void release(LivingEntity prey, Vec3 towards) {
        target = prey; entityData.set(STATE, HUNTING); live(tickCount + FLIGHT);
        way = towards.add(0, prey.getBbHeight() / 2, 0).subtract(position()).normalize();
    }
    @Override protected void act(ServerLevel server) {
        if (state() == HELD) {
            if (caster.cast() != RocketTyrantEntity.ORB) { discard(); return; }
            Vec3 at = caster.palms(); setPos(at.x, at.y - getBbHeight() / 2, at.z);
            return;
        }
        Vec3 middle = getBoundingBox().getCenter();
        boolean back = state() == RETURNED;
        LivingEntity goal = back ? caster : target;
        if (goal == null || !goal.isAlive() || goal.level() != level()) { burst(server); return; }
        Vec3 to = goal.getBoundingBox().getCenter().subtract(middle);
        way = back ? to.normalize() : way.scale(0.9).add(to.normalize().scale(0.1)).normalize();   // it turns lazily
        Vec3 next = middle.add(way.scale(back ? Math.min(BACK, to.length()) : SPEED));
        if (level().clip(new ClipContext(middle, next.add(way.scale(0.2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) { burst(server); return; }
        setPos(next.x, next.y - getBbHeight() / 2, next.z);
        if (tickCount % 2 == 0) server.sendParticles(back ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, next.x, next.y, next.z, 2, 0.2, 0.2, 0.2, 0.02);
        if (back) {
            if (!getBoundingBox().inflate(0.2).intersects(caster.getBoundingBox())) return;
            if (!caster.untouchable()) { caster.invulnerableTime = 0; caster.hurt(damageSources().indirectMagic(this, striker), caster.skill("orb_return")); }
            burst(server); return;
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), this::prey)) {
            victim.hurt(damageSources().mobProjectile(this, caster), caster.skill("negative_orb"));
            burst(server); return;
        }
    }
    private void burst(ServerLevel server) {
        Vec3 at = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.08);
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 40, 0.3, 0.3, 0.3, 0.2);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), getSoundSource(), 1.5F, 0.6F);
        discard();
    }
    @Override public boolean isPickable() { return isAlive() && state() == HUNTING; }
    @Override public float getPickRadius() { return 0.35F; }
    /** Any blow or shot that is not from his side sends it back. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || state() != HUNTING || !(source.getEntity() instanceof LivingEntity by) || his(by)) return false;
        striker = by; entityData.set(STATE, RETURNED); live(tickCount + 80);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT, getSoundSource(), 2, 0.6F);
        return true;
    }
}
