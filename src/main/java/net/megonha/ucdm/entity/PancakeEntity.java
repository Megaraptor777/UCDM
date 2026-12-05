package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;

/**
 * Pancake: a huge, living stack of pancakes roaming plains and savannas. It hops around heavily, hunts players, and
 * when hurt it swallows whole animals to heal (healing twice the animal's health). Immune to falls.
 */
public class PancakeEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "pancake_biomes"));
    private static final byte EAT_EVENT = 64;
    static final int EAT_COOLDOWN = 100;
    public final AnimationState eatAnimation = new AnimationState();
    private int eatCooldown, hopTicks;

    public PancakeEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 15; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new EatAnimalGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (eatCooldown > 0) eatCooldown--;
        // It travels in heavy hops, landing with a puff of crumbs.
        if (onGround() && getDeltaMovement().horizontalDistanceSqr() > 0.0004 && ++hopTicks >= 14) {
            hopTicks = 0;
            setDeltaMovement(getDeltaMovement().add(0, 0.38, 0)); hasImpulse = true;
            playSound(SoundEvents.SLIME_JUMP, 0.8F, 0.6F);
            crumbs(6);
        }
    }
    private void crumbs(int count) {
        if (level() instanceof ServerLevel server)
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(UCDM.PANCAKE.get())), getX(), getY() + 0.2, getZ(), count, getBbWidth() * 0.4, 0.1, getBbWidth() * 0.4, 0.08);
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    public boolean hungry() { return getHealth() < getMaxHealth() * 0.85F && eatCooldown <= 0; }
    /** Swallows the animal whole (no drops) and heals twice its health. */
    public void eat(LivingEntity animal) {
        if (!(level() instanceof ServerLevel server)) return;
        float meal = Math.max(10, animal.getMaxHealth() * 2);
        server.sendParticles(ParticleTypes.POOF, animal.getX(), animal.getY(0.5), animal.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        animal.discard();
        heal(meal);
        eatCooldown = EAT_COOLDOWN;
        playSound(SoundEvents.GENERIC_EAT, 1.6F, 0.6F);
        playSound(SoundEvents.PLAYER_BURP, 1.4F, 0.5F);
        crumbs(14);
        level().broadcastEntityEvent(this, EAT_EVENT);
    }
    @Override public void handleEntityEvent(byte id) { if (id == EAT_EVENT) eatAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** When hurt, it hunts down the nearest animal and gulps it. */
    class EatAnimalGoal extends Goal {
        private Animal meal;
        EatAnimalGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (!hungry()) return false;
            List<Animal> animals = level().getEntitiesOfClass(Animal.class, getBoundingBox().inflate(16), a -> a.isAlive() && MonsterUpdate.isPrey(a));
            meal = animals.stream().min(java.util.Comparator.comparingDouble(PancakeEntity.this::distanceToSqr)).orElse(null);
            return meal != null;
        }
        @Override public boolean canContinueToUse() { return meal != null && meal.isAlive() && hungry(); }
        @Override public void start() { getNavigation().moveTo(meal, 1.2); }
        @Override public void stop() { meal = null; getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (meal == null) return;
            getLookControl().setLookAt(meal, 30, 30);
            if (getBoundingBox().inflate(1).intersects(meal.getBoundingBox())) eat(meal);
            else if (getNavigation().isDone()) getNavigation().moveTo(meal, 1.2);
        }
    }

    public static boolean canSpawn(EntityType<PancakeEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SLIME_SQUISH; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
    @Override protected float getSoundVolume() { return 1.3F; }
}
