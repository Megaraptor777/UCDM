package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Penasyd, the Demon of the Golden Sand: a four-armed dragon skeleton.
 *
 * Everything it does follows its animations (Recursos/penasyd/animacoes.py): a blow lands on the tick the claws, the jaws or the
 * club get there, beams and spears leave the hands where the model has them, and the gait advances with the ground it covers.
 *
 * It fights in a fixed order (see ORDER), so that the fight can be learnt: every skill is announced, has a way out, and it rests
 * for three seconds now and then. Its gold and its strength come from the sand: off it, it has neither. What a skill leaves in
 * the world is a {@link PenasydSpellEntity}; what it takes out of a hand is kept by {@link PenasydTheft}.
 */
public class PenasydEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.PENASYD, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.PENASYD_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    public static final int SANDSTORM = 1, SPEARS = 2, GOLD_BEAM = 3, SAND_WORM = 4, GREED_WEB = 5, GREED = 6, RISING = 7, THEFT = 8, LANCE = 9, BREATH = 10, VOICE = 11, FUNNEL = 12,
            FOOL = 13, RAIN = 14, RUNES = 15, STORM = 16, REST = 17, CHOKED = 18;
    /** The step of the order that is not a skill: five blows. */
    static final int BLOWS = -1;
    /** The order it fights in while above 70% of its health, and the one after that. */
    static final int[][] ORDER = {{BLOWS, SPEARS, LANCE, REST, BLOWS, SANDSTORM, GREED_WEB, REST, BLOWS, SAND_WORM, THEFT, GOLD_BEAM, REST},
            {BLOWS, LANCE, BREATH, REST, BLOWS, SANDSTORM, FOOL, SPEARS, REST, BLOWS, SAND_WORM, THEFT, FUNNEL, REST, BLOWS, VOICE, RUNES, RAIN, REST, BLOWS, GREED_WEB, GOLD_BEAM, REST}};
    /** It breathes this long between two moves; a step it cannot carry out (its prey is out of reach) is skipped after this long. */
    private static final int BREATH_BETWEEN = Onslaught.BREATH, STEP_LIMIT = 160, COMBO = 5;
    /** The melee blow under way: 0 none, else one of the blows below, negative when mirrored. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    /** Which part of a skill of several parts it is in. */
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    /** What it has taken out of somebody's hand (only its image: see PenasydTheft). */
    private static final EntityDataAccessor<net.minecraft.world.item.ItemStack> LOOT = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.ITEM_STACK);
    static final int CLAWS = 1, SCISSORS = 2, BITE = 3, TAIL = 4;
    /** By blow: the tick it lands and the ticks its animation takes. */
    static final int[] BLOW_HIT = {0, 7, 8, 7, 14}, BLOW_TICKS = {0, 18, 20, 16, 30};
    /** By blow: from when to when it holds it back before letting go, so that not all of them come at the same beat. */
    private static final int[] HELD = {0, 99, 4, 99, 4}, LET_GO = {0, 99, 6, 99, 6};
    /** How far aside of straight ahead its claws and jaws still reach, and from how far it starts a blow: the first one, and those that follow. */
    private static final double LANE = 0.65, OPENS = 5, FOLLOWS = 6.5;
    /** Closer than this (blocks, from its centre) it stops walking and just fights; and how far around it the club sweeps. */
    private static final double ARMS_LENGTH = 2.6, TAIL_REACH = 5;
    /** Golden spears: how many, the tick the first leaves a hand, the ticks between throws, and how long before its throw a hand calls one and it takes aim. */
    static final int SPEAR_COUNT = 6, FIRST_THROW = 25, THROW_EVERY = 8, CATCH = 6;
    /** Its beams hurt once every so many ticks, ten times in all, and follow their prey no faster than so many blocks per tick where they are. */
    static final int BEAM_START = 20, BEAM_END = 100, BEAM_PULSE = 8, BEAM_PULSES = 10; static final double BEAM_SWEEP = 0.17, BEAM_RANGE = 40;
    static final int WAVE_AIM = 11, WAVE_GO = 20, WEB_SLAM = 20;
    /** Sand worm: it dives, stays under while the sand swells where it will come out, and bursts out with a hook. */
    static final int DIVE = 10, UNDER = 25, BURST = 18; private static final double BURST_REACH = 3;
    /** King's Lance: the ticks its three thrusts land, how long before them it takes aim, and how far they reach. */
    static final int[] THRUSTS = {22, 42, 62}; static final int LANCE_AIM = 6, LANCE_END = 78; public static final double LANCE_REACH = 8;
    static final int GRAB = 20, THEFT_END = 48; public static final int BREATH_AIM = 16, BREATH_START = 20, BREATH_STOP = 34, BREATH_END = 46; public static final double BREATH_REACH = 9, BREATH_CONE = 28;
    /** Voice of Greed: the tick it takes hold of their legs, how long it does, and from how far. */
    public static final int VOICE_START = 15, VOICE_END = 65; static final double VOICE_RANGE = 16;
    static final int FUNNEL_END = 35, TOSS = 14, FOOL_END = 30, RAIN_CALL = 5, RAIN_FALLS = 17, RAIN_END = 38, STORM_CALL = 12, STORM_END = 48, CHOKED_TICKS = 30;
    /** Burning Runes: when they start and stop giving back. */
    public static final int RUNES_START = 14, RUNES_STOP = 74; static final int RUNES_END = 80;
    /** Greed: how long, and the ticks of its five bites; from how much of its health on it does it, and when it calls the storm. */
    static final int GREED_END = 60, FIRST_BITE = 14, BITE_EVERY = 10, BITES = 5; private static final float[] GREED_AT = {0.7F, 0.35F}; private static final float STORM_AT = 0.4F;
    /** Its rising out of the molten gold: the climb, and then the roar. */
    static final int CLIMB_TICKS = 40, ROAR_TICKS = 20;
    /** How much bigger than one block per 16 texels it is drawn (Recursos/penasyd/exportar_modelo.py measures the model with it). */
    public static final float SCALE = 1.1F;
    private static final TagKey<Biome> DESERTS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "deserts"));
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final ArrayList<UUID> spears = new ArrayList<>();
    private int castTicks, phaseTicks, globalCooldown = 60, attackTicks, blows, blockedTicks, wormCooldown;
    /** Ticks of the present skill and blow the clocks have counted this very tick. */
    private int castSteps, attackSteps;
    /** Whoever eats before it: ticks left of the warning, whether the blow under way is that one, and until the next. */
    private int snatchIn, snatchCooldown; private boolean snatching;
    private final Lead lead = new Lead();
    // The order of the fight: which step it is in, for how long, how many blows it has struck in it, for how long its prey has been out of sight
    private int step, stepTicks, combo, hiddenTicks, greeds;
    private boolean wounded, stormed;
    // Of the skill under way
    private Vec3 way = Vec3.ZERO, beam;
    private float eaten;
    private final HashSet<LivingEntity> struck = new HashSet<>();
    private StormEyeEntity storm;
    private final Gilding gilding = new Gilding();
    /** Whose hand it has emptied, and how many blows it has taken since. */
    private UUID robbed;
    private int lootBlows;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    private Vec3 burrowStart, burrowEnd;
    private boolean burrowWasNoGravity;
    private Vec3 ritualSurface;
    private int ritualEmergenceTicks;

    public void beginRitualEmergence(ServerPlayer player) {
        ritualSurface = position(); ritualEmergenceTicks = CLIMB_TICKS; entityData.set(CAST, RISING); castTicks = 0;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(ritualSurface.add(0, -getBbHeight() - 1, 0));
        getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID()); setTarget(player);
    }

    public PenasydEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 500; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }

    // --- The body: the trunk is the entity's own box; the head, the middle of the tail and the club are parts of their own ---
    private static final ModelPaths PATHS = new ModelPaths("penasyd");
    private static final String[] PARTS = {"cabeca", "cauda", "clava"}, PALMS = {"palma1_e", "palma1_d", "palma2_e", "palma2_d", "boca"};
    private final BodyPart[] parts = {new BodyPart(this, 1.5F, 1.3F), new BodyPart(this, 1.1F, 0.8F), new BodyPart(this, 0.9F, 0.8F)};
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
    /** Where its breath comes from. */
    public Vec3 mouth(float partial) { return armEmitter(4, partial); }
    /** The palm of a hand (0 and 1 the upper left and right, 2 and 3 the lower ones), where the animation has it. */
    public Vec3 armEmitter(int arm, float partial) {
        Vec3 at = modelPoint(PALMS[arm], partial);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }

    // --- What it is doing, on both sides, for the renderer, the hands and the hitboxes ---
    private final Tempo castClock = new Tempo(), phaseClock = new Tempo(), attackClock = new Tempo();
    /** How far into those two animations it is, and how fast the first one goes. */
    private float lastAge, lastPace = 1, formerAge;
    private String lastAnimation, formerAnimation;
    private float lootPass, lootPassO, mix = 1, mixO = 1, acting, actingO, moving, movingO, running, runningO, stride, strideO, run, runO;
    /** 0..1: how much of it a blow or skill moves, how much it is on the move, and how much of that is a run. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float moving(float partial) { return smooth(Mth.lerp(partial, movingO, moving)); }
    public float running(float partial) { return smooth(Mth.lerp(partial, runningO, running)); }
    /** How many strides it has taken at a walk and at a run, counted by the ground covered: the feet never slide. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float run(float partial) { return Mth.lerp(partial, runO, run); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** The animation of the blow or skill under way (null: none). */
    public String animation() {
        int attack = entityData.get(ATTACK);
        if (attack != 0) return switch (Math.abs(attack)) { case CLAWS -> attack > 0 ? "garra" : "garra_m"; case SCISSORS -> "tesoura"; case BITE -> "mordida"; default -> "rabada"; };
        return switch (entityData.get(CAST)) {
            case SANDSTORM -> "tempestade"; case SPEARS -> "lancas"; case GOLD_BEAM -> "feixe"; case SAND_WORM -> phase() == 2 ? "irromper" : "verme";
            case GREED_WEB -> "teia"; case GREED -> "ganancia"; case RISING -> "emergir"; case THEFT -> "roubo"; case LANCE -> "lanca_rei"; case BREATH -> "sopro"; case VOICE -> "voz";
            case FUNNEL -> "funil"; case FOOL -> "tolo"; case RAIN -> "chuva"; case RUNES -> "runas"; case STORM -> "olho"; case REST -> "descanso"; case CHOKED -> "engasgo"; default -> null;
        };
    }
    /** How fast the skill under way goes: through a second of warning in 0.7, unless what it warns of would hold its prey. */
    private float castPace() {
        int t = castClock.ticks();
        return switch (cast()) {
            case SANDSTORM -> t < WAVE_GO; case SPEARS -> t < FIRST_THROW; case GOLD_BEAM -> t < BEAM_START; case GREED_WEB -> t < WEB_SLAM; case THEFT -> t < GRAB; case LANCE -> t < THRUSTS[2]; default -> false;
        } ? Onslaught.QUICK : 1;
    }
    /** And the blow: some are held back for a moment, and the quick ones recover at once. */
    private float attackPace() {
        int blow = Math.abs(entityData.get(ATTACK)), t = attackClock.ticks();
        return (t >= HELD[blow] && t < LET_GO[blow] ? 0.4F : t >= BLOW_HIT[blow] && blow != TAIL ? 1.6F : 1) * (Onslaught.pressed(this) ? Onslaught.HURRY : 1);
    }
    private void tickClocks() {
        attackSteps = entityData.get(ATTACK) == 0 ? 0 : attackClock.tick(attackPace());
        if (cast() == 0) { castSteps = 0; return; }
        float pace = castPace(); castSteps = castClock.tick(pace); phaseClock.tick(pace);
    }
    /** How far the animation of what it is doing has got. */
    private float animationAge() {
        return entityData.get(ATTACK) != 0 ? attackClock.age(0, 1) : cast() == 0 ? tickCount : phase() == 0 || cast() == SAND_WORM && phase() == 1 ? castClock.age(0, 1) : phaseClock.age(0, 1);
    }
    /** The same, but remembering the one that has just ended, which fades out from where it was. */
    public String lastAnimation() { return lastAnimation; }
    public float lastAnimationTicks(float partial) { return lastAge + lastPace * partial; }
    /** The one before that, while one melts into the other (`mix`, 0 to 1). */
    public String formerAnimation() { return formerAnimation; }
    public float formerAnimationTicks(float partial) { return formerAge + partial; }
    public float mix(float partial) { return formerAnimation == null ? 1 : smooth(Mth.lerp(partial, mixO, mix)); }
    /** Blows of the arms and the jaws are added to the gait; the rest take over the whole body. */
    public static boolean overGait(String animation) { return switch (animation) { case "garra", "garra_m", "tesoura", "mordida" -> true; default -> false; }; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (castClock == null) return;   // still being made
        if (CAST.equals(key) && entityData.get(CAST) != 0) { castClock.start(); phaseClock.start(); }
        if (PHASE.equals(key)) { castClock.settle(); phaseClock.start(); }
        if (ATTACK.equals(key) && entityData.get(ATTACK) != 0) attackClock.start();
    }
    private void updateMotion() {
        tickClocks();
        actingO = acting; movingO = moving; runningO = running; strideO = stride; runO = run; mixO = mix;
        String animation = animation(); formerAge++;
        if (animation != null) {
            float age = animationAge();
            if (acting > 0.05F && lastAnimation != null && (!animation.equals(lastAnimation) || age < lastAge)) { formerAnimation = lastAnimation; formerAge = lastAge + lastPace; mix = mixO = 0; }
            lastAnimation = animation; lastAge = age; lastPace = entityData.get(ATTACK) != 0 ? attackPace() : castPace();
        } else { lastAge += lastPace; lastPace = 1; }
        lootPassO = lootPass; lootPass = Mth.approach(lootPass, cast() == THEFT || loot().isEmpty() ? 0 : 1, 0.12F);
        mix = Mth.approach(mix, 1, 0.25F);
        acting = Mth.approach(acting, animation != null ? 1 : 0, animation != null ? 0.34F : 0.2F);
        if (cast() == RISING || cast() == SAND_WORM && phase() == 2) { acting = actingO = 1; mix = mixO = 1; }   // it comes out of the ground already in that pose
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 1.5) moved = 0;   // a teleport, not a step
        moving = Mth.approach(moving, moved > 0.02 ? 1 : 0, 0.15F);
        running = Mth.approach(running, moved > 0.2 ? 1 : 0, 0.12F);
        stride += (float) (moved / PATHS.stride("andar"));
        run += (float) (moved / PATHS.stride("correr"));
        if (level().isClientSide && isAlive() && onGround()) footsteps();
    }
    /** Each foot is heard as it comes down: twice a loop, in both gaits. */
    private void footsteps() {
        boolean fast = running > 0.5F;
        if (Mth.floor((fast ? run : stride) * 2) == Mth.floor((fast ? runO : strideO) * 2)) return;
        level().playLocalSound(getX(), getY(), getZ(), SoundEvents.WITHER_SKELETON_STEP, getSoundSource(), fast ? 1.8F : 1.1F, 0.5F + random.nextFloat() * 0.08F, false);
    }
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }   // see footsteps()
    /** Eight blocks a second. */
    static final double SPEED = 0.4305;
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ATTACK_DAMAGE, 22)
                .add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, SPEED).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(PHASE, 0); builder.define(ATTACK, 0); builder.define(LOOT, net.minecraft.world.item.ItemStack.EMPTY); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !busy()) {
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
    public boolean inDesert() { return level().getBiome(blockPosition()).is(DESERTS); }
    /** Its feet are on sand, or were until it jumped. */
    boolean onSand() {
        for (int down = 0; down <= 2; down++) { var state = level().getBlockState(BlockPos.containing(getX(), getY() - 0.2 - down, getZ())); if (!state.isAir()) return state.is(net.minecraft.tags.BlockTags.SAND); }
        return false;
    }
    /** In a desert, and with its feet on the sand, everything it does hurts more. */
    public float scaledDamage(float base) { return base * (Config.PENASYD.passive("desert_bonus") && inDesert() && onSand() ? skill("sand_bonus") : 1); }
    static float skill(String name) { return Config.PENASYD.skill(name); }
    /** Whom its skills may touch. */
    boolean prey(LivingEntity victim) { return victim != this && victim.isAlive() && BossTargeting.validVictim(this, victim); }
    /** Hurts them as much as that skill says. */
    boolean wound(LivingEntity victim, String skill) { return victim.hurt(damageSources().mobAttack(this), scaledDamage(skill(skill))); }
    public int cast() { return entityData.get(CAST); }
    public int phase() { return entityData.get(PHASE); }
    /** How far it is into the skill, on either side. */
    public float castAge(float partial) { return castClock.age(partial, castPace()); }
    public boolean isCastingBeam() { return cast() == GOLD_BEAM; }
    public boolean isChanneling() { return cast() != 0; }
    /** What it has taken, for all to see, and whether it is theirs. */
    public net.minecraft.world.item.ItemStack loot() { return entityData.get(LOOT); }
    boolean robs(net.minecraft.world.entity.player.Player player) { return player.getUUID().equals(robbed); }
    /** How far it has passed on what it took to the hand that keeps it. */
    public float lootPassed(float partial) { return Mth.lerp(partial, lootPassO, lootPass); }
    void letGoOfLoot() { robbed = null; lootBlows = 0; entityData.set(LOOT, net.minecraft.world.item.ItemStack.EMPTY); }
    public boolean burning() { return cast() == RUNES && castAge(0) >= RUNES_START && castAge(0) < RUNES_STOP; }
    /** Neither walks nor is pushed around: a skill, or the sweep of the tail, which it does with its whole body. */
    private boolean rooted() { return isChanneling() || entityData.get(ATTACK) == TAIL; }
    /** Nothing but what it is doing moves it: a skill, any blow, or the moment before it leaps at whoever eats. */
    private boolean busy() { return isChanneling() || entityData.get(ATTACK) != 0 || snatchIn > 0; }
    @Override public boolean isPushable() { return !rooted() && super.isPushable(); }
    /** Starts a blow; it lands on the tick its animation gets there, on whoever is still within reach. */
    @Override public boolean doHurtTarget(Entity target) {
        if (!striking() || rooted() || entityData.get(ATTACK) != 0 || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        attack(switch (blows++ % 5) { case 0 -> CLAWS; case 1 -> -CLAWS; case 2 -> SCISSORS; case 3 -> BITE; default -> TAIL; });
        return true;
    }
    /** Whether this is the time for blows: in their turn, and all the while its storm blows. */
    private boolean striking() { return !urgent() && (storming() || now() == BLOWS && combo < COMBO); }
    /** Its health calls for its greed or for its storm: it strikes no more until it has done it. */
    private boolean urgent() { float health = getHealth() / getMaxHealth(); return !stormed && health <= STORM_AT || greeds < GREED_AT.length && health <= GREED_AT[greeds]; }
    private boolean storming() { return storm != null && storm.isAlive(); }
    void attack(int blow) { attackTicks = 0; entityData.set(ATTACK, blow); }
    /** It walks into its blows, and turns after its prey less and less until, for the last moment, it does not any more. Only the tail is swept where it stands: that one is to be fled. */
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int blow = Math.abs(entityData.get(ATTACK)), left = BLOW_HIT[blow] - attackTicks; boolean sweeps = blow == TAIL;
        Vec3 step = Vec3.ZERO;
        if (target != null && left > 0) {
            float turn = Onslaught.turn(left, sweeps); if (turn > 0) turnTo(target, turn);
            if (!isNoAi() && !sweeps) step = Onslaught.advance(this, target, ARMS_LENGTH + target.getBbWidth() / 2, snatching ? Onslaught.SNATCH : Onslaught.STRIDE);
        }
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        for (int i = attackSteps; i > 0 && entityData.get(ATTACK) != 0; i--) stepAttack(server, target, blow, ++attackTicks);
    }
    private void stepAttack(ServerLevel server, LivingEntity target, int blow, int t) {
        if (t == BLOW_HIT[blow] - 3) playSound(blow == BITE ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, blow == TAIL ? 0.4F : 0.6F);
        if (t == BLOW_HIT[blow]) {
            if (blow == TAIL) sweepTail(server);
            else if (target != null && target.isAlive() && withinReach(target) && Onslaught.before(this, target, 3 + getBbWidth() / 2, LANE) && clearAttackPath(target)) strike(target);
        }
        if (t < BLOW_TICKS[blow]) return;
        entityData.set(ATTACK, 0);
        if (snatching) { snatching = false; globalCooldown = BREATH_BETWEEN; return; }
        if (++combo >= COMBO && !storming()) globalCooldown = BREATH_BETWEEN;
        else if (target != null && !isNoAi() && target.isAlive() && opens(target)) doHurtTarget(target);   // the next one at once
    }
    /** Whoever eats or drinks in its face gets half a second of warning, and then its jaws, however far they thought they were. */
    private boolean punish(ServerLevel server, LivingEntity target) {
        if (snatchIn == 0) {
            if (snatchCooldown > 0 || isNoAi() || urgent() || target == null || !Onslaught.feeds(this, target, skill("punish_range"))) return false;
            snatchIn = Onslaught.ALARM_TICKS; snatchCooldown = Onslaught.SNATCH_EVERY; getNavigation().stop(); Onslaught.alarm(server, this); playSound(SoundEvents.RAVAGER_ROAR, 2, 0.8F); return true;
        }
        if (target != null) turnTo(target, 20);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (--snatchIn == 0) { snatching = true; attack(BITE); }
        return true;
    }
    /** One blow's worth of damage: the claws hurt as much as its attribute says; the others, that much more than them. */
    boolean strike(LivingEntity victim) {
        float claws = (float) getAttributeValue(Attributes.ATTACK_DAMAGE), base = (float) Config.PENASYD.damage();
        return BossTargeting.validVictim(this, victim) && victim.hurt(damageSources().mobAttack(this), scaledDamage(claws + switch (Math.abs(entityData.get(ATTACK))) {
            case SCISSORS -> skill("scissors") - base; case BITE -> skill("bite") - base; case TAIL -> skill("tail") - base; default -> 0; }));
    }
    /** The club goes all the way round: everyone about it is struck and thrown outwards. */
    void sweepTail(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TAIL_REACH, 0, TAIL_REACH), entity -> BossTargeting.validVictim(this, entity))) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            if (away.length() > TAIL_REACH + victim.getBbWidth() / 2 || !clearAttackPath(victim) || !strike(victim)) continue;
            away = away.lengthSqr() < 0.01 ? getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
            victim.push(away.x * 1.1, 0.45, away.z * 1.1); victim.hurtMarked = true;
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            sand(server, position().add(Math.cos(angle) * 4, 0.3, Math.sin(angle) * 4), 2, 0.3);
        }
    }
    /** A puff of whatever it stands on. */
    private void sand(ServerLevel server, Vec3 at, int amount, double spread) {
        var floor = server.getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ())); if (floor.isAir()) floor = Blocks.SAND.defaultBlockState();
        server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, floor), at.x, at.y, at.z, amount, spread, spread, spread, 0.15);
    }
    /** Gold dust in the palms. */
    private void glitter(ServerLevel server, int amount) {
        for (int arm = 0; arm < 4; arm++) { Vec3 at = armEmitter(arm, 1); server.sendParticles(LightAreaEffects.GOLD, at.x, at.y, at.z, amount, 0.15, 0.15, 0.15, 0.01); }
    }
    private void turnTo(LivingEntity target, float step) { turnTo(target.position(), step); }
    private void turnTo(Vec3 at, float step) {
        Vec3 direction = at.subtract(position());
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90, step);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    @Override public void tick() {
        if (busy()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            if (isChanneling()) setDeltaMovement(0, burrowStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        updateMotion(); placeParts();
        if (level().isClientSide) return;
        ServerLevel server = (ServerLevel) level(); gilding.tick(server);
        if (!isAlive()) { pursuit.clear(); finishBurrow(); gilding.end(); letGoOfLoot(); return; }
        if (ritualEmergenceTicks > 0 && ritualSurface != null) {
            getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
            double depth = (getBbHeight() + 1) * --ritualEmergenceTicks / CLIMB_TICKS;
            setPos(ritualSurface.add(0, -depth, 0)); hurtMarked = true;
            server.sendParticles(LightAreaEffects.GOLD, ritualSurface.x, ritualSurface.y + 0.6, ritualSurface.z, 15, 1.5, 0.2, 1.5, 0.03);
            if (ritualEmergenceTicks == 0) {
                setPos(ritualSurface); ritualSurface = null; noPhysics = false; setNoGravity(false); castTicks = 0;
                playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.55F);
            }
            return;
        }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) { heal(Config.PENASYD.regeneration()); BossTargeting.acquire(this, server); }
        BossTargeting.validateCurrent(this);
        if (wormCooldown > 0) wormCooldown--;
        if (globalCooldown > 0) globalCooldown--;
        if (snatchCooldown > 0) snatchCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target); lead.watch(target, tickCount);
        if (BossTargeting.afraid(this)) { entityData.set(ATTACK, 0); snatching = false; snatchIn = 0; endCast(); return; }
        if (!isNoAi() && target != null && !isChanneling()) recoverObstacle(server, target);
        if (isChanneling()) {
            snatchIn = 0; int cast = cast(), phase = phase();
            for (int i = castSteps; i > 0 && cast() == cast && phase() == phase; i--) tickCast(server, target);
            return;
        }
        if (entityData.get(ATTACK) != 0) { tickAttack(server, target); return; }
        if (punish(server, target)) return;
        if (isNoAi() || globalCooldown > 0 || target == null || !BossTargeting.validVictim(this, target)) return;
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
    private void fight(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target); float health = getHealth() / getMaxHealth();
        hiddenTicks = super.hasLineOfSight(target) ? 0 : hiddenTicks + 1; stepTicks++;
        if (!wounded && health <= GREED_AT[0]) { wounded = true; step = 0; stepTicks = 0; combo = 0; }
        if (greeds < GREED_AT.length && health <= GREED_AT[greeds]) { greeds++; if (hungry()) { begin(GREED); return; } }
        if (!stormed && health <= STORM_AT) { stormed = true; begin(STORM); return; }
        if (wormCooldown == 0 && (distance > 20 || hiddenTicks > 60) && onSand() && exit(server, target) != null) { begin(SAND_WORM); return; }
        if (storming()) { stepTicks = 0; return; }   // it lets the storm do the rest
        int now = now();
        switch (now) {
            case BLOWS -> { if (combo >= COMBO || stepTicks > STEP_LIMIT) next(); }
            case REST -> begin(REST);
            case SAND_WORM -> { if (onSand() && exit(server, target) != null) begin(SAND_WORM); else next(); }
            case THEFT -> { if (!(target instanceof ServerPlayer player) || !PenasydTheft.worthwhile(player) || stepTicks > STEP_LIMIT) next(); else if (hiddenTicks == 0 && distance <= 5) begin(THEFT); }
            default -> { if (hiddenTicks == 0 && distance <= range(now)) begin(now); else if (stepTicks > STEP_LIMIT) next(); }
        }
    }
    /** From how far away it starts each skill. */
    private static double range(int skill) { return switch (skill) { case GREED_WEB, LANCE, BREATH -> 7; case RUNES -> 12; case VOICE -> VOICE_RANGE - 1; case FUNNEL, FOOL -> 20; case SPEARS, GOLD_BEAM -> 36; default -> 24; }; }
    /** It only feeds where there is gold, or sand to squeeze some out of. */
    private boolean hungry() { return Config.PENASYD.passive("gold_absorption") && (onSand() || PenasydGold.available(this)); }
    void begin(int ability) {
        entityData.set(ATTACK, 0); entityData.set(PHASE, 0); entityData.set(CAST, ability); castTicks = 0; phaseTicks = 0; beam = null; eaten = 0; struck.clear(); snatching = false;
        castClock.start(); phaseClock.start();
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case SAND_WORM -> wormCooldown = 160;
            case REST -> playSound(SoundEvents.WITHER_SKELETON_AMBIENT, 2.5F, 0.4F);
            case CHOKED -> { playSound(SoundEvents.WITHER_SKELETON_HURT, 3, 0.4F); playSound(SoundEvents.CHAIN_BREAK, 2, 0.7F); }
            case THEFT -> playSound(SoundEvents.CHAIN_STEP, 2, 1.5F);
            case LANCE -> playSound(SoundEvents.TRIDENT_RETURN, 2.5F, 0.6F);
            case BREATH -> playSound(SoundEvents.BREEZE_INHALE, 3, 0.5F);
            case VOICE -> playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 2.5F, 0.55F);
            case RUNES -> playSound(SoundEvents.BEACON_POWER_SELECT, 2.5F, 0.7F);
            case RAIN -> playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.5F, 0.6F);
            case STORM -> playSound(SoundEvents.BREEZE_WHIRL, 4, 0.4F);
            default -> { }
        }
    }
    private void phase(int phase) { entityData.set(PHASE, phase); phaseTicks = 0; castClock.settle(); phaseClock.start(); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++; phaseTicks++;
        int ability = cast(), t = castTicks;
        if (ability == RISING) { if (t >= ROAR_TICKS) endCast(); return; }
        if (ability == SAND_WORM && burrowStart != null) { tickBurrow(server, target); return; }
        if (ability == REST || ability == CHOKED) { recover(server, ability); return; }
        if (ability == GREED) { feed(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        switch (ability) {
            case SANDSTORM -> {
                if (t < WAVE_AIM) faceTarget(target);
                if (t == WAVE_AIM) aim(target);
                if (t >= 6 && t < WAVE_GO && t % 2 == 0) for (int arm = 0; arm < 4; arm++) sand(server, armEmitter(arm, 1), 4, 0.25);
                if (t == WAVE_GO) sandstorm(server, way);
                if (t >= 40) endCast();
            }
            case SPEARS -> {
                faceTarget(target);
                if (t < 10) glitter(server, 2);
                if (t == 10) manifestSpears(server);
                int next = t - FIRST_THROW;
                if (next + CATCH >= 0 && (next + CATCH) % THROW_EVERY == 0) { catchSpear(server, (next + CATCH) / THROW_EVERY); way = lead.in(target, CATCH + distanceTo(target) / GoldSpearEntity.SPEED).add(0, target.getBbHeight() / 2, 0); }   // where they are heading now is where it will go
                if (next >= 0 && next % THROW_EVERY == 0) releaseSpear(server, way, next / THROW_EVERY);
                if (t >= FIRST_THROW + (SPEAR_COUNT - 1) * THROW_EVERY + 12) endCast();
            }
            case GOLD_BEAM -> {
                if (t < BEAM_START - 5) faceTarget(target);
                if (t < BEAM_START) glitter(server, 1 + t / 5);
                if (t == BEAM_START) EnergyBeams.startSound(this, 1.15F);
                if (t >= BEAM_START && t <= BEAM_END) { int since = t - BEAM_START; beam(server, target, since % BEAM_PULSE == 0 && since / BEAM_PULSE < BEAM_PULSES); }
                if (t >= 110) endCast();
            }
            case SAND_WORM -> { faceTarget(target); if (t == DIVE && !startBurrow(server, target)) endCast(); }
            case GREED_WEB -> {
                if (t < WEB_SLAM) faceTarget(target);
                if (t >= 6 && t < 18) glitter(server, 2);
                if (t == WEB_SLAM) {   // the four palms strike the ground
                    greedWeb(server); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
                    for (int arm = 0; arm < 4; arm++) sand(server, armEmitter(arm, 1), 20, 0.5);
                }
                if (t >= 40) endCast();
            }
            case THEFT -> {
                if (t < GRAB - 5) turnTo(target, 14);
                if (t == GRAB - 5) aim(target);
                if (t == GRAB - 3) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.8F);
                if (t == GRAB) grab(server, target);
                if (t >= THEFT_END) endCast();
            }
            case LANCE -> tickLance(server, target);
            case BREATH -> tickBreath(server, target);
            case VOICE -> {
                turnTo(target, 8);
                if (t == VOICE_START) playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2.5F, 0.6F);
                if (t > VOICE_START && t % 10 == 5) playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.5F, 0.5F + (t % 20) * 0.02F);
                if (t >= VOICE_START) for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(VOICE_RANGE), this::charms)) {
                    if (victim instanceof net.minecraft.world.entity.player.Player) continue;   // their own client walks them: see PenasydVision
                    Vec3 to = position().subtract(victim.position()).multiply(1, 0, 1); if (to.length() > ARMS_LENGTH) { to = to.normalize().scale(0.2); victim.setDeltaMovement(to.x, victim.getDeltaMovement().y, to.z); }
                }
                if (t >= VOICE_END) { endCast(); attack(SCISSORS); }   // and at the end of it, the blow
            }
            case FUNNEL -> {
                faceTarget(target);
                if (t == 2) { PenasydSpellEntity.cast(server, UCDM.SAND_FUNNEL.get(), this, ground(server, target.position()), SandFunnelEntity.WARNING + SandFunnelEntity.PULLS + SandFunnelEntity.CLOSE); playSound(SoundEvents.SAND_BREAK, 3, 0.4F); }
                if (t >= FUNNEL_END) endCast();
            }
            case FOOL -> { faceTarget(target); if (t == TOSS) tossCoins(server, target); if (t >= FOOL_END) endCast(); }
            case RAIN -> { faceTarget(target); if (t == RAIN_CALL) rain(server, target); if (t >= RAIN_END) endCast(); }
            case RUNES -> {
                turnTo(target, 8);
                if (t == RUNES_START) playSound(SoundEvents.BEACON_ACTIVATE, 2.5F, 0.8F);
                if (t == RUNES_STOP) playSound(SoundEvents.BEACON_DEACTIVATE, 2, 1.1F);
                if (t >= RUNES_END) endCast();
            }
            case STORM -> {
                faceTarget(target); if (t < 30) sand(server, position().add(0, 0.5, 0), 8, 1.6);
                if (t == STORM_CALL) storm = PenasydSpellEntity.cast(server, UCDM.STORM_EYE.get(), this, ground(server, target.position()), StormEyeEntity.GATHER + StormEyeEntity.BLOWS + StormEyeEntity.SETTLE);
                if (t == 32) playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.55F);
                if (t >= STORM_END) endCast();
            }
            default -> endCast();
        }
    }
    /** Spent or choking: it does nothing it had planned. */
    private void recover(ServerLevel server, int ability) {
        Vec3 mouth = mouth(1);
        if (ability == REST && castTicks % 15 == 8) { sand(server, mouth, 4, 0.12); playSound(SoundEvents.HORSE_BREATHE, 1.4F, 0.4F); }
        if (ability == CHOKED && (castTicks == 5 || castTicks == 11 || castTicks == 18)) {
            server.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET)), mouth.x, mouth.y, mouth.z, 12, 0.15, 0.15, 0.15, 0.15);
            playSound(SoundEvents.WITHER_SKELETON_HURT, 2, 0.45F);
        }
        if (castTicks >= (ability == REST ? Onslaught.rest(skill("rest_seconds"), Onslaught.pressed(this)) : CHOKED_TICKS)) endCast();
    }
    /** The nearest ground under a point. */
    private Vec3 ground(ServerLevel server, Vec3 at) {
        Vec3 from = at.add(0, 0.5, 0);
        return server.clip(new ClipContext(from, from.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }
    /** From now on it looks no more: that is the way it will go. */
    private void aim(LivingEntity target) {
        faceTarget(target); way = target.position().subtract(position()).multiply(1, 0, 1); way = way.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : way.normalize();
    }

    // --- Greed: five bites of the gold around it, or of the dust it squeezes out of the sand; any blow makes it choke ---
    private void feed(ServerLevel server) {
        float most = skill("greed_heal");
        if (castTicks % 3 == 0) for (int i = 0; i < 3; i++) {   // gold dust running up to its mouth
            double a = castTicks * 0.5 + i * 2.1, r = 2.6 * (1 - castTicks % 12 / 12.0) + 0.4; server.sendParticles(LightAreaEffects.GOLD, getX() + Math.cos(a) * r, getY() + 0.4 + castTicks % 12 * 0.32, getZ() + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0);
        }
        if (castTicks >= FIRST_BITE && (castTicks - FIRST_BITE) % BITE_EVERY == 0 && castTicks < FIRST_BITE + BITES * BITE_EVERY && eaten < most) {
            float bite = Math.min(most / BITES, most - eaten), healed = PenasydGold.bite(this, bite);
            if (healed == 0 && onSand() && Config.PENASYD.passive("gold_absorption")) { healed = bite / 2; heal(healed); }
            eaten += healed;
            if (healed > 0) { Vec3 mouth = mouth(1); server.sendParticles(LightAreaEffects.GOLD, mouth.x, mouth.y, mouth.z, 14, 0.3, 0.3, 0.3, 0.03); playSound(SoundEvents.GENERIC_EAT, 2, 0.5F); playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1, 0.65F); }
        }
        if (castTicks >= GREED_END) endCast();
    }

    // --- Light Fingers ---
    private void grab(ServerLevel server, LivingEntity target) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (!(target instanceof ServerPlayer player) || !prey(player) || to.length() > 5.5 || to.length() > 1 && to.normalize().dot(way) < 0.77 || !clearAttackPath(player)) return;
        var image = PenasydTheft.steal(this, player, Math.round(skill("theft_seconds") * 20)); if (image.isEmpty()) return;
        robbed = player.getUUID(); lootBlows = 0; entityData.set(LOOT, image);
        server.sendParticles(LightAreaEffects.GOLD, player.getX(), player.getY() + 1, player.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        playSound(SoundEvents.ITEM_PICKUP, 2.5F, 0.5F); playSound(SoundEvents.WITHER_SKELETON_AMBIENT, 2.5F, 0.75F);
    }

    // --- King's Lance: three long thrusts, each where its prey was heading a moment before ---
    private void tickLance(ServerLevel server, LivingEntity target) {
        for (int thrust : THRUSTS) {
            if (castTicks > thrust || castTicks <= thrust - 20 && thrust != THRUSTS[0]) continue;
            if (castTicks < thrust - LANCE_AIM && castTicks > thrust - 14) turnTo(lead.in(target, (thrust - castTicks) / Onslaught.QUICK), 20);
            if (castTicks == thrust - LANCE_AIM) { turnTo(lead.in(target, LANCE_AIM / Onslaught.QUICK), 180); way = Vec3.directionFromRotation(0, yBodyRot); playSound(SoundEvents.CHAIN_STEP, 2, 0.6F); }
            if (castTicks == thrust - 2) playSound(SoundEvents.TRIDENT_THROW.value(), 2.5F, 0.5F);
            if (castTicks != thrust) continue;
            Vec3 side = new Vec3(-way.z, 0, way.x), tip = position().add(way.scale(LANCE_REACH));
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), tip).inflate(2, 0, 2).expandTowards(0, 4, 0).expandTowards(0, -1.5, 0), this::prey)) {
                Vec3 to = victim.position().subtract(position()); double ahead = to.dot(way), half = victim.getBbWidth() / 2;
                if (ahead < 0.3 || ahead > LANCE_REACH + half || Math.abs(to.dot(side)) > 0.75 + half || !clearAttackPath(victim) || !wound(victim, "kings_lance")) continue;
                victim.push(way.x * 0.7, 0.2, way.z * 0.7); victim.hurtMarked = true;
            }
            Vec3 palm = armEmitter(0, 1), along = palm.subtract(armEmitter(1, 1)).normalize(); for (int i = 0; i < 9; i++) { Vec3 at = palm.add(along.scale(i * 0.5)); server.sendParticles(LightAreaEffects.GOLD, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0); }
            sand(server, position().add(way.scale(3)), 14, 0.5);
        }
        if (castTicks >= LANCE_END) endCast();
    }

    // --- Golden Statue: a breath that turns whoever it touches to gold for a moment; a shield stops it ---
    private void tickBreath(ServerLevel server, LivingEntity target) {
        if (castTicks < BREATH_AIM) turnTo(target, 14);
        if (castTicks == BREATH_AIM) {
            turnTo(target, 180); Vec3 to = target.getBoundingBox().getCenter().subtract(getX(), getY() + 4, getZ()); way = to.normalize();
        }
        if (castTicks >= BREATH_AIM) setXRot(Mth.clamp((float) -Math.toDegrees(Math.asin(way.y)), -30, 50));   // looking ahead would level its head again
        if (castTicks == BREATH_START) { playSound(SoundEvents.BREEZE_SHOOT, 3, 0.4F); playSound(SoundEvents.ENDER_DRAGON_SHOOT, 1.6F, 1.3F); }
        if (castTicks >= BREATH_START && castTicks < BREATH_STOP) {
            Vec3 mouth = mouth(1);
            for (int i = 0; i < 5; i++) { double far = 1 + random.nextDouble() * (BREATH_REACH - 1); Vec3 at = mouth.add(way.scale(far)); server.sendParticles(PenasydSpellEntity.DUST, at.x, at.y, at.z, 3, far * 0.16, far * 0.12, far * 0.16, 0.02); }
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth.add(way.scale(BREATH_REACH))).inflate(5), this::prey)) {
                if (struck.contains(victim) || !breathed(victim) || !clearAttackPath(victim)) continue;
                struck.add(victim);
                if (!Jets.stopped(victim, position()) && wound(victim, "golden_breath")) gilding.turn(server, victim, Math.round(skill("statue_seconds") * 20));
            }
        }
        if (castTicks >= BREATH_END) endCast();
    }
    private boolean breathed(LivingEntity victim) {
        Vec3 flat = way.multiply(1, 0, 1).normalize(), to = victim.position().subtract(position()).multiply(1, 0, 1); double far = to.length();
        return far <= BREATH_REACH + 1 && Math.abs(victim.getY() - getY()) < 4 && (far < 0.8 || to.normalize().dot(flat) >= Math.cos(Math.toRadians(BREATH_CONE)));
    }

    // --- Voice of Greed: their legs walk to it by themselves; walking away cancels it out ---
    public boolean charms(LivingEntity victim) {
        return cast() == VOICE && castAge(0) >= VOICE_START && castAge(0) < VOICE_END && distanceTo(victim) <= VOICE_RANGE && prey(victim)
                && level().clip(new ClipContext(mouth(1), victim.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    // --- Fool's Gold and the Rain of Spears ---
    private void tossCoins(ServerLevel server, LivingEntity target) {
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 5; i++) {
            double a = turn + i * Math.PI * 2 / 5, r = 2.8 + i % 2 * 1.9;
            FoolsGoldEntity.toss(server, this, armEmitter(i % 4, 1), ground(server, target.position().add(Math.cos(a) * r, 1, Math.sin(a) * r)));
        }
        playSound(SoundEvents.CHAIN_PLACE, 3, 1.6F);
    }
    private void rain(ServerLevel server, LivingEntity target) {
        double turn = random.nextDouble() * Math.PI * 2; Vec3 middle = lead.in(target, RAIN_FALLS);
        for (int i = 0; i < 8; i++) {   // one where its prey is heading, seven around, each a little after the last
            double a = turn + i * 2.4, r = i == 0 ? 0 : 2.6 + i * 0.75;
            var circle = PenasydSpellEntity.cast(server, UCDM.GOLD_RAIN.get(), this, ground(server, middle.add(Math.cos(a) * r, 1, Math.sin(a) * r)), 80); if (circle != null) circle.fall(RAIN_FALLS + i * 3);
        }
    }

    private void endCast() {
        int ended = cast();
        if (ended == GOLD_BEAM && castTicks >= BEAM_START && castTicks < BEAM_END) EnergyBeams.stopSound(this);
        finishBurrow(); if (ended == SPEARS) discardStagedSpears(); entityData.set(CAST, 0); entityData.set(PHASE, 0); globalCooldown = BREATH_BETWEEN; beam = null; setXRot(0);
        if (ended == SAND_WORM) hiddenTicks = 0;
        if (ended != 0 && ended == now()) next();
    }
    private void discardStagedSpears() {
        if (level() instanceof ServerLevel server) for (UUID id : spears) {
            Entity entity = server.getEntity(id); if (entity instanceof GoldSpearEntity spear && spear.isStaged()) spear.discard();
        }
        spears.clear();
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(0);
    }
    void sandstorm(ServerLevel server, Vec3 way) {
        var wave = PenasydSpellEntity.cast(server, UCDM.SAND_WAVE.get(), this, position().add(way.scale(getBbWidth() / 2 + 1)), SandWaveEntity.LASTS); if (wave != null) wave.aim(way);
        playSound(SoundEvents.SAND_BREAK, 3, 0.5F);
    }
    void manifestSpears(ServerLevel server) {
        discardStagedSpears(); int count = SPEAR_COUNT;
        for (int i = 0; i < count; i++) {
            var spear = UCDM.GOLD_SPEAR.get().create(server); if (spear == null) continue;
            double angle = i * Math.PI * 2 / count;
            spear.setOwner(this); spear.setStaged(true); spear.orbit(this, angle, 3.5 + i % 2 * 0.8);
            server.addFreshEntity(spear); spears.add(spear.getUUID());
        }
    }
    /** The arm that will throw it calls the next spear to its hand. */
    private void catchSpear(ServerLevel server, int index) {
        if (index < spears.size() && server.getEntity(spears.get(index)) instanceof GoldSpearEntity spear && spear.isStaged()) spear.hold(index % 4);
    }
    void releaseSpear(ServerLevel server, Vec3 at, int index) {
        if (index >= spears.size()) return;
        var entity = server.getEntity(spears.get(index));
        if (entity instanceof GoldSpearEntity spear && spear.isStaged()) {
            Vec3 hand = armEmitter(index % 4, 1); spear.setPos(hand.x, hand.y, hand.z);
            spear.launch(at.subtract(spear.position()));
            playSound(SoundEvents.TRIDENT_THROW.value(), 2, 0.6F);
        }
    }
    void goldenBeam(ServerLevel server, LivingEntity target) { beam = null; beam(server, target, true); }
    /** Four beams that meet where they aim and go on as one: stopped by any wall, slower to turn than their prey to run, and they only hurt at each pulse. */
    private void beam(ServerLevel server, LivingEntity target, boolean pulse) {
        if (beam == null) faceTarget(target);
        Vec3 origin = position().add(BodyPart.offset(yBodyRot, 0, 3.7, 0.9)), to = target.getBoundingBox().getCenter().subtract(origin), aim = to.normalize();
        if (beam == null) beam = aim;
        else {
            double apart = Math.acos(Mth.clamp(beam.dot(aim), -1, 1)), most = BEAM_SWEEP / Math.max(2, to.length());
            beam = apart <= most ? aim : beam.scale(Math.sin(apart - most)).add(aim.scale(Math.sin(most))).normalize();
        }
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(beam.z, beam.x)) - 90); setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        Vec3 meet = stopped(server, origin, origin.add(beam.scale(Mth.clamp(to.length(), 4, BEAM_RANGE)))), end = stopped(server, meet.subtract(beam.scale(0.05)), origin.add(beam.scale(BEAM_RANGE)));
        var origins = new ArrayList<Vec3>(); for (int arm = 0; arm < 4; arm++) origins.add(armEmitter(arm, 1));
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new GoldBeamPayload(getId(), origins, meet, end));
        if (!pulse) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(2), entity -> prey(entity) || entity instanceof MonochromaticEntity)) {
            var body = victim.getBoundingBox().inflate(0.25); boolean lit = body.contains(origin) || body.clip(origin, end).isPresent();
            for (Vec3 palm : origins) lit |= body.contains(palm) || body.clip(palm, stopped(server, palm, meet)).isPresent();
            if (!lit) continue;
            Vec3 motion = victim.getDeltaMovement(); boolean marked = victim.hurtMarked;
            EnergyBeams.hit(this, victim, origin, scaledDamage(skill("gold_beam")), 0);
            victim.setDeltaMovement(motion); victim.hurtMarked = marked;   // it burns, but it does not shove: whoever runs keeps running
        }
    }
    private Vec3 stopped(ServerLevel server, Vec3 from, Vec3 to) { return server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation(); }
    void greedWeb(ServerLevel server) {
        PenasydSpellEntity.cast(server, UCDM.GREED_WEB.get(), this, position(), GreedWebEntity.WARNING + GreedWebEntity.LASTS + GreedWebEntity.FADE); playSound(SoundEvents.CHAIN_PLACE, 3, 0.5F);
    }

    // --- Sand worm: under the sand and out of it beside its prey, who sees it swell first ---
    /** Where it would come out: under its prey (or where it is heading), or as near as there is sand. */
    private Vec3 exit(ServerLevel server, LivingEntity target) { return exit(server, target, target.position()); }
    private Vec3 exit(ServerLevel server, LivingEntity target, Vec3 around) {
        for (int i = 0; i < 9; i++) {
            Vec3 at = i == 0 ? around : around.add(Vec3.directionFromRotation(0, target.getYRot() + i * 90).scale(i < 5 ? 2 : 4.5)), landing = BossMovement.nearbyLanding(server, this, at);
            if (landing != null && Math.abs(landing.y - target.getY()) < 6 && server.getBlockState(BlockPos.containing(landing).below()).is(net.minecraft.tags.BlockTags.SAND)) return landing;
        }
        return null;
    }
    boolean startBurrow(ServerLevel server, LivingEntity target) {
        if (!onSand() || exit(server, target) == null) return false;
        burrowStart = position(); burrowEnd = burrowStart; burrowWasNoGravity = isNoGravity();
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO); return true;
    }
    private void tickBurrow(ServerLevel server, LivingEntity target) {
        double depth = getBbHeight() + 3;   // its raised claws go under too
        int swells = SandMoundEntity.SWELL;
        if (phase() == 0) {
            setPos(burrowStart.add(0, -depth * (castTicks - DIVE) / (double) (UNDER - DIVE), 0)); stir(server, burrowStart);
            if (castTicks == DIVE + 1) playSound(SoundEvents.SAND_BREAK, 3, 0.45F);
            if (castTicks >= UNDER) {   // where they are heading now is where it will come out
                Vec3 out = target == null ? null : exit(server, target, lead.in(target, swells + 3)); if (out == null && target != null) out = exit(server, target); if (out != null) burrowEnd = out;
                PenasydSpellEntity.cast(server, UCDM.SAND_MOUND.get(), this, burrowEnd, swells + SandMoundEntity.FALL);
                setPos(burrowEnd.add(0, -depth, 0)); phase(1);
            }
        } else if (phase() == 1) {
            if (target != null) faceTarget(target);
            if (phaseTicks >= swells) { phase(2); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5F, 0.6F); playSound(SoundEvents.SAND_BREAK, 3, 0.4F); }
        } else {
            setPos(burrowEnd.add(0, -depth * Math.pow(1 - Math.min(1, phaseTicks / 6.0), 1.5), 0)); if (phaseTicks <= 6) stir(server, burrowEnd);
            if (phaseTicks == 3) for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(burrowEnd, burrowEnd).inflate(BURST_REACH + 1, 4, BURST_REACH + 1), this::prey))
                if (victim.position().subtract(burrowEnd).horizontalDistance() <= BURST_REACH + victim.getBbWidth() / 2 && wound(victim, "sand_worm")) { victim.push(0, 0.85, 0); victim.hurtMarked = true; }
            if (phaseTicks >= BURST) { setPos(burrowEnd); endCast(); return; }
        }
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
    }
    private void stir(ServerLevel server, Vec3 hole) {
        server.sendParticles(LightAreaEffects.GOLD, hole.x, hole.y + 0.5, hole.z, 6, 1, 0.2, 1, 0.03);
        PenasydSpellEntity.sand(server, hole.x, hole.y + 0.2, hole.z, 24, 1.1, 0.2, 0.3);
    }
    /** From one hole to the other it is simply gone: no gliding in between. */
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (entityData.get(CAST) == SAND_WORM && Math.hypot(x - getX(), z - getZ()) > 2) moveTo(x, y, z, yaw, pitch);
        super.lerpTo(x, y, z, yaw, pitch, steps);
    }
    /** Half buried, what shows of it is lit by the open air above, not by the dark its body is in. */
    @Override public Vec3 getLightProbePosition(float partial) {
        Vec3 at = super.getLightProbePosition(partial);
        if (entityData.get(CAST) == SAND_WORM || entityData.get(CAST) == RISING)
            for (int i = 0; i < 12 && level().getBlockState(BlockPos.containing(at)).isSolidRender(level(), BlockPos.containing(at)); i++) at = at.add(0, 1, 0);
        return at;
    }
    private void finishBurrow() {
        if (burrowStart == null) return;
        setPos(phase() > 0 ? burrowEnd : burrowStart); noPhysics = false; setNoGravity(burrowWasNoGravity); setDeltaMovement(Vec3.ZERO);
        burrowStart = null; burrowEnd = null;
    }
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
    @Override public boolean hurt(DamageSource source, float damage) {
        if (ritualEmergenceTicks > 0 && !source.is(DamageTypes.GENERIC_KILL)) return false;
        if (Config.PENASYD.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.getEntity() instanceof PenasydEntity
                || source.getDirectEntity() instanceof GoldSpearEntity)) return false;
        float before = getHealth(); boolean hit = super.hurt(source, damage); if (!hit) return false;
        BossTargeting.revealAggressor(this, source);
        if (level() instanceof ServerLevel server && isAlive() && getHealth() < before && source.getEntity() instanceof LivingEntity attacker && attacker != this) struckBy(server, attacker);
        return true;
    }
    /** What a blow undoes: its greed and its theft; and what its runes give back for it. */
    private void struckBy(ServerLevel server, LivingEntity attacker) {
        if (cast() == GREED) begin(CHOKED);
        if (robbed != null && ++lootBlows >= PenasydTheft.BLOWS) letGoOfLoot();   // and its owner has it back on their next tick
        if (!burning() || !prey(attacker)) return;
        Vec3 chest = position().add(0, 3.7, 0), to = attacker.getBoundingBox().getCenter().subtract(chest);
        for (int i = 1; i <= 8; i++) { Vec3 at = chest.add(to.scale(i / 8.0)); server.sendParticles(LightAreaEffects.GOLD, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0); }
        attacker.hurt(damageSources().indirectMagic(this, this), scaledDamage(skill("burning_runes"))); playSound(SoundEvents.BELL_BLOCK, 2.5F, 0.6F);
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.PENASYD.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.PENASYD.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_SKELETON_HURT; }
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 0.5F); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "penasyd"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); finishBurrow(); gilding.end(); if (reason.shouldDestroy()) discardStagedSpears(); bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putInt("GlobalCooldown", globalCooldown); if (cast() == RISING) tag.putInt("RoarTicks", castTicks + 1);
        tag.putInt("FightStep", step); tag.putInt("FightTicks", stepTicks); tag.putBoolean("Wounded", wounded); tag.putBoolean("Stormed", stormed); tag.putInt("Greeds", greeds);
        if (ritualSurface != null) {
            tag.putInt("RitualEmergenceTicks", ritualEmergenceTicks);
            tag.putDouble("RitualSurfaceX", ritualSurface.x); tag.putDouble("RitualSurfaceY", ritualSurface.y); tag.putDouble("RitualSurfaceZ", ritualSurface.z);
        }
        if (burrowStart != null) {   // under the sand: it will be found standing where it was going
            Vec3 out = phase() > 0 ? burrowEnd : burrowStart;
            tag.putDouble("BurrowEndX", out.x); tag.putDouble("BurrowEndY", out.y); tag.putDouble("BurrowEndZ", out.z);
            tag.putBoolean("Burrowing", true); tag.putBoolean("BurrowGravity", burrowWasNoGravity);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); globalCooldown = tag.getInt("GlobalCooldown");
        // a skill cut short by leaving the world is not taken up again: it goes on from that step of the order
        wounded = tag.getBoolean("Wounded"); stormed = tag.getBoolean("Stormed"); greeds = tag.getInt("Greeds");
        step = Mth.clamp(tag.getInt("FightStep"), 0, order().length - 1); stepTicks = tag.getInt("FightTicks");
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SPEED);   // slower than before 0.99.0
        if (tag.contains("RoarTicks")) { entityData.set(CAST, RISING); castTicks = tag.getInt("RoarTicks") - 1; }
        ritualEmergenceTicks = tag.getInt("RitualEmergenceTicks");
        if (ritualEmergenceTicks > 0) {
            ritualSurface = new Vec3(tag.getDouble("RitualSurfaceX"), tag.getDouble("RitualSurfaceY"), tag.getDouble("RitualSurfaceZ"));
            noPhysics = true; setNoGravity(true);
        }
        if (tag.getBoolean("Burrowing")) { setPos(tag.getDouble("BurrowEndX"), tag.getDouble("BurrowEndY"), tag.getDouble("BurrowEndZ")); setNoGravity(tag.getBoolean("BurrowGravity")); }
    }
}
