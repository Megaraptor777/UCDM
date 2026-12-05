package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Jumpy Lurker: the smaller, bouncier cousin of the Grim Lurker, out on plains and meadows at night. It climbs walls,
 * spits venom, poisons with each bite and crouches to take enormous leaps at its prey. Immune to poison and falls.
 */
public class JumpyLurkerEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CROUCHING = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final byte SPIT_EVENT = 62;
    static final int SPIT_COOLDOWN = 70, SPIT_WINDUP = 10, LEAP_COOLDOWN = 60, LEAP_CROUCH = 8;
    public final AnimationState spitAnimation = new AnimationState();
    private int spitCooldown = 30, leapCooldown = 20, wallTicks, freeTicks;
    private boolean leaping;
    /** Client: eased weights of the climbing, airborne and crouching poses. */
    public float climbBlend, climbBlendO, airBlend, airBlendO, crouch, crouchO;

    public JumpyLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 12; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.47).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CLIMBING, false); builder.define(CROUCHING, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LeapGoal());
        goalSelector.addGoal(2, new SpitGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (horizontalCollision) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true);
            else if (freeTicks >= 6) entityData.set(CLIMBING, false);
            if (spitCooldown > 0) spitCooldown--;
            if (leapCooldown > 0) leapCooldown--;
            // Landing from a leap kicks up dust.
            if (leaping && onGround() && level() instanceof ServerLevel server) {
                leaping = false;
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.1, getZ(), 20, 0.5, 0.05, 0.5, 0.1);
                playSound(SoundEvents.SPIDER_STEP, 1.2F, 0.8F);
            }
        } else {
            climbBlendO = climbBlend; airBlendO = airBlend; crouchO = crouch;
            climbBlend = Mth.approach(climbBlend, isClimbing() ? 1 : 0, 0.15F);
            airBlend = Mth.approach(airBlend, !onGround() && !isClimbing() && !isInWater() ? 1 : 0, 0.2F);
            crouch = Mth.approach(crouch, entityData.get(CROUCHING) ? 1 : 0, 0.25F);
        }
    }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    void spit(LivingEntity target) {
        PoisonSpitEntity spit = new PoisonSpitEntity(level(), this);
        Vec3 mouth = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(1.2)).add(0, 1.4, 0);
        spit.setPos(mouth);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        spit.shoot(aim.x, aim.y + 0.0051 * flat * flat, aim.z, 1.4F, 2);
        level().addFreshEntity(spit);
        playSound(SoundEvents.LLAMA_SPIT, 1.2F, 1.2F);
    }
    /** An arcing leap at the target, strong enough to clear walls; the landing is harmless to it. */
    public void leapAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position());
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        double speed = Math.min(1.7, 0.3 + flat * 0.1);
        setDeltaMovement(to.x / Math.max(flat, 0.01) * speed, 0.75 + Math.min(0.4, Math.max(0, to.y) * 0.1), to.z / Math.max(flat, 0.01) * speed);
        hasImpulse = true; leaping = true;
        setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90); yBodyRot = getYRot();
        if (level() instanceof ServerLevel server)
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.1, getZ(), 16, 0.4, 0.05, 0.4, 0.1);
        playSound(UCDM.JUMPY_LURKER_BOING.get(), 1.2F, 0.95F + random.nextFloat() * 0.1F);
    }
    @Override public void handleEntityEvent(byte id) { if (id == SPIT_EVENT) spitAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** Crouches for a moment, then leaps at prey 4 to 16 blocks away. */
    class LeapGoal extends Goal {
        private int ticks;
        LeapGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || leapCooldown > 0 || !onGround() || isClimbing()) return false;
            double distance = distanceTo(target);
            return distance >= 4 && distance <= 16 && hasLineOfSight(target) && random.nextInt(4) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks <= LEAP_CROUCH && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; getNavigation().stop(); entityData.set(CROUCHING, true); }
        @Override public void stop() { entityData.set(CROUCHING, false); leapCooldown = LEAP_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget(); if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (++ticks == LEAP_CROUCH) { entityData.set(CROUCHING, false); leapAt(target); }
        }
    }

    /** Rears back and spits venom at prey 5 to 16 blocks away. */
    class SpitGoal extends Goal {
        private int ticks;
        SpitGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || spitCooldown > 0 || isClimbing() || !onGround()) return false;
            double distance = distanceTo(target);
            return distance >= 5 && distance <= 16 && hasLineOfSight(target) && random.nextInt(3) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks < SPIT_WINDUP + 6 && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; getNavigation().stop(); level().broadcastEntityEvent(JumpyLurkerEntity.this, SPIT_EVENT); }
        @Override public void stop() { spitCooldown = SPIT_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget(); if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (++ticks == SPIT_WINDUP) spit(target);
        }
    }

    public static boolean canSpawn(EntityType<JumpyLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(GrimLurkerEntity.BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.3F, 1.2F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.25F; }
}
