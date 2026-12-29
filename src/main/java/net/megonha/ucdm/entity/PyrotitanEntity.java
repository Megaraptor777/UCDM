package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.PyrotitanEffectPayload;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Pyrotitan, the Elemental Guardian of Fire: a winged minotaur of red skin, black horns curled down and dragon wings, a
 * little taller than Mater Natura Gaia. He commands four fires (common, blue, green and black: each hotter, rarer and
 * deadlier than the last) and his skin takes the colour of the fire he burns. He fights in three phases: on the ground
 * with brute force (above 60% of his health), in the air (to 25%) and, at the end, both, with the black fire unleashed
 * and the Supernova. Everything he touches burns; heat (fire, lava, magma) heals him, he regenerates like Gaia, the air
 * around him boils water and melts ice, and he tears through any block but bedrock to reach his prey.
 *
 * <p>Every blow and skill has its own animation (Recursos/pyrotitan/animacoes.py), and acts where and when the model does: his
 * punches land as the fist arrives, the fire leaves his palms, the boulder follows his hands. ModelPaths knows where they are.
 */
public class PyrotitanEntity extends Monster implements Releases.Caster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.PYROTITAN, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.PYROTITAN_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAME = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GRABBING = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EXPOSED = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> COUNTDOWN = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    /** The blow under way (0: none), and how far a skill told in several animations has come (the drag and the dive). */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);

    public static final int FLAMETHROWER = 1, FIREBALLS = 2, PYRODAMA = 3, DRAG = 4, DIVE = 5, PISTON = 6, SEISMIC = 7, MOUNTAIN = 8, SUPERNOVA = 9, ROAR = 10,
            CHARGE = 11, GALE = 12, COLUMN = 13, CHAINS = 14,
            DAZED = 15,   // not a skill: what charging into obsidian leaves him
            ABILITY_COUNT = 16;
    public static final int FLAME_START = 20, FLAME_END = 80, FLAME_CAST = 90;
    public static final int FIREBALL_LAUNCH = 30, FIREBALL_GAP = 3, FIREBALL_CAST = 75;
    public static final int PYRODAMA_LAUNCH = 90, PYRODAMA_CAST = 110;
    public static final int DRAG_REACH = 50, DRAG_TICKS = 40, DRAG_LANDING = 40;
    /** How deep the prey's feet are pressed under the surface while dragged. */
    static final double DRAG_SINK = 0.15;
    /** The end of the drag: the fists come up with his prey for some ticks, then let go; and the whole animation. */
    static final int DRAG_FLING = 4, DRAG_THROW = 16;
    public static final int DIVE_MARK = 8, DIVE_AIM = 30, DIVE_FALL = 40, DIVE_LANDING = 23;
    public static final int PISTON_CHARGE = 20, PISTON_FLIGHT = 15, PISTON_CAST = 40;
    public static final int SEISMIC_SLAM = 15, SEISMIC_WAVE = 30, SEISMIC_CAST = 50;
    public static final int MOUNTAIN_RIP = 15, MOUNTAIN_THROW = 40, MOUNTAIN_CAST = 55;
    public static final int SUPERNOVA_BLAST = 160, SUPERNOVA_CAST = 175, EXPOSED_TICKS = 80;
    public static final int ROAR_CAST = 40;
    public static final int CHARGE_WIND = 24, CHARGE_RUN = 50, CHARGE_TOSS = 18, DAZED_CAST = 60;
    /** When, tossing his head, he lets go of whoever is on his horns. */
    static final int TOSS_LET_GO = 6;
    public static final int GALE_BEAT = 20, GALE_CAST = 37, ASH_TICKS = 200;
    /** The three heaves of his buried hands, each sending up a column under everyone {@link #GEYSER_WARNING} ticks later. */
    static final int[] COLUMN_PUMPS = {15, 27, 39};
    public static final int GEYSER_WARNING = 18, GEYSER_LIFE = 14, COLUMN_CAST = 65;
    public static final int CHAINS_THROW = 12, CHAINS_SLAM = 53, CHAINS_CAST = 70;
    private static final int[][] HEAVES = {{17, 24}, {26, 33}, {35, 42}};
    public static final double FLAME_RANGE = 80, FLAME_SPEED = 5;
    static final double SEISMIC_RADIUS = 28, CRATER_RADIUS = 15, CRATER_DEPTH = 7, AURA_RADIUS = 12, SUPERNOVA_RADIUS = 48,
            PYRODAMA_RADIUS = 18, PISTON_DISTANCE = 30, CHARGE_SPEED = 1.05, GALE_RADIUS = 26, COLUMN_RANGE = 48, GEYSER_RADIUS = 2.6, GEYSER_HEIGHT = 14, CHAINS_RANGE = 36;
    /** The mountain he throws: a ball of rock 10 blocks across (Lord Golem's boulder, at its largest, is 5.6), and how far around it crushes. */
    public static final double ROCK_RADIUS = 5;
    static final double BOULDER_RADIUS = 7;
    /** The renderer draws the model 3.5 times its size: 15.5 blocks to the top of his head. */
    public static final float SCALE = 3.5F;
    /** Model pixels to blocks. */
    static final double PX = SCALE / 16.0;
    private static final ModelPaths PATHS = new ModelPaths("pyrotitan");
    /** The blows: a hook with either fist, both fists brought down, the horns, and (in the air) both claws. */
    public static final int RIGHT_HOOK = 1, LEFT_HOOK = 2, SLAM = 3, HORNS = 4, CLAWS = 5;
    private static final String[] ATTACK_NAME = {null, "attack_hook", "attack_hook_m", "attack_slam", "attack_horns", "fly_claw"};
    private static final int[] ATTACK_LENGTH = {0, 22, 22, 25, 22, 18};
    static final int[] ATTACK_HIT = {0, 10, 10, 13, 11, 8};
    /** The four fires: common, blue, green and black, each hotter than the last. */
    public static final int COMMON = 0, BLUE = 1, GREEN = 2, BLACK = 3;
    public static final float[] MULTIPLIER = {1, 1.4F, 2.2F, 3.5F};
    public static final int[] COLOR = {0xFF7A1C, 0x5AB4FF, 0x5CFF6E, 0x8C3CDC};
    /** Chances of the blue, green and black fire at each stage of his health (above 75%, 50%, 25% and below). */
    static final float[][] CHANCES = {{0.15F, 0, 0}, {0.25F, 0.10F, 0}, {0.30F, 0.20F, 0.05F}, {0.30F, 0.30F, 0.15F}};
    static final DustParticleOptions[] DUST = {dust(COLOR[0]), dust(COLOR[1]), dust(COLOR[2]), dust(COLOR[3])};
    private static DustParticleOptions dust(int rgb) { return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), 2F); }

    private final BodyPart head = new BodyPart(this, 3.0F, 3.0F), chest = new BodyPart(this, 5.0F, 4.6F);
    private final BodyPart[] parts = {head, chest};
    private float flight, flightO;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    int globalCooldown = 40;
    private int castTicks, stageAt, attackTicks, lastAttack, meleeCooldown, lastHurtSound = -100, flashTicks, flyHold, exposedTicks, lastPhase,
            idleTicks, grabbedAt = -1, fireballCount, launched, punchTicks;
    private long nextBreak;
    private float supernovaDamage;
    private boolean vertical, impacted, landed, flung;
    private float dragYaw;
    private Vec3 aim, aim2, dragDirection, divePoint, punchDirection;
    private LivingEntity second, punched;
    private final List<LivingEntity> held = new ArrayList<>();
    private final List<Vec3> pinned = new ArrayList<>(), furrow = new ArrayList<>();
    private final List<PyrotitanProjectileEntity> ring = new ArrayList<>();
    private PyrotitanProjectileEntity boulder;
    private ScorchingSunEntity sun;
    private final Set<UUID> struck = new HashSet<>();
    /** The directions each palm's fire was sent in, newest first: it still flies that way far out, so the jets bend as he turns. */
    private final Deque<Vec3> rightJet = new ArrayDeque<>(), leftJet = new ArrayDeque<>();
    private Vec3 chargeDirection;
    private LivingEntity gored;
    private static final class Chained { final LivingEntity victim; Vec3 last; Chained(LivingEntity victim) { this.victim = victim; last = victim.position(); } }
    private final List<Chained> chained = new ArrayList<>();
    private record Geyser(Vec3 at, long due, int fire, Set<UUID> struck) { }
    private final List<Geyser> geysers = new ArrayList<>();
    private int emerging;

    public PyrotitanEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1800; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 6500).add(Attributes.ATTACK_DAMAGE, 550)
                .add(Attributes.ARMOR, 60).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(FLAME, COMMON); builder.define(FLYING, false); builder.define(GRABBING, false);
        builder.define(EXPOSED, false); builder.define(COUNTDOWN, 0); builder.define(ATTACK, 0); builder.define(STAGE, 0);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0 && !exposed() && !isFlying()) {
            @Override protected void checkAndPerformAttack(LivingEntity target) { if (meleeCooldown == 0 && withinReach(target, 0)) startAttack(target); }
        });
    }

    // --- State ---
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int castTicks() { return castTicks; }
    /** The fire he burns right now (COMMON to BLACK): his skin and every flame take its colour. */
    public int flame() { return entityData.get(FLAME); }
    public boolean isFlying() { return entityData.get(FLYING); }
    public boolean grabbing() { return entityData.get(GRABBING); }
    /** Whether his chest lies open after an interrupted Supernova (he takes double damage). */
    public boolean exposed() { return entityData.get(EXPOSED); }
    /** Seconds left before the Supernova, or 0. */
    public int countdown() { return entityData.get(COUNTDOWN); }
    /** The blow under way (0: none). */
    public int attack() { return entityData.get(ATTACK); }
    /** Client: 0 on the ground, 1 in the air, eased in between. */
    public float flightBlend(float partial) { return Mth.lerp(partial, flightO, flight); }
    /** 1 above 60% of his health (the ground), 2 to 25% (the air) and 3 below (both, and the Supernova). */
    public int phase() { float f = getHealth() / getMaxHealth(); return f > 0.6F ? 1 : f > 0.25F ? 2 : 3; }
    /** How far the magma veins have spread over his body: 0 (none) to 3, at 75%, 50% and 25% of his health. */
    public int veins() { float f = getHealth() / getMaxHealth(); return f > 0.75F ? 0 : f > 0.5F ? 1 : f > 0.25F ? 2 : 3; }
    /** The fire his skin rests in, by how hurt he is: common, then blue, green and black. */
    public int restingFlame() { return veins(); }
    float skill(String name) { return Config.PYROTITAN.skill(name); }
    /** A skill's damage in the fire he is burning. */
    float power(String name) { return skill(name) * MULTIPLIER[flame()]; }
    static float projectileDamage(String name, int flame) { return Config.PYROTITAN.skill(name) * MULTIPLIER[flame]; }

    /**
     * Picks a fire: the lower his health, the hotter the fires he has (blue above 75%, then green, then black) and the
     * likelier he burns them; against a stronger foe he reaches one stage further and twice as often.
     */
    public static int pickFlame(float healthFraction, boolean strongFoe, float roll) {
        int row = healthFraction > 0.75F ? 0 : healthFraction > 0.5F ? 1 : healthFraction > 0.25F ? 2 : 3;
        float scale = 1;
        if (strongFoe) { row = Math.min(3, row + 1); scale = 2; }
        float black = CHANCES[row][2] * scale, green = CHANCES[row][1] * scale, blue = CHANCES[row][0] * scale;
        if (roll < black) return BLACK;
        if (roll < black + green) return GREEN;
        if (roll < black + green + blue) return BLUE;
        return COMMON;
    }
    /** Another boss, anything with 300 health or more, or a player in 20 armour or more. */
    public static boolean strongFoe(LivingEntity foe) {
        return foe != null && (BossCategory.of(foe) != null || foe.getType().is(Tags.EntityTypes.BOSSES) || foe.getMaxHealth() >= 300
                || foe instanceof Player player && player.getArmorValue() >= 20);
    }
    void chooseFlame(LivingEntity foe) {
        int chosen = Config.PYROTITAN.passive("pyrokinesis") ? pickFlame(getHealth() / getMaxHealth(), strongFoe(foe), random.nextFloat()) : COMMON;
        entityData.set(FLAME, chosen);
    }

    boolean withinReach(LivingEntity target, double extra) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + extra).intersects(target.getBoundingBox());
    }
    /** Begins a blow: in the air his claws; on the ground a hook with the fist on his prey's side, both fists or the horns, never the same twice. */
    void startAttack(LivingEntity target) {
        int kind = CLAWS;
        if (!isFlying()) {
            Vec3 to = target.position().subtract(position());
            boolean right = to.dot(Vec3.directionFromRotation(0, yBodyRot + 90)) >= 0;
            do kind = switch (random.nextInt(4)) { case 0 -> SLAM; case 1 -> HORNS; default -> right ? RIGHT_HOOK : LEFT_HOOK; }; while (kind == lastAttack && kind >= SLAM);
        }
        startAttack(target, kind);
    }
    void startAttack(LivingEntity target, int kind) {
        if (attack() != 0) return;
        chooseFlame(target); flashTicks = ATTACK_LENGTH[kind];
        entityData.set(ATTACK, kind); lastAttack = kind; attackTicks = 0;
        getNavigation().stop();
        playSound(SoundEvents.RAVAGER_ROAR, 2, 0.5F);
    }
    private void tickAttack(LivingEntity target) {
        int kind = attack(), hit = ATTACK_HIT[kind];
        attackTicks++;
        boolean air = isFlying();
        if (!air) setDeltaMovement(0, getDeltaMovement().y, 0);
        if (target != null && attackTicks < hit) faceTarget(target.position());
        if (attackTicks == hit - 3) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4F);
        if (attackTicks == hit) land(kind, target);
        if (attackTicks < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; meleeCooldown = 2;
    }
    /** The blow arrives: his prey, if it is still within reach, and whoever else is where the fists, the horns or the claws are. */
    private void land(int kind, LivingEntity target) {
        Vec3 at = switch (kind) {
            case RIGHT_HOOK -> on("punho_d"); case LEFT_HOOK -> on("punho_e"); case HORNS -> on("chifres");
            default -> on("punho_d").add(on("punho_e")).scale(0.5);
        };
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.45F);
        Set<LivingEntity> victims = new java.util.LinkedHashSet<>();
        if (target != null && withinReach(target, 1)) victims.add(target);
        victims.addAll(level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.5, 3.5, 2.5), e -> BossTargeting.validVictim(this, e)));
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        for (LivingEntity victim : victims) if (doHurtTarget(victim) && victim.isAlive() && BossCategory.of(victim) == null) switch (kind) {
            case RIGHT_HOOK, LEFT_HOOK -> launch(victim, Vec3.directionFromRotation(0, yBodyRot + (kind == RIGHT_HOOK ? -50 : 50)).scale(0.9).add(0, 0.3, 0));
            case HORNS -> launch(victim, ahead.scale(0.4).add(0, 1.0, 0));
            case CLAWS -> launch(victim, ahead.scale(0.6).add(0, -0.3, 0));
            default -> { }
        }
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(DUST[flame()], at.x, at.y, at.z, 14, 0.8, 0.8, 0.8, 0.1);
        if (kind == CLAWS || kind <= LEFT_HOOK) server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 4, 1.2, 0.8, 1.2, 0);
        if (kind == SLAM) {
            BlockState ground = server.getBlockState(BlockPos.containing(at.x, getY() - 0.5, at.z));
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.2, at.z, 60, 1.6, 0.2, 1.6, 0.3);
            PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 32, new PyrotitanShakePayload(at, 16, 0.4F, 8));
            playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F);
        }
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        victim.invulnerableTime = 0;
        boolean hit = victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * MULTIPLIER[flame()]);
        if (hit) touch(victim, 5);
        return hit;
    }
    /** Incandescent Touch: whatever he hits is set alight. */
    void touch(LivingEntity victim, int seconds) {
        if (Config.PYROTITAN.passive("incandescent_touch")) victim.igniteForSeconds(seconds);
        if (level() instanceof ServerLevel server) server.sendParticles(DUST[flame()], victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
    }
    /** His Seismic Hammer, for the echo of light Monochromatic calls. */
    void echoSlam() { entityData.set(CAST, SEISMIC); }

    // --- Where the model is ---
    /** The animation that moves his whole body, or null when none does: the name the renderer plays it by. */
    @javax.annotation.Nullable public String acting() {
        if (exposed()) return "exposed";
        if (attack() != 0) return ATTACK_NAME[attack()];
        int stage = entityData.get(STAGE);
        return switch (cast()) {
            case FLAMETHROWER -> isFlying() ? "fly_flame" : "skill_flame";
            case FIREBALLS -> isFlying() ? "fly_fireballs" : "skill_fireballs";
            case PYRODAMA -> "skill_pyrodama";
            case DRAG -> stage == 0 ? "drag_rush" : stage == 1 ? "drag" : "drag_throw";
            case DIVE -> stage == 1 ? "dive_land" : actingSince(CAST) < DIVE_AIM ? "dive_rise" : "dive_fall";
            case PISTON -> "skill_piston"; case SEISMIC -> "skill_seismic"; case MOUNTAIN -> "skill_mountain";
            case SUPERNOVA -> "skill_supernova"; case ROAR -> "skill_roar";
            case CHARGE -> stage == 0 ? "charge_wind" : stage == 1 ? "charge" : "charge_toss"; case DAZED -> "dazed";
            case GALE -> isFlying() ? "fly_gale" : "skill_gale"; case COLUMN -> "skill_column"; case CHAINS -> "skill_chains";
            default -> null;
        };
    }
    /** Client: when each of those began, in ticks of his own life. */
    private int castStarted = -100, attackStarted = -100, stageStarted = -100, exposedStarted = -100;
    private int actingSince(EntityDataAccessor<?> what) {
        boolean client = level().isClientSide;
        if (what == EXPOSED) return client ? tickCount - exposedStarted : EXPOSED_TICKS - exposedTicks;
        if (what == ATTACK) return client ? tickCount - attackStarted : attackTicks;
        if (what == STAGE) return client ? tickCount - stageStarted : castTicks - stageAt;
        return client ? tickCount - castStarted : castTicks;
    }
    /** How far into {@code animation}, one from {@link #acting()}, he is, in ticks. */
    public int actingTicks(String animation) {
        return switch (animation) {
            case "exposed" -> actingSince(EXPOSED);
            case "drag", "drag_throw", "dive_land", "charge", "charge_toss" -> actingSince(STAGE);
            case "dive_fall" -> actingSince(CAST) - DIVE_AIM;
            default -> animation.startsWith("attack") || animation.equals("fly_claw") ? actingSince(ATTACK) : actingSince(CAST);
        };
    }
    private void stage(int stage) { entityData.set(STAGE, stage); stageAt = castTicks; }
    /** Where a point of the model is this tick: blocks to his right, up and ahead. */
    private Vec3 onModel(String point) {
        String animation = acting();
        return animation != null ? PATHS.at(animation, point, actingTicks(animation)) : PATHS.at(isFlying() ? "fly_idle" : "idle", point, tickCount);
    }
    /** The same, in the world. */
    Vec3 on(String point) { Vec3 p = onModel(point); return local(p.x, p.y, p.z); }
    @Override public void aiStep() {
        super.aiStep();
        Vec3 h = onModel("cabeca"), c = onModel("peito");
        head.place(h.x, Math.max(0, h.y - head.getBbHeight() / 2), h.z); chest.place(c.x, Math.max(0, c.y - chest.getBbHeight() / 2), c.z - 1);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
        if (STAGE.equals(key)) stageStarted = tickCount;
        if (EXPOSED.equals(key) && exposed()) exposedStarted = tickCount;
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** Before a palm, wherever the animation has it. */
    public Vec3 hand(boolean right) { return on(right ? "palma_d" : "palma_e"); }
    Vec3 core() { return on("peito"); }
    /** The ring the fireballs kindle in, upright behind his head. */
    Vec3 ringCenter() { return local(0, 72 * PX, -14 * PX); }
    /** A sphere of that radius resting on both his palms, raised over his head. */
    Vec3 aboveHands(double radius) {
        Vec3 right = hand(true), left = hand(false);
        double half = right.distanceTo(left) / 2;
        return right.add(left).scale(0.5).add(0, 0.3 + Math.sqrt(Math.max(0, radius * radius - half * half)), 0);
    }
    /** The mountain in his hands: resting on both palms, on the far side from his chest (in the ground, then ahead, then overhead). */
    Vec3 inHands() {
        Vec3 right = hand(true), left = hand(false), middle = right.add(left).scale(0.5);
        double half = right.distanceTo(left) / 2, radius = ROCK_RADIUS - 0.5;
        return middle.add(middle.subtract(on("peito").subtract(0, 1.5, 0)).normalize().scale(0.3 + Math.sqrt(Math.max(0, radius * radius - half * half))));
    }

    // --- Main loop ---
    @Override public void tick() {
        boolean flying = isFlying();
        if (!level().isClientSide) setNoGravity(flying || noPhysics);
        if (isCasting() && !flying && cast() != DRAG) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        flightO = flight; flight = Mth.approach(flight, flying ? 1 : 0, 0.08F);
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (flying || noPhysics) { setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
        bossBar.setName(countdown() > 0 ? Component.translatable("boss.ucdm.pyrotitan.supernova", getDisplayName(), countdown()) : getDisplayName());
        bossBar.setColor(countdown() > 0 ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.RED);
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.PYROTITAN.regeneration());
        if (tickCount % 20 == 0 && Config.PYROTITAN.passive("heat_absorption") && drinkHeat(server)) absorbHeat(server);
        if (!geysers.isEmpty()) tickGeysers(server);
        if (emerging > 0) { emerge(server); return; }
        if (tickCount % 20 == 10 && Config.PYROTITAN.passive("thermal_aura")) thermalAura(server);
        if (flashTicks > 0) flashTicks--;
        if (!isCasting() && flashTicks == 0 && flame() != restingFlame()) entityData.set(FLAME, restingFlame());
        if (exposedTicks > 0) {   // on his knees, his chest open: he can do nothing until he is up again
            if (--exposedTicks == 0) entityData.set(EXPOSED, false);
            else { setFlying(false); getNavigation().stop(); setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0); return; }
        }
        if (meleeCooldown > 0) meleeCooldown--;
        if (flyHold > 0) flyHold--;
        if (flying && tickCount % 24 == 0) playSound(UCDM.PYROTITAN_WINGS.get(), 4, 0.9F + random.nextFloat() * 0.1F);
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        int phase = phase();
        if (lastPhase == 0) lastPhase = phase;
        if (attack() != 0) {
            tickAttack(target);
            if (isFlying() && target != null && !withinReach(target, 0)) flyToward(server, target.position().add(0, 1, 0), 0.5);
            return;
        }
        if (isCasting()) { tickCast(server, target); return; }
        if (phase > lastPhase && !isNoAi()) { lastPhase = phase; begin(ROAR, 0); return; }
        if (target == null || !BossTargeting.validVictim(this, target)) { if (!isNoAi()) prowl(server); return; }
        idleTicks = 0;
        if (isNoAi()) return;
        if (tickCount % 20 == 0) chooseMode(target, phase);
        if (isFlying()) {
            faceTarget(target.position());
            if (!withinReach(target, 0)) flyToward(server, target.position().add(0, 1, 0), 0.65);
            if (meleeCooldown == 0 && withinReach(target, 0)) startAttack(target);
        } else breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        chooseAbility(target, phase);
    }
    private void clientTick() {
        if (cast() != 0) castTicks++; else castTicks = 0;
        gaitTick();
        // Smoke from the nostrils, embers from the shoulders and the tuft of the tail, hotter as he weakens.
        int color = flame();
        if (random.nextInt(6) == 0) { Vec3 nose = on("boca").add(0, 0.5, 0); level().addParticle(ParticleTypes.SMOKE, nose.x, nose.y, nose.z, 0, 0.05, 0); }
        if (random.nextInt(4 - Math.min(3, veins())) == 0)
            level().addParticle(color == COMMON ? ParticleTypes.FLAME : DUST[color], getRandomX(0.5), getY() + getBbHeight() * (0.4 + random.nextDouble() * 0.5), getRandomZ(0.5), 0, 0.04, 0);
        if (exposed() && random.nextInt(2) == 0) { Vec3 c = core(); level().addParticle(ParticleTypes.LAVA, c.x, c.y, c.z, 0, 0, 0); }
        if (cast() == CHARGE && entityData.get(STAGE) == 0 && random.nextBoolean()) { Vec3 nose = on("boca").add(0, 0.4, 0), out = Vec3.directionFromRotation(20, yBodyRot).scale(0.15); level().addParticle(ParticleTypes.LARGE_SMOKE, nose.x, nose.y, nose.z, out.x, out.y, out.z); }
        if (cast() == CHAINS && castTicks < CHAINS_SLAM || cast() == COLUMN && castTicks < COLUMN_PUMPS[0]) for (String fist : new String[]{"punho_d", "punho_e"}) { Vec3 h = on(fist); level().addParticle(color == COMMON ? ParticleTypes.FLAME : DUST[color], h.x + random.nextGaussian() * 0.4, h.y + random.nextGaussian() * 0.4, h.z + random.nextGaussian() * 0.4, 0, 0.04, 0); }
        if (cast() == PISTON && castTicks < PISTON_CHARGE) { Vec3 h = on("punho_d"); level().addParticle(ParticleTypes.FLAME, h.x, h.y, h.z, random.nextGaussian() * 0.05, 0.05, random.nextGaussian() * 0.05); }
    }

    // --- Client: what the renderer needs to keep the hooves where the ground is and to pass from one animation to the next ---
    /** Blocks one turn of each gait covers, so the hooves on the ground do not slide. */
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, soar, soarO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** 0 standing, 1 on the move. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** In the air: 0 hovering, 1 flying ahead. */
    public float soar(float partial) { return Mth.lerp(partial, soarO, soar); }
    /** The animation he plays (null: standing, walking or flying) and the one it follows, fading out since {@link #turnedAt}. */
    @javax.annotation.Nullable public String shown, faded;
    public int turnedAt = -100, fadedTicks;
    private void gaitTick() {
        strideO = stride; gaitO = gait; paceO = pace; soarO = soar;
        double dx = getX() - xo, dz = getZ() - zo;
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        boolean busy = acting() != null, air = isFlying();
        if (moved > 3 || busy) moved = 0;
        soar = Mth.approach(soar, air && moved > 0.25F ? 1 : 0, 0.12F);
        pace = Mth.approach(pace, air ? 0 : Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.16F : 0.22F) ? 1 : 0, 0.2F);
        float before = stride;
        if (!air) stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (onGround() && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a hoof comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, net.minecraft.sounds.SoundSource.HOSTILE, 2.2F, 0.5F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 10; i++)
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(0.6), getY() + 0.1, getRandomZ(0.6), 0, 0.15, 0);
        }
        String now = acting();
        if (!java.util.Objects.equals(now, shown)) { faded = shown; fadedTicks = shownTicks; shown = now; turnedAt = tickCount; }
        shownTicks = now == null ? 0 : actingTicks(now);
    }
    private int shownTicks;
    /** How much of him {@link #shown} moves by now (the rest is still {@link #faded}'s). */
    public float turned(float partial) { return Mth.clamp((tickCount + partial - turnedAt) / 4, 0, 1); }

    // --- Ground or air ---
    /** The ground in the first phase (unless his prey is out of reach above him), the air in the second, both in the third. */
    private void chooseMode(LivingEntity target, int phase) {
        boolean out = target.getY() - getY() > 8 || target.isFallFlying();
        boolean air = switch (phase) { case 1 -> out; case 2 -> true; default -> out || (tickCount / 300) % 2 == 1; };
        if (flyHold > 0) air = true;
        setFlying(air);
    }
    void setFlying(boolean flying) {
        if (flying == isFlying()) return;
        entityData.set(FLYING, flying); getNavigation().stop();
        if (flying) { playSound(UCDM.PYROTITAN_WINGS.get(), 5, 0.8F); setDeltaMovement(0, 0.6, 0); hurtMarked = true; }
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        setXRot(Mth.clamp((float) -Math.toDegrees(Math.atan2(point.y + 1 - getEyeY(), direction.horizontalDistance())), -50, 50));
    }
    void flyToward(ServerLevel server, Vec3 destination, double speed) {
        Vec3 difference = destination.subtract(position());
        if (difference.lengthSqr() < 0.01) return;
        flyStep(server, difference.normalize().scale(Math.min(speed, difference.length())), true);
    }
    /** One step of flight; if a block is in the way he smashes through it (never bedrock or unbreakable blocks). */
    boolean flyStep(ServerLevel server, Vec3 motion, boolean smash) {
        if (getY() + motion.y < server.getMinBuildHeight() + 1 || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) motion = new Vec3(motion.x, 0, motion.z);
        AABB swept = getBoundingBox().expandTowards(motion).deflate(1.0E-5);
        if (!server.noCollision(this, swept)) { if (!smash) return false; carve(server, swept, 160, false); }
        Vec3 start = position();
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        return position().distanceToSqr(start) > 1.0E-6;
    }
    /** Every breakable block (no inventories, no bedrock) in the box is gone; returns how many. */
    int carve(ServerLevel server, AABB box, int budget, boolean fire) {
        int gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (gone >= budget) break;
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (gone % 9 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
            if (fire && random.nextInt(6) == 0 && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
            gone++;
        }
        return gone;
    }
    private void prowl(ServerLevel server) {
        if (isFlying() && phase() == 1) setFlying(false);
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0 || isFlying()) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 10 + random.nextDouble() * 14;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        Vec3 landing = BossMovement.nearbyLanding(server, this, goal); if (landing != null) goal = landing;
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Passives ---
    /**
     * He drinks the heat of what he touches, and it goes cold: the lava around and under his hooves sets into obsidian, magma
     * into blackstone, and fire goes out; so a place has only so much to heal him with. Lava that only runs (his own trail
     * too) goes out without feeding him. Returns whether he drank any.
     */
    boolean drinkHeat(ServerLevel server) {
        AABB body = getBoundingBox().deflate(0.01), touch = body.inflate(0.11);
        boolean drank = isOnFire();
        clearFire();
        int feet = Mth.floor(body.minY), cooled = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(touch.minX, body.minY - 1, touch.minZ), BlockPos.containing(touch.maxX, touch.maxY, touch.maxZ))) {
            BlockState state = server.getBlockState(pos), cold = Blocks.AIR.defaultBlockState();
            boolean lava = state.is(Blocks.LAVA), source = lava && state.getFluidState().isSource(), fire = state.getBlock() instanceof BaseFireBlock;
            if (state.is(Blocks.MAGMA_BLOCK)) { if (pos.getY() < Mth.floor(touch.minY)) continue; cold = Blocks.BLACKSTONE.defaultBlockState(); }
            else if (lava && !new AABB(pos).intersects(body)) {
                if (pos.getY() > feet) continue;   // what stands higher runs down to him by itself
                cold = (source ? Blocks.OBSIDIAN : Blocks.BASALT).defaultBlockState();
            } else if (!lava && !fire || fire && pos.getY() < feet) continue;
            server.setBlockAndUpdate(pos, cold); cooled++;
            if (!lava || source) drank = true;
            if (cooled % 3 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.02);
            if (cooled % 2 == 0 && (!lava || source)) {
                Vec3 way = core().subtract(Vec3.atCenterOf(pos)).normalize();
                server.sendParticles(ParticleTypes.FLAME, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, way.x, way.y, way.z, 0.35);
            }
        }
        if (cooled > 0) playSound(SoundEvents.LAVA_EXTINGUISH, 2, 0.5F);
        return drank;
    }
    /** Heat Absorption: any fire, lava or magma he drinks heals him 4% of his health (once a second). */
    void absorbHeat(ServerLevel server) {
        heal(getMaxHealth() * 0.04F);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY() + getBbHeight() * 0.4, getZ(), 16, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.03);
    }
    /**
     * Thermal Aura (once a second): within 12 blocks the water boils away, ice and snow melt away, and every creature
     * burns (40 damage, ignoring invulnerability) and catches fire. Returns how many blocks it changed.
     */
    int thermalAura(ServerLevel server) {
        Vec3 center = position().add(0, Math.min(6, getBbHeight() / 2), 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(AURA_RADIUS + 2),
                e -> BossTargeting.validVictim(this, e) && e.getBoundingBox().getCenter().distanceTo(center) <= AURA_RADIUS + e.getBbWidth() / 2)) {
            victim.invulnerableTime = 0;
            if (PrimordialEnergy.hurt(victim, damageSources().onFire(), skill("thermal_aura"), Release.FIRE)) victim.igniteForSeconds(4);
        }
        BlockPos middle = BlockPos.containing(center);
        int r = (int) AURA_RADIUS, changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (changed >= 400) break;
            if (pos.distToCenterSqr(center) > AURA_RADIUS * AURA_RADIUS || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos), next = boiled(state);
            if (next == null) continue;
            server.setBlockAndUpdate(pos, next); changed++;
            if (changed % 3 == 0) server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
        }
        if (changed > 0) playSound(SoundEvents.FIRE_EXTINGUISH, 1.5F, 0.7F);
        return changed;
    }
    /** What the heat makes of a block: water boils away, ice and snow melt away; null if it stays. */
    static BlockState boiled(BlockState state) {
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) return state.setValue(BlockStateProperties.WATERLOGGED, false);
        if (state.getFluidState().is(FluidTags.WATER) && (state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN) || state.canBeReplaced())) return Blocks.AIR.defaultBlockState();
        if (state.is(BlockTags.ICE) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) return Blocks.AIR.defaultBlockState();
        return null;
    }

    // --- Ability selection ---
    private void chooseAbility(LivingEntity target, int phase) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), air = isFlying();
        if (phase == 3 && ready(SUPERNOVA) && random.nextFloat() < 0.12F) begin(SUPERNOVA, 1200);
        else if (phase >= 2 && distance >= 12 && ready(PYRODAMA) && random.nextFloat() < 0.15F) begin(PYRODAMA, 900);
        else if (phase >= 2 && air && distance <= 64 && ready(DIVE) && random.nextFloat() < 0.25F) begin(DIVE, 500);
        else if (!air && distance <= getBbWidth() / 2 + 8 && ready(PISTON) && random.nextFloat() < 0.4F) begin(PISTON, 160);
        else if (!air && onGround() && distance <= SEISMIC_RADIUS - 4 && target.onGround() && ready(SEISMIC) && random.nextFloat() < 0.3F) begin(SEISMIC, 240);
        else if (!air && onGround() && distance >= 10 && distance <= 64 && ready(MOUNTAIN) && random.nextFloat() < 0.25F) begin(MOUNTAIN, 360);
        else if (!air && onGround() && distance >= 12 && distance <= 52 && Math.abs(target.getY() - getY()) < 6 && ready(CHARGE) && random.nextFloat() < 0.25F) begin(CHARGE, 320);
        else if (!air && onGround() && visible && distance >= 9 && distance <= CHAINS_RANGE - 2 && ready(CHAINS) && random.nextFloat() < 0.22F) begin(CHAINS, 380);
        else if (!air && onGround() && distance <= COLUMN_RANGE - 6 && ready(COLUMN) && random.nextFloat() < 0.2F) begin(COLUMN, 360);
        else if (phase >= 2 && distance <= GALE_RADIUS - 4 && ready(GALE) && random.nextFloat() < 0.2F) begin(GALE, 640);
        else if (distance <= 32 && ready(DRAG) && random.nextFloat() < 0.2F) begin(DRAG, 400);
        else if (visible && distance <= FLAME_RANGE - 8 && ready(FLAMETHROWER) && random.nextFloat() < 0.3F) begin(FLAMETHROWER, 220);
        else if (visible && distance >= 6 && distance <= 80 && ready(FIREBALLS) && random.nextFloat() < 0.3F) begin(FIREBALLS, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown; stage(0); flung = false;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        aim = aim2 = null; second = null; struck.clear(); held.clear(); grabbedAt = -1; impacted = false; launched = 0; supernovaDamage = 0;
        rightJet.clear(); leftJet.clear(); chained.clear(); gored = null; chargeDirection = null;
        LivingEntity target = getTarget();
        if (ability != ROAR && ability != DAZED) chooseFlame(target);
        switch (ability) {
            case FLAMETHROWER -> playSound(UCDM.SAUROPHAGANAX_FLAMETHROWER.get(), 5, 0.8F);
            case FIREBALLS -> { fireballCount = 7 + random.nextInt(6); playSound(UCDM.PYROTITAN_ROAR.get(), 5, 1.1F); }
            case PYRODAMA -> { setFlying(true); playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 0.7F); }
            case DIVE -> { setFlying(true); playSound(UCDM.PYROTITAN_ROAR.get(), 6, 0.9F); }
            case SUPERNOVA -> { setFlying(true); entityData.set(COUNTDOWN, SUPERNOVA_BLAST / 20); playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.5F); }
            case ROAR -> { playSound(UCDM.PYROTITAN_ROAR.get(), 8, 0.8F); flyHold = phase() >= 2 ? 200 : 0; }
            case PISTON -> playSound(SoundEvents.BLAZE_AMBIENT, 4, 0.5F);
            case MOUNTAIN, SEISMIC, COLUMN -> playSound(UCDM.PYROTITAN_ROAR.get(), 4, 1.2F);
            case CHARGE -> playSound(SoundEvents.RAVAGER_ROAR, 5, 0.5F);
            case DAZED -> playSound(SoundEvents.RAVAGER_STUNNED, 5, 0.6F);
            case GALE -> playSound(UCDM.PYROTITAN_WINGS.get(), 6, 0.6F);
            case CHAINS -> { playSound(SoundEvents.CHAIN_PLACE, 5, 0.5F); playSound(UCDM.PYROTITAN_ROAR.get(), 4, 1.1F); }
            default -> { }
        }
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case FLAMETHROWER -> tickFlame(server, target);
            case FIREBALLS -> tickFireballs(server, target);
            case PYRODAMA -> tickPyrodama(server, target);
            case DRAG -> tickDrag(server, target);
            case DIVE -> tickDive(server, target);
            case PISTON -> tickPiston(server, target);
            case SEISMIC -> tickSeismic(server, target);
            case MOUNTAIN -> tickMountain(server, target);
            case SUPERNOVA -> tickSupernova(server);
            case ROAR -> tickRoar(server);
            case CHARGE -> tickCharge(server, target);
            case DAZED -> tickDazed(server);
            case GALE -> tickGale(server, target);
            case COLUMN -> tickColumn(server, target);
            case CHAINS -> tickChains(server, target);
            default -> endCast();
        }
    }
    void endCast() {
        if (!held.isEmpty()) release();
        entityData.set(CAST, 0); entityData.set(COUNTDOWN, 0); globalCooldown = 16; aim = aim2 = null; second = null; punched = null;
        noPhysics = false; chained.clear(); gored = null;
        for (var ball : ring) if (ball.isHeld()) ball.discard();
        ring.clear();
        if (boulder != null && boulder.isHeld()) boulder.discard();
        boulder = null;
        if (sun != null && sun.isHeld()) sun.discard();
        sun = null;
    }

    // --- Lança-chamas ---
    /**
     * Both arms thrust out and a cone of fire pours from each hand, each after its own prey (two at most), for 3 s:
     * 25 damage per tick per jet (ignoring invulnerability), carbonizing whoever it touches and the ground it washes. The fire
     * takes its time to get there, so the jets bend as he turns, and it spreads over whatever wall stops it.
     */
    private void tickFlame(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (second == null || !second.isAlive() || !BossTargeting.validVictim(this, second)) second = secondPrey(server, target, 24);
        LivingEntity other = second != null ? second : target;
        aim = aim == null ? target.position().add(0, target.getBbHeight() * 0.4, 0) : aim.lerp(target.position().add(0, target.getBbHeight() * 0.4, 0), 0.12);
        aim2 = aim2 == null ? other.position().add(0, other.getBbHeight() * 0.4, 0) : aim2.lerp(other.position().add(0, other.getBbHeight() * 0.4, 0), 0.12);
        faceTarget(aim.add(aim2).scale(0.5));
        if (castTicks < FLAME_START) {   // the fire gathers in his palms
            for (boolean right : new boolean[]{true, false}) { Vec3 h = hand(right); server.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 4, 0.4, 0.4, 0.4, 0.02); }
            return;
        }
        if (castTicks <= FLAME_END) {
            jet(server, hand(true), aim, true);
            jet(server, hand(false), aim2, false);
        }
        if (castTicks >= FLAME_CAST) endCast();
    }
    /** The nearest other prey within reach of the first, for a second jet, a second grab and so on. */
    LivingEntity secondPrey(ServerLevel server, LivingEntity first, double range) {
        LivingEntity best = null; double bestDistance = range * range;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(range), e -> e != first && BossTargeting.validVictim(this, e))) {
            double d = candidate.distanceToSqr(first);
            if (d < bestDistance) { bestDistance = d; best = candidate; }
        }
        return best;
    }
    /** The cone's radius at a distance from the palm: half a block there, widening to 5 blocks far out. */
    public static double flameRadius(double along) { return Math.min(5, 0.6 + along * 0.15); }
    Vec3 jet(ServerLevel server, Vec3 from, Vec3 toward, boolean right) {
        Vec3 direction = toward.subtract(from).normalize(), far = from.add(direction.scale(FLAME_RANGE));
        BlockHitResult block = server.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        double length = from.distanceTo(end);
        Deque<Vec3> sent = right ? rightJet : leftJet;
        sent.addFirst(direction);
        while (sent.size() > FLAME_RANGE / FLAME_SPEED + 2) sent.removeLast();
        double front = sent.size() * FLAME_SPEED;   // how far the fire has got
        effect(server, PyrotitanEffectPayload.JET, right ? ElectroniteArcPayload.PYRO_RIGHT_HAND : ElectroniteArcPayload.PYRO_LEFT_HAND, -1, flame(), from, end, 0, (int) (FLAME_RANGE / FLAME_SPEED) + 1);
        for (int i = 0; i < 10; i++) {
            double along = random.nextDouble() * Math.min(length, front), spread = flameRadius(along) * 0.5;
            Vec3 way = fired(sent, along), p = from.add(way.scale(along)).add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread);
            server.sendParticles(flame() == COMMON ? ParticleTypes.FLAME : DUST[flame()], p.x, p.y, p.z, 0, way.x, way.y, way.z, 0.6 + random.nextDouble() * 0.5);
        }
        boolean washes = block.getType() == HitResult.Type.BLOCK && length <= front;
        Vec3 splash = end.subtract(direction.scale(0.6));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(FLAME_RANGE + 5), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double away = offset.length(), size = Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2;
            Vec3 way = fired(sent, away);
            double along = offset.dot(way);
            boolean burnt = away <= Math.min(FLAME_RANGE, front) + size && along >= 0 && offset.subtract(way.scale(along)).length() <= flameRadius(along) + size && !LightAreaEffects.sheltered(server, from, victim);
            // Against a wall it blossoms: whoever is beside the spot it washes burns too, unless something covers them from it.
            if (!burnt && !(washes && center.distanceTo(end) <= flameRadius(length) * 1.6 + size && !LightAreaEffects.sheltered(server, splash, victim))) continue;
            if (Jets.fireStopped(victim, from)) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(SaurophaganaxEntity.flame(this), power("flamethrower"))) { SaurophaganaxEntity.carbonize(victim); touch(victim, 8); }
        }
        if (block.getType() == HitResult.Type.BLOCK && castTicks % 2 == 0) scorch(server, block.getLocation(), flameRadius(length));
        return end;
    }
    /** Where the fire now that far from the palm was sent. */
    private static Vec3 fired(Deque<Vec3> sent, double along) {
        int ago = Math.min(sent.size() - 1, (int) (along / FLAME_SPEED));
        for (Vec3 way : sent) if (ago-- == 0) return way;
        return sent.getLast();
    }
    private void effect(ServerLevel server, int kind, int anchor, int target, int fire, Vec3 from, Vec3 to, double size, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, from.x, from.y, from.z, 192, new PyrotitanEffectPayload(kind, getId(), anchor, target, fire, from, to, (float) size, ticks));
    }
    /** The ground the fire washes over is carbonized (as by Royal Saurophaganax's fire). */
    int scorch(ServerLevel server, Vec3 center, double radius) {
        BlockPos middle = BlockPos.containing(center);
        int r = Mth.ceil(radius), changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (changed >= 40 || pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos) || random.nextFloat() < 0.35F) continue;
            BlockState burnt = SaurophaganaxEntity.carbonized(server, pos, server.getBlockState(pos));
            if (burnt == null) continue;
            server.setBlockAndUpdate(pos, burnt); changed++;
            BlockPos above = pos.above();
            if (server.getBlockState(above).isAir() && random.nextInt(3) == 0 && BaseFireBlock.canBePlacedAt(server, above, Direction.UP) && !Jets.shelters(server, above, getEyePosition())) server.setBlockAndUpdate(above, BaseFireBlock.getState(server, above));
        }
        return changed;
    }

    // --- Bolas de Fogo ---
    /**
     * 7 to 12 fireballs kindle one by one in an upright ring behind his head; then he hurls them at his prey one after
     * another, each a little off: 75 damage on impact, and each explodes.
     */
    private void tickFireballs(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        double spin = castTicks * 0.05;
        if (castTicks < FIREBALL_LAUNCH) {
            int due = Math.min(fireballCount, 1 + castTicks * fireballCount / FIREBALL_LAUNCH);
            while (ring.size() < due) {
                var ball = UCDM.PYROTITAN_PROJECTILE.get().create(server);
                if (ball == null) break;
                ball.setup(this, PyrotitanProjectileEntity.FIREBALL, flame(), Vec3.ZERO, true);
                Vec3 at = ringPoint(ring.size(), spin); ball.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(ball); ring.add(ball);
                server.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.05);
                playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
            }
        }
        for (int i = 0; i < ring.size(); i++) { var ball = ring.get(i); if (ball.isHeld()) ball.holdAt(ringPoint(i, spin)); }
        int since = castTicks - FIREBALL_LAUNCH;
        if (since >= 0 && since % FIREBALL_GAP == 0 && launched < ring.size()) {
            var ball = ring.get(launched++);
            if (target != null && target.isAlive() && !ball.isRemoved()) {
                Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
                Vec3 direction = to.subtract(ball.position()).normalize().add(random.nextGaussian() * 0.07, random.nextGaussian() * 0.05, random.nextGaussian() * 0.07).normalize();
                ball.launch(direction.scale(1.8));
                playSound(UCDM.SAUROPHAGANAX_SPIT.get(), 4, 0.7F + random.nextFloat() * 0.2F);
            } else ball.discard();
        }
        if (launched >= fireballCount && since > FIREBALL_GAP * 2 || castTicks >= FIREBALL_LAUNCH + 12 * FIREBALL_GAP + 20) endCast();
    }
    /** The i-th place of the ring: a circle of 5 blocks, upright and facing his prey, turning slowly. */
    Vec3 ringPoint(int index, double spin) {
        double angle = spin + index * Math.PI * 2 / Math.max(1, fireballCount);
        Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return ringCenter().add(side.scale(Math.cos(angle) * 5)).add(0, Math.sin(angle) * 5, 0);
    }

    // --- Pyrodama ---
    /**
     * Arms raised, he swells a colossal fireball over his head, bigger than Royal Saurophaganax's sun, then hurls it.
     * It erases every block it touches (bedrock aside) and burns away everything in its path (500 per tick), fading over
     * about 22 s.
     */
    private void tickPyrodama(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        double radius = PYRODAMA_RADIUS * Math.min(1, castTicks / (double) PYRODAMA_LAUNCH);
        if (castTicks < PYRODAMA_LAUNCH) {
            if (sun == null || sun.isRemoved()) {
                sun = UCDM.SCORCHING_SUN.get().create(server);
                if (sun == null) { endCast(); return; }
                sun.setup(this, 0.4F);
                sun.configure(power("pyrodama"), ScorchingSunEntity.LIFE * 3 / 2, COLOR[flame()]);
                Vec3 at = aboveHands(0.4); sun.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(sun);
            }
            sun.holdAt(aboveHands(radius), (float) Math.max(0.4, radius));
            for (int i = 0; i < 4; i++) {   // fire streams up into it from all around
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = sun.position().add(dir.scale(radius + 4));
                Vec3 v = dir.scale(-0.4);
                server.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            return;
        }
        if (castTicks == PYRODAMA_LAUNCH && sun != null && !sun.isRemoved()) {
            Vec3 toward = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.5, 0) : sun.position().add(Vec3.directionFromRotation(0, yBodyRot).scale(10));
            sun.launch(toward.subtract(sun.position()).normalize().scale(ScorchingSunEntity.SPEED), (float) PYRODAMA_RADIUS);
            playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 0.6F);
            playSound(UCDM.PYROTITAN_ROAR.get(), 6, 1F);
            sun = null;
        }
        if (castTicks >= PYRODAMA_CAST) endCast();
    }

    // --- Passeio no Asfalto ---
    /**
     * He charges his prey (running or flying) and grabs it (and a second one beside it, if there is one) in his fists;
     * caught in the air, he first dives with them to the ground. Then, bent double with his fists on the ground, he
     * drags them pressed into it, along the surface (ploughing a trench) or straight down (digging a pit): they are
     * never held in the air. 500 damage every 2 ticks to those he holds, 240 to whatever is in his way. Then he flings them away.
     */
    private void tickDrag(ServerLevel server, LivingEntity target) {
        if (entityData.get(STAGE) == 2) {   // the fists come up out of the ground with them, and let them go at the top
            int t = castTicks - stageAt;
            if (t < DRAG_FLING) for (int i = 0; i < held.size(); i++) hold(held.get(i), on(i == 0 ? "punho_d" : "punho_e").subtract(0, held.get(i).getBbHeight() / 2, 0));
            else if (!flung) { flung = true; release(); }
            if (t >= DRAG_THROW) endCast();
            return;
        }
        if (grabbedAt < 0) {
            if (target == null || !target.isAlive() || castTicks > DRAG_REACH) { endCast(); return; }
            faceTarget(target.position());
            Vec3 toward = target.position().subtract(position());
            // In the air he swoops to the spot that puts his prey right under his fists, not on top of it.
            Vec3 flat = toward.multiply(1, 0, 1);
            if (isFlying()) flyToward(server, target.position().subtract(flat.lengthSqr() < 0.01 ? Vec3.ZERO : flat.normalize().scale(GRIP_AHEAD)), 1.6);
            else {
                Vec3 run = flat.normalize().scale(0.9);
                setDeltaMovement(run.x, getDeltaMovement().y, run.z); hurtMarked = true;
                if (castTicks % 2 == 0) breakthrough(server, target);
            }
            if (castTicks % 3 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 4, 1.5, 0.5, 1.5, 0.02);
            if (withinReach(target, 2)) grab(server, target);
            return;
        }
        held.removeIf(victim -> !victim.isAlive());
        if (held.isEmpty() || castTicks - grabbedAt > DRAG_TICKS + DRAG_LANDING) { finishDrag(); return; }
        setYRot(dragYaw); setYBodyRot(dragYaw); setYHeadRot(dragYaw);
        if (!landed) {   // caught in the air: down to the ground first, his prey in his fists
            Double ground = surface(server, getX(), getZ(), getY() + 1, 64);
            if (ground == null || getY() - ground <= 0.6 || castTicks - grabbedAt >= DRAG_LANDING) {
                if (ground != null && getY() - ground <= 2) setPos(getX(), ground, getZ());
                landed = true; grabbedAt = castTicks; setFlying(false); stage(1);
                Vec3 c = position();
                server.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1, c.z, 3, 2, 0.5, 2, 0);
                PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 64, new PyrotitanShakePayload(c, 32, 0.7F, 12));
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
            } else {
                double drop = Math.min(1.6, getY() - ground);
                carve(server, getBoundingBox().move(0, -drop, 0), 700, false);
                setPos(getX(), getY() - drop, getZ());
                // Meanwhile they stay pinned to the ground where he caught them, until his fists come down on them.
                for (int i = 0; i < held.size() && i < pinned.size(); i++) hold(held.get(i), pinned.get(i));
                return;
            }
        }
        int t = castTicks - grabbedAt;
        if (t > DRAG_TICKS) { finishDrag(); return; }
        double x = getX(), y = getY(), z = getZ();
        if (vertical) {   // straight down, digging a pit: his feet and their bodies on the bottom of it
            if (y - 0.8 > server.getMinBuildHeight() + 6) y -= 0.8;
        } else {          // along the surface, following it up and down
            Vec3 step = dragDirection.scale(1.1);
            AABB ahead = getBoundingBox().move(step.x, 0, step.z);
            if (!blockedByUnbreakable(server, ahead)) { x += step.x; z += step.z; }
            Double ground = surface(server, x, z, y + 2.5, 6);
            y = ground != null ? ground : y - 1;   // off a ledge he drops, still dragging
        }
        AABB body = getBoundingBox().move(x - getX(), y - getY(), z - getZ());
        carve(server, body.minmax(getBoundingBox()), 700, true);
        setPos(x, y, z);
        for (int i = 0; i < held.size(); i++) {
            LivingEntity victim = held.get(i);
            Vec3 palm = grip(i == 0);
            // Ground down under his fist: resting on the surface (never more than a block under his own feet), with
            // whatever stands above it torn away, while the furrow opens up in the ground just behind them.
            Double found = vertical ? Double.valueOf(y) : surface(server, palm.x, palm.z, y + 2.5, 6);
            double ground = found == null ? y : Mth.clamp(found, y - 1, y + 2.5), feet = ground - DRAG_SINK;
            AABB box = victim.getDimensions(victim.getPose()).makeBoundingBox(palm.x, ground + 0.01, palm.z);
            if (!blockedByUnbreakable(server, box)) carve(server, box, 60, false);
            Vec3 last = i < furrow.size() ? furrow.get(i) : null;
            if (last != null && !vertical && (Mth.floor(last.x) != Mth.floor(palm.x) || Mth.floor(last.z) != Mth.floor(palm.z))) {
                BlockPos trench = BlockPos.containing(last.x, last.y - 0.5, last.z);
                BlockState dug = server.getBlockState(trench);
                if (ElectroniteEntity.breakable(server, trench, dug) && server.getBlockEntity(trench) == null) server.setBlock(trench, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (i < furrow.size()) furrow.set(i, new Vec3(palm.x, ground, palm.z)); else furrow.add(new Vec3(palm.x, ground, palm.z));
            hold(victim, new Vec3(palm.x, feet, palm.z));
            BlockState under = server.getBlockState(BlockPos.containing(palm.x, feet - 0.5, palm.z));
            if (!under.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), palm.x, feet + 0.2, palm.z, 8, 0.4, 0.1, 0.4, 0.2);
            server.sendParticles(ParticleTypes.FLAME, palm.x, feet + 0.3, palm.z, 3, 0.3, 0.1, 0.3, 0.02);
            if (t % 2 == 0) { victim.invulnerableTime = 0; if (victim.hurt(damageSources().mobAttack(this), power("drag"))) touch(victim, 6); }
        }
        if (t % 3 == 0) playSound(SoundEvents.GRAVEL_BREAK, 3, 0.5F);
        for (LivingEntity bystander : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.5),
                e -> !held.contains(e) && !struck.contains(e.getUUID()) && BossTargeting.validVictim(this, e))) {
            struck.add(bystander.getUUID());
            bystander.invulnerableTime = 0;
            if (bystander.hurt(damageSources().mobAttack(this), power("drag_path"))) touch(bystander, 5);
        }
        if (t % 2 == 0) server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 6, 2, 0.5, 2, 0.1);
        if (t % 4 == 0) playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6F);
    }
    /**
     * Where a fist holds its prey during the drag: bent double, the fists on the ground almost 7 blocks in front of his feet
     * and 3.7 to each side (31 and 17 model pixels; the drag animation puts them exactly there). The prey is pinned
     * against the front of the knuckles: the fist is almost 2 blocks wide, and inside it, it would vanish.
     */
    Vec3 grip(boolean right) { return local(right ? 17 * PX : -17 * PX, 0, GRIP_AHEAD); }
    static final double GRIP_AHEAD = 31 * PX + 1.4;
    private void finishDrag() { if (held.isEmpty()) endCast(); else { entityData.set(GRABBING, false); stage(2); playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 5, 0.5F); } }
    /** Whether this drag goes straight down into a pit rather than along the surface. */
    boolean dragsDown() { return vertical; }
    /** The top of the ground under a column, searching down from {@code from} at most {@code depth} blocks; null if none. */
    static Double surface(ServerLevel server, double x, double z, double from, int depth) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(from), Mth.floor(z));
        for (int i = 0; i <= depth; i++, pos.move(Direction.DOWN)) {
            if (!server.hasChunkAt(pos)) return null;
            var shape = server.getBlockState(pos).getCollisionShape(server, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return null;
    }
    void grab(ServerLevel server, LivingEntity target) {
        held.add(target);
        LivingEntity other = secondPrey(server, target, 8);
        if (other != null) held.add(other);
        grabbedAt = castTicks; vertical = random.nextFloat() < 0.35F;
        dragDirection = Vec3.directionFromRotation(0, yBodyRot); dragYaw = yBodyRot;
        pinned.clear(); furrow.clear();
        for (LivingEntity victim : held) {
            Double under = surface(server, victim.getX(), victim.getZ(), victim.getY() + 0.5, 64);
            pinned.add(new Vec3(victim.getX(), under != null ? under : victim.getY(), victim.getZ()));
        }
        Double ground = surface(server, getX(), getZ(), getY() + 1, 2);
        landed = !isFlying() && ground != null;
        if (landed) stage(1);
        entityData.set(GRABBING, true); noPhysics = true; setNoGravity(true); getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        playSound(UCDM.PYROTITAN_ROAR.get(), 6, 1.1F);
    }
    static void hold(LivingEntity victim, Vec3 at) {
        if (victim instanceof ServerPlayer player) player.teleportTo(at.x, at.y, at.z); else { victim.setPos(at); victim.setDeltaMovement(Vec3.ZERO); }
        victim.hasImpulse = true;   // sent every tick, as he is: otherwise it is seen trailing behind his fist
        victim.fallDistance = 0;
    }
    private void release() {
        entityData.set(GRABBING, false); noPhysics = false;
        Vec3 fling = (dragDirection == null ? Vec3.directionFromRotation(0, yBodyRot) : dragDirection).scale(1.2).add(0, 0.8, 0);
        for (LivingEntity victim : held) launch(victim, fling);
        held.clear();
        if (vertical) flyHold = 160;   // climbing back out of the pit
        if (!isFlying() && vertical) setFlying(true);
    }
    static void launch(LivingEntity victim, Vec3 velocity) {
        victim.setDeltaMovement(velocity); victim.hurtMarked = true;
        if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
    private boolean blockedByUnbreakable(ServerLevel server, AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (!state.isAir() && (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0)) return true;
        }
        return false;
    }

    // --- Mergulho Nuclear ---
    /**
     * He soars 30 blocks up while the crater he is about to open is marked on the ground, following his prey; the moment he
     * dives it stops, and there he falls, with such force that he opens it, 30 blocks across: 800 damage to everything in it.
     */
    private void tickDive(ServerLevel server, LivingEntity target) {
        if (castTicks <= DIVE_AIM) {
            flyStep(server, new Vec3(0, 1.0, 0), true);
            if (target != null && target.isAlive()) faceTarget(target.position());
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 4, 1.5, 0.3, 1.5, 0.02);
            Vec3 prey = target != null && target.isAlive() ? target.position() : divePoint != null ? divePoint : position().subtract(0, castTicks, 0);
            if (castTicks >= DIVE_MARK && castTicks % 2 == 0) {
                divePoint = castTicks == DIVE_MARK || divePoint == null ? prey : divePoint.lerp(prey, 0.3);
                Double ground = surface(server, divePoint.x, divePoint.z, divePoint.y + 1, 48);
                effect(server, PyrotitanEffectPayload.DIVE_MARK, 0, -1, flame(), ground == null ? divePoint : new Vec3(divePoint.x, ground, divePoint.z), divePoint, CRATER_RADIUS, DIVE_AIM - castTicks + 14);
                if (castTicks % 6 == 0) server.playSound(null, divePoint.x, divePoint.y, divePoint.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), net.minecraft.sounds.SoundSource.HOSTILE, 4, 0.5F + castTicks * 0.03F);
            }
            return;
        }
        if (impacted) { setFlying(false); if (castTicks - launched >= DIVE_LANDING) endCast(); return; }
        noPhysics = true;
        Vec3 difference = divePoint.subtract(position());
        Vec3 step = difference.length() <= 2.6 ? difference : difference.normalize().scale(2.6);
        faceTarget(divePoint);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        server.sendParticles(DUST[flame()], getX(), getY() + getBbHeight() * 0.5, getZ(), 12, 2, 4, 2, 0.1);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 10, 1.5, 1, 1.5, 0.1);
        boolean landed = castTicks > DIVE_AIM + 3 && !server.getBlockState(BlockPos.containing(getX(), getY() - 0.6, getZ())).getCollisionShape(server, blockPosition().below()).isEmpty();
        if (difference.length() <= 2.6 || landed || castTicks >= DIVE_AIM + DIVE_FALL) { impact(server); impacted = true; launched = castTicks; noPhysics = false; stage(1); }
    }
    /** The impact: a bowl 30 blocks across and 7 deep blown out of the ground, 800 damage in it, and the shock. */
    void impact(ServerLevel server) {
        Vec3 center = position();
        BlockPos middle = BlockPos.containing(center);
        int r = (int) CRATER_RADIUS, depth = (int) CRATER_DEPTH, gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -depth, -r), middle.offset(r, 4, r))) {
            double dx = pos.getX() + 0.5 - center.x, dz = pos.getZ() + 0.5 - center.z, dy = Math.min(0, pos.getY() + 0.5 - center.y);
            if (dx * dx / (CRATER_RADIUS * CRATER_RADIUS) + dz * dz / (CRATER_RADIUS * CRATER_RADIUS) + dy * dy / (CRATER_DEPTH * CRATER_DEPTH) > 1 || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); gone++;
        }
        // Its floor glows: magma and fire scattered over the bottom of the bowl.
        for (int i = 0; i < 30; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = Math.sqrt(random.nextDouble()) * (CRATER_RADIUS - 1);
            BlockPos column = BlockPos.containing(center.x + Math.cos(angle) * distance, center.y + 2, center.z + Math.sin(angle) * distance);
            for (int dy = 0; dy < depth + 8; dy++) {
                BlockPos pos = column.below(dy), below = pos.below();
                if (!server.getBlockState(pos).isAir()) continue;
                BlockState ground = server.getBlockState(below);
                if (ground.isAir()) continue;
                if (random.nextBoolean() && ElectroniteEntity.breakable(server, below, ground) && server.getBlockEntity(below) == null) server.setBlockAndUpdate(below, Blocks.MAGMA_BLOCK.defaultBlockState());
                else if (BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
                break;
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(CRATER_RADIUS, 12, CRATER_RADIUS),
                e -> BossTargeting.validVictim(this, e) && e.position().subtract(center).horizontalDistance() <= CRATER_RADIUS + e.getBbWidth())) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), power("nuclear_dive"))) { touch(victim, 10); launch(victim, victim.position().subtract(center).multiply(1, 0, 1).normalize().scale(1.4).add(0, 1.1, 0)); }
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1, center.z, 3, 4, 1, 4, 0);
        server.sendParticles(ParticleTypes.LAVA, center.x, center.y + 1, center.z, 80, CRATER_RADIUS / 2, 1, CRATER_RADIUS / 2, 0.6);
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) CRATER_RADIUS, COLOR[flame()], 16));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 96, new PyrotitanShakePayload(center, 64, 1.6F, 30));
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 8, 0.4F);
        playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 8, 0.5F);
    }

    // --- Punho Pistão ---
    /**
     * He draws his right arm back while it glows from red to white (1 s), then drives his fist out: 1100 damage, and the
     * victim is hurled 30 blocks in a straight line, through every block in its way (80 more for each block).
     */
    private void tickPiston(ServerLevel server, LivingEntity target) {
        if (castTicks < PISTON_CHARGE) {
            if (target != null && target.isAlive()) faceTarget(target.position());
            if (castTicks % 4 == 0) playSound(SoundEvents.FIRECHARGE_USE, 2, 0.5F + castTicks / (float) PISTON_CHARGE);
            return;
        }
        if (castTicks == PISTON_CHARGE) {
            if (target != null && target.isAlive() && BossTargeting.validVictim(this, target) && withinReach(target, 5)) {
                target.invulnerableTime = 0;
                if (target.hurt(damageSources().mobAttack(this), power("piston_punch"))) {
                    touch(target, 8);
                    punched = target; punchTicks = 0;
                    Vec3 away = target.position().subtract(position()).multiply(1, 0, 1);
                    punchDirection = (away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : away.normalize()).add(0, 0.08, 0).normalize();
                }
                Vec3 h = on("punho_d");
                server.sendParticles(ParticleTypes.EXPLOSION, h.x, h.y, h.z, 2, 0.5, 0.5, 0.5, 0);
                playSound(SoundEvents.ANVIL_LAND, 4, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.8F);
            } else playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5F);
        }
        if (punched != null && punched.isAlive() && punchTicks < PISTON_FLIGHT) {
            punchTicks++;
            fling(server, punched, punchDirection, PISTON_DISTANCE / PISTON_FLIGHT);
            if (punchTicks >= PISTON_FLIGHT) { launch(punched, punchDirection.scale(0.4)); punched = null; }
        }
        if (castTicks >= PISTON_CAST && (punched == null || !punched.isAlive())) endCast();
    }
    /** One step of a punched victim's flight: every block it ploughs through is gone and hurts it a little more. */
    int fling(ServerLevel server, LivingEntity victim, Vec3 direction, double distance) {
        Vec3 next = victim.position().add(direction.scale(distance));
        AABB box = victim.getBoundingBox().move(direction.scale(distance)).minmax(victim.getBoundingBox());
        if (blockedByUnbreakable(server, box)) { punchTicks = PISTON_FLIGHT; return 0; }
        int blocks = carve(server, box, 200, false);
        hold(victim, next);
        if (blocks > 0) { victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), power("piston_block") * blocks); }
        server.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
        return blocks;
    }

    // --- Martelo Sísmico ---
    /**
     * Both fists raised and brought down on the ground: a wave of earth runs out in a ring to 28 blocks. Whoever is on
     * the ground when it passes takes 450 and is thrown 8 blocks up; whoever is in the air (jumping, flying) is spared.
     */
    private void tickSeismic(ServerLevel server, LivingEntity target) {
        if (castTicks < SEISMIC_SLAM) { if (target != null && target.isAlive()) faceTarget(target.position()); return; }
        if (castTicks == SEISMIC_SLAM) {
            Vec3 c = local(0, 0.2, 6);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F); playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 6, 0.6F);
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 64, new PyrotitanShakePayload(c, 40, 0.8F, 20));
        }
        int t = castTicks - SEISMIC_SLAM;
        if (t <= SEISMIC_WAVE) {
            double radius = SEISMIC_RADIUS * t / SEISMIC_WAVE;
            wave(server, position(), radius);
        }
        if (castTicks >= SEISMIC_CAST) endCast();
    }
    /** The wave at one radius: earth thrown up along the ring, and whoever stands on the ground there struck. */
    int wave(ServerLevel server, Vec3 center, double radius) {
        int points = Math.max(12, (int) (radius * 5)), hit = 0;
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            int x = Mth.floor(center.x + Math.cos(a) * radius), z = Mth.floor(center.z + Math.sin(a) * radius);
            BlockPos ground = null;
            for (int dy = 3; dy >= -4; dy--) {
                BlockPos pos = new BlockPos(x, Mth.floor(center.y) + dy, z);
                if (!server.getBlockState(pos).isAir() && server.getBlockState(pos.above()).isAir()) { ground = pos; break; }
            }
            if (ground == null || i % 2 == 1 && radius > 10) continue;
            BlockState state = server.getBlockState(ground);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.3);
            if (i % 3 == 0) server.sendParticles(ParticleTypes.DUST_PLUME, ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.05);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 2, 6, radius + 2),
                e -> BossTargeting.validVictim(this, e) && !struck.contains(e.getUUID()))) {
            double distance = victim.position().subtract(center).horizontalDistance();
            if (Math.abs(distance - radius) > 1.6 + victim.getBbWidth() / 2 || !grounded(victim)) continue;
            struck.add(victim.getUUID());
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), power("seismic_hammer"))) { touch(victim, 4); launch(victim, new Vec3(0, 1.25, 0)); hit++; }
        }
        return hit;
    }
    /** On the ground (or nearly: a step off it still counts); jumping, flying or falling does not. */
    static boolean grounded(LivingEntity victim) {
        if (victim.onGround()) return true;
        if (victim.isFallFlying() || victim instanceof Player player && player.getAbilities().flying) return false;
        return victim.getDeltaMovement().y > -0.1 && victim.getDeltaMovement().y < 0.05
                && !victim.level().getBlockState(BlockPos.containing(victim.getX(), victim.getY() - 0.2, victim.getZ())).isAir();
    }

    // --- Arremesso de Montanha ---
    /**
     * He tears a whole hill out of the earth in front of him (a ball of rock 10 blocks across, some 400 blocks), sets it
     * alight, heaves it overhead and hurls it: 700 on impact and an explosion, and the rock bursts into 6 to 10 burning
     * fragments that bounce around (150 each).
     */
    private void tickMountain(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        if (castTicks == MOUNTAIN_RIP) {
            Vec3 front = inHands();
            int torn = rip(server, front);
            boulder = UCDM.PYROTITAN_PROJECTILE.get().create(server);
            if (boulder == null) { endCast(); return; }
            boulder.setup(this, PyrotitanProjectileEntity.BOULDER, flame(), Vec3.ZERO, true);
            boulder.holdAt(front); server.addFreshEntity(boulder);
            server.sendParticles(ParticleTypes.EXPLOSION, front.x, getY() + 1, front.z, 8, 3, 1, 3, 0);
            PacketDistributor.sendToPlayersNear(server, null, front.x, front.y, front.z, 64, new PyrotitanShakePayload(front, 40, 0.7F, 26));
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 4, 0.4F);
            if (torn == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, front.x, front.y, front.z, 20, 2, 1, 2, 0.05);
        }
        if (boulder != null && boulder.isHeld() && castTicks > MOUNTAIN_RIP && castTicks < MOUNTAIN_THROW) {
            boulder.holdAt(inHands());
        }
        if (castTicks == MOUNTAIN_THROW && boulder != null && !boulder.isRemoved()) {
            Vec3 to = target != null && target.isAlive() ? target.position() : local(0, 0, 30);
            boulder.launch(PyrotitanProjectileEntity.ballistic(boulder.position(), to, 1.5));
            playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 5, 0.4F); playSound(UCDM.PYROTITAN_ROAR.get(), 5, 1.2F);
            boulder = null;
        }
        if (castTicks >= MOUNTAIN_CAST) endCast();
    }
    /** Tears the ball of ground the rock is made of out of the earth; returns how many blocks came with it. */
    int rip(ServerLevel server, Vec3 center) {
        int torn = 0, r = (int) ROCK_RADIUS;
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.distToCenterSqr(center) > ROCK_RADIUS * ROCK_RADIUS || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (torn++ % 8 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 8, 0.5, 0.5, 0.5, 0.2);
        }
        return torn;
    }

    // --- Investida do Minotauro ---
    /**
     * He lowers his horns and scrapes the ground twice (1.2 s), then charges, all but straight, for 50 blocks at most, through
     * walls, leaving a trail of lava that burns out by itself. Whoever he runs over takes 650 and is thrown aside; his prey is caught on
     * the horns and tossed high into the air. But if there is obsidian in his way (or anything as hard), he hits it with his
     * head and is left dazed for 3 s.
     */
    private void tickCharge(ServerLevel server, LivingEntity target) {
        int stage = entityData.get(STAGE), t = castTicks - stageAt;
        boolean alive = target != null && target.isAlive();
        if (stage == 0) {
            if (alive && castTicks < CHARGE_WIND - 4) faceTarget(target.position());
            if (castTicks >= 8 && castTicks <= 11 || castTicks >= 16 && castTicks <= 19) {   // the hoof rakes the ground back
                Vec3 hoof = local(1.6, 0.1, 1.6 - 1.2 * ((castTicks - 8) % 8));
                BlockState ground = server.getBlockState(BlockPos.containing(hoof.x, getY() - 0.5, hoof.z));
                if (!ground.isAir()) { Vec3 back = Vec3.directionFromRotation(-35, yBodyRot + 180); for (int i = 0; i < 14; i++) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), hoof.x, hoof.y, hoof.z, 0, back.x + random.nextGaussian() * 0.3, back.y, back.z + random.nextGaussian() * 0.3, 0.8); }
                if (castTicks % 8 == 0) { playSound(SoundEvents.GRAVEL_BREAK, 4, 0.5F); playSound(SoundEvents.RAVAGER_STEP, 4, 0.5F); }
            }
            if (castTicks >= CHARGE_WIND) { chargeDirection = Vec3.directionFromRotation(0, yBodyRot); stage(1); playSound(UCDM.PYROTITAN_ROAR.get(), 6, 1.2F); }
            return;
        }
        if (stage == 1) {
            float yaw = yBodyRot;
            if (alive) {   // he can only bend his course a little
                Vec3 to = target.position().subtract(position());
                float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90 - yaw);
                if (Math.abs(turn) < 60) yaw += Mth.clamp(turn, -1.5F, 1.5F);
            }
            setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
            chargeDirection = Vec3.directionFromRotation(0, yaw);
            BlockPos hard = rush(server, CHARGE_SPEED, true);
            if (hard != null) { crash(server, hard); return; }
            trail(server);
            if (t % 5 == 0) { playSound(SoundEvents.RAVAGER_STEP, 5, 0.4F); PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 48, new PyrotitanShakePayload(position(), 24, 0.35F, 6)); }
            if (gored != null || t >= CHARGE_RUN) { stage(2); playSound(SoundEvents.RAVAGER_ROAR, 4, 0.7F); }
            return;
        }
        if (t < 5 && rush(server, CHARGE_SPEED * (1 - t / 5.0), false) == null) trail(server);
        if (gored != null) {
            if (!gored.isAlive()) gored = null;
            else if (t < TOSS_LET_GO) hold(gored, on("chifres").add(chargeDirection.scale(0.6)).subtract(0, gored.getBbHeight() / 2, 0));
            else { launch(gored, chargeDirection.scale(0.9).add(0, 1.6, 0)); gored = null; playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 5, 0.5F); }
        }
        if (t >= CHARGE_TOSS) endCast();
    }
    /** One step of the charge: walls go down, whoever is ahead is struck. Returns the block that stopped him, if one that hard is in the way. */
    @javax.annotation.Nullable private BlockPos rush(ServerLevel server, double speed, boolean gores) {
        Vec3 step = chargeDirection.scale(speed);
        AABB ahead = getBoundingBox().expandTowards(step.scale(1.4)).deflate(0.01, 0, 0.01), wall = ahead.setMinY(Math.floor(getY() + 0.01) + 1);
        BlockPos hard = null;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(wall.minX, wall.minY, wall.minZ), BlockPos.containing(wall.maxX, wall.maxY, wall.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty()) continue;
            if (state.getBlock().getExplosionResistance() >= 1200 || state.getDestroySpeed(server, pos) < 0) { hard = pos.immutable(); break; }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, ahead.expandTowards(chargeDirection.scale(1.6)), e -> e != gored && !struck.contains(e.getUUID()) && BossTargeting.validVictim(this, e))) {
            struck.add(victim.getUUID());
            victim.invulnerableTime = 0;
            if (!victim.hurt(damageSources().mobAttack(this), power("horn_charge"))) continue;
            touch(victim, 6); playSound(SoundEvents.RAVAGER_ATTACK, 5, 0.4F);
            if (!victim.isAlive() || BossCategory.of(victim) != null) continue;
            if (gores && gored == null && victim == getTarget()) gored = victim;
            else { Vec3 side = victim.position().subtract(position()).multiply(1, 0, 1); launch(victim, chargeDirection.scale(0.8).add(side.lengthSqr() < 0.01 ? Vec3.ZERO : side.normalize().scale(0.9)).add(0, 0.8, 0)); }
        }
        if (hard != null) return hard;
        if (carve(server, wall, 260, false) > 0) playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 3, 0.4F);
        move(MoverType.SELF, step.add(0, -0.4, 0)); hurtMarked = true;
        return null;
    }
    /** Lava welling up out of his hoofprints: running lava without a source, so it dries up in a few seconds. */
    private void trail(ServerLevel server) {
        for (double side : new double[]{-1.2, 0, 1.2}) {
            Vec3 at = local(side, 0.1, -3.4);
            BlockPos pos = BlockPos.containing(at);
            if (!server.hasChunkAt(pos) || !server.getBlockState(pos).canBeReplaced() || !server.getFluidState(pos).isEmpty() || server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty()) continue;
            server.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
            server.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.6, at.z, 2, 0.3, 0.1, 0.3, 0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 1, 0.3, 0.1, 0.3, 0.02);
        }
    }
    private void crash(ServerLevel server, BlockPos hard) {
        Vec3 at = Vec3.atCenterOf(hard), h = on("chifres");
        BlockState state = server.getBlockState(hard);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, h.y, at.z, 80, 1.2, 1.2, 1.2, 0.3);
        server.sendParticles(ParticleTypes.EXPLOSION, h.x, h.y, h.z, 3, 0.8, 0.8, 0.8, 0);
        PacketDistributor.sendToPlayersNear(server, null, h.x, h.y, h.z, 64, new PyrotitanShakePayload(h, 40, 1F, 14));
        playSound(SoundEvents.ANVIL_LAND, 6, 0.4F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.7F);
        begin(DAZED, 0);
    }
    private void tickDazed(ServerLevel server) {   // stars go round his head
        Vec3 crown = on("cabeca").add(0, 2.6, 0);
        if (castTicks < DAZED_CAST - 12) for (int i = 0; i < 4; i++) {
            double a = castTicks * 0.3 + i * Math.PI / 2;
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, crown.x + Math.cos(a) * 2.4, crown.y + Math.sin(a * 2) * 0.2, crown.z + Math.sin(a) * 2.4, 3, 0.08, 0.08, 0.08, 0);
        }
        if (castTicks == 46) playSound(SoundEvents.RAVAGER_ROAR, 4, 0.6F);
        if (castTicks >= DAZED_CAST) endCast();
    }

    // --- Vendaval de Cinzas ---
    /**
     * He spreads his wings to the full and beats them once: everyone within 26 blocks takes 150 and is blown away, and the whole
     * place fills with ash for 10 s. In it nothing can be seen a few blocks away, except his glowing eyes.
     */
    private void tickGale(ServerLevel server, LivingEntity target) {
        if (castTicks < GALE_BEAT) {
            if (target != null && target.isAlive()) faceTarget(target.position());
            for (int i = 0; i < 5; i++) {   // the ash gathers behind his wings
                double a = random.nextDouble() * Math.PI * 2;
                Vec3 p = local(Math.cos(a) * 9, 5 + random.nextDouble() * 9, Math.sin(a) * 9), v = local(0, 10, -2).subtract(p).normalize();
                server.sendParticles(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.ASH, p.x, p.y, p.z, 0, v.x, v.y, v.z, 0.3);
            }
        }
        if (castTicks == GALE_BEAT) gale(server);
        if (castTicks >= GALE_CAST) endCast();
    }
    /** The beat; returns how many it blew away. */
    int gale(ServerLevel server) {
        Vec3 c = position().add(0, 5, 0);
        int blown = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(GALE_RADIUS), e -> BossTargeting.validVictim(this, e) && e.position().distanceTo(position()) <= GALE_RADIUS)) {
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobAttack(this), power("ash_gale"));
            if (!victim.isAlive() || BossCategory.of(victim) != null) continue;
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : away.normalize();
            launch(victim, away.scale(2.6 - 1.4 * victim.distanceTo(this) / GALE_RADIUS).add(0, 0.7, 0)); blown++;
        }
        effect(server, PyrotitanEffectPayload.ASH, 0, -1, flame(), position(), position(), GALE_RADIUS, ASH_TICKS);
        for (int i = 0; i < 90; i++) {
            double a = i * Math.PI * 2 / 90;
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * 3, getY() + 0.6 + random.nextDouble() * 8, getZ() + Math.sin(a) * 3, 0, Math.cos(a), 0.05, Math.sin(a), 0.5 + random.nextDouble() * 0.5);
        }
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 96, new PyrotitanShakePayload(c, 48, 0.7F, 16));
        playSound(UCDM.PYROTITAN_WINGS.get(), 8, 0.5F); playSound(SoundEvents.WIND_CHARGE_BURST.value(), 8, 0.4F); playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 6, 0.4F);
        return blown;
    }

    // --- Coluna Vulcânica ---
    /**
     * He drives his claws into the ground and heaves three times: each time, the ground glows under everyone within 48
     * blocks (six at most), and 0.9 s later a column of magma shoots up there, 14 blocks high: 350, and into the air.
     */
    private void tickColumn(ServerLevel server, LivingEntity target) {
        if (castTicks < COLUMN_PUMPS[0] - 4 && target != null && target.isAlive()) faceTarget(target.position());
        for (int pump : COLUMN_PUMPS) if (castTicks == pump) {
            Vec3 c = local(0, 0.2, 28.5 * PX);
            server.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 20, 2.5, 0.2, 2.5, 0.2);
            BlockState ground = server.getBlockState(BlockPos.containing(c.x, getY() - 0.5, c.z));
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y, c.z, 60, 3, 0.2, 1.5, 0.3);
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 80, new PyrotitanShakePayload(c, 56, pump == COLUMN_PUMPS[0] ? 0.8F : 0.5F, 14));
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F); playSound(SoundEvents.WARDEN_DIG, 5, 0.5F);
            LivingEntity first = target;
            server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(COLUMN_RANGE, 32, COLUMN_RANGE), e -> BossTargeting.validVictim(this, e) && e.position().subtract(position()).horizontalDistance() <= COLUMN_RANGE)
                    .stream().sorted(java.util.Comparator.comparingDouble(e -> e == first ? -1 : e.distanceToSqr(this))).limit(6).forEach(victim -> geyser(server, victim.position()));
        }
        if (castTicks >= COLUMN_CAST) endCast();
    }
    /** Marks a column of magma under that point: it comes up {@link #GEYSER_WARNING} ticks from now. */
    void geyser(ServerLevel server, Vec3 under) {
        Double ground = surface(server, under.x, under.z, under.y + 0.5, 32);
        if (ground == null) return;
        Vec3 at = new Vec3(under.x, ground, under.z);
        geysers.add(new Geyser(at, server.getGameTime() + GEYSER_WARNING, flame(), new HashSet<>()));
        effect(server, PyrotitanEffectPayload.GEYSER_MARK, 0, -1, flame(), at, at, GEYSER_RADIUS, GEYSER_WARNING);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, net.minecraft.sounds.SoundSource.HOSTILE, 3, 0.5F);
    }
    private void tickGeysers(ServerLevel server) {
        long now = server.getGameTime();
        geysers.removeIf(geyser -> now - geyser.due >= GEYSER_LIFE);
        for (Geyser geyser : geysers) {
            Vec3 at = geyser.at; long t = now - geyser.due;
            if (t < 0) { if (now % 3 == 0) server.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.1, at.z, 5, GEYSER_RADIUS * 0.4, 0.05, GEYSER_RADIUS * 0.4, 0.03); continue; }
            if (t == 0) {
                effect(server, PyrotitanEffectPayload.GEYSER, 0, -1, geyser.fire, at, at.add(0, GEYSER_HEIGHT, 0), GEYSER_RADIUS, GEYSER_LIFE + 8);
                server.playSound(null, at.x, at.y, at.z, UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), net.minecraft.sounds.SoundSource.HOSTILE, 5, 0.8F);
                server.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, net.minecraft.sounds.SoundSource.HOSTILE, 5, 0.5F);
                PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 48, new PyrotitanShakePayload(at, 20, 0.6F, 10));
                BlockPos middle = BlockPos.containing(at.x, at.y - 0.5, at.z);
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, 0, -2), middle.offset(2, 0, 2))) {   // the mouth it leaves is magma
                    BlockState state = server.getBlockState(pos);
                    if (pos.distToCenterSqr(at.x, pos.getY() + 0.5, at.z) < 5 && ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && state.isCollisionShapeFullBlock(server, pos)) server.setBlockAndUpdate(pos, Blocks.MAGMA_BLOCK.defaultBlockState());
                }
            }
            double height = GEYSER_HEIGHT * Math.min(1, (t + 1) / 4.0);
            server.sendParticles(ParticleTypes.LAVA, at.x, at.y + height * 0.8, at.z, 5, 0.8, 1, 0.8, 0.2);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + height, at.z, 3, 1, 0.4, 1, 0.05);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(GEYSER_RADIUS + 1, 0, GEYSER_RADIUS + 1).setMaxY(at.y + height),
                    e -> BossTargeting.validVictim(this, e) && !geyser.struck.contains(e.getUUID()) && e.position().subtract(at).horizontalDistance() <= GEYSER_RADIUS + e.getBbWidth() / 2)) {
                geyser.struck.add(victim.getUUID());
                victim.invulnerableTime = 0;
                if (!PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), skill("volcanic_column") * MULTIPLIER[geyser.fire], Release.FIRE)) continue;
                touch(victim, 8);
                if (BossCategory.of(victim) == null) launch(victim, new Vec3(0, 1.35, 0));
            }
        }
    }

    // --- Correntes de Magma ---
    /**
     * Chains of magma fly from his fists and shackle his prey and two more (within 36 blocks, in sight). In three heaves he drags
     * them to his feet, burning (40 every 5 ticks), and brings both fists down on them: 900 to everyone there. A leap far
     * out of the chain's reach in an instant (an ender pearl's) snaps it.
     */
    private void tickChains(ServerLevel server, LivingEntity target) {
        if (castTicks < CHAINS_THROW) { if (target != null && target.isAlive()) faceTarget(target.position()); return; }
        if (castTicks == CHAINS_THROW) {
            Vec3 eye = getEyePosition(), ahead = Vec3.directionFromRotation(0, yBodyRot);
            LivingEntity first = target;
            server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CHAINS_RANGE), e -> BossTargeting.validVictim(this, e) && e.distanceTo(this) <= CHAINS_RANGE
                            && (e == first || e.position().subtract(position()).multiply(1, 0, 1).normalize().dot(ahead) > 0.25) && !LightAreaEffects.sheltered(server, eye, e))
                    .stream().sorted(java.util.Comparator.comparingDouble(e -> e == first ? -1 : e.distanceToSqr(this))).limit(3).forEach(victim -> chained.add(new Chained(victim)));
            for (Chained link : chained) { link.victim.invulnerableTime = 0; if (link.victim.hurt(damageSources().mobAttack(this), power("magma_chains"))) touch(link.victim, 5); }
            playSound(SoundEvents.TRIDENT_THROW.value(), 6, 0.5F); playSound(SoundEvents.CHAIN_BREAK, 6, 0.5F);
        }
        if (chained.isEmpty()) { if (castTicks >= CHAINS_THROW + 12 && castTicks < CHAINS_SLAM) endCast(); else if (castTicks >= CHAINS_CAST) endCast(); return; }
        if (castTicks < CHAINS_SLAM) {
            boolean heave = false;
            for (int[] pull : HEAVES) { heave |= castTicks >= pull[0] && castTicks <= pull[1]; if (castTicks == pull[0]) { playSound(SoundEvents.CHAIN_HIT, 6, 0.4F); playSound(SoundEvents.RAVAGER_ATTACK, 4, 0.5F); } }
            for (int i = chained.size() - 1; i >= 0; i--) {
                Chained link = chained.get(i); LivingEntity victim = link.victim;
                if (!victim.isAlive() || !BossTargeting.validVictim(this, victim) || victim.position().distanceTo(link.last) > 7) {   // torn out of it
                    Vec3 p = link.last; server.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1, p.z, 12, 0.4, 0.4, 0.4, 0.1);
                    server.playSound(null, p.x, p.y, p.z, SoundEvents.CHAIN_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 4, 0.7F);
                    chained.remove(i); continue;
                }
                link.last = victim.position();
                boolean right = i != 1;
                effect(server, PyrotitanEffectPayload.CHAIN, right ? ElectroniteArcPayload.PYRO_RIGHT_HAND : ElectroniteArcPayload.PYRO_LEFT_HAND, victim.getId(), flame(), hand(right), victim.getBoundingBox().getCenter(), heave ? 1 : 0, 5);
                if (castTicks % 5 == 0) { victim.invulnerableTime = 0; if (victim.hurt(damageSources().mobAttack(this), power("magma_chains"))) touch(victim, 4); }
                if (BossCategory.of(victim) != null) continue;   // it burns another boss, but does not budge it
                Vec3 to = local(i == 0 ? 0 : i == 1 ? -2.2 : 2.2, 0.1, CHAINS_FEET).subtract(victim.position());
                double far = to.length();
                Vec3 pull = far < 0.3 ? Vec3.ZERO : to.normalize().scale(heave ? Math.min(far, 0.5 + far * 0.13) : Math.min(far, castTicks > HEAVES[2][1] ? 1.2 : 0.05));
                launch(victim, new Vec3(pull.x, victim.horizontalCollision ? 0.55 : Math.max(pull.y, heave && far > 6 ? 0.08 : -0.3), pull.z));
                victim.fallDistance = 0;
            }
            return;
        }
        if (castTicks == CHAINS_SLAM) {
            Vec3 at = on("punho_d").add(on("punho_e")).scale(0.5);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(6, 5, 6), e -> BossTargeting.validVictim(this, e) && e.position().subtract(at).horizontalDistance() <= 5 + e.getBbWidth() / 2)) {
                victim.invulnerableTime = 0;
                if (!victim.hurt(damageSources().mobAttack(this), power("chain_slam"))) continue;
                touch(victim, 8);
                if (BossCategory.of(victim) == null) launch(victim, victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.7).add(0, 1.1, 0));
            }
            BlockState ground = server.getBlockState(BlockPos.containing(at.x, getY() - 0.5, at.z));
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.3, at.z, 120, 2.5, 0.3, 2.5, 0.4);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, getY() + 0.5, at.z, 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.LAVA, at.x, getY() + 0.5, at.z, 40, 2, 0.4, 2, 0.4);
            PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 64, new PyrotitanShakePayload(at, 40, 1F, 18));
            playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 6, 0.4F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.6F); playSound(SoundEvents.CHAIN_BREAK, 6, 0.5F);
        }
        if (castTicks >= CHAINS_CAST) endCast();
    }
    int chainedNow() { return chained.size(); }
    /** Where the chains bring them: under his fists. */
    static final double CHAINS_FEET = 29 * PX;

    // --- Bursting out of the lava they froze ---
    static final int EMERGE = 18;
    /** He shoots up out of the lake, from below its surface, and roars over it (PyrotitanCall). */
    void beginEmerging() { emerging = EMERGE; noPhysics = true; setFlying(true); }
    private void emerge(ServerLevel server) {
        setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        LivingEntity target = getTarget(); if (target != null) faceTarget(target.position());
        double rise = 1.25 * emerging / EMERGE + 0.25;
        setPos(getX(), getY() + rise, getZ()); hurtMarked = true;
        server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 12, 2, 1, 2, 0.4);
        server.sendParticles(DUST[emerging % 4], getX(), getY() + 5, getZ(), 16, 2.5, 4, 2.5, 0.1);
        if (--emerging == 0) { noPhysics = false; begin(ROAR, 0); flyHold = 120; }
    }

    // --- Supernova ---
    /**
     * Only at the end (below 25% of his health), at most once a minute: he stops in the air, glowing, and counts down 8
     * seconds (on his health bar). 650 damage in that time interrupts him and leaves his core exposed for 4 s (double
     * damage). Otherwise the blast covers the arena: 3000 damage within 48 blocks, and only those with obsidian (or a
     * block as resistant) between them and him survive it.
     */
    private void tickSupernova(ServerLevel server) {
        setFlying(true);
        int left = Math.max(0, (SUPERNOVA_BLAST - castTicks + 19) / 20);
        if (castTicks < SUPERNOVA_BLAST) entityData.set(COUNTDOWN, left);
        Vec3 c = core();
        if (castTicks < SUPERNOVA_BLAST) {
            double pull = 6 + 10 * (1 - castTicks / (double) SUPERNOVA_BLAST);
            for (int i = 0; i < 6; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = c.add(dir.scale(pull));
                server.sendParticles(DUST[flame()], p.x, p.y, p.z, 0, -dir.x, -dir.y, -dir.z, 0.6);
            }
            if (castTicks % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 6, 0.5F + castTicks / (float) SUPERNOVA_BLAST);
            if (supernovaDamage >= skill("supernova_interrupt")) {   // interrupted: the core lies open
                exposedTicks = EXPOSED_TICKS; entityData.set(EXPOSED, true);
                server.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 40, 2, 2, 2, 0.4);
                playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 6, 0.5F); playSound(UCDM.PYROTITAN_HURT.get(), 6, 0.7F);
                endCast(); return;
            }
            return;
        }
        if (castTicks == SUPERNOVA_BLAST) { supernova(server); entityData.set(COUNTDOWN, 0); }
        if (castTicks >= SUPERNOVA_CAST) endCast();
    }
    /** The blast: 3000 within 48 blocks to everyone not sheltered behind obsidian (or as resistant a block). Returns how many it struck. */
    int supernova(ServerLevel server) {
        Vec3 c = core();
        int hit = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(SUPERNOVA_RADIUS),
                e -> BossTargeting.validVictim(this, e) && e.getBoundingBox().getCenter().distanceTo(c) <= SUPERNOVA_RADIUS)) {
            if (sheltered(server, c, victim)) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().explosion(this, this), power("supernova"))) { touch(victim, 15); hit++; }
        }
        server.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 8, 8, 6, 8, 0);
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 256, new EnergySpherePayload(c, (float) SUPERNOVA_RADIUS, COLOR[flame()], 30));
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 160, new PyrotitanShakePayload(c, 96, 2.2F, 40));
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 10, 0.3F); playSound(SoundEvents.WARDEN_SONIC_BOOM, 10, 0.5F);
        return hit;
    }
    /** Whether a block as resistant as obsidian (1200) or more lies between the blast and the victim. */
    static boolean sheltered(ServerLevel server, Vec3 from, LivingEntity victim) {
        Vec3 to = victim.getBoundingBox().getCenter(), step = to.subtract(from);
        double length = step.length();
        step = step.normalize().scale(0.4);
        BlockPos last = null;
        for (double along = 0; along < length; along += 0.4) {
            BlockPos pos = BlockPos.containing(from.add(step.scale(along / 0.4)));
            if (pos.equals(last)) continue;
            last = pos;
            if (server.getBlockState(pos).getBlock().getExplosionResistance() >= 1200) return true;
        }
        return false;
    }

    // --- Rugido (change of phase) ---
    private void tickRoar(ServerLevel server) {
        Vec3 c = core();
        if (castTicks % 4 == 0) server.sendParticles(DUST[flame()], c.x, c.y, c.z, 20, 3, 4, 3, 0.2);
        if (castTicks == 10) {
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 160, new EnergySpherePayload(c, 12, COLOR[restingFlame()], 14));
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 80, new PyrotitanShakePayload(c, 48, 0.6F, 20));
        }
        if (castTicks >= ROAR_CAST) { endCast(); if (phase() >= 2) setFlying(true); }
    }

    // --- Breaking through to the target ---
    /** A quick swipe of one arm, then the other, without breaking his stride: what stands in the way gives as the claw goes through it. */
    static final byte CLEAR_EVENT = 91, CLEAR_LEFT_EVENT = 92;
    static final int CLEAR_AT = 4, CLEAR_EVERY = 8;
    private int clearing;
    private boolean clearSide;
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (clearing > 0) { if (--clearing == 0) clear(server, target); return; }
        if (withinReach(target, 0) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        boolean open = server.clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
        if (server.noCollision(this, ahead.deflate(0.00001)) && (open || getNavigation().isInProgress())) return;
        if (isCasting()) { nextBreak = server.getGameTime() + 6; clear(server, target); return; }   // dragging, his fists are already ahead of him
        nextBreak = server.getGameTime() + CLEAR_EVERY; clearing = CLEAR_AT; clearSide = !clearSide;
        level().broadcastEntityEvent(this, clearSide ? CLEAR_EVENT : CLEAR_LEFT_EVENT); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
    }
    private void clear(ServerLevel server, LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        if (target.getY() > getY() + 2) cut = cut.expandTowards(0, 2, 0);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 100) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 6 == 0, this)) broken++;
        }
        if (broken > 0) { Vec3 at = position().add(direction.scale(2)); server.sendParticles(DUST[flame()], at.x, at.y + 4, at.z, 20, 1.5, 1.5, 1.5, 0.1); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.6F, 0.4F); }
    }
    /** When he last swiped at what was in his way, and with which arm. */
    public int clearStarted = -100;
    public boolean clearsLeft;
    @Override public void handleEntityEvent(byte id) {
        if (id == CLEAR_EVENT || id == CLEAR_LEFT_EVENT) { clearStarted = tickCount; clearsLeft = id == CLEAR_LEFT_EVENT; }
        else super.handleEntityEvent(id);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == this || direct instanceof PyrotitanProjectileEntity || direct instanceof ScorchingSunEntity && ((ScorchingSunEntity) direct).getOwner() == this) return false;
        if (Config.PYROTITAN.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.IN_WALL))) return false;
        if (exposed()) damage *= 2;
        float before = getHealth();
        boolean hit = super.hurt(source, damage);
        if (hit) { BossTargeting.revealAggressor(this, source); if (cast() == SUPERNOVA) supernovaDamage += Math.max(0, before - getHealth()); }
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.PYROTITAN.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.PYROTITAN.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean fireImmune() { return true; }
    /** The Ender Dragon's growls and cries, played much slower and deeper. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.PYROTITAN_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.PYROTITAN_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return 4F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the hooves come down
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "pyrotitan"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear();
        for (var ball : ring) if (ball.isHeld()) ball.discard();
        if (boulder != null && boulder.isHeld()) boulder.discard();
        if (sun != null && sun.isHeld()) sun.discard();
        bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putBoolean("Flying", isFlying()); tag.putInt("Phase", lastPhase);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); entityData.set(FLYING, tag.getBoolean("Flying")); lastPhase = tag.getInt("Phase");
        noPhysics = false;
    }
}
