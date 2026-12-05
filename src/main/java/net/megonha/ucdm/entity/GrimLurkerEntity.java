package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Grim Lurker: a huge, eight-limbed stalker of plains and meadows at night. It climbs walls like a spider, spits
 * venom from afar, poisons with every bite and shrugs poison off itself.
 */
public class GrimLurkerEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "grim_lurker_biomes"));
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Client: the head rears back and lunges forward when venom is spat. */
    public final AnimationState spitAnimation = new AnimationState();
    private static final byte SPIT_EVENT = 62;
    static final int SPIT_COOLDOWN = 80, SPIT_WINDUP = 12;
    private int spitCooldown = 40, wallTicks, freeTicks;
    /** Client: 0..1 weight of the climbing pose, eased so it never snaps on and off. */
    public float climbBlend, climbBlendO;

    public GrimLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 30; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CLIMBING, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new SpitGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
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
            // Debounced: brushing a wall for a tick (or losing it for one) must not flip the climbing pose back and forth.
            if (horizontalCollision) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true);
            else if (freeTicks >= 6) entityData.set(CLIMBING, false);
            if (spitCooldown > 0) spitCooldown--;
        } else {
            climbBlendO = climbBlend;
            climbBlend = net.minecraft.util.Mth.approach(climbBlend, isClimbing() ? 1 : 0, 0.15F);
        }
    }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(net.minecraft.world.level.block.Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }

    /** Every bite leaves its venom behind. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }
    /** It drops off walls and ledges unharmed: no fall damage. */
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    void spit(LivingEntity target) {
        PoisonSpitEntity spit = new PoisonSpitEntity(level(), this);
        Vec3 mouth = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(2.4)).add(0, 2.7, 0);
        spit.setPos(mouth);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        // Lead the drop of the glob: at 1.4 blocks per tick with 0.02 gravity it falls about 0.005 x distance².
        spit.shoot(aim.x, aim.y + 0.0051 * flat * flat, aim.z, 1.4F, 1);
        level().addFreshEntity(spit);
        playSound(SoundEvents.LLAMA_SPIT, 1.6F, 0.55F);
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == SPIT_EVENT) spitAnimation.start(tickCount); else super.handleEntityEvent(id);
    }

    /** Stops, rears its head back and spits venom at prey that is between 5 and 20 blocks away and in sight. */
    class SpitGoal extends Goal {
        private int ticks;
        SpitGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || spitCooldown > 0 || isClimbing()) return false;
            double distance = distanceTo(target);
            return distance >= 5 && distance <= 20 && hasLineOfSight(target) && random.nextInt(3) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks < SPIT_WINDUP + 8 && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; getNavigation().stop(); level().broadcastEntityEvent(GrimLurkerEntity.this, SPIT_EVENT); }
        @Override public void stop() { spitCooldown = SPIT_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget(); if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (++ticks == SPIT_WINDUP) spit(target);
        }
    }

    public static boolean canSpawn(EntityType<GrimLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.GRIM_LURKER_AMBIENT.get(); }
    /** The growl is already pitched down in the file, so it plays near its own pitch (the deep voice is for hurt/death). */
    @Override public void playAmbientSound() { playSound(getAmbientSound(), 1.2F, 0.95F + random.nextFloat() * 0.1F); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.4F, 0.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.55F; }
    @Override protected float getSoundVolume() { return 1.4F; }
}
