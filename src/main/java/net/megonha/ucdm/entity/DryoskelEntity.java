package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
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
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Dryoskel, the Demon of the Deadly Jungle (Pentagon Demon, just below Vankyu): a hooded, antlered body of bark and roots with four
 * knots that see. He drinks the life out of the plants around him (the jungle grows back, see {@link DryoskelRegrowth}) poisons
 * whatever he touches and sidesteps every projectile and four blows in ten, until the eyes on his chest and shoulders are struck shut.
 * He never rests, and nobody knows what comes next (see {@link Whim}). At half health he raises a maze of thorns, and under a third of it
 * he takes root to drink. Out of sight he becomes a tree. Fire dries him. Every blow happens where and when the model shows it
 * (Recursos/dryoskel, {@link ModelPaths}).
 */
public class DryoskelEntity extends Monster implements Releases.Caster {
    /** Death: he falls like a felled tree (see BossDeath). */
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.DRYOSKEL, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WARDEN_DEATH; }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT), ATTACK = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT),
            DODGE = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT);
    /** Which of his four knots are shut, a bit for each of {@link #KNOTS}. */
    private static final EntityDataAccessor<Integer> SHUT = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT);
    /** Which sweeps of the Harvest cut with the upper blade, a bit for each. */
    private static final EntityDataAccessor<Integer> HARVEST = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OVERCHARGED = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.BOOLEAN);
    /** The tree in his arms: its trunk and its leaves. */
    private static final EntityDataAccessor<Optional<BlockState>> LOG = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE), LEAF = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);

    /** 8 blocks from the ground to the tips of his branches. */
    public static final float SCALE = 1.21F;
    // --- Skills ---
    public static final int ABSORB = 1, VINES = 2, SUMMON = 3, JET = 4, SWING = 5, SCYTHE = 6, SPORES = 7, TRAPS = 8, SWARM = 9, TREE_PULL = 10, TREE_CLUB = 11, TREE_AGAIN = 12, TREE_THROW = 13, TREE_IN = 14, TREE = 15,
            AMBUSH = 16, SHAKE = 17, ROOT_IN = 18, ROOTED = 19, ROOT_OUT = 20, ARRIVE = 22, SWING_FLY = 23, SWING_KICK = 24, MAW = 27, ROOTS = 28, FALSE_IN = 29, FALSE_TREES = 30,
            HUNT = 31, NOOSE = 32, MAZE = 33, ABILITY_COUNT = 34;
    private static final String[] ANIMATION = {null, "skill_absorb", "skill_vines", "skill_summon", "skill_jet", "swing_throw", "skill_scythe", "skill_spores", "skill_traps", "skill_swarm", "tree_pull", "tree_club", "tree_club", "tree_throw",
            "tree_in", "tree", "ambush", "shake_fire", "root_in", "rooted", "root_out", null, "arrive", "swing", "swing_kick", null,
            null, "skill_maw", "skill_roots", "tree_in", "tree", "skill_hunt", "skill_noose", "skill_maze"};
    private static final int[] LENGTH = {0, 100, 48, 44, 72, 12, 90, 50, 34, 40, 32, 28, 28, 24, 24, 240, 24, 32, 26, 300, 22, 0, 140, 0, 0, 0, 0, 52, 62, 24, 160, 190, 60, 44};
    static final int ABSORB_RADIUS = 15, ABSORB_START = 12, ABSORB_END = 78, OVERCHARGE_PLANTS = 30, OVERCHARGE_TICKS = 300, VINES_AT = 14, SUMMON_AT = 24, JET_START = 15, JET_END = 65, SWEEP = 7,
            TRAPS_AT = 19, RIP_AT = 25, CLUB_AT = 12, THROW_AT = 11, AMBUSH_AT = 9, SHAKE_OUT = 24, ROPE_AT = 7, KICK_TICKS = 9, KICK_KNOWN = 5, MAW_AT = 10, NOOSE_AT = 14, GRASS_AT = 10, MAZE_AT = 22, OUT_OF_THE_GROUND = 92, RISES = 52;
    static final int[] SPORES_AT = {20, 29, 38}, SWEEPS = {26, 46, 66}, STOMPS = {14, 30, 46};
    static final int SWARM_AT = 14, FALSE_COUNT = 4;
    static final double JET_RANGE = 24, MELEE_DODGE = 0.1, SENSE_RANGE = 32, SCYTHE_REACH = 7.5, FALSE_RING = 7.5, KICK_REACH = 3.4, CLUB_REACH = 9.6, AMBUSH_REACH = 5.6, HANG = 9.6;
    static final int EYE_SHUT = 160, MAX_TRAPS = 8, BURN_BEFORE_SHAKING = 100, WET_BARK = 200, SEED_WINDOW = 160, HIDE_AFTER = 120;
    /** The four knots that see: right and left of his chest, right and left shoulder. */
    public static final String[] KNOTS = {"olho_pd", "olho_pe", "olho_od", "olho_oe"};
    private static final double KNOT_RADIUS = 0.5;
    public static final int HOP_BACK = 1, STEP_LEFT = 2, STEP_RIGHT = 3;
    private static final String[] DODGES = {null, "hop_back", "step_left", "step_right"};
    private static final int[] DODGE_LENGTH = {0, 14, 12, 12};
    private static final ModelPaths PATHS = new ModelPaths("dryoskel");
    static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.35F, 0.9F, 0.15F), 1.6F), SAP = new DustParticleOptions(new Vector3f(0.25F, 0.55F, 0.12F), 1.2F);
    private static final ResourceLocation OVERCHARGE_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_overcharge");

    // --- The fight ---
    /** The skills he draws from. */
    static final int[] SKILLS = {ABSORB, VINES, SUMMON, JET, SWING, SCYTHE, SPORES, TRAPS, SWARM, TREE_PULL, MAW, ROOTS, FALSE_TREES, HUNT, NOOSE, MAZE};
    /** He breathes this long between two moves. */
    private static final int BREATH_BETWEEN = Onslaught.BREATH;
    private static final double MAZE_UNDER = 0.5, SPRING_UNDER = 0.3;
    private int turn = Whim.BLOWS, turnTicks, combo, most = 3, hiddenTicks;
    private boolean mazed;
    private int snatchIn, snatchCooldown; private boolean snatching;
    private final Tempo castClock = new Tempo(), attackClock = new Tempo(); private int castSteps, attackSteps;
    private final Lead lead = new Lead();

    // --- Physical attacks ---
    public static final int CLAW = 1, SLAM = 2, BACK = 3;
    private static final int[] ATTACK_LENGTH = {0, 22, 32, 26};
    static final int[] ATTACK_HIT = {0, 11, 16, 12};
    /** How far from the middle of his body his claws, both hands together and the sweep behind him reach. */
    public static final double CLAW_REACH = 4.8, SLAM_REACH = 5.8, BACK_REACH = 5.3;
    private static final double CLAW_HALF = 0.5, SLAM_HALF = 0.9;
    /** How near his prey has to be for a first blow (he walks into it) and for the ones that follow, and how near he comes. */
    private static final double OPENS = 6, FOLLOWS = 7.5, ARMS = 3.2;
    private final Set<Entity> struck = new HashSet<>();
    private int attackTicks, backCooldown;
    private boolean clawSide;

    private final BodyPart head = new BodyPart(this, 1.6F, 1.7F);
    private final BodyPart[] parts = {head};
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT], eyes = new int[4];
    private int castTicks, globalCooldown = 40, lastHurtSound = -100, overchargeTicks, dodgeTicks, dodgeCooldown, idleTicks, chaseTicks, unseenTicks, burning, wetBark, clubs;
    private long nextBreak;
    private int clearing;
    private boolean clearSide;
    private Vec3 dodgeVelocity = Vec3.ZERO;
    private final Vec3[] jetAim = new Vec3[2];
    private final List<DryoskelRegrowth.Drunk> drunk = new ArrayList<>();
    private List<BlockPos> absorbQueue = new ArrayList<>();
    private int absorbed, rootsLeft;
    private float absorbDamage;
    private final Map<UUID, Integer> pricked = new HashMap<>();
    private DryoskelMarkEntity mark;
    private BlockPos tree;
    private double sweep;
    private List<Vec3> swingPath = List.of();
    private Vec3 swingAnchor, swingLanding, kickFrom;
    private record Rooted(int blows, int last) { }
    private final Map<UUID, Rooted> blowsInARow = new HashMap<>();

    public DryoskelEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 650; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1250).add(Attributes.ATTACK_DAMAGE, 90)
                .add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.43).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(DODGE, 0); builder.define(SHUT, 0); builder.define(HARVEST, 0); builder.define(OVERCHARGED, false); builder.define(LOG, Optional.empty()); builder.define(LEAF, Optional.empty());
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, this::free) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                // goals are only weighed every other tick, so this one may still be running a tick into an attack or a skill
                if (flatDistance(target) < 3 + target.getBbWidth() / 2 && beside(target) && ahead(target) > 0.6) { getNavigation().stop(); turnTo(target, 12); }
                strikeNow(target);
            }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when the attack goes as animated (the right claw), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }
    public int dodgeKind() { return entityData.get(DODGE); }
    boolean free() { return cast() == 0 && attack() == 0 && dodgeKind() == 0 && snatchIn == 0; }
    public int castTicks() { return level().isClientSide ? cast() == 0 ? 0 : castClock.ticks() : castTicks; }
    public float castAge(float partial) { return cast() == 0 ? partial : castClock.age(partial, castPace()); }
    /** How fast the skill under way goes: through a second of warning in 0.7. */
    private float castPace() {
        int t = castTicks();
        return switch (cast()) {
            case VINES -> t < VINES_AT; case SUMMON -> t < SUMMON_AT; case SCYTHE -> t < SWEEPS[0]; case SPORES -> t < SPORES_AT[0]; case TRAPS -> t < TRAPS_AT; case SWARM -> t < SWARM_AT; case TREE_PULL -> t < RIP_AT;
            default -> false;
        } ? Onslaught.QUICK : 1;
    }
    /** And the attack: the heavy one is held back for a moment, and all the others recover at once. */
    private float attackPace() {
        int kind = attack(), t = level().isClientSide ? attackClock.ticks() : attackTicks;
        return (kind == SLAM && t >= 9 && t < 12 ? 0.4F : t >= ATTACK_HIT[kind] && kind != SLAM ? 1.6F : 1) * (Onslaught.pressed(this) ? Onslaught.HURRY : 1);
    }
    private void tickClocks() { castSteps = cast() == 0 ? 0 : castClock.tick(castPace()); attackSteps = attack() == 0 ? 0 : attackClock.tick(attackPace()); }
    /** After Massive Absorption with enough plants: double damage and 50% more speed for 15 s. */
    public boolean isOvercharged() { return entityData.get(OVERCHARGED); }
    float skill(String name) { return raw(name) * more(); }
    private float more() { return isOvercharged() ? 2 : 1; }
    private float claw() { return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * more(); }
    /** The same, whether he is overcharged or not: what is done to him, or what heals him. */
    static float raw(String name) { return Config.DRYOSKEL.skill(name); }
    static boolean passive(String name) { return Config.DRYOSKEL.passive(name); }
    /** Standing among the trees as one more of them. */
    public boolean isDisguised() { int cast = cast(); return cast == TREE_IN || cast == TREE || cast == FALSE_IN || cast == FALSE_TREES; }
    public boolean isRooted() { return cast() == ROOT_IN || cast() == ROOTED; }
    public boolean isShut(int knot) { return (entityData.get(SHUT) & 1 << knot) != 0; }
    public int openEyes() { return 4 - Integer.bitCount(entityData.get(SHUT) & 15); }
    @Nullable public BlockState heldLog() { return entityData.get(LOG).orElse(null); }
    public BlockState heldLeaf() { return entityData.get(LEAF).orElse(Blocks.JUNGLE_LEAVES.defaultBlockState()); }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() {
        if (dodgeKind() != 0) return DODGES[dodgeKind()];
        return switch (attack()) { case CLAW -> side() > 0 ? "attack_claw" : "attack_claw_m"; case SLAM -> "attack_slam"; case BACK -> "attack_back"; default -> ANIMATION[cast()]; };
    }
    /** How far into the animation from {@link #acting()} he is, in ticks. */
    public int actingTicks() {
        if (dodgeKind() != 0) return level().isClientSide ? tickCount - dodgeStarted : DODGE_LENGTH[dodgeKind()] - dodgeTicks;
        return attack() != 0 ? level().isClientSide ? attackClock.ticks() : attackTicks : castTicks();
    }
    public float actingAge(float partial) { return dodgeKind() != 0 ? tickCount - dodgeStarted + partial : attack() != 0 ? attackClock.age(partial, attackPace()) : castAge(partial); }
    private Vec3 onModel(String point) {
        String animation = acting();
        return animation != null ? PATHS.at(animation, point, actingTicks()) : PATHS.at("idle", point, tickCount);
    }
    Vec3 onWorld(String point) { Vec3 at = onModel(point); return local(at.x, at.y, at.z); }
    /** A point {@code right}, {@code up} and {@code forward} blocks from his feet, as his body is turned. */
    Vec3 local(double right, double up, double forward) { return position().add(BodyPart.offset(yBodyRot, right, up, forward)); }
    Vec3 palm(boolean right) { return onWorld(right ? "palma_d" : "palma_e"); }
    Vec3 heart() { return onWorld("coracao"); }
    @Override public void aiStep() {
        super.aiStep();
        Vec3 at = onModel("cabeca"); head.place(at.x, Math.max(0, at.y - 0.85), at.z);
    }

    // --- Summoning ---
    /** One giant hand breaks the ground, then the other, and he drags himself out between them; the animation does it all, he stands where he will stay. */
    public void beginEmergence(LivingEntity victim) {
        begin(ARRIVE, 0); getPersistentData().putUUID("UcdmRevealedAggressor", victim.getUUID()); setTarget(victim);
    }
    public static final int EMERGE_TICKS = 140;
    public boolean isEmerging() { return cast() == ARRIVE; }
    private void tickArrival(ServerLevel server) {
        int t = castTicks;
        if (t == 10 || t == 34) burst(server, palm(t == 10), 70, 0.7F);
        if (t == 22 || t == 44) { burst(server, palm(t == 22), 50, 1.1F); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.5F); }
        if (t > RISES && t < OUT_OF_THE_GROUND) {
            earth(server, position().add(0, 0.2, 0), 16, 1.4);
            if (t % 9 == 0) { playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.5F); playSound(SoundEvents.WARDEN_DIG, 2, 0.6F); shake(server, position(), 26, 0.35F, 9); }
        }
        if (t == 112) {
            playSound(SoundEvents.WARDEN_ROAR, 5, 0.5F); shake(server, position(), 40, 0.9F, 26);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getX(), getY() + 6, getZ(), 90, 1.8, 1.4, 1.8, 0.2); server.sendParticles(VENOM, getX(), getY() + 5, getZ(), 60, 1.8, 1.8, 1.8, 0.05);
        }
        if (t >= LENGTH[ARRIVE]) finish(20);
    }
    private void burst(ServerLevel server, Vec3 at, int amount, float force) {
        Vec3 floor = new Vec3(at.x, getY(), at.z); earth(server, floor.add(0, 0.2, 0), amount, 0.8); shake(server, floor, 30, force, 12);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F); playSound(SoundEvents.WARDEN_EMERGE, 1.4F, 0.8F);
    }
    private static void earth(ServerLevel server, Vec3 at, int amount, double spread) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), at.x, at.y, at.z, amount, spread, 0.15, spread, 0.16); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), at.x, at.y, at.z, amount / 3, spread, 0.15, spread, 0.1);
    }
    private static void shake(ServerLevel server, Vec3 at, float radius, float force, int ticks) { PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, radius * 2, new PyrotitanShakePayload(at, radius, force, ticks)); }

    // --- Physical attacks ---
    double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over his head nor under his feet. */
    boolean beside(Entity entity) { return entity.getY() < getY() + 5.5 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }
    /** While he strikes or works a skill the whole body turns at once; left to the game it would lag behind the head and leave him twisted. */
    @Override protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) { @Override public void clientTick() { if (isCasting() || attack() != 0) yBodyRot = getYRot(); else super.clientTick(); } };
    }
    void turnTo(Entity target, float step) { turnTo(target.position(), step); }
    private void turnTo(Vec3 at, float step) {
        float yaw = (float) Math.toDegrees(Math.atan2(at.z - getZ(), at.x - getX())) - 90;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step)); yBodyRot = getYRot(); setYHeadRot(getYRot());
    }
    private List<LivingEntity> victims(double range, Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> BossTargeting.validVictim(this, e) && beside(e) && test.test(e));
    }
    /** Whoever stands up to that far ahead of him, no further to the side than {@code half}. */
    private List<LivingEntity> lane(double far, double half) {
        return victims(far, e -> { double w = e.getBbWidth() / 2, d = ahead(e) * flatDistance(e); return d >= -0.4 && d <= far + w && Math.abs(toTheRight(e)) <= half + w; });
    }
    private boolean withinReach(LivingEntity target) { return beside(target) && flatDistance(target) <= CLAW_REACH - 0.4 + target.getBbWidth() / 2; }
    private boolean opens(LivingEntity target) { return beside(target) && flatDistance(target) <= (combo > 0 ? FOLLOWS : OPENS) + target.getBbWidth() / 2; }
    /** Leaves, logs and other plants never stop his claws: only stone, earth and the like do. */
    private boolean clearAttackPath(LivingEntity target) {
        BlockHitResult hit = level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || isPlant(level().getBlockState(hit.getBlockPos()));
    }
    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!beside(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target);
        if (ahead < 0.1 && backCooldown == 0 && distance <= BACK_REACH - 0.6 + half) return BACK;
        if (ahead < 0.7 || !opens(target)) return 0;
        return random.nextInt(4) == 0 ? SLAM : CLAW;
    }
    /** Whether this is the time for blows. */
    private boolean striking() { return turn == Whim.BLOWS && combo < most; }
    /** Strikes with whatever reaches the target, or turns to it when it is near enough; true if a blow began. */
    boolean strikeNow(LivingEntity target) {
        if (!free() || !striking() || !BossTargeting.validVictim(this, target) || !opens(target) || !clearAttackPath(target)) return false;
        int kind = chooseAttack(target);
        if (kind == 0) { turnTo(target, 14); return false; }
        startAttack(kind, target); return true;
    }
    /** Begins a physical attack; the claws take turns. */
    void startAttack(int kind, @Nullable LivingEntity target) {
        attackTicks = 0; attackClock.start(); struck.clear(); getNavigation().stop();
        if (kind == CLAW) clawSide = !clawSide;
        entityData.set(ATTACK, kind == CLAW && !clawSide ? -kind : kind);
        playSound(kind == SLAM ? SoundEvents.WARDEN_ATTACK_IMPACT : SoundEvents.ZOGLIN_ATTACK, 2, 0.5F); creak(0.7F);
    }
    private void creak(float pitch) { playSound(SoundEvents.WOODEN_DOOR_OPEN, 1.6F, pitch * 0.6F); }
    /** He walks into his blows, and turns after his prey less and less until, for the last moment, he does not any more. */
    private void tickAttack(ServerLevel server) {
        int kind = attack(), left = ATTACK_HIT[kind] - attackTicks; LivingEntity target = getTarget(); Vec3 stride = Vec3.ZERO;
        if (kind != BACK && target != null && left > 0) {
            float turn = Onslaught.turn(left, kind == SLAM); if (turn > 0) turnTo(target, turn);
            if (!isNoAi()) stride = Onslaught.advance(this, target, ARMS + target.getBbWidth() / 2, snatching ? Onslaught.SNATCH : Onslaught.STRIDE);
        }
        setDeltaMovement(stride.x, getDeltaMovement().y, stride.z);
        for (int i = attackSteps; i > 0 && attack() == kind; i--) stepAttack(server, target, kind, ++attackTicks);
    }
    private void stepAttack(ServerLevel server, @Nullable LivingEntity target, int kind, int t) {
        if (t == ATTACK_HIT[kind]) switch (kind) {
            case CLAW -> { for (LivingEntity victim : lane(CLAW_REACH, CLAW_HALF)) wound(victim, claw(), BodyPart.offset(yBodyRot, -0.3 * side(), 0, 0.15), 0.1); rip(server, side() > 0 ? "garra_d" : "garra_e"); }
            case SLAM -> {
                for (LivingEntity victim : lane(SLAM_REACH, SLAM_HALF)) wound(victim, skill("slam"), BodyPart.offset(yBodyRot, 0, 0, 0.5), 0.4);
                Vec3 at = local(0, 0.2, 5); earth(server, at, 60, 1.3); shake(server, at, 18, 0.6F, 9); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6F);
            }
            case BACK -> { for (LivingEntity victim : victims(BACK_REACH, e -> ahead(e) < 0.35 && flatDistance(e) <= BACK_REACH + e.getBbWidth() / 2)) wound(victim, skill("sweep"), away(position(), victim).scale(1.3), 0.4); rip(server, "garra_d"); }
            default -> { }
        }
        if (t < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; if (kind == BACK) backCooldown = 40;
        if (snatching) { snatching = false; globalCooldown = BREATH_BETWEEN; return; }
        if (++combo >= most) globalCooldown = BREATH_BETWEEN;
        else if (target != null && !isNoAi() && target.isAlive()) strikeNow(target);   // the next one at once
    }
    /** Whoever eats or drinks in front of him gets half a second of warning, and then his claw, however far they thought they were. */
    private boolean punish(ServerLevel server, @Nullable LivingEntity target) {
        if (snatchIn == 0) {
            if (snatchCooldown > 0 || isNoAi() || !free() || target == null || !Onslaught.feeds(this, target, raw("punish_range"))) return false;
            snatchIn = Onslaught.ALARM_TICKS; snatchCooldown = Onslaught.SNATCH_EVERY; getNavigation().stop(); Onslaught.alarm(server, this); playSound(SoundEvents.WARDEN_ANGRY, 3, 0.6F); return true;
        }
        if (target != null) turnTo(target, 20);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (--snatchIn == 0) { startAttack(CLAW, target); snatching = true; }
        return true;
    }
    private void rip(ServerLevel server, String claw) {
        Vec3 at = onWorld(claw);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0); server.sendParticles(VENOM, at.x, at.y, at.z, 12, 0.4, 0.5, 0.4, 0);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.55F);
    }
    static Vec3 away(Vec3 from, Entity victim) {
        Vec3 out = victim.position().subtract(from).multiply(1, 0, 1);
        return out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
    }
    /** Once per blow, and the throw that goes with it. Three of these in a row leave a seed behind. */
    private void wound(LivingEntity victim, float damage, Vec3 push, double up) {
        if (!struck.add(victim)) return;
        chaseTicks = 0; victim.invulnerableTime = 0;
        if (!harm(victim, damage)) return;
        victim.push(push.x, up, push.z); victim.hurtMarked = true; sow(victim);
    }
    private void sow(LivingEntity victim) {
        if (!passive("planted_seed") || !victim.isAlive()) return;
        Rooted before = blowsInARow.get(victim.getUUID()); int blows = before == null || tickCount - before.last > SEED_WINDOW ? 1 : before.blows + 1;
        if (blows >= 3) { PlantedSeedEffect.plant(victim, this); blows = 0; }
        blowsInARow.put(victim.getUUID(), new Rooted(blows, tickCount));
    }
    /** Hit by a skill that is a blow too. */
    private boolean smite(LivingEntity victim, float damage, Vec3 push, double up) {
        if (!struck.add(victim)) return false;
        chaseTicks = 0; victim.invulnerableTime = 0;
        if (!harm(victim, damage)) return false;
        victim.push(push.x, up, push.z); victim.hurtMarked = true; return true;
    }
    /** Poisonous Touch: everything Dryoskel hurts is also poisoned. */
    public boolean harm(LivingEntity victim, float damage) {
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage);
        if (hit && passive("poison_touch")) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this);
        return hit;
    }
    /** A wall of thorns is no worse than its neighbour. */
    boolean pricks(LivingEntity victim) { Integer before = pricked.get(victim.getUUID()); if (before != null && tickCount - before < 20) return false; pricked.put(victim.getUUID(), tickCount); return true; }
    Vec3 ahead(LivingEntity target, double ticks) { return lead.in(target, ticks); }
    /** He goes through his own thorns. */
    @Override public boolean canCollideWith(Entity other) { return !(other instanceof DryoskelThornsEntity) && super.canCollideWith(other); }
    @Override public boolean doHurtTarget(Entity target) { return target instanceof LivingEntity victim && BossTargeting.validVictim(this, victim) && harm(victim, claw()); }

    // --- Main loop ---
    @Override public void tick() {
        if (!free()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if (isCasting() && !isSwinging() && !strides() && !(cast() == TREE_PULL && castTicks < 10)) setDeltaMovement(0, getDeltaMovement().y, 0);
        if (level().isClientSide) tickClocks();
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        tickClocks();
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth()); bossBar.setVisible(cast() != TREE && cast() != FALSE_TREES);
        if (cast() == ARRIVE) { castTicks++; tickArrival(server); return; }
        if (tickCount % 20 == 0) heal(Config.DRYOSKEL.regeneration());
        if (!isNoAi() && fall.lands(this, isInWater() || isInLava() || isSwinging() || dodgeTicks > 0) && cast() == 0) land(server);
        if (overchargeTicks > 0 && --overchargeTicks == 0) setOvercharged(false);
        if (dodgeCooldown > 0) dodgeCooldown--;
        if (snatchCooldown > 0) snatchCooldown--;
        if (backCooldown > 0) backCooldown--;
        for (int i = 0; i < 4; i++) if (eyes[i] > 0 && --eyes[i] == 0) { entityData.set(SHUT, entityData.get(SHUT) & ~(1 << i)); playSound(SoundEvents.SLIME_BLOCK_PLACE, 1.5F, 0.7F); }
        tickFire(server);
        tickDodge();
        if (passive("supernatural_sense")) senseProjectiles(server);
        if (passive("monstrous_supremacy") && tickCount % 10 == 0 && !isDisguised()) DryoskelRules.terrify(this, server);
        if (passive("plant_absorption") && tickCount % 40 == 0) graze(server);
        if (tickCount % 20 == 0) hunt(server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target); lead.watch(target, tickCount);
        if (BossTargeting.afraid(this)) { endCast(); entityData.set(ATTACK, 0); snatching = false; snatchIn = 0; return; }
        if (attack() != 0) { tickAttack(server); return; }
        if (isCasting()) { snatchIn = 0; approach(target); int cast = cast(); for (int i = castSteps; i > 0 && cast() == cast; i--) tickCast(server, target); return; }
        if (dodgeTicks > 0 || isNoAi() || punish(server, target)) return;
        if (burning >= BURN_BEFORE_SHAKING) { begin(SHAKE, 0); return; }
        if (hides(target)) { begin(TREE_IN, 900); return; }
        if (target == null) { prowl(); return; }
        idleTicks = 0; chaseTicks++;
        breakthrough(server, target);
        if (globalCooldown > 0 || !BossTargeting.validVictim(this, target)) return;
        fight(server, target);
    }
    private void land(ServerLevel server) {
        BlockState ground = server.getBlockState(getOnPos());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 50, 1.4, 0.15, 1.4, 0.2);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6F); shake(server, position(), 20, 0.6F, 10);
    }

    // --- Ability selection ---
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void next() { turn = Whim.next(random, turn, SKILLS); turnTicks = 0; combo = 0; most = Whim.blows(random); }
    /** What it drew cannot be done now: something else at once, and no walking about in the meantime. */
    private void instead() { turn = Whim.other(random, turn, SKILLS); turnTicks = 0; }
    /** What he has drawn. */
    int now() { return turn; }
    void goTo(int what) { turn = what; turnTicks = 0; combo = 0; }
    /** Its turn is over once that is: a skill in several parts is one. */
    private void past(int ended) {
        int skill = switch (ended) { case SWING_FLY, SWING_KICK -> SWING; case TREE_CLUB, TREE_AGAIN, TREE_THROW -> TREE_PULL; case FALSE_IN, AMBUSH -> FALSE_TREES; default -> ended; };
        if (skill != 0 && skill == turn) next();
    }
    private void fight(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target), height = target.getY() - getY(); hiddenTicks = BossTargeting.canSee(this, target) ? 0 : hiddenTicks + 1;
        if (!mazed && getHealth() <= getMaxHealth() * MAZE_UNDER && onGround() && distance < 24) { mazed = true; begin(MAZE, 900); return; }
        if (getHealth() <= getMaxHealth() * SPRING_UNDER && ready(ROOT_IN) && onGround() && burning == 0) { begin(ROOT_IN, 3000); return; }
        if (ready(SWING) && (height > 4 && distance < 26 || distance > 20 && distance < 36 || hiddenTicks > 60 && distance < 36) && startSwing(server, target)) return;   // nobody is out of his reach
        if (turn == Whim.BLOWS) { if (combo >= most || ++turnTicks > Whim.PATIENCE) next(); return; }
        boolean can = switch (turn) {
            case ABSORB -> ready(ABSORB);
            case SUMMON -> ready(SUMMON) && DryoskelRules.minionCount(this, server) < 3;
            case SWING -> hiddenTicks == 0 && ready(SWING);
            case TREE_PULL -> (tree = findTree(server)) != null;
            case MAZE -> mazed && ready(MAZE) && onGround();
            default -> true;
        };
        if (can && turn == SWING) { if (!startSwing(server, target)) instead(); }
        else if (can && (turn == ABSORB || hiddenTicks == 0 && distance <= range(turn))) begin(turn == FALSE_TREES ? FALSE_IN : turn, switch (turn) { case ABSORB -> 600; case SUMMON, MAZE -> 900; default -> 0; });
        else if (!can || ++turnTicks > Whim.PATIENCE) instead();   // for the short ones he comes nearer first
    }
    /** From how far away he starts each skill. */
    private static double range(int skill) { return switch (skill) { case SCYTHE -> 8; case SPORES -> 9; case HUNT, ROOTS -> 17; case VINES, NOOSE, JET -> 18; case MAW, TRAPS, FALSE_TREES -> 20; default -> 26; }; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); entityData.set(DODGE, 0); attackTicks = dodgeTicks = 0;
        entityData.set(CAST, ability); castTicks = 0; castClock.start(); snatching = false; cooldowns[ability] = Math.max(cooldowns[ability], cooldown);
        struck.clear(); jetAim[0] = jetAim[1] = null; absorbDamage = 0;
        if (ability == SCYTHE) entityData.set(HARVEST, 1 + random.nextInt(6));   // never the same blade three times
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case SUMMON, ROOT_IN, MAZE -> playSound(SoundEvents.WARDEN_ROAR, 3, 0.55F);
            case MAW, HUNT -> playSound(SoundEvents.WARDEN_ANGRY, 3, 0.5F);
            case ABSORB -> playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.5F);
            case SCYTHE, TREE_PULL, TREE_IN, FALSE_IN, ROOTS, NOOSE -> creak(0.8F);
            default -> { }
        }
    }
    /** The skill is over and nothing of it is left to undo. */
    private void finish(int rest) { int ended = cast(); entityData.set(CAST, 0); castTicks = 0; globalCooldown = Math.max(globalCooldown, rest); past(ended); }
    /** The skill goes on to its next part. */
    private void turnInto(int ability) { entityData.set(CAST, ability); castTicks = 0; castClock.start(); }
    void endCast() {
        regrow(); absorbQueue.clear();
        if (isSwinging()) letGo();
        if (heldLog() != null) dropTree();
        int ended = cast(); entityData.set(CAST, 0); castTicks = 0; globalCooldown = BREATH_BETWEEN; past(ended);
    }
    /** The skills he walks into as he does into his blows. */
    private boolean strides() { int cast = cast(); return cast == TREE_CLUB || cast == TREE_AGAIN || cast == SCYTHE || cast == AMBUSH; }
    private void approach(@Nullable LivingEntity target) {
        if (!strides()) return;
        int t = castTicks, left = 0; Vec3 stride = Vec3.ZERO;
        switch (cast()) { case SCYTHE -> { for (int at : SWEEPS) if (t < at) { left = at - t; break; } else if (t <= at + SWEEP) break; } case AMBUSH -> left = AMBUSH_AT - t; default -> left = CLUB_AT - t; }
        if (target != null && left > 0) {
            float turn = Onslaught.turn(left, false); if (turn > 0) turnTo(target, turn);
            double arms = switch (cast()) { case SCYTHE -> 4.4; case AMBUSH -> 3; default -> 6; } + target.getBbWidth() / 2;
            if (!isNoAi()) stride = Onslaught.advance(this, target, arms, cast() == AMBUSH ? Onslaught.SNATCH : Onslaught.STRIDE);
        }
        setDeltaMovement(stride.x, getDeltaMovement().y, stride.z);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        int ability = cast(), t = ++castTicks;
        switch (ability) {
            case SWING, SWING_FLY, SWING_KICK -> { tickSwing(server, target); return; }
            case ABSORB -> { tickAbsorb(server); return; }
            case TREE_IN -> { if (t >= LENGTH[TREE_IN]) turnInto(TREE); return; }
            case FALSE_IN -> { if (t >= LENGTH[FALSE_IN]) hideAmongFalseTrees(server, target); return; }
            case FALSE_TREES -> { if (t % 45 == 20) playSound(SoundEvents.AZALEA_LEAVES_STEP, 1.2F, 0.6F); if (t >= LENGTH[FALSE_TREES]) wake(target); return; }
            case TREE -> { tickDisguise(server); return; }
            case ROOT_IN, ROOTED, ROOT_OUT -> { tickRoots(server, target); return; }
            case MAZE -> { if (t == MAZE_AT) growMaze(server, target == null ? position() : target.position()); if (t >= LENGTH[MAZE]) finish(BREATH_BETWEEN); return; }
            case SHAKE -> {
                if (t % 3 == 0 && t < SHAKE_OUT) { server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 4, getZ(), 24, 1, 1.8, 1, 0.18); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getX(), getY() + 5, getZ(), 16, 1.2, 1, 1.2, 0.2); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 2.5F, 0.6F); }
                if (t == SHAKE_OUT) { clearFire(); burning = 0; wetBark = WET_BARK; playSound(SoundEvents.FIRE_EXTINGUISH, 3, 0.6F); server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3.5, getZ(), 50, 1, 2, 1, 0.04); }
                if (t >= LENGTH[SHAKE]) finish(5); return;
            }
            case AMBUSH -> {
                if (t == AMBUSH_AT) {
                    for (LivingEntity victim : victims(AMBUSH_REACH, e -> flatDistance(e) <= AMBUSH_REACH + e.getBbWidth() / 2 && ahead(e) > -0.2)) smite(victim, skill("ambush"), away(position(), victim).scale(0.6), 0.4);
                    Vec3 at = local(0, 0.2, 4); earth(server, at, 60, 1.4); shake(server, at, 24, 0.8F, 12); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.55F);
                }
                if (t >= LENGTH[AMBUSH]) finish(BREATH_BETWEEN); return;
            }
            case TREE_PULL -> { tickPull(server, target); return; }
            case TREE_CLUB, TREE_AGAIN, TREE_THROW -> { tickTree(server, target); return; }
            default -> { }
        }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (!strides()) turnTo(target, ability == JET ? 9 : ability == ROOTS && stomping(t) ? 3 : 14);
        switch (ability) {
            case VINES -> {
                if (t == VINES_AT) { Vec3 hand = onWorld("garra_d"); earth(server, new Vec3(hand.x, getY() + 0.2, hand.z), 45, 0.6); shake(server, position(), 16, 0.4F, 8); playSound(SoundEvents.MACE_SMASH_GROUND, 3, 0.5F); wildVines(server, target); }
            }
            case SUMMON -> {
                if (t == 10) { earth(server, position().add(0, 0.2, 0), 50, 1.6); shake(server, position(), 20, 0.5F, 9); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5F, 0.5F); }
                if (t < SUMMON_AT && t % 3 == 0) server.sendParticles(VENOM, getX(), getY() + 4, getZ(), 10, 2, 1.5, 2, 0);
                if (t == SUMMON_AT) DryoskelRules.pods(this, server);
            }
            case JET -> {
                if (t < JET_START) { gather(server, palm(true)); gather(server, palm(false)); }
                if (t == JET_START) playSound(SoundEvents.WITCH_DRINK, 3, 0.5F);
                if (t >= JET_START && t <= JET_END) { jets(server, target); if (t % 6 == 0) playSound(SoundEvents.LLAMA_SPIT, 1.6F, 0.5F); }
            }
            case SCYTHE -> tickHarvest(server, t);
            case SPORES -> {
                if (t < SPORES_AT[0] - 1 && t % 2 == 0) gather(server, onWorld("boca"));
                for (int at : SPORES_AT) if (t == at) { Vec3 mouth = onWorld("boca"), way = onModel("boca"); double turn = Math.atan2(way.x, way.z) * 2.6; Vec3 to = mouth.add(BodyPart.offset(yBodyRot, Math.sin(turn) * 4.6, 0, Math.cos(turn) * 4.6)); to = new Vec3(to.x, DryoskelGrowthEntity.ground(server, new Vec3(to.x, getY(), to.z)).y + 1.4, to.z); DryoskelSporesEntity.breathe(server, this, mouth, to); playSound(SoundEvents.CAMEL_DASH, 2, 0.4F); }
            }
            case TRAPS -> { if (t == TRAPS_AT) sowTraps(server, target); }
            case SWARM -> {
                if (t == SWARM_AT) { DryoskelSwarmEntity.release(server, this, target, onWorld("oco"), BodyPart.offset(yBodyRot, random.nextGaussian() * 0.1, 0.24, -0.26)); playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 2.5F, 0.8F); }
            }
            case MAW -> { if (t == MAW_AT) DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_MAW.get(), this, DryoskelGrowthEntity.ground(server, lead.in(target, DryoskelMawEntity.OPEN)), DryoskelMawEntity.OPEN + 10); }
            case ROOTS -> {
                for (int i = 0; i < STOMPS.length; i++) if (t == STOMPS[i]) {
                    Vec3 foot = onWorld(i % 2 == 0 ? "pe_d" : "pe_e"), from = DryoskelGrowthEntity.ground(server, new Vec3(foot.x, getY(), foot.z)), to = lead.in(target, DryoskelRootsEntity.WAIT + flatDistance(target) / DryoskelRootsEntity.SPEED).subtract(from);
                    var roots = DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_ROOTS.get(), this, from, 80); if (roots != null) roots.setup((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
                    earth(server, from.add(0, 0.2, 0), 40, 0.7); shake(server, from, 16, 0.5F, 8); playSound(SoundEvents.MACE_SMASH_GROUND, 3, 0.5F);
                }
            }
            case NOOSE -> {
                if (t < NOOSE_AT - 1 && t % 4 == 0) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.4F);
                if (t == NOOSE_AT) DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_NOOSE.get(), this, DryoskelGrowthEntity.ground(server, lead.in(target, DryoskelNooseEntity.CLOSE)), DryoskelNooseEntity.CLOSE + 4);
            }
            case HUNT -> { if (t == GRASS_AT) DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_GRASS.get(), this, DryoskelGrowthEntity.ground(server, target.position()), DryoskelGrassEntity.LIFE); }
            default -> { endCast(); return; }
        }
        if (cast() == ability && t >= LENGTH[ability]) finish(BREATH_BETWEEN);
    }
    private static boolean stomping(int t) { for (int at : STOMPS) if (t >= at - 4 && t <= at) return true; return false; }
    List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 24 * 24));
        list.sort(Comparator.comparingDouble(a -> a.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    private void gather(ServerLevel server, Vec3 at) {
        for (int i = 0; i < 2; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = at.add(dir.scale(1.5)), v = dir.scale(-0.22);
            server.sendParticles(VENOM, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
        }
    }
    private int growths(ServerLevel server, int kind, double range) { return server.getEntitiesOfClass(DryoskelGrowthEntity.class, getBoundingBox().inflate(range), g -> g.kind() == kind && g.serves(this)).size(); }

    // --- Finding prey ---
    /**
     * Picks prey like the other bosses, but prefers what he can actually catch: weak monsters flee from him (Monstrous
     * Supremacy), so they only count when nothing else is around, and a weakling chased for 10 s without a hit is dropped
     * for anything better. Players come first.
     */
    private void hunt(ServerLevel server) {
        if (isNoAi()) return;
        if (BossTargeting.afraid(this)) { setTarget(null); return; }
        BossTargeting.validateCurrent(this);
        if (BossTargeting.switchToVisiblePlayer(this, server)) return;
        LivingEntity current = getTarget();
        boolean stale = current != null && DryoskelRules.weakling(current) && chaseTicks > 200 && !BossTargeting.isAggressor(this, current);
        if (current != null && !DryoskelRules.weakling(current) || current != null && !stale && chaseTicks < 200) return;
        LivingEntity best = null; double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BossTargeting.TRACKING_RANGE), e -> BossTargeting.canTrack(this, e))) {
            if (candidate == current && stale) continue;
            double score = distanceTo(candidate) + (DryoskelRules.weakling(candidate) ? 48 : 0) - (candidate instanceof Player ? 8 : 0);
            if (score < bestScore) { bestScore = score; best = candidate; }
        }
        if (best != null && best != current) { setTarget(best); chaseTicks = 0; }
    }
    /** With nothing to hunt he does not stand still: he roams the woods nearby, sniffing for prey. */
    private void prowl() {
        chaseTicks = 0;
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 8 + random.nextDouble() * 12;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        if (level() instanceof ServerLevel server) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, goal);
            if (landing != null) goal = landing;
        }
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Becoming a Tree ---
    /** Whether he has lost sight of his prey for long enough to stand still and wait for it to come to him. */
    private boolean hides(@Nullable LivingEntity target) {
        if (!passive("disguise") || !ready(TREE_IN) || !onGround() || burning > 0) { unseenTicks = 0; return false; }
        if (target == null) return chaseTicks > 0 && someoneNear(64);
        unseenTicks = flatDistance(target) > 10 && !BossTargeting.canSee(this, target) ? unseenTicks + 1 : 0;
        return unseenTicks >= HIDE_AFTER && target instanceof Player;
    }
    private boolean someoneNear(double range) { return level().players().stream().anyMatch(p -> p.distanceToSqr(this) < range * range && BossTargeting.validVictim(this, p)); }
    private void tickDisguise(ServerLevel server) {
        unseenTicks = 0;
        if (castTicks > 20 && castTicks % 2 == 0) for (LivingEntity near : victims(4, e -> flatDistance(e) < 4.8)) { wake(near); return; }
        if (castTicks % 90 == 40) playSound(SoundEvents.AZALEA_LEAVES_STEP, 1.2F, 0.6F);
        if (castTicks >= LENGTH[TREE] || castTicks % 40 == 0 && !someoneNear(72)) finish(0);
    }
    /** False Trees: he and three others just like him, all around his prey; he is the one that blinks. */
    private void hideAmongFalseTrees(ServerLevel server, @Nullable LivingEntity target) {
        if (target == null) { finish(BREATH_BETWEEN); return; }
        List<Vec3> spots = new ArrayList<>(); double turn = Math.atan2(getZ() - target.getZ(), getX() - target.getX()) + Math.PI / 4;
        for (int i = 0; i < FALSE_COUNT; i++) for (double far = FALSE_RING; far > 4; far -= 1.2) {
            double angle = turn + i * Math.PI * 2 / FALSE_COUNT; Vec3 at = DryoskelGrowthEntity.ground(server, target.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far));
            if (Math.abs(at.y - target.getY()) < 4 && !walled(server, at.add(0, 0.1, 0))) { spots.add(at); break; }
        }
        if (spots.size() < 2) { finish(BREATH_BETWEEN); return; }
        leaves(server, position()); int mine = random.nextInt(spots.size());
        for (int i = 0; i < spots.size(); i++) {
            Vec3 at = spots.get(i); leaves(server, at); float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - at.z, target.getX() - at.x)) - 90;
            if (i == mine) { setPos(at); setYRot(yaw); yBodyRot = yaw; setYHeadRot(yaw); hurtMarked = true; continue; }
            var decoy = DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_DECOY.get(), this, at, LENGTH[FALSE_TREES] + 10); if (decoy != null) decoy.setYRot(yaw);
        }
        playSound(SoundEvents.AZALEA_LEAVES_PLACE, 4, 0.5F); turnInto(FALSE_TREES);
    }
    private static void leaves(Level level, Vec3 at) {
        if (!(level instanceof ServerLevel server)) return;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), at.x, at.y + 3.6, at.z, 260, 1.5, 2.6, 1.5, 0.15); server.sendParticles(VENOM, at.x, at.y + 3, at.z, 40, 1.4, 2.4, 1.4, 0);
    }
    /** Maze of Thorns: five cells by five around his prey, always with a way out on two sides. */
    private static final int MAZE_CELLS = 5;
    private void growMaze(ServerLevel server, Vec3 middle) {
        int n = MAZE_CELLS; double cell = DryoskelThornsEntity.LONG * 2; boolean[][] seen = new boolean[n][n], east = new boolean[n][n + 1], south = new boolean[n + 1][n];   // walls to the west of a cell and to the north of it
        for (boolean[] row : east) java.util.Arrays.fill(row, true); for (boolean[] row : south) java.util.Arrays.fill(row, true);
        java.util.ArrayDeque<int[]> way = new java.util.ArrayDeque<>(); way.push(new int[]{n / 2, n / 2}); seen[n / 2][n / 2] = true;
        while (!way.isEmpty()) {
            int[] at = way.peek(); List<int[]> open = new ArrayList<>();
            for (int[] d : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) { int z = at[0] + d[0], x = at[1] + d[1]; if (z >= 0 && z < n && x >= 0 && x < n && !seen[z][x]) open.add(new int[]{z, x}); }
            if (open.isEmpty()) { way.pop(); continue; }
            int[] to = open.get(random.nextInt(open.size())); seen[to[0]][to[1]] = true;
            if (to[0] == at[0]) east[at[0]][Math.max(at[1], to[1])] = false; else south[Math.max(at[0], to[0])][at[1]] = false;
            way.push(to);
        }
        for (int i = 0; i < 4; i++) { if (random.nextBoolean()) east[random.nextInt(n)][1 + random.nextInt(n - 1)] = false; else south[1 + random.nextInt(n - 1)][random.nextInt(n)] = false; }
        if (random.nextBoolean()) { east[random.nextInt(n)][0] = false; east[random.nextInt(n)][n] = false; } else { south[0][random.nextInt(n)] = false; south[n][random.nextInt(n)] = false; }
        double x0 = middle.x - n * cell / 2, z0 = middle.z - n * cell / 2;
        for (int z = 0; z < n; z++) for (int x = 0; x <= n; x++) if (east[z][x]) thorns(server, new Vec3(x0 + x * cell, middle.y, z0 + (z + 0.5) * cell), false);
        for (int z = 0; z <= n; z++) for (int x = 0; x < n; x++) if (south[z][x]) thorns(server, new Vec3(x0 + (x + 0.5) * cell, middle.y, z0 + z * cell), true);
        shake(server, position(), 36, 0.8F, 20); playSound(SoundEvents.WARDEN_EMERGE, 4, 0.6F); playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F);
    }
    private void thorns(ServerLevel server, Vec3 at, boolean east) {
        Vec3 floor = DryoskelGrowthEntity.ground(server, at); if (Math.abs(floor.y - at.y) > 5) return;
        var wall = DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_THORNS.get(), this, floor, DryoskelThornsEntity.LIFE); if (wall != null) wall.setup(east);
    }
    private void wake(@Nullable Entity near) {
        if (near != null) { setYRot((float) Math.toDegrees(Math.atan2(near.getZ() - getZ(), near.getX() - getX())) - 90); yBodyRot = getYRot(); setYHeadRot(getYRot()); }
        if (level() instanceof ServerLevel server) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getX(), getY() + 7, getZ(), 220, 1.6, 1.3, 1.5, 0.15);
        playSound(SoundEvents.AZALEA_LEAVES_BREAK, 4, 0.6F); playSound(SoundEvents.WARDEN_ROAR, 3, 0.7F); begin(AMBUSH, 0);
    }

    // --- Plants ---
    /** Any living plant: grass, flowers, crops, saplings, bushes (berries too), cacti, cane, bamboo, vines, leaves, logs, moss. */
    public static boolean isPlant(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS) || block instanceof BushBlock || block instanceof CactusBlock || block instanceof SugarCaneBlock
                || block instanceof BambooStalkBlock || block instanceof VineBlock || block instanceof GrowingPlantBlock
                || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.MUSHROOM_STEM)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.LILY_PAD) || state.is(Blocks.BAMBOO_SAPLING)
                || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.BIG_DRIPLEAF) || state.is(Blocks.BIG_DRIPLEAF_STEM);
    }
    /** Drinks one plant, with what stands on it or hangs from it, and remembers it so that it grows back (see {@link #regrow}). */
    private boolean drink(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        if (!isPlant(state) || server.getBlockEntity(pos) != null || drunk.size() > 12000) return false;
        drunk.add(new DryoskelRegrowth.Drunk(pos.immutable(), state)); DryoskelRegrowth.set(server, pos, DryoskelRegrowth.after(state));
        if (drunk.size() % 3 == 0) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
            server.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
        boolean lower = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
        for (Direction side : new Direction[]{Direction.UP, Direction.DOWN}) {
            BlockPos next = pos.relative(side); BlockState left = server.getBlockState(next);
            if (isPlant(left) && (!left.canSurvive(server, next) || lower && side == Direction.DOWN && left.is(state.getBlock()))) drink(server, next);
        }
        return true;
    }
    private void regrow() { if (!drunk.isEmpty() && level() instanceof ServerLevel server) DryoskelRegrowth.remember(server, drunk); drunk.clear(); }
    /** Vegetal Absorption (passive): every 2 s one nearby plant withers and nearby animals weaken, all of it healing Dryoskel. */
    private void graze(ServerLevel server) {
        if (cast() == ABSORB || isDisguised()) return;
        BlockPos center = blockPosition();
        for (int attempt = 0; attempt < 40; attempt++) {
            BlockPos pos = center.offset(random.nextInt(13) - 6, random.nextInt(7) - 3, random.nextInt(13) - 6);
            if (drink(server, pos)) { regrow(); heal(4); sapStream(server, Vec3.atCenterOf(pos)); break; }
        }
        for (Animal animal : server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(6), a -> a.isAlive() && !DryoskelRules.serves(a, this))) {
            if (animal.hurt(damageSources().indirectMagic(this, this), 1)) { heal(2); sapStream(server, animal.position().add(0, animal.getBbHeight() / 2, 0)); }
        }
    }
    /** A thin stream of green motes from a drained plant or animal into the heart. */
    void sapStream(ServerLevel server, Vec3 from) {
        Vec3 to = heart(), step = to.subtract(from);
        for (int i = 0; i <= 6; i++) { Vec3 p = from.add(step.scale(i / 6.0)); server.sendParticles(VENOM, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0); }
    }

    // --- Massive Absorption ---
    private void tickAbsorb(ServerLevel server) {
        int t = castTicks;
        if (t == ABSORB_START) { absorbQueue = plantsAround(server, blockPosition(), ABSORB_RADIUS); absorbed = 0; earth(server, position().add(0, 0.2, 0), 50, 1.5); playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F); }
        if (t > ABSORB_START && t <= ABSORB_END) {
            // The withering spreads outward from him like a wave.
            int share = (int) Math.ceil(absorbQueue.size() / (double) (ABSORB_END - t + 1));
            if (!absorbQueue.isEmpty()) {
                List<BlockPos> now = absorbQueue.subList(0, Math.min(share, absorbQueue.size()));
                for (BlockPos pos : now) { int before = drunk.size(); if (drink(server, pos)) { int more = drunk.size() - before; absorbed += more; heal(raw("absorption_heal") * more); if (absorbed % 9 < more) sapStream(server, Vec3.atCenterOf(pos)); } }
                now.clear();
            }
            if (t % 14 == 0) { playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.7F); playSound(SoundEvents.GRASS_BREAK, 3, 0.5F); }
            if (t % 20 == 0) for (Animal animal : server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(ABSORB_RADIUS), a -> a.isAlive() && !DryoskelRules.serves(a, this)))
                if (animal.hurt(damageSources().indirectMagic(this, this), 8)) { heal(16); sapStream(server, animal.getBoundingBox().getCenter()); }
        }
        if (t == ABSORB_END + 1) {
            regrow();
            if (absorbed >= OVERCHARGE_PLANTS) {   // enough of the jungle drunk: he bursts into leaf
                setOvercharged(true); overchargeTicks = OVERCHARGE_TICKS; playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.8F); playSound(SoundEvents.AZALEA_LEAVES_PLACE, 4, 0.5F);
                server.sendParticles(VENOM, getX(), getY() + 4.5, getZ(), 80, 1.6, 1.8, 1.6, 0.2); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getX(), getY() + 5.5, getZ(), 90, 1.6, 1.2, 1.6, 0.2);
            }
        }
        if (t >= LENGTH[ABSORB]) finish(BREATH_BETWEEN);
    }
    /** Every plant block within the radius, nearest first. */
    static List<BlockPos> plantsAround(ServerLevel server, BlockPos center, int radius) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (pos.distSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            if (isPlant(server.getBlockState(pos))) found.add(pos.immutable());
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        return found;
    }
    public int absorbedPlants() { return absorbed; }
    void setOvercharged(boolean on) {
        entityData.set(OVERCHARGED, on);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(OVERCHARGE_SPEED);
        if (on) speed.addTransientModifier(new AttributeModifier(OVERCHARGE_SPEED, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else overchargeTicks = 0;
    }

    // --- Wild Vine ---
    /** The ground cracks from his buried hand and up to four vines come out right beside their victims, near enough to be cut: each grabs and squeezes, drags, or lashes. */
    void wildVines(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 4);
        Vec3 hand = isRooted() ? position() : onWorld("garra_d"); hand = new Vec3(hand.x, getY(), hand.z);
        int count = Math.min(4, Math.max(victims.size(), 2 + random.nextInt(3)));
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            var vine = UCDM.DRYOSKEL_VINE.get().create(server); if (vine == null) continue;
            Vec3 towards = hand.subtract(victim.position()).multiply(1, 0, 1); towards = towards.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : towards.normalize();
            Vec3 root = DryoskelGrowthEntity.ground(server, victim.position().add(towards.yRot((i / victims.size()) * (i % 2 == 0 ? 0.9F : -0.9F)).scale(2.1 + victim.getBbWidth() / 2)));
            if (Math.abs(root.y - victim.getY()) > 9) root = hand;
            vine.setup(this, victim, i == 0 ? DryoskelVineEntity.GRAB : random.nextInt(3), skill("wild_vine"), skill("vine_squeeze")); vine.comeFrom(hand);
            vine.moveTo(root.x, root.y, root.z); server.addFreshEntity(vine);
        }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.6F);
    }

    // --- Poison Jet ---
    /** Two streams from his palms that trail behind whoever they follow and stop at what they meet: both on one body hurt it once a tick. */
    void jets(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 2);
        if (victims.size() == 2 && toTheRight(victims.get(0)) < toTheRight(victims.get(1))) victims = List.of(victims.get(1), victims.get(0));   // each hand the one on its side
        Set<LivingEntity> soaked = new HashSet<>();
        for (int hand = 0; hand < 2; hand++) {
            LivingEntity victim = victims.get(Math.min(hand, victims.size() - 1));
            Vec3 from = palm(hand == 0), aim = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
            jetAim[hand] = jetAim[hand] == null || jetAim[hand].distanceToSqr(aim) > 10 * 10 ? aim : jetAim[hand].lerp(aim, 0.1);
            Vec3 way = jetAim[hand].subtract(from).normalize(), end = from.add(way.scale(JET_RANGE));
            BlockHitResult block = server.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
            LivingEntity hit = null; double nearest = from.distanceToSqr(end);
            for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), e -> BossTargeting.validVictim(this, e))) {
                AABB body = candidate.getBoundingBox().inflate(0.3); Vec3 at = body.contains(from) ? from : body.clip(from, end).orElse(null);
                if (at != null && from.distanceToSqr(at) <= nearest) { hit = candidate; nearest = from.distanceToSqr(at); }
            }
            if (hit != null) end = from.add(way.scale(Math.sqrt(nearest) + hit.getBbWidth() / 2));
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.POISON_JET,
                    hand == 0 ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, -1, from, end, 3));
            if (hit != null && soaked.add(hit) && !Jets.stopped(hit, from)) { hit.invulnerableTime = 0; harm(hit, skill("poison_jet")); }
            if (castTicks % 2 == 0) server.sendParticles(VENOM, end.x, end.y, end.z, 5, 0.3, 0.3, 0.3, 0.1);
        }
    }

    // --- Harvest ---
    /** Whether that sweep of the Harvest, the first being 0, cuts with the upper blade: whoever is no taller than somebody crouching is safe. The lower one is to be jumped. */
    public boolean highSweep(int sweep) { return (entityData.get(HARVEST) & 1 << sweep) != 0; }
    /** Which sweep comes next, or is under way. */
    public int sweepAt(int t) { return t <= SWEEPS[0] + SWEEP ? 0 : t <= SWEEPS[1] + SWEEP ? 1 : 2; }
    /** A scythe of two blades grows out of his forearm and sweeps all that is ahead and beside him, three times; only the blade that glows cuts. */
    private void tickHarvest(ServerLevel server, int t) {
        if (t == 4) { playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.7F); playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.5F); }
        if (t < 14 && t > 2) { Vec3 at = onWorld("foice_b").lerp(palm(true), 0.5); server.sendParticles(SAP, at.x, at.y, at.z, 6, 0.6, 0.4, 0.6, 0.02); }
        int at = sweepAt(t), start = SWEEPS[at]; boolean high = highSweep(at);
        if (t == 6 || at > 0 && t == SWEEPS[at - 1] + SWEEP + 1) playSound(high ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.WARDEN_TENDRIL_CLICKS, 4, high ? 1.3F : 0.5F);   // told by ear too: high, low
        if (t == start) { struck.clear(); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, high ? 0.5F : 0.35F); playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 2, 0.6F); }
        if (t < start - 1 || t > start + SWEEP) return;
        String tip = high ? "foice_a" : "foice_b"; Vec3 blade = onModel(tip); double bearing = Math.toDegrees(Math.atan2(blade.x, blade.z)), from = t < start ? bearing : sweep; sweep = bearing;
        if (t < start) return;
        for (LivingEntity victim : victims(SCYTHE_REACH, e -> e.getY() < getY() + 3.4)) {
            double w = victim.getBbWidth() / 2, distance = flatDistance(victim), ahead = BodyPart.offset(yBodyRot, 0, 0, 1).dot(victim.position().subtract(position())), way = Math.toDegrees(Math.atan2(toTheRight(victim), ahead)), slack = Math.toDegrees(Math.atan2(w + 0.2, Math.max(1, distance)));
            if (distance > SCYTHE_REACH + w || way > from + slack || way < bearing - slack) continue;
            double above = victim.onGround() ? 0 : victim.getY() - DryoskelGrowthEntity.ground(server, victim.position()).y;
            if (high ? above + victim.getBbHeight() < 1.6 : above > 0.45) continue;   // crouched under it, or in the air over it
            smite(victim, skill("scythe"), BodyPart.offset(yBodyRot, -0.3, 0, 0), 0.15);
        }
        Vec3 point = onWorld(tip); server.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, point.y, point.z, 1, 0.3, 0.1, 0.3, 0); server.sendParticles(VENOM, point.x, point.y, point.z, 8, 0.5, 0.1, 0.5, 0.02);
    }

    // --- Woodland Traps ---
    private void sowTraps(ServerLevel server, LivingEntity target) {
        Vec3 hand = palm(false); List<Vec3> spots = new ArrayList<>(); int wanted = Math.min(4 + random.nextInt(2), MAX_TRAPS - growths(server, DryoskelGrowthEntity.TRAP, 48));
        for (int attempt = 0; attempt < 30 && spots.size() < wanted; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, far = 2.5 + random.nextDouble() * 4.5;
            Vec3 at = DryoskelGrowthEntity.ground(server, target.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far));
            if (Math.abs(at.y - target.getY()) > 5 || spots.stream().anyMatch(s -> s.distanceToSqr(at) < 9)) continue;
            spots.add(at);
        }
        for (Vec3 spot : spots) {
            var seed = DryoskelGrowthEntity.plant(server, this, DryoskelGrowthEntity.SEED, hand); if (seed == null) continue;
            Vec3 to = spot.subtract(hand); double time = Math.max(9, to.horizontalDistance() / 0.75);
            seed.fling(new Vec3(to.x / time, to.y / time + DryoskelGrowthEntity.WEIGHT * time / 2, to.z / time));
        }
        playSound(SoundEvents.SNOWBALL_THROW, 2, 0.5F); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 2, 0.8F);
    }

    // --- Torn Trunk ---
    /** The nearest tree within his arms: a trunk standing on soil with its own leaves on top, not a beam of someone's house, nor a giant. */
    @Nullable BlockPos findTree(ServerLevel server) {
        BlockPos best = null; double nearest = 5.4 * 5.4;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-6, -1, -6), blockPosition().offset(6, 2, 6))) {
            double distance = Vec3.atBottomCenterOf(pos).subtract(position()).multiply(1, 0, 1).lengthSqr();
            if (distance >= nearest || !server.getBlockState(pos).is(BlockTags.LOGS) || !server.getBlockState(pos.below()).is(BlockTags.DIRT)) continue;
            BlockPos top = pos.immutable(); int height = 0;
            while (height < 24 && server.getBlockState(top.above()).is(BlockTags.LOGS)) { top = top.above(); height++; }
            if (height < 2) continue;
            int leaves = 0;
            for (BlockPos leaf : BlockPos.betweenClosed(top.offset(-2, -1, -2), top.offset(2, 1, 2))) if (wild(server.getBlockState(leaf))) leaves++;
            if (leaves < 5 || trunk(server, pos.immutable()).size() > 70) continue;
            best = pos.immutable(); nearest = distance;
        }
        return best;
    }
    private static boolean wild(BlockState state) { return state.is(BlockTags.LEAVES) && !(state.hasProperty(BlockStateProperties.PERSISTENT) && state.getValue(BlockStateProperties.PERSISTENT)); }
    /** Every log joined to that one, up to a few more than he can lift. */
    private static List<BlockPos> trunk(ServerLevel server, BlockPos base) {
        List<BlockPos> logs = new ArrayList<>(List.of(base)); Set<BlockPos> seen = new HashSet<>(logs);
        for (int i = 0; i < logs.size() && logs.size() <= 80; i++)
            for (BlockPos next : BlockPos.betweenClosed(logs.get(i).offset(-1, 0, -1), logs.get(i).offset(1, 1, 1))) if (server.getBlockState(next).is(BlockTags.LOGS) && seen.add(next.immutable())) logs.add(next.immutable());
        return logs;
    }
    private void tickPull(ServerLevel server, LivingEntity target) {
        int t = castTicks;
        if (t == 1 && tree == null) tree = findTree(server);
        if (t <= RIP_AT && (tree == null || !server.getBlockState(tree).is(BlockTags.LOGS))) { tree = null; finish(10); return; }
        if (t < RIP_AT) {
            Vec3 at = Vec3.atBottomCenterOf(tree), way = at.subtract(position()).multiply(1, 0, 1);
            turnTo(at, 24);
            if (t < 10) { double gap = way.length() - 3.1; Vec3 step = way.normalize().scale(Mth.clamp(gap * 0.3, -0.5, 0.5)); setDeltaMovement(step.x, getDeltaMovement().y, step.z); }
            else if (t % 3 == 0) { server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(tree)), at.x, at.y + 1.5, at.z, 14, 0.6, 1.2, 0.6, 0.1); earth(server, at.add(0, 0.1, 0), 14, 0.7); creak(0.5F + t * 0.02F); }
            return;
        }
        if (t == RIP_AT) {
            BlockState log = server.getBlockState(tree); BlockState leaf = null; List<BlockPos> logs = trunk(server, tree); Set<BlockPos> crown = new HashSet<>();
            for (BlockPos pos : logs) for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 3, 3))) { BlockState state = server.getBlockState(near); if (wild(state) && crown.size() < 400 && crown.add(near.immutable()) && leaf == null) leaf = state; }
            logs.forEach(pos -> drink(server, pos)); crown.forEach(pos -> drink(server, pos)); regrow();
            entityData.set(LOG, Optional.of(log.hasProperty(BlockStateProperties.AXIS) ? log.setValue(BlockStateProperties.AXIS, Direction.Axis.Y) : log)); entityData.set(LEAF, Optional.ofNullable(leaf));
            Vec3 at = Vec3.atBottomCenterOf(tree); earth(server, at, 80, 1); shake(server, at, 24, 0.7F, 12); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 3, 0.4F); playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F); tree = null; clubs = 0;
        }
        if (target != null) turnTo(target, 16);
        if (t >= LENGTH[TREE_PULL]) useTree(target);
    }
    /** What he does next with the tree in his arms. */
    private void useTree(@Nullable LivingEntity target) {
        if (target != null && BossTargeting.validVictim(this, target)) {
            double distance = flatDistance(target);
            if (clubs < 3 && beside(target) && distance <= CLUB_REACH + 1) { begin(++clubs % 2 == 1 ? TREE_CLUB : TREE_AGAIN, 0); return; }
            if (distance <= 42 && BossTargeting.canSee(this, target)) { begin(TREE_THROW, 0); return; }
        }
        dropTree(); finish(BREATH_BETWEEN);
    }
    private void tickTree(ServerLevel server, LivingEntity target) {
        int t = castTicks, ability = cast(); BlockState log = heldLog();
        if (target != null && ability == TREE_THROW && t < THROW_AT) turnTo(target, 12);
        if (ability == TREE_THROW) {
            if (t == THROW_AT && log != null) {
                Vec3 from = palm(true).add(0, 0.6, 0), aim = target != null ? lead.in(target, Math.max(6, flatDistance(target) / 1.35)).add(0, 0.6, 0) : local(0, 0, 16);
                DryoskelTrunkEntity.hurl(server, this, log, heldLeaf(), from, aim); entityData.set(LOG, Optional.empty()); playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.5F); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4F);
            }
        } else if (t == CLUB_AT && log != null) {
            for (LivingEntity victim : lane(CLUB_REACH, 1.8)) smite(victim, skill("tree_club"), BodyPart.offset(yBodyRot, 0, 0, 0.9), 0.5);
            Vec3 at = local(0, 0.3, 6.5); earth(server, at, 60, 2); shake(server, at, 26, 0.9F, 12); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, heldLeaf()), at.x, at.y + 0.6, at.z, 60, 1.6, 0.6, 1.6, 0.2);
            if (clubs >= 3) dropTree();
        }
        if (t < LENGTH[ability]) return;
        if (heldLog() != null) useTree(target); else finish(BREATH_BETWEEN);
    }
    private void dropTree() {
        BlockState log = heldLog();
        if (log != null && level() instanceof ServerLevel server) DryoskelTrunkEntity.splinters(server, local(0, 0.5, 4.5), log, heldLeaf());
        entityData.set(LOG, Optional.empty());
    }

    // --- Last Spring ---
    /** Rooted to the spot, with four roots around him feeding him while the jungle grows; cutting them all tears him out of it. */
    private void tickRoots(ServerLevel server, LivingEntity target) {
        int t = castTicks;
        if (cast() == ROOT_OUT) { if (t >= LENGTH[ROOT_OUT]) finish(BREATH_BETWEEN); return; }
        if (cast() == ROOT_IN) {
            if (t % 5 == 0) earth(server, position().add(0, 0.2, 0), 25, 1.5);
            if (t < LENGTH[ROOT_IN]) return;
            rootsLeft = 0;
            for (int i = 0; i < 4; i++) {
                Vec3 at = position().add(BodyPart.offset(yBodyRot + 45 + 90 * i, 0, 0, 6.2)), floor = DryoskelGrowthEntity.ground(server, at);
                if (Math.abs(floor.y - getY()) > 5) floor = DryoskelGrowthEntity.ground(server, position().lerp(new Vec3(at.x, getY(), at.z), 0.5));
                var root = DryoskelGrowthEntity.plant(server, this, DryoskelGrowthEntity.ROOT, floor); if (root == null) continue;
                root.setYRot((float) Math.toDegrees(Math.atan2(getZ() - floor.z, getX() - floor.x)) - 90); root.dirt(server, 50); rootsLeft++;
            }
            playSound(SoundEvents.ROOTED_DIRT_BREAK, 4, 0.4F); shake(server, position(), 24, 0.6F, 14);
            turnInto(ROOTED); return;
        }
        if (t % 40 == 1) { NatureGrowth.grow(server, blockPosition(), 10, 26, false); playSound(SoundEvents.AZALEA_LEAVES_PLACE, 3, 0.6F); server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1, getZ(), 40, 5, 1, 5, 0); }
        if (t % 70 == 35 && target != null && distanceTo(target) <= 18 && BossTargeting.validVictim(this, target)) wildVines(server, target);
        if (t >= LENGTH[ROOTED]) begin(ROOT_OUT, 0);
    }
    /** One of the four roots was cut. */
    void rootCut() {
        if (cast() != ROOTED) return;
        playSound(SoundEvents.WARDEN_HURT, 3, 0.5F);
        if (--rootsLeft <= 0) begin(ROOT_OUT, 0);
    }
    int rootsLeft() { return cast() == ROOTED ? rootsLeft : 0; }

    // --- Vine swing ---
    /**
     * A vine leaves his palm, holds on to something overhead (or to the ledge his prey stands on), and he swings on it for real: the
     * whole way is measured beforehand and never goes through a wall. At the end he lets go and drops on his prey with both feet.
     */
    boolean startSwing(ServerLevel server, LivingEntity target) {
        if (!onGround() && !isNoAi()) return false;
        Vec3 landing = BossMovement.nearbyLanding(server, this, target.position());
        if (landing == null) return false;
        Vec3 start = position(), flat = landing.subtract(start).multiply(1, 0, 1); double distance = flat.length(); if (distance < 3) return false;
        Vec3 way = flat.scale(1 / distance), over = landing.subtract(way.scale(Math.min(3, distance * 0.3))).add(0, 4, 0);
        for (double part : new double[]{0.5, 0.6, 0.4, 0.75}) {
            Vec3 under = start.lerp(over, part); double base = Math.max(start.y, over.y) + 6;
            BlockHitResult ceiling = server.clip(new ClipContext(new Vec3(under.x, base, under.z), new Vec3(under.x, base + 24, under.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (ceiling.getType() != HitResult.Type.BLOCK || ceiling.getLocation().y < Math.max(start.y, over.y) + HANG + 1.2) continue;
            if (swingAlong(server, pendulum(start, over, ceiling.getLocation(), distance), over, landing, ceiling.getLocation())) return true;
        }
        if (landing.y - start.y < 3) return false;
        int ticks = Mth.clamp((int) (start.distanceTo(over) / 0.75), 14, 34); List<Vec3> path = new ArrayList<>();
        for (int i = 1; i <= ticks; i++) { double u = i / (double) ticks, e = u * u * (3 - 2 * u), rise = Math.sin(Math.min(1, u * 1.25) * Math.PI / 2); path.add(new Vec3(Mth.lerp(e * e, start.x, over.x), Mth.lerp(rise, start.y, over.y), Mth.lerp(e * e, start.z, over.z))); }
        return swingAlong(server, path, over, landing, landing.subtract(way.scale(Math.min(2, distance * 0.3))));
    }
    /** The feet of someone hanging from {@code anchor} by a vine that shortens or lengthens as he goes from one side to the other. */
    private static List<Vec3> pendulum(Vec3 start, Vec3 end, Vec3 anchor, double distance) {
        Vec3 way = end.subtract(start).multiply(1, 0, 1).normalize(); Vec3 a = start.add(0, HANG, 0).subtract(anchor), b = end.add(0, HANG, 0).subtract(anchor);
        double x0 = a.dot(way), x1 = b.dot(way), from = Math.atan2(x0, -a.y), to = Math.atan2(x1, -b.y), r0 = Math.hypot(x0, a.y), r1 = Math.hypot(x1, b.y);
        int ticks = Mth.clamp((int) (distance / 0.72), 16, 40); List<Vec3> path = new ArrayList<>();
        for (int i = 1; i <= ticks; i++) {
            double u = i / (double) ticks, e = (1 - Math.cos(u * Math.PI)) / 2, angle = Mth.lerp(e, from, to), r = Mth.lerp(u, r0, r1), floor = Mth.lerp(e, start.y, end.y) + Math.min(1, u * 5) * 0.4 * (1 - e);
            r = Math.min(r, (anchor.y - HANG - floor) / Math.max(0.2, Math.cos(angle)));   // he draws himself up so his feet clear the ground
            Vec3 side = start.lerp(end, e), middle = anchor.add(way.scale(Math.sin(angle) * r));
            path.add(new Vec3(Mth.lerp(0.85, side.x, middle.x), anchor.y - Math.cos(angle) * r - HANG, Mth.lerp(0.85, side.z, middle.z)));
        }
        Vec3 off = end.subtract(path.getLast());
        for (int i = 0; i < path.size(); i++) { double u = (i + 1) / (double) path.size(); path.set(i, path.get(i).add(off.scale(u * u))); }
        return path;
    }
    private boolean swingAlong(ServerLevel server, List<Vec3> path, Vec3 over, Vec3 landing, Vec3 anchor) {
        for (int i = 0; i < path.size(); i += 2) if (walled(server, path.get(i))) return false;
        if (walled(server, over) || walled(server, over.lerp(landing.add(0, 0.1, 0), 0.6)) || walled(server, landing.add(0, 0.1, 0))) return false;
        swingPath = path; swingAnchor = anchor; swingLanding = landing; kickFrom = null; begin(SWING, 160); turnTo(landing, 180);
        mark = DryoskelSpellEntity.cast(server, UCDM.DRYOSKEL_MARK.get(), this, landing, 200); if (mark != null) mark.setup((float) KICK_REACH);
        return true;
    }
    /** Whether his body would be inside a wall there; leaves and undergrowth give way. */
    private boolean walled(ServerLevel server, Vec3 feet) {
        AABB body = getDimensions(getPose()).makeBoundingBox(feet).deflate(0.15);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.getBlock() instanceof BushBlock || state.getCollisionShape(server, pos).isEmpty()) continue;
            if (state.getCollisionShape(server, pos).bounds().move(pos).intersects(body)) return true;
        }
        return false;
    }
    private void tickSwing(ServerLevel server, LivingEntity target) {
        int t = castTicks, ability = cast();
        if (swingLanding == null) { endCast(); return; }
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        if (ability == SWING) {
            if (t == ROPE_AT) { playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.5F); playSound(SoundEvents.FISHING_BOBBER_THROW, 3, 0.4F); }
            if (t >= ROPE_AT) rope(server, palm(true).lerp(swingAnchor, Math.min(1, (t - ROPE_AT + 1) / 5.0)));
            if (t >= LENGTH[SWING]) { setNoGravity(true); turnInto(SWING_FLY); }
            return;
        }
        if (ability == SWING_FLY) {
            Vec3 at = swingPath.get(Math.min(t, swingPath.size()) - 1); brush(server, at); setPos(at); turnTo(swingLanding, 14); rope(server, swingAnchor);
            if (t % 12 == 0) creak(0.9F);
            Vec3 end = swingPath.getLast();
            if (t == Math.max(1, swingPath.size() - KICK_KNOWN) && target != null && target.position().distanceTo(swingLanding) < 7) {   // he comes down where they are now, if he can
                Vec3 now = BossMovement.nearbyLanding(server, this, lead.in(target, KICK_KNOWN));
                if (now != null && now.y < end.y - 1 && !walled(server, now.add(0, 0.1, 0)) && !walled(server, end.lerp(now, 0.6))) { swingLanding = now; if (mark != null) mark.moveOver(now); }
            }
            if (t < swingPath.size()) return;
            kickFrom = position(); turnInto(SWING_KICK); playSound(SoundEvents.WARDEN_ROAR, 2, 0.9F); return;
        }
        if (t <= KICK_TICKS) {
            double u = t / (double) KICK_TICKS; Vec3 at = kickFrom.lerp(swingLanding, u); at = new Vec3(at.x, Mth.lerp(u * u, kickFrom.y, swingLanding.y), at.z); brush(server, at); setPos(at); turnTo(swingLanding, 14);
            if (t < KICK_TICKS) return;
            letGo(); setOnGround(true); level().broadcastEntityEvent(this, BossFall.EVENT); land(server); earth(server, position().add(0, 0.2, 0), 60, 1.8);
            for (LivingEntity victim : victims(KICK_REACH, e -> flatDistance(e) <= KICK_REACH + e.getBbWidth() / 2)) smite(victim, skill("swing_kick"), away(position(), victim).scale(1.1), 0.5);
            finish(BREATH_BETWEEN);
        }
    }
    private void rope(ServerLevel server, Vec3 end) {
        if (castTicks % 2 == 0) PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.VINE_ROPE, ElectroniteArcPayload.RIGHT_HAND, -1, palm(true), end, 3));
    }
    /** Leaves in his way are torn off as he goes through; they grow back. */
    private void brush(ServerLevel server, Vec3 feet) {
        AABB body = getDimensions(getPose()).makeBoundingBox(feet);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) if (server.getBlockState(pos).is(BlockTags.LEAVES)) drink(server, pos);
        regrow();
    }
    private void letGo() { if (mark != null) mark.discard(); mark = null; swingLanding = swingAnchor = kickFrom = null; swingPath = List.of(); setNoGravity(false); fallDistance = 0; }
    public boolean isSwinging() { int cast = cast(); return cast == SWING || cast == SWING_FLY || cast == SWING_KICK; }

    // --- Supernatural Sense ---
    /** Whether he can step out of the way: with an eye open, on his feet and not busy being a tree. */
    boolean sidesteps() {
        int cast = cast();
        return passive("supernatural_sense") && openEyes() > 0 && cast != TREE && cast != FALSE_TREES && !(cast >= ROOT_IN && cast <= ROOT_OUT);
    }
    /** Projectiles heading for him are seen coming: he dodges before they arrive (impacts are also refused while he can see). */
    private void senseProjectiles(ServerLevel server) {
        if (!free() || !sidesteps()) return;
        AABB body = getBoundingBox().inflate(0.6);
        for (Projectile projectile : server.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(10), p -> p.isAlive() && p.getOwner() != this
                && !(p.getOwner() instanceof LivingEntity owner && DryoskelRules.serves(owner, this)))) {   // his minions' shots are not threats
            Vec3 velocity = projectile.getDeltaMovement();
            if (velocity.lengthSqr() < 0.04) continue;
            Vec3 from = projectile.position(), to = from.add(velocity.scale(8));
            if (body.contains(from) || body.clip(from, to).isPresent()) { dodgeFrom(velocity); return; }
        }
    }
    /** A dodge away from a threat moving with {@code incoming} velocity (or from a blow when null). */
    public void dodgeFrom(@Nullable Vec3 incoming) {
        if (level().isClientSide || !isAlive()) return;
        if (level() instanceof ServerLevel server) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getX(), getY() + 4, getZ(), 12, 0.9, 1.2, 0.9, 0.1);
        if (dodgeCooldown > 0 || !free()) return;
        Vec3 forward = BodyPart.offset(yBodyRot, 0, 0, 1), right = BodyPart.offset(yBodyRot, 1, 0, 0); boolean along = incoming == null || Math.abs(incoming.multiply(1, 0, 1).normalize().dot(forward)) > 0.6;
        int first = random.nextBoolean() ? STEP_LEFT : STEP_RIGHT, other = STEP_LEFT + STEP_RIGHT - first;
        for (int kind : along ? incoming == null ? new int[]{random.nextInt(3) == 0 ? HOP_BACK : first, first, other} : new int[]{first, other, HOP_BACK} : new int[]{HOP_BACK, first, other}) {
            Vec3 way = kind == HOP_BACK ? forward.scale(-1) : right.scale(kind == STEP_LEFT ? -1 : 1);
            if (level().noCollision(this, getBoundingBox().move(way.scale(2.6)).move(0, 0.6, 0).deflate(0.05))) { startDodge(kind, way); return; }
        }
        startDodge(first, Vec3.ZERO);
    }
    private void startDodge(int kind, Vec3 way) {
        entityData.set(DODGE, kind); dodgeTicks = DODGE_LENGTH[kind]; dodgeCooldown = dodgeTicks + 6; dodgeVelocity = way.scale(kind == HOP_BACK ? 0.5 : 0.42);
        getNavigation().stop(); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 2, 0.5F);
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        int elapsed = DODGE_LENGTH[dodgeKind()] - dodgeTicks; double push = elapsed < 2 ? 0.2 : elapsed < 10 ? 1 : 0.25;
        setDeltaMovement(dodgeVelocity.x * push, getDeltaMovement().y, dodgeVelocity.z * push); hurtMarked = true;
        if (--dodgeTicks == 0) { entityData.set(DODGE, 0); fallDistance = 0; }
    }
    public boolean isDodging() { return dodgeTicks > 0; }

    // --- The Knots That See ---
    /** Which open knot that attacker is looking right at, or -1. */
    private int knotStruck(LivingEntity attacker) {
        Vec3 from = attacker.getEyePosition(), way = attacker.getViewVector(1); int found = -1; double nearest = KNOT_RADIUS * KNOT_RADIUS;
        for (int i = 0; i < 4; i++) {
            if (isShut(i)) continue;
            Vec3 to = onWorld(KNOTS[i]).subtract(from); double along = to.dot(way), off = to.subtract(way.scale(along)).lengthSqr();
            if (along > 0 && along < 9 && off < nearest) { found = i; nearest = off; }
        }
        return found;
    }
    void shut(int knot) {
        eyes[knot] = EYE_SHUT; entityData.set(SHUT, entityData.get(SHUT) | 1 << knot);
        Vec3 at = onWorld(KNOTS[knot]);
        if (level() instanceof ServerLevel server) { server.sendParticles(VENOM, at.x, at.y, at.z, 30, 0.2, 0.2, 0.2, 0.05); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.4); }
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 3, 0.6F); playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2, 0.6F);
    }

    // --- Dry Wood ---
    /** Fire really burns him: twice the damage, no healing, until he shakes it off; for a while after that his bark is too wet to catch again. */
    private void tickFire(ServerLevel server) {
        if (!passive("dry_bark")) return;
        if (wetBark > 0) { wetBark--; if (isOnFire()) clearFire(); }
        if (!isOnFire() || isInWaterRainOrBubble()) { burning = 0; return; }
        burning++; setRemainingFireTicks(Math.max(getRemainingFireTicks(), 60));
        if (burning % 4 == 0) { server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 3.5, getZ(), 8, 0.8, 1.8, 0.8, 0.02); server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 5, getZ(), 4, 0.7, 1.2, 0.7, 0.02); }
        if (burning % 25 == 1) playSound(SoundEvents.CAMPFIRE_CRACKLE, 4, 0.7F);
    }
    public boolean isBurning() { return burning > 0; }
    @Override public void heal(float amount) { if (burning > 0 && passive("dry_bark")) return; super.heal(amount); }
    /** Caught in the blast of his own spores. */
    void scorch(float damage) { invulnerableTime = 0; if (wetBark == 0) igniteForSeconds(8); hurt(damageSources().onFire(), damage); }

    // --- Breaking through to the target ---
    /** A quick swipe of one arm, then the other, without breaking his stride: what stands in the way gives as the claw goes through it. */
    static final byte CLEAR_EVENT = 91, CLEAR_LEFT_EVENT = 92;
    static final int CLEAR_AT = 4, CLEAR_EVERY = 8;
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (clearing > 0) { if (--clearing == 0) clear(server, target); return; }
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + CLEAR_EVERY; clearing = CLEAR_AT; clearSide = !clearSide;
        level().broadcastEntityEvent(this, clearSide ? CLEAR_EVENT : CLEAR_LEFT_EVENT); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
    }
    private void clear(ServerLevel server, LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 60) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) { if (drink(server, pos)) broken++; }   // the woods open before him, and close again later
            else if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        regrow();
        if (broken > 0) { Vec3 at = position().add(direction.scale(2)); server.sendParticles(SAP, at.x, at.y + 3, at.z, 20, 1, 1, 1, 0.1); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.4F, 0.5F); }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, damage);
        if (cast() == ARRIVE && castTicks() < OUT_OF_THE_GROUND) return false;   // untouchable while he climbs out
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        // His own skills, vines and the monsters he controls never hurt him.
        if (attacker == this || direct instanceof DryoskelVineEntity || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        if (level().isClientSide) return super.hurt(source, damage);
        boolean blow = attacker instanceof LivingEntity && direct == attacker && !source.is(DamageTypeTags.IS_PROJECTILE);
        if (sidesteps()) {
            if (direct instanceof Projectile projectile) { dodgeFrom(projectile.getDeltaMovement()); return false; }   // every projectile
            if (blow && !isSwinging() && random.nextDouble() < openEyes() * MELEE_DODGE) { dodgeFrom(null); return false; }   // a blow in ten for every open eye
        }
        if (source.is(DamageTypeTags.IS_FIRE) && passive("dry_bark")) { if (wetBark > 0) return false; damage = Math.max(damage * 2, raw("dry_wood")); }
        if (cast() == ROOTED) damage *= 1 - 0.15F * rootsLeft;
        int knot = blow ? knotStruck((LivingEntity) attacker) : -1; float before = getHealth();
        if (!super.hurt(source, damage)) return false;
        BossTargeting.revealAggressor(this, source);
        if (!isAlive()) return true;
        if (knot >= 0) shut(knot);
        if (cast() == ABSORB && castTicks < ABSORB_END && (absorbDamage += before - getHealth()) >= raw("absorption_break")) endCast();   // it hurt too much to go on drinking
        if (cast() == FALSE_TREES && attacker != null) leaves(level(), position());   // found out
        if (isDisguised() && cast() != FALSE_IN) { if (attacker != null && attacker.distanceToSqr(this) < 7 * 7) wake(attacker); else finish(0); }
        return true;
    }
    /** Supernatural Sense: within 32 blocks he feels his prey through leaves, trees and walls; further away he needs to see it. */
    @Override public boolean hasLineOfSight(Entity target) {
        return target.level() == level() && distanceToSqr(target) <= SENSE_RANGE * SENSE_RANGE || BossTargeting.canSee(this, target);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return !isCasting() && super.isPushable(); }
    @Override public boolean isPickable() { return !(cast() == ARRIVE && castTicks() < RISES) && super.isPickable(); }
    /** A zoglin's grunt and a warden's cry, both played very slow and deep; as a tree he keeps quiet. */
    @Nullable @Override protected SoundEvent getAmbientSound() { return isDisguised() ? null : SoundEvents.ZOGLIN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WARDEN_HURT; }
    @Override public float getVoicePitch() { return 0.42F + random.nextFloat() * 0.06F; }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.4F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the feet come down
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 20) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "dryoskel"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void die(DamageSource source) {
        if (!level().isClientSide) { endCast(); entityData.set(ATTACK, 0); entityData.set(DODGE, 0); dodgeTicks = 0; bossBar.setVisible(true); }
        super.die(source);
    }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (!level().isClientSide) regrow(); bossBar.removeAllPlayers(); super.remove(reason); }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    public int dodgeStarted = -100, landStarted = -100, clearStarted = -100;
    public boolean clearsLeft;
    final BossFall fall = new BossFall();
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private final float[] lids = new float[4], lidsO = new float[4];
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO, leafy, leafyO, crown, crownO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    /** How much he has burst into leaf with what he drank. */
    public float leafy(float partial) { return Mth.lerp(partial, leafyO, leafy); }
    /** How much of the crown of leaves he hides in has grown. */
    public float crown(float partial) { return Mth.lerp(partial, crownO, crown); }
    /** How far shut that knot is, from 0 to 1. */
    public float lid(int knot, float partial) { return Mth.lerp(partial, lidsO[knot], lids[knot]); }
    /** As a tree his eyes stay shut, and open for an instant now and then. */
    public boolean blinksOpen() { return !likeness && (cast() == TREE && castTicks() > 40 && (castTicks() + getId() * 13) % 110 < 9 || cast() == FALSE_TREES && castTicks() % 36 >= 14 && castTicks() % 36 < 22); }
    /** Client: a likeness of him, never put in the world, that a false tree is drawn as: it stands as he does, but it does not blink. */
    private boolean likeness;
    static DryoskelEntity likeness(Level level) {
        var him = UCDM.DRYOSKEL.get().create(level); if (him == null) return null;
        him.likeness = true; him.entityData.set(CAST, FALSE_TREES); him.crown = him.crownO = him.acting = him.actingO = 1; java.util.Arrays.fill(him.lids, 1); java.util.Arrays.fill(him.lidsO, 1); return him;
    }
    void follow(Entity tree) { setPos(tree.position()); xo = xOld = getX(); yo = yOld = getY(); zo = zOld = getZ(); tickCount = tree.tickCount; setYRot(tree.getYRot()); yRotO = yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = tree.getYRot(); castClock.tick(1); }
    private void animateSteps() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling; leafyO = leafy; crownO = crown;
        for (int i = 0; i < 4; i++) { lidsO[i] = lids[i]; lids[i] = Mth.approach(lids[i], isShut(i) || isDisguised() && !blinksOpen() ? 1 : 0, 0.34F); }
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo);
        boolean busy = acting() != null, grounded = onGround() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3) moved = 0;
        fall.track(getY(), busy || grounded);
        if (fall.strikes(grounded && (!busy || cast() == SWING_KICK))) landStarted = tickCount;
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, fall.seen() ? 1 : 0, 0.34F);
        leafy = Mth.approach(leafy, isOvercharged() ? 1 : 0, 0.05F); crown = Mth.approach(crown, isDisguised() ? 1 : 0, isDisguised() ? 0.045F : 0.3F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.17F : 0.22F) ? 1 : 0, 0.2F);
        float before = stride;
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && (!busy || attack() != 0) && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a foot of roots comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ROOTS_STEP, SoundSource.HOSTILE, 1.6F, 0.5F, false);
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.7F, 0.6F, false);
        }
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == BossFall.EVENT) fall.announce();
        else if (id == CLEAR_EVENT || id == CLEAR_LEFT_EVENT) { clearStarted = tickCount; clearsLeft = id == CLEAR_LEFT_EVENT; }
        else super.handleEntityEvent(id);
    }
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (distanceToSqr(x, y, z) > 64 || isDisguised()) moveTo(x, y, z, yaw, pitch);
        super.lerpTo(x, y, z, yaw, pitch, steps);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (castClock == null) return;   // still being built
        if (level().isClientSide && CAST.equals(key) && cast() != 0) castClock.start();
        if (level().isClientSide && ATTACK.equals(key) && attack() != 0) attackClock.start();
        if (DODGE.equals(key) && dodgeKind() != 0) dodgeStarted = tickCount;
    }
    private void clientTick() {
        animateSteps();
        if (cast() == ARRIVE && castTicks() < RISES) return;
        if (random.nextInt(isDisguised() ? 12 : 3) == 0) level().addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, getRandomX(0.8), getY() + 1 + random.nextDouble() * 5, getRandomZ(0.8), 0, 0, 0);
        if (isDisguised()) return;
        if (random.nextInt(5) == 0) { Vec3 claw = onWorld(random.nextBoolean() ? "garra_d" : "garra_e"); level().addParticle(SAP, claw.x, claw.y, claw.z, 0, -0.05, 0); }
        if (isOvercharged()) { level().addParticle(VENOM, getRandomX(1), getY() + random.nextDouble() * 7, getRandomZ(1), 0, 0.05, 0); if (random.nextInt(3) == 0) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), getRandomX(1), getY() + 6, getRandomZ(1), 0, 0, 0); }
        if (cast() == ABSORB && castTicks() > ABSORB_START && castTicks() < ABSORB_END) for (int i = 0; i < 4; i++) {   // the sap runs in along the roots
            double a = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 9; level().addParticle(ParticleTypes.COMPOSTER, getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r, 0, 0, 0);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown); tag.putInt("Overcharge", overchargeTicks); tag.putBoolean("Mazed", mazed);
        if (cast() == ARRIVE) tag.putInt("Arriving", castTicks);
        if (isSwinging() && swingLanding != null && cast() != SWING) { tag.putDouble("SwingX", swingLanding.x); tag.putDouble("SwingY", swingLanding.y); tag.putDouble("SwingZ", swingLanding.z); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); mazed = tag.getBoolean("Mazed");
        if (tag.getInt("Overcharge") > 0) { setOvercharged(true); overchargeTicks = tag.getInt("Overcharge"); }
        if (tag.contains("Arriving")) { entityData.set(CAST, ARRIVE); castTicks = tag.getInt("Arriving"); }
        if (tag.contains("SwingX")) { setPos(tag.getDouble("SwingX"), tag.getDouble("SwingY"), tag.getDouble("SwingZ")); setNoGravity(false); }
        if (tag.contains("EmergeX")) { setPos(tag.getDouble("EmergeX"), tag.getDouble("EmergeY"), tag.getDouble("EmergeZ")); setNoGravity(false); noPhysics = false; }   // from before his arrival was animated
    }
}
