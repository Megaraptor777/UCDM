package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Terrashark: an amphibious land shark of beaches, coasts and plains, walking on four stubby legs and swimming just as
 * fast as it walks. It cannot drown and currents do not move it. It lunges at its prey snout first, and smelling
 * blood (prey below half health) sends it into a frenzy that makes it faster.
 */
public class TerrasharkEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrashark_biomes"));
    public static final int LUNGE_COOLDOWN = 80;
    static final byte LUNGE_EVENT = 78;
    private static final ResourceLocation FRENZY = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrashark_frenzy");
    private static final EntityDataAccessor<Boolean> FRENZIED = SynchedEntityData.defineId(TerrasharkEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState lungeAnimation = new AnimationState();
    private int lungeCooldown = 40, lungeTicks;

    public TerrasharkEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 1.0F, 1.0F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FRENZIED, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new AmphibiousPathNavigation(this, level); }
    public boolean frenzied() { return entityData.get(FRENZIED); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new LungeGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, BogarasEntity::seaPrey));
    }

    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) { return false; }

    @Override public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && isInWater()) MonsterUpdate3.landSpeedSwim(this, input);
        else super.travel(input);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (lungeCooldown > 0) lungeCooldown--;
        // The smell of blood: prey below half health makes it faster.
        LivingEntity target = getTarget();
        boolean frenzy = target != null && target.isAlive() && target.getHealth() < target.getMaxHealth() * 0.5F && distanceTo(target) < 16;
        if (frenzy != frenzied()) {
            entityData.set(FRENZIED, frenzy);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(FRENZY);
                if (frenzy) speed.addTransientModifier(new AttributeModifier(FRENZY, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (frenzy) playSound(SoundEvents.RAVAGER_ROAR, 1, 1.5F);
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && frenzied() && random.nextInt(3) == 0)
            level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.CRIMSON_SPORE, getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, 0.02, 0);
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == LUNGE_EVENT) {
            lungeAnimation.start(tickCount);
            if (isInWater()) for (int i = 0; i < 20; i++) level().addParticle(ParticleTypes.BUBBLE, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0.1, 0);
            else {
                var ground = level().getBlockState(blockPosition().below());
                if (!ground.isAir()) for (int i = 0; i < 16; i++)
                    level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(1), getY() + 0.1, getRandomZ(1), 0, 0.2, 0);
                for (int i = 0; i < 8; i++) level().addParticle(ParticleTypes.SPLASH, getRandomX(1), getY(0.5), getRandomZ(1), 0, 0.1, 0);
            }
        } else super.handleEntityEvent(id);
    }

    /** From three to nine blocks it throws itself at its prey snout first and bites on contact. */
    class LungeGoal extends Goal {
        private Vec3 dir;
        LungeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || lungeCooldown > 0 || !(onGround() || isInWater())) return false;
            double distance = distanceTo(target);
            return distance > 3 && distance < 9 && hasLineOfSight(target) && random.nextInt(6) == 0;
        }
        @Override public boolean canContinueToUse() { return lungeTicks > 0; }
        @Override public void start() {
            LivingEntity target = getTarget();
            lungeTicks = 14; lungeCooldown = LUNGE_COOLDOWN;
            Vec3 to = target.getEyePosition().subtract(position());
            dir = isInWater() ? to.normalize().scale(1.3) : new Vec3(to.x, 0, to.z).normalize().scale(1.05).add(0, 0.42, 0);
            setDeltaMovement(dir);
            hasImpulse = true;
            level().broadcastEntityEvent(TerrasharkEntity.this, LUNGE_EVENT);
            playSound(isInWater() ? SoundEvents.DOLPHIN_SPLASH : SoundEvents.GENERIC_SPLASH, 1.2F, 0.8F);
        }
        @Override public void tick() {
            lungeTicks--;
            LivingEntity target = getTarget();
            if (target != null && getBoundingBox().inflate(0.6).intersects(target.getBoundingBox())) {
                swing(InteractionHand.MAIN_HAND);
                doHurtTarget(target);
                playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.2F, 0.9F);
                lungeTicks = 0;
            }
        }
    }

    public static boolean canSpawn(EntityType<TerrasharkEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.getBiome(pos).is(BIOMES) && level.getFluidState(pos).isEmpty());
    }
    /** At home in the water, so a spawner may make one there; by itself it only appears on land. */
    @Override public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) { return level.isUnobstructed(this); }

    @Override protected SoundEvent getAmbientSound() { return isInWater() ? SoundEvents.DOLPHIN_AMBIENT_WATER : SoundEvents.TURTLE_AMBIENT_LAND; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.DOLPHIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.DOLPHIN_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { playSound(SoundEvents.TURTLE_SHAMBLE, 0.4F, 0.8F); }
}
