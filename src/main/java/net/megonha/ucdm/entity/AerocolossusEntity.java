package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Aerocolossus, the Elemental Guardian of the Air: a celestial dragon of pearl-white scales and gold markings, a single
 * violet eye on its brow and wings of steel feather-blades, four times the span of a Flighter's. It hunts from the sky,
 * but comes down to walk and fight on its two legs when its prey stays on the ground, and takes off again when it flees. It
 * flies faster than every other guardian but Monochromatic and breaks a supersonic boom to run down even a player on
 * elytra; it regenerates like Gaia and tears through any block but bedrock to stay within reach of its prey. Its skills:
 * the Steel Wings (a series of glowing blade passes), the Ocular Energy Ray (a violet beam wider than Lord Golem's
 * Concentrated Ray that bores through anything), the Cyclone Dance (3 to 5 tornadoes), the Drill Dive (spinning like a
 * drill, down or straight ahead), Not One More Step (a scream that paralyses a huge cone) and the Soul Tornado (a
 * colossal blue-green tornado that grows with every kill and heals it).
 */
public class AerocolossusEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.AEROCOLOSSUS, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.AEROCOLOSSUS_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SUPERSONIC = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPINNING = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> TILT = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> GROUNDED = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int STEEL_WINGS = 1, EYE_BEAM = 2, CYCLONES = 3, DRILL = 4, SCREAM = 5, SOUL_TORNADO = 6, ABILITY_COUNT = 7;
    public static final int STEEL_WINDUP = 20, STEEL_AIM = 8, STEEL_DASH = 26;
    public static final int BEAM_CHARGE = 30, BEAM_END = BEAM_CHARGE + 80, BEAM_CAST = BEAM_END + 6;
    public static final int CYCLONE_LAUNCH = 22, CYCLONE_GAP = 5, CYCLONE_CAST = 52;
    public static final int DRILL_RISE = 24, DRILL_RUN = 46, DRILL_OUT = 20;
    public static final int SCREAM_AT = 20, SCREAM_CAST = 50;
    public static final int SOUL_RAISE = 40, SOUL_CAST = 60;
    static final double DASH_SPEED = 3.2, HALF_SPAN = 10.5, BEAM_RANGE = 96, BEAM_RADIUS = 3.2, DRILL_SPEED = 2.4, DRILL_RADIUS = 3.2,
            SCREAM_RANGE = 48, SCREAM_COS = Math.cos(Math.toRadians(40)), CRUISE = 0.7, SUPERSONIC_MIN = 6, SUPERSONIC_MAX = 10,
            WALK = 0.32, LAND_SPEED = 0.55, TAKEOFF_CLIMB = 0.75;
    /** Ticks it climbs after leaving the ground; the least it stays in the air before landing again, or on the ground. */
    static final int TAKEOFF_TICKS = 14, MIN_FLIGHT = 160, MIN_GROUND = 100;
    public static final int PARALYSIS_TICKS = 200;
    /** The renderer draws the model 2.22 times its size: its 151 px wingspan becomes 21 blocks, four times a Flighter's. */
    public static final float SCALE = 2.22F;
    static final double PX = SCALE / 16.0;
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.65F, 0.3F, 1F), 2.2F),
            STEEL = new DustParticleOptions(new Vector3f(0.85F, 0.9F, 1F), 1.6F);

    public final AnimationState attackAnimation = new AnimationState();
    /** Client: ticks into the cast shown, and the eased blends the model reads. */
    public int shownCast, clientCastTicks;
    private float tiltO, tiltC, speedO, speedC, spin, spinO;
    /** Client: the eased pose the model reads (indices below), the wingbeat's phase and the stride's, each integrated a tick at a time so nothing ever jumps. */
    public static final int DEPTH = 0, LIFT = 1, SWEEP = 2, FOLD = 3, TUCK = 4, STAND = 5, WALKING = 6, BANK = 7;
    private static final float[] EASE = {0.12F, 0.12F, 0.12F, 0.2F, 0.1F, 0.15F, 0.2F, 0.1F};
    private final float[] poseC = new float[8], poseO = new float[8];
    private float rateC = 0.2F, phase, phaseO, stride, strideO;
    private int biteTicks;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeCooldown, lastHurtSound = -100, passes, pass, phaseStart, launched, boomCooldown;
    private boolean horizontal, landing;
    private int modeTicks, takeoffTicks, stepTicks;
    private Vec3 aim, dashFrom, dashDirection;
    private final Set<UUID> struck = new HashSet<>();

    public AerocolossusEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); setNoGravity(true); moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 10, true); xpReward = 1500; Config.initialize(this);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 5000).add(Attributes.ATTACK_DAMAGE, 430)
                .add(Attributes.ARMOR, 50).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FLYING_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.ENTITY_INTERACTION_RANGE, 3).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(SUPERSONIC, false); builder.define(SPINNING, false); builder.define(TILT, 0F); builder.define(GROUNDED, false);
    }
    @Override protected void registerGoals() { }

    // --- State ---
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int castTicks() { return level().isClientSide ? clientCastTicks : castTicks; }
    public boolean supersonic() { return entityData.get(SUPERSONIC); }
    public boolean spinning() { return entityData.get(SPINNING); }
    /** On its feet: it came down from the sky to walk and fight on the ground. */
    public boolean grounded() { return entityData.get(GROUNDED); }
    public boolean landing() { return landing; }
    /** Client: one of the eased pose values (DEPTH, LIFT, ...). */
    public float pose(int index, float partial) { return Mth.lerp(partial, poseO[index], poseC[index]); }
    /** Client: the wingbeat's phase, in radians. */
    public float wingPhase(float partial) { return Mth.lerp(partial, phaseO, phase); }
    /** Client: the stride's phase, in radians. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** Client: nose down (positive) or up, in degrees, eased. */
    public float tilt(float partial) { return Mth.lerp(partial, tiltO, tiltC); }
    /** Client: 0 cruising, 1 supersonic (wings swept back), eased. */
    public float speedBlend(float partial) { return Mth.lerp(partial, speedO, speedC); }
    /** Client: the drill's spin about its long axis, in degrees. */
    public float spin(float partial) { return Mth.lerp(partial, spinO, spin); }
    /** Client: how bright the steel wings burn (0 to 1). */
    public float wingGlow(float partial) {
        if (cast() != STEEL_WINGS) return 0;
        return Mth.clamp((clientCastTicks + partial) / STEEL_WINDUP, 0, 1);
    }
    /** Client: the jaw's snap (0 to 1 and back) while it bites. */
    public float bite(float partial) { return biteTicks <= 0 ? 0 : Mth.sin(Mth.clamp((10 - biteTicks + partial) / 10F, 0, 1) * Mth.PI); }
    float skill(String name) { return Config.AEROCOLOSSUS.skill(name); }

    boolean withinReach(LivingEntity target, double extra) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + extra).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(UCDM.AEROCOLOSSUS_BITE.get(), 3, 0.8F + random.nextFloat() * 0.2F);
        victim.invulnerableTime = 0;
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    /** Its Steel Wings, for the echo of light Monochromatic calls. */
    void echoWings() { entityData.set(CAST, STEEL_WINGS); }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); biteTicks = 10; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 forward() { return Vec3.directionFromRotation(0, yBodyRot); }
    /** A point on the body: right, up and forward in blocks from its feet. */
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = forward(), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** The single eye on its brow (48 px up, 33 px ahead of its feet in the model). */
    public Vec3 eye() { return local(0, 48 * PX, 33.5 * PX); }
    Vec3 core() { return position().add(0, 24 * PX, 0); }

    // --- Main loop ---
    @Override public void tick() {
        setNoGravity(isAlive());   // dead, it falls out of the sky
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; modeTicks++;
        if (grounded()) settle();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.AEROCOLOSSUS.regeneration());
        if (meleeCooldown > 0) meleeCooldown--;
        if (boomCooldown > 0) boomCooldown--;
        if (tickCount % 16 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 4, 0.8F + random.nextFloat() * 0.1F);
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); setSupersonic(false); settleTilt(0); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null || !BossTargeting.validVictim(this, target)) {
            setSupersonic(false); settleTilt(0); landing = false;
            if (isNoAi()) return;
            if (grounded()) { if (modeTicks > MIN_GROUND) takeOff(); return; }
            if (!climb(server)) soar(server);
            return;
        }
        if (isNoAi()) return;
        if (grounded()) {
            walkTo(server, target);
            if (shouldTakeOff(server, target)) takeOff();
        } else if (climb(server)) {
            settleTilt(-25);
        } else if (landing) {
            descend(server, target);
        } else {
            pursue(server, target);
            if (shouldLand(server, target)) landing = true;
        }
        if (meleeCooldown == 0 && withinReach(target, 0)) { doHurtTarget(target); meleeCooldown = 20; }
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        chooseAbility(target);
    }
    private void clientTick() {
        if (cast() != 0 && cast() != shownCast) { shownCast = cast(); clientCastTicks = 0; }
        if (cast() != 0) clientCastTicks++; else { clientCastTicks = 0; shownCast = 0; }
        if (biteTicks > 0) biteTicks--; else attackAnimation.stop();
        tiltO = tiltC; tiltC = Mth.approachDegrees(tiltC, entityData.get(TILT), 6);
        speedO = speedC; speedC = Mth.approach(speedC, supersonic() || cast() == DRILL ? 1 : 0, 0.1F);
        animatePose();
        spinO = spin; if (spinning()) spin += 50; else if (spin % 360 != 0) { spin = Mth.approach(spin, (float) Math.ceil(spin / 360) * 360, 30); }
        if (spin >= 3600 && !spinning()) { spin -= 3600; spinO -= 3600; }
        // Wisps of cloud trailing from the wingtips, and the eye's violet glimmer.
        if (random.nextInt(3) == 0) for (int side : new int[]{-1, 1}) {
            Vec3 tip = local(side * 10, 3, -1.5);
            level().addParticle(ParticleTypes.CLOUD, tip.x, tip.y, tip.z, 0, 0, 0);
        }
        if (random.nextInt(5) == 0) { Vec3 e = eye(); level().addParticle(VIOLET, e.x, e.y, e.z, 0, 0.02, 0); }
        if (wingGlow(0) > 0.5F) for (int side : new int[]{-1, 1}) {
            Vec3 tip = local(side * (4 + random.nextDouble() * 6.5), 3.2, -0.5);
            level().addParticle(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 0, 0, 0);
        }
    }
    /**
     * Client: eases the pose toward what it is doing now, so a cast that starts or ends, or a change of speed, blends in
     * over a few ticks instead of snapping; the wingbeat's phase advances by its (eased) rate, never jumping.
     */
    private void animatePose() {
        int c = cast(); float t = clientCastTicks, fast = speedC;
        boolean ground = grounded();
        double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        // cruising: slow, deep, heavy beats; supersonic: quicker, shallower, the wings swept back
        float rate = 0.19F + 0.1F * fast, depth = 0.5F * (1 - 0.6F * fast), lift = 0.05F, sweep = -0.55F * fast, fold = 0;
        switch (c) {
            case STEEL_WINGS -> {   // spread flat and rigid like two blades, swept slightly forward
                float k = Mth.clamp(t / STEEL_WINDUP, 0, 1);
                rate = Mth.lerp(k, rate, 0.1F); depth = Mth.lerp(k, depth, 0.03F); lift = Mth.lerp(k, lift, -0.04F); sweep = Mth.lerp(k, sweep, 0.12F);
            }
            case CYCLONES -> { rate = 0.34F; depth = 0.8F; lift = 0.18F; }      // great gusting beats
            case DRILL -> { fold = spinning() || t > DRILL_RISE ? 1 : 0.3F; rate = 0.3F; }
            case SOUL_TORNADO -> { rate = 0.12F; depth = 0.22F; lift = t < SOUL_CAST - 8 ? 0.75F : 0; }
            case SCREAM -> { rate = 0.14F; depth = 0.12F; lift = t >= SCREAM_AT - 4 ? -0.25F : 0.1F; sweep = -0.35F; }
            case EYE_BEAM -> { rate = 0.15F; depth = 0.2F; }
            default -> {
                if (!ground && dy > 0.2) { rate = 0.27F; depth = 0.7F; lift = 0.1F; }   // climbing: powerful strokes
                else if (!ground && fast < 0.3F && (dy < -0.1 || Mth.sin(tickCount * 0.012F + getId()) > 0.6F)) {
                    rate = 0.08F; depth = 0.04F; lift = 0.12F;                         // gliding: wings held wide, barely trimming
                }
            }
        }
        if (ground && c != 0) { depth = Math.min(depth, 0.45F); lift += 0.15F; }   // the tips must clear the ground
        float turn = Mth.wrapDegrees(yBodyRot - yBodyRotO);
        float[] target = {depth, lift, sweep, fold, ground && c == 0 ? 1 : 0, ground ? 1 : 0,
                ground ? Mth.clamp((float) moved / 0.25F, 0, 1) : 0, ground ? 0 : Mth.clamp(-turn * 2.5F, -28, 28)};
        for (int i = 0; i < poseC.length; i++) { poseO[i] = poseC[i]; poseC[i] += (target[i] - poseC[i]) * EASE[i]; }
        rateC += (rate - rateC) * 0.1F;
        phaseO = phase; phase += rateC;
        strideO = stride; if (ground) stride += (float) Math.min(moved, 0.6) * 1.15F;
        float wrap = Mth.TWO_PI * 64;
        if (phase > wrap) { phase -= wrap; phaseO -= wrap; }
        if (stride > wrap) { stride -= wrap; strideO -= wrap; }
    }
    void setSupersonic(boolean on) {
        if (on == supersonic()) return;
        entityData.set(SUPERSONIC, on);
        if (on && boomCooldown == 0 && level() instanceof ServerLevel server) {   // the sound barrier breaks
            Vec3 c = core();
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 60, 3, 1.5, 3, 0.4);
            playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 8, 0.9F + random.nextFloat() * 0.2F);
            boomCooldown = 60;
        }
    }
    void settleTilt(float wanted) {
        if (grounded()) wanted = Mth.clamp(wanted, -8, 8);   // on its feet it can only lift or lower its chest a little
        entityData.set(TILT, Mth.approachDegrees(entityData.get(TILT), wanted, 8));
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    /** Turns toward a heading gradually (at most {@code rate} degrees a tick), the way a huge flyer banks. */
    private void turnToward(Vec3 point, float rate) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.approachDegrees(yBodyRot, (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90, rate);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    static float pitchOf(Vec3 motion) { return (float) Math.toDegrees(Math.atan2(-motion.y, Math.sqrt(motion.horizontalDistanceSqr()))); }

    /** The chase: cruising close to its prey, or supersonic when it is far or flees on elytra (it leads the flight). */
    void pursue(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean fast = distance > 28 || target.isFallFlying();
        setSupersonic(fast);
        Vec3 goal;
        double speed;
        if (fast) {
            speed = Mth.clamp(target.getDeltaMovement().length() + 2, SUPERSONIC_MIN, SUPERSONIC_MAX);
            goal = target.position().add(target.getDeltaMovement().scale(6)).add(0, 1, 0);
        } else {
            speed = CRUISE;
            goal = target.position().add(0, 1, 0);
        }
        turnToward(goal, fast ? 18 : 9);
        Vec3 difference = goal.subtract(position());
        if (withinReach(target, -1) || difference.lengthSqr() < 0.25) { settleTilt(0); return; }
        Vec3 motion = difference.normalize().scale(Math.min(speed, difference.length()));
        settleTilt(fast ? Mth.clamp(pitchOf(motion), -40, 40) : 0);
        flyStep(server, motion, true);
        if (fast) {
            Vec3 c = core();
            server.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6, 2, 1, 2, 0.05);
            for (int side : new int[]{-1, 1}) { Vec3 tip = local(side * 10, 3, -1); server.sendParticles(ParticleTypes.CLOUD, tip.x, tip.y, tip.z, 2, 0.2, 0.2, 0.2, 0); }
        }
    }
    /** With no prey it circles slowly in the sky above where it is, keeping out of the trees. */
    private void soar(ServerLevel server) {
        int ground = server.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
        double angle = tickCount * 0.01;
        Vec3 heading = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        double rise = getY() < ground + 18 ? 0.3 : getY() > ground + 40 ? -0.2 : 0;
        Vec3 motion = heading.scale(0.35).add(0, rise, 0);
        faceTarget(position().add(heading));
        flyStep(server, motion, false);
    }
    /** One step of flight; if a block is in the way it smashes through it (never bedrock or unbreakable blocks). */
    boolean flyStep(ServerLevel server, Vec3 motion, boolean smash) {
        if (getY() + motion.y < server.getMinBuildHeight() + 1 || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) motion = new Vec3(motion.x, 0, motion.z);
        if (!server.hasChunkAt(BlockPos.containing(position().add(motion)))) return false;
        AABB swept = getBoundingBox().expandTowards(motion).deflate(1.0E-5);
        if (!server.noCollision(this, swept)) { if (!smash) return false; carve(server, swept, 260); }
        Vec3 start = position();
        noPhysics = smash && !server.noCollision(this, swept);   // what it could not break (bedrock) does not trap it either
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        noPhysics = false;
        return position().distanceToSqr(start) > 1.0E-6;
    }
    // --- On the ground ---
    /** The top of the first solid block under a point (trees do not count: it sweeps them aside), or far below if none is near. */
    double groundLevel(ServerLevel server, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        for (int i = 0; i < 96 && pos.getY() >= server.getMinBuildHeight(); i++, pos.move(0, -1, 0)) {
            BlockState state = server.getBlockState(pos);
            if (state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.LOGS)) continue;
            var shape = state.getCollisionShape(server, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return at.y - 96;
    }
    /** Its weight keeps it down: while grounded it drops onto whatever is beneath it. */
    private void settle() {
        if (onGround()) return;
        move(MoverType.SELF, new Vec3(0, -0.8, 0)); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
    }
    /** Worth coming down for: its prey is on the ground, close, and it has been in the air a while. */
    boolean shouldLand(ServerLevel server, LivingEntity target) {
        if (supersonic() || modeTicks < MIN_FLIGHT || target.isFallFlying() || !target.onGround()) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        return dx * dx + dz * dz < 36 * 36 && target.getY() - groundLevel(server, target.position()) < 3 && random.nextInt(50) == 0;
    }
    /** Back to the sky: its prey flew off, climbed out of reach, ran too far, or it simply had enough of walking. */
    boolean shouldTakeOff(ServerLevel server, LivingEntity target) {
        if (modeTicks < 20) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        return target.isFallFlying() || target.getY() - getY() > 8 || target.getY() - groundLevel(server, target.position()) > 5
                || dx * dx + dz * dz > 44 * 44 || modeTicks > MIN_GROUND * 3 && random.nextInt(120) == 0;
    }
    /** Gliding down to land a few blocks short of its prey; it touches down with a thud that shakes the ground. */
    void descend(ServerLevel server, LivingEntity target) {
        setSupersonic(false);
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1);
        double distance = toward.length();
        Vec3 spot = distance < 1.0E-3 ? position() : target.position().subtract(toward.scale(Math.min(distance, 7) / distance));
        double ground = groundLevel(server, position());
        turnToward(target.position(), 8);
        Vec3 across = spot.subtract(position()).multiply(1, 0, 1);
        if (across.length() > LAND_SPEED) across = across.normalize().scale(LAND_SPEED);
        double height = getY() - ground;
        Vec3 motion = new Vec3(across.x, -Mth.clamp(height * 0.12, 0.15, 0.9), across.z);
        settleTilt(height < 6 ? -14 : 8);   // nose down on the glide, then flaring up to land
        carve(server, getBoundingBox().expandTowards(motion).setMinY(ground + 0.05), 220);   // trees and such are swept aside
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (onGround() || verticalCollision || getY() <= ground + 0.05) touchDown(server);
    }
    void touchDown(ServerLevel server) {
        landing = false; modeTicks = 0; entityData.set(GROUNDED, true); setSupersonic(false); settleTilt(0); settle();
        playSound(SoundEvents.HOSTILE_BIG_FALL, 5, 0.5F);
        playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.6F);
        BlockState below = server.getBlockState(blockPosition().below());
        for (int i = 0; i < 24; i++) {   // a ring of dust and cloud thrown out by its wings
            double a = i * Math.PI * 2 / 24;
            Vec3 p = position().add(Math.cos(a) * 5, 0.3, Math.sin(a) * 5);
            server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, Math.cos(a), 0.05, Math.sin(a), 0.6);
            if (!below.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), p.x, p.y, p.z, 2, 0.4, 0.1, 0.4, 0.1);
        }
    }
    /** A few strong beats and it is off the ground again. */
    void takeOff() {
        if (!grounded()) return;
        entityData.set(GROUNDED, false); landing = false; modeTicks = 0; takeoffTicks = TAKEOFF_TICKS;
        playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.55F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 40, 5, 0.3, 5, 0.25);
    }
    /** The climb after taking off; false once it is over. */
    private boolean climb(ServerLevel server) {
        if (takeoffTicks <= 0) return false;
        takeoffTicks--;
        flyStep(server, new Vec3(0, TAKEOFF_CLIMB, 0).add(forward().scale(0.25)), true);
        return true;
    }
    /** It walks after its prey on its two legs, the folded wings at its sides, smashing through whatever blocks its way. */
    void walkTo(ServerLevel server, LivingEntity target) {
        turnToward(target.position(), 7);
        settleTilt(0);
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1);
        if (withinReach(target, -1) || toward.lengthSqr() < 1) return;
        Vec3 step = forward().scale(Math.min(WALK, toward.length()));
        move(MoverType.SELF, new Vec3(step.x, -0.5, step.z)); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (horizontalCollision) carve(server, getBoundingBox().setMinY(getY() + 1.05).expandTowards(step.x * 4, 0, step.z * 4), 260);
        if (++stepTicks >= 12) {   // heavy footfalls
            stepTicks = 0;
            playSound(SoundEvents.RAVAGER_STEP, 3, 0.45F);
            BlockState below = server.getBlockState(blockPosition().below());
            if (!below.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.1, getZ(), 12, 1.5, 0.05, 1.5, 0.1);
        }
    }

    /** Every breakable block (no inventories, no bedrock) in the box is gone; returns how many. */
    int carve(ServerLevel server, AABB box, int budget) {
        int gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (gone >= budget) break;
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (gone % 9 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
            gone++;
        }
        return gone;
    }
    /** Every breakable block within a sphere; returns how many. */
    int carveSphere(ServerLevel server, Vec3 center, double radius, int budget) {
        int gone = 0, r = Mth.ceil(radius);
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (gone >= budget) break;
            if (pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (gone % 7 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
            gone++;
        }
        return gone;
    }

    // --- Ability selection ---
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = BossTargeting.canSee(this, target);
        float health = getHealth() / getMaxHealth();
        if (health < 0.6F && ready(SOUL_TORNADO) && random.nextFloat() < 0.1F) begin(SOUL_TORNADO, 3600);
        else if (distance <= 64 && ready(STEEL_WINGS) && random.nextFloat() < 0.25F) begin(STEEL_WINGS, 500);
        else if (visible && distance <= BEAM_RANGE - 6 && ready(EYE_BEAM) && random.nextFloat() < 0.3F) begin(EYE_BEAM, 420);
        else if (distance <= 48 && ready(CYCLONES) && random.nextFloat() < 0.3F) begin(CYCLONES, 360);
        else if (distance <= SCREAM_RANGE - 8 && ready(SCREAM) && random.nextFloat() < 0.2F) begin(SCREAM, 600);
        else if (distance <= 64 && ready(DRILL) && random.nextFloat() < 0.25F) begin(DRILL, 460);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        setSupersonic(false); entityData.set(SPINNING, false);
        aim = dashFrom = dashDirection = null; struck.clear(); launched = 0; pass = 0; phaseStart = 0; takeoffTicks = 0;
        LivingEntity target = getTarget();
        if (ability == STEEL_WINGS) takeOff();   // the blades need the sky
        switch (ability) {
            case STEEL_WINGS -> { passes = 3 + random.nextInt(3); playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 6, 0.8F); }
            case EYE_BEAM -> playSound(SoundEvents.BEACON_POWER_SELECT, 6, 0.5F);
            case CYCLONES -> { passes = 3 + random.nextInt(3); playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 6, 1.1F); }
            case DRILL -> { horizontal = grounded() || target == null || Math.abs(target.getY() - getY()) < 6 && random.nextFloat() < 0.5F || random.nextFloat() < 0.3F;
                playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 6, 1.3F); }
            case SCREAM -> playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.6F);
            case SOUL_TORNADO -> playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 8, 0.7F);
            default -> { }
        }
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case STEEL_WINGS -> tickSteelWings(server, target);
            case EYE_BEAM -> tickBeam(server, target);
            case CYCLONES -> tickCyclones(server, target);
            case DRILL -> tickDrill(server, target);
            case SCREAM -> tickScream(server, target);
            case SOUL_TORNADO -> tickSoulTornado(server, target);
            default -> endCast();
        }
    }
    void endCast() {
        if (cast() == EYE_BEAM) EnergyBeams.stopSound(this);
        entityData.set(CAST, 0); entityData.set(SPINNING, false); globalCooldown = 16; aim = dashFrom = dashDirection = null; struck.clear();
    }

    // --- Asas de Aço ---
    /**
     * The wings glow white-hot, then it makes 3 to 5 passes at supersonic speed straight through its prey: everything
     * under the span of its wings (21 blocks) is cut as by two knives through bread, 300 damage per pass, and the blocks
     * in the plane of the wings are sliced away.
     */
    private void tickSteelWings(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        settleTilt(0);
        if (castTicks < STEEL_WINDUP) {   // the blades kindle
            turnToward(target.position(), 12);
            if (getY() < groundLevel(server, position()) + 5) flyStep(server, new Vec3(0, 0.45, 0), true);   // up off the ground first
            if (castTicks % 4 == 0) playSound(SoundEvents.GRINDSTONE_USE, 3, 1.4F);
            phaseStart = castTicks + 1;
            return;
        }
        int t = castTicks - phaseStart;
        if (dashDirection == null) {   // aiming: banking round to face its prey
            turnToward(target.position(), 20);
            if (t < STEEL_AIM) return;
            Vec3 to = target.position().add(0, 1 - 3.2, 0).subtract(position());   // the wings (3.2 blocks up) pass at its prey's chest
            dashDirection = to.lengthSqr() < 0.01 ? forward() : to.normalize();
            dashFrom = position(); aim = target.position(); struck.clear();
            faceTarget(position().add(dashDirection));
            playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 6, 1.2F);
            phaseStart = castTicks; return;
        }
        Vec3 motion = dashDirection.scale(DASH_SPEED);
        settleTilt(Mth.clamp(pitchOf(motion), -35, 35));
        Vec3 before = position();
        AABB blades = wingPlane(motion);
        carve(server, blades, 200);
        flyStep(server, motion, true);
        slice(server, before, position());
        for (int side : new int[]{-1, 1}) {
            Vec3 tip = local(side * HALF_SPAN, 3.2, 0);
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
            server.sendParticles(STEEL, tip.x, tip.y, tip.z, 3, 0.3, 0.1, 0.3, 0);
        }
        double travelled = dashFrom.distanceTo(position()), wanted = dashFrom.distanceTo(aim) + 22;
        if (travelled >= wanted || t >= STEEL_DASH) {
            dashDirection = null; phaseStart = castTicks;
            if (++pass >= passes) endCast();
        }
    }
    /** The thin slab the wings sweep this tick, 21 blocks across at the height of the wings. */
    AABB wingPlane(Vec3 motion) {
        Vec3 a = local(-HALF_SPAN, 2.4, 0), b = local(HALF_SPAN, 4.4, 0);
        return new AABB(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z))
                .inflate(0.5, 0, 0.5).expandTowards(motion);
    }
    /** Everything under the wings between two points of a pass takes the cut, once a pass. */
    int slice(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from); double length = path.length();
        Vec3 direction = length < 1.0E-4 ? forward() : path.scale(1 / length), side = new Vec3(-direction.z, 0, direction.x);
        if (side.lengthSqr() < 1.0E-4) side = new Vec3(1, 0, 0); else side = side.normalize();
        int hits = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(HALF_SPAN + 1, 5, HALF_SPAN + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(from);
            double along = offset.dot(direction), across = Math.abs(offset.dot(side)), up = victim.getBoundingBox().getCenter().y - (from.y + 3.2 + direction.y * Math.max(0, Math.min(length, along)));
            if (along < -3 || along > length + 3 || across > HALF_SPAN + victim.getBbWidth() / 2 || Math.abs(up) > 2.5 + victim.getBbHeight() / 2) continue;
            if (!struck.add(victim.getUUID())) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("steel_wings"))) {
                hits++;
                victim.knockback(1.2, -side.x * Math.signum(offset.dot(side)), -side.z * Math.signum(offset.dot(side)));
                server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.6), victim.getZ(), 3, 0.5, 0.3, 0.5, 0);
                server.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, getSoundSource(), 3, 0.6F);
            }
        }
        return hits;
    }

    // --- Raio de Energia Ocular ---
    /**
     * A violet ray from its single eye after its prey, for 4 seconds: 125 damage per tick to everything in the beam
     * (ignoring invulnerability), wider than Lord Golem's Concentrated Ray and reaching further (96 blocks); every block
     * the beam touches but bedrock is disintegrated, so it bores through hills and walls after its prey.
     */
    private void tickBeam(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        Vec3 wanted = target.position().add(0, target.getBbHeight() * 0.5, 0);
        aim = aim == null ? wanted : aim.lerp(wanted, 0.1);
        faceTarget(aim);
        Vec3 from = eye();
        settleTilt(Mth.clamp(pitchOf(aim.subtract(from)) * 0.5F, -25, 25));
        if (castTicks < BEAM_CHARGE) {   // the light gathers in the eye
            for (int i = 0; i < 6; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = from.add(dir.scale(3.5)), v = dir.scale(-0.3);
                server.sendParticles(VIOLET, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            if (castTicks == BEAM_CHARGE - 1) EnergyBeams.startSound(this, 0.55F);
            return;
        }
        if (castTicks <= BEAM_END) fireBeam(server, from, aim);
        if (castTicks >= BEAM_CAST) endCast();
    }
    /** One tick of the ray from {@code from} toward {@code toward}; returns where it ended. */
    Vec3 fireBeam(ServerLevel server, Vec3 from, Vec3 toward) {
        Vec3 direction = toward.subtract(from).normalize(), far = from.add(direction.scale(BEAM_RANGE));
        BlockHitResult block = server.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192,
                new ElectroniteArcPayload(getId(), ElectroniteArcPayload.AERO_BEAM, ElectroniteArcPayload.AERO_EYE, -1, from, end, 3));
        double length = from.distanceTo(end);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(BEAM_RADIUS + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double along = offset.dot(direction);
            if (along < 0 || along > length + victim.getBbWidth()) continue;
            if (offset.subtract(direction.scale(along)).length() > BEAM_RADIUS + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2) continue;
            EnergyBeams.hit(this, victim, skill("eye_beam"), 0);
        }
        if (block.getType() == HitResult.Type.BLOCK) {   // the ray bores on: the whole width of the beam around its tip is disintegrated
            int gone = 0;
            for (int step = 0; step <= 4 && gone < 320; step++) gone += carveSphere(server, end.add(direction.scale(step * 1.5)), BEAM_RADIUS + 0.4, 320 - gone);
            server.sendParticles(VIOLET, end.x, end.y, end.z, 8, 1, 1, 1, 0.05);
            server.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 4, 0.8, 0.8, 0.8, 0.1);
        }
        return end;
    }

    // --- Dança dos Ciclones ---
    /** It beats its wings and sends 3 to 5 tornadoes along the ground at its prey (and whoever stands near it). */
    private void tickCyclones(ServerLevel server, LivingEntity target) {
        if (target != null) turnToward(target.position(), 10);
        settleTilt(-10);
        if (castTicks % 8 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.7F);
        if (castTicks < CYCLONE_LAUNCH) {
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2, getZ(), 10, 8, 1, 8, 0.15);
            return;
        }
        if (launched < passes && (castTicks - CYCLONE_LAUNCH) % CYCLONE_GAP == 0 && target != null) {
            List<LivingEntity> preys = server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(24), e -> BossTargeting.validVictim(this, e));
            LivingEntity prey = preys.isEmpty() ? target : preys.get(launched % preys.size());
            float offset = (launched - (passes - 1) / 2F) * 22;
            Vec3 start = groundBelow(server, local(0, 0, 6));
            Vec3 heading = prey.position().subtract(start).multiply(1, 0, 1);
            heading = heading.lengthSqr() < 0.01 ? forward() : heading.normalize();
            heading = heading.yRot((float) Math.toRadians(offset));
            AerocolossusTornadoEntity tornado = UCDM.AEROCOLOSSUS_TORNADO.get().create(server);
            if (tornado != null) {
                tornado.setupCyclone(this, prey, heading, skill("cyclones"));
                tornado.moveTo(start.x, start.y, start.z, 0, 0);
                server.addFreshEntity(tornado);
                server.playSound(null, start.x, start.y, start.z, UCDM.AEROCOLOSSUS_TORNADO_SOUND.get(), getSoundSource(), 4, 0.9F + random.nextFloat() * 0.2F);
            }
            launched++;
        }
        if (castTicks >= CYCLONE_CAST) endCast();
    }
    static Vec3 groundBelow(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point);
        int surface = server.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return new Vec3(point.x, Math.min(point.y, surface), point.z);
    }

    // --- Mergulho da Broca ---
    /**
     * It climbs above its prey and dives spinning like a drill, 40 damage per tick to all it touches and a tunnel through
     * everything in its way; or it spins straight ahead, digging through the land like a Stonestake.
     */
    private void tickDrill(ServerLevel server, LivingEntity target) {
        if (dashDirection == null) {
            if (target == null || !target.isAlive()) { endCast(); return; }
            if (!horizontal && castTicks < DRILL_RISE) {   // up, above its prey
                Vec3 above = target.position().add(0, 24, 0);
                turnToward(target.position(), 15);
                settleTilt(-30);
                Vec3 d = above.subtract(position());
                if (d.lengthSqr() > 1) flyStep(server, d.normalize().scale(Math.min(2.2, d.length())), true);
                return;
            }
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.5 - 3, 0).subtract(position());
            if (horizontal) to = to.multiply(1, 0.15, 1);
            dashDirection = to.lengthSqr() < 0.01 ? forward() : to.normalize();
            dashFrom = position(); aim = target.position(); phaseStart = castTicks;
            faceTarget(position().add(dashDirection));
            entityData.set(SPINNING, true); entityData.set(GROUNDED, false); landing = false; modeTicks = 0;
            playSound(UCDM.AEROCOLOSSUS_DRILL.get(), 6, 0.8F);
        }
        int t = castTicks - phaseStart;
        if (t < DRILL_RUN) {
            Vec3 motion = dashDirection.scale(horizontal ? DRILL_SPEED * 0.8 : DRILL_SPEED);
            settleTilt(Mth.clamp(pitchOf(motion), -80, 80));
            carveSphere(server, core().add(dashDirection.scale(3)), DRILL_RADIUS + 0.5, 240);
            carveSphere(server, core(), DRILL_RADIUS, 120);
            flyStep(server, motion, true);
            if (t % 6 == 0) playSound(UCDM.AEROCOLOSSUS_DRILL.get(), 4, 0.7F + random.nextFloat() * 0.2F);
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 3, getZ(), 6, 2, 2, 2, 0.15);
            drillContact(server);
            // down to 8 blocks below where its prey stood, or across: then it is through
            boolean through = horizontal ? dashFrom.distanceTo(position()) > dashFrom.distanceTo(aim) + 16 : getY() < aim.y - 8;
            if (through) phaseStart = castTicks - DRILL_RUN;
            return;
        }
        entityData.set(SPINNING, false);
        settleTilt(-40);
        carveSphere(server, core().add(0, 3, 0), DRILL_RADIUS, 160);
        flyStep(server, new Vec3(0, 1.6, 0).add(forward().scale(0.6)), true);
        if (t >= DRILL_RUN + DRILL_OUT) endCast();
    }
    /** 40 a tick to all that touch its spinning body (ignoring invulnerability). */
    int drillContact(ServerLevel server) {
        int hits = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.5), e -> BossTargeting.validVictim(this, e))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("drill"))) {
                hits++;
                Vec3 push = victim.position().subtract(position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 0.01) { push = push.normalize().scale(0.6); victim.setDeltaMovement(push.x, 0.4, push.z); victim.hurtMarked = true; }
            }
        }
        return hits;
    }

    // --- Nem Mais um Passo ---
    /**
     * It draws breath and screams so loud that everything in a huge cone in front of it (48 blocks, 80 degrees wide) is
     * hurled away and paralysed for 10 seconds, with weakness and nausea.
     */
    private void tickScream(ServerLevel server, LivingEntity target) {
        if (target != null) turnToward(target.position(), 12);
        settleTilt(target == null ? 0 : Mth.clamp(pitchOf(target.position().subtract(eye())), -30, 30));
        if (castTicks < SCREAM_AT) {
            Vec3 e = eye();
            for (int i = 0; i < 4; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.3, random.nextGaussian()).normalize(), p = e.add(dir.scale(6)), v = dir.scale(-0.4);
                server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            return;
        }
        if (castTicks == SCREAM_AT) scream(server, target);
        if (castTicks >= SCREAM_CAST) endCast();
    }
    /** The scream itself; returns how many creatures it struck. */
    int scream(ServerLevel server, LivingEntity target) {
        Vec3 e = eye();
        Vec3 direction = target != null ? target.getBoundingBox().getCenter().subtract(e).normalize() : forward();
        playSound(UCDM.AEROCOLOSSUS_SCREAM.get(), 10, 0.9F);
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 8, 0.6F);
        for (int i = 1; i <= 12; i++) {   // the shock rolling out
            Vec3 p = e.add(direction.scale(i * 4));
            server.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 4 + i, i * 0.6, i * 0.3, i * 0.6, 0.2);
        }
        int struckCount = 0;
        for (Entity victim : server.getEntities(this, getBoundingBox().inflate(SCREAM_RANGE), entity -> entity.isAlive() && entity != this)) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(e);
            double distance = offset.length();
            if (distance > SCREAM_RANGE || distance < 1.0E-3 || offset.scale(1 / distance).dot(direction) < SCREAM_COS) continue;
            if (victim instanceof LivingEntity living) {
                if (!BossTargeting.validVictim(this, living)) continue;
                Paralysis.apply(living, PARALYSIS_TICKS, true);
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PARALYSIS_TICKS, 1), this);
                living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, PARALYSIS_TICKS, 0), this);
                struckCount++;
            }
            Vec3 push = offset.scale(1 / distance).scale(3.2 * (1 - distance / (SCREAM_RANGE * 1.4)));
            victim.setDeltaMovement(push.x, Math.max(0.5, push.y + 0.5), push.z); victim.hurtMarked = true;
        }
        return struckCount;
    }

    // --- Tornado de Almas ---
    /** It raises its wings and calls the colossal Soul Tornado down on its prey. */
    private void tickSoulTornado(ServerLevel server, LivingEntity target) {
        if (target != null) turnToward(target.position(), 10);
        settleTilt(-20);
        if (castTicks < SOUL_RAISE) {
            Vec3 c = core();
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 3, c.z, 8, 6, 3, 6, 0.05);
            server.sendParticles(ParticleTypes.SOUL, c.x, c.y + 3, c.z, 4, 6, 3, 6, 0.05);
            return;
        }
        if (castTicks == SOUL_RAISE) {
            Vec3 at = groundBelow(server, target != null ? target.position() : local(0, 0, 12));
            AerocolossusTornadoEntity tornado = UCDM.AEROCOLOSSUS_TORNADO.get().create(server);
            if (tornado != null) {
                tornado.setupSoul(this, target, skill("soul_tornado"), skill("soul_heal_percent") / 100F);
                tornado.moveTo(at.x, at.y, at.z, 0, 0);
                server.addFreshEntity(tornado);
            }
            server.playSound(null, at.x, at.y, at.z, UCDM.AEROCOLOSSUS_SOUL_TORNADO.get(), getSoundSource(), 10, 0.8F);
            playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 10, 0.6F);
        }
        if (castTicks >= SOUL_CAST) endCast();
    }

    // --- Damage, immunities and the rest ---
    /** Its own skills never hurt it: neither the tornadoes, nor what they throw, nor what it breaks. */
    static boolean ownSkill(AerocolossusEntity self, DamageSource source) {
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == self) return true;
        if (direct instanceof AerocolossusTornadoEntity tornado && tornado.owner() == self) return true;
        if (direct instanceof FallingBlockEntity || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL) || source.is(DamageTypes.FALLING_STALACTITE)) return true;
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FLY_INTO_WALL);
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (ownSkill(this, source)) return false;
        if (Config.AEROCOLOSSUS.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage);
        if (hit) BossTargeting.revealAggressor(this, source);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.AEROCOLOSSUS.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { }
    @Override public boolean isPushable() { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean onClimbable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.AEROCOLOSSUS_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.AEROCOLOSSUS_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 5F; }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 10) return;
        lastHurtSound = tickCount; super.playHurtSound(source);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "aerocolossus"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        if (cast() == EYE_BEAM) EnergyBeams.stopSound(this);
        pursuit.clear(); bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void setCustomName(net.minecraft.network.chat.Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putBoolean("Grounded", grounded()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); entityData.set(GROUNDED, tag.getBoolean("Grounded"));
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }
}
