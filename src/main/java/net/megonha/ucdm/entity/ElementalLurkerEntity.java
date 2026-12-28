package net.megonha.ucdm.entity;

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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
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
 * venom, breathe fire or ice for 2 seconds, never on their own kind. Here is what they hunt and what they shrug off; how each
 * of them fights is its own.
 */
public abstract class ElementalLurkerEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(ElementalLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int BREATH_TICKS = 40, BREATH_COOLDOWN = 90;
    public static final double BREATH_RANGE = 7;
    private int wallTicks, freeTicks;

    protected ElementalLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 30; }

    protected boolean kin(LivingEntity entity) { return entity.getType() == getType(); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CLIMBING, false); }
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
    protected abstract void fightGoals();
    /** Whether it holds on to the wall without pushing against it. */
    protected boolean clings() { return false; }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (horizontalCollision || clings()) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true);
            else if (freeTicks >= 6) entityData.set(CLIMBING, false);
        }
    }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }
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
