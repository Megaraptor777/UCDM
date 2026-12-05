package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Sukito: a walking box of orange juice from cold lands and plains. It hunts players, never freezes, and when they are
 * out of reach it winds up and hurls ice cubes at them.
 */
public class SukitoEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sukito_biomes"));
    private static final byte THROW_EVENT = 65;
    static final int THROW_COOLDOWN = 50, THROW_WINDUP = 8;
    public final AnimationState throwAnimation = new AnimationState();
    private int throwCooldown = 20;

    public SukitoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 10; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new ThrowIceGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override public void tick() { super.tick(); if (!level().isClientSide && throwCooldown > 0) throwCooldown--; }
    @Override public boolean canFreeze() { return false; }
    @Override public boolean isFreezing() { return false; }

    public void throwIce(LivingEntity target) {
        IceCubeEntity ice = new IceCubeEntity(level(), this);
        Vec3 hand = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.5)).add(0, 1.6, 0);
        ice.setPos(hand);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(hand);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        ice.shoot(aim.x, aim.y + flat * 0.12, aim.z, 1.3F, 2);
        level().addFreshEntity(ice);
        playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1, 0.7F);
    }
    @Override public void handleEntityEvent(byte id) { if (id == THROW_EVENT) throwAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** Out of reach (6 to 20 blocks) and in sight: stops, winds up and throws an ice cube. */
    class ThrowIceGoal extends Goal {
        private int ticks;
        ThrowIceGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || throwCooldown > 0) return false;
            double distance = distanceTo(target);
            return distance >= 6 && distance <= 20 && hasLineOfSight(target);
        }
        @Override public boolean canContinueToUse() { return ticks < THROW_WINDUP + 6 && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; getNavigation().stop(); level().broadcastEntityEvent(SukitoEntity.this, THROW_EVENT); }
        @Override public void stop() { throwCooldown = THROW_COOLDOWN + random.nextInt(30); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget(); if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (++ticks == THROW_WINDUP) throwIce(target);
        }
    }

    public static boolean canSpawn(EntityType<SukitoEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SNOW_GOLEM_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNOW_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.GLASS_BREAK; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.2F; }
}
