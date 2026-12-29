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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * Terrachio: a hulking golem of packed dirt and mud from the swamps and mangroves, which walks on its huge fists and
 * drags a tail of earth, hostile to players. Its punches come down from overhead; it stretches its arms like rubber to
 * grab a player up to 8 blocks off, haul them in and hold them a moment; it scoops mud off the ground and hurls it in
 * small and big (slowing) balls; it swims fast, and leaps high by shoving off the ground with its arms, landing with a
 * slam that hurts everything around it but other Terrachios (it takes no fall damage). Every blow lands when the
 * model's own animation does. Drops clay, dirt and iron ingots.
 */
public class TerrachioEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrachio_biomes"));
    public static final double STRETCH_MIN = 3.5, STRETCH_RANGE = 8, THROW_MIN = 5, THROW_RANGE = 20, GIVE_UP = 32, PUNCH_REACH = 3.2;
    /**
     * What it is doing; a negative action is the same one with the left arm. LEAP and LAND are the great leap and its
     * slam; HOP and TOUCHDOWN an ordinary jump (or a fall) and its end, which do not keep it from moving on.
     */
    public static final int GRAB = 1, THROW = 2, PUNCH = 3, LEAP = 4, LAND = 5, HOP = 6, TOUCHDOWN = 7;
    /** The animations, in ticks: how long each lasts and when the hands close, let go, release the mud, strike and shove off. */
    public static final int GRAB_TICKS = 48, GRAB_CATCH = 17, GRAB_RELEASE = 39, THROW_TICKS = 36, THROW_SCOOP = 10, THROW_RELEASE = 23,
            PUNCH_TICKS = 20, PUNCH_HIT = 10, LEAP_PUSH = 6, LAND_TICKS = 22, TOUCHDOWN_TICKS = 12;
    public static final float SMALL_MUD = 7.8F, BIG_MUD = 14.3F, GRAB_DAMAGE = 2.6F;
    /** The landing of a leap: everything within 4.5 blocks (but other Terrachios) takes up to 13, less farther out. */
    public static final float SLAM_DAMAGE = 13, SLAM_RADIUS = 4.5F;
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.INT);
    /** How far the arms of a grab stretch, in the units of {@link TerrachioReach}. */
    private static final EntityDataAccessor<Float> STRETCH = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BIG_BALL = SynchedEntityData.defineId(TerrachioEntity.class, EntityDataSerializers.BOOLEAN);
    private int stretchCooldown = 40, throwCooldown = 30, leapCooldown = 40, actionTicks;
    private boolean leftArm;
    /** Whoever its hands hold. */
    private LivingEntity held;
    /** Ticks in the air since the shove of a leap, or -1 when it is not leaping. */
    private int flight = -1;
    /** Client: when the action under way began, in ticks of its own life, and the eased weight of the swimming pose. */
    public int actionStarted = -100;
    private float swimBlend, swimBlendO, lift, liftO;
    private final BodyPart tail = new BodyPart(this, 1.5F, 1.1F);
    private final BodyPart[] parts = {tail};

    public TerrachioEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 12;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the tail takes the id after its own, as the Ender Dragon's parts do
    }
    @Override public void setId(int id) { super.setId(id); tail.setId(id + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 15.6).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.ATTACK_KNOCKBACK, 1)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(NeoForgeMod.SWIM_SPEED, 2.2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(ACTION, 0); builder.define(STRETCH, 1F); builder.define(BIG_BALL, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GrabGoal());
        goalSelector.addGoal(2, new ThrowGoal());
        goalSelector.addGoal(3, new PunchGoal());
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.5));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    /** What it is doing: one of the constants above, or 0. */
    public int action() { return Math.abs(entityData.get(ACTION)); }
    public boolean withLeftArm() { return entityData.get(ACTION) < 0; }
    public float stretch() { return entityData.get(STRETCH); }
    public boolean bigBall() { return entityData.get(BIG_BALL); }
    /** Ticks since the action began (client). */
    public float sinceAction(float partial) { return tickCount - actionStarted + partial; }
    private void act(int action, boolean left) { actionTicks = 0; entityData.set(ACTION, left ? -action : action); }
    private void rest() { actionTicks = 0; held = null; entityData.set(ACTION, 0); }
    /** Only the end of an ordinary jump may be cut short by something else. */
    private boolean busy() { int action = action(); return action != 0 && action != TOUCHDOWN; }
    private void face(LivingEntity target, float step) {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step));
        yBodyRot = getYRot();
    }
    private boolean canReach(LivingEntity target, double min, double max) {
        double distance = distanceTo(target);
        return target.isAlive() && distance >= min && distance <= max && hasLineOfSight(target);
    }

    /** An action that holds it in place until it is over. */
    abstract class ActionGoal extends Goal {
        private final int action;
        ActionGoal(int action) { this.action = action; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canContinueToUse() { return action() == action; }
        @Override public void start() { getNavigation().stop(); }
        @Override public void stop() { if (action() == action) rest(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { if (getTarget() != null) getLookControl().setLookAt(getTarget(), 30, 30); }
    }
    /** Counts the action under way and does its part on the tick the animation reaches it. */
    private void tickAction(LivingEntity target) {
        if (!busy() && !onGround() && !isInWater() && fallDistance > 0.8F) act(HOP, false);   // it walked off an edge
        int action = action();
        if (action == 0) return;
        actionTicks++;
        switch (action) {
            case GRAB -> {
                if (target != null && actionTicks < GRAB_CATCH) { face(target, 15); aim(target); }
                if (actionTicks == GRAB_CATCH && target != null) grab(target);
                if (held != null) haul();
                if (actionTicks >= GRAB_TICKS) { rest(); stretchCooldown = 90 + random.nextInt(50); }
            }
            case THROW -> {
                if (target != null && actionTicks < THROW_RELEASE) face(target, 12);
                if (actionTicks == THROW_SCOOP - 2) scoop();
                if (actionTicks == THROW_RELEASE) hurl(target, bigBall());
                if (actionTicks >= THROW_TICKS) { rest(); throwCooldown = 45 + random.nextInt(40); }
            }
            case PUNCH -> {
                if (target != null && actionTicks < PUNCH_HIT) face(target, 15);
                if (actionTicks == PUNCH_HIT && target != null) punch(target);
                if (actionTicks >= PUNCH_TICKS) rest();
            }
            case LEAP -> { if (actionTicks == LEAP_PUSH) push(target); else if (flight < 0 && actionTicks > LEAP_PUSH) rest(); }
            case LAND -> { getNavigation().stop(); if (actionTicks >= LAND_TICKS) rest(); }   // it gathers itself before anything else
            case HOP -> { if (isInWater() || actionTicks > 100) rest(); else if (onGround() && actionTicks > 2) act(TOUCHDOWN, false); }
            case TOUCHDOWN -> { if (actionTicks >= TOUCHDOWN_TICKS) rest(); }
            default -> rest();
        }
    }

    // --- the punch ---
    /** It closes in and brings a fist down from overhead, one arm after the other. */
    class PunchGoal extends MeleeAttackGoal {
        PunchGoal() { super(TerrachioEntity.this, 1.1, true); }
        @Override public void tick() {
            if (!busy() || action() == HOP) { super.tick(); return; }
            getNavigation().stop();
            if (getTarget() != null) getLookControl().setLookAt(getTarget(), 30, 30);
        }
        @Override protected void checkAndPerformAttack(LivingEntity target) { if (!busy() && canPerformAttack(target)) startPunch(); }
    }
    public void startPunch() {
        leftArm = !leftArm;
        act(PUNCH, leftArm);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.5F);
    }
    @Override protected AABB getAttackBoundingBox() { return super.getAttackBoundingBox().inflate(PUNCH_REACH - 0.6 - 0.83 - getBbWidth() / 2, 0, PUNCH_REACH - 0.6 - 0.83 - getBbWidth() / 2); }
    /** The fist lands: it hits the target if it has not got out of the way. */
    private void punch(LivingEntity target) {
        double reach = PUNCH_REACH + target.getBbWidth() / 2 + 0.3;
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (!target.isAlive() || to.lengthSqr() > reach * reach || Math.abs(target.getY() - getY()) > getBbHeight() + 0.5
                || to.lengthSqr() > 0.01 && to.normalize().dot(BodyPart.offset(yBodyRot, 0, 0, 1)) < 0.4) return;
        doHurtTarget(target);
    }

    // --- the grab: arms like rubber ---
    class GrabGoal extends ActionGoal {
        GrabGoal() { super(GRAB); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && stretchCooldown == 0 && !busy() && canReach(target, STRETCH_MIN, STRETCH_RANGE);
        }
        @Override public void start() { super.start(); startGrab(getTarget()); }
    }
    public void startGrab(LivingEntity target) {
        if (target != null) aim(target);
        act(GRAB, false);
        playSound(SoundEvents.SLIME_JUMP, 1.2F, 0.6F);
    }
    /** The arms stretch just as far as the target is. */
    private void aim(LivingEntity target) {
        double distance = target.position().subtract(position()).horizontalDistance();
        entityData.set(STRETCH, (float) Mth.clamp(distance - 0.3 - TerrachioReach.BASE[GRAB_CATCH], 0.4, STRETCH_RANGE + 0.7 - TerrachioReach.BASE[GRAB_CATCH]));
    }
    /** The hands close on the target, if it is still within reach and in sight: it is held and hauled to the golem's feet. */
    public boolean grab(LivingEntity target) {
        if (!canReach(target, 0, STRETCH_RANGE + 0.8)) return false;
        if (action() != GRAB) { aim(target); act(GRAB, false); }
        actionTicks = GRAB_CATCH;
        held = target;
        target.hurt(damageSources().mobAttack(this), GRAB_DAMAGE);
        haul();
        playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.4F, 0.5F);
        playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
        return true;
    }
    /** What it holds goes where its fists go, until they open (or something tears it away). */
    private void haul() {
        int soon = Math.min(actionTicks + 4, GRAB_RELEASE);   // where they will be by the time its watchers see it there
        double ahead = Math.max(getBbWidth() / 2 + held.getBbWidth() / 2 + 0.1, TerrachioReach.BASE[soon] + stretch() * TerrachioReach.STRETCH[soon]);
        Vec3 way = position().add(BodyPart.offset(yBodyRot, 0, Math.max(0, TerrachioReach.UP[actionTicks] - held.getBbHeight() * 0.5), ahead)).subtract(held.position());
        if (actionTicks >= GRAB_RELEASE || !held.isAlive() || held.level() != level() || way.length() > 5) { held = null; return; }
        held.setDeltaMovement(way.scale(0.9));
        held.hurtMarked = true;
        held.fallDistance = 0;
        if (actionTicks == 26) playSound(SoundEvents.SLIME_ATTACK, 1.2F, 0.5F);
    }

    // --- the mud balls ---
    class ThrowGoal extends ActionGoal {
        ThrowGoal() { super(THROW); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && throwCooldown == 0 && !busy() && canReach(target, THROW_MIN, THROW_RANGE);
        }
        @Override public void start() { super.start(); startThrow(random.nextFloat() < 0.35F); }
    }
    public void startThrow(boolean big) { entityData.set(BIG_BALL, big); act(THROW, false); }
    /** Its right hand digs into the ground for mud. */
    private void scoop() {
        playSound(SoundEvents.MUD_BREAK, 1.2F, 0.6F);
        Vec3 hand = position().add(BodyPart.offset(yBodyRot, 1.3, 0.1, 1.2));
        if (level() instanceof ServerLevel server) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), hand.x, hand.y, hand.z, 14, 0.3, 0.1, 0.3, 0.1);
    }
    /** A ball of mud from its right hand, whipped forward from overhead, lobbed at the target (or ahead). */
    public MudBallEntity hurl(LivingEntity target, boolean big) {
        MudBallEntity ball = new MudBallEntity(level(), this, big);
        Vec3 from = position().add(BodyPart.offset(yBodyRot, 1.3, 2.9, 1.6));   // where the hand is when it lets go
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

    // --- the leap ---
    /** It leaps when its prey is up high or it is stuck against a wall, or now and then to close in. */
    private void tickLeap(LivingEntity target) {
        if (leapCooldown > 0 || target == null || busy() || !onGround() && !isInWater()) return;
        double distance = distanceTo(target);
        boolean above = target.getY() > getY() + 1.6 && distance < 10, stuck = horizontalCollision && getNavigation().isInProgress(), closeIn = distance > 4 && distance < 12 && random.nextInt(60) == 0;
        if (above || stuck || closeIn) leap();
    }
    public void leap() { act(LEAP, false); leapCooldown = 70 + random.nextInt(40); getNavigation().stop(); }
    /** The jumps it takes on its way, over a block or a gap. */
    @Override public void jumpFromGround() {
        super.jumpFromGround();
        if (!level().isClientSide && !busy()) act(HOP, false);
    }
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
    /** Coming down from a leap: on the ground it slams, in water it only splashes. */
    private void tickFlight() {
        if (flight < 0) return;
        flight++;
        if (flight < 4) return;   // still leaving the ground
        if (isInWater()) { flight = -1; if (action() == LEAP) rest(); return; }
        if (onGround()) { flight = -1; slam(); act(LAND, false); }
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
            if (PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), SLAM_DAMAGE * falloff, Release.EARTH)) {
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
        tail.place(0, 0, -2.2);
        if (!level().isClientSide) return;
        dragTail();
        liftO = lift;
        lift += ((action() == LEAP || action() == HOP ? (float) Mth.clamp((getY() - yo) * 1.4, -1, 1) : 0) - lift) * 0.4F;
        swimBlendO = swimBlend;
        swimBlend = Mth.approach(swimBlend, isInWater() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) > getBbHeight() * 0.5 ? 1 : 0, 0.12F);
    }
    /** Client: 1 shooting up in a jump, -1 plunging down, eased. */
    public float lift(float partial) { return Mth.lerp(partial, liftO, lift); }
    public float swimming(float partial) { return Mth.lerp(partial, swimBlendO, swimBlend); }
    /** It floats low in the water, only its head out (vanilla mobs float at 0.4). */
    @Override public double getFluidJumpThreshold() { return getBbHeight() * 0.6; }

    /** The tip of the tail ploughs the ground it is dragged over. */
    private void dragTail() {
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        if (!onGround() || isInWater() || moved < 0.03 || random.nextFloat() > moved * 6) return;
        Vec3 tip = position().add(BodyPart.offset(yBodyRot, (random.nextDouble() - 0.5) * 0.4, 0.1, -2.9));
        BlockState ground = level().getBlockState(BlockPos.containing(tip.x, getY() - 0.5, tip.z));
        if (!ground.isAir()) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), tip.x, tip.y, tip.z, 0, 0.08, 0);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key)) actionStarted = tickCount;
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
        tickAction(target);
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
        if (MobSpawnType.isSpawner(reason)) return true;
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
