package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.NightmareBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Kakareko, the Demon of Enigmatic Nightmares. The same class serves three roles: the real boss, its clones
 * (die to any damage, vanish with their owner) and the dream version met after sleeping, which only becomes
 * the real boss when caught with a Nightmare Catcher.
 *
 * Everything it does follows its animations (Recursos/kakareko/animacoes.py): a blow lands on the tick the claws or the jaws
 * get there, the laser leaves the eye where the model has it, and the gait advances with the ground it covers.
 *
 * It fights in a fixed order (see ORDER), so that the fight can be learnt: every skill is announced, has a way out, and it rests
 * for three seconds now and then. Its blows are struck on the move, and its skills go where its prey is heading (see {@link Onslaught}). What a skill leaves in the world is a {@link KakarekoSpellEntity}; what it does to the minds of
 * its prey is {@link NightmareFear}.
 */
public class KakarekoEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.KAKAREKO, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.KAKAREKO_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLONE = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DREAM = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    /** The melee blow under way: 0 none, else one of the blows below, negative when mirrored. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    /** Which part of a skill of several parts it is in. */
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    static final int CLAW = 1, BITE = 2, SLAM = 3;
    /** Closer than this (blocks, from its centre) it stops walking and just fights. */
    private static final double ARMS_LENGTH = 2.8;
    /** By blow: the tick it lands and the ticks its animation takes. */
    static final int[] BLOW_HIT = {0, 7, 7, 16}, BLOW_TICKS = {0, 17, 16, 30};
    /** The slam: from when to when it stays up on its hind legs before it comes down, and how wide of 2.6 blocks ahead it strikes. */
    private static final int REARED = 10, DROPS = 13; private static final double SLAM_RADIUS = 3;
    /** How far aside of straight ahead its claws and jaws still reach, and from how far it starts a blow: the first one, and those that follow. */
    private static final double LANE = 0.65, OPENS = 5, FOLLOWS = 6.5;
    public static final int LASER = 1, TORNADO = 2, CLONING = 3, STEP = 4, NIGHTMARE = 5, CHARGE = 6, HYPNOSIS = 7, FALL = 8, DARK = 9, EYES = 10, DAGGER = 11,
            TAR = 12, FEIGN = 13, REST = 14, BROKEN = 15, DIZZY = 16, AMBUSH = 17;
    /** Steps of the order that are not skills: four blows, and a while hidden among its clones. */
    static final int BLOWS = -1, AMONG = -2;
    /** The order it fights in while above 60% of its health, and the one after that. */
    static final int[][] ORDER = {{BLOWS, CHARGE, DAGGER, REST, BLOWS, TORNADO, LASER, CLONING, AMONG, REST},
            {BLOWS, CHARGE, HYPNOSIS, DAGGER, REST, BLOWS, TAR, TORNADO, FALL, LASER, REST, BLOWS, DARK, EYES, CLONING, AMONG, REST}};
    /** It breathes this long between two moves; a step it cannot carry out (its prey is out of reach) is skipped after this long. */
    private static final int BREATH = Onslaught.BREATH, STEP_LIMIT = 160;
    static final int LASER_START = 20, LASER_END = 100, CLONES = 4, CLONE_LIFETIME = 600, NIGHTMARE_DURATION = 600;
    /** Its eye hurts once every so many ticks, ten times in all, and follows its prey no faster than so many blocks per tick where they are. */
    static final int LASER_PULSE = 8, LASER_PULSES = 10; static final double LASER_SWEEP = 0.17, LASER_RANGE = 40;
    /** Charge: scraping the ground, and skidding to a halt, in ticks; how fast it runs, in blocks per tick; how many times. */
    static final int SCRAPE = 20, BRAKE = 10, CHARGES = 3; static final double CHARGE_SPEED = 0.8;
    static final int[] TORNADOES = {20, 40};
    static final int HYPNOSIS_HIT = 30, HYPNOSIS_END = 46, FALL_END = 35, EYES_OPEN = 12, EYES_END = 160, DAGGER_THROW = 15, DAGGER_CATCH = 12, TAR_SLAM = 16, TAR_END = 30;
    /** Within so many degrees of the eye counts as looking at it. */
    static final double HYPNOSIS_CONE = 35;
    /** Lights Out: they fade, and then three lunges, each crouching, leaping and landing. */
    static final int DARK_FADE = 15, LUNGES = 3, LUNGE = 35, LUNGE_GO = 18, LUNGE_LAND = 26;
    static final int FEIGN_TICKS = 80, AMBUSH_HIT = 14, AMBUSH_END = 28, BROKEN_TICKS = 40, DIZZY_TICKS = 60, NIGHTMARE_GO = 40;
    private static final float[] NIGHTMARE_AT = {0.6F, 0.25F}; private static final float FEIGN_AT = 0.4F;
    /** Cloning: the tick it splits and the ticks the whole gesture takes, of which the copies are born at the split. */
    static final int SPLIT = 20, CLONING_TICKS = 35, UNFOLD_TICKS = CLONING_TICKS - SPLIT;
    /** Nightmare Step, in cast ticks: it shudders and shrinks, is gone, is seen again beside its prey, and has done screaming at it. */
    static final int STEP_GO = 9, STEP_BACK = 12, STEP_END = 34;
    /** How far from its prey it comes out. */
    static final double STEP_BESIDE = 4.5;
    static final int DREAM_DURATION = 900, DREAM_APPROACH = 160;
    /** How much bigger than one block per 16 texels it is drawn (Recursos/kakareko/exportar_modelo.py measures the model with it). */
    public static final float SCALE = 1.6F;
    private static final DustParticleOptions RED_DUST = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 2.5F), RED_MOTE = new DustParticleOptions(new Vector3f(0.75F, 0.03F, 0.03F), 0.9F);

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[6];
    private int castTicks, phaseTicks, globalCooldown = 60, attackTicks, blows, blockedTicks, lastHurtSound = -100;
    /** Ticks of the present skill and blow the clocks have counted this very tick. */
    private int castSteps, attackSteps;
    /** Whoever eats before it: ticks left of the warning, whether the blow under way is that one, and until the next. */
    private int snatchIn, snatchCooldown; private boolean snatching;
    private final Lead lead = new Lead();
    // The order of the fight: which step it is in, for how long, how many blows it has struck in it, for how long its prey has been out of sight
    private int step, stepTicks, combo, hiddenTicks, nightmares;
    private boolean wounded, feigned;
    // Of the skill under way
    private Vec3 way = Vec3.ZERO, beam;
    private int runTicks, turns;
    private double lunge;
    private final java.util.Set<LivingEntity> struck = new java.util.HashSet<>();
    private CurvedDaggerEntity dagger;
    /** Whom its eye has paralysed, and for how many ticks more. */
    private final Map<LivingEntity, Integer> held = new java.util.HashMap<>();
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    // Clone
    private UUID cloneOwner;
    private int cloneLife;
    /** See restorePortals(). */
    private final Map<BlockPos, BlockState> portalBlocks = new LinkedHashMap<>();
    // Enigmatic Nightmare session (this boss took a target into the nightmare dimension)
    private UUID nightmareTarget;
    private int nightmareTicks, fragments;
    private ResourceKey<Level> returnLevel;
    private Vec3 returnPos;
    // Dream (first nightmare after sleeping)
    private UUID dreamer;
    private int dreamTicks, dreamApproach;

    public KakarekoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 450; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }

    // --- The body: the upright half is the entity's own box, the head and the hindquarters are parts of their own ---
    private static final ModelPaths PATHS = new ModelPaths("kakareko");
    private static final String[] PARTS = {"cabeca", "garupa"};
    private final BodyPart[] parts = {new BodyPart(this, 1.7F, 1.3F), new BodyPart(this, 2F, 3.2F)};
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    private void placeParts() {
        for (int i = 0; i < parts.length; i++) { Vec3 at = modelPoint(PARTS[i], 0); parts[i].place(at.x, at.y, at.z); }
    }
    /** Where a point of the model is, in blocks to its right, up and ahead of its feet. */
    private Vec3 modelPoint(String point, float partial) {
        if (isDeadOrDying()) return PATHS.at("morte", point, BossDeath.ticks(this) + partial);
        float acting = acting(partial);
        Vec3 calm = PATHS.at("parada", point, tickCount + partial);
        return acting <= 0 || lastAnimation == null ? calm : calm.lerp(PATHS.at(lastAnimation, point, lastAnimationTicks(partial)), acting);
    }

    // --- What it is doing, on both sides, for the renderer, the eye and the hitboxes ---
    private final Tempo castClock = new Tempo(), phaseClock = new Tempo(), attackClock = new Tempo();
    private int laughStarted = -200;
    /** How far into those two animations it is, and how fast the first one goes. */
    private float lastAge, lastPace = 1, formerAge;
    private String lastAnimation, formerAnimation;
    private float mix = 1, mixO = 1, acting, actingO, moving, movingO, galloping, gallopingO, stride, strideO, gallop, gallopO;
    /** 0..1: how much of it a blow or skill moves, how much it is on the move, and how much of that is a gallop. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float moving(float partial) { return smooth(Mth.lerp(partial, movingO, moving)); }
    public float galloping(float partial) { return smooth(Mth.lerp(partial, gallopingO, galloping)); }
    /** How many strides it has taken at a walk and at a gallop, counted by the ground covered: the hooves never slide. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float gallop(float partial) { return Mth.lerp(partial, gallopO, gallop); }
    public float laughTicks(float partial) { return tickCount - laughStarted + partial; }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** The animation of the blow or skill under way (null: none). */
    public String animation() {
        int attack = entityData.get(ATTACK), cast = castClock.ticks();
        if (attack != 0) return switch (Math.abs(attack)) { case CLAW -> attack > 0 ? "garra" : "garra_m"; case BITE -> "mordida"; default -> "esmagar"; };
        int phase = phase();
        return switch (cast()) {
            case LASER -> "olhar_laser"; case TORNADO -> "tempestade"; case CLONING -> "clones"; case NIGHTMARE -> "pesadelo";
            case STEP -> cast < STEP_BACK - 1 ? "sumir" : "surgir";
            case CHARGE -> phase % 3 == 0 ? "raspar" : phase % 3 == 1 ? "investida" : "frear";
            case HYPNOSIS -> "hipnose"; case FALL -> "queda"; case EYES -> "olhos"; case TAR -> "piche"; case FEIGN -> "morte_falsa"; case AMBUSH -> "emboscada";
            case DARK -> phase == 0 ? "sumir" : "bote";
            case DAGGER -> phase == 0 ? "adaga" : "apanhar";
            case REST -> "descanso"; case BROKEN -> "quebrado"; case DIZZY -> "tonto";
            default -> isClone() && !phantom && tickCount < UNFOLD_TICKS ? "desdobrar" : null;
        };
    }
    /** How fast the skill under way goes: through a second of warning in 0.7, unless what it warns of would hold its prey. */
    private float castPace() {
        int t = castClock.ticks();
        return switch (cast()) {
            case LASER -> t < LASER_START; case TORNADO -> t < TORNADOES[1]; case CHARGE -> phase() % 3 == 0;
            case DARK -> phase() > 0 && phaseClock.ticks() < LUNGE_GO; default -> false;
        } ? Onslaught.QUICK : 1;
    }
    /** And the blow: quick ones recover at once; the slam holds its breath up there, and then falls. */
    private float attackPace() {
        int blow = Math.abs(entityData.get(ATTACK)), t = attackClock.ticks();
        return (blow == SLAM ? t >= REARED && t < DROPS ? 0.4F : 1 : t >= BLOW_HIT[blow] ? 1.6F : 1) * (Onslaught.pressed(this) ? Onslaught.HURRY : 1);
    }
    private void tickClocks() {
        attackSteps = entityData.get(ATTACK) == 0 ? 0 : attackClock.tick(attackPace());
        if (cast() == 0) { castSteps = 0; return; }
        float pace = castPace(); castSteps = castClock.tick(pace); phaseClock.tick(pace);
    }
    /** How far the animation of what it is doing has got. */
    private float animationAge() {
        return entityData.get(ATTACK) != 0 ? attackClock.age(0, 1) : cast() == 0 ? tickCount
                : cast() == STEP ? castClock.age(0, 1) - (castClock.ticks() >= STEP_BACK - 1 ? STEP_BACK - 1 : 0) : phase() == 0 ? castClock.age(0, 1) : phaseClock.age(0, 1);
    }
    /** The same, but remembering the one that has just ended, which fades out from its last frame. */
    public String lastAnimation() { return lastAnimation; }
    public float lastAnimationTicks(float partial) { return lastAge + lastPace * partial; }
    /** The one before that, while one melts into the other (`mix`, 0 to 1). */
    public String formerAnimation() { return formerAnimation; }
    public float formerAnimationTicks(float partial) { return formerAge + partial; }
    public float mix(float partial) { return formerAnimation == null ? 1 : smooth(Mth.lerp(partial, mixO, mix)); }
    /** Blows from the waist up are added to the gait, and so is the charge; the rest take over the whole body. */
    public static boolean overGait(String animation) { return switch (animation) { case "garra", "garra_m", "mordida", "investida" -> true; default -> false; }; }
    /** How much of the head's pitch the head itself takes: all of it while the laser is out. */
    public float headAim(float partial) { return lastAnimation == null ? 1 : Mth.lerp(acting(partial), 1, "olhar_laser".equals(lastAnimation) ? 1 : 0.4F); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (castClock == null) return;   // still being made
        if (CAST.equals(key) && entityData.get(CAST) != 0) { castClock.start(); phaseClock.start(); }
        if (PHASE.equals(key)) { castClock.settle(); phaseClock.start(); }
        if (ATTACK.equals(key) && entityData.get(ATTACK) != 0) attackClock.start();
    }
    private void updateMotion() {
        tickClocks();
        actingO = acting; movingO = moving; gallopingO = galloping; strideO = stride; gallopO = gallop; mixO = mix;
        String animation = animation(); formerAge++;
        if (animation != null) {
            float age = animationAge();
            if (acting > 0.05F && lastAnimation != null && (!animation.equals(lastAnimation) || age < lastAge)) { formerAnimation = lastAnimation; formerAge = lastAge + lastPace; mix = mixO = 0; }
            lastAnimation = animation; lastAge = age; lastPace = entityData.get(ATTACK) != 0 ? attackPace() : castPace();
        } else { lastAge += lastPace; lastPace = 1; }
        mix = Mth.approach(mix, 1, 0.25F);
        acting = Mth.approach(acting, animation != null ? 1 : 0, animation != null ? 0.34F : 0.2F);
        // a copy is born in the very pose of the original; it comes out of a step, or of the dark, already crouching
        if ("desdobrar".equals(animation) || "surgir".equals(animation) || "emboscada".equals(animation) || "bote".equals(animation) && lastAge < 2) { acting = actingO = 1; mix = mixO = 1; }
        boolean running = cast() == CHARGE && phase() % 3 != 0;
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 1.5) moved = 0;   // a teleport, not a step
        moving = Mth.approach(moving, moved > 0.02 && cast() != DARK ? 1 : 0, running ? 0.4F : 0.15F);
        galloping = Mth.approach(galloping, moved > 0.2 ? 1 : 0, running ? 0.4F : 0.12F);
        stride += (float) (moved / PATHS.stride(isDream() ? "espreitar" : "andar"));
        gallop += (float) (moved / PATHS.stride("galope"));
        if (level().isClientSide && isAlive() && onGround() && !isInvisible()) hooves();
    }
    /** Each hoof is heard as it comes down (the phases of `andar` and `galope`). */
    private static final float[] GALLOP_HOOVES = {0, 0.11F, 0.39F, 0.51F};
    private void hooves() {
        boolean fast = galloping > 0.5F;
        for (int i = 0; i < 4; i++) {
            float phase = fast ? GALLOP_HOOVES[i] : i / 4F;
            if (Mth.floor((fast ? gallop : stride) - phase) == Mth.floor((fast ? gallopO : strideO) - phase)) continue;
            level().playLocalSound(getX(), getY(), getZ(), fast ? SoundEvents.HORSE_GALLOP : SoundEvents.HORSE_STEP, getSoundSource(), isDream() ? 0.4F : fast ? 1.1F : 0.8F, 0.5F + random.nextFloat() * 0.08F, false);
        }
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // see hooves()
    /** Eight blocks a second. */
    static final double SPEED = 0.4305;
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 950).add(Attributes.ATTACK_DAMAGE, 22)
                .add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, SPEED).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(PHASE, 0); builder.define(ATTACK, 0); builder.define(CLONE, false); builder.define(DREAM, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !busy() && dreamApproach == 0) {
            // it fights at arm's length instead of trampling over its target
            @Override public void tick() {
                super.tick();
                LivingEntity target = getTarget();
                if (target == null || target.position().subtract(position()).horizontalDistance() > ARMS_LENGTH + target.getBbWidth() / 2 || !withinReach(target) || !clearAttackPath(target)) return;
                getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setZza(0);
                if (entityData.get(ATTACK) == 0) turnTo(target, 18);
            }
            @Override protected boolean canPerformAttack(LivingEntity target) { return entityData.get(ATTACK) == 0 && opens(target); }
        });
    }

    public boolean isClone() { return entityData.get(CLONE); }
    public boolean isDream() { return entityData.get(DREAM); }
    public int cast() { return entityData.get(CAST); }
    public int phase() { return entityData.get(PHASE); }
    /** How far it is into the skill, and into the present part of it, on either side. */
    public float castAge(float partial) { return castClock.age(partial, castPace()); }
    public float phaseAge(float partial) { return phase() == 0 ? castAge(partial) : phaseClock.age(partial, castPace()); }
    public boolean isChanneling() { return cast() != 0; }
    /** Neither walks nor is pushed around: a skill, or the slam, which it does with all four legs. */
    private boolean rooted() { return isChanneling() || entityData.get(ATTACK) == SLAM; }
    /** Nothing but what it is doing moves it: a skill, any blow, or the moment before it leaps at whoever eats. */
    private boolean busy() { return isChanneling() || entityData.get(ATTACK) != 0 || snatchIn > 0; }
    /** The parts of its skills in which it does move, by itself. */
    private boolean rushing() { return cast() == CHARGE && phase() % 3 != 0 || cast() == DARK && phase() > 0; }
    public boolean isFiringLaser() { return cast() == LASER && castTicks >= LASER_START; }
    /** Skills are stronger inside the nightmare dimension. */
    public float power() { return level().dimension() == NightmareRealm.LEVEL ? skill("nightmare_multiplier") : 1; }
    static float skill(String name) { return Config.KAKAREKO.skill(name); }
    /** Whom its skills may touch. */
    boolean prey(LivingEntity victim) { return victim != this && !(victim instanceof KakarekoEntity) && victim.isAlive() && BossTargeting.validVictim(this, victim); }
    private boolean wound(LivingEntity victim, float damage) { return victim.hurt(damageSources().mobAttack(this), damage); }

    /** What a mind gone mad sees: a copy that is only on one client, does nothing and cannot be touched. */
    private boolean phantom;
    public void makePhantom(int id) { phantom = true; setId(id); entityData.set(CLONE, true); }
    public boolean isPhantom() { return phantom; }
    void makeClone(KakarekoEntity owner) {
        entityData.set(CLONE, true); cloneOwner = owner.getUUID(); cloneLife = CLONE_LIFETIME; xpReward = 0; globalCooldown = 0;
    }
    void makeDream(ServerPlayer player) {
        entityData.set(DREAM, true); dreamer = player.getUUID(); dreamTicks = DREAM_DURATION; dreamApproach = DREAM_APPROACH; xpReward = 0; setTarget(player);
    }

    /** Where the claws of its right hand close. */
    public Vec3 palm(float partial) { Vec3 at = modelPoint("palma", partial); return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z)); }
    /** World position of the red eye: where the animation has it, with the head turned to {@link #headAim aim} about its base. */
    public Vec3 eyeEmitter(float partial) {
        Vec3 neck = modelPoint("nuca", partial), eye = modelPoint("olho", partial).subtract(neck);
        float pitch = -Mth.clamp(Mth.lerp(partial, xRotO, getXRot()), -30, 30) * headAim(partial) * Mth.DEG_TO_RAD, sin = Mth.sin(pitch), cos = Mth.cos(pitch);
        Vec3 at = neck.add(eye.x, eye.y * cos + eye.z * sin, eye.z * cos - eye.y * sin);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    /** Near enough to start a blow, which will carry it the rest of the way. */
    private boolean opens(LivingEntity target) {
        return target.position().subtract(position()).horizontalDistance() <= (combo > 0 ? FOLLOWS : OPENS) + target.getBbWidth() / 2 && Math.abs(target.getY() - getY()) <= 3 && clearAttackPath(target);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !rooted() && super.isPushable(); }
    /** Starts a blow; it lands on the tick its animation gets there, on whoever is still within reach. */
    @Override public boolean doHurtTarget(Entity target) {
        if (dreamApproach > 0 || !isClone() && !striking() || rooted() || entityData.get(ATTACK) != 0 || isClone() && (tickCount < UNFOLD_TICKS || globalCooldown > 0)
                || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        // left claw, right claw, and then the jaws or the whole weight of it
        attack(switch (blows++ % 4) { case 0 -> CLAW; case 1 -> -CLAW; case 2 -> BITE; default -> SLAM; });
        return true;
    }
    /** Whether this is the time for blows. */
    private boolean striking() { int now = ORDER[wounded ? 1 : 0][step]; return now == BLOWS && combo < 4 || now == AMONG; }
    void attack(int blow) { attackTicks = 0; entityData.set(ATTACK, blow); }
    /** It walks into its blows, and turns after its prey less and less until, for the last moment, it does not any more. */
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int blow = Math.abs(entityData.get(ATTACK)), left = BLOW_HIT[blow] - attackTicks; boolean slams = blow == SLAM;
        Vec3 step = Vec3.ZERO;
        if (target != null && left > 0) {
            float turn = slams && attackTicks >= REARED ? 0 : Onslaught.turn(left, slams); if (turn > 0) turnTo(target, turn);
            if (!isNoAi() && (!slams || left > Onslaught.COMMITTED)) step = Onslaught.advance(this, target, ARMS_LENGTH + target.getBbWidth() / 2, snatching ? Onslaught.SNATCH : slams ? Onslaught.STRIDE / 2 : Onslaught.STRIDE);
        }
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        for (int i = attackSteps; i > 0 && entityData.get(ATTACK) != 0; i--) stepAttack(server, target, blow, ++attackTicks);
    }
    private void stepAttack(ServerLevel server, LivingEntity target, int blow, int t) {
        if (t == BLOW_HIT[blow] - 3) playSound(blow == BITE ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, blow == SLAM ? 0.4F : 0.6F);
        if (t == BLOW_HIT[blow]) {
            if (blow == SLAM) slam(server);
            else if (target != null && target.isAlive() && withinReach(target) && Onslaught.before(this, target, 3 + getBbWidth() / 2, LANE) && clearAttackPath(target) && BossTargeting.validVictim(this, target)) strike(target);
        }
        if (t < BLOW_TICKS[blow]) return;
        entityData.set(ATTACK, 0);
        if (isClone()) { globalCooldown = 8; return; }
        if (snatching) { snatching = false; globalCooldown = BREATH; return; }
        if (++combo >= 4) globalCooldown = BREATH;
        else if (target != null && !isNoAi() && target.isAlive() && opens(target)) doHurtTarget(target);   // the next one at once
    }
    /** Whoever eats or drinks in its face gets half a second of warning, and then its jaws, however far they thought they were. */
    private boolean punish(ServerLevel server, LivingEntity target) {
        if (snatchIn == 0) {
            if (snatchCooldown > 0 || isNoAi() || isClone() || isDream() || target == null || !Onslaught.feeds(this, target, skill("punish_range"))) return false;
            snatchIn = Onslaught.ALARM_TICKS; snatchCooldown = Onslaught.SNATCH_EVERY; getNavigation().stop(); Onslaught.alarm(server, this); playSound(SoundEvents.RAVAGER_ROAR, 2, 1.25F); return true;
        }
        if (target != null) turnTo(target, 20);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (--snatchIn == 0) { snatching = true; attack(BITE); }
        return true;
    }
    /** The claws hurt as much as its attribute says; the jaws and the slam, that much more than them. */
    private boolean strike(LivingEntity victim) {
        if (isClone()) return wound(victim, skill("clone_blow"));
        float claw = (float) getAttributeValue(Attributes.ATTACK_DAMAGE), base = (float) Config.KAKAREKO.damage();
        return wound(victim, switch (Math.abs(entityData.get(ATTACK))) { case BITE -> claw + skill("bite") - base; case SLAM -> claw + skill("slam") - base; default -> claw; });
    }
    /** It reared up and comes down on the ground ahead: everyone there is struck and thrown up. */
    private void slam(ServerLevel server) {
        Vec3 ground = position().add(BodyPart.offset(yBodyRot, 0, 0, 2.6));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(ground.add(0, 1.5, 0), 7, 4, 7), entity -> BossTargeting.validVictim(this, entity)))
            if (victim.distanceToSqr(ground) <= SLAM_RADIUS * SLAM_RADIUS + victim.getBbWidth() * victim.getBbWidth() && clearAttackPath(victim) && strike(victim)) { victim.push(0, 0.5, 0); victim.hurtMarked = true; }
        BlockState floor = server.getBlockState(BlockPos.containing(ground.x, getY() - 0.2, ground.z));
        if (!floor.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), ground.x, getY() + 0.1, ground.z, 90, 1.6, 0.1, 1.6, 0.25);
        server.sendParticles(RED_DUST, ground.x, getY() + 0.3, ground.z, 24, 1.8, 0.2, 1.8, 0);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) laughStarted = tickCount; else super.handleEntityEvent(event);
    }
    @Override public void playAmbientSound() { super.playAmbientSound(); if (getAmbientSound() != null) laugh(); }
    /** They come from every side: none of them stands inside another. */
    private void spread(ServerLevel server) {
        for (KakarekoEntity other : server.getEntitiesOfClass(KakarekoEntity.class, getBoundingBox().inflate(3), other -> other != this && other.isAlive())) {
            Vec3 away = position().subtract(other.position()).multiply(1, 0, 1); double apart = away.length();
            if (apart < 0.01) away = Vec3.directionFromRotation(0, getId() * 77);
            if (apart < 5) setDeltaMovement(getDeltaMovement().add(away.normalize().scale(0.09 * (1 - apart / 5))));
        }
    }
    private void laugh() { level().broadcastEntityEvent(this, (byte) 4); }

    @Override public void tick() {
        if (phantom) { super.tick(); updateMotion(); placeParts(); return; }
        if (busy()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            if (isChanneling() && !rushing()) setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        super.tick();
        updateMotion(); placeParts();
        if (level().isClientSide) return;
        if (!isAlive()) { pursuit.clear(); letGo(); return; }
        if (!held.isEmpty()) tickHeld();
        ServerLevel server = (ServerLevel) level();
        if (!portalBlocks.isEmpty()) restorePortals();
        if (isClone() && tickClone(server)) return;
        if (isDream() && tickDream(server)) return;
        if (nightmareTarget != null && tickNightmare(server)) return;
        if (!isClone()) { bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth() * (cast() == FEIGN ? Math.max(0, 1 - castTicks / 25F) : 1)); }
        if (tickCount % 20 == 0) { heal(Config.KAKAREKO.regeneration()); if (!isDream() && nightmareTarget == null) BossTargeting.acquire(this, server); }
        if (!isDream() && nightmareTarget == null) BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0 && cooldowns[i] != Integer.MAX_VALUE) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (snatchCooldown > 0) snatchCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target); lead.watch(target, tickCount);
        if (BossTargeting.afraid(this)) { entityData.set(ATTACK, 0); snatching = false; snatchIn = 0; endCast(); return; }
        if (dreamApproach > 0) { approachDreamer(target); return; }
        if (!rooted() && (isClone() || now() == AMONG)) spread(server);
        if (!isNoAi() && target != null && !isChanneling()) recoverObstacle(server, target);
        if (isChanneling()) {
            snatchIn = 0; int cast = cast(), phase = phase();
            for (int i = castSteps; i > 0 && cast() == cast && phase() == phase; i--) tickCast(server, target);
            return;
        }
        if (entityData.get(ATTACK) != 0) { tickAttack(server, target); return; }
        if (punish(server, target)) return;
        if (isNoAi() || isClone() || globalCooldown > 0 || target == null || !BossTargeting.validVictim(this, target)) return;
        fight(server, target);
    }

    // --- The order of the fight ---
    private int[] order() { return ORDER[wounded ? 1 : 0]; }
    void next() { step = (step + 1) % order().length; stepTicks = 0; combo = 0; }
    /** What this step of the order is. */
    int now() { return order()[step]; }
    /** Goes straight to that step of the present order. */
    void goTo(int what) { for (int i = 0; i < order().length && now() != what; i++) next(); }
    boolean wounded() { return wounded; }
    int nightmares() { return nightmares; }
    private boolean inNightmare() { return level().dimension() == NightmareRealm.LEVEL; }
    private boolean nightmareDue(LivingEntity target) {   // only players are dragged into the nightmare
        return nightmares < NIGHTMARE_AT.length && getHealth() <= getMaxHealth() * NIGHTMARE_AT[nightmares] && target instanceof Player && !isDream() && !inNightmare() && distanceTo(target) <= 32;
    }
    private void fight(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        hiddenTicks = super.hasLineOfSight(target) ? 0 : hiddenTicks + 1; stepTicks++;
        if (!wounded && !isDream() && getHealth() <= getMaxHealth() * NIGHTMARE_AT[0]) { wounded = true; step = 0; stepTicks = 0; combo = 0; }
        if (nightmareDue(target)) { begin(NIGHTMARE); return; }
        if (!feigned && !isDream() && getHealth() <= getMaxHealth() * FEIGN_AT) { feigned = true; begin(FEIGN); return; }
        if (cooldowns[STEP] == 0 && (distance > 20 || hiddenTicks > 60)) { begin(STEP); return; }
        int now = order()[step];
        switch (now) {
            case BLOWS -> { if (combo >= 4 || stepTicks > STEP_LIMIT) next(); }
            case AMONG -> { if (clones(server).isEmpty()) next(); }
            case REST -> begin(REST);
            default -> { if (hiddenTicks == 0 && distance <= switch (now) { case LASER -> LASER_RANGE; case DAGGER -> CurvedDaggerEntity.REACH; default -> 24; }) begin(now); else if (stepTicks > STEP_LIMIT) next(); }
        }
    }
    void begin(int ability) {
        entityData.set(ATTACK, 0); entityData.set(PHASE, 0); entityData.set(CAST, ability); castTicks = 0; phaseTicks = 0; beam = null; turns = 0; struck.clear(); snatching = false;
        castClock.start(); phaseClock.start();
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case STEP -> cooldowns[STEP] = 160;
            case REST -> playSound(SoundEvents.RAVAGER_AMBIENT, 1.8F, 0.55F);
            case BROKEN -> { playSound(UCDM.KAKAREKO_HURT.get(), 3, 0.85F); playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F); }
            case DIZZY -> { playSound(SoundEvents.RAVAGER_STUNNED, 2.5F, 0.7F); playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.6F); }
            case FEIGN -> playSound(getDeathSound(), 3, 1);
            case HYPNOSIS -> playSound(SoundEvents.PORTAL_TRIGGER, 1.4F, 0.5F);
            case FALL -> playSound(SoundEvents.PORTAL_TRIGGER, 1.6F, 0.7F);
            case EYES -> playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2.5F, 0.5F);
            case TAR -> playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.5F);
            default -> { }
        }
    }
    private void phase(int phase) { entityData.set(PHASE, phase); phaseTicks = 0; castClock.settle(); phaseClock.start(); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++; phaseTicks++;
        int ability = cast();
        if (ability == REST || ability == BROKEN || ability == DIZZY) { recover(server, ability); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (ability != LASER && ability != CHARGE && ability != DARK && ability != FEIGN && ability != DAGGER && ability != AMBUSH) faceTarget(target);
        if (castTicks % 4 == 0 && ability != LASER && ability != FEIGN && ability != DARK) server.sendParticles(RED_MOTE, getX(), getY() + getBbHeight() * 0.6, getZ(), 5, 1.1, 1, 1.1, 0);
        switch (ability) {
            case LASER -> tickLaser(server, target);
            case TORNADO -> {
                // each claw drags its tornado out of the ground, right and then left, before throwing it
                if (castTicks > 6 && castTicks < 40 && castTicks % 20 > 6) {
                    Vec3 claw = position().add(BodyPart.offset(yBodyRot, castTicks < 20 ? 1.6 : -1.6, 0.2, 1.4));
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, claw.x, claw.y, claw.z, 3, 0.3, 0.1, 0.3, 0.04); server.sendParticles(ParticleTypes.SQUID_INK, claw.x, claw.y, claw.z, 2, 0.3, 0.3, 0.3, 0.03);
                }
                if (castTicks == TORNADOES[0] || castTicks == TORNADOES[1]) terrorStorm(server, target);
                if (castTicks >= 55) endCast();
            }
            case CLONING -> {
                if (castTicks == SPLIT) clone(server);
                if (castTicks >= CLONING_TICKS) endCast();
            }
            case STEP -> {
                if (castTicks == 1) playSound(SoundEvents.ENDERMAN_STARE, 1.2F, 1.4F);
                if (castTicks < STEP_GO) closeIn(server, castTicks / (double) STEP_GO);
                if (castTicks == STEP_GO && !step(server, target)) { endCast(); return; }
                if (castTicks == STEP_BACK) { setInvisible(false); blink(server, position()); }
                if (castTicks == STEP_BACK + 7) playSound(UCDM.KAKAREKO_HURT.get(), 3, 0.7F);   // the scream in its prey's ear
                if (castTicks >= STEP_END) endCast();
            }
            case NIGHTMARE -> {
                if (castTicks % 2 == 0) server.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY() + 1, target.getZ(), 8, 0.6, 1, 0.6, 0.02);
                if (castTicks % 10 == 1) playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.6F + castTicks * 0.01F);
                if (castTicks == NIGHTMARE_GO) { nightmares++; endCast(); if (target instanceof Player) startNightmare(server, target); }
            }
            case CHARGE -> tickCharge(server, target);
            case HYPNOSIS -> {
                if (castTicks == 4 || castTicks == 12 || castTicks == 18 || castTicks == 23 || castTicks == 27) playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.8F + castTicks * 0.02F);
                if (castTicks == HYPNOSIS_HIT) hypnotise(server);
                if (castTicks >= HYPNOSIS_END) endCast();
            }
            case FALL -> {
                if (castTicks == 1) spell(server, UCDM.NIGHTMARE_HOLE.get(), ground(server, target), NightmareHoleEntity.WARNING + NightmareHoleEntity.OPEN + 60);
                if (castTicks >= FALL_END) endCast();
            }
            case TAR -> {
                if (castTicks == TAR_SLAM) {
                    spell(server, UCDM.TAR_POOL.get(), ground(server, target), Math.round(skill("tar_seconds") * 20) + TarPoolEntity.SINK);
                    playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.6F); playSound(SoundEvents.MUD_BREAK, 3, 0.5F);
                    Vec3 claws = position().add(BodyPart.offset(yBodyRot, 0, 0.1, 2.6)); server.sendParticles(ParticleTypes.SQUID_INK, claws.x, claws.y, claws.z, 24, 0.9, 0.05, 0.6, 0.08);
                }
                if (castTicks >= TAR_END) endCast();
            }
            case EYES -> {
                if (castTicks == EYES_OPEN) NightmareEyeEntity.open(this, server, target);
                if (castTicks > EYES_OPEN + 5 && server.getEntitiesOfClass(NightmareEyeEntity.class, getBoundingBox().inflate(48), eye -> eye.caster == this).isEmpty() || castTicks >= EYES_END) endCast();
            }
            case DAGGER -> tickDagger(server, target);
            case DARK -> tickDark(server, target);
            case FEIGN -> {
                if (castTicks < 60 && castTicks % 3 == 0) server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1.5, getZ(), 4, 1, 1, 1, 0.03);
                if (castTicks == 32) playSound(SoundEvents.HORSE_LAND, 2, 0.5F);
                if (castTicks == 45) playSound(SoundEvents.HORSE_LAND, 2, 0.4F);
                if (castTicks >= FEIGN_TICKS) { if (step(server, target)) { setInvisible(false); blink(server, position()); begin(AMBUSH); } else endCast(); }
            }
            case AMBUSH -> {
                if (castTicks < AMBUSH_HIT - 4) turnTo(target, 20);
                if (castTicks == 2) { playSound(UCDM.KAKAREKO_LAUGH.get(), 3, 1.15F); }
                if (castTicks == AMBUSH_HIT - 3) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
                if (castTicks == AMBUSH_HIT) {
                    Vec3 ahead = position().add(BodyPart.offset(yBodyRot, 0, 1.5, 3));
                    for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(ahead, 6, 5, 6), this::prey)) if (clearAttackPath(victim)) wound(victim, skill("ambush") * power());
                    playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.6F);
                }
                if (castTicks >= AMBUSH_END) endCast();
            }
            default -> endCast();
        }
    }
    /** Spent, broken or dizzy: it only pants, and nothing it had planned happens. */
    private void recover(ServerLevel server, int ability) {
        Vec3 snout = position().add(BodyPart.offset(yBodyRot, 0, ability == REST ? 3.8 : 4.8, 3));
        if (ability == REST && castTicks % 15 == 5) { server.sendParticles(ParticleTypes.WHITE_SMOKE, snout.x, snout.y, snout.z, 4, 0.15, 0.1, 0.15, 0.02); playSound(SoundEvents.HORSE_BREATHE, 1.6F, 0.5F); }
        if (ability == DIZZY && castTicks % 3 == 0) {
            double a = castTicks * 0.45; Vec3 head = eyeEmitter(1);
            for (int i = 0; i < 3; i++) server.sendParticles(ParticleTypes.CRIT, head.x + Math.cos(a + i * 2.1) * 1.3, head.y + 0.9, head.z + Math.sin(a + i * 2.1) * 1.3, 1, 0.02, 0.02, 0.02, 0);
        }
        if (ability == BROKEN && castTicks < 20) server.sendParticles(ParticleTypes.SQUID_INK, snout.x, snout.y, snout.z, 3, 0.4, 0.4, 0.4, 0.05);
        if (castTicks >= switch (ability) { case REST -> Onslaught.rest(skill("rest_seconds"), Onslaught.pressed(this)); case BROKEN -> BROKEN_TICKS; default -> DIZZY_TICKS; }) endCast();
    }
    /** The dark closes in on it, more the nearer to 1. */
    private void closeIn(ServerLevel server, double k) {
        double r = 2.4 * (1 - k) + 0.6;
        for (int i = 0; i < 6; i++) {
            double a = castTicks * 0.7 + i * Math.PI / 3;
            server.sendParticles(i % 2 == 0 ? ParticleTypes.PORTAL : ParticleTypes.SQUID_INK, getX() + Math.cos(a) * r, getY() + 0.8 + i * 0.8, getZ() + Math.sin(a) * r, 2, 0.1, 0.2, 0.1, 0.02);
        }
    }
    private <T extends KakarekoSpellEntity> T spell(ServerLevel server, EntityType<T> type, Vec3 at, int life) {
        T spell = KakarekoSpellEntity.cast(type, this, at, 0, life); if (spell != null) server.addFreshEntity(spell); return spell;
    }
    /** The ground under its prey. */
    private static Vec3 ground(ServerLevel server, LivingEntity target) {
        Vec3 from = target.position().add(0, 0.5, 0);
        return server.clip(new ClipContext(from, from.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getLocation();
    }

    // --- Charge: it scrapes the ground, and gallops straight through where its prey is heading ---
    private void tickCharge(ServerLevel server, LivingEntity target) {
        Vec3 hoof = position().add(BodyPart.offset(yBodyRot, 0.6, 0.1, 0.6));
        switch (phase() % 3) {
            case 0 -> {
                if (phaseTicks < SCRAPE - 5) turnTo(lead.in(target, (SCRAPE - phaseTicks) / Onslaught.QUICK + distanceTo(target) / CHARGE_SPEED), 14);
                if (phaseTicks == 5 || phaseTicks == 12) { dust(server, hoof, 14, 0.12); playSound(SoundEvents.HORSE_ANGRY, 1.4F, 0.45F); playSound(SoundEvents.GRAVEL_BREAK, 1.6F, 0.6F); }
                if (phaseTicks < SCRAPE) return;
                way = Vec3.directionFromRotation(0, yBodyRot); struck.clear();
                runTicks = Mth.ceil(Math.min(26, target.position().subtract(position()).horizontalDistance() + 6) / CHARGE_SPEED);
                rush(CHARGE_SPEED); phase(phase() + 1); playSound(SoundEvents.RAVAGER_ROAR, 1.8F, 0.75F);
            }
            case 1 -> {
                for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35).expandTowards(way.scale(1.2)), this::prey)) {
                    if (!struck.add(victim) || !wound(victim, skill("charge") * power())) continue;
                    Vec3 side = new Vec3(-way.z, 0, way.x); if (victim.position().subtract(position()).dot(side) < 0) side = side.scale(-1);   // thrown aside, not carried along
                    victim.push(side.x * 0.9 + way.x * 0.3, 0.45, side.z * 0.9 + way.z * 0.3); victim.hurtMarked = true;
                }
                if (phaseTicks % 2 == 0) dust(server, position().subtract(way.scale(1.5)), 5, 0.06);
                if (phaseTicks > 2 && position().subtract(xo, yo, zo).horizontalDistance() < CHARGE_SPEED * 0.4) {   // into a wall, horns first
                    Vec3 wall = position().add(way.scale(2)).add(0, 2.5, 0); BlockState stone = server.getBlockState(BlockPos.containing(wall));
                    if (!stone.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, stone), wall.x, wall.y, wall.z, 60, 0.6, 1, 0.6, 0.2);
                    if (order()[step] == CHARGE) next();
                    begin(DIZZY); return;
                }
                if (phaseTicks >= runTicks) { phase(phase() + 1); playSound(SoundEvents.GRAVEL_BREAK, 2, 0.5F); }
                rush(CHARGE_SPEED);
            }
            default -> {
                double left = Math.max(0, 1 - phaseTicks / (BRAKE - 2.0)); rush(CHARGE_SPEED * left * left);
                if (left > 0) dust(server, hoof, 6, 0.08);
                if (phaseTicks < BRAKE) return;
                if (++turns < CHARGES) phase(phase() + 1); else endCast();
            }
        }
    }
    /** Running blindly ahead, in the middle of a charge. */
    boolean galloping() { return cast() == CHARGE && phase() % 3 == 1; }
    private void rush(double speed) { setDeltaMovement(way.x * speed, getDeltaMovement().y, way.z * speed); }
    private void dust(ServerLevel server, Vec3 at, int count, double speed) {
        BlockState floor = server.getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z));
        if (!floor.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, getY() + 0.1, at.z, count, 0.3, 0.05, 0.3, speed);
    }

    // --- Hypnotic Gaze: whoever is looking at the eye when it blinks falls into sleep paralysis ---
    private static final ResourceLocation HELD = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sleep_paralysis");
    boolean looksAtTheEye(LivingEntity victim) {
        Vec3 eye = eyeEmitter(1), from = victim.getEyePosition(), to = eye.subtract(from);
        return victim.getViewVector(1).dot(to.normalize()) >= Math.cos(Math.toRadians(HYPNOSIS_CONE))
                && level().clip(new ClipContext(from, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, victim)).getType() == HitResult.Type.MISS;
    }
    private void hypnotise(ServerLevel server) {
        playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.2F, 0.6F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32), this::prey)) {
            if (!looksAtTheEye(victim) || !wound(victim, skill("hypnosis") * power())) continue;
            victim.stopRiding(); held.put(victim, Math.round(skill("hypnosis_hold") * 20));
            for (var attribute : legs(victim)) if (attribute != null) attribute.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(HELD, -1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0); victim.hurtMarked = true;
            server.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY() + 1, victim.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
        }
    }
    private static net.minecraft.world.entity.ai.attributes.AttributeInstance[] legs(LivingEntity victim) {
        return new net.minecraft.world.entity.ai.attributes.AttributeInstance[]{victim.getAttribute(Attributes.MOVEMENT_SPEED), victim.getAttribute(Attributes.JUMP_STRENGTH), victim.getAttribute(Attributes.FLYING_SPEED)};
    }
    private static void release(LivingEntity victim) { for (var attribute : legs(victim)) if (attribute != null) attribute.removeModifier(HELD); }
    /** Whether they lie in sleep paralysis: they neither walk, jump nor strike (known on their client too). */
    public static boolean holds(LivingEntity victim) { var speed = victim.getAttribute(Attributes.MOVEMENT_SPEED); return speed != null && speed.hasModifier(HELD); }
    private void tickHeld() { held.entrySet().removeIf(entry -> { entry.setValue(entry.getValue() - 1); if (entry.getValue() > 0 && entry.getKey().isAlive() && entry.getKey().level() == level()) return false; release(entry.getKey()); return true; }); }
    private void letGo() { held.keySet().forEach(KakarekoEntity::release); held.clear(); }
    public static void strikeInParalysis(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) { if (holds(event.getEntity())) event.setCanceled(true); }

    // --- Curved Dagger: torn from between its ribs, thrown, and caught again ---
    private void tickDagger(ServerLevel server, LivingEntity target) {
        if (phase() == 0) {
            if (castTicks < DAGGER_THROW - 3) turnTo(target, 14);
            if (castTicks == 4) { dagger = spell(server, UCDM.CURVED_DAGGER.get(), palm(1), 200); playSound(SoundEvents.TRIDENT_RETURN, 2, 0.5F); }
            if (castTicks == DAGGER_THROW - 3) {   // where they are heading now is where it will go: it slows down in the air, so how long it takes depends on where that is
                Vec3 there = target.position(), hand = palm(1); for (int i = 0; i < 3; i++) there = lead.in(target, 3 + CurvedDaggerEntity.flight(there.subtract(hand).horizontalDistance()));
                way = there.add(0, target.getBbHeight() / 2, 0);
            }
            if (castTicks == DAGGER_THROW && dagger != null) { dagger.fly(way); playSound(SoundEvents.TRIDENT_THROW.value(), 2.5F, 0.6F); }
            if (castTicks > DAGGER_THROW && (dagger == null || !dagger.isAlive() || dagger.back())) { dagger = null; phase(1); playSound(SoundEvents.TRIDENT_HIT, 1.6F, 0.7F); }
        } else if (phaseTicks >= DAGGER_CATCH) endCast();
    }

    // --- Lights Out: nothing to be seen but its eye, before each of three lunges ---
    private void tickDark(ServerLevel server, LivingEntity target) {
        if (phase() == 0) {
            if (castTicks == 1) { playSound(SoundEvents.CONDUIT_DEACTIVATE, 4, 0.5F); playSound(SoundEvents.CANDLE_EXTINGUISH, 4, 0.5F); }
            if (castTicks < 10) closeIn(server, castTicks / 10.0);
            if (castTicks == 11) setInvisible(true);
            if (castTicks >= DARK_FADE) lurk(server, target, 1);
            return;
        }
        if (phaseTicks < LUNGE_GO - 3) turnTo(lead.in(target, (LUNGE_GO - phaseTicks) / Onslaught.QUICK + (LUNGE_LAND - LUNGE_GO) * 0.7), 20);
        if (phaseTicks == LUNGE_GO - 1) {
            way = Vec3.directionFromRotation(0, yBodyRot); struck.clear();
            lunge = Math.min(1.6, (target.position().subtract(position()).horizontalDistance() + 2) / (LUNGE_LAND - LUNGE_GO)); playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 2, 0.6F);
        }
        if (phaseTicks >= LUNGE_GO - 1 && phaseTicks < LUNGE_LAND) {
            if (phaseTicks == LUNGE_GO - 1 && onGround()) setDeltaMovement(0, 0.28, 0);
            rush(lunge);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4), this::prey)) if (struck.add(victim)) wound(victim, skill("lights_out") * power());
        } else setDeltaMovement(0, getDeltaMovement().y, 0);
        if (phaseTicks < LUNGE) return;
        if (phase() < LUNGES) lurk(server, target, phase() + 1); else endCast();
    }
    /** Without a sound but its laugh, it is somewhere else in the dark: to one side of its prey or behind them. */
    private void lurk(ServerLevel server, LivingEntity target, int phase) {
        float side = (random.nextBoolean() ? 1 : -1) * (50 + random.nextInt(110)); Vec3 there = null;
        for (int i = 0; i < 6 && there == null; i++) {
            Vec3 at = target.position().add(Vec3.directionFromRotation(0, target.getYRot() + side + i * 60).scale(9)), found = BossMovement.nearbyLanding(server, this, at);
            if (found != null && server.clip(new ClipContext(found.add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) there = found;
        }
        if (there != null) teleportTo(there.x, there.y, there.z);
        setDeltaMovement(Vec3.ZERO); setInvisible(false); turnTo(target, 180); setXRot(0); phase(phase);
        playSound(UCDM.KAKAREKO_LAUGH.get(), 2.5F, 1 + phase * 0.12F);
    }

    private void endCast() {
        int ended = cast();
        if (ended == LASER && castTicks >= LASER_START && castTicks < LASER_END) EnergyBeams.stopSound(this);
        if (ended == STEP || ended == DARK) setInvisible(false);
        if (ended == DAGGER && dagger != null) { dagger.discard(); dagger = null; }
        if (rushing()) setDeltaMovement(0, getDeltaMovement().y, 0);
        entityData.set(CAST, 0); entityData.set(PHASE, 0); globalCooldown = BREATH; beam = null; setXRot(0);
        if (ended == STEP) hiddenTicks = 0;
        if (ended != 0 && ended == order()[step]) next();
    }
    private void turnTo(LivingEntity target, float most) { turnTo(target.position(), most); }
    private void turnTo(Vec3 at, float most) {
        float yaw = Mth.approachDegrees(yBodyRot, (float) Math.toDegrees(Math.atan2(at.z - getZ(), at.x - getX())) - 90, most);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.getEyePosition().subtract(eyeEmitter(1));
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(Mth.clamp(pitch, -30, 30));
    }

    // --- Eye laser ---
    private void tickLaser(ServerLevel server, LivingEntity target) {
        if (castTicks == 1) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.7F);
        if (castTicks < LASER_START - 5) faceTarget(target);
        if (castTicks < LASER_START) { Vec3 eye = eyeEmitter(1); server.sendParticles(RED_MOTE, eye.x, eye.y, eye.z, 2, 0.35, 0.35, 0.35, 0); return; }   // it gathers in the eye
        if (castTicks == LASER_START) EnergyBeams.startSound(this, 0.6F);
        if (castTicks <= LASER_END) { int since = castTicks - LASER_START; beam(server, target, since % LASER_PULSE == 0 && since / LASER_PULSE < LASER_PULSES); }
        if (castTicks >= LASER_END + 10) endCast();
    }
    void eyeLaser(ServerLevel server, LivingEntity target) { beam(server, target, true); }
    /** The beam is always there, stopped by any wall, and turns after its prey more slowly than they run; it only hurts at each pulse. */
    private void beam(ServerLevel server, LivingEntity target, boolean pulse) {
        Vec3 origin = eyeEmitter(1), to = target.getBoundingBox().getCenter().subtract(origin), aim = to.normalize();
        if (beam == null) beam = aim;
        else {
            double apart = Math.acos(Mth.clamp(beam.dot(aim), -1, 1)), most = LASER_SWEEP / Math.max(2, to.length());
            beam = apart <= most ? aim : beam.scale(Math.sin(apart - most)).add(aim.scale(Math.sin(most))).normalize();
        }
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(beam.z, beam.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(Mth.clamp((float) -Math.toDegrees(Math.atan2(beam.y, beam.horizontalDistance())), -30, 30));
        Vec3 end = server.clip(new ClipContext(origin, origin.add(beam.scale(LASER_RANGE + 8)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new NightmareBeamPayload(getId(), -1, origin, end));
        if (!pulse) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1), entity -> prey(entity) || entity instanceof MonochromaticEntity)) {
            var body = victim.getBoundingBox().inflate(0.25);
            if (!body.contains(origin) && body.clip(origin, end).isEmpty()) continue;
            Vec3 motion = victim.getDeltaMovement(); boolean marked = victim.hurtMarked;
            EnergyBeams.hit(this, victim, origin, skill("eye_laser") * power(), 0);
            victim.setDeltaMovement(motion); victim.hurtMarked = marked;   // it burns, but it does not shove: whoever runs keeps running
        }
    }

    // --- Terror Storm ---
    void terrorStorm(ServerLevel server, LivingEntity target) {
        var tornado = UCDM.TERROR_TORNADO.get().create(server); if (tornado == null) return;
        Vec3 aim = target.position().subtract(position()).multiply(1, 0, 1);
        if (aim.lengthSqr() < 0.01) aim = getLookAngle().multiply(1, 0, 1);
        // Deliberately imprecise: each tornado veers up to ±18 degrees from the target.
        double spread = Math.toRadians((random.nextDouble() * 2 - 1) * 18), cos = Math.cos(spread), sin = Math.sin(spread);
        aim = aim.normalize(); Vec3 heading = new Vec3(aim.x * cos - aim.z * sin, 0, aim.x * sin + aim.z * cos);
        tornado.setup(this, heading, skill("terror_storm") * power());
        tornado.setPos(position().add(heading.scale(getBbWidth() / 2 + 3)));
        server.addFreshEntity(tornado);
        playSound(SoundEvents.ELYTRA_FLYING, 2.5F, 0.5F);
    }

    // --- Evil Cloning ---
    void clone(ServerLevel server) {
        int count = CLONES;
        List<Vec3> slots = new ArrayList<>();
        double phase = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i <= count; i++) {
            double angle = phase + i * Math.PI * 2 / (count + 1);
            Vec3 slot = BossMovement.nearbyLanding(server, this, position().add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6));
            if (slot != null) slots.add(slot);
        }
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        LivingEntity target = getTarget();
        for (int i = 0; i < slots.size(); i++) {
            Vec3 slot = slots.get(i);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, slot.x, slot.y + 2, slot.z, 30, 1, 1.5, 1, 0.02);
            server.sendParticles(ParticleTypes.SQUID_INK, slot.x, slot.y + 2, slot.z, 20, 1, 1.5, 1, 0.05);
            // One slot is kept for the original, so it hides among its copies.
            if (i == 0) { teleportTo(slot.x, slot.y, slot.z); continue; }
            var copy = UCDM.KAKAREKO.get().create(server); if (copy == null) continue;
            copy.makeClone(this); copy.moveTo(slot.x, slot.y, slot.z, getYRot(), 0); copy.setYHeadRot(getYRot()); copy.setYBodyRot(getYRot());
            copy.setHealth(getHealth()); if (target != null) copy.setTarget(target);
            server.addFreshEntity(copy);
        }
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.5F);
    }
    /** The copies it has out there. */
    private List<KakarekoEntity> clones(ServerLevel server) {
        return server.getEntitiesOfClass(KakarekoEntity.class, getBoundingBox().inflate(96), copy -> copy.isClone() && copy.isAlive() && getUUID().equals(copy.cloneOwner));
    }
    private boolean tickClone(ServerLevel server) {
        if (--cloneLife <= 0) { vanish(server); return true; }
        if (tickCount % 20 == 0) {
            Entity owner = cloneOwner == null ? null : server.getEntity(cloneOwner);
            if (!(owner instanceof KakarekoEntity boss) || !boss.isAlive()) { vanish(server); return true; }
            if (getTarget() == null && boss.getTarget() != null) setTarget(boss.getTarget());
        }
        return false;
    }
    private void vanish(ServerLevel server) {
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 40, 1, getBbHeight() / 3, 1, 0.03);
        server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 25, 1, getBbHeight() / 3, 1, 0.05);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.5F, 0.7F);
        endCast(); discard();
    }

    // --- Nightmare Step: gone in a blink and there beside its prey, as an Enderman would ---
    /** The vanishing: on this very tick it is somewhere else. False when there is nowhere near the target to stand. */
    boolean step(ServerLevel server, LivingEntity target) {
        Vec3 look = target.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 0.01 ? target.position().subtract(position()).multiply(1, 0, 1) : look;
        look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        // behind its back if there is room, or else at one of its sides, or in its face
        Vec3 side = new Vec3(-look.z, 0, look.x).scale(random.nextBoolean() ? 1 : -1), there = null;
        for (Vec3 way : new Vec3[]{look.scale(-1), side, side.scale(-1), look})
            if ((there = BossMovement.nearbyLanding(server, this, target.position().add(way.scale(STEP_BESIDE + target.getBbWidth() / 2)))) != null) break;
        if (there == null) return false;
        Vec3 from = position();
        blink(server, from); setInvisible(true);
        teleportTo(there.x, there.y, there.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; faceTarget(target);
        // the trail it leaves through the air, from where it was to where it is
        for (int i = 0; i < 96; i++) {
            Vec3 at = from.lerp(there, random.nextDouble()).add((random.nextDouble() - 0.5) * getBbWidth(), random.nextDouble() * getBbHeight(), (random.nextDouble() - 0.5) * getBbWidth());
            server.sendParticles(i % 4 == 0 ? RED_MOTE : ParticleTypes.PORTAL, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.4);
        }
        return true;
    }
    /** A blink is a blink on the client too: it is not drawn sliding from one place to the other. */
    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (distanceToSqr(x, y, z) > 16) { moveTo(x, y, z, yRot, xRot); setYBodyRot(yRot); yBodyRotO = yRot; setYHeadRot(yRot); yHeadRotO = yRot; }
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }
    private void blink(ServerLevel server, Vec3 feet) {
        double middle = feet.y + getBbHeight() / 2;
        server.sendParticles(ParticleTypes.PORTAL, feet.x, middle, feet.z, 120, 1.1, getBbHeight() / 3, 1.1, 0.9);
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, middle, feet.z, 40, 0.9, getBbHeight() / 3, 0.9, 0.12);
        server.sendParticles(ParticleTypes.SQUID_INK, feet.x, middle, feet.z, 24, 0.9, getBbHeight() / 3, 0.9, 0.04);
        server.sendParticles(RED_DUST, feet.x, middle, feet.z, 20, 1, getBbHeight() / 3, 1, 0);
        server.playSound(null, feet.x, middle, feet.z, SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 2.5F, 0.6F);
    }
    /** Coal and redstone that the portals of the old False Wall (before 0.61.0) had left in a saved world: what was there comes back. */
    private void restorePortals() {
        if (portalBlocks.isEmpty() || !(level() instanceof ServerLevel server)) return;
        portalBlocks.forEach((pos, original) -> {
            if (!server.hasChunkAt(pos)) return;
            BlockState current = server.getBlockState(pos);
            if (current.is(Blocks.COAL_BLOCK) || current.is(Blocks.REDSTONE_BLOCK)) server.setBlock(pos, original, 3);
        });
        portalBlocks.clear();
    }

    // --- Enigmatic Nightmare ---
    void startNightmare(ServerLevel server, LivingEntity target) {
        if (!(target instanceof Player)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL); if (nightmare == null) return;
        BlockPos center = NightmareRealm.buildArena(nightmare, getUUID());
        NightmareRealm.rememberReturn(target, getUUID());
        Entity moved = NightmareRealm.send(target, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, -9)), 0);
        if (moved == null) return;
        nightmareTarget = moved.getUUID(); nightmareTicks = NIGHTMARE_DURATION;
        returnLevel = server.dimension(); returnPos = position();
        playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.8F); fragments = 0;
        if (NightmareRealm.send(this, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, 9)), 180) instanceof KakarekoEntity there) DreamFragmentEntity.scatter(there, nightmare, center, moved.getUUID());
    }
    /** Its prey found one of the three lights of the nightmare; with the last of them, they wake up. */
    void fragmentFound(ServerPlayer player) {
        fragments++;
        player.displayClientMessage(Component.translatable("message.ucdm.kakareko.fragment", fragments, DreamFragmentEntity.COUNT).withStyle(net.minecraft.ChatFormatting.WHITE), true);
        if (fragments >= DreamFragmentEntity.COUNT) nightmareTicks = 0;
    }
    int fragments() { return fragments; }
    void nightmareOf(LivingEntity prey) { nightmareTarget = prey.getUUID(); nightmareTicks = NIGHTMARE_DURATION; }
    /** @return true when this tick was consumed by the session ending. */
    private boolean tickNightmare(ServerLevel server) {
        if (server.dimension() != NightmareRealm.LEVEL) { releaseNightmareTarget(); return false; }   // never made it in
        Entity target = server.getEntity(nightmareTarget);
        if (target instanceof LivingEntity living && living.isAlive()) setTarget(living);
        if (--nightmareTicks > 0 && target != null && target.isAlive()) return false;
        // Time is up, or the target died or left: both go back, or Kakareko returns alone and early.
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        endCast(); nightmareTarget = null;
        ServerLevel home = returnLevel == null ? null : server.getServer().getLevel(returnLevel);
        if (home == null) home = server.getServer().overworld();
        Vec3 back = returnPos == null ? Vec3.atBottomCenterOf(home.getSharedSpawnPos()) : returnPos;
        returnLevel = null; returnPos = null;
        NightmareRealm.send(this, home, back, getYRot());
        return true;
    }
    private void releaseNightmareTarget() {
        if (nightmareTarget == null || !(level() instanceof ServerLevel server)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL);
        Entity target = nightmare == null ? null : nightmare.getEntity(nightmareTarget);
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        nightmareTarget = null;
    }

    // --- Dream (first nightmare) ---
    private boolean tickDream(ServerLevel server) {
        Entity player = dreamer == null ? null : server.getEntity(dreamer);
        if (!(player instanceof ServerPlayer dreaming) || !dreaming.isAlive()) { discard(); return true; }
        if (--dreamTicks <= 0) {
            NightmareRealm.returnFromNightmare(dreaming);
            dreaming.displayClientMessage(Component.translatable("message.ucdm.kakareko.woke_up"), true);
            discard(); return true;
        }
        setTarget(dreaming);
        if (dreamApproach > 0 && --dreamApproach == 0) { playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.9F); laugh(); }
        return false;
    }
    /** Slow, silent advance during the opening seconds of the first nightmare, giving time to use the catcher. */
    private void approachDreamer(LivingEntity target) {
        if (target == null) return;
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % 10 == 0 && distanceTo(target) > 5) getNavigation().moveTo(target, 0.35);
        else if (distanceTo(target) <= 5) getNavigation().stop();
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!isDream() || !stack.is(UCDM.NIGHTMARE_CATCHER.get()) || !player.getUUID().equals(dreamer)) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer dreaming && level() instanceof ServerLevel) {
            stack.consume(1, player);
            NightmareRealm.bringIntoReality(dreaming, this);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // --- Obstacles: break blocks to reach the target ---
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (obstacleCheck == server.getGameTime()) return;
        obstacleCheck = server.getGameTime();
        if (withinReach(target) && clearAttackPath(target)) { blockedTicks = 0; return; }
        double distance = distanceTo(target); if (Double.isNaN(progress) || distance <= progress - 1) { progress = distance; blockedTicks = 0; }
        Vec3 direction = target.position().subtract(position()).normalize(); var box = getBoundingBox().expandTowards(direction.scale(0.6));
        if (server.noCollision(this, box.deflate(0.00001)) && !(withinReach(target) && !clearAttackPath(target))) return;
        if (++blockedTicks < 60 || server.getGameTime() < nextBreak) return; nextBreak = server.getGameTime() + 10;
        box = getBoundingBox().expandTowards(direction.scale(1.25)); int broken = 0;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 8) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && server.getBlockEntity(pos) == null
                    && !state.getCollisionShape(server, pos).isEmpty() && server.destroyBlock(pos, false, this)) broken++;
        }
    }

    // --- Damage, death and passives ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (Config.KAKAREKO.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof KakarekoEntity || source.getDirectEntity() instanceof TerrorTornadoEntity)) return false;
        if (isClone() && !level().isClientSide && !isInvulnerableTo(source) && !source.is(DamageTypes.GENERIC_KILL)) {
            vanish((ServerLevel) level()); return true;   // clones break at the first hit
        }
        boolean down = cast() == FEIGN && castTicks > 10;   // caught playing dead
        boolean hit = super.hurt(source, down ? damage * 2 : damage); if (!hit) return false;
        BossTargeting.revealAggressor(this, source);
        if (!(level() instanceof ServerLevel server) || !isAlive() || !(source.getEntity() instanceof LivingEntity)) return true;
        if (cast() == NIGHTMARE) { nightmares++; server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 4, getZ(), 60, 0.8, 0.8, 0.8, 0.2); begin(BROKEN); }
        else if (order()[step] == AMONG && cast() != REST && !clones(server).isEmpty()) {   // found among its clones
            clones(server).forEach(copy -> copy.vanish(server)); next(); begin(REST);
        }
        return true;
    }
    /** Nightmare Fuel: the death of a player restores 8% of the maximum health; kills by clones feed the original. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel server) || !(event.getSource().getEntity() instanceof KakarekoEntity killer)) return;
        if (!Config.KAKAREKO.passive("nightmare_fuel") || !(event.getEntity() instanceof Player)) return;
        KakarekoEntity fed = killer;
        if (killer.isClone() && killer.cloneOwner != null && server.getEntity(killer.cloneOwner) instanceof KakarekoEntity owner) fed = owner;
        if (!fed.isAlive() || fed.isClone()) return;
        fed.heal(fed.getMaxHealth() * 0.08F);
        server.sendParticles(RED_DUST, fed.getX(), fed.getY() + fed.getBbHeight() / 2, fed.getZ(), 40, 1, 1.5, 1, 0);
        fed.playSound(UCDM.KAKAREKO_LAUGH.get(), 3, 1.1F); fed.laugh();
    }
    /** Killed inside the nightmare: the loot goes straight into the player's inventory, so it is not left behind there. */
    public static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof KakarekoEntity kakareko) || !(kakareko.level() instanceof ServerLevel server) || server.dimension() != NightmareRealm.LEVEL) return;
        ServerPlayer receiver = kakareko.heir(server, event.getSource().getEntity());
        if (receiver == null) return;
        for (var drop : event.getDrops()) NightmareRealm.deliver(receiver, drop.getItem().copy());
        event.setCanceled(true);
    }
    private ServerPlayer heir(ServerLevel server, Entity killer) {
        return killer instanceof ServerPlayer player ? player : nightmareTarget != null && server.getEntity(nightmareTarget) instanceof ServerPlayer target ? target : null;
    }
    /** ...and so does the experience: the orbs would stay behind. */
    public static void onExperience(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (!(event.getEntity() instanceof KakarekoEntity kakareko) || !(kakareko.level() instanceof ServerLevel server) || server.dimension() != NightmareRealm.LEVEL) return;
        ServerPlayer receiver = kakareko.heir(server, event.getAttackingPlayer());
        if (receiver == null) return;
        receiver.giveExperiencePoints(event.getDroppedExperience()); event.setCanceled(true);
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.KAKAREKO.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.KAKAREKO.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return isClone() || cast() == FEIGN || cast() == REST ? null : UCDM.KAKAREKO_LAUGH.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.KAKAREKO_HURT.get(); }
    /** The slowed ghast cry lasts ~3 s, so it is limited to once every 1.5 s instead of on every hit. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldDropExperience() { return !isClone() && !isDream() && super.shouldDropExperience(); }
    @Override protected boolean shouldDropLoot() { return !isClone() && !isDream() && super.shouldDropLoot(); }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); if (!isClone()) net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "kakareko"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); letGo();
        if (reason.shouldDestroy()) { restorePortals(); releaseNightmareTarget(); }
        bossBar.removeAllPlayers(); super.remove(reason);
    }

    // --- Persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (!isClone() && !isDream()) tag.putBoolean("UcdmTrueForm", true);   // only the real one counts for the advancement
        tag.putInt("FightStep", step); tag.putInt("FightTicks", stepTicks); tag.putBoolean("Wounded", wounded); tag.putBoolean("Feigned", feigned); tag.putInt("Nightmares", nightmares);
        if (isClone()) { tag.putBoolean("Clone", true); tag.putInt("CloneLife", cloneLife); if (cloneOwner != null) tag.putUUID("CloneOwner", cloneOwner); }
        if (isDream() && dreamer != null) { tag.putUUID("Dreamer", dreamer); tag.putInt("DreamTicks", dreamTicks); tag.putInt("DreamApproach", dreamApproach); }
        if (nightmareTarget != null) {
            tag.putUUID("NightmareTarget", nightmareTarget); tag.putInt("NightmareTicks", nightmareTicks); tag.putInt("Fragments", fragments);
            if (returnLevel != null) tag.putString("ReturnLevel", returnLevel.location().toString());
            if (returnPos != null) { tag.putDouble("ReturnX", returnPos.x); tag.putDouble("ReturnY", returnPos.y); tag.putDouble("ReturnZ", returnPos.z); }
        }
        if (portalBlocks.isEmpty()) return;
        ListTag portals = new ListTag();
        portalBlocks.forEach((pos, state) -> { CompoundTag entry = new CompoundTag(); entry.putLong("Pos", pos.asLong()); entry.put("State", NbtUtils.writeBlockState(state)); portals.add(entry); });
        tag.put("PortalBlocks", portals);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        // a skill cut short by leaving the world is not taken up again: it goes on from that step of the order
        wounded = tag.getBoolean("Wounded"); feigned = tag.getBoolean("Feigned"); nightmares = tag.getInt("Nightmares");
        step = Mth.clamp(tag.getInt("FightStep"), 0, order().length - 1); stepTicks = tag.getInt("FightTicks");
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SPEED);   // slower than before 0.98.0
        if (tag.getBoolean("Clone")) { entityData.set(CLONE, true); cloneLife = tag.getInt("CloneLife"); cloneOwner = tag.hasUUID("CloneOwner") ? tag.getUUID("CloneOwner") : null; xpReward = 0; }
        if (tag.hasUUID("Dreamer")) { entityData.set(DREAM, true); dreamer = tag.getUUID("Dreamer"); dreamTicks = tag.getInt("DreamTicks"); dreamApproach = tag.getInt("DreamApproach"); xpReward = 0; }
        if (tag.hasUUID("NightmareTarget")) {
            nightmareTarget = tag.getUUID("NightmareTarget"); nightmareTicks = tag.getInt("NightmareTicks"); fragments = tag.getInt("Fragments");
            if (tag.contains("ReturnLevel")) returnLevel = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("ReturnLevel")));
            if (tag.contains("ReturnX")) returnPos = new Vec3(tag.getDouble("ReturnX"), tag.getDouble("ReturnY"), tag.getDouble("ReturnZ"));
        }
        if (tag.contains("WallPath")) {   // saved inside the old False Wall: it is already out the other side
            setPos(vector(tag.getList("WallPath", Tag.TAG_LIST).getList(3))); setNoGravity(tag.getBoolean("WallGravity"));
        }
        portalBlocks.clear();
        var blocks = level().holderLookup(Registries.BLOCK);
        for (Tag entry : tag.getList("PortalBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) entry;
            portalBlocks.put(BlockPos.of(compound.getLong("Pos")), NbtUtils.readBlockState(blocks, compound.getCompound("State")));
        }
    }
    private static Vec3 vector(ListTag list) { return new Vec3(list.getDouble(0), list.getDouble(1), list.getDouble(2)); }
}
