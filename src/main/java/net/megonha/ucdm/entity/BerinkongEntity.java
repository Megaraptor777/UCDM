package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
 * Berinkong: a purple ape that walks upright, the two-legged cousin of the Killer Kazuo, out at night in jungles and
 * plains. It hunts animals, villagers and players aggressively and chaotically: it charges in zig-zags, beats its
 * chest, bounds at its prey, and its arms land so hard the victim is stunned (paralysed for a second and a half).
 * Drops leather, bananas and raw beef.
 */
public class BerinkongEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "berinkong_biomes"));
    public static final int STUN_TICKS = 30, LEAP_COOLDOWN = 70;
    /** Not 21, 35 or 63: the client's packet listener takes those for the Guardian, the totem and the Sniffer before the entity sees them. */
    private static final byte ROAR_EVENT = 81;
    public final AnimationState roarAnimation = new AnimationState();
    private int leapCooldown = 40, swerve;

    public BerinkongEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 20; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 130).add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new LeapGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** Spotting prey, it roars and beats its chest; hunting, it swerves from side to side as it comes. */
    @Override public void setTarget(LivingEntity target) {
        if (target != null && getTarget() == null && !level().isClientSide) { level().broadcastEntityEvent(this, ROAR_EVENT); playSound(SoundEvents.RAVAGER_ROAR, 1.4F, 1.3F); }
        super.setTarget(target);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (leapCooldown > 0) leapCooldown--;
        LivingEntity target = getTarget();
        if (target != null && onGround() && tickCount % 10 == 0 && distanceTo(target) > 4 && random.nextInt(3) == 0) {   // chaotic: a sudden swerve
            Vec3 side = Vec3.directionFromRotation(0, yBodyRot + (random.nextBoolean() ? 90 : -90)).scale(0.45);
            setDeltaMovement(getDeltaMovement().add(side.x, 0.1, side.z));
        }
    }

    /** Bounds at prey 5 to 12 blocks away, arms thrown back. */
    class LeapGoal extends Goal {
        LeapGoal() { setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !onGround() || leapCooldown > 0) return false;
            double d = distanceTo(target);
            return d >= 5 && d <= 12 && random.nextInt(5) == 0;
        }
        @Override public boolean canContinueToUse() { return false; }
        @Override public void start() {
            LivingEntity target = getTarget();
            Vec3 to = target.position().subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z).normalize().scale(Math.min(1.6, to.horizontalDistance() * 0.16));
            setDeltaMovement(flat.x, 0.75, flat.z);
            leapCooldown = LEAP_COOLDOWN;
            playSound(SoundEvents.RAVAGER_STEP, 1.4F, 0.8F);
        }
    }

    /** A blow of those arms: the damage, and the victim stunned for a second and a half. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim && level() instanceof ServerLevel server) {
            Paralysis.apply(victim, STUN_TICKS);
            server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.8), victim.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
            BlockState ground = level().getBlockState(victim.blockPosition().below());
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), victim.getX(), victim.getY(), victim.getZ(), 20, 0.5, 0.1, 0.5, 0.15);
            playSound(SoundEvents.ANVIL_LAND, 0.6F, 0.7F);
        }
        return hit;
    }
    @Override public void handleEntityEvent(byte id) { if (id == ROAR_EVENT) roarAnimation.start(tickCount); else super.handleEntityEvent(id); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return super.causeFallDamage(distance - 4, multiplier, source); }

    /** Jungles and plains, at night, on the surface. */
    public static boolean canSpawn(EntityType<BerinkongEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos));
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.POLAR_BEAR_WARNING; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.POLAR_BEAR_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.POLAR_BEAR_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.5F, 1.2F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.8F; }
}
