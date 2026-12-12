package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * Terrachio: a squat golem of packed dirt and mud from the swamps and mangroves, its thick arms hanging at its sides
 * down to the ground, hostile to players. Its punches are heavy; it stretches its arms like rubber to grab a player up to 8 blocks off and haul them in; it hurls small (6) and
 * big (11, and slowing) balls of mud; it swims fast, and leaps high by shoving off the ground with its arms, landing
 * with a slam that hurts everything around it but other Terrachios (it takes
 * no fall damage). Drops clay, dirt and iron ingots.
 */
public class TerrachioEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrachio_biomes"));
    public static final double STRETCH_MIN = 3.5, STRETCH_RANGE = 8, THROW_MIN = 5, THROW_RANGE = 20, GIVE_UP = 32;
    public static final int STRETCH_TICKS = 22, STRETCH_GRAB = 11, THROW_TICKS = 20, THROW_RELEASE = 13, LEAP_TICKS = 24, LEAP_PUSH = 7;
    public static final float SMALL_MUD = 6, BIG_MUD = 11, GRAB_DAMAGE = 2;
    private static final EntityDataAccessor<Integer> STRETCH = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> THROW = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEAP = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.INT);
    private int stretchCooldown = 40, throwCooldown = 30, leapCooldown = 40;
    /** The landing of a leap: everything within 4.5 blocks (but other Terrachios) takes up to 10, less farther out. */
    public static final float SLAM_DAMAGE = 10, SLAM_RADIUS = 4.5F;
    /** Ticks in the air since the shove of a leap, or -1 when it is not leaping. */
    private int flight = -1;
    /** Client: eased weight of the swimming pose. */
    private float swimBlend, swimBlendO;

    public TerrachioEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 12; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.ATTACK_KNOCKBACK, 1)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(NeoForgeMod.SWIM_SPEED, 2.2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(STRETCH, 0); builder.define(THROW, 0); builder.define(LEAP, 0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new StretchGoal());
        goalSelector.addGoal(2, new ThrowGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    private boolean busy() { return entityData.get(STRETCH) > 0 || entityData.get(THROW) > 0; }
    private boolean canReach(LivingEntity target, double min, double max) {
        double distance = distanceTo(target);
        return target.isAlive() && distance >= min && distance <= max && hasLineOfSight(target);
    }

    // --- the stretch: arms like rubber ---
    class StretchGoal extends Goal {
        private int ticks;
        StretchGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && stretchCooldown == 0 && !busy() && canReach(target, STRETCH_MIN, STRETCH_RANGE);
        }
        @Override public boolean canContinueToUse() { return ticks < STRETCH_TICKS; }
        @Override public void start() { ticks = 0; entityData.set(STRETCH, STRETCH_TICKS); getNavigation().stop(); playSound(SoundEvents.SLIME_JUMP, 1.2F, 0.6F); }
        @Override public void stop() { entityData.set(STRETCH, 0); stretchCooldown = 90 + random.nextInt(50); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            entityData.set(STRETCH, STRETCH_TICKS - ticks);
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            setYRot(yHeadRot); yBodyRot = yHeadRot;
            if (ticks == STRETCH_GRAB) grab(target);
        }
    }
    /** The hands close on the target, if it is still within reach and in sight, and haul it to the golem's feet. */
    public boolean grab(LivingEntity target) {
        if (!canReach(target, 0, STRETCH_RANGE + 1.5)) return false;
        Vec3 pull = position().subtract(target.position());
        double distance = pull.horizontalDistance();
        pull = pull.multiply(1, 0, 1).normalize().scale(Math.min(1.9, 0.35 + distance * 0.2));
        target.hurt(damageSources().mobAttack(this), GRAB_DAMAGE);
        target.setDeltaMovement(pull.x, 0.42, pull.z);
        target.hurtMarked = true;
        playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.4F, 0.5F);
        playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
        return true;
    }
    public float stretch(float partial) { return progress(STRETCH, STRETCH_TICKS, partial); }

    // --- the mud balls ---
    class ThrowGoal extends Goal {
        private int ticks;
        ThrowGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && throwCooldown == 0 && !busy() && canReach(target, THROW_MIN, THROW_RANGE);
        }
        @Override public boolean canContinueToUse() { return ticks < THROW_TICKS; }
        @Override public void start() { ticks = 0; entityData.set(THROW, THROW_TICKS); getNavigation().stop(); }
        @Override public void stop() { entityData.set(THROW, 0); throwCooldown = 45 + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            entityData.set(THROW, THROW_TICKS - ticks);
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (ticks == THROW_RELEASE) hurl(target, random.nextFloat() < 0.35F);
        }
    }
    /** A ball of mud from its raised left hand, lobbed at the target (or ahead). */
    public MudBallEntity hurl(LivingEntity target, boolean big) {
        MudBallEntity ball = new MudBallEntity(level(), this, big);
        Vec3 side = Vec3.directionFromRotation(0, yBodyRot - 90);
        Vec3 from = position().add(side.scale(0.9)).add(0, 3.6, 0);   // the left hand, raised overhead
        ball.setPos(from.x, from.y, from.z);
        Vec3 to = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : from.add(Vec3.directionFromRotation(0, yBodyRot).scale(10));
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z, flat = Math.sqrt(dx * dx + dz * dz);
        float speed = big ? 1.2F : 1.45F;
        double ticks = flat / speed, lift = 0.5 * 0.04 * ticks * ticks * 1.15;   // aimed above the target by what gravity (0.04) and drag take off on the way
        ball.shoot(dx, dy + lift, dz, speed, 2);
        level().addFreshEntity(ball);
        playSound(SoundEvents.SNOWBALL_THROW, 1.2F, 0.5F);
        playSound(SoundEvents.MUD_BREAK, 1, 0.8F);
        return ball;
    }
    public float throwing(float partial) { return progress(THROW, THROW_TICKS, partial); }

    // --- the leap ---
    /** It leaps when its prey is up high or it is stuck against a wall, or now and then to close in. */
    private void tickLeap(LivingEntity target) {
        int left = entityData.get(LEAP);
        if (left > 0) {
            entityData.set(LEAP, left - 1);
            if (LEAP_TICKS - left == LEAP_PUSH) push(target);
            return;
        }
        if (leapCooldown > 0 || target == null || busy() || !onGround() && !isInWater()) return;
        double distance = distanceTo(target);
        boolean above = target.getY() > getY() + 1.6 && distance < 10, stuck = horizontalCollision && getNavigation().isInProgress(), closeIn = distance > 4 && distance < 12 && random.nextInt(60) == 0;
        if (above || stuck || closeIn) leap();
    }
    public void leap() { entityData.set(LEAP, LEAP_TICKS); leapCooldown = 70 + random.nextInt(40); getNavigation().stop(); }
    /** Arms jammed down, it shoves itself up and forward. */
    private void push(LivingEntity target) {
        Vec3 ahead = target != null ? target.position().subtract(position()).multiply(1, 0, 1) : Vec3.directionFromRotation(0, yBodyRot);
        ahead = ahead.lengthSqr() > 0.01 ? ahead.normalize() : Vec3.directionFromRotation(0, yBodyRot);
        setDeltaMovement(ahead.x * 0.7, 1.05, ahead.z * 0.7);
        hasImpulse = true;
        flight = 0;
        if (level() instanceof ServerLevel server)
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), getX(), getY() + 0.1, getZ(), 24, 0.8, 0.1, 0.8, 0.1);
        playSound(SoundEvents.MUD_BREAK, 1.4F, 0.6F);
        playSound(SoundEvents.SLIME_JUMP, 1.2F, 0.5F);
    }
    public float leap(float partial) { return progress(LEAP, LEAP_TICKS, partial); }
    /** Coming down from a leap: on the ground it slams, in water it only splashes. */
    private void tickFlight() {
        if (flight < 0) return;
        flight++;
        if (flight < 4) return;   // still leaving the ground
        if (isInWater()) { flight = -1; return; }
        if (onGround()) { flight = -1; slam(); }
        else if (flight > 100) flight = -1;
    }
    /** The landing: a shockwave of mud that hurts and throws back everything around but other Terrachios. */
    public void slam() {
        if (!(level() instanceof ServerLevel server)) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS),
                e -> !(e instanceof TerrachioEntity) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            double distance = Math.sqrt(victim.distanceToSqr(getX(), victim.getY(), getZ()));
            if (distance > SLAM_RADIUS + victim.getBbWidth() / 2) continue;
            float falloff = (float) Mth.clamp(1 - distance / (SLAM_RADIUS * 2), 0.5, 1);
            if (victim.hurt(damageSources().mobAttack(this), SLAM_DAMAGE * falloff)) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
                away = away.lengthSqr() > 0.01 ? away.normalize() : Vec3.ZERO;
                victim.push(away.x * 0.6 * falloff, 0.4 * falloff, away.z * 0.6 * falloff);
                victim.hurtMarked = true;
            }
        }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), getX(), getY() + 0.1, getZ(), 60, SLAM_RADIUS * 0.5, 0.1, SLAM_RADIUS * 0.5, 0.15);
        server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 12, SLAM_RADIUS * 0.4, 0.05, SLAM_RADIUS * 0.4, 0.02);
        playSound(SoundEvents.MUD_BREAK, 2, 0.4F);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.6F);
    }

    // --- swimming ---
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        swimBlendO = swimBlend;
        swimBlend = Mth.approach(swimBlend, isInWater() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) > getBbHeight() * 0.5 ? 1 : 0, 0.12F);
    }
    public float swimming(float partial) { return Mth.lerp(partial, swimBlendO, swimBlend); }
    /** It floats low in the water, only its head out (vanilla mobs float at 0.4). */
    @Override public double getFluidJumpThreshold() { return getBbHeight() * 0.6; }

    private float progress(EntityDataAccessor<Integer> data, int total, float partial) {
        int left = entityData.get(data);
        return left == 0 ? 0 : Mth.clamp((total - left + partial) / total, 0, 1);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (stretchCooldown > 0) stretchCooldown--;
        if (throwCooldown > 0) throwCooldown--;
        if (leapCooldown > 0) leapCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            setTarget(null); target = null;
        }
        tickLeap(target);
        tickFlight();
    }

    /** A heavy punch that throws its victim back, with a spatter of mud. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            playSound(SoundEvents.MUD_BREAK, 1.2F, 0.6F);
            if (level() instanceof ServerLevel server)
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), target.getX(), target.getY(0.6), target.getZ(), 10, 0.2, 0.2, 0.2, 0.1);
        }
        return hit;
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    /** Swamps and mangroves, in the dark, on grass, mud or clay. */
    public static boolean canSpawn(EntityType<TerrachioEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("UcdmLeapCooldown", leapCooldown); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); leapCooldown = tag.getInt("UcdmLeapCooldown"); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.MUD_BRICKS_BREAK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.MUD_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.MUD_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.MUD_STEP, 1, 0.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
    @Override public int getAmbientSoundInterval() { return 160; }
}
