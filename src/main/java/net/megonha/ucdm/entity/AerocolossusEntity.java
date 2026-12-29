package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.AerocolossusEffectPayload;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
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
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Aerocolossus, the Elemental Guardian of the Air: a celestial wyvern of pearl-white scales and gold, a single violet eye on
 * its brow and wings 21 blocks across. It hunts like a bird of prey: it wheels high over whoever it is after, stoops on them,
 * strikes as it goes by and climbs away to come round again; but it comes down to walk and fight on its two legs when its
 * prey stays on the ground. It flies faster than every other guardian but Monochromatic, breaks the sound barrier to run down
 * even a player on elytra, regenerates like Gaia and tears through any block but bedrock.
 *
 * <p>On the ground it bites, claws, sweeps its tail, brings the feather of its tail down over its back or beats its wings; in
 * the air it strikes with both feet, its jaws, its tail or its wings. Below half its health a storm closes in: its gold and its
 * eye burn, and it rests far less between one skill and the next.
 *
 * <p>Every blow and skill has its own animation (Recursos/aerocolossus/animacoes.py), and acts where and when the model does:
 * ModelPaths knows where its jaws, its claws, its eye and its tail are.
 */
public class AerocolossusEntity extends Monster implements Releases.Caster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.AEROCOLOSSUS, deathAnimation); if (level() instanceof ServerLevel server && BossDeath.ticks(this) == 2) calm(server); }
    @Override protected SoundEvent getDeathSound() { return UCDM.AEROCOLOSSUS_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.INT);
    /** The blow under way (0: none), and how far a skill told in several animations has come. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SUPERSONIC = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPINNING = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> TILT = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> GROUNDED = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STORMING = SynchedEntityData.defineId(AerocolossusEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int STEEL_WINGS = 1, EYE_BEAM = 2, CYCLONES = 3, DRILL = 4, SCREAM = 5, SOUL_TORNADO = 6, SNATCH = 7, HURRICANE = 8, WIND_BLADES = 9,
            FEATHERS = 10, DOWNBURST = 11, VACUUM = 12, SKILLS = 13,
            STORM = 13, STUNNED = 14, ARRIVAL = 15, TAKEOFF = 16, LANDING = 17, CAST_COUNT = 18;   // not skills: the second phase, an arrow in the eye, how it comes, and leaving and reaching the ground
    public static final int STEEL_WINDUP = 20, STEEL_AIM = 16, STEEL_DASH = 26;
    public static final int BEAM_CHARGE = 30, BEAM_END = BEAM_CHARGE + 80, BEAM_CAST = BEAM_END + 6;
    public static final int CYCLONE_LAUNCH = 22, CYCLONE_GAP = 5, CYCLONE_CAST = 52;
    public static final int DRILL_RISE = 24, DRILL_RUN = 46, DRILL_STALK = 24, DRILL_CRACK = 20, DRILL_OUT = 20;
    public static final int SCREAM_AT = 20, SCREAM_CAST = 50;
    public static final int SOUL_RAISE = 40, SOUL_CAST = 60;
    public static final int SNATCH_DIVE = 50, SNATCH_CLIMB = 46, SNATCH_DROP = 14;
    public static final int HURRICANE_RELEASE = 22, HURRICANE_CAST = 50;
    /** When each wingbeat of the Wind Blades lets its blade go (upright, level, upright, level), and each volley of feathers. */
    static final int[] BLADES_AT = {14, 24, 34, 44}, FEATHERS_AT = {15, 20, 25, 30, 35};
    public static final int BLADES_CAST = 56, FEATHERS_WARN = 54, FEATHERS_RECALL = 68, FEATHERS_CAST = 80;
    public static final int DOWNBURST_MARK = 4, DOWNBURST_STRIKE = 30, DOWNBURST_CAST = 45;
    public static final int VACUUM_START = 10, VACUUM_BOOM = 66, VACUUM_CAST = 80;
    public static final int STORM_ROAR = 19, STORM_CAST = 50, STUN = 40, ARRIVAL_BITE = 13, ARRIVAL_CAST = 40;
    /** The ticks into taking off when its feet leave the ground, and into landing when they touch it. */
    static final int LEAP = 9, TAKEOFF_CAST = 16, TOUCH = 8, LANDING_CAST = 18;
    static final double DASH_SPEED = 3.2, HALF_SPAN = 10.5, BEAM_RANGE = 96, BEAM_RADIUS = 3.2, DRILL_SPEED = 2.4, DRILL_RADIUS = 3.2, DRILL_DEPTH = 13, BURST_RADIUS = 5,
            SCREAM_RANGE = 48, SCREAM_COS = Math.cos(Math.toRadians(40)), SUPERSONIC_MIN = 6, SUPERSONIC_MAX = 10, WALK = 0.24, RUN = 0.42,
            WHEEL_RADIUS = 20, WHEEL_HEIGHT = 13, CRUISE = 1.0, STOOP = 1.7, SNATCH_SPEED = 2.0, CLIMB_SPEED = 0.8, DOWNBURST_RADIUS = 6, VACUUM_RADIUS = 24;
    /** The least it stays in the air before landing again, or on the ground before taking off. */
    static final int MIN_FLIGHT = 200, MIN_GROUND = 100;
    public static final int PARALYSIS_TICKS = 200;
    /** The renderer draws the model 1.9 times its size: from one wingtip to the other, 21 blocks, four times a Flighter's. */
    public static final float SCALE = 1.9F;
    /** It pitches and spins about the middle of its body, this high above its feet. */
    public static final double CENTER = 30 * SCALE / 16;
    private static final ModelPaths PATHS = new ModelPaths("aerocolossus");
    /** The blows: on the ground its jaws, its right foot, its tail, the feather of its tail and its wings; in the air both feet, its jaws, its tail and its wings. */
    public static final int BITE = 1, CLAW = 2, TAIL_SWEEP = 3, FEATHER_SLASH = 4, BUFFET = 5, AIR_CLAWS = 6, AIR_BITE = 7, AIR_TAIL = 8, AIR_BUFFET = 9;
    private static final String[] ATTACK_NAME = {null, "attack_bite", "attack_claw", "attack_tail", "attack_slash", "attack_buffet", "fly_claws", "fly_bite", "fly_tail", "fly_buffet"};
    private static final int[] ATTACK_LENGTH = {0, 19, 21, 25, 26, 24, 20, 19, 23, 24};
    static final int[] ATTACK_HIT = {0, 9, 10, 10, 12, 11, 9, 9, 11, 11};
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.65F, 0.3F, 1F), 2.2F),
            GOLD = new DustParticleOptions(new Vector3f(1F, 0.8F, 0.35F), 1.6F), LIGHT = new DustParticleOptions(new Vector3f(0.93F, 0.9F, 1F), 1.6F);

    private final BodyPart head = new BodyPart(this, 2.4F, 2.4F), chest = new BodyPart(this, 3.0F, 3.0F), tail = new BodyPart(this, 2.2F, 1.8F);
    private final BodyPart[] parts = {head, chest, tail};
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[CAST_COUNT];
    private int castTicks, stageAt, attackTicks, lastAttack, globalCooldown = 40, meleeCooldown, lastHurtSound = -100, passes, pass, launched, boomCooldown, lastSkill;
    private int modeTicks;
    /** How it hunts from the air: wheeling over its prey, stooping on it, or climbing away after the blow. */
    static final int WHEELING = 0, STOOPING = 1, LEAVING = 2;
    private int flight = WHEELING, flightTicks, wheelFor = 80;
    private double wheelAngle; private int wheelWay = 1;
    private Vec3 velocity = Vec3.ZERO, leaving = Vec3.ZERO;
    private boolean horizontal;
    private Vec3 aim, dashFrom, dashDirection, kite;
    private double surface;
    private LivingEntity held;
    private Vec3 heldAt;
    private float snatchHurt;
    private final Set<UUID> struck = new HashSet<>();
    private record Burst(Vec3 at, long due) { }
    private final List<Burst> bursts = new ArrayList<>();
    private final List<GoldenFeatherEntity> feathers = new ArrayList<>();
    /** The Soul Tornado it called, while it stands: wounding him weakens it. */
    AerocolossusTornadoEntity soul;

    public AerocolossusEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); setNoGravity(true); moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 10, true); xpReward = 1500; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 5000).add(Attributes.ATTACK_DAMAGE, 430)
                .add(Attributes.ARMOR, 50).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FLYING_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.ENTITY_INTERACTION_RANGE, 3).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(STAGE, 0); builder.define(SUPERSONIC, false); builder.define(SPINNING, false);
        builder.define(TILT, 0F); builder.define(GROUNDED, false); builder.define(STORMING, false);
    }
    @Override protected void registerGoals() { }

    // --- State ---
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int castTicks() { return actingSince(CAST); }
    /** The blow under way (0: none). */
    public int attack() { return entityData.get(ATTACK); }
    public int stage() { return entityData.get(STAGE); }
    public boolean supersonic() { return entityData.get(SUPERSONIC); }
    public boolean spinning() { return entityData.get(SPINNING); }
    /** On its feet: it came down from the sky to walk and fight on the ground. */
    public boolean grounded() { return entityData.get(GROUNDED); }
    /** Its second phase: the storm has closed in, and its gold and its eye burn. */
    public boolean storming() { return entityData.get(STORMING); }
    /** Under the ground, on its way to burst out beneath its prey. */
    public boolean buried() { return cast() == DRILL && stage() == 2; }
    float skill(String name) { return Config.AEROCOLOSSUS.skill(name); }
    private void stage(int stage) { entityData.set(STAGE, stage); stageAt = castTicks; }

    // --- Where the model is ---
    /** The animation that moves its whole body, or null when none does: the name the renderer plays it by. */
    @javax.annotation.Nullable public String acting() {
        if (attack() != 0) return ATTACK_NAME[attack()];
        int stage = stage(); String way = grounded() ? "skill_" : "fly_";
        return switch (cast()) {
            case STEEL_WINGS -> stage == 1 ? "steel_dash" : "steel_charge";
            case EYE_BEAM -> way + "beam"; case CYCLONES -> way + "cyclones"; case SCREAM -> way + "scream"; case SOUL_TORNADO -> way + "soul";
            case DRILL -> stage == 0 ? "drill_rise" : stage == 3 ? "drill_burst" : "drill_spin";
            case SNATCH -> stage == 0 ? "snatch_dive" : stage == 1 ? "snatch_carry" : "snatch_drop";
            case HURRICANE -> way + "hurricane"; case WIND_BLADES -> way + "blades"; case FEATHERS -> way + "feathers"; case DOWNBURST -> way + "downburst"; case VACUUM -> way + "vacuum";
            case STORM -> way + "storm"; case STUNNED -> grounded() ? "stunned" : "fly_stunned"; case ARRIVAL -> "bite_kite"; case TAKEOFF -> "takeoff"; case LANDING -> "land";
            default -> null;
        };
    }
    /** Client: when each of those began, in ticks of its own life. */
    private int castStarted = -100, attackStarted = -100, stageStarted = -100;
    private int actingSince(EntityDataAccessor<?> what) {
        boolean client = level().isClientSide;
        if (what == ATTACK) return client ? tickCount - attackStarted : attackTicks;
        if (what == STAGE) return client ? tickCount - stageStarted : castTicks - stageAt;
        return client ? tickCount - castStarted : castTicks;
    }
    /** How far into {@code animation}, one from {@link #acting()}, it is, in ticks. */
    public int actingTicks(String animation) {
        return switch (animation) {
            case "steel_charge" -> stage() == 0 ? actingSince(CAST) : 14 + actingSince(STAGE);   // from one pass to the next the wings stay spread
            case "steel_dash", "drill_spin", "drill_burst", "snatch_carry", "snatch_drop" -> actingSince(STAGE);
            default -> attack() != 0 && animation.equals(ATTACK_NAME[attack()]) ? actingSince(ATTACK) : actingSince(CAST);
        };
    }
    /** Where a point of the model is {@code ticks} into an animation: blocks to its right, up and ahead, its nose {@code tilt} degrees down. */
    private static Vec3 tilted(Vec3 p, float tilt) {
        if (tilt == 0) return p;
        double a = Math.toRadians(tilt), up = p.y - CENTER;
        return new Vec3(p.x, CENTER + up * Math.cos(a) - p.z * Math.sin(a), p.z * Math.cos(a) + up * Math.sin(a));
    }
    private Vec3 onModel(String point) {
        String animation = acting();
        Vec3 p = animation != null ? PATHS.at(animation, point, actingTicks(animation)) : PATHS.at(grounded() ? "idle" : velocity.lengthSqr() > 0.1 || level().isClientSide && soar > 0.5F ? "glide" : "fly_idle", point, tickCount);
        return tilted(p, entityData.get(TILT));
    }
    /** The same, in the world, this tick. */
    Vec3 on(String point) { Vec3 p = onModel(point); return local(p.x, p.y, p.z); }
    private Vec3 between(String a, String b) { return on(a).add(on(b)).scale(0.5); }
    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) watch(getTarget());
        Vec3 h = onModel("cabeca"), c = onModel("peito"), t = onModel("cauda");
        head.place(h.x, h.y - head.getBbHeight() / 2, h.z); chest.place(c.x, c.y - chest.getBbHeight() / 2, c.z); tail.place(t.x, t.y - tail.getBbHeight() / 2, t.z);
    }
    /** Its body turns where it flies; its head, on that long neck, stays on its prey. */
    private void watch(LivingEntity prey) {
        Vec3 to = prey == null || isDeadOrDying() ? null : prey.getEyePosition().subtract(position().add(0, 6, 0));
        float yaw = to == null ? 0 : Mth.clamp(Mth.wrapDegrees(yawOf(to) - yBodyRot), -65, 65), pitch = to == null ? 0 : Mth.clamp(pitchOf(to) - entityData.get(TILT), -50, 50);
        setYHeadRot(yBodyRot + Mth.clamp(Mth.approachDegrees(Mth.wrapDegrees(getYHeadRot() - yBodyRot), yaw, 9), -65, 65)); setXRot(Mth.approachDegrees(getXRot(), pitch, 6));
    }
    @Override protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) { @Override public void clientTick() { yBodyRot = getYRot(); } };   // never dragged round by the head
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
        if (STAGE.equals(key)) stageStarted = tickCount;
        if (GROUNDED.equals(key) || CAST.equals(key)) setBoundingBox(makeBoundingBox());
    }

    /** In the air its legs trail behind it: nothing of it hangs down to where its feet would be, so there is no hitting (nor digging) there. */
    @Override protected AABB makeBoundingBox() {
        AABB whole = super.makeBoundingBox();
        return entityData == null || grounded() || cast() == LANDING || cast() == TAKEOFF || isDeadOrDying() ? whole : whole.setMinY(whole.minY + 1.8);
    }

    // --- Positions in the world ---
    Vec3 forward() { return Vec3.directionFromRotation(0, yBodyRot); }
    /** A point on the body: right, up and forward in blocks from its feet. */
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = forward(), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** The single eye on its brow. */
    public Vec3 eye() { return on("olho"); }
    Vec3 core() { return position().add(0, CENTER, 0); }

    // --- Main loop ---
    @Override public void tick() {
        setNoGravity(isAlive());   // dead, it falls out of the sky
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) {
            pursuit.clear(); held = null;
            if (!falling) { falling = true; double ground = groundLevel((ServerLevel) level(), position().add(0, 2, 0)); if (getY() < ground) setPos(getX(), ground, getZ()); else setBoundingBox(makeBoundingBox()); }   // killed as it skims the ground, it falls onto it and not into it
            return;
        }
        ServerLevel server = (ServerLevel) level();
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; modeTicks++;
        if (grounded() && cast() != TAKEOFF) settle();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.AEROCOLOSSUS.regeneration());
        if (meleeCooldown > 0) meleeCooldown--;
        if (boomCooldown > 0) boomCooldown--;
        if (!bursts.isEmpty()) tickBursts(server);
        if (!blades.isEmpty()) PrimordialEnergy.during(Release.WIND, () -> tickBlades(server));
        if (storming()) tickStorm(server);
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); entityData.set(ATTACK, 0); setSupersonic(false); settleTilt(0); return; }
        if (attack() != 0) { tickAttack(server, target); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null || !BossTargeting.validVictim(this, target)) {
            setSupersonic(false); flight = WHEELING;
            if (isNoAi()) { velocity = Vec3.ZERO; settleTilt(0); return; }
            if (grounded()) { settleTilt(0); if (modeTicks > MIN_GROUND) takeOff(); return; }
            soar(server);
            return;
        }
        if (isNoAi()) { velocity = Vec3.ZERO; return; }
        if (!storming() && getHealth() < getMaxHealth() * 0.5F) { begin(STORM, 0); return; }
        if (grounded()) {
            if (shouldTakeOff(server, target)) { takeOff(); return; }
            walkTo(server, target);
            if (meleeCooldown == 0 && withinReach(target, 2)) { startAttack(groundBlow(target)); return; }
        } else {
            pursue(server, target);
            if (attack() != 0) return;
            if (shouldLand(server, target)) { approachGround(server, target); return; }
        }
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        chooseAbility(server, target);
    }

    // --- For the tests ---
    void landNow() { entityData.set(GROUNDED, true); velocity = Vec3.ZERO; }
    void flyNow() { entityData.set(GROUNDED, false); velocity = Vec3.ZERO; }
    void landForTest(ServerLevel server, LivingEntity target) { castTicks++; tickLanding(server, target); }
    void holdSkills(boolean on) { globalCooldown = on ? 20 : Math.min(globalCooldown, 20); }

    // --- Client: what the renderer needs to keep its feet where the ground is and to pass from one animation to the next ---
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, soar, soarO, dive, diveO, fast, fastO, air, airO, bank, bankO, tiltC, tiltO, spin, spinO, glow, glowO, blaze, blazeO, beat, beatO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** 0 standing, 1 on the move. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** In the air: 0 hovering upright, 1 flying ahead. */
    public float soar(float partial) { return Mth.lerp(partial, soarO, soar); }
    /** Flying ahead: 0 beating its wings, 1 gliding on them. */
    public float dive(float partial) { return Mth.lerp(partial, diveO, dive); }
    /** 1 supersonic, its wings swept back. */
    public float fast(float partial) { return Mth.lerp(partial, fastO, fast); }
    /** 0 on its feet, 1 in the air. */
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** How far it leans into its turns, in degrees. */
    public float bank(float partial) { return Mth.lerp(partial, bankO, bank); }
    /** Nose down (positive) or up, in degrees. */
    public float tilt(float partial) { return Mth.lerp(partial, tiltO, tiltC); }
    /** The drill's spin about its long axis, in degrees. */
    public float spin(float partial) { return Mth.lerp(partial, spinO, spin); }
    /** How bright the edges of its wings burn: only while the Steel Wings cut. */
    public float wingGlow(float partial) { return Mth.lerp(partial, glowO, glow); }
    /** How bright its gold burns (its second phase). */
    public float blaze(float partial) { return Mth.lerp(partial, blazeO, blaze); }
    /** Seconds into its wingbeat: it beats faster as it climbs. */
    public float beat(float partial) { return Mth.lerp(partial, beatO, beat); }
    /** The animation it plays (null: standing, walking or flying) and the one it follows, fading out since {@link #turnedAt}. */
    @javax.annotation.Nullable public String shown, faded;
    public int turnedAt = -100, fadedTicks;
    private int shownTicks;
    /** How much of it {@link #shown} moves by now (the rest is still {@link #faded}'s). */
    public float turned(float partial) { return Mth.clamp((tickCount + partial - turnedAt) / 4, 0, 1); }
    private void clientTick() {
        if (storming() && !buried() && isAlive()) {   // violet fire trails from its eye
            Vec3 e = eye();
            for (int i = 0; i < 3; i++) level().addParticle(VIOLET, e.x + random.nextGaussian() * 0.25, e.y + random.nextGaussian() * 0.2, e.z + random.nextGaussian() * 0.25, 0, 0.06, 0);
        }
        strideO = stride; gaitO = gait; paceO = pace; soarO = soar; diveO = dive; fastO = fast; airO = air; bankO = bank; tiltO = tiltC; spinO = spin; glowO = glow; blazeO = blaze; beatO = beat;
        double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo;
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        boolean busy = acting() != null, flying = !grounded();
        if (busy || moved > 16) moved = 0;
        air = Mth.approach(air, flying ? 1 : 0, 0.12F);
        soar = Mth.approach(soar, flying && moved > 0.3F ? 1 : 0, 0.09F);
        dive = Mth.approach(dive, dy < -0.12 || Mth.sin((tickCount + getId() * 7) * 0.035F) > 0.35F && dy < 0.15 ? 1 : 0, 0.07F);
        fast = Mth.approach(fast, supersonic() ? 1 : 0, 0.15F);
        pace = Mth.approach(pace, flying ? 0 : Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.27F : 0.33F) ? 1 : 0, 0.2F);
        beat += (1 + (float) Mth.clamp(dy, 0, 0.6)) / 20F;
        float before = stride;
        if (!flying) stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (onGround() && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a foot comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 2F, 0.6F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 8; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(0.6), getY() + 0.1, getRandomZ(0.6), 0, 0.15, 0);
        }
        float turn = Mth.wrapDegrees(yBodyRot - yBodyRotO);
        bank += (flying && !spinning() ? Mth.clamp(-turn * 4.5F, -48, 48) - bank : -bank) * 0.14F;
        tiltC = Mth.approachDegrees(tiltC, entityData.get(TILT), 7);
        if (spinning()) spin += 50; else if (spin % 360 != 0) spin = Mth.approach(spin, (float) Math.ceil(spin / 360) * 360, 45);
        if (spin >= 3600 && !spinning()) { spin -= 3600; spinO -= 3600; }
        glow = Mth.approach(glow, cast() == STEEL_WINGS && stage() == 1 ? 1 : 0, 0.34F);
        blaze = Mth.approach(blaze, storming() || cast() == STORM && castTicks() > STORM_ROAR ? 1 : 0, 0.08F);
        String now = acting();
        if (!java.util.Objects.equals(now, shown)) { faded = shown; fadedTicks = shownTicks; shown = now; turnedAt = tickCount; }
        shownTicks = now == null ? 0 : actingTicks(now);
        if (buried() || isDeadOrDying()) return;
        // Wisps of cloud trailing from the wingtips, the eye's violet glimmer, and sparks off its gold in the storm.
        if (flying && random.nextInt(2) == 0) for (String tip : new String[]{"asa_e", "asa_d"}) { Vec3 p = on(tip); level().addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, 0, 0); }
        if (random.nextInt(5) == 0) { Vec3 e = eye(); level().addParticle(VIOLET, e.x, e.y, e.z, 0, 0.02, 0); }
        if (blaze > 0.5F && random.nextInt(3) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(1), getY() + random.nextDouble() * 6, getRandomZ(1), random.nextGaussian() * 0.2, 0.1, random.nextGaussian() * 0.2);
        if (glow > 0.5F) for (String wing : new String[]{"_e", "_d"}) { Vec3 p = on("punho" + wing).lerp(on("asa" + wing), random.nextDouble()); level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, 0, 0); }
    }
    /** Its Steel Wings, for the echo of light Monochromatic calls. */
    void echoWings() { entityData.set(CAST, STEEL_WINGS); entityData.set(STAGE, 1); }

    // --- Flight ---
    void setSupersonic(boolean on) {
        if (on == supersonic()) return;
        entityData.set(SUPERSONIC, on);
        if (on && boomCooldown == 0 && level() instanceof ServerLevel server) {   // the sound barrier breaks
            Vec3 c = core();
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            effect(AerocolossusEffectPayload.RING, c, forward(), 14, 12);
            playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 8, 0.9F + random.nextFloat() * 0.2F);
            boomCooldown = 60;
        }
    }
    void settleTilt(float wanted) {
        if (grounded()) wanted = 0;
        entityData.set(TILT, Mth.approachDegrees(entityData.get(TILT), wanted, 7));
    }
    private void look(float yaw) { setYRot(yaw); setYBodyRot(yaw); }
    private static float yawOf(Vec3 direction) { return (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90; }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() > 1.0E-4) look(Mth.wrapDegrees(yawOf(direction)));
    }
    /** Turns toward a heading gradually (at most {@code rate} degrees a tick), the way a huge flyer banks. */
    private void turnToward(Vec3 point, float rate) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() > 1.0E-4) look(Mth.approachDegrees(yBodyRot, yawOf(direction), rate));
    }
    static float pitchOf(Vec3 motion) { return (float) Math.toDegrees(Math.atan2(-motion.y, Math.sqrt(motion.horizontalDistanceSqr()))); }

    /** Flies with weight: its speed changes by at most {@code grip} a tick toward {@code wanted}, and its body follows where it is going. */
    private void fly(ServerLevel server, Vec3 wanted, double grip, float rate, boolean smash) {
        Vec3 change = wanted.subtract(velocity);
        velocity = change.lengthSqr() <= grip * grip ? wanted : velocity.add(change.normalize().scale(grip));
        if (velocity.horizontalDistanceSqr() > 0.04) turnToward(position().add(velocity), rate);
        settleTilt(velocity.horizontalDistanceSqr() > 0.09 ? Mth.clamp(pitchOf(velocity), -42, 48) : 0);
        if (velocity.lengthSqr() > 1.0E-4) flyStep(server, velocity, smash);
    }
    /** The same, but facing a point all the while and nearly still: how it holds in the air during a skill. */
    private void hover(ServerLevel server, Vec3 facing, float rate) {
        if (facing != null) turnToward(facing, rate);
        if (grounded()) return;
        settleTilt(0);
        double low = groundLevel(server, position()) + 4 - getY();
        Vec3 wanted = new Vec3(0, low > 0 ? Math.min(0.5, low * 0.2) : 0, 0), change = wanted.subtract(velocity);
        velocity = velocity.add(change.scale(0.2));
        if (velocity.lengthSqr() > 1.0E-3) flyStep(server, velocity, true);
    }
    /** The chase: a wheel in the sky over its prey, the stoop, the blow and away again; supersonic when it is far or flees on elytra. */
    void pursue(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target); flightTicks++;
        boolean fast = distance > 44 || target.isFallFlying();
        setSupersonic(fast);
        if (tickCount % (fast ? 10 : 20) == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 4, 0.8F + random.nextFloat() * 0.1F);
        if (fast) {
            flight = STOOPING; flightTicks = 0;
            double speed = Mth.clamp(target.getDeltaMovement().length() + 2, SUPERSONIC_MIN, SUPERSONIC_MAX);
            Vec3 difference = strikeSpot(target, AIR_CLAWS, target.getDeltaMovement().scale(target.isFallFlying() ? 6 : 0)).subtract(position());
            if (strikeIfClose(target, 1.5)) return;
            fly(server, difference.normalize().scale(Math.min(speed, difference.length())), 3, 24, true);
            Vec3 c = core();
            server.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6, 2, 1, 2, 0.05);
            return;
        }
        boolean open = server.canSeeSky(target.blockPosition().above()) || !server.dimensionType().hasSkyLight() && server.getBlockState(target.blockPosition().above(12)).isAir();
        if (!open && flight != STOOPING) flight(STOOPING);   // under a roof there is no wheeling: straight through it
        switch (flight) {
            case WHEELING -> {
                wheelAngle += wheelWay * 0.048;
                double height = Math.max(target.getY() + WHEEL_HEIGHT, server.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 6);
                Vec3 goal = new Vec3(target.getX() + Math.cos(wheelAngle) * WHEEL_RADIUS, height, target.getZ() + Math.sin(wheelAngle) * WHEEL_RADIUS), to = goal.subtract(position());
                fly(server, to.normalize().scale(Math.min(CRUISE, to.length() * 0.35)), 0.09, 7, false);
                if (flightTicks > wheelFor && meleeCooldown == 0) { flight(STOOPING); playSound(UCDM.AEROCOLOSSUS_AMBIENT.get(), 6, 0.8F); }
            }
            case STOOPING -> {
                if (strikeIfClose(target, 0)) return;
                Vec3 to = strikeSpot(target, AIR_CLAWS, target.getDeltaMovement().multiply(4, 0, 4)).subtract(position());
                fly(server, to.normalize().scale(Math.min(STOOP, Math.max(0.35, to.length() * 0.2))), 0.16, 11, true);
                if (flightTicks > 120 && open) leave(target);
            }
            default -> {
                fly(server, leaving, 0.11, 8, false);
                if (flightTicks > 34 || distance > WHEEL_RADIUS + 6) { flight(WHEELING); wheelAngle = Math.atan2(getZ() - target.getZ(), getX() - target.getX()); wheelWay = random.nextBoolean() ? 1 : -1; }
            }
        }
    }
    private void flight(int mode) { flight = mode; flightTicks = 0; if (mode == WHEELING) wheelFor = (storming() ? 25 : 50) + random.nextInt(50); }
    /** Past its prey, up and away. */
    private void leave(LivingEntity target) {
        Vec3 on = velocity.horizontalDistanceSqr() > 0.05 ? velocity.multiply(1, 0, 1).normalize() : forward();
        leaving = on.yRot((float) Math.toRadians(random.nextInt(50) - 25)).scale(1.15).add(0, 0.55, 0); flight(LEAVING);
    }
    /** Where its feet would have to be for that blow to land on its prey (moved by {@code lead}), coming the way it does. */
    private Vec3 strikeSpot(LivingEntity target, int blow, Vec3 lead) {
        Vec3 reach = reachOf(blow), at = target.getBoundingBox().getCenter().add(lead), way = at.subtract(position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1 ? forward() : way.normalize();
        return at.subtract(way.scale(reach.z)).subtract(0, reach.y, 0);
    }
    /** Where, ahead of its feet and above them, each blow lands. */
    private static Vec3 reachOf(int blow) {
        int hit = ATTACK_HIT[blow]; String animation = ATTACK_NAME[blow];
        return switch (blow) {
            case BITE, AIR_BITE -> PATHS.at(animation, "boca", hit);
            case CLAW -> PATHS.at(animation, "garra_d", hit);
            case AIR_CLAWS -> PATHS.at(animation, "garra_d", hit).add(PATHS.at(animation, "garra_e", hit)).scale(0.5);
            case FEATHER_SLASH, AIR_TAIL -> PATHS.at(animation, "pena", hit);
            case TAIL_SWEEP -> new Vec3(0, 1, 5); default -> new Vec3(0, 2, 8);
        };
    }
    private boolean strikeIfClose(LivingEntity target, double extra) {
        if (meleeCooldown > 0 || !withinReach(target, 4 + extra) && strikeSpot(target, AIR_CLAWS, Vec3.ZERO).distanceToSqr(position()) > 36) return false;
        int roll = random.nextInt(10);
        startAttack(roll < 5 ? AIR_CLAWS : roll < 7 ? AIR_BITE : roll < 9 ? AIR_TAIL : AIR_BUFFET);
        return true;
    }
    /** With no prey it glides in wide circles in the sky above where it is, keeping out of the trees. */
    private void soar(ServerLevel server) {
        int ground = server.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
        double angle = tickCount * 0.016, rise = getY() < ground + 20 ? 0.3 : getY() > ground + 42 ? -0.2 : 0;
        fly(server, new Vec3(Math.cos(angle) * 0.6, rise, Math.sin(angle) * 0.6), 0.05, 5, false);
        if (tickCount % 26 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 4, 0.8F);
    }
    /** One step of flight; if a block is in the way it smashes through it (never bedrock or unbreakable blocks), or, wheeling, climbs over it. */
    boolean flyStep(ServerLevel server, Vec3 motion, boolean smash) {
        if (getY() + motion.y < server.getMinBuildHeight() + 1 || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) motion = new Vec3(motion.x, 0, motion.z);
        if (!server.hasChunkAt(BlockPos.containing(position().add(motion)))) { velocity = Vec3.ZERO; return false; }
        AABB swept = getBoundingBox().expandTowards(motion).deflate(1.0E-5);
        if (!server.noCollision(this, swept)) {
            if (smash) carve(server, swept, 260);
            else { motion = new Vec3(motion.x * 0.3, 0.7, motion.z * 0.3); if (tickCount % 5 == 0) carve(server, getBoundingBox().expandTowards(motion), 120); }
        }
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
            if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) continue;
            var shape = state.getCollisionShape(server, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return at.y - 96;
    }
    /** Its weight keeps it down: while grounded it drops onto whatever is beneath it. */
    private void settle() {
        velocity = Vec3.ZERO;
        if (onGround()) return;
        move(MoverType.SELF, new Vec3(0, -0.8, 0)); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
    }
    /** Worth coming down for: its prey is on the ground, close, and it has been in the air a while. */
    boolean shouldLand(ServerLevel server, LivingEntity target) {
        if (approaching > 0) return true;
        if (supersonic() || flight == STOOPING || modeTicks < MIN_FLIGHT || target.isFallFlying() || !target.onGround()) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        return dx * dx + dz * dz < 40 * 40 && target.getY() - groundLevel(server, target.position()) < 3 && random.nextInt(70) == 0;
    }
    /** Back to the sky: its prey flew off, climbed out of reach, ran too far, or it simply had enough of walking. */
    boolean shouldTakeOff(ServerLevel server, LivingEntity target) {
        if (modeTicks < 20) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        return target.isFallFlying() || target.getY() - getY() > 8 || target.getY() - groundLevel(server, target.position()) > 5
                || dx * dx + dz * dz > 40 * 40 || modeTicks > MIN_GROUND * 3 && random.nextInt(120) == 0;
    }
    private int approaching;
    /** Gliding down to a spot a few blocks short of its prey; over it, it flares its wings and lands. */
    void approachGround(ServerLevel server, LivingEntity target) {
        setSupersonic(false); approaching++;
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1); double distance = toward.length();
        Vec3 spot = distance < 1.0E-3 ? position() : target.position().subtract(toward.scale(Math.min(distance, 9) / distance));
        double ground = groundLevel(server, position()), height = getY() - ground, across = spot.subtract(position()).horizontalDistance();
        if (height < 5 || approaching > 160) { approaching = 0; velocity = velocity.multiply(1, 0, 1); begin(LANDING, 0); return; }
        Vec3 way = spot.subtract(position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1 ? Vec3.ZERO : way.normalize().scale(Math.min(0.8, across * 0.12));
        fly(server, new Vec3(way.x, -Mth.clamp(height * 0.07, 0.25, 0.8), way.z), 0.12, 8, true);
    }
    /** It flares its wings and is down within {@link #TOUCH} ticks, with a thud that shakes the ground. */
    private void tickLanding(ServerLevel server, LivingEntity target) {
        settleTilt(0);
        if (castTicks <= TOUCH) {
            if (target != null) turnToward(target.position(), 8);
            double height = getY() - groundLevel(server, position());
            velocity = velocity.multiply(0.8, 0, 0.8);
            Vec3 motion = new Vec3(velocity.x, -height / Math.max(1, TOUCH + 1 - castTicks), velocity.z);
            carve(server, getBoundingBox().expandTowards(motion.x, 0, motion.z).setMinY(getY() - height + 0.05), 220);   // trees and such are swept aside
            move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
            if (castTicks == TOUCH) touchDown(server);
        }
        if (castTicks >= LANDING_CAST) { endCast(); globalCooldown = Math.min(globalCooldown, 10); }
    }
    void touchDown(ServerLevel server) {
        modeTicks = 0; approaching = 0; entityData.set(GROUNDED, true); setSupersonic(false); settle();
        playSound(SoundEvents.HOSTILE_BIG_FALL, 5, 0.5F);
        playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.6F);
        dust(server, 5);
        shake(server, position(), 20, 0.35F, 8);
    }
    /** A ring of dust and cloud thrown out around it. */
    private void dust(ServerLevel server, double radius) {
        BlockState below = server.getBlockState(blockPosition().below());
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2 / 28; Vec3 p = position().add(Math.cos(a) * radius, 0.3, Math.sin(a) * radius);
            server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, Math.cos(a), 0.05, Math.sin(a), 0.6);
            if (!below.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), p.x, p.y, p.z, 2, 0.4, 0.1, 0.4, 0.1);
        }
    }
    private void shake(ServerLevel server, Vec3 at, float radius, float force, int ticks) { PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, radius * 2, new PyrotitanShakePayload(at, radius, force, ticks)); }
    private void effect(int kind, Vec3 from, Vec3 to, double size, int ticks) {
        if (level() instanceof ServerLevel server) PacketDistributor.sendToPlayersNear(server, null, from.x, from.y, from.z, 192, new AerocolossusEffectPayload(kind, getId(), from, to, (float) size, ticks));
    }
    /** It crouches, spreads its wings and leaps off the ground with one beat. */
    void takeOff() { if (grounded() && cast() == 0 && attack() == 0) begin(TAKEOFF, 0); }
    private void tickTakeOff(ServerLevel server, LivingEntity target) {
        if (castTicks < LEAP) { if (target != null) turnToward(target.position(), 6); return; }
        if (castTicks == LEAP) rise(server);
        flyStep(server, new Vec3(0, 0.85, 0).add(forward().scale(0.3)), true);
        if (castTicks >= TAKEOFF_CAST) { velocity = new Vec3(0, 0.6, 0).add(forward().scale(0.4)); endCast(); flight(WHEELING); if (target != null) wheelAngle = Math.atan2(getZ() - target.getZ(), getX() - target.getX()); }
    }
    /** Off the ground at once. */
    private void rise(ServerLevel server) {
        if (!grounded()) return;
        entityData.set(GROUNDED, false); modeTicks = 0; approaching = 0;
        playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.55F); dust(server, 3);
    }
    /** It goes after its prey on its two legs, walking when near and running when not, smashing through whatever blocks its way. */
    void walkTo(ServerLevel server, LivingEntity target) {
        turnToward(target.position(), 7); settleTilt(0);
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1); double distance = toward.length();
        if (distance < 5.5) return;
        Vec3 step = forward().scale(Math.min(distance > 14 ? RUN : WALK, distance - 5));
        move(MoverType.SELF, new Vec3(step.x, -0.5, step.z)); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (horizontalCollision) carve(server, getBoundingBox().setMinY(getY() + 1.05).expandTowards(step.x * 4, 0, step.z * 4), 260);
    }

    /** Every breakable block (no inventories, no bedrock) in the box is gone; returns how many. */
    int carve(ServerLevel server, AABB box, int budget) {
        int gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (gone >= budget) break;
            if (dig(server, pos, gone % 9 == 0)) gone++;
        }
        return gone;
    }
    /** Every breakable block within a sphere; returns how many. */
    int carveSphere(ServerLevel server, Vec3 center, double radius, int budget) {
        int gone = 0, r = Mth.ceil(radius);
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (gone >= budget) break;
            if (pos.distToCenterSqr(center) <= radius * radius && dig(server, pos, gone % 7 == 0)) gone++;
        }
        return gone;
    }
    static boolean dig(ServerLevel server, BlockPos pos, boolean seen) {
        if (!server.hasChunkAt(pos)) return false;
        BlockState state = server.getBlockState(pos);
        if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) return false;
        server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (seen) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
        return true;
    }

    // --- Its blows ---
    boolean withinReach(LivingEntity target, double extra) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + extra).intersects(target.getBoundingBox());
    }
    /** On the ground: the tail for whoever is behind or beside it, the wings for a crowd, its jaws or its feather for whoever is far enough ahead, its claws for the rest; never the same twice. */
    int groundBlow(LivingEntity target) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1); double distance = to.length();
        boolean ahead = distance < 0.5 || to.normalize().dot(forward()) > 0.55;
        int crowd = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7), e -> BossTargeting.validVictim(this, e)).size(), blow;
        if (!ahead) return TAIL_SWEEP;
        do blow = switch (random.nextInt(crowd > 2 ? 7 : 5)) { case 0 -> BITE; case 1 -> distance > 4.5 ? BITE : CLAW; case 2 -> CLAW; case 3 -> FEATHER_SLASH; case 4 -> BUFFET; default -> random.nextBoolean() ? TAIL_SWEEP : BUFFET; };
        while (blow == lastAttack);
        return blow;
    }
    void startAttack(int kind) {
        if (attack() != 0) return;
        entityData.set(ATTACK, kind); lastAttack = kind; attackTicks = 0; setSupersonic(false);
        playSound(kind == BITE || kind == AIR_BITE ? SoundEvents.RAVAGER_ROAR : UCDM.AEROCOLOSSUS_WINGS.get(), 3, 1.2F);
    }
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int kind = attack(), hit = ATTACK_HIT[kind];
        attackTicks++;
        boolean flying = kind >= AIR_CLAWS, alive = target != null && target.isAlive();
        if (flying) {
            settleTilt(0);
            if (attackTicks <= hit && alive) {   // it flies so that the claws, the jaws or the feather are on its prey the very tick they strike
                turnToward(target.position(), 14);
                Vec3 to = strikeSpot(target, kind, Vec3.ZERO).subtract(position()).scale(1.0 / (hit + 1 - attackTicks));
                velocity = to.lengthSqr() > 1.9 * 1.9 ? to.normalize().scale(1.9) : to;
            } else velocity = velocity.scale(0.86).add(0, 0.05, 0);
            if (velocity.lengthSqr() > 1.0E-3 && !isNoAi()) flyStep(server, velocity, true);
        } else if (alive && attackTicks < hit - 2) turnToward(target.position(), kind == TAIL_SWEEP ? 3 : 10);
        if (attackTicks == hit - 3) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
        if (attackTicks == hit) land(server, kind, target);
        if (attackTicks < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; meleeCooldown = storming() ? 6 : 14;
        if (flying && alive) { if (random.nextInt(4) == 0) { flight(STOOPING); meleeCooldown = 2; } else leave(target); }
    }
    /** The blow arrives: on its prey, if it is still within reach, and on whoever else is where the jaws, the claws, the tail or the wings pass. */
    void land(ServerLevel server, int kind, LivingEntity target) {
        Vec3 ahead = forward(), at = switch (kind) {
            case BITE, AIR_BITE -> on("boca"); case CLAW -> on("garra_d"); case AIR_CLAWS -> between("garra_e", "garra_d"); case FEATHER_SLASH -> on("pena").multiply(1, 0, 1).add(0, getY() + 1, 0); case AIR_TAIL -> on("pena"); default -> position().add(0, 1.5, 0);
        };
        Set<LivingEntity> victims = new LinkedHashSet<>();
        boolean sweep = kind == TAIL_SWEEP, wind = kind == BUFFET || kind == AIR_BUFFET;
        if (target != null && withinReach(target, 2) && (sweep || wind || target.position().subtract(position()).multiply(1, 0, 1).normalize().dot(ahead) > 0.3 || target.distanceToSqr(at) < 9)) victims.add(target);
        double reach = sweep ? 8 : wind ? 14 : 2.6;
        for (LivingEntity near : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, sweep ? 2.5 : wind ? 6 : 3, reach), e -> BossTargeting.validVictim(this, e))) {
            Vec3 to = near.position().subtract(position()).multiply(1, 0, 1);
            if (sweep && to.length() > 8 + near.getBbWidth() / 2 || wind && to.length() > 2 && to.normalize().dot(ahead) < 0.5) continue;
            victims.add(near);
        }
        for (LivingEntity victim : victims) {
            if (!strike(victim, wind ? 0.5F : 1) || !victim.isAlive() || BossCategory.of(victim) != null) continue;
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1); away = away.lengthSqr() < 0.01 ? ahead : away.normalize();
            PyrotitanEntity.launch(victim, switch (kind) {
                case BITE, AIR_BITE -> ahead.scale(0.3).add(0, 0.25, 0); case CLAW -> ahead.scale(0.9).add(0, 0.3, 0); case AIR_CLAWS -> ahead.scale(0.9).add(0, -0.3, 0);
                case TAIL_SWEEP -> away.scale(1.3).add(Vec3.directionFromRotation(0, yBodyRot - 90).scale(0.7)).add(0, 0.45, 0); case AIR_TAIL -> ahead.scale(1.1).add(0, 0.7, 0);
                case FEATHER_SLASH -> ahead.scale(0.2).add(0, -0.4, 0); default -> away.scale(2.3).add(0, 0.8, 0);
            });
        }
        if (kind == BITE || kind == AIR_BITE) playSound(UCDM.AEROCOLOSSUS_BITE.get(), 3, 0.8F + random.nextFloat() * 0.2F);
        else playSound(wind ? SoundEvents.BREEZE_SHOOT : SoundEvents.RAVAGER_ATTACK, wind ? 5 : 3, 0.55F);
        if (wind) {
            effect(AerocolossusEffectPayload.RING, core().add(ahead.scale(3)), ahead, 9, 10);
            for (int i = 0; i < 40; i++) { Vec3 way = ahead.yRot((random.nextFloat() - 0.5F) * 1.6F), p = position().add(way.scale(3 + random.nextDouble() * 3)).add(0, random.nextDouble() * 4, 0); server.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, way.x, 0.05, way.z, 1.1); }
            for (Entity loose : server.getEntities(this, getBoundingBox().inflate(14), e -> !(e instanceof LivingEntity) && !(e instanceof BodyPart) && !(e instanceof GoldenFeatherEntity)))   // the wind turns arrows back too
                if (loose.position().subtract(position()).normalize().dot(ahead) > 0.4) { loose.setDeltaMovement(ahead.scale(1.4).add(0, 0.3, 0)); loose.hurtMarked = true; }
            return;
        }
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 3, 0.8, 0.5, 0.8, 0);
        if (kind == FEATHER_SLASH) {   // the feather bites into the ground
            BlockState ground = server.getBlockState(BlockPos.containing(at.x, getY() - 0.5, at.z));
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.2, at.z, 50, 0.6, 0.2, 1.8, 0.3);
            shake(server, at, 14, 0.3F, 6); playSound(SoundEvents.TRIDENT_HIT_GROUND, 3, 0.5F);
        }
        if (sweep) { BlockState ground = server.getBlockState(blockPosition().below()); if (!ground.isAir()) for (int i = 0; i < 30; i++) { double a = random.nextDouble() * Math.PI * 2; server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + Math.cos(a) * 6, getY() + 0.2, getZ() + Math.sin(a) * 6, 2, 0.3, 0.1, 0.3, 0.1); } }
    }
    private boolean strike(LivingEntity victim, float share) {
        if (!BossTargeting.validVictim(this, victim)) return false;
        victim.invulnerableTime = 0;
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
    }
    @Override public boolean doHurtTarget(Entity target) { return target instanceof LivingEntity victim && strike(victim, 1); }

    // --- Which skill, and when ---
    /** Those that make sense against that prey right now, each with its odds; never the same twice in a row. */
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        if (random.nextFloat() > (storming() ? 0.75F : 0.45F)) return;
        double distance = distanceTo(target); boolean visible = BossTargeting.canSee(this, target), gliding = target.isFallFlying(), standing = target.onGround();
        float[] odds = new float[SKILLS]; float total = 0;
        if (distance <= 64) odds[STEEL_WINGS] = 2.5F;
        if (visible && distance <= BEAM_RANGE - 6) odds[EYE_BEAM] = 3;
        if (distance <= 48 && standing) odds[CYCLONES] = 2.5F;
        if (distance <= 64) odds[DRILL] = 2.5F;
        if (visible && distance <= SCREAM_RANGE - 8) odds[SCREAM] = 2;
        if (getHealth() < getMaxHealth() * 0.6F && soul == null) odds[SOUL_TORNADO] = 1.5F;
        if (visible && distance <= 48 && target.getBbWidth() < 3 && BossCategory.of(target) == null && server.canSeeSky(target.blockPosition().above())) odds[SNATCH] = 2.5F;
        if (distance <= 28 && standing) odds[HURRICANE] = 2;
        if (visible && distance <= 40) odds[WIND_BLADES] = 3;
        if (visible && distance <= 36 && standing) odds[FEATHERS] = 2.5F;
        if (distance <= 64) odds[DOWNBURST] = gliding ? 9 : 2.5F;
        if (distance <= VACUUM_RADIUS - 6) odds[VACUUM] = 2;
        for (int i = 1; i < SKILLS; i++) { if (cooldowns[i] > 0 || i == lastSkill) odds[i] = 0; total += odds[i]; }
        float roll = random.nextFloat() * total;
        for (int i = 1; i < SKILLS; i++) if (odds[i] > 0 && (roll -= odds[i]) <= 0) { begin(i, COOLDOWN[i]); return; }
    }
    private static final int[] COOLDOWN = {0, 500, 420, 360, 460, 600, 3600, 540, 900, 300, 420, 340, 560};
    void begin(int ability, int cooldown) {
        entityData.set(STAGE, 0); entityData.set(CAST, ability); castTicks = 0; stageAt = 0;
        cooldowns[ability] = storming() ? cooldown * 6 / 10 : cooldown;
        if (ability < SKILLS) lastSkill = ability;
        if (ability != ARRIVAL) setSupersonic(false);
        entityData.set(SPINNING, false);
        aim = dashFrom = dashDirection = null; struck.clear(); launched = 0; pass = 0;
        LivingEntity target = getTarget();
        if (ability == STEEL_WINGS || ability == SNATCH || ability == DRILL) rise((ServerLevel) level());   // these need the sky
        switch (ability) {
            case STEEL_WINGS -> { passes = 3 + random.nextInt(3); playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 6, 0.8F); }
            case EYE_BEAM -> playSound(SoundEvents.BEACON_POWER_SELECT, 6, 0.5F);
            case CYCLONES -> { passes = 3 + random.nextInt(3); playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 6, 1.1F); }
            case DRILL -> { horizontal = target == null || !(level() instanceof ServerLevel server) || target.getY() - groundLevel(server, target.position().add(0, 0.2, 0)) > 3; playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 6, 1.3F); }
            case SCREAM -> playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.6F);
            case SOUL_TORNADO -> playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 8, 0.7F);
            case SNATCH -> { held = null; heldAt = null; snatchHurt = 0; playSound(UCDM.AEROCOLOSSUS_AMBIENT.get(), 8, 1.2F); }
            case HURRICANE -> playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 8, 0.85F);
            case WIND_BLADES -> playSound(SoundEvents.BREEZE_CHARGE, 6, 0.6F);
            case FEATHERS -> { feathers.clear(); playSound(SoundEvents.BREEZE_INHALE, 5, 0.8F); }
            case DOWNBURST -> playSound(SoundEvents.BREEZE_INHALE, 7, 0.5F);
            case VACUUM -> { playSound(SoundEvents.WARDEN_SONIC_CHARGE, 7, 0.45F); effect(AerocolossusEffectPayload.VACUUM, core(), core(), VACUUM_RADIUS, VACUUM_BOOM); }
            case STUNNED -> { playSound(UCDM.AEROCOLOSSUS_HURT.get(), 8, 0.7F); playSound(SoundEvents.GLASS_BREAK, 6, 0.6F); }
            case TAKEOFF -> modeTicks = 0;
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
            case SNATCH -> tickSnatch(server, target);
            case HURRICANE -> tickHurricane(server, target);
            case WIND_BLADES -> tickWindBlades(server, target);
            case FEATHERS -> tickFeathers(server, target);
            case DOWNBURST -> tickDownburst(server, target);
            case VACUUM -> tickVacuum(server, target);
            case STORM -> tickStormBegins(server, target);
            case STUNNED -> { hover(server, null, 0); if (castTicks >= STUN) endCast(); }
            case ARRIVAL -> tickArrival(server, target);
            case TAKEOFF -> tickTakeOff(server, target);
            case LANDING -> tickLanding(server, target);
            default -> endCast();
        }
    }
    void endCast() {
        int was = cast(); if (was == 0) return;
        if (was == EYE_BEAM) EnergyBeams.stopSound(this);
        if (held != null) letGo(false);
        entityData.set(CAST, 0); entityData.set(STAGE, 0); entityData.set(SPINNING, false); noPhysics = false; castTicks = 0; stageAt = 0;
        if (was < SKILLS) globalCooldown = storming() ? 14 + random.nextInt(14) : 34 + random.nextInt(26);   // between skills it hunts: it wheels, stoops and fights with its body
        aim = dashFrom = dashDirection = null; struck.clear();
        if (!grounded() && was != TAKEOFF) flight(WHEELING);
    }
    /** Ticks since the present stage of the skill began. */
    private int stageTicks() { return castTicks - stageAt; }
    /** A straight line free of blocks: what hides one from its scream and its vacuum. */
    private boolean open(ServerLevel server, Vec3 from, Entity victim) {
        for (Vec3 to : new Vec3[]{victim.getEyePosition(), victim.getBoundingBox().getCenter()})
            if (server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    private boolean wound(LivingEntity victim, float damage) { victim.invulnerableTime = 0; return victim.hurt(damageSources().mobAttack(this), damage); }
    /** Only creatures it may move: never another boss. */
    private static void push(LivingEntity victim, Vec3 velocity) { if (BossCategory.of(victim) == null) PyrotitanEntity.launch(victim, velocity); }

    // --- Asas de Aço ---
    /** How high the wings are while they cut: as the model holds them. */
    static final double WING_HEIGHT = PATHS.at("steel_dash", "punho_d", 0).y;
    /**
     * The edges of its wings kindle into blades of light, then it makes 3 to 5 passes at supersonic speed straight through its
     * prey: everything under their span (21 blocks) is cut as by two knives through bread. It banks round and lines up with its
     * prey for {@link #STEEL_AIM} ticks before every pass.
     */
    private void tickSteelWings(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (stage() == 0 && castTicks < STEEL_WINDUP - STEEL_AIM / 2) {   // the blades kindle
            velocity = velocity.scale(0.85); settleTilt(0); turnToward(target.position(), 12);
            double low = groundLevel(server, position()) + 5 - getY();
            flyStep(server, velocity.multiply(1, 0, 1).add(0, low > 0 ? 0.45 : 0, 0), true);   // up off the ground first
            if (castTicks % 4 == 0) playSound(SoundEvents.GRINDSTONE_USE, 3, 1.4F);
            return;
        }
        if (stage() != 1) {
            if (dashDirection == null) {   // the line of the pass is chosen
                Vec3 to = target.position().add(target.getDeltaMovement().multiply(3, 0, 3)).add(0, target.getBbHeight() * 0.6 - WING_HEIGHT, 0).subtract(position());
                dashDirection = to.lengthSqr() < 0.01 ? forward() : to.normalize();
                dashFrom = position(); aim = position().add(to); struck.clear(); pass++; if (stage() == 0) stage(2); else stageAt = castTicks;
                playSound(SoundEvents.BEACON_POWER_SELECT, 5, 1.8F);
                return;
            }
            turnToward(position().add(dashDirection), 24); settleTilt(Mth.clamp(pitchOf(dashDirection), -35, 35));
            if (stageTicks() < STEEL_AIM) return;
            faceTarget(position().add(dashDirection)); stage(1);
            playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 6, 1.2F); playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 5, 1.2F);
        }
        Vec3 motion = dashDirection.scale(DASH_SPEED), before = position();
        settleTilt(Mth.clamp(pitchOf(motion), -35, 35));
        carve(server, wingPlane(motion), 200);
        flyStep(server, motion, true);
        slice(server, before, position());
        for (int side : new int[]{-1, 1}) {
            Vec3 tip = local(side * HALF_SPAN, WING_HEIGHT, 0);
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
            server.sendParticles(LIGHT, tip.x, tip.y, tip.z, 3, 0.3, 0.1, 0.3, 0);
        }
        if (dashFrom.distanceTo(position()) < dashFrom.distanceTo(aim) + 22 && stageTicks() < STEEL_DASH) return;
        dashDirection = null; velocity = motion.scale(0.25);
        if (pass >= passes) endCast(); else stage(2);
    }
    /** The thin slab the wings sweep this tick, 21 blocks across at the height of the wings. */
    AABB wingPlane(Vec3 motion) {
        Vec3 a = local(-HALF_SPAN, WING_HEIGHT - 1, 0), b = local(HALF_SPAN, WING_HEIGHT + 1, 0);
        return new AABB(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z))
                .inflate(0.5, 0, 0.5).expandTowards(motion);
    }
    /** Everything under the wings between two points of a pass takes the cut, once a pass. */
    int slice(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from); double length = path.length();
        Vec3 direction = length < 1.0E-4 ? forward() : path.scale(1 / length), side = new Vec3(-direction.z, 0, direction.x);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        int hits = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(HALF_SPAN + 1, WING_HEIGHT + 4, HALF_SPAN + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double along = offset.dot(direction), across = Math.abs(offset.dot(side)), up = center.y - (from.y + WING_HEIGHT + direction.y * Mth.clamp(along, 0, length));
            if (along < -3 || along > length + 3 || across > HALF_SPAN + victim.getBbWidth() / 2 || Math.abs(up) > 2.5 + victim.getBbHeight() / 2) continue;
            if (!struck.add(victim.getUUID())) continue;
            if (wound(victim, skill("steel_wings"))) {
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
     * the beam touches but bedrock is disintegrated, so it bores through hills and walls after its prey. While the light
     * gathers, an arrow in the eye breaks it off ({@link #inTheEye}).
     */
    private void tickBeam(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        Vec3 wanted = target.position().add(0, target.getBbHeight() * 0.5, 0);
        aim = aim == null ? wanted : aim.lerp(wanted, 0.1);
        hover(server, null, 0); faceTarget(aim);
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
            EnergyBeams.hit(this, victim, from, skill("eye_beam"), 0);
        }
        if (block.getType() == HitResult.Type.BLOCK) {   // the ray bores on: the whole width of the beam around its tip is disintegrated
            int gone = 0;
            for (int step = 0; step <= 4 && gone < 320; step++) gone += carveSphere(server, end.add(direction.scale(step * 1.5)), BEAM_RADIUS + 0.4, 320 - gone);
            server.sendParticles(VIOLET, end.x, end.y, end.z, 8, 1, 1, 1, 0.05);
            server.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 4, 0.8, 0.8, 0.8, 0.1);
        }
        return end;
    }
    /** Whether that shot went into its eye: how close its path comes to it. */
    boolean inTheEye(Entity shot) {
        Vec3 e = eye(), way = shot.getDeltaMovement(), from = shot.position().subtract(way), to = shot.position().add(way.scale(1.5)), line = to.subtract(from);
        double t = line.lengthSqr() < 1.0E-6 ? 0 : Mth.clamp(e.subtract(from).dot(line) / line.lengthSqr(), 0, 1);
        return from.add(line.scale(t)).distanceTo(e) < 1.4;
    }

    // --- Dança dos Ciclones ---
    /** It beats its wings and sends 3 to 5 tornadoes along the ground at its prey (and whoever stands near it). */
    private void tickCyclones(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 10);
        if (castTicks % 8 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.7F);
        if (castTicks < CYCLONE_LAUNCH) {
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2, getZ(), 10, 8, 1, 8, 0.15);
            return;
        }
        if (launched < passes && (castTicks - CYCLONE_LAUNCH) % CYCLONE_GAP == 0 && target != null) {
            List<LivingEntity> preys = server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(24), e -> BossTargeting.validVictim(this, e));
            LivingEntity prey = preys.isEmpty() ? target : preys.get(launched % preys.size());
            float offset = (launched - (passes - 1) / 2F) * 22;
            Vec3 start = groundBelow(server, local(0, 0, 6)), heading = prey.position().subtract(start).multiply(1, 0, 1);
            heading = (heading.lengthSqr() < 0.01 ? forward() : heading.normalize()).yRot((float) Math.toRadians(offset));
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
     * It climbs above its prey and dives into the ground beside it, spinning like a drill, 40 damage a tick to all it touches.
     * Then it is gone: the ground trembles after its prey, cracks open under it for a second, and the guardian bursts out
     * there, wings wide, throwing everything into the air. Prey that is off the ground it drills straight through instead.
     */
    private void tickDrill(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { if (stage() < 3) { if (buried()) surfaceAt(server, position()); endCast(); return; } }
        int t = stageTicks();
        switch (stage()) {
            case 0 -> {   // up, above its prey
                Vec3 d = target.position().add(horizontal ? forward().scale(-6) : Vec3.ZERO).add(0, horizontal ? 2 : 22, 0).subtract(position());
                turnToward(target.position(), 15); settleTilt(-20);
                if (d.lengthSqr() > 1) flyStep(server, d.normalize().scale(Math.min(horizontal ? 0.8 : 1.9, d.length())), true);
                if (castTicks < DRILL_RISE) return;
                Vec3 to = target.getBoundingBox().getCenter().subtract(core());
                dashDirection = to.lengthSqr() < 0.01 ? forward() : to.normalize(); dashFrom = position(); aim = target.position();
                faceTarget(position().add(dashDirection)); entityData.set(SPINNING, true); stage(1);
                playSound(UCDM.AEROCOLOSSUS_DRILL.get(), 6, 0.8F);
            }
            case 1 -> {
                Vec3 motion = dashDirection.scale(DRILL_SPEED);
                settleTilt(Mth.clamp(pitchOf(motion), -80, 80));
                carveSphere(server, core().add(dashDirection.scale(4)), DRILL_RADIUS + 0.3, 240);
                if (!horizontal && getY() + motion.y < server.getMinBuildHeight() + 1) { setPos(position().add(motion)); hurtMarked = true; }   // the floor of the world is no deeper than this: it goes on, unseen
                else flyStep(server, motion, true);
                if (t % 6 == 0) playSound(UCDM.AEROCOLOSSUS_DRILL.get(), 4, 0.7F + random.nextFloat() * 0.2F);
                server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 3, getZ(), 6, 2, 2, 2, 0.15);
                drillContact(server);
                if (horizontal ? dashFrom.distanceTo(position()) > dashFrom.distanceTo(aim) + 18 || t >= DRILL_RUN : getY() < aim.y - 7 || t >= DRILL_RUN) {
                    entityData.set(SPINNING, false); velocity = motion.scale(0.4);
                    if (horizontal) { velocity = velocity.add(0, 0.6, 0); endCast(); return; }
                    stage(2); noPhysics = true; surface = aim.y; aim = null;   // gone
                }
            }
            case 2 -> {
                settleTilt(0); noPhysics = true;
                boolean cracking = aim != null; double deep = Math.max(server.getMinBuildHeight() - 40, surface - DRILL_DEPTH);
                if (!cracking) {   // it follows, underneath; only the ground shaking gives it away
                    surface = groundLevel(server, target.position().add(0, 0.5, 0));
                    Vec3 to = new Vec3(target.getX(), deep, target.getZ()).subtract(position());
                    setPos(position().add(to.length() > 1.5 ? to.normalize().scale(1.5) : to)); hurtMarked = true;
                    if (t % 3 == 0) rumble(server, new Vec3(getX(), surface, getZ()));
                    if (t % 5 == 0) shake(server, new Vec3(getX(), surface, getZ()), 18, 0.18F, 6);
                    if (t < DRILL_STALK) return;
                    aim = new Vec3(target.getX(), surface, target.getZ());
                    effect(AerocolossusEffectPayload.CRACKS, aim, aim, BURST_RADIUS, DRILL_CRACK);
                    server.playSound(null, aim.x, aim.y, aim.z, SoundEvents.WARDEN_EMERGE, getSoundSource(), 5, 1.4F);
                    return;
                }
                setPos(aim.x, deep, aim.z); hurtMarked = true;
                if (t % 2 == 0) { rumble(server, aim); shake(server, aim, 20, 0.3F, 5); }
                if (t >= DRILL_STALK + DRILL_CRACK) surfaceAt(server, aim);
            }
            default -> {
                settleTilt(0);
                Vec3 up = new Vec3(0, t < 8 ? 1.5 - t * 0.12 : 0.3, 0);
                flyStep(server, up, true);
                if (t >= DRILL_OUT) { velocity = up; endCast(); }
            }
        }
    }
    private void rumble(ServerLevel server, Vec3 at) {
        BlockState ground = server.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, 24, 2.2, 0.1, 2.2, 0.2);
        server.playSound(null, at.x, at.y, at.z, ground.getSoundType().getBreakSound(), getSoundSource(), 2.5F, 0.5F);
    }
    /** Out of the ground there: a hole, a burst, and everything over it thrown up. */
    void surfaceAt(ServerLevel server, Vec3 at) {
        noPhysics = false; rise(server);
        carveSphere(server, at.add(0, -1, 0), BURST_RADIUS, 700); carveSphere(server, at.add(0, 4, 0), 4, 300);
        setPos(at.x, at.y - 1, at.z); velocity = Vec3.ZERO; hurtMarked = true;
        stage(3);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BURST_RADIUS + 1, 5, BURST_RADIUS + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 away = victim.position().subtract(at).multiply(1, 0, 1);
            if (away.length() > BURST_RADIUS + victim.getBbWidth() / 2) continue;
            wound(victim, skill("drill_burst"));
            push(victim, (away.lengthSqr() < 0.01 ? forward() : away.normalize()).scale(0.7).add(0, 1.5, 0));
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 2, 1.5, 0.5, 1.5, 0);
        for (int i = 0; i < 3; i++) rumble(server, at);
        effect(AerocolossusEffectPayload.RING, at.add(0, 0.5, 0), new Vec3(0, 1, 0), 12, 12);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.6F); playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 8, 1);
        shake(server, at, 32, 0.8F, 14);
    }
    /** 40 a tick to all that touch its spinning body (ignoring invulnerability). */
    int drillContact(ServerLevel server) {
        int hits = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(core(), core()).inflate(DRILL_RADIUS + 1.5), e -> BossTargeting.validVictim(this, e))) {
            if (!wound(victim, skill("drill"))) continue;
            hits++;
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 0.01) push(victim, away.normalize().scale(0.6).add(0, 0.4, 0));
        }
        return hits;
    }

    // --- Nem Mais um Passo ---
    /**
     * It draws breath and screams so loud that everything in a huge cone in front of it (48 blocks, 80 degrees wide) is
     * hurled away and paralysed for 10 seconds, with weakness and nausea. Glass in the cone shatters; a wall between it and
     * its prey muffles the scream.
     */
    private void tickScream(ServerLevel server, LivingEntity target) {
        hover(server, castTicks < SCREAM_AT && target != null ? target.position() : null, 12);
        if (target != null) settleTilt(Mth.clamp(pitchOf(target.position().subtract(on("boca"))), -30, 30));
        if (castTicks < SCREAM_AT) {
            Vec3 e = on("boca");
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
        Vec3 e = on("boca"), direction = target != null ? target.getBoundingBox().getCenter().subtract(e).normalize() : forward();
        playSound(UCDM.AEROCOLOSSUS_SCREAM.get(), 10, 0.9F);
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 8, 0.6F);
        effect(AerocolossusEffectPayload.SCREAM, e, e.add(direction.scale(SCREAM_RANGE)), SCREAM_RANGE * Math.tan(Math.acos(SCREAM_COS)), 26);
        shake(server, e, 40, 0.5F, 16);
        shatter(server, e, direction);   // first the windows: they are no shelter
        int struckCount = 0;
        for (Entity victim : server.getEntities(this, getBoundingBox().inflate(SCREAM_RANGE), entity -> entity.isAlive() && !(entity instanceof BodyPart) && !(entity instanceof AerocolossusTornadoEntity))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(e);
            double distance = offset.length();
            if (distance > SCREAM_RANGE || distance < 1.0E-3 || offset.scale(1 / distance).dot(direction) < SCREAM_COS || !open(server, e, victim)) continue;
            Vec3 gust = offset.scale(1 / distance).scale(3.2 * (1 - distance / (SCREAM_RANGE * 1.4))); gust = new Vec3(gust.x, Math.max(0.5, gust.y + 0.5), gust.z);
            if (victim instanceof LivingEntity living) {
                if (!BossTargeting.validVictim(this, living)) continue;
                Paralysis.apply(living, PARALYSIS_TICKS, true);
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PARALYSIS_TICKS, 1), this);
                living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, PARALYSIS_TICKS, 0), this);
                push(living, gust);
                struckCount++;
            } else { victim.setDeltaMovement(gust); victim.hurtMarked = true; }
        }
        return struckCount;
    }
    /** Every pane and block of glass in the cone breaks. */
    int shatter(ServerLevel server, Vec3 e, Vec3 direction) {
        int broken = 0; Vec3 end = e.add(direction.scale(SCREAM_RANGE)); AABB box = new AABB(e, end).inflate(20);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 600) break;
            Vec3 offset = Vec3.atCenterOf(pos).subtract(e); double distance = offset.length();
            if (distance > SCREAM_RANGE || distance > 0.5 && offset.scale(1 / distance).dot(direction) < SCREAM_COS || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!state.is(Tags.Blocks.GLASS_BLOCKS) && !state.is(Tags.Blocks.GLASS_PANES)) continue;
            if (broken++ % 6 == 0) server.levelEvent(2001, pos, Block.getId(state));   // with its sound and shards
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return broken;
    }

    // --- Tornado de Almas ---
    /** It raises its wings and calls the colossal Soul Tornado down on its prey. */
    private void tickSoulTornado(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 10);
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
                server.addFreshEntity(tornado); soul = tornado;
            }
            server.playSound(null, at.x, at.y, at.z, UCDM.AEROCOLOSSUS_SOUL_TORNADO.get(), getSoundSource(), 10, 0.8F);
            playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 10, 0.6F);
        }
        if (castTicks >= SOUL_CAST) endCast();
    }

    // --- Rapina ---
    /** How much of its health they must take from it, while it carries one of them, to make it let go. */
    static final float SNATCH_ESCAPE = 0.03F;
    /**
     * It stoops with both feet out, closes them on its prey and climbs 35 blocks with it, then flings it down. Wounded enough
     * on the way up ({@link #SNATCH_ESCAPE}) it lets go; and an ender pearl takes its prey out of its claws.
     */
    private void tickSnatch(ServerLevel server, LivingEntity target) {
        int t = stageTicks();
        switch (stage()) {
            case 0 -> {
                if (target == null || !target.isAlive() || castTicks > SNATCH_DIVE) { endCast(); return; }
                Vec3 claws = PATHS.at("snatch_dive", "garra_d", castTicks), goal = target.position().add(0, target.getBbHeight() * 0.7, 0);
                turnToward(target.position(), 16);
                Vec3 to = goal.subtract(local(0, claws.y, claws.z));
                Vec3 wanted = castTicks < 8 ? new Vec3(0, 0.35, 0).add(forward().scale(-0.2)) : to.normalize().scale(Math.min(SNATCH_SPEED, to.length()));   // it gathers itself first: that is the warning
                velocity = velocity.add(wanted.subtract(velocity).scale(0.45));
                settleTilt(0); flyStep(server, velocity, true);
                if (castTicks == 8) playSound(UCDM.AEROCOLOSSUS_DRILL.get(), 5, 1.3F);
                if (castTicks > 8 && between("garra_e", "garra_d").distanceTo(goal) < 1.8 + target.getBbWidth() / 2) grab(target);
            }
            case 1 -> {
                if (held == null || !held.isAlive() || heldAt != null && held.position().distanceTo(heldAt) > 5) {   // dead, or gone in a pearl's flash
                    held = null; stage(2); return;
                }
                if (snatchHurt >= getMaxHealth() * SNATCH_ESCAPE) { letGo(false); stage(2); playSound(UCDM.AEROCOLOSSUS_HURT.get(), 8, 0.8F); return; }
                settleTilt(0);
                Vec3 up = new Vec3(0, CLIMB_SPEED, 0).add(forward().scale(0.25));
                velocity = velocity.add(up.subtract(velocity).scale(0.3)); flyStep(server, velocity, true);
                Vec3 claws = between("garra_e", "garra_d");
                heldAt = claws.subtract(0, held.getBbHeight() * 0.8, 0); PyrotitanEntity.hold(held, heldAt);
                if (t % 9 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 5, 0.75F);
                if (t >= SNATCH_CLIMB) stage(2);
            }
            default -> {
                settleTilt(0); velocity = velocity.scale(0.85); flyStep(server, velocity, false);
                if (t == 3 && held != null) letGo(true);
                if (t >= SNATCH_DROP) endCast();
            }
        }
    }
    void grab(LivingEntity target) {
        held = target; heldAt = null; snatchHurt = 0; target.stopRiding(); if (target instanceof ServerPlayer player) player.stopFallFlying();
        stage(1); velocity = Vec3.ZERO;
        playSound(UCDM.AEROCOLOSSUS_BITE.get(), 5, 0.6F); playSound(UCDM.AEROCOLOSSUS_AMBIENT.get(), 8, 0.9F);
    }
    LivingEntity held() { return held; }
    /** Flung down with the claws closing on it one last time, or just let slip. */
    private void letGo(boolean flung) {
        LivingEntity prey = held; held = null; heldAt = null;
        if (prey == null || !prey.isAlive()) return;
        if (flung) { wound(prey, skill("snatch")); playSound(SoundEvents.PLAYER_ATTACK_STRONG, 5, 0.6F); }
        PyrotitanEntity.launch(prey, flung ? new Vec3(velocity.x * 0.5, -1.8, velocity.z * 0.5) : Vec3.ZERO);
    }

    // --- Olho do Furacão ---
    /** With one turning beat of its wings it raises a hurricane round its prey: only its eye is calm, and the eye wanders. */
    private void tickHurricane(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 8);
        if (castTicks % 10 == 0) playSound(UCDM.AEROCOLOSSUS_WINGS.get(), 6, 0.6F);
        if (castTicks == HURRICANE_RELEASE) {
            Vec3 at = groundBelow(server, target != null ? target.position().add(0, 0.5, 0) : local(0, 0, 10));
            AerocolossusTornadoEntity hurricane = UCDM.AEROCOLOSSUS_TORNADO.get().create(server);
            if (hurricane != null) {
                hurricane.setupHurricane(this, skill("hurricane"));
                hurricane.moveTo(at.x, at.y, at.z, 0, 0); server.addFreshEntity(hurricane);
            }
            server.playSound(null, at.x, at.y, at.z, UCDM.AEROCOLOSSUS_TORNADO_SOUND.get(), getSoundSource(), 10, 0.5F);
            shake(server, at, 30, 0.3F, 20);
        }
        if (castTicks >= HURRICANE_CAST) endCast();
    }

    // --- Lâminas de Vento ---
    static final double BLADE_SPEED = 1.6, BLADE_HALF = 5.5; static final int BLADE_LIFE = 28;
    /** A blade of air on its way: upright or lying flat, it cuts blocks and creatures along its edge. */
    private static final class Blade {
        final Vec3 way, edge; final Set<UUID> cut = new HashSet<>(); Vec3 at; int age;
        Blade(Vec3 at, Vec3 way, boolean upright) {
            this.at = at; this.way = way; Vec3 side = new Vec3(-way.z, 0, way.x); side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
            edge = upright ? side.cross(way).normalize() : side;
        }
    }
    private final List<Blade> blades = new ArrayList<>();
    /** Each beat of its wings lets a blade of air go: one upright (step aside), the next lying flat at waist height (jump it). */
    private void tickWindBlades(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 9);
        for (int i = 0; i < BLADES_AT.length; i++) if (castTicks == BLADES_AT[i] && target != null) loose(server, target, i % 2 == 0);
        if (castTicks >= BLADES_CAST) endCast();
    }
    void loose(ServerLevel server, LivingEntity target, boolean upright) {
        Vec3 goal = target.position().add(0, upright ? target.getBbHeight() * 0.5 : 0.7, 0), from = local(0, 0, 6);
        from = new Vec3(from.x, grounded() ? Math.max(goal.y, getY() + (upright ? 3 : 0.7)) : getY() + 4, from.z);
        Vec3 way = goal.subtract(from); way = way.lengthSqr() < 0.01 ? forward() : way.normalize();
        blades.add(new Blade(from, way, upright));
        effect(upright ? AerocolossusEffectPayload.BLADE_UPRIGHT : AerocolossusEffectPayload.BLADE_LEVEL, from, from.add(way.scale(BLADE_SPEED * BLADE_LIFE)), BLADE_HALF, BLADE_LIFE);
        playSound(UCDM.AEROCOLOSSUS_BLADES.get(), 5, upright ? 1.1F : 1.35F); playSound(SoundEvents.BREEZE_SHOOT, 5, 0.8F);
    }
    private void tickBlades(ServerLevel server) {
        for (var each = blades.iterator(); each.hasNext(); ) {
            Blade blade = each.next(); Vec3 from = blade.at; blade.at = from.add(blade.way.scale(BLADE_SPEED));
            int cut = 0;
            for (double e = -BLADE_HALF; e <= BLADE_HALF; e += 0.5) for (double step = 0; step < BLADE_SPEED; step += 0.8)
                if (dig(server, BlockPos.containing(from.add(blade.way.scale(step)).add(blade.edge.scale(e))), cut % 4 == 0)) cut++;
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, blade.at).inflate(BLADE_HALF + 1), v -> BossTargeting.validVictim(this, v))) {
                if (!blade.cut.contains(victim.getUUID()) && crosses(blade, from, victim)) {
                    blade.cut.add(victim.getUUID()); wound(victim, skill("wind_blades")); push(victim, blade.way.scale(0.8).add(0, 0.25, 0));
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.5), victim.getZ(), 2, 0.3, 0.3, 0.3, 0);
                }
            }
            if (++blade.age >= BLADE_LIFE) each.remove();
        }
    }
    /** Whether the edge passes through that creature on this tick: as thin as it looks, so that jumping it, or a step aside, is enough. */
    private static boolean crosses(Blade blade, Vec3 from, LivingEntity victim) {
        AABB box = victim.getBoundingBox().inflate(0.2);
        for (double step = 0; step <= BLADE_SPEED; step += 0.4) for (double e = -BLADE_HALF; e <= BLADE_HALF; e += 0.4)
            if (box.contains(from.add(blade.way.scale(step)).add(blade.edge.scale(e)))) return true;
        return false;
    }

    // --- Chuva de Penas ---
    static final int FEATHERS_EACH = 6;
    /** Its tail whips golden feathers over its back at its prey, five volleys; they stay stuck in the ground, glowing, until it calls them back, and they cut again all the way to it. */
    private void tickFeathers(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), castTicks < 36 ? 9 : 4);
        for (int at : FEATHERS_AT) if (castTicks == at && target != null) {
            Vec3 from = on("pena");
            for (int i = 0; i < FEATHERS_EACH; i++) {
                Vec3 goal = target.position().add(target.getDeltaMovement().multiply(4, 0, 4)).add(0, 0.6, 0).add(i == 0 ? Vec3.ZERO : new Vec3(random.nextGaussian() * 3.6, 0, random.nextGaussian() * 3.6));
                GoldenFeatherEntity feather = UCDM.GOLDEN_FEATHER.get().create(server); if (feather == null) continue;
                feather.shoot(this, from, goal, skill("feathers")); server.addFreshEntity(feather); feathers.add(feather);
            }
            playSound(SoundEvents.TRIDENT_THROW.value(), 5, 1.3F); playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 5, 1.2F);
        }
        if (castTicks == FEATHERS_WARN) { playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 7, 0.7F); for (GoldenFeatherEntity feather : feathers) feather.stir(); }
        if (castTicks == FEATHERS_RECALL) { playSound(SoundEvents.TRIDENT_RETURN, 8, 0.7F); for (GoldenFeatherEntity feather : feathers) feather.recall(); }
        if (castTicks >= FEATHERS_CAST) endCast();
    }

    // --- Corrente Descendente ---
    static final double COLUMN_HEIGHT = 60;
    /** A circle marked on the ground, and a second and a half later all the air above it comes down on it: flyers are knocked out of the sky. In the storm, three. */
    private void tickDownburst(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 8);
        if (castTicks == DOWNBURST_MARK && target != null) {
            markColumn(server, target.position().add(target.getDeltaMovement().multiply(6, 0, 6)), DOWNBURST_STRIKE - DOWNBURST_MARK);
            if (storming()) for (int i = 0; i < 2; i++) { double a = random.nextDouble() * Math.PI * 2; markColumn(server, target.position().add(Math.cos(a) * 9, 0, Math.sin(a) * 9), DOWNBURST_STRIKE + 6 * (i + 1) - DOWNBURST_MARK); }
        }
        if (castTicks >= DOWNBURST_CAST) endCast();
    }
    private void markColumn(ServerLevel server, Vec3 over, int ticks) {
        Vec3 at = new Vec3(over.x, groundLevel(server, over.add(0, 0.5, 0)), over.z);
        if (at.y < over.y - 90) at = over;
        bursts.add(new Burst(at, server.getGameTime() + ticks));
        effect(AerocolossusEffectPayload.DOWNBURST_MARK, at, at.add(0, COLUMN_HEIGHT, 0), DOWNBURST_RADIUS, ticks);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_INHALE, getSoundSource(), 4, 0.6F);
    }
    private void tickBursts(ServerLevel server) {
        for (var each = bursts.iterator(); each.hasNext(); ) {
            Burst burst = each.next(); if (server.getGameTime() < burst.due) continue;
            each.remove(); downburst(server, burst.at);
        }
    }
    int downburst(ServerLevel server, Vec3 at) {
        int crushed = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at.x, at.y - 2, at.z, at.x, at.y + COLUMN_HEIGHT, at.z).inflate(DOWNBURST_RADIUS + 1, 0, DOWNBURST_RADIUS + 1), e -> BossTargeting.validVictim(this, e))) {
            if (victim.position().subtract(at).multiply(1, 0, 1).length() > DOWNBURST_RADIUS + victim.getBbWidth() / 2) continue;
            if (victim instanceof ServerPlayer player) player.stopFallFlying();
            wound(victim, skill("downburst")); push(victim, new Vec3(0, -3.5, 0)); crushed++;
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), this);
        }
        effect(AerocolossusEffectPayload.DOWNBURST, at, at.add(0, COLUMN_HEIGHT, 0), DOWNBURST_RADIUS, 16);
        effect(AerocolossusEffectPayload.RING, at.add(0, 0.6, 0), new Vec3(0, 1, 0), DOWNBURST_RADIUS + 6, 12);
        carveSphere(server, at.add(0, 1.2, 0), DOWNBURST_RADIUS - 1.5, 160);   // the ground sinks under it
        for (int i = 0; i < 40; i++) { double a = i * Math.PI / 20; server.sendParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * 4, at.y + 0.4, at.z + Math.sin(a) * 4, 0, Math.cos(a), 0.08, Math.sin(a), 0.9); }
        server.playSound(null, at.x, at.y, at.z, UCDM.AEROCOLOSSUS_BOOM.get(), getSoundSource(), 7, 0.7F);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, getSoundSource(), 6, 0.6F);
        shake(server, at, 26, 0.6F, 12);
        return crushed;
    }

    // --- Vácuo ---
    /**
     * It sucks the air out of a sphere of 24 blocks for almost 3 seconds: everyone in it is drawn in and runs out of breath;
     * then all of it comes back at once. A wall in between shelters from both.
     */
    private void tickVacuum(ServerLevel server, LivingEntity target) {
        hover(server, target != null && castTicks < VACUUM_START ? target.position() : null, 8);
        Vec3 c = core();
        if (castTicks >= VACUUM_START && castTicks < VACUUM_BOOM - 4) {
            for (LivingEntity victim : inVacuum(server, c)) {
                Vec3 to = c.subtract(victim.getBoundingBox().getCenter()); double distance = to.length();
                if (castTicks % 2 == 0 && distance > 4) push(victim, victim.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.24)));
                victim.setAirSupply(Math.max(-10, victim.getAirSupply() - 14));
                if (castTicks % 10 == 0 && victim.getAirSupply() <= 0) wound(victim, skill("vacuum") * 0.12F);
            }
            for (Entity loose : server.getEntities(this, new AABB(c, c).inflate(VACUUM_RADIUS), e -> !(e instanceof LivingEntity) && !(e instanceof BodyPart) && !(e instanceof AerocolossusTornadoEntity))) {
                loose.setDeltaMovement(loose.getDeltaMovement().add(c.subtract(loose.position()).normalize().scale(0.12))); loose.hurtMarked = true;
            }
            if (castTicks % 8 == 0) playSound(SoundEvents.BREEZE_INHALE, 6, 0.4F + castTicks * 0.008F);
        }
        if (castTicks == VACUUM_BOOM) {
            for (LivingEntity victim : inVacuum(server, c)) {
                Vec3 away = victim.getBoundingBox().getCenter().subtract(c); double distance = away.length();
                wound(victim, skill("vacuum") * (float) (1 - 0.6 * distance / VACUUM_RADIUS));
                push(victim, away.normalize().scale(2.6 - 1.2 * distance / VACUUM_RADIUS).add(0, 0.6, 0));
                victim.setAirSupply(victim.getMaxAirSupply());
            }
            effect(AerocolossusEffectPayload.VACUUM_BOOM, c, c, VACUUM_RADIUS, 16);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 3, 2, 1, 2, 0);
            playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 10, 0.6F); playSound(SoundEvents.WARDEN_SONIC_BOOM, 8, 0.8F);
            shake(server, c, 40, 0.8F, 14);
        }
        if (castTicks >= VACUUM_CAST) endCast();
    }
    private List<LivingEntity> inVacuum(ServerLevel server, Vec3 c) {
        return server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(VACUUM_RADIUS), e -> BossTargeting.validVictim(this, e) && e.getBoundingBox().getCenter().distanceTo(c) <= VACUUM_RADIUS && open(server, c, e));
    }

    // --- The storm: its second phase ---
    private boolean broughtStorm, falling;
    /** Below half its health it opens its wings to the sky and roars, and the storm closes in. */
    private void tickStormBegins(ServerLevel server, LivingEntity target) {
        hover(server, target == null ? null : target.position(), 6);
        if (castTicks == STORM_ROAR) {
            entityData.set(STORMING, true);
            if (!server.isThundering() && server.dimensionType().hasSkyLight() && !testing(server)) { server.setWeatherParameters(0, 12000, true, true); broughtStorm = true; }
            playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 12, 0.6F); playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.7F);
            effect(AerocolossusEffectPayload.RING, core(), new Vec3(0, 1, 0), 30, 18);
            shake(server, position(), 48, 0.6F, 20);
            for (LivingEntity near : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12), e -> BossTargeting.validVictim(this, e))) {
                Vec3 away = near.position().subtract(position()).multiply(1, 0, 1);
                push(near, (away.lengthSqr() < 0.01 ? forward() : away.normalize()).scale(1.8).add(0, 0.6, 0));
            }
            for (int i = 0; i < 4; i++) flash(server, position().add(Math.cos(i * Math.PI / 2 + 0.6) * 14, 0, Math.sin(i * Math.PI / 2 + 0.6) * 14));
            for (int i = 0; i < cooldowns.length; i++) cooldowns[i] /= 2;
        }
        if (castTicks >= STORM_CAST) endCast();
    }
    /** Every test shares one sky: his storm would darken the others. */
    private static boolean testing(ServerLevel server) { return server.getServer() instanceof net.minecraft.gametest.framework.GameTestServer; }
    /** Lightning all around, that strikes no one. */
    private void tickStorm(ServerLevel server) {
        if (tickCount % 50 != 0 || testing(server)) return;
        double a = random.nextDouble() * Math.PI * 2, r = 20 + random.nextInt(24);
        flash(server, position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
    }
    private static void flash(ServerLevel server, Vec3 at) {
        BlockPos pos = BlockPos.containing(at); if (!server.hasChunkAt(pos)) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(server); if (bolt == null) return;
        bolt.moveTo(at.x, server.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()), at.z); bolt.setVisualOnly(true); server.addFreshEntity(bolt);
    }
    /** The storm it brought goes with it. */
    private void calm(ServerLevel server) {
        if (held != null) letGo(false);
        if (broughtStorm) { server.setWeatherParameters(6000, 0, false, false); broughtStorm = false; }
    }

    // --- Its arrival: something bites the kite ---
    /** Out of the clouds, straight at the kite: its jaws close on it {@link #ARRIVAL_BITE} ticks from now. */
    void arrive(LivingEntity flyer, Vec3 at) {
        begin(ARRIVAL, 0); kite = at; setTarget(flyer);
        playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 10, 0.8F);
    }
    private void tickArrival(ServerLevel server, LivingEntity target) {
        if (castTicks <= ARRIVAL_BITE && kite != null) {
            faceTarget(kite);
            Vec3 mouth = PATHS.at("bite_kite", "boca", ARRIVAL_BITE), goal = kite.subtract(forward().scale(mouth.z)).subtract(0, mouth.y, 0);
            velocity = goal.subtract(position()).scale(1.0 / (ARRIVAL_BITE + 1 - castTicks));
            flyStep(server, velocity, true);
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 4, getZ(), 14, 3, 1, 3, 0.1);
            if (castTicks == ARRIVAL_BITE) {
                playSound(UCDM.AEROCOLOSSUS_BITE.get(), 8, 0.6F); playSound(UCDM.AEROCOLOSSUS_ROAR.get(), 12, 0.8F);
                for (KiteEntity eaten : server.getEntitiesOfClass(KiteEntity.class, new AABB(kite, kite).inflate(6))) eaten.devoured();
                shake(server, kite, 60, 0.5F, 14);
                velocity = velocity.normalize().scale(1.2);
            }
            return;
        }
        velocity = velocity.scale(0.93).add(0, 0.03, 0); settleTilt(0); flyStep(server, velocity, false);
        if (castTicks >= ARRIVAL_CAST) { kite = null; globalCooldown = 60; endCast(); }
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
        float before = getHealth();
        boolean hit = super.hurt(source, damage);
        if (!hit) return false;
        BossTargeting.revealAggressor(this, source);
        float lost = before - getHealth();
        if (held != null) snatchHurt += lost;
        if (soul != null) { if (soul.isRemoved()) soul = null; else soul.wounded(lost); }
        if (isAlive() && cast() == EYE_BEAM && castTicks < BEAM_CHARGE && source.getDirectEntity() instanceof Projectile shot && inTheEye(shot) && level() instanceof ServerLevel server) {
            Vec3 e = eye(); endCast(); begin(STUNNED, 0);
            server.sendParticles(VIOLET, e.x, e.y, e.z, 60, 0.5, 0.5, 0.5, 0.3); server.sendParticles(ParticleTypes.FLASH, e.x, e.y, e.z, 1, 0, 0, 0, 0);
        }
        return true;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.AEROCOLOSSUS.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isInWall() { return !buried() && super.isInWall(); }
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
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) calm(server);   // however he goes, but for a chunk that unloads
        held = null; pursuit.clear(); bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void setCustomName(net.minecraft.network.chat.Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putBoolean("Grounded", grounded()); tag.putBoolean("Storming", storming()); tag.putBoolean("BroughtStorm", broughtStorm);
        if (buried()) tag.putDouble("Buried", surface);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); entityData.set(GROUNDED, tag.getBoolean("Grounded")); entityData.set(STORMING, tag.getBoolean("Storming")); broughtStorm = tag.getBoolean("BroughtStorm");
        if (tag.contains("Buried")) setPos(getX(), tag.getDouble("Buried") + 8, getZ());   // saved under the ground, it is back in the air above it
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }
}
