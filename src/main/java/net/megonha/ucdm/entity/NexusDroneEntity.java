package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Nexus Drake's combat drone. It circles its target firing a machine gun and a violet beam that ignores invulnerability
 * frames, flies back to the drake to recharge when damaged, and, about to be destroyed, dives at the target and blows
 * itself up. Projectiles cannot hurt it, nor can the drake or the other drones, and it never turns on the drake.
 */
public class NexusDroneEntity extends Monster {
    public static final float SELF_DESTRUCT_HEALTH = 12, RETREAT_HEALTH = 25;
    private static final double RECHARGE_RANGE = 10;
    private UUID owner;
    private int attackCooldown = 30, gunTicks, beamTicks, diveTicks;
    private boolean diving;
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> POWERLESS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(NexusDroneEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    public NexusDroneEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setNoGravity(true); xpReward = 8;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 2).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.FLYING_SPEED, 0.6).add(Attributes.FOLLOW_RANGE, 64);
    }
    @Override protected void registerGoals() { }
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(POWERLESS, false); }
    /** Its drake is gone: no more core to draw on. */
    public boolean isPowerless() { return entityData.get(POWERLESS); }
    public void losePower() { if (!isPowerless()) { entityData.set(POWERLESS, true); gunTicks = 0; diving = false; if (beamTicks > 0) { beamTicks = 0; EnergyBeams.stopSound(this); } playSound(SoundEvents.BEACON_DEACTIVATE, 1.5F, 1.6F); } }

    public void setOwner(NexusDrakeEntity drake) { owner = drake.getUUID(); if (drake.getTarget() != null) setTarget(drake.getTarget()); }
    public UUID ownerId() { return owner; }
    public boolean isDiving() { return diving; }
    NexusDrakeEntity owner(ServerLevel server) {
        return owner != null && server.getEntity(owner) instanceof NexusDrakeEntity drake && drake.isAlive() ? drake : null;
    }
    private float skill(String name) { return Config.NEXUS_DRAKE.skill(name); }
    private Vec3 muzzle() { return position().add(0, 0.15, 0); }

    @Override public void tick() {
        setNoGravity(true);
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() - 0.05, getZ(), 0, -0.05, 0);
            if ((getHealth() <= SELF_DESTRUCT_HEALTH || isPowerless()) && tickCount % 2 == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getY() + 0.3, getRandomZ(0.5), 0, 0.05, 0);
            return;
        }
        if (!isAlive() || isNoAi()) return;
        ServerLevel server = (ServerLevel) level();
        if (!isPowerless() && owner != null && server.getEntity(owner) instanceof NexusDrakeEntity dead && dead.isDeadOrDying()) losePower();
        if (isPowerless()) { windDown(server); return; }
        NexusDrakeEntity drake = owner(server);
        LivingEntity target = pickTarget(server, drake);
        if (drake != null && nearCore(drake) && getHealth() < getMaxHealth() && !diving) recharge(server, drake);
        if (diving || getHealth() <= SELF_DESTRUCT_HEALTH && target != null) { dive(server, target); return; }
        boolean retreating = drake != null && getHealth() < RETREAT_HEALTH;
        fly(retreating ? drake : target, drake, retreating);
        if (target == null || retreating) { gunTicks = 0; beamTicks = 0; return; }
        face(target);
        if (attackCooldown > 0) attackCooldown--;
        if (attackCooldown == 0 && gunTicks == 0 && beamTicks == 0 && hasLineOfSight(target)) {
            if (random.nextFloat() < 0.55) gunTicks = 18; else { beamTicks = 30; EnergyBeams.startSound(this, 1.8F); }
        }
        if (gunTicks > 0) { if (gunTicks % 3 == 0) shoot(server, target); if (--gunTicks == 0) attackCooldown = 30 + random.nextInt(20); }
        if (beamTicks > 0) { beam(server, target); if (--beamTicks == 0) { EnergyBeams.stopSound(this); attackCooldown = 40 + random.nextInt(20); } }
    }
    /** The drake's target first; otherwise whatever it would hunt itself. */
    private LivingEntity pickTarget(ServerLevel server, NexusDrakeEntity drake) {
        if (drake != null && drake.getTarget() != null && BossTargeting.validVictim(this, drake.getTarget())) setTarget(drake.getTarget());
        else if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        LivingEntity target = getTarget();
        if (target != null && (!BossTargeting.validVictim(this, target) || distanceToSqr(target) > 96 * 96)) { setTarget(null); target = null; }
        return target;
    }
    /** Circles the target (or the drake, to recharge) a few blocks up, bobbing gently. */
    private void fly(LivingEntity target, NexusDrakeEntity drake, boolean retreating) {
        Vec3 goal;
        double angle = tickCount * 0.04 + getId() * 1.7;
        if (target != null) {
            double radius = retreating ? 3 : 6 + getId() % 3;
            double height = retreating ? target.getBbHeight() * 0.7 : target.getBbHeight() + 3 + (getId() % 4) * 0.6;
            goal = target.position().add(Math.cos(angle) * radius, height + Math.sin(tickCount * 0.15) * 0.4, Math.sin(angle) * radius);
        } else if (drake != null) goal = drake.position().add(Math.cos(angle) * 4, drake.getBbHeight() + 1, Math.sin(angle) * 4);
        else goal = position().add(0, Math.sin(tickCount * 0.1) * 0.1, 0);
        steer(goal, 0.55);
    }
    private void steer(Vec3 goal, double maxSpeed) {
        Vec3 wanted = goal.subtract(position()).scale(0.12);
        if (wanted.length() > maxSpeed) wanted = wanted.normalize().scale(maxSpeed);
        setDeltaMovement(getDeltaMovement().scale(0.6).add(wanted.scale(0.4)));
    }
    private void face(Entity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private void send(ServerLevel server, int kind, Entity target, Vec3 from, Vec3 to, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128,
                new ElectroniteArcPayload(getId(), kind, ElectroniteArcPayload.NONE, target == null ? -1 : target.getId(), from, to, ticks));
    }

    // --- Weapons ---
    void shoot(ServerLevel server, LivingEntity target) {
        Vec3 from = muzzle(), aim = target.position().add(0, target.getBbHeight() * 0.6, 0).add(random.nextGaussian() * 0.3, random.nextGaussian() * 0.3, random.nextGaussian() * 0.3);
        var block = level().clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean clear = block.getType() == HitResult.Type.MISS && target.getBoundingBox().inflate(0.35).clip(from, aim.add(aim.subtract(from).normalize())).isPresent();
        Vec3 end = block.getType() == HitResult.Type.MISS ? aim : block.getLocation();
        if (clear) target.hurt(damageSources().mobAttack(this), skill("drone_gun"));
        send(server, ElectroniteArcPayload.VIOLET_TRACER, null, from, end, 2);
        playSound(UCDM.ELECTRONITE_GUN.get(), 1.2F, 1.7F + random.nextFloat() * 0.2F);
    }
    void beam(ServerLevel server, LivingEntity target) {
        Vec3 from = muzzle(), aim = target.position().add(0, target.getBbHeight() * 0.6, 0);
        var block = level().clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean clear = block.getType() == HitResult.Type.MISS;
        if (clear) {
            EnergyBeams.hit(this, target, from, skill("drone_beam"), 0);
            if (tickCount % 3 == 0) server.sendParticles(NexusDrakeEntity.VIOLET, aim.x, aim.y, aim.z, 2, 0.2, 0.2, 0.2, 0);
        }
        send(server, ElectroniteArcPayload.VIOLET_BEAM, clear ? target : null, from, clear ? aim : block.getLocation(), 2);
    }
    /** Within reach of the drake's core (its centre, not its feet). */
    boolean nearCore(NexusDrakeEntity drake) { return distanceToSqr(drake.position().add(0, drake.getBbHeight() / 2, 0)) <= RECHARGE_RANGE * RECHARGE_RANGE; }
    /** Back near the drake, it draws power from it: a violet thread between them and its plating mending. */
    void recharge(ServerLevel server, NexusDrakeEntity drake) {
        if (tickCount % 10 != 0) return;
        heal(1);
        Vec3 from = drake.position().add(0, drake.getBbHeight() * 0.6, 0), to = position();
        for (int i = 0; i <= 6; i++) { Vec3 p = from.lerp(to, i / 6.0); server.sendParticles(NexusDrakeEntity.VIOLET, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0); }
    }

    // --- Without its drake ---
    /**
     * With Nexus Drake dead the drone runs down: it stops fighting, its rotors falter so it sinks and wobbles, sparks
     * and smoke pour out and it loses 4 health a second until it falls apart (dropping its parts as usual).
     */
    void windDown(ServerLevel server) {
        setTarget(null);
        setDeltaMovement(getDeltaMovement().scale(0.8).add(random.nextGaussian() * 0.02, -0.03, random.nextGaussian() * 0.02));
        setYRot(getYRot() + 6); setYBodyRot(getYRot());
        if (tickCount % 5 == 0) {
            setHealth(Math.max(1, getHealth() - 1));
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.3, getZ(), 1, 0.15, 0.1, 0.15, 0.01);
        }
        if (tickCount % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.8F, 0.5F + getHealth() / getMaxHealth());
        if (getHealth() <= 1) hurt(damageSources().generic(), 10);
    }

    // --- Self-destruct ---
    /** Nearly destroyed: it dives at the target, sparking and beeping, and explodes on contact. */
    private void dive(ServerLevel server, LivingEntity target) {
        if (!diving) { diving = true; diveTicks = 0; playSound(SoundEvents.TNT_PRIMED, 2, 1.6F); }
        diveTicks++;
        if (target != null && target.isAlive()) { face(target); steer(target.position().add(0, target.getBbHeight() * 0.5, 0), 1.1); }
        if (diveTicks % 4 == 0) playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.5F, 2F);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.3, getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        if (target == null || !target.isAlive() || distanceTo(target) < 2.2 || diveTicks > 60 || horizontalCollision || verticalCollision) selfDestruct(server);
    }
    void selfDestruct(ServerLevel server) {
        Vec3 center = position().add(0, getBbHeight() / 2, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(4),
                e -> e != this && BossTargeting.validVictim(this, e) && e.distanceToSqr(center) <= 16)) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().explosion(this, this), skill("drone_self_destruct"))) {
                Vec3 away = victim.position().subtract(center).normalize();
                victim.setDeltaMovement(victim.getDeltaMovement().add(away.scale(0.8)).add(0, 0.3, 0)); victim.hurtMarked = true;
            }
        }
        server.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 3, 0.5, 0.5, 0.5, 0);
        server.sendParticles(NexusDrakeEntity.VIOLET, center.x, center.y, center.z, 40, 1.2, 1.2, 1.2, 0);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 12, 0.6, 0.6, 0.6, 0.05);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 1.3F);
        if (beamTicks > 0) EnergyBeams.stopSound(this);
        discard();
    }

    // --- Damage and immunities ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypeTags.IS_PROJECTILE) || NexusDrakeEntity.ownSkill(source) || source.is(DamageTypes.FALL)) return false;
        return super.hurt(source, damage);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public boolean hasLineOfSight(Entity target) {
        return level().clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BEE_LOOP_AGGRESSIVE; }
    @Override public int getAmbientSoundInterval() { return 60; }
    @Override protected float getSoundVolume() { return 0.6F; }
    @Override public float getVoicePitch() { return 0.6F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void remove(RemovalReason reason) { if (beamTicks > 0 && reason.shouldDestroy()) EnergyBeams.stopSound(this); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Powerless", isPowerless());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        entityData.set(POWERLESS, tag.getBoolean("Powerless"));
        setNoGravity(true);
    }
}
