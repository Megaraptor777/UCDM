package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Bananossauro: a massive Mesozoic beast of beaches and coasts, yellow as a ripe banana. It hunts animals, and players
 * only if they provoke it. It is lazy: most of the time it sits at the edge of the beach just enjoying the view of the
 * sea. Its regeneration is so strong it is almost impossible to bring down, unless it is set on fire, which stops it
 * healing. Immune to every potion effect; swims as fast as it walks. When surrounded it sweeps everything away with its
 * tail.
 */
public class BananosaurusEntity extends PathfinderMob {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bananosaurus_biomes"));
    /** Health per tick: five a second. */
    public static final float REGEN = 0.25F;
    public static final int SCORCH_TICKS = 100, SWEEP_COOLDOWN = 140;
    static final float SWEEP_DAMAGE = 14;
    static final byte SWEEP_EVENT = 76, ROAR_EVENT = 77;
    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(BananosaurusEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState sweepAnimation = new AnimationState(), roarAnimation = new AnimationState();
    private int scorched, sweepCooldown = 40, lastRoar = -1000;
    /** Client: 0..1 weights of the sitting and swimming poses. */
    public float sitBlend, sitBlendO, swimBlend, swimBlendO;

    public BananosaurusEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 30;
        moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 1.0F, 1.0F, false);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 150).add(Attributes.ATTACK_DAMAGE, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SITTING, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new AmphibiousPathNavigation(this, level); }
    public boolean sitting() { return entityData.get(SITTING); }
    void setSitting(boolean sitting) { if (sitting() != sitting) entityData.set(SITTING, sitting); }
    /** On fire now, or not long ago: no healing. */
    public boolean scorched() { return scorched > 0 || isOnFire(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new SweepGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(4, new EnjoyTheViewGoal());
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7, 240) { @Override public boolean canUse() { return !sitting() && super.canUse(); } });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Lazy: it only goes hunting now and then.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Animal.class, 200, true, false, MonsterUpdate::isPrey) {
            @Override public boolean canUse() { return !sitting() && super.canUse(); }
        });
    }

    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean isPushedByFluid() { return false; }

    @Override public void setTarget(@Nullable LivingEntity target) {
        if (target != null && target != getTarget() && !level().isClientSide) {
            setSitting(false);
            if (target instanceof Player && tickCount - lastRoar > 200) {   // provoked: a deep roar
                lastRoar = tickCount;
                playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.7F);
                level().broadcastEntityEvent(this, ROAR_EVENT);
            }
        }
        super.setTarget(target);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit) { setSitting(false); if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) scorched = SCORCH_TICKS; }
        return hit;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            sitBlendO = sitBlend; sitBlend = Mth.approach(sitBlend, sitting() ? 1 : 0, 0.05F);
            swimBlendO = swimBlend; swimBlend = Mth.approach(swimBlend, isInWater() && !onGround() ? 1 : 0, 0.08F);
            if (swimBlend > 0.5F && getDeltaMovement().horizontalDistanceSqr() > 0.002 && tickCount % 3 == 0) {   // a wake behind the swimming tail
                Vec3 back = Vec3.directionFromRotation(0, yBodyRot).scale(-getBbWidth() * 0.8);
                level().addParticle(isUnderWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH,
                        getX() + back.x + (random.nextDouble() - 0.5) * 1.5, getY(0.6), getZ() + back.z + (random.nextDouble() - 0.5) * 1.5, 0, 0.05, 0);
            }
            return;
        }
        if (sweepCooldown > 0) sweepCooldown--;
        if (isOnFire()) scorched = SCORCH_TICKS; else if (scorched > 0) scorched--;
        if (isAlive() && getHealth() < getMaxHealth()) {
            if (!scorched()) {
                heal(REGEN);
                if (tickCount % 15 == 0 && level() instanceof ServerLevel server)
                    server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.6), getZ(), 2, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0);
            } else if (tickCount % 8 == 0 && level() instanceof ServerLevel server)   // the fire chokes its healing off
                server.sendParticles(ParticleTypes.SMOKE, getX(), getY(0.7), getZ(), 4, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.01);
        }
    }

    /** Swims as fast as it walks: the land movement formula, applied in water. */
    @Override public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && isInWater()) MonsterUpdate3.landSpeedSwim(this, input);
        else super.travel(input);
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == SWEEP_EVENT) sweepAnimation.start(tickCount);
        else if (id == ROAR_EVENT) roarAnimation.start(tickCount);
        else super.handleEntityEvent(id);
    }

    /** Sits on the beach facing the water for a good while when there is nothing to do. */
    class EnjoyTheViewGoal extends Goal {
        private int time;
        private Vec3 view;
        EnjoyTheViewGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return getTarget() == null && onGround() && !isInWater() && random.nextInt(200) == 0; }
        @Override public boolean canContinueToUse() { return getTarget() == null && time > 0 && !isInWater(); }
        @Override public void start() {
            time = 600 + random.nextInt(1800);
            setSitting(true); getNavigation().stop();
            view = null;
            BlockPos here = blockPosition();
            for (BlockPos pos : BlockPos.withinManhattan(here, 16, 3, 16))
                if (level().getFluidState(pos).is(FluidTags.WATER)) { view = Vec3.atCenterOf(pos); break; }
        }
        @Override public void tick() {
            time--;
            getNavigation().stop();
            if (view != null) {
                getLookControl().setLookAt(view.x, view.y, view.z, 4, 10);
                float yaw = (float) (Mth.atan2(view.z - getZ(), view.x - getX()) * Mth.RAD_TO_DEG) - 90;
                yBodyRot = Mth.approachDegrees(yBodyRot, yaw, 2); setYRot(yBodyRot);
            }
        }
        @Override public void stop() { setSitting(false); }
    }

    /** With its prey (or two enemies) close, it spins and sweeps everything around with its tail. */
    class SweepGoal extends Goal {
        private int time;
        SweepGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && sweepCooldown <= 0 && distanceTo(target) < getBbWidth() + 3 && random.nextInt(4) == 0;
        }
        @Override public boolean canContinueToUse() { return time > 0; }
        @Override public void start() {
            time = 16; sweepCooldown = SWEEP_COOLDOWN;
            getNavigation().stop();
            level().broadcastEntityEvent(BananosaurusEntity.this, SWEEP_EVENT);
            playSound(SoundEvents.RAVAGER_ATTACK, 2, 0.6F);
        }
        @Override public void tick() {
            if (--time != 8) return;   // the tail comes round halfway through
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
            double radius = getBbWidth() * 0.5 + 4;
            if (level() instanceof ServerLevel server)
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(angle) * radius * 0.8, getY(0.3), getZ() + Math.sin(angle) * radius * 0.8, 1, 0, 0, 0, 0);
                }
            for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4, 1, 4),
                    e -> e != BananosaurusEntity.this && e.isAlive() && !(e instanceof Player player && (player.isCreative() || player.isSpectator()))
                            && (e == getTarget() || e instanceof Player || e instanceof Mob mob && mob.getTarget() == BananosaurusEntity.this))) {
                victim.hurt(damageSources().mobAttack(BananosaurusEntity.this), SWEEP_DAMAGE);
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
                victim.push(away.x * 1.6, 0.5, away.z * 1.6);
            }
            swing(InteractionHand.MAIN_HAND);
        }
    }

    public static boolean canSpawn(EntityType<BananosaurusEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        var ground = level.getBlockState(pos.below());
        return (ground.is(BlockTags.SAND) || ground.is(BlockTags.DIRT) || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL))
                && (MobSpawnType.ignoresLightRequirements(reason) || level.getBiome(pos).is(BIOMES));
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override protected SoundEvent getAmbientSound() { return sitting() ? SoundEvents.SNIFFER_IDLE : SoundEvents.RAVAGER_AMBIENT; }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected float getSoundVolume() { return 1.8F; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.75F; }
}
