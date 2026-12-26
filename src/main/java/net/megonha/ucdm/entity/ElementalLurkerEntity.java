package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Fire Lurker and the Ice Lurker: cousins of the Grim Lurker that climb walls like it and, instead of spitting
 * venom, breathe: a cone of freezing air from the mouth, puffed every two ticks, that ignores invulnerability frames, stops
 * at walls and never touches their own kind. A breath lasts 2 seconds. The Fire Lurker, whose two heads fight each on its
 * own, has its own way of doing it all.
 */
public abstract class ElementalLurkerEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(ElementalLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Which heads are breathing: bit 0 the first, bit 1 the second (0: none). */
    private static final EntityDataAccessor<Integer> BREATHING = SynchedEntityData.defineId(ElementalLurkerEntity.class, EntityDataSerializers.INT);
    public static final int BREATH_TICKS = 40, BREATH_COOLDOWN = 90;
    public static final double BREATH_RANGE = 7;
    private int breathCooldown = 40, breathTicks, wallTicks, freeTicks;
    /** Client: 0..1 weight of the climbing pose, eased. */
    public float climbBlend, climbBlendO;

    protected ElementalLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 30; }

    protected abstract Breath.Kind kind();
    protected abstract float breathDamage();
    /** How many heads it has (each can breathe on its own). */
    protected int heads() { return 1; }
    /** Where head {@code index}'s mouth is, from its feet: sideways (right), up, ahead. */
    protected abstract Vec3 mouth(int index);
    protected boolean kin(LivingEntity entity) { return entity.getType() == getType(); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CLIMBING, false); builder.define(BREATHING, 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        fightGoals();
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** How it goes after its prey (priorities 2 to 4). */
    protected void fightGoals() {
        goalSelector.addGoal(2, new BreathGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (horizontalCollision) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true);
            else if (freeTicks >= 6) entityData.set(CLIMBING, false);
            if (breathCooldown > 0) breathCooldown--;
        } else {
            climbBlendO = climbBlend;
            climbBlend = net.minecraft.util.Mth.approach(climbBlend, isClimbing() ? 1 : 0, 0.15F);
        }
    }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }
    /** Whether head {@code index} is breathing right now. */
    public boolean breathing(int index) { return (entityData.get(BREATHING) & (1 << index)) != 0; }
    public void breathe(int mask) { entityData.set(BREATHING, mask); breathTicks = 0; }

    /** A puff from every breathing head toward the target (used by the goal every 2 ticks; public for the tests). */
    public int puff(LivingEntity target) {
        int hit = 0;
        for (int i = 0; i < heads(); i++) {
            if (!breathing(i)) continue;
            Vec3 mouth = worldMouth(i);
            Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth) : Vec3.directionFromRotation(getXRot(), yHeadRot);
            hit += Breath.puff(this, mouth, aim, BREATH_RANGE, breathDamage(), kind(), this::kin, false);
        }
        return hit;
    }
    public Vec3 worldMouth(int index) {
        Vec3 m = mouth(index);
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(ahead.scale(m.z)).add(right.scale(m.x)).add(0, m.y, 0);
    }

    /** Stops, rears up and breathes on prey 3 to 8 blocks away and in sight: one head, the other, or both at once. */
    class BreathGoal extends Goal {
        BreathGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || breathCooldown > 0 || isClimbing()) return false;
            double distance = distanceTo(target);
            return distance >= 2 && distance <= BREATH_RANGE + 1 && hasLineOfSight(target) && random.nextInt(3) == 0;
        }
        @Override public boolean canContinueToUse() { return breathTicks < BREATH_TICKS && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() {
            int mask = heads() == 1 ? 1 : 1 + random.nextInt(3);   // 1: first head, 2: second, 3: both
            breathe(mask);
            getNavigation().stop();
            playSound(kind() == Breath.Kind.FIRE ? SoundEvents.BLAZE_SHOOT : SoundEvents.POWDER_SNOW_STEP, 1.6F, 0.6F);
            if (kind() == Breath.Kind.FIRE) playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.7F);
            else playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.2F, 0.5F);
        }
        @Override public void stop() { breathe(0); breathCooldown = BREATH_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (++breathTicks % 2 == 0) puff(target);
        }
    }

    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!(state.getBlock() instanceof net.minecraft.world.level.block.WebBlock)) super.makeStuckInBlock(state, motion); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }

    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.4F, 0.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.55F; }
    @Override protected float getSoundVolume() { return 1.3F; }
}
