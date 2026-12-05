package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Boongalong: a pink, fin-backed salamander of the Nether's crimson forests and wastes, never alone: always in pairs or
 * threes. It hunts animals, villagers and players with its bite and now and then spits a stream of flame (3 damage
 * every 2 ticks through invulnerability frames, setting its prey and the ground alight; never another Boongalong).
 * Immune to fire, it swims in lava faster than it walks. Drops fire charges and pink Boongalong scales.
 */
public class BoongalongEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "boongalong_biomes"));
    public static final float FLAME_DAMAGE = 3;
    public static final int FLAME_TICKS = 30, FLAME_COOLDOWN = 100;
    public static final double FLAME_RANGE = 5.5;
    private static final EntityDataAccessor<Boolean> SPITTING = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.BOOLEAN);
    private int flameCooldown = 40, flameTicks;

    public BoongalongEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        setPathfindingMalus(PathType.LAVA, 0); setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SPITTING, false); }
    public boolean spitting() { return entityData.get(SPITTING); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FlameGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, BoongalongEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** The mouth, from its feet. */
    public Vec3 mouth() { return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(1.7)).add(0, 0.85, 0); }
    /** One puff of the flame stream at the target. */
    public int spit(LivingEntity target) {
        Vec3 mouth = mouth();
        Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(mouth) : Vec3.directionFromRotation(0, yHeadRot);
        return Breath.puff(this, mouth, aim, FLAME_RANGE, FLAME_DAMAGE, Breath.Kind.FIRE, e -> e instanceof BoongalongEntity, true);
    }
    class FlameGoal extends Goal {
        FlameGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && flameCooldown <= 0 && distanceTo(target) <= FLAME_RANGE && distanceTo(target) >= 1.5 && hasLineOfSight(target) && random.nextInt(4) == 0;
        }
        @Override public boolean canContinueToUse() { return flameTicks < FLAME_TICKS && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { flameTicks = 0; entityData.set(SPITTING, true); getNavigation().stop(); playSound(SoundEvents.BLAZE_SHOOT, 1.2F, 1.3F); }
        @Override public void stop() { entityData.set(SPITTING, false); flameCooldown = FLAME_COOLDOWN + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (++flameTicks % 2 == 0) spit(target);
        }
    }
    @Override protected void customServerAiStep() { super.customServerAiStep(); if (flameCooldown > 0) flameCooldown--; }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.8F, 1.4F);
        return hit;
    }
    @Override public boolean fireImmune() { return true; }
    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isInLava()) Breath.lavaSwim(this, input, 1.6F); else super.travel(input);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && (isInLava() ? random.nextInt(2) == 0 : random.nextInt(12) == 0))
            level().addParticle(isInLava() ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, getRandomX(0.5), getY() + getBbHeight() * 0.8, getRandomZ(0.5), 0, 0.02, 0);
    }

    /** Crimson forests and nether wastes. */
    public static boolean canSpawn(EntityType<BoongalongEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.AXOLOTL_IDLE_AIR; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AXOLOTL_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.AXOLOTL_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.FROG_STEP, 0.4F, 0.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
}
