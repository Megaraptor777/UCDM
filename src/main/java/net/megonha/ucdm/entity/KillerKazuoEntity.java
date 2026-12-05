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
 * Killer Kazuo: a hulking red ape that comes out of the jungle at night and hunts animals, villagers and players. It
 * hunts aggressively and chaotically: it beats its chest when it picks a victim, zigzags in sudden sideways bounds
 * and leaps at it, and the crushing slam of its arms stuns whatever it hits (it cannot move or strike for a moment,
 * and a player's head spins).
 */
public class KillerKazuoEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "killer_kazuo_biomes"));
    public static final int STUN_TICKS = 30, DIZZY_TICKS = 100;
    static final byte ROAR_EVENT = 72;
    private static final EntityDataAccessor<Boolean> LEAPING = SynchedEntityData.defineId(KillerKazuoEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState roarAnimation = new AnimationState();
    private int leapCooldown = 40, boundCooldown = 20;
    private LivingEntity lastTarget;
    /** Client: 0..1 weight of the leaping pose. */
    private float leap, leapO;

    public KillerKazuoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 25; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.ATTACK_KNOCKBACK, 1.2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(LEAPING, false); }
    public boolean leaping() { return entityData.get(LEAPING); }
    public float leapBlend(float partial) { return Mth.lerp(partial, leapO, leap); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LeapGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** The slam stuns: no moving or striking for a moment, and a player's vision reels. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) stun(victim);
        return hit;
    }
    void stun(LivingEntity victim) {
        Paralysis.apply(victim, STUN_TICKS);
        if (victim instanceof Player) victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, DIZZY_TICKS, 0), this);
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DIZZY_TICKS, 1), this);
        if (level() instanceof ServerLevel server) {
            BlockState ground = server.getBlockState(victim.blockPosition().below());
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), victim.getX(), victim.getY(), victim.getZ(), 30, 0.8, 0.1, 0.8, 0.2);
            for (int i = 0; i < 8; i++) {   // stars circling the stunned head
                double a = i * Math.PI / 4;
                server.sendParticles(ParticleTypes.CRIT, victim.getX() + Math.cos(a) * 0.5, victim.getY() + victim.getBbHeight() + 0.2, victim.getZ() + Math.sin(a) * 0.5, 1, 0, 0, 0, 0);
            }
        }
        playSound(SoundEvents.RAVAGER_STUNNED, 1.4F, 0.7F);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.6F);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            leapO = leap;
            leap = Mth.approach(leap, leaping() ? 1 : 0, 0.25F);
        }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (leapCooldown > 0) leapCooldown--;
        if (boundCooldown > 0) boundCooldown--;
        LivingEntity target = getTarget();
        if (target != null && target != lastTarget && target.isAlive()) roar();   // a new victim: it beats its chest first
        lastTarget = target;
        if (leaping() && onGround() && getDeltaMovement().y <= 0) entityData.set(LEAPING, false);
        // The chaos: chasing, it suddenly bounds to one side or the other, never coming straight in.
        if (target != null && target.isAlive() && onGround() && !leaping() && boundCooldown <= 0 && distanceToSqr(target) > 16 && random.nextInt(12) == 0) {
            Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1).normalize(), side = new Vec3(-toward.z, 0, toward.x).scale(random.nextBoolean() ? 1 : -1);
            setDeltaMovement(getDeltaMovement().add(side.scale(0.6)).add(toward.scale(0.25)).add(0, 0.3, 0)); hurtMarked = true;
            boundCooldown = 20 + random.nextInt(20);
        }
    }
    void roar() {
        level().broadcastEntityEvent(this, ROAR_EVENT);
        playSound(SoundEvents.POLAR_BEAR_WARNING, 2, 0.6F);
    }
    @Override public void handleEntityEvent(byte id) { if (id == ROAR_EVENT) roarAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** From 4 to 12 blocks away it leaps at its prey in a high arc, arms thrown back. */
    class LeapGoal extends Goal {
        LeapGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || leapCooldown > 0 || !onGround()) return false;
            double distance = distanceTo(target);
            return distance >= 4 && distance <= 12 && hasLineOfSight(target) && random.nextInt(8) == 0;
        }
        @Override public boolean canContinueToUse() { return leaping() && !onGround(); }
        @Override public void start() {
            LivingEntity target = getTarget();
            if (target == null) return;
            Vec3 to = target.position().subtract(position());
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            Vec3 push = new Vec3(to.x, 0, to.z).normalize().scale(Math.min(1.6, flat * 0.13 + 0.3));
            setDeltaMovement(push.x, 0.6 + Math.max(0, to.y) * 0.08, push.z); hurtMarked = true;
            entityData.set(LEAPING, true);
            leapCooldown = 70 + random.nextInt(50);
            playSound(SoundEvents.RAVAGER_ROAR, 1.2F, 1.4F);
        }
        @Override public void stop() { entityData.set(LEAPING, false); }
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return super.causeFallDamage(distance - 6, multiplier, source); }

    /** Jungles at night, under the open sky. */
    public static boolean canSpawn(EntityType<KillerKazuoEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.POLAR_BEAR_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.POLAR_BEAR_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.POLAR_BEAR_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.5F, 1.1F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.65F; }
    @Override protected float getSoundVolume() { return 1.5F; }
}
