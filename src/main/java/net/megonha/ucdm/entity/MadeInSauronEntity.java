package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.network.BossBarAdaptationPayload;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.LightMarkPayload;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Made In Sauron: a lava dragon-lizard of 4000 health. Everything it does happens when its model does it: each bite, thrust
 * of the horns, claw, sweep of the tail and stomp wounds (400, its base damage) on the tick of the contact and only what
 * the head, claws or tail reaches, and each skill goes off on the beat of its own animation. It walks upright and gallops on
 * all fours, as it also lands, dashes, breathes fire and brings the ground down. The gait follows the ground it covers. Head,
 * neck and tail have hitboxes of their own, wherever the animation under way has them (see ModelPaths).
 */
public class MadeInSauronEntity extends Monster implements Releases.Caster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SAURON, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.SAURON_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.INT);
    static final int FLAME = 1, FIREBALLS = 2, QUAKE = 3, PULL = 4, PUSH = 5, THUNDER = 6, METEORS = 7, LEAP = 8, DASH = 9, ABILITIES = 10,
            DAZED = 10;   // not a skill: what a dash into something too dense leaves it
    /** The renderer draws the model 2.15 times its size: some 16 blocks from the snout to the tip of the tail, 8 up to the horns. */
    public static final float SCALE = 2.15F;
    private static final ModelPaths PATHS = new ModelPaths("made_in_sauron");
    /** Ticks each skill's animation lasts (the leap ends LEAP_RECOVERY ticks after it lands), and the beats on which it acts. */
    private static final int[] CAST_LENGTH = {0, 72, 50, 64, 60, 46, 58, 108, Integer.MAX_VALUE, 23, 44};
    static final int FLAME_START = 22, FLAME_END = 58, QUAKE_HIT = 46, PULL_HIT = 32, PUSH_HIT = 18, THUNDER_HIT = 40, LEAP_LAUNCH = 18, LEAP_STRETCH = 26, LEAP_RECOVERY = 44,
            SHOCK_END = 52, SHOCK_GAP = 3, DASH_LAUNCH = 5, DASH_LAND = 14;
    /** The landing animation begins with it still in the air: the paws touch the ground four ticks into it. */
    public static final int LAND_CONTACT = 4;
    private static final int[] SPITS = {19, 28, 37}, METEOR_CALLS = {24, 40, 56, 72, 88}, QUAKE_STEPS = {13, 25};

    // --- Physical attacks ---
    public static final int BITE = 1, HORNS = 2, CLAW = 3, TAIL = 4, STOMP = 5;
    private static final int[] ATTACK_LENGTH = {0, 23, 28, 23, 29, 36};
    static final int[] ATTACK_HIT = {0, 11, 14, 12, 16, 20};
    /** How far, from the middle of its body, the jaws, the horns, a hand and the tail reach. */
    public static final double BITE_REACH = 8.1, HORNS_REACH = 8.6, CLAW_REACH = 5.7, TAIL_REACH = 10.8, STOMP_RADIUS = 7;
    /** The attack under way (0: none), negative when mirrored: with the left paw, or the tail toward its left. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.INT);
    private final java.util.Set<Entity> struck = new java.util.HashSet<>();
    private int attackTicks, attackCooldown, tailCooldown, stompCooldown;
    private final BodyPart head = new BodyPart(this, 2.3F, 2.2F), neck = new BodyPart(this, 2.1F, 2.9F), tail = new BodyPart(this, 2F, 1.8F),
            tailMiddle = new BodyPart(this, 1.7F, 1.4F), tailEnd = new BodyPart(this, 1.4F, 1.2F);
    private final BodyPart[] parts = {head, neck, tail, tailMiddle, tailEnd};
    private static final int QUAKE_RADIUS = 16;
    private static final int LEAP_RADIUS = 12, LEAP_MIN_FLIGHT = 20, LEAP_MAX_FLIGHT = 40;
    /** Gravity: how far round it the push reaches and how far it throws; how many ticks a pull lasts held by something it cannot break. */
    static final double PUSH_RADIUS = 13, PUSH_DISTANCE = 40;
    private static final int PULL_TICKS = 100, PULL_STUCK = 15, PUSH_TICKS = 40;
    /** Electrokinesis: from the paws to its prey, and from each one shocked to the next, each time a little weaker. */
    static final double SHOCK_RANGE = 24, SHOCK_JUMP = 9;
    static final int SHOCK_CHAIN = 8;
    static final float SHOCK_LOSS = 0.85F;
    /** The breath: how far it goes and how fast the fire flies out, in blocks a tick. */
    public static final double FLAME_RANGE = 24, FLAME_SPEED = 3;
    /** Blocks so dense that dashing into them stuns it: bedrock, titanium, tungsten and beyond (not obsidian, nor netherite). */
    public static final TagKey<Block> STUNNING = BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stuns_made_in_sauron"));
    private static final double FIREBALL_SPACING = 3.0;
    private static final DustParticleOptions RED_GRAVITY = new DustParticleOptions(new Vector3f(1F, 0.15F, 0.1F), 2.5F),
            BLUE_GRAVITY = new DustParticleOptions(new Vector3f(0.2F, 0.5F, 1F), 2.5F), EMBER = new DustParticleOptions(new Vector3f(1F, 0.55F, 0.1F), 1.6F),
            STARS = new DustParticleOptions(new Vector3f(1F, 0.92F, 0.35F), 1.4F);
    static final int PULL_COLOR = 0x3C8CFF, PUSH_COLOR = 0xFF2A1E;   // blue pull, red push
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
    private final Map<String, Adaptation> adaptations = new HashMap<>();
    private final Map<UUID, GravityFlight> flights = new HashMap<>();
    private final ArrayDeque<BlockPos> terrainQueue = new ArrayDeque<>();
    final int[] cooldowns = new int[ABILITIES];
    private int castTicks, globalCooldown = 60, unreachableTicks;
    private float recentDamage;
    private Vec3 previousPosition = Vec3.ZERO;
    private BlockPos quakeCenter;
    private final BossPursuitActivity pursuitActivity = new BossPursuitActivity();
    private Vec3 leapStart, leapDestination;
    private int leapFlightTicks, leapFlight = LEAP_MAX_FLIGHT;
    private double leapHeight;
    private boolean leapWasNoGravity, landingCalled;
    /** The tick of the cast on which the leap hit the ground (0: not yet). */
    private int leapImpact;
    private Vec3 dashStep = Vec3.ZERO;
    /** Where the snout pointed on each of the last ticks of the breath, newest first: far out, the fire is still where it pointed before. */
    private final ArrayDeque<Vec3> jet = new ArrayDeque<>();
    /** Where its prey was a tick ago and how it has been moving, for the meteors that go to meet it. */
    private Vec3 preyAt, preyMotion = Vec3.ZERO;
    /** Until this tick of its life, prey it has just pulled over is to be bitten or gored. */
    private int comboUntil;
    /** Server: ticks off the ground, and ticks it still braces after a landing. */
    private int airborne, bracing;
    /** Whether it left the ground with a jump, and not off a ledge. */
    private boolean hopping;
    final BossFall fall = new BossFall();

    public MadeInSauronEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 1000;
        setPersistenceRequired();
        Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public boolean isCasting() { return entityData.get(CAST) != 0; }
    /** The skill under way (0: none), and the physical attack. */
    public int cast() { return entityData.get(CAST); }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when the attack goes as animated (the right paw, the tail ending at its right), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @javax.annotation.Nullable public String acting() {
        String mirrored = side() > 0 ? "" : "_m";
        switch (attack()) {
            case BITE: return "attack_bite"; case HORNS: return "attack_horns"; case CLAW: return "attack_claw" + mirrored; case TAIL: return "attack_tail" + mirrored; case STOMP: return "attack_stomp";
            default: break;
        }
        return switch (cast()) {
            case FLAME -> "skill_flame"; case FIREBALLS -> "skill_fireballs"; case QUAKE -> "skill_quake"; case PULL -> "skill_pull"; case PUSH -> "skill_push";
            case THUNDER -> "skill_thunder"; case METEORS -> "skill_meteors"; case DASH -> "dash"; case DAZED -> "dazed";
            // the leap: crouch and take-off, stretched out for as long as it flies, and the landing as it comes down
            case LEAP -> (level().isClientSide ? leapLanded != 0 : leapImpact > 0) ? "skill_leap_land" : actingSince() < LEAP_STRETCH ? "skill_leap" : "skill_leap_air";
            default -> null;
        };
    }
    /** Ticks since that attack or skill began. */
    private int actingSince() { return level().isClientSide ? tickCount - (attack() != 0 ? attackStarted : castStarted) : attack() != 0 ? attackTicks : castTicks; }
    /** How far into {@code animation}, the one from {@link #acting()}, it is, in ticks. */
    public int actingTicks(String animation) {
        return switch (animation) {
            case "skill_leap_land" -> level().isClientSide ? tickCount - leapLanded : castTicks - leapImpact + LAND_CONTACT;
            case "skill_leap_air" -> actingSince() - LEAP_STRETCH;
            default -> actingSince();
        };
    }
    /** 0 standing or walking upright, 1 galloping on all fours: how low its hitboxes are when nothing else moves it. */
    private float lowered;
    /** Where a point of the model is this tick: blocks to its right, up and ahead. */
    private Vec3 onModel(String point) {
        String animation = acting();
        if (animation != null) return PATHS.at(animation, point, actingTicks(animation));
        Vec3 calm = PATHS.at("idle", point, isFrozen() ? 0 : tickCount);
        return lowered <= 0 ? calm : calm.lerp(PATHS.at("run", point, tickCount), lowered);
    }
    private void placeParts() {
        lowered = net.minecraft.util.Mth.approach(lowered, Math.hypot(getX() - xo, getZ() - zo) > 0.19 && acting() == null ? 1 : 0, 0.2F);
        place(head, "cabeca"); place(neck, "pescoco"); place(tail, "cauda_1"); place(tailMiddle, "cauda_2"); place(tailEnd, "cauda_3");
    }
    private void place(BodyPart part, String point) { Vec3 at = onModel(point); part.place(at.x, at.y, at.z); }
    @Override public void aiStep() { super.aiStep(); placeParts(); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4000)
                .add(Attributes.ATTACK_DAMAGE, 400).add(Attributes.ARMOR, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.425).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0);
        builder.define(ATTACK, 0);
        builder.define(FROZEN, false);
        builder.define(ADAPTED, 0);
    }

    // --- Inert in the Laboratório Maximus's cryogenic chamber (see MaximusLabFeature) ---
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.BOOLEAN);
    public boolean isFrozen() { return entityData.get(FROZEN); }
    /** Put to sleep in the cryogenic chamber: it does not move, think, make a sound, show its boss bar or take damage. */
    public void freeze() { entityData.set(FROZEN, true); setTarget(null); getNavigation().stop(); setDeltaMovement(Vec3.ZERO); }
    /** Woken up: the boss bar appears to everyone nearby and it turns on whoever woke it. */
    public void thaw(@javax.annotation.Nullable LivingEntity waker) {
        if (!isFrozen()) return;
        entityData.set(FROZEN, false);
        if (level() instanceof ServerLevel server) {
            for (ServerPlayer player : server.getPlayers(p -> p.distanceToSqr(this) < 128 * 128)) showBar(player);
            if (waker != null && !(waker instanceof Player player && (player.isCreative() || player.isSpectator()))) setTarget(waker);
            globalCooldown = 40;
        }
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0 && bracing == 0) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                // goals are only weighed every other tick, so this one may still be running a tick into an attack or a skill
                if (attack() != 0 || cast() != 0 || attackCooldown > 0 || !getSensing().hasLineOfSight(target)) return;
                int kind = chooseAttack(target);
                if (kind != 0) startAttack(kind, target);
                else if (withinReach(target)) turnTo(target, 8);   // too far round for the jaws: it wheels about
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 32));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    private boolean withinReach(LivingEntity target) {
        return flatDistance(target) <= BITE_REACH + target.getBbWidth() / 2 && level(target);
    }
    private double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over its head nor under its feet. */
    private boolean level(Entity entity) { return entity.getY() < getY() + 8 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    /** 1 when it is straight ahead of the body, 0 at its side, -1 behind it. */
    private double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }
    private void turnTo(Entity target, float step) { turn(target, step, 0); }
    /** Turns so the target ends up {@code round} degrees away from straight ahead. */
    private void turn(Entity target, float step, float round) {
        float yaw = (float) (Math.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180 / Math.PI) - 90 + round;
        setYRot(net.minecraft.util.Mth.approachDegrees(yBodyRot, yaw, step));
        yBodyRot = getYRot();
    }
    private java.util.List<LivingEntity> victims(double range, java.util.function.Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> validVictim(e) && level(e) && test.test(e));
    }
    /** Everything before it, up to {@code reach} blocks away and no further round than {@code minAhead}. */
    private java.util.List<LivingEntity> before(double reach, double minAhead) {
        return victims(reach, e -> flatDistance(e) <= reach + e.getBbWidth() / 2 && (ahead(e) >= minAhead || flatDistance(e) < 2));
    }
    /** Where its two hands come down on the ground. */
    private Vec3 paws() { return position().add(BodyPart.offset(yBodyRot, 0, 0, 2.2)); }
    private java.util.List<LivingEntity> underPaws() {
        Vec3 paws = paws();
        return victims(STOMP_RADIUS + 2, e -> Math.hypot(e.getX() - paws.x, e.getZ() - paws.z) <= STOMP_RADIUS + e.getBbWidth() / 2);
    }

    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!level(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target);
        if (ahead < 0.1 && tailCooldown == 0 && distance <= TAIL_REACH + half) return TAIL;
        if (stompCooldown == 0 && onGround() && distance <= STOMP_RADIUS + half && ahead > 0 && (underPaws().size() >= 2 || random.nextInt(5) == 0)) return STOMP;
        if (ahead < 0.6) return 0;
        if (distance <= CLAW_REACH + half && random.nextInt(5) < 2) return CLAW;
        if (distance <= BITE_REACH + half) return random.nextInt(5) < 2 ? HORNS : BITE;
        return 0;
    }
    /** Begins a physical attack, on the side its target (if any) is. */
    void startAttack(int kind, LivingEntity target) {
        attackTicks = 0;
        struck.clear();
        boolean left = (kind == CLAW || kind == TAIL) && target != null && toTheRight(target) < 0;
        entityData.set(ATTACK, left ? -kind : kind);
        getNavigation().stop();
        playSound(kind == STOMP ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.RAVAGER_ROAR, 2, kind == STOMP ? 0.8F : 0.6F);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind];
        attackTicks++;
        LivingEntity target = getTarget();
        if (kind == TAIL) {   // it swings its back round to its prey, and does not look at it: the body would follow the head
            if (target != null && attackTicks < hit - 3) turn(target, 14, 180);
            setYHeadRot(yBodyRot);
        } else if (target != null && attackTicks < hit - 1) turnTo(target, 10);
        if (attackTicks == hit - 2) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
        switch (kind) {
            case BITE -> {
                if (attackTicks == hit) {
                    for (LivingEntity victim : before(BITE_REACH, 0.8)) wound(victim, Vec3.ZERO, 0);
                    playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2.5F, 0.6F);
                    Vec3 jaws = mouth();
                    server.sendParticles(ParticleTypes.CRIT, jaws.x, jaws.y, jaws.z, 20, 0.6, 0.5, 0.6, 0.3);
                }
            }
            case HORNS -> {   // the horns run them through, then toss them up two ticks later
                if (attackTicks == hit) for (LivingEntity victim : before(HORNS_REACH, 0.85)) wound(victim, Vec3.ZERO, 0);
                if (attackTicks == hit + 2) for (Entity victim : struck) if (victim.isAlive()) shove(victim, BodyPart.offset(yBodyRot, 0, 0, 0.7), 1.1);
            }
            case CLAW -> {
                if (attackTicks == hit) {
                    for (LivingEntity victim : before(CLAW_REACH, 0.35)) if (toTheRight(victim) * side() > -1.7 - victim.getBbWidth() / 2) wound(victim, BodyPart.offset(yBodyRot, -0.5 * side(), 0, 0.4), 0.2);
                    Vec3 paw = position().add(BodyPart.offset(yBodyRot, 0.4 * side(), 0, 4.3));
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, paw.x, paw.y + 1, paw.z, 3, 0.9, 0.4, 0.9, 0);
                    dust(server, paw, 25, 0.8);
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 2, 0.5F);
                }
            }
            case TAIL -> { if (attackTicks >= hit - 2 && attackTicks <= hit + 3) sweepTail(server); }
            case STOMP -> {
                if (attackTicks == hit) {
                    Vec3 paws = paws();
                    for (LivingEntity victim : underPaws()) wound(victim, victim.position().subtract(paws).multiply(1, 0, 1).normalize().scale(0.8), 0.7);
                    for (int step = 2; step <= 4; step++) groundRings(server, paws, step, (int) STOMP_RADIUS);
                    dust(server, paws, 80, 2);
                    playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
                }
            }
            default -> { }
        }
        if (attackTicks < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0);
        attackTicks = 0; attackCooldown = 3;
        if (kind == TAIL) tailCooldown = 40;
        if (kind == STOMP) stompCooldown = 120;
    }
    /** This tick's stretch of the tail's way round behind it: whoever stands in it is hit, once each attack. */
    private void sweepTail(ServerLevel server) {
        String animation = side() > 0 ? "attack_tail" : "attack_tail_m";
        Vec3 before = PATHS.at(animation, "ponta", attackTicks - 1), now = PATHS.at(animation, "ponta", attackTicks);
        double from = Math.atan2(before.x, -before.z), to = Math.atan2(now.x, -now.z);   // 0: straight behind
        for (LivingEntity victim : victims(TAIL_REACH, e -> flatDistance(e) <= TAIL_REACH + e.getBbWidth() / 2)) {
            double behind = -ahead(victim) * flatDistance(victim), angle = Math.atan2(toTheRight(victim), behind), margin = 0.25 + (1 + victim.getBbWidth() / 2) / Math.max(2, flatDistance(victim));
            if (behind < 0.5 || angle < Math.min(from, to) - margin || angle > Math.max(from, to) + margin || struck.contains(victim)) continue;
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            wound(victim, away.add(BodyPart.offset(yBodyRot, side(), 0, 0)).normalize().scale(1.7), 0.5);
        }
        Vec3 tip = position().add(BodyPart.offset(yBodyRot, now.x, now.y, now.z));
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.6, 0.4, 0.6, 0);
        server.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 6, 0.4, 0.3, 0.4, 0.02);
        dust(server, tip, 8, 0.8);
    }
    /** Its base damage, once per attack, and the throw that goes with it. */
    private void wound(LivingEntity victim, Vec3 push, double up) {
        if (!struck.add(victim)) return;
        victim.invulnerableTime = 0;
        if (doHurtTarget(victim) && (up > 0 || push.lengthSqr() > 0)) shove(victim, push, up);
    }
    private static void shove(Entity victim, Vec3 push, double up) {
        victim.push(push.x, up, push.z);
        victim.hurtMarked = true;
    }
    private void dust(ServerLevel server, Vec3 where, int count, double spread) {
        BlockState ground = server.getBlockState(BlockPos.containing(where.x, getY() - 0.5, where.z));
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), where.x, getY() + 0.2, where.z, count, spread, 0.1, spread, 0.2);
    }

    // --- Client: what the renderer needs to keep the paws where the ground is ---
    /** When the skill, the attack, the hop or the landing under way began, in ticks of its own life; the leap's landing is 0 until it comes down. */
    public int castStarted = -100, attackStarted = -100, jumpStarted = -100, landStarted = -100, leapLanded;
    /** Blocks one turn of each gait covers, so the feet and hands on the ground do not slide. */
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO;
    public float stride(float partial) { return strideO + (stride - strideO) * partial; }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return gaitO + (gait - gaitO) * partial; }
    /** 0 standing, 1 on the move. */
    public float pace(float partial) { return paceO + (pace - paceO) * partial; }
    /** 1 while an attack or a skill moves the whole body. */
    public float acting(float partial) { return actingO + (acting - actingO) * partial; }
    /** 1 off the ground (hopping or falling, not in a skill). */
    public float falling(float partial) { return fallingO + (falling - fallingO) * partial; }
    private void clientTick() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling;
        double dx = getX() - xo, dz = getZ() - zo;
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        boolean busy = cast() != 0 || attack() != 0, grounded = onGround() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3 || cast() == DASH || cast() == LEAP || cast() == DAZED) moved = 0;
        fall.track(getY(), busy || grounded);
        if (busy || grounded) {
            airborne = 0;
        } else if (airborne++ == 0) { hopping = getY() - yo > 0.15; jumpStarted = hopping ? tickCount : tickCount - 20; }   // coming off a ledge it is already stretched out
        if (fall.strikes(grounded && !busy)) landStarted = tickCount;
        acting = net.minecraft.util.Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = net.minecraft.util.Mth.approach(falling, airborne > 2 && hopping || fall.seen() ? 1 : 0, 0.34F);
        pace = net.minecraft.util.Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = net.minecraft.util.Mth.approach(gait, moved > (gait > 0.5F ? 0.14F : 0.19F) ? 1 : 0, 0.2F);
        float before = stride;
        stride += moved / net.minecraft.util.Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a pair of paws comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.6F, 0.6F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 6; i++)
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(0.7), getY() + 0.1, getRandomZ(0.7), 0, 0.1, 0);
        }
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // its steps sound when the paws come down
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) { castStarted = tickCount; leapLanded = 0; }
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == 5) leapLanded = tickCount;                        // about to touch the ground
        else if (id == 6) leapLanded = tickCount - LAND_CONTACT;    // it hit something before its time
        else if (id == BossFall.EVENT) fall.announce();
        else super.handleEntityEvent(id);
    }

    @Override public void tick() {
        super.tick();
        if (isFrozen()) {   // asleep in the ice: frost drifting off it, nothing else
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            if (level().isClientSide) {
                if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, -0.02, 0);
            } else { setTarget(null); getNavigation().stop(); }
            return;
        }
        if (level().isClientSide) {
            clientTick();
            return;
        }
        if (!isAlive()) { pursuitActivity.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName());
        bossBar.setProgress(getHealth() / getMaxHealth());
        tickGravity(server);
        LightAreaEffects.breakBatch(server, this, terrainQueue, 1024);
        if (tickCount % 20 == 0) {
            heal(Config.SAURON.regeneration());
            if (Config.SAURON.passive("heat_absorption") && drinkHeat(server)) heal(getMaxHealth() * 0.03F);
            if (!Config.SAURON.passive("adaptation")) adaptations.clear();
            adaptations.entrySet().removeIf(e -> server.getGameTime() - e.getValue().started >= 400);
            showAdaptations();
        }
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) acquireTarget(server);
        LivingEntity target = getTarget();
        pursuitActivity.update(this, target);
        if (target != null) {
            Vec3 step = preyAt == null ? Vec3.ZERO : target.position().subtract(preyAt).multiply(1, 0, 1);
            preyMotion = preyMotion.lerp(step.length() > 4 ? Vec3.ZERO : step, 0.3);   // more than that is a teleport
            preyAt = target.position();
        } else { preyAt = null; preyMotion = Vec3.ZERO; }
        if (attackCooldown > 0) attackCooldown--;
        if (tailCooldown > 0) tailCooldown--;
        if (stompCooldown > 0) stompCooldown--;
        if (bracing > 0) { bracing--; getNavigation().stop(); }
        boolean landed = fall.lands(this, cast() != 0 || attack() != 0 || onGround() || isNoGravity() || isInWater() || isInLava());
        if (attack() != 0) {
            getNavigation().stop();
            if (target != null && attack() != TAIL) getLookControl().setLookAt(target, 30, 30);
            tickAttack(server);
            return;
        }
        if (cast() != 0) {
            getNavigation().stop();
            if (target != null && cast() != DAZED) getLookControl().setLookAt(target, 30, 30);
            tickCast(server, target);
            return;
        }
        if (landed) {   // it comes down with its whole weight and braces before moving on
            bracing = 12;
            dust(server, position(), 60, 2);
            playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.5F);
        }
        if (target == null || !target.isAlive() || isNoAi()) return;
        if (comboUntil > tickCount && bracing == 0 && level(target) && flatDistance(target) <= BITE_REACH + target.getBbWidth() / 2) {
            comboUntil = 0;   // what it has pulled over, it bites or gores
            startAttack(random.nextBoolean() ? HORNS : BITE, target);
            return;
        }
        if (tickCount % 20 == 0) {
            boolean stuck = position().distanceToSqr(previousPosition) < 0.5;
            if (!withinReach(target) && (!hasLineOfSight(target) || (stuck && getNavigation().isDone()) || Math.abs(target.getY() - getY()) > 8))
                unreachableTicks += 20;
            else unreachableTicks = Math.max(0, unreachableTicks - 20);
            previousPosition = position();
        }
        if (tickCount % 10 == 0 && globalCooldown == 0 && bracing == 0) chooseAbility(target);
        if (tickCount % 100 == 0) recentDamage = 0;
    }

    private void acquireTarget(ServerLevel server) {
        BossTargeting.acquire(this, server);
    }

    /**
     * Drinks the heat of what it touches, which goes cold: magma turns to blackstone, fire goes out, and the lava under and
     * around its feet sets into obsidian (basalt where it was only running). Whoever fights it can run it out of heat.
     */
    private boolean drinkHeat(ServerLevel server) {
        AABB body = getBoundingBox().deflate(0.01), touch = body.inflate(0.11);
        boolean drank = isOnFire();
        var cooled = new java.util.ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(touch.minX, touch.minY, touch.minZ), BlockPos.containing(touch.maxX, touch.maxY, touch.maxZ)))
            if (hot(server.getBlockState(pos))) cooled.add(pos.immutable());
        if (cooled.isEmpty() && !drank) return false;
        clearFire();
        int feet = net.minecraft.util.Mth.floor(body.minY);
        for (BlockPos pos : cooled) {
            BlockState state = server.getBlockState(pos), cold = Blocks.AIR.defaultBlockState();
            if (state.is(Blocks.MAGMA_BLOCK)) cold = Blocks.BLACKSTONE.defaultBlockState();
            else if (state.is(Blocks.LAVA) && !new AABB(pos).intersects(body)) {
                if (pos.getY() > feet) continue;   // what stands higher runs down to it on its own
                cold = (state.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.BASALT).defaultBlockState();
            }
            server.setBlockAndUpdate(pos, cold);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.02);
            Vec3 way = core().subtract(Vec3.atCenterOf(pos)).normalize();
            for (int i = 0; i < 3; i++) server.sendParticles(ParticleTypes.FLAME, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, way.x, way.y, way.z, 0.15);
        }
        if (!cooled.isEmpty()) playSound(SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.6F);
        return true;
    }
    private static boolean hot(BlockState state) { return state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA) || state.getBlock() instanceof BaseFireBlock; }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if (unreachableTicks >= 60 && distance <= 32 && ready(QUAKE)) {
            begin(QUAKE, 300);
        } else if ((distance > 30 || unreachableTicks >= 60) && distance <= 125 && ready(PULL) && random.nextFloat() < 0.65F) {
            begin(ready(LEAP) && random.nextBoolean() ? LEAP : PULL, 200);
        } else if (distance <= PUSH_RADIUS - 1 && ready(PUSH) && (recentDamage < 20 || unreachableTicks >= 40) && random.nextFloat() < 0.25F) {
            begin(PUSH, 240);
        } else if (distance <= 20 && hasLineOfSight(target) && ready(THUNDER) && random.nextFloat() < 0.20F) {
            begin(THUNDER, 300);
        } else if (distance <= 96 && ready(METEORS) && random.nextFloat() < 0.12F) {
            begin(METEORS, 600);
        } else if (distance <= 64 && ready(FIREBALLS) && random.nextFloat() < 0.30F) {
            begin(FIREBALLS, 160);
        } else if (distance <= 24 && hasLineOfSight(target) && ready(FLAME) && random.nextFloat() < 0.45F) {
            begin(FLAME, 120);
        } else if (distance >= 11 && distance <= 26 && onGround() && Math.abs(target.getY() - getY()) < 3 && hasLineOfSight(target) && ready(DASH) && random.nextFloat() < 0.5F) {
            begin(DASH, 160);
        }
    }

    private boolean ready(int ability) { return cooldowns[ability] == 0; }

    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability);
        entityData.set(ATTACK, 0);
        castTicks = 0; leapImpact = 0; landingCalled = false; dashStep = Vec3.ZERO; comboUntil = 0;
        struck.clear(); jet.clear();
        if (ability == QUAKE) {   // the ground under its prey, wherever that hides
            quakeCenter = getTarget() == null ? blockPosition() : getTarget().blockPosition();
            if (level() instanceof ServerLevel server) mark(server, Vec3.atBottomCenterOf(quakeCenter), QUAKE_RADIUS, QUAKE_HIT);
        }
        if (ability < ABILITIES) cooldowns[ability] = cooldown;
        // Both gap-closing alternatives share a cooldown; neither can chain immediately into the other.
        if (ability == PULL || ability == LEAP) {
            cooldowns[PULL] = cooldown;
            cooldowns[LEAP] = cooldown;
        }
        getNavigation().stop();
        playSound(ability == DAZED ? SoundEvents.RAVAGER_STUNNED : SoundEvents.ENDER_DRAGON_GROWL, ability == DAZED ? 3 : 2, 0.7F);
    }
    /** A ring on the ground that closes until the blow falls there. */
    private static void mark(ServerLevel server, Vec3 at, double radius, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, 192, new LightMarkPayload(LightMarkPayload.EMBER, at, at, (float) radius, ticks));
    }

    private void tickCast(ServerLevel server, LivingEntity target) {
        int ability = entityData.get(CAST);
        castTicks++;
        if (target != null && !target.isAlive()) target = null;
        aim(ability, target);
        Vec3 head = mouth();
        if (ability != DAZED) server.sendParticles(ParticleTypes.FLAME, head.x, head.y, head.z, 5, 0.4, 0.3, 0.4, 0.02);
        castEffects(server, ability, target, head);
        // The animation always plays to its end, even if the prey dies or disappears half way.
        switch (ability) {
            case FLAME -> { if (castTicks >= FLAME_START && castTicks <= FLAME_END) flamethrower(server, target); }
            case FIREBALLS -> { if (target != null && on(SPITS, castTicks)) fireballs(server, target, castTicks == SPITS[2] ? 3 : 1); }
            case QUAKE -> {
                if (on(QUAKE_STEPS, castTicks)) tremor(server);
                if (castTicks == QUAKE_HIT) quake(server);
            }
            case PULL -> { if (castTicks == PULL_HIT && target != null && distanceTo(target) <= 125) flights.put(target.getUUID(), new GravityFlight(true, target.position(), Vec3.ZERO, PULL_TICKS)); }
            case PUSH -> { if (castTicks == PUSH_HIT) push(server); }
            case THUNDER -> { if (castTicks >= THUNDER_HIT && castTicks <= SHOCK_END && (castTicks - THUNDER_HIT) % SHOCK_GAP == 0) shock(server, target); }
            // two at each call, and one of the two goes to meet its prey at the first, the third and the fifth
            case METEORS -> { if (target != null && on(METEOR_CALLS, castTicks)) for (int i = 0; i < 2; i++) meteor(server, target, i == 0 && (castTicks - METEOR_CALLS[0]) % 32 == 0); }
            case LEAP -> {
                if (leapStart != null) tickLeap(server);
                else if (leapImpact == 0) { if (castTicks >= LEAP_LAUNCH) { if (target == null) endCast(); else launchLeap(target); } }
                else if (castTicks - leapImpact >= LEAP_RECOVERY) endCast();
            }
            case DASH -> tickDash(server, target);
        }
        if (castTicks >= CAST_LENGTH[ability]) endCast();
    }
    private static boolean on(int[] beats, int tick) { for (int beat : beats) if (beat == tick) return true; return false; }
    /** It turns to its prey while it prepares a skill; breathing fire it turns slowly, and it never turns in the air. */
    private void aim(int ability, LivingEntity target) {
        if (target == null || leapStart != null || leapImpact > 0 || ability == DASH && castTicks > DASH_LAUNCH || ability == DAZED) return;
        turnTo(target, ability == DASH || ability == LEAP ? 14 : ability == FLAME && castTicks >= FLAME_START ? 1.5F : 6);
    }
    /** Each of the two stamps before the quake makes the ground jump: no damage, but whoever is near loses their footing. */
    private void tremor(ServerLevel server) {
        for (LivingEntity victim : victims(8, e -> e.onGround() && flatDistance(e) <= 8)) shove(victim, Vec3.ZERO, 0.4);
    }
    /**
     * The dash: it crouches, springs at its prey head down, and whatever it runs into takes its base damage and is thrown ahead.
     * It smashes through walls, but one of the densest blocks (see STUNNING) stops it dead and leaves it dazed.
     */
    private void tickDash(ServerLevel server, LivingEntity target) {
        if (castTicks == DASH_LAUNCH) {
            double distance = target == null ? 8 : Math.max(6, Math.min(20, flatDistance(target) - 4.6));
            dashStep = BodyPart.offset(yBodyRot, 0, 0, distance / (DASH_LAND - DASH_LAUNCH - 1));
            playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.8F);
            dust(server, position(), 40, 1.5);
        }
        if (castTicks >= DASH_LAUNCH && castTicks < DASH_LAND - 1) setDeltaMovement(dashStep.x, Math.min(0, getDeltaMovement().y), dashStep.z);
        else if (castTicks == DASH_LAND - 1) setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (castTicks >= DASH_LAUNCH && castTicks < DASH_LAND - 1 && smash(server)) return;
        if (castTicks > DASH_LAUNCH && castTicks <= DASH_LAND) {
            for (LivingEntity victim : before(7.5, 0.5)) if (!LightAreaEffects.sheltered(server, core(), victim)) wound(victim, BodyPart.offset(yBodyRot, 0, 0, 1.6), 0.5);
            server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.5, getZ(), 12, 1.2, 0.8, 1.2, 0.03);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 4, 1.2, 0.5, 1.2, 0.02);
        }
        if (castTicks == DASH_LAND) { dust(server, position(), 60, 1.8); playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.6F); }
    }
    /** Breaks the walls it is about to run into (not mere steps), snout first; true when one of them has stunned it instead. */
    private boolean smash(ServerLevel server) {
        Vec3 ahead = dashStep.normalize(), reach = dashStep.add(ahead.scale(Math.max(0, onModel("boca").z + 1 - getBbWidth() / 2)));
        AABB way = getBoundingBox().expandTowards(reach.x, 0, reach.z).inflate(0.4, 0, 0.4);
        int floor = net.minecraft.util.Mth.floor(way.minY + 0.01), top = net.minecraft.util.Mth.floor(way.maxY);
        var walls = new ArrayDeque<BlockPos>();
        BlockPos dense = null;
        for (BlockPos foot : BlockPos.betweenClosed(BlockPos.containing(way.minX, floor, way.minZ), BlockPos.containing(way.maxX, floor, way.maxZ))) {
            var column = new java.util.ArrayList<BlockPos>();
            boolean wall = false;
            for (int y = floor; y <= top; y++) {
                BlockPos pos = new BlockPos(foot.getX(), y, foot.getZ());
                if (server.getBlockState(pos).getCollisionShape(server, pos).isEmpty()) continue;
                column.add(pos);
                wall |= y > floor;
            }
            if (!wall) continue;
            Vec3 to = Vec3.atBottomCenterOf(foot).subtract(position()).multiply(1, 0, 1);
            boolean inFront = to.dot(ahead) > 0 && Math.abs(to.x * ahead.z - to.z * ahead.x) < 1.9;
            for (BlockPos pos : column) {
                BlockState state = server.getBlockState(pos);
                if (!state.is(STUNNING) && state.getDestroySpeed(server, pos) >= 0) walls.add(pos);
                else if (inFront) dense = pos;
            }
        }
        if (dense != null) { daze(server, dense); return true; }
        if (!walls.isEmpty()) {
            playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 2, 0.5F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(walls.peek())), getX() + dashStep.x, getY() + 2, getZ() + dashStep.z, 60, 1.2, 1.5, 1.2, 0.3);
            LightAreaEffects.breakBatch(server, this, walls, walls.size());
        }
        return false;
    }
    /** Head first into something that does not give: it staggers back and stands dazed for two seconds. */
    private void daze(ServerLevel server, BlockPos wall) {
        Vec3 back = dashStep.normalize().scale(-0.7), at = Vec3.atCenterOf(wall);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(wall)), at.x, at.y + 1, at.z, 60, 0.8, 0.8, 0.8, 0.3);
        server.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1, at.z, 40, 0.8, 0.8, 0.8, 0.6);
        begin(DAZED, 0);
        setDeltaMovement(back.x, 0.15, back.z);
        playSound(SoundEvents.ANVIL_LAND, 3, 0.5F);
    }
    public boolean isDazed() { return cast() == DAZED; }

    // --- Visual feedback ---
    private Vec3 core() { return position().add(0, getBbHeight() * 0.45, 0); }
    /** Particles pouring from a shell of the given radius around {@code from} toward {@code to} (inward) or away (outward). */
    private void stream(ServerLevel server, ParticleOptions particle, Vec3 center, double radius, int count, boolean inward, double speed) {
        for (int i = 0; i < count; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            Vec3 at = inward ? center.add(dir.scale(radius)) : center.add(dir.scale(0.6));
            Vec3 velocity = inward ? dir.scale(-speed) : dir.scale(speed);
            server.sendParticles(particle, at.x, at.y, at.z, 0, velocity.x, velocity.y, velocity.z, 1);
        }
    }
    /** A flat ring of particles on the ground. */
    private void ring(ServerLevel server, ParticleOptions particle, Vec3 center, double radius, int points, double lift) {
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2 / points;
            server.sendParticles(particle, center.x + Math.cos(angle) * radius, center.y + 0.3, center.z + Math.sin(angle) * radius, 1, 0.1, lift, 0.1, 0.02);
        }
    }
    private void sphere(ServerLevel server, Vec3 center, float radius, int color, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 192, new EnergySpherePayload(center, radius, color, ticks));
    }
    private void groundRings(ServerLevel server, Vec3 center, int step, int radius) {
        double r = Math.min(radius, step * radius / 4.0);
        BlockState ground = server.getBlockState(BlockPos.containing(center).below());
        if (!ground.isAir()) ring(server, new BlockParticleOption(ParticleTypes.BLOCK, ground), center, r, (int) (r * 6), 0.3);
        ring(server, ParticleTypes.LARGE_SMOKE, center, r, (int) (r * 3), 0.2);
        ring(server, ParticleTypes.LAVA, center, r * 0.9, (int) (r * 1.5), 0.1);
    }

    /**
     * Each skill builds up and releases with its own effects, on the beats of its animation: the flamethrower's inhale, each
     * fireball swelling in the jaws before it is spat, the two stamps and the shockwaves of the quake, blue gravity sucked into
     * its open mouth, the red sphere of the push as its head snaps up, the storm called by the roar and brought down with
     * its head, a column of fire at each call for meteors, and the leap's crouch, take-off, flaming trail and roar.
     */
    private void castEffects(ServerLevel server, int ability, LivingEntity target, Vec3 head) {
        Vec3 core = core(), feet = position();
        switch (ability) {
            case FLAME -> {
                if (castTicks < FLAME_START - 2) { stream(server, ParticleTypes.SMOKE, head, 3, 4, true, 0.25); stream(server, EMBER, head, 2.5, 3, true, 0.2); }
                if (castTicks == 2) playSound(SoundEvents.BLAZE_AMBIENT, 3, 0.4F);
                if (castTicks == FLAME_START - 1) { playSound(UCDM.SAUROPHAGANAX_FLAMETHROWER.get(), 5, 0.75F); playSound(SoundEvents.ENDER_DRAGON_SHOOT, 3, 0.5F); server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 12, 0.3, 0.3, 0.3, 0); }
                if (castTicks >= FLAME_START && castTicks <= FLAME_END) server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 2, 0.3, 0.2, 0.3, 0);
                if (castTicks > FLAME_END && castTicks < FLAME_END + 10) server.sendParticles(ParticleTypes.LARGE_SMOKE, head.x, head.y, head.z, 3, 0.3, 0.2, 0.3, 0.03);
            }
            case FIREBALLS -> {
                int next = castTicks <= SPITS[0] ? SPITS[0] : castTicks <= SPITS[1] ? SPITS[1] : SPITS[2], left = next - castTicks;
                if (castTicks >= 4 && left > 0) {   // a ball of fire swelling in the jaws before each spit
                    double r = 1.1 - Math.min(9, left) * 0.09;
                    for (int i = 0; i < 6; i++) {
                        double a = (castTicks * 0.6 + i * Math.PI / 3);
                        server.sendParticles(ParticleTypes.FLAME, head.x + Math.cos(a) * r, head.y + Math.sin(a * 0.7) * r, head.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                    }
                    if (left == 5) playSound(SoundEvents.BLAZE_BURN, 2, 0.7F);
                }
                if (left == 0) { server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 10, 0.3, 0.3, 0.3, 0); stream(server, ParticleTypes.FLAME, head, 0, 20, false, 0.4); }
            }
            case QUAKE -> {
                if (on(QUAKE_STEPS, castTicks)) {   // one foot, then the other
                    Vec3 paw = position().add(BodyPart.offset(yBodyRot, castTicks == QUAKE_STEPS[0] ? 0.9 : -0.9, 0, -1.3));
                    dust(server, paw, 60, 1.2);
                    ring(server, ParticleTypes.LARGE_SMOKE, paw, 4, 24, 0.1);
                    playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F);
                }
                if (castTicks >= 28 && castTicks < QUAKE_HIT && castTicks % 3 == 0) {   // rearing up, the ground cracks and smokes under it
                    dust(server, feet, 20, 3);
                    server.sendParticles(ParticleTypes.LAVA, feet.x, feet.y + 0.3, feet.z, 3, 3, 0.1, 3, 0);
                }
                if (castTicks == 28) playSound(SoundEvents.WARDEN_DIG, 4, 0.5F);
                if (castTicks == 36) playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.6F);
                Vec3 epicentre = quakeCenter == null ? feet : Vec3.atBottomCenterOf(quakeCenter);
                if (castTicks >= QUAKE_HIT && castTicks <= QUAKE_HIT + 8 && castTicks % 2 == 0) groundRings(server, epicentre, (castTicks - QUAKE_HIT + 2) / 2, QUAKE_RADIUS);
                if (castTicks == QUAKE_HIT) {   // the shock runs from its paws to where its prey hides
                    Vec3 way = epicentre.subtract(feet);
                    for (int i = 0; i < way.length(); i++) dust(server, feet.add(way.scale(i / way.length())), 8, 0.8);
                }
                if (castTicks == QUAKE_HIT) { server.sendParticles(ParticleTypes.FLASH, epicentre.x, epicentre.y + 1, epicentre.z, 1, 0, 0, 0, 0); playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F); }
            }
            case PULL -> {
                if (castTicks >= 6 && castTicks < PULL_HIT) {   // blue gravity sucked into its open mouth
                    stream(server, BLUE_GRAVITY, head, 7 - castTicks * 0.12, 10, true, 0.45);
                    stream(server, ParticleTypes.SOUL_FIRE_FLAME, head, 5, 3, true, 0.3);
                    if (castTicks % 5 == 1) playSound(SoundEvents.BEACON_AMBIENT, 3, 0.5F + castTicks * 0.03F);
                    if (target != null && castTicks % 4 == 0) stream(server, BLUE_GRAVITY, target.position().add(0, target.getBbHeight() / 2, 0), 1.5, 6, true, 0.2);
                }
                if (castTicks == PULL_HIT) {
                    sphere(server, core, 11, PULL_COLOR, 18);
                    stream(server, BLUE_GRAVITY, core, 0, 80, false, 0.9);
                    playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.6F); playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.4F);
                    if (target != null) {
                        Vec3 at = target.position().add(0, target.getBbHeight() / 2, 0);
                        sphere(server, at, 3.5F, PULL_COLOR, 14);
                        stream(server, BLUE_GRAVITY, at, 2.5, 40, true, 0.4);
                    }
                }
            }
            case PUSH -> {
                if (castTicks < PUSH_HIT) {   // red gravity condensing in front of the chest
                    stream(server, RED_GRAVITY, core, 6 - castTicks * 0.18, 10, true, 0.45);
                    stream(server, ParticleTypes.FLAME, core, 4, 3, true, 0.3);
                    if (castTicks % 5 == 1) playSound(SoundEvents.BEACON_AMBIENT, 3, 1.2F + castTicks * 0.03F);
                }
                if (castTicks == PUSH_HIT) {
                    sphere(server, core, (float) PUSH_RADIUS, PUSH_COLOR, 18);
                    stream(server, RED_GRAVITY, core, 0, 100, false, 1.2);
                    stream(server, ParticleTypes.FLAME, core, 0, 50, false, 0.9);
                    server.sendParticles(ParticleTypes.SONIC_BOOM, core.x, core.y, core.z, 1, 0, 0, 0, 0);
                    ring(server, ParticleTypes.CLOUD, feet, 5, 30, 0.1);
                    playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.8F);
                }
            }
            case THUNDER -> {
                if (castTicks >= 8 && castTicks < THUNDER_HIT) {   // the current it wakes in its own body leaps from hand to hand, faster and faster
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, core.x, core.y + 1.5, core.z, 8, 2, 2, 2, 0.3);
                    if (castTicks % (castTicks < 24 ? 4 : 2) == 0) {
                        boolean right = random.nextBoolean();
                        arc(server, right, onWorld(right ? "mao_e" : "mao_d"), 3);
                        arc(server, !right, onWorld("chifres"), 3);
                        playSound(UCDM.ELECTRONITE_ZAP.get(), 1.5F, 0.5F + castTicks * 0.015F);
                    }
                    if (castTicks >= 24 && target != null && canShock(server, core, target)) {   // the prey's hair stands on end: time to break away or hide
                        Vec3 at = chest(target);
                        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.5, 0.7, 0.5, 0.15);
                        if (castTicks % 4 == 0) arc(server, target.position().add(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5), at, 3);
                    }
                }
                if (castTicks == 19) playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.5F);
                if (castTicks == THUNDER_HIT) {
                    Vec3 paws = paws();
                    server.sendParticles(ParticleTypes.FLASH, paws.x, paws.y + 1, paws.z, 1, 0, 0, 0, 0);
                    sphere(server, paws, 2.5F, 0x7FB4FF, 8);
                    dust(server, paws, 60, 1.5);
                    playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 0.8F);
                }
            }
            case METEORS -> {
                if (castTicks % 2 == 0) {   // a column of fire and ash rising from its jaws to the sky
                    server.sendParticles(ParticleTypes.FLAME, head.x, head.y + 1, head.z, 0, 0, 0.9, 0, 1);
                    server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 1, 0.3, 0.3, 0.3, 0);
                    server.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, head.x, head.y + 1, head.z, 0, 0, 0.25, 0, 1);
                }
                if (on(METEOR_CALLS, castTicks)) { dust(server, position(), 40, 1); server.sendParticles(ParticleTypes.FLASH, head.x, head.y + 2, head.z, 1, 0, 0, 0, 0); playSound(SoundEvents.BLAZE_SHOOT, 3, 0.5F); }
            }
            case LEAP -> {
                if (leapImpact == 0 && castTicks < LEAP_LAUNCH) {   // dust and smoke kicked up by the crouch
                    BlockState ground = server.getBlockState(blockPosition().below());
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x, feet.y + 0.2, feet.z, 8, 2, 0.1, 2, 0.1);
                    server.sendParticles(ParticleTypes.SMOKE, feet.x, feet.y + 0.3, feet.z, 4, 2, 0.1, 2, 0.02);
                }
                if (leapImpact > 0 && castTicks == leapImpact + 19) playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.55F);   // it roars over what is left
                if (leapStart != null) {
                    server.sendParticles(ParticleTypes.FLAME, feet.x, feet.y + 1, feet.z, 10, 1.2, 0.6, 1.2, 0.02);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, feet.x, feet.y + 1, feet.z, 3, 1, 0.5, 1, 0.01);
                }
            }
            case DAZED -> {   // stars going round its head
                Vec3 crown = onWorld("chifres");
                for (int i = 0; i < 3; i++) {
                    double a = castTicks * 0.35 + i * Math.PI * 2 / 3;
                    server.sendParticles(STARS, crown.x + Math.cos(a) * 2.1, crown.y + 0.2 + Math.sin(a * 2) * 0.15, crown.z + Math.sin(a) * 2.1, 2, 0.05, 0.05, 0.05, 0);
                }
                if (castTicks % 6 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, head.x, head.y, head.z, 3, 0.3, 0.2, 0.3, 0.02);
            }
            default -> { }
        }
    }

    private void launchLeap(LivingEntity target) {
        if (distanceTo(target) > 125) { endCast(); return; }
        leapStart = position();
        leapDestination = target.position();
        leapFlightTicks = 0;
        double ceiling = level().getMaxBuildHeight() - getBbHeight() - 1;
        double distance = leapDestination.subtract(leapStart).horizontalDistance();
        leapFlight = (int) Math.round(Math.max(LEAP_MIN_FLIGHT, Math.min(LEAP_MAX_FLIGHT, LEAP_MIN_FLIGHT + distance * 0.25)));   // one to two seconds
        leapHeight = Math.max(0, Math.min(Math.min(28, 10 + distance * 0.2), ceiling - Math.max(leapStart.y, leapDestination.y)));
        if (level() instanceof ServerLevel server) mark(server, leapDestination, LEAP_RADIUS, leapFlight);
        leapWasNoGravity = isNoGravity();
        setNoGravity(true);
        setOnGround(false);
        setDeltaMovement(Vec3.ZERO);
        hurtMarked = true;
        playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.65F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1.5, 0.2, 1.5, 0);
            ring(server, ParticleTypes.CLOUD, position(), 3, 24, 0.1);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
        }
    }

    private Vec3 leapPosition(int flightTick) {
        double progress = Math.min(1, flightTick / (double) leapFlight);
        return leapStart.lerp(leapDestination, progress).add(0, Math.sin(Math.PI * progress) * leapHeight, 0);
    }

    private void tickLeap(ServerLevel server) {
        leapFlightTicks++;
        // Move the server-authoritative body along the arc, using normal collision checks.
        // Keep vanilla travel from applying the same displacement a second time.
        move(MoverType.SELF, leapPosition(leapFlightTicks).subtract(position()));
        setDeltaMovement(Vec3.ZERO);
        hurtMarked = true;
        fallDistance = 0;
        server.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 10, 1.5, 0.3, 1.5, 0.03);
        if (!landingCalled && leapFlightTicks == leapFlight - LAND_CONTACT) { landingCalled = true; level().broadcastEntityEvent(this, (byte) 5); }
        boolean landed = leapFlightTicks > leapFlight / 2 && (onGround() || verticalCollision);
        boolean hitWall = leapFlightTicks > 3 && horizontalCollision;
        if (landed || hitWall || leapFlightTicks >= leapFlight) {
            BlockPos center = blockPosition();
            stopLeap();
            leapImpact = castTicks;
            if (!landingCalled || leapFlightTicks < leapFlight - 1) level().broadcastEntityEvent(this, (byte) 6);
            for (int step = 1; step <= 4; step++) groundRings(server, Vec3.atBottomCenterOf(center), step, LEAP_RADIUS);
            areaImpact(server, center, LEAP_RADIUS, Config.SAURON.skill("devastating_leap"));
        }
    }

    private void stopLeap() {
        if (leapStart == null) return;
        setNoGravity(leapWasNoGravity);
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        leapStart = null;
        leapDestination = null;
        hurtMarked = true;
    }

    private void endCast() { entityData.set(CAST, 0); leapImpact = 0; globalCooldown = 20; attackCooldown = 0; }

    /** The model's open jaws in the world, wherever the animation under way has them. */
    Vec3 mouth() { return onWorld("boca"); }
    /** A point of the model in the world. */
    private Vec3 onWorld(String point) {
        Vec3 at = onModel(point);
        return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z));
    }

    /** How wide the breath is that far from the jaws. */
    public static double flameRadius(double along) { return Math.min(4.8, 0.8 + along * 0.17); }
    /**
     * One tick of the breath: it goes where the snout points, so it sweeps from side to side with the head, and widens as it
     * goes. The fire takes its time to get there: far out it still is where the snout pointed some ticks before, and that is
     * where it burns (the client draws it so too). Walls stop it; what it washes over is carbonized, like by Royal Saurophaganax's.
     */
    private void flamethrower(ServerLevel server, LivingEntity target) {
        Vec3 snout = onModel("mira").subtract(onModel("boca"));
        Vec3 origin = mouth(), direction = BodyPart.offset(yBodyRot, snout.x, 0, snout.z).normalize();
        if (target != null) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(origin);
            direction = direction.add(0, Math.max(-3, Math.min(3, to.y / Math.max(1, to.horizontalDistance()))), 0).normalize();
        }
        jet.addFirst(direction);
        while (jet.size() > FLAME_RANGE / FLAME_SPEED + 2) jet.removeLast();
        BlockHitResult wall = server.clip(new ClipContext(origin, origin.add(direction.scale(FLAME_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getLocation();
        double length = origin.distanceTo(end);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.SAURON_JET, ElectroniteArcPayload.SAURON_MOUTH, -1, origin, end, 7));
        boolean mayBurn = EventHooks.canEntityGrief(server, this);
        for (int i = 0; i < 10; i++) {   // embers and lava torn off the jet
            double along = random.nextDouble() * Math.min(length, jet.size() * FLAME_SPEED), spread = flameRadius(along) * 0.5;
            Vec3 way = fired(along), p = origin.add(way.scale(along)).add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread);
            server.sendParticles(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.x, p.y, p.z, 0, way.x, way.y, way.z, 0.5 + random.nextDouble() * 0.5);
            if (mayBurn && i < 4) for (int down = 0; down < 4; down++) {   // the ground it passes over catches fire
                BlockPos pos = BlockPos.containing(p.x, p.y - down, p.z);
                if (!server.hasChunkAt(pos) || !server.isEmptyBlock(pos)) break;
                if (!server.isEmptyBlock(pos.below())) { ignite(server, pos); break; }
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin).inflate(FLAME_RANGE + 4), this::validVictim)) {
            Vec3 to = victim.getBoundingBox().getCenter().subtract(origin);
            double far = to.length();
            if (far > FLAME_RANGE + victim.getBbWidth() || far > jet.size() * FLAME_SPEED) continue;
            Vec3 way = fired(far);
            double along = to.dot(way);
            if (along < 0 || to.subtract(way.scale(along)).length() > flameRadius(along) + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2 || LightAreaEffects.sheltered(server, origin, victim)) continue;
            if (Jets.fireStopped(victim, origin)) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(SaurophaganaxEntity.flame(this), Config.SAURON.skill("flamethrower"))) SaurophaganaxEntity.carbonize(victim);
            if (mayBurn) ignite(server, victim.blockPosition());
        }
        if (mayBurn && wall.getType() == HitResult.Type.BLOCK && castTicks % 2 == 0) SaurophaganaxEntity.scorch(server, random, end, flameRadius(length));
    }
    /** Where the fire now that far from the jaws was sent. */
    private Vec3 fired(double along) {
        int ago = Math.min(jet.size() - 1, (int) (along / FLAME_SPEED));
        for (Vec3 way : jet) if (ago-- == 0) return way;
        return jet.getLast();
    }

    /** One spit: a single fireball, or a fan of them three blocks apart. */
    void fireballs(ServerLevel server, LivingEntity target, int count) {
        Vec3 mouth = mouth();
        Vec3 forward = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.1) forward = new Vec3(0, 0, 1);
        Vec3 sideways = new Vec3(-forward.z, 0, forward.x);
        for (int i = 0; i < count; i++) {
            SauronFireballEntity ball = UCDM.SAURON_FIREBALL.get().create(server);
            if (ball == null) return;
            // Fan out the spawn positions instead of overlapping all projectile hitboxes.
            Vec3 origin = mouth.add(sideways.scale((i - (count - 1) / 2.0) * FIREBALL_SPACING));
            ball.setup(this, chest(target).subtract(origin).normalize().add(random.nextGaussian() * 0.07, random.nextGaussian() * 0.04, random.nextGaussian() * 0.07));
            ball.moveTo(origin.x, origin.y - ball.getBbHeight() / 2, origin.z);
            server.addFreshEntity(ball);
        }
        playSound(UCDM.SAUROPHAGANAX_SPIT.get(), 5, 0.75F);
    }

    private void quake(ServerLevel server) {
        BlockPos center = quakeCenter == null ? blockPosition() : quakeCenter;
        areaImpact(server, center, QUAKE_RADIUS, Config.SAURON.skill("quake"));
    }

    private void areaImpact(ServerLevel server, BlockPos center, int radius, float damage) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center).inflate(radius), this::validVictim)) {
            if (victim.position().distanceToSqr(Vec3.atCenterOf(center)) <= radius * radius) strike(victim, damage);
        }
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > radius * radius) continue;
            for (int y = -1; y <= 12; y++) terrainQueue.add(center.offset(x, y, z));
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.getX(), center.getY() + 1, center.getZ(), 40, radius * 0.65, 1, radius * 0.65, 0);
        server.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5, 0.5F);
        unreachableTicks = 0;
    }

    // --- Electrokinesis ---
    private static Vec3 chest(LivingEntity entity) { return entity.position().add(0, entity.getBbHeight() * 0.6, 0); }
    private boolean canShock(ServerLevel server, Vec3 from, LivingEntity victim) {
        return validVictim(victim) && chest(victim).distanceTo(from) <= SHOCK_RANGE && !LightAreaEffects.sheltered(server, from, victim);
    }
    /** A bolt from one of its hands (wherever the model has it) to a point. */
    private void arc(ServerLevel server, boolean right, Vec3 to, int ticks) {
        send(server, right ? ElectroniteArcPayload.SAURON_RIGHT_HAND : ElectroniteArcPayload.SAURON_LEFT_HAND, null, onWorld(right ? "mao_d" : "mao_e"), to, ticks);
    }
    private void arc(ServerLevel server, Vec3 from, Vec3 to, int ticks) { send(server, ElectroniteArcPayload.NONE, null, from, to, ticks); }
    private void send(ServerLevel server, int anchor, LivingEntity victim, Vec3 from, Vec3 to, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new ElectroniteArcPayload(getId(),
                random.nextInt(3) == 0 ? ElectroniteArcPayload.LIGHTNING_YELLOW : ElectroniteArcPayload.LIGHTNING_BLUE, anchor, victim == null ? -1 : victim.getId(), from, to, ticks));
    }
    /**
     * One pulse of the current: it leaps from a paw to its prey (or to whoever is nearest, if that got away or hid) and on from
     * one to the next, up to eight more, a little weaker at each. Walls stop it.
     */
    void shock(ServerLevel server, LivingEntity target) {
        boolean right = (castTicks - THUNDER_HIT) / SHOCK_GAP % 2 == 0;
        Vec3 paw = onWorld(right ? "mao_d" : "mao_e").add(0, 0.6, 0), from = paw;
        var near = new java.util.ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SHOCK_RANGE + SHOCK_CHAIN * SHOCK_JUMP), this::validVictim));
        LivingEntity next = target != null && canShock(server, paw, target) ? target : nearest(server, near, paw, SHOCK_RANGE);
        float damage = Config.SAURON.skill("electrokinesis");
        for (int jump = 0; next != null && jump <= SHOCK_CHAIN; jump++) {
            Vec3 at = chest(next);
            send(server, jump > 0 ? ElectroniteArcPayload.NONE : right ? ElectroniteArcPayload.SAURON_RIGHT_HAND : ElectroniteArcPayload.SAURON_LEFT_HAND, next, from, at, 4);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.3, 0.4, 0.3, 0.3);
            near.remove(next);
            if (!Jets.stopped(next, from)) strike(next, damage);
            damage *= SHOCK_LOSS;
            from = at;
            next = nearest(server, near, at, SHOCK_JUMP);
        }
        for (int i = 0; i < 4; i++) {   // what finds no one runs over the ground
            double a = random.nextDouble() * Math.PI * 2, far = 3 + random.nextDouble() * 4;
            arc(server, paw, new Vec3(paw.x + Math.cos(a) * far, getY() + 0.1, paw.z + Math.sin(a) * far), 3);
        }
        playSound(UCDM.ELECTRONITE_ZAP.get(), 4, 0.7F + random.nextFloat() * 0.25F);
    }
    private LivingEntity nearest(ServerLevel server, java.util.List<LivingEntity> among, Vec3 from, double reach) {
        return among.stream().filter(e -> e.isAlive() && chest(e).distanceTo(from) <= reach).sorted(java.util.Comparator.comparingDouble(e -> chest(e).distanceToSqr(from)))
                .filter(e -> !LightAreaEffects.sheltered(server, from, e)).findFirst().orElse(null);
    }

    /** One meteor: over a spot around its prey, or ({@code aimed}) over where its prey will be by the time it falls. The ground is marked. */
    void meteor(ServerLevel server, LivingEntity target, boolean aimed) {
        MeteorEntity meteor = UCDM.METEOR.get().create(server);
        if (meteor == null) return;
        Vec3 lead = preyMotion.scale(MeteorEntity.fall(40));
        if (lead.length() > 16) lead = lead.normalize().scale(16);
        double x = target.getX() + (aimed ? lead.x : (random.nextDouble() - 0.5) * 24);
        double z = target.getZ() + (aimed ? lead.z : (random.nextDouble() - 0.5) * 24);
        double y = Math.min(server.getMaxBuildHeight() - 3, target.getY() + 40);
        meteor.setPos(x, y, z);
        meteor.setOwner(this);
        meteor.setDeltaMovement(0, -MeteorEntity.START_SPEED, 0);
        server.addFreshEntity(meteor);
        Vec3 from = new Vec3(x, y, z);
        BlockHitResult ground = server.clip(new ClipContext(from, from.add(0, -100, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, meteor));
        if (ground.getType() == HitResult.Type.BLOCK) mark(server, ground.getLocation(), MeteorEntity.RADIUS, MeteorEntity.fall(y - ground.getLocation().y));
    }

    private boolean validVictim(LivingEntity entity) {
        return BossTargeting.validVictim(this, entity);
    }

    private void strike(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), damage);
    }

    static void ignite(ServerLevel server, BlockPos pos) {
        if (server.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(server, pos, net.minecraft.core.Direction.UP) && !Jets.shelters(server, pos, null))
            server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
    }

    /** The push: everyone inside the red sphere is hurled away from it, up to 40 blocks. */
    void push(ServerLevel server) {
        Vec3 core = core();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(core, core).inflate(PUSH_RADIUS + 1), this::validVictim)) {
            if (victim.getBoundingBox().getCenter().distanceTo(core) > PUSH_RADIUS + victim.getBbWidth() / 2) continue;
            strike(victim, Config.SAURON.skill("gravity_push"));
            Vec3 direction = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (direction.lengthSqr() < 0.1) direction = BodyPart.offset(yBodyRot, 0, 0, 1);
            flights.put(victim.getUUID(), new GravityFlight(false, victim.position(), direction, PUSH_TICKS));
        }
    }
    /** The pull tears weak blocks out of the way of whom it drags; false when something in the way holds. */
    private boolean clear(ServerLevel server, LivingEntity victim, Vec3 motion) {
        AABB way = victim.getBoundingBox().expandTowards(motion.x, Math.max(0, motion.y), motion.z).inflate(0.1, 0, 0.1);
        boolean open = true;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(way.minX, way.minY + 0.01, way.minZ), BlockPos.containing(way.maxX, way.maxY, way.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (state.getCollisionShape(server, pos).isEmpty()) continue;
            if (state.getDestroySpeed(server, pos) >= 0 && state.getBlock().getExplosionResistance() < 600) server.destroyBlock(pos.immutable(), false, this);
            else open = false;
        }
        return open;
    }
    private void tickGravity(ServerLevel server) {
        var iterator = flights.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Entity entity = server.getEntity(entry.getKey());
            GravityFlight flight = entry.getValue();
            if (!(entity instanceof LivingEntity victim) || !validVictim(victim)) { iterator.remove(); continue; }
            if (--flight.remaining <= 0) { stopFlight(victim); iterator.remove(); continue; }
            Vec3 motion;
            if (flight.pull) {
                Vec3 destination = position().add(flight.start.subtract(position()).multiply(1, 0, 1).normalize().scale(4));
                double distance = victim.position().multiply(1, 0, 1).distanceTo(destination.multiply(1, 0, 1));
                if (distance < 1.5) {   // here: the jaws or the horns are next
                    stopFlight(victim); iterator.remove();
                    if (victim == getTarget()) comboUntil = tickCount + 40;
                    continue;
                }
                double altitude = distance < 9 ? getY() + 0.3 : Math.max(flight.start.y, getY()) + 5;   // up and over, then down at its feet
                motion = new Vec3(0, Math.max(-1.2, Math.min(0.75, altitude - victim.getY())), 0);
                if (victim.getY() >= altitude - 1) motion = motion.add(destination.subtract(victim.position()).multiply(1, 0, 1).normalize().scale(Math.min(2.5, distance)));
                victim.fallDistance = 0;
                boolean held = !clear(server, victim, motion) && flight.last != null && victim.position().distanceToSqr(flight.last) < 0.04;
                flight.stuck = held ? flight.stuck + 1 : 0;
                flight.last = victim.position();
                if (flight.stuck >= PULL_STUCK) { stopFlight(victim); iterator.remove(); continue; }   // obsidian and the like hold
            } else {
                double thrown = victim.position().subtract(flight.start).horizontalDistance();
                if (thrown >= PUSH_DISTANCE) { stopFlight(victim); iterator.remove(); continue; }
                motion = flight.direction.scale(Math.max(0.6, Math.min(3, (PUSH_DISTANCE - thrown) / 4))).add(0, flight.remaining > PUSH_TICKS - 8 ? 0.6 : -0.15, 0);
            }
            victim.setDeltaMovement(motion);
            victim.hurtMarked = true;
            server.sendParticles(flight.pull ? BLUE_GRAVITY : RED_GRAVITY, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 4,
                    victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0);
            if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(victim));
        }
    }

    private void stopFlight(LivingEntity victim) {
        victim.setDeltaMovement(0, victim.getDeltaMovement().y, 0);
        victim.hurtMarked = true;
        if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(victim));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isFrozen() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // the ice protects it
        if (Config.SAURON.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS) || source.getEntity() instanceof MadeInSauronEntity
                || source.getDirectEntity() instanceof MeteorEntity
                // a fireball of its own only wounds it when struck back, and once: not with the explosion too
                || source.getDirectEntity() instanceof SauronFireballEntity ball && (!ball.isReturned() || source.is(DamageTypeTags.IS_EXPLOSION)))) return false;
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        String category = damageCategory(source);
        long now = level().getGameTime();
        if (!Config.SAURON.passive("adaptation")) adaptations.clear();
        Adaptation adaptation = Config.SAURON.passive("adaptation") ? adaptations.computeIfAbsent(category, k -> new Adaptation(now)) : new Adaptation(now);
        if (now - adaptation.started >= 400) { adaptation = new Adaptation(now); adaptations.put(category, adaptation); }
        float reduced = amount * (1 - adaptation.level * 0.25F);
        float before = getHealth();
        boolean hit = super.hurt(source, reduced);
        if (hit) {
            recentDamage += Math.max(0, before - getHealth());
            adaptation.hits++;
            int known = adaptation.level;
            adaptation.level = Math.min(MAX_ADAPTATION, adaptation.hits / 3);
            if (adaptation.level > known) adapted(category);
            BossTargeting.revealAggressor(this, source);
        }
        return hit;
    }

    // --- Adaptation, for all to see ---
    /** The kinds of damage it adapts to, as shown on it and under its boss bar (any other counts as "other"), and the colour of each. */
    public static final java.util.List<String> ADAPTS = java.util.List.of("armed", "unarmed", "projectile", "explosion", "other");
    public static final int[] ADAPT_COLORS = {0xFF4A3C, 0xFFC04A, 0x4FA8FF, 0xC06BFF, 0x5CF0A0};
    /** 25% less at each of its levels: never less than a quarter of the blow gets through. */
    static final int MAX_ADAPTATION = 3;
    private static final EntityDataAccessor<Integer> ADAPTED = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.INT);
    /** How far it has adapted to that kind of damage, 0 to 3. */
    public int adaptation(int kind) { return level(entityData.get(ADAPTED), kind); }
    public static int level(int packed, int kind) { return packed >> kind * 2 & 3; }
    private static int kind(String category) { int i = ADAPTS.indexOf(category); return i < 0 ? ADAPTS.size() - 1 : i; }
    private void showAdaptations() {
        int packed = 0;
        for (var entry : adaptations.entrySet()) {
            int kind = kind(entry.getKey());
            packed = packed & ~(3 << kind * 2) | Math.max(level(packed, kind), entry.getValue().level) << kind * 2;
        }
        if (packed == entityData.get(ADAPTED)) return;
        entityData.set(ADAPTED, packed);
        for (ServerPlayer player : bossBar.getPlayers()) PacketDistributor.sendToPlayer(player, new BossBarAdaptationPayload(bossBar.getId(), packed));
    }
    /** Its hide has just learnt to bear that kind of blow a little better. */
    private void adapted(String category) {
        showAdaptations();
        if (!(level() instanceof ServerLevel server)) return;
        int color = ADAPT_COLORS[kind(category)];
        sphere(server, core(), 5, color, 12);
        ring(server, new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 2), position(), 3.5, 28, 0.6);
        playSound(SoundEvents.BEACON_POWER_SELECT, 3, 0.6F + 0.15F * adaptations.get(category).level);
    }

    private String damageCategory(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return "explosion";
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return "projectile";
        if (source.getEntity() instanceof LivingEntity attacker) return attacker.getMainHandItem().isEmpty() ? "unarmed" : "armed";
        return source.getMsgId();
    }

    @Override protected SoundEvent getAmbientSound() { return isFrozen() ? null : UCDM.SAURON_AMBIENT.get(); }
    @Override public boolean isPushable() { return !isFrozen() && super.isPushable(); }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override public boolean fireImmune() { return Config.SAURON.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.SAURON.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.SAURON.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); if (!isFrozen()) showBar(player); }
    private void showBar(ServerPlayer player) {
        net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "sauron");
        PacketDistributor.sendToPlayer(player, new BossBarAdaptationPayload(bossBar.getId(), entityData.get(ADAPTED)));
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuitActivity.clear(); stopLeap(); bossBar.removeAllPlayers(); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns);
        tag.putInt("GlobalCooldown", globalCooldown);
        if (isFrozen()) tag.putBoolean("UcdmFrozen", true);
        if (leapStart != null) {
            CompoundTag leap = new CompoundTag();
            leap.putDouble("StartX", leapStart.x); leap.putDouble("StartY", leapStart.y); leap.putDouble("StartZ", leapStart.z);
            leap.putDouble("TargetX", leapDestination.x); leap.putDouble("TargetY", leapDestination.y); leap.putDouble("TargetZ", leapDestination.z);
            leap.putInt("FlightTicks", leapFlightTicks);
            leap.putInt("Flight", leapFlight);
            leap.putDouble("Height", leapHeight);
            leap.putBoolean("WasNoGravity", leapWasNoGravity);
            tag.put("DevastatingLeap", leap);
        }
        CompoundTag savedAdaptations = new CompoundTag();
        adaptations.forEach((category, adaptation) -> {
            CompoundTag value = new CompoundTag();
            value.putInt("Hits", adaptation.hits);
            value.putLong("Remaining", Math.max(0, 400 - (level().getGameTime() - adaptation.started)));
            savedAdaptations.put(category, value);
        });
        tag.put("Adaptations", savedAdaptations);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        entityData.set(FROZEN, tag.getBoolean("UcdmFrozen"));
        if (tag.contains("DevastatingLeap")) {
            CompoundTag leap = tag.getCompound("DevastatingLeap");
            leapStart = new Vec3(leap.getDouble("StartX"), leap.getDouble("StartY"), leap.getDouble("StartZ"));
            leapDestination = new Vec3(leap.getDouble("TargetX"), leap.getDouble("TargetY"), leap.getDouble("TargetZ"));
            leapFlight = Math.max(LEAP_MIN_FLIGHT, Math.min(LEAP_MAX_FLIGHT, leap.contains("Flight") ? leap.getInt("Flight") : LEAP_MAX_FLIGHT));
            leapFlightTicks = Math.max(0, Math.min(leapFlight, leap.getInt("FlightTicks")));
            leapHeight = leap.getDouble("Height");
            leapWasNoGravity = leap.getBoolean("WasNoGravity");
            setNoGravity(true);
            entityData.set(CAST, LEAP);
            castTicks = LEAP_LAUNCH + leapFlightTicks;
        }
        adaptations.clear();
        CompoundTag savedAdaptations = tag.getCompound("Adaptations");
        for (String category : savedAdaptations.getAllKeys()) {
            CompoundTag value = savedAdaptations.getCompound(category);
            long remaining = Math.max(0, Math.min(400, value.getLong("Remaining")));
            if (remaining == 0) continue;
            Adaptation adaptation = new Adaptation(level().getGameTime() - 400 + remaining);
            adaptation.hits = Math.max(0, value.getInt("Hits"));
            adaptation.level = Math.min(MAX_ADAPTATION, adaptation.hits / 3);
            adaptations.put(category, adaptation);
        }
        showAdaptations();
    }

    private static class Adaptation {
        final long started;
        int hits, level;
        Adaptation(long started) { this.started = started; }
    }

    private static class GravityFlight {
        final boolean pull;
        final Vec3 start, direction;
        int remaining, stuck;
        Vec3 last;
        GravityFlight(boolean pull, Vec3 start, Vec3 direction, int remaining) {
            this.pull = pull; this.start = start; this.direction = direction; this.remaining = remaining;
        }
    }
}
