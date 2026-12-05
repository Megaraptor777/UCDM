package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/**
 * Speedon: a supersonic runner of the plains and meadows that only comes out in rain and thunderstorms. It is so fast
 * it runs on water as if it were ground. Every blow it lands calls down a bolt of lightning on its victim: the bolt
 * hurts the victim and sets it alight, but never the Speedon, which no lightning can harm. It hunts animals,
 * villagers and players.
 */
public class SpeedonEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "speedon_biomes"));
    public static final float BOLT_DAMAGE = 5;

    public SpeedonEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 15;
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.WATER_BORDER, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.57).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- Running on water: the surface holds it like ground, and paths may cross it ---
    @Override public boolean canStandOnFluid(FluidState fluid) { return fluid.is(FluidTags.WATER); }
    @Override protected PathNavigation createNavigation(Level level) { return new WaterRunnerNavigation(this, level); }
    static class WaterRunnerNavigation extends GroundPathNavigation {
        WaterRunnerNavigation(SpeedonEntity mob, Level level) { super(mob, level); }
        @Override protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new WalkNodeEvaluator(); nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
        @Override protected boolean hasValidPathType(PathType type) { return type == PathType.WATER || type == PathType.WATER_BORDER || super.hasValidPathType(type); }
        @Override public boolean isStableDestination(BlockPos pos) { return level.getFluidState(pos).is(FluidTags.WATER) || super.isStableDestination(pos); }
    }

    @Override public void tick() {
        super.tick();
        // Sunk in water (it fell in, or spawned there): it bobs straight back up to the surface.
        if (!level().isClientSide && getFluidHeight(FluidTags.WATER) > 0.2) setDeltaMovement(getDeltaMovement().multiply(0.6, 0, 0.6).add(0, 0.12, 0));
        if (level().isClientSide) {
            double speed = getDeltaMovement().horizontalDistance();
            if (speed > 0.15) {   // a supersonic trail: sparks at its feet, a wake of air, spray when it runs over water
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.6), getY() + random.nextDouble() * getBbHeight() * 0.6, getRandomZ(0.6), 0, 0, 0);
                if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), -getDeltaMovement().x * 0.2, 0.02, -getDeltaMovement().z * 0.2);
                if (level().getFluidState(blockPosition().below()).is(FluidTags.WATER) || level().getFluidState(blockPosition()).is(FluidTags.WATER))
                    for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.SPLASH, getRandomX(0.8), getY(), getRandomZ(0.8), 0, 0.1, 0);
            } else if (random.nextInt(10) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        }
    }

    /** Every blow calls lightning down on the victim: it hurts and burns the victim, never the Speedon. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) strike(victim);
        return hit;
    }
    void strike(LivingEntity victim) {
        if (!(level() instanceof ServerLevel server)) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(server);
        if (bolt != null) { bolt.moveTo(Vec3.atBottomCenterOf(victim.blockPosition())); bolt.setVisualOnly(true); server.addFreshEntity(bolt); }
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().lightningBolt(), BOLT_DAMAGE)) victim.igniteForSeconds(4);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.5), victim.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
    }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypes.LIGHTNING_BOLT) && super.hurt(source, amount); }
    @Override public void thunderHit(ServerLevel level, LightningBolt bolt) { }

    /** Plains and meadows, only while it rains or storms. */
    public static boolean canSpawn(EntityType<SpeedonEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return level.getLevel().isRaining() && level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BREEZE_IDLE_GROUND; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BREEZE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BREEZE_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.HORSE_STEP, 0.4F, 1.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.8F; }
}
