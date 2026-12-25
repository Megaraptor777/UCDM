package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * King Lurker, the Elder of the lurkers: nine blocks of four-legged insect with a dinosaur's neck, antlers, a sail and a gold crown,
 * that every monster bows to. He bites, claws, tosses with his antlers, tramples and sweeps with his abdomen; heals without pause,
 * climbs walls and tears through anything but bedrock. He sidesteps projectiles and most blows, until he runs out of breath.
 * He shuts himself in a force field that enough blows shatter, lays golden eggs, breathes up to three violet Gamma Rays, leaps
 * upon them, bursts, calls his soldiers, gives orders nobody had better disobey, stings, ties his life to his children's,
 * walls the fight in and crowns an heir. Every blow happens where and when the model shows it (Recursos/king_lurker, {@link ModelPaths}).
 */
public class KingLurkerEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.KING_LURKER, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.KING_LURKER_ROAR.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.INT), ATTACK = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.INT),
            DODGE = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** The entity ids of the children the Astral Map ties him to. */
    private static final EntityDataAccessor<CompoundTag> LINKS = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.COMPOUND_TAG);

    // --- Skills ---
    public static final int FIELD = 1, CHILDREN = 2, GAMMA = 3, LEAP = 4, BLAST = 5, SOLDIERS = 6, DECREE = 7, STING = 8, MAP = 9, BARRIER = 10, HEIR = 11, BREATHLESS = 12, STUNNED = 13, ARRIVE = 14, ABILITY_COUNT = 15;
    private static final String[] ANIMATION = {null, "skill_field", "skill_eggs", "skill_gamma", "skill_leap", "skill_blast", "skill_soldiers", "skill_decree", "skill_sting", "skill_map", "skill_barrier", "skill_heir",
            "breathless", "stunned", "arrive"};
    private static final int[] LENGTH = {0, 28, 56, 58, 24, 46, 42, 48, 52, 44, 48, 44, 60, 60, 64};
    public static final int DODGE_LEFT = 1, DODGE_RIGHT = 2, DODGE_BACK = 3, DODGE_FORWARD = 4, DODGE_JUMP = 5;
    private static final String[] DODGES = {null, "dodge_left", "dodge_right", "dodge_back", "dodge_forward", "dodge_jump"};
    public static final int FIELD_RAISE = 14, FIELD_TICKS = 100, SOLDIERS_AT = 22, DECREE_AT = 14, MAP_AT = 20, MAP_TICKS = 400, BARRIER_AT = 18, HEIR_AT = 22;
    /** The ticks of each egg he lays, and of each drop of acid. */
    static final int[] EGGS_AT = {14, 19, 24, 29, 34, 39, 44}, STING_AT = {20, 26, 32};
    public static final int GAMMA_START = 20, GAMMA_END = 50, GAMMA_TARGETS = 3, LEAP_WINDUP = 8, LEAP_FLIGHT = 6, BLAST_AT = 30, DODGE_TICKS = 12, DODGE_JUMP_TICKS = 24;
    /** Dodges in a row before he has to stop for breath, and how long he may rest between them for the count to go on. */
    static final int BREATH = 4, BREATH_REST = 100;
    static final double GAMMA_RANGE = 48, BLAST_RADIUS = 8, MELEE_DODGE_CHANCE = 0.6;
    /** The orders he gives, how long after one he judges, and how far it is heard. */
    static final int KNEEL = 1, AVERT = 2, MOVE = 3, DECREE_GRACE = 50;
    static final double DECREE_RANGE = 48;
    /** The renderer draws the model 2.27 times its size: nine blocks from the ground to the tips of the antlers. */
    public static final float SCALE = 2.27F;
    private static final ModelPaths PATHS = new ModelPaths("king_lurker");
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.62F, 0.25F, 1F), 1.6F),
            GREEN = new DustParticleOptions(new Vector3f(0.45F, 1F, 0.25F), 2F);

    // --- Physical attacks ---
    public static final int BITE = 1, CLAW = 2, ANTLER = 3, TRAMPLE = 4, SWEEP = 5;
    private static final int[] ATTACK_LENGTH = {0, 22, 26, 28, 32, 30};
    static final int[] ATTACK_HIT = {0, 10, 9, 13, 10, 11};
    static final int CLAW_SECOND = 16, TRAMPLE_SECOND = 16, TRAMPLE_LAST = 23, SWEEP_END = 18;
    /** How far from the middle of his body the jaws, the claws, the antlers and the abdomen reach, and how far around him a trampling is felt. */
    public static final double BITE_REACH = 11.6, CLAW_REACH = 7.6, ANTLER_REACH = 11, TRAMPLE_RADIUS = 5.6, SWEEP_REACH = 8.6, JAWS = 7.4;
    /** How near he goes to his prey: where his jaws close, or within his claws; drawn again after each blow. */
    private double standoff = 8.4;
    private final Set<Entity> struck = new HashSet<>();
    private int attackTicks, attackCooldown, sweepCooldown, trampleCooldown;

    private final BodyPart head = new BodyPart(this, 2.4F, 2.2F), neck = new BodyPart(this, 2.1F, 2.6F), chest = new BodyPart(this, 2.8F, 2.8F), abdomen1 = new BodyPart(this, 3.4F, 2.6F), abdomen2 = new BodyPart(this, 3F, 2.4F),
            sting = new BodyPart(this, 1.7F, 1.6F);
    private final BodyPart[] parts = {head, neck, chest, abdomen1, abdomen2, sting};
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, lastHurtSound = -100, dodgeTicks, dodgeCooldown, dodgesInRow, lastDodge = -1000, wallTicks, freeTicks, idleTicks, mapTicks, order, orderTicks;
    private float fieldHealth;
    private long nextBreak;
    private Vec3 dodgeVelocity = Vec3.ZERO, leapStart, leapEnd;
    private final List<LivingEntity> rayVictims = new ArrayList<>();
    private final List<UUID> links = new ArrayList<>();
    private final Map<UUID, Vec3> stood = new HashMap<>();
    private UUID heir;
    /** The kinds of monster still to hatch from this clutch, and the eggs in it. */
    final List<EntityType<?>> brood = new ArrayList<>();
    private int clutch;

    public KingLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 900; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2400).add(Attributes.ATTACK_DAMAGE, 260)
                .add(Attributes.ARMOR, 16).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(DODGE, 0); builder.define(CLIMBING, false); builder.define(LINKS, new CompoundTag());
    }
    /** Climbs like a spider, but searches only short stretches of path at a time, like the other bosses. */
    @Override protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level) {
            @Override protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUp, int accuracy, float range) {
                return super.createPath(targets, regionOffset, offsetUp, accuracy, Math.min(range, 32));
            }
        };
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0 && dodgeKind() == 0) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                // goals are only weighed every other tick, so this one may still be running a tick into an attack or a skill
                if (flatDistance(target) < standoff && beside(target) && ahead(target) > 0.6 && getSensing().hasLineOfSight(target)) { getNavigation().stop(); turnTo(target, 9); }   // near enough: he does not walk over his prey
                if (attack() != 0 || cast() != 0 || dodgeKind() != 0 || attackCooldown > 0 || !BossTargeting.validVictim(KingLurkerEntity.this, target) || !getSensing().hasLineOfSight(target)) return;
                int kind = chooseAttack(target);
                if (kind != 0) { startAttack(kind, target); standoff = random.nextInt(5) < 3 ? 8.4 : 6.2; }
                else if (withinReach(target)) turnTo(target, 9);
            }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when the attack goes as animated (the right claw first, the right leg), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }
    public int dodgeKind() { return entityData.get(DODGE); }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    public boolean isDodging() { return dodgeTicks > 0; }
    public boolean isLeaping() { return leapStart != null; }
    /** Out of breath or stunned: he dodges nothing. */
    public boolean tired() { return cast() == BREATHLESS || cast() == STUNNED; }
    public int castTicks() { return level().isClientSide ? cast() == 0 ? 0 : tickCount - castStarted : castTicks; }
    static float skill(String name) { return Config.KING_LURKER.skill(name); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() {
        if (dodgeKind() != 0) return DODGES[dodgeKind()];
        String mirrored = side() > 0 ? "" : "_m";
        return switch (attack()) { case BITE -> "attack_bite"; case CLAW -> "attack_claw" + mirrored; case ANTLER -> "attack_antler"; case TRAMPLE -> "attack_trample" + mirrored; case SWEEP -> "attack_sweep" + mirrored; default -> ANIMATION[cast()]; };
    }
    /** How far into the animation from {@link #acting()} he is, in ticks. */
    public int actingTicks() {
        if (dodgeKind() != 0) return level().isClientSide ? tickCount - dodgeStarted : (dodgeKind() == DODGE_JUMP ? DODGE_JUMP_TICKS : DODGE_TICKS) - dodgeTicks;
        return attack() != 0 ? level().isClientSide ? tickCount - attackStarted : attackTicks : castTicks();
    }
    private Vec3 onModel(String point) {
        String animation = acting();
        return animation != null ? PATHS.at(animation, point, actingTicks()) : PATHS.at("idle", point, tickCount);
    }
    Vec3 onWorld(String point) { Vec3 at = onModel(point); return local(at.x, at.y, at.z); }
    /** A point {@code right}, {@code up} and {@code forward} blocks from his feet, as his body is turned. */
    Vec3 local(double right, double up, double forward) { return position().add(BodyPart.offset(yBodyRot, right, up, forward)); }
    /** Where a point of the model is on this frame, for the renderers. */
    public Vec3 pointAt(String point, float partial) {
        String animation = acting(); int tick = actingTicks();
        Vec3 a = animation != null ? PATHS.at(animation, point, tick) : PATHS.at("idle", point, tickCount), b = animation != null ? PATHS.at(animation, point, tick + 1) : PATHS.at("idle", point, tickCount + 1), at = a.lerp(b, partial);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }
    Vec3 core() { return position().add(0, 3.4, 0); }
    /** The Force Field is as long as he is: half its width, height and length, and how high its middle is. */
    public static final Vec3 FIELD_SIZE = new Vec3(5.4, 6.2, 9);
    public static final double FIELD_HEIGHT = 4;
    /** The point of the field in that direction, from his middle: to his left, up and ahead. */
    private Vec3 shell(Vec3 d) { return local(d.x * FIELD_SIZE.x, FIELD_HEIGHT + d.y * FIELD_SIZE.y, d.z * FIELD_SIZE.z); }
    private void place(BodyPart part, String point, double half) { Vec3 at = onModel(point); part.place(at.x, at.y - half, at.z); }
    @Override public void aiStep() {
        super.aiStep();
        place(head, "cabeca", 1.1); place(neck, "pescoco", 1.4); place(chest, "peito", 1.4); place(abdomen1, "abdome_1", 1.3); place(abdomen2, "abdome_2", 1.2); place(sting, "ferrao", 0.6);
    }

    // --- Physical attacks ---
    /** Whether some blow of his reaches it from where he is. */
    boolean withinReach(LivingEntity target) { return flatDistance(target) <= ANTLER_REACH + target.getBbWidth() / 2 && beside(target); }
    private double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over his head nor under his feet. */
    private boolean beside(Entity entity) { return entity.getY() < getY() + 6 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    private double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }
    void turnTo(Entity target, float step) { turn(target.position(), step, 0); }
    private void turn(Vec3 to, float step, float round) {
        float yaw = (float) Math.toDegrees(Math.atan2(to.z - getZ(), to.x - getX())) - 90 + round;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step)); yBodyRot = getYRot();
    }
    private List<LivingEntity> victims(double range, Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> BossTargeting.validVictim(this, e) && beside(e) && test.test(e));
    }
    /** Whoever stands between those two distances ahead of him, no further to the side than {@code half}. */
    private List<LivingEntity> lane(double near, double far, double half) {
        return victims(far, e -> { double w = e.getBbWidth() / 2, d = ahead(e) * flatDistance(e); return d >= near - w && d <= far + w && Math.abs(toTheRight(e)) <= half + w; });
    }
    private List<LivingEntity> around(Vec3 at, double radius) { return victims(radius + 5, e -> Math.hypot(e.getX() - at.x, e.getZ() - at.z) <= radius + e.getBbWidth() / 2); }
    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!beside(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target);
        if (ahead < 0.1 && sweepCooldown == 0 && distance <= SWEEP_REACH - 0.6 + half) return SWEEP;
        if (trampleCooldown == 0 && onGround() && distance <= TRAMPLE_RADIUS - 0.8 + half && (ahead < 0.6 || distance < 3.6 || random.nextInt(3) == 0)) return TRAMPLE;
        if (ahead < 0.75) return 0;
        if (distance <= CLAW_REACH - 0.4 + half && distance >= 2.6 && distance < JAWS) return CLAW;
        if (distance > ANTLER_REACH - 0.4 + half || distance < JAWS) return 0;   // nearer than that his head would pass over it
        return random.nextInt(3) == 0 ? ANTLER : BITE;
    }
    /** Begins a physical attack, on the side his target (if any) is. */
    void startAttack(int kind, @Nullable LivingEntity target) {
        attackTicks = 0; struck.clear();
        entityData.set(ATTACK, (kind == CLAW || kind == TRAMPLE || kind == SWEEP) && target != null && toTheRight(target) < 0 ? -kind : kind);
        getNavigation().stop();
        playSound(SoundEvents.RAVAGER_ROAR, 1.8F, kind == TRAMPLE ? 0.45F : 0.6F); playSound(SoundEvents.SPIDER_AMBIENT, 2, 0.4F);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind], t = ++attackTicks;
        LivingEntity target = getTarget();
        if (kind == SWEEP) { if (target != null && t < hit - 4) turn(target.position(), 14, 180); setYHeadRot(yBodyRot); }
        else if (target != null && t < hit - 1) turnTo(target, 10);
        if (t == hit - 2) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
        switch (kind) {
            case BITE -> {
                if (t == hit) {
                    for (LivingEntity victim : lane(6.4, BITE_REACH, 1.5)) wound(victim, 1, Vec3.ZERO, 0);
                    Vec3 jaws = onWorld("boca");
                    playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.5F); server.sendParticles(ParticleTypes.CRIT, jaws.x, jaws.y, jaws.z, 18, 0.5, 0.4, 0.5, 0.3);
                }
            }
            case CLAW -> {   // one hand and then the other
                if (t == hit || t == CLAW_SECOND) {
                    int hand = t == hit ? side() : -side();
                    struck.clear();
                    for (LivingEntity victim : lane(1.5, CLAW_REACH, 2.4)) wound(victim, 0.55F, BodyPart.offset(yBodyRot, -0.35 * hand, 0, 0.1), 0.1);
                    Vec3 claw = onWorld(hand > 0 ? "garra_d" : "garra_e");
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, claw.x, claw.y + 0.6, claw.z, 3, 0.7, 0.4, 0.7, 0);
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 2, hand == side() ? 0.5F : 0.6F);
                }
            }
            case ANTLER -> {   // lowered to the ground and thrown up, with whoever was on them
                if (t == hit) {
                    for (LivingEntity victim : lane(4, ANTLER_REACH, 2)) wound(victim, 1.1F, BodyPart.offset(yBodyRot, 0, 0, -0.35), 1.25);
                    Vec3 tips = onWorld("galhada");
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, tips.x, tips.y, tips.z, 4, 0.8, 1, 0.8, 0); playSound(SoundEvents.GOAT_RAM_IMPACT, 3, 0.5F);
                }
            }
            case TRAMPLE -> {   // one foreleg, the other, and then all his weight
                if (t == hit || t == TRAMPLE_SECOND) {
                    Vec3 foot = onWorld((t == hit) == (side() > 0) ? "pe1_d" : "pe1_e"); struck.clear();
                    for (LivingEntity victim : around(foot, 3)) wound(victim, 0.45F, Vec3.ZERO, 0.15);
                    stamp(server, foot, 2.4);
                } else if (t == TRAMPLE_LAST) {
                    struck.clear();
                    for (LivingEntity victim : around(position(), TRAMPLE_RADIUS)) wound(victim, 0.8F, away(position(), victim).scale(0.9), 0.6);
                    stamp(server, position(), TRAMPLE_RADIUS);
                }
            }
            case SWEEP -> { if (t >= hit && t <= SWEEP_END) sweepAbdomen(server); }
            default -> { }
        }
        if (t < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; attackCooldown = 5;
        if (kind == SWEEP) sweepCooldown = 40;
        if (kind == TRAMPLE) trampleCooldown = 90;
    }
    /** This tick's stretch of the abdomen's way round behind him: whoever stands in it is hit, once each attack. */
    private void sweepAbdomen(ServerLevel server) {
        Vec3 before = PATHS.at(acting(), "ferrao", attackTicks - 1), now = PATHS.at(acting(), "ferrao", attackTicks);
        double from = Math.atan2(before.x, -before.z), to = Math.atan2(now.x, -now.z);   // 0: straight behind
        for (LivingEntity victim : victims(SWEEP_REACH, e -> flatDistance(e) <= SWEEP_REACH + e.getBbWidth() / 2)) {
            double angle = Math.atan2(toTheRight(victim), -ahead(victim) * flatDistance(victim)), margin = 0.2 + (1.2 + victim.getBbWidth() / 2) / Math.max(2, flatDistance(victim));
            if (angle < Math.min(from, to) - margin || angle > Math.max(from, to) + margin || struck.contains(victim)) continue;
            wound(victim, 0.9F, away(position(), victim).add(BodyPart.offset(yBodyRot, side(), 0, 0)).normalize().scale(1.6), 0.45);
        }
        Vec3 end = local(now.x, now.y, now.z);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y + 0.5, end.z, 2, 0.5, 0.4, 0.5, 0); dust(server, end, 8, 0.8);
    }
    static Vec3 away(Vec3 from, Entity victim) {
        Vec3 out = victim.position().subtract(from).multiply(1, 0, 1);
        return out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
    }
    /** A share of his base damage, once per blow, and the throw that goes with it. */
    private boolean wound(LivingEntity victim, float share, Vec3 push, double up) { return struck.add(victim) && strike(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share, push, up); }
    boolean strike(LivingEntity victim, float damage, Vec3 push, double up) {
        victim.invulnerableTime = 0;
        if (!victim.hurt(damageSources().mobAttack(this), damage)) return false;
        if (up > 0 || push.lengthSqr() > 0) { victim.push(push.x, up, push.z); victim.hurtMarked = true; }
        return true;
    }
    static void dust(ServerLevel server, Vec3 at, int count, double spread) {
        BlockState ground = server.getBlockState(BlockPos.containing(at.x, at.y - 0.6, at.z));
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, 0.15);
    }
    private void stamp(ServerLevel server, Vec3 at, double radius) {
        Vec3 floor = new Vec3(at.x, getY(), at.z);
        dust(server, floor, 50, radius * 0.35);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * i / 12;
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + Math.cos(a), getY() + 0.2, at.z + Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.03 * radius);
            dust(server, floor.add(Math.cos(a) * radius * 0.7, 0, Math.sin(a) * radius * 0.7), 3, 0.3);
        }
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5F, 0.55F);
    }
    @Override public boolean doHurtTarget(Entity target) {
        return target instanceof LivingEntity victim && BossTargeting.validVictim(this, victim) && victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting() || attack() != 0 || dodgeTicks > 0) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if ((isCasting() || attack() != 0) && dodgeTicks == 0 && !isLeaping()) setDeltaMovement(0, getDeltaMovement().y, 0);
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        heal(Config.KING_LURKER.regeneration() / 20F * (heir(server) != null ? 2 : 1));   // continuous: a little every tick, twice as much while his heir lives
        if (mapTicks > 0) tickMap(server);
        if (order != 0) tickOrder(server);
        if (!isNoAi() && fall.lands(this, isInWater() || isInLava() || isLeaping() || dodgeTicks > 0 || isClimbing()) && cast() == 0) stamp(server, position(), 4);
        // Debounced, so brushing a wall for a tick does not flip the climbing pose on and off.
        if (horizontalCollision) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
        if (wallTicks >= 3) entityData.set(CLIMBING, true); else if (freeTicks >= 6) entityData.set(CLIMBING, false);
        if (dodgeCooldown > 0) dodgeCooldown--;
        tickDodge();
        if (Config.KING_LURKER.passive("supernatural_sense")) senseProjectiles(server);
        if (tickCount % 20 == 0) hunt(server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (sweepCooldown > 0) sweepCooldown--;
        if (trampleCooldown > 0) trampleCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); entityData.set(ATTACK, 0); return; }
        if (attack() != 0) { tickAttack(server); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null) { if (!isNoAi() && dodgeTicks == 0) prowl(); return; }
        idleTicks = 0;
        if (isNoAi() || dodgeTicks > 0) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    public int castStarted = -100, attackStarted = -100, dodgeStarted = -100, landStarted = -100;
    final BossFall fall = new BossFall();
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run"), CLIMB_STRIDE = PATHS.stride("climb");
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO, climb, climbO, climbed, climbedO, aim, aimO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    /** How much he clings to a wall, and how many climbing steps he has taken. */
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb); }
    public float climbed(float partial) { return Mth.lerp(partial, climbedO, climbed); }
    /** How much his neck follows his target in the middle of the Gamma Ray. */
    public float aim(float partial) { return Mth.lerp(partial, aimO, aim); }
    private void animateSteps() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling; climbO = climb; climbedO = climbed; aimO = aim;
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo), risen = (float) Math.abs(getY() - yo);
        boolean busy = acting() != null, clinging = isClimbing() && !onGround() && !busy, grounded = onGround() || clinging || isNoGravity() || isInWater() || isInLava();
        if (moved > 3) moved = 0;
        fall.track(getY(), busy || grounded);
        if (fall.strikes(grounded && !busy)) landStarted = tickCount;
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, fall.seen() && !clinging ? 1 : 0, 0.34F);
        climb = Mth.approach(climb, clinging ? 1 : 0, 0.12F); climbed += Math.min(risen, 1) / CLIMB_STRIDE * climb;
        aim = Mth.approach(aim, cast() == GAMMA && castTicks() > 8 && castTicks() < GAMMA_END ? 1 : 0, 0.12F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.2F : 0.26F) ? 1 : 0, 0.2F);
        float before = stride;
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && !busy && !clinging && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // two feet come down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.3F, 0.55F, false);
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.SPIDER_STEP, SoundSource.HOSTILE, 1.6F, 0.4F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 6; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(1), getY() + 0.1, getRandomZ(1), 0, 0.1, 0);
        }
    }
    @Override public void handleEntityEvent(byte id) { if (id == BossFall.EVENT) fall.announce(); else super.handleEntityEvent(id); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
        if (DODGE.equals(key) && dodgeKind() != 0) dodgeStarted = tickCount;
    }
    private void clientTick() {
        animateSteps();
        if (random.nextInt(4) == 0) {   // a golden glint over the crown
            Vec3 crown = onWorld("coroa");
            level().addParticle(ParticleTypes.WAX_ON, crown.x + random.nextGaussian() * 0.4, crown.y + random.nextDouble() * 0.5, crown.z + random.nextGaussian() * 0.4, 0, 0.02, 0);
        }
        if (cast() == GAMMA && castTicks() <= GAMMA_END) {
            Vec3 mouth = onWorld("boca");
            if (castTicks() < GAMMA_START) for (int i = 0; i < 2; i++) {   // violet light is drawn into his throat
                Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), from = mouth.add(d.scale(2.2));
                level().addParticle(ParticleTypes.REVERSE_PORTAL, from.x, from.y, from.z, -d.x * 0.18, -d.y * 0.18, -d.z * 0.18);
            }
            level().addParticle(VIOLET, mouth.x + random.nextGaussian() * 0.25, mouth.y + random.nextGaussian() * 0.25, mouth.z + random.nextGaussian() * 0.25, 0, 0, 0);
        }
        if (cast() == BREATHLESS && castTicks() % 14 == 4) { Vec3 mouth = onWorld("boca"); for (int i = 0; i < 8; i++) level().addParticle(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z, random.nextGaussian() * 0.05, -0.03, random.nextGaussian() * 0.05); }
        if (cast() == STUNNED && tickCount % 3 == 0) { Vec3 crown = onWorld("coroa"); double a = tickCount * 0.35; level().addParticle(ParticleTypes.ENCHANTED_HIT, crown.x + Math.cos(a) * 1.4, crown.y + 0.8, crown.z + Math.sin(a) * 1.4, 0, 0, 0); }
    }

    // --- Finding prey ---
    /** Players first, then anything else it can hunt; the monsters that bow to it are never its prey. */
    private void hunt(ServerLevel server) {
        if (isNoAi()) return;
        if (BossTargeting.afraid(this)) { setTarget(null); return; }
        if (BossTargeting.switchToVisiblePlayer(this, server)) return;
        LivingEntity current = getTarget();
        if (current != null && current.isAlive() && (current instanceof Player || !hasNearbyPlayer(server))) return;   // a player nearby is worth switching to
        LivingEntity best = null; double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BossTargeting.TRACKING_RANGE), this::canHunt)) {
            double score = distanceTo(candidate) - (candidate instanceof Player ? 64 : 0);
            if (score < bestScore) { bestScore = score; best = candidate; }
        }
        if (best != null && best != current) setTarget(best);
    }
    private boolean hasNearbyPlayer(ServerLevel server) {
        return !server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(64), this::canHunt).isEmpty();
    }
    boolean canHunt(LivingEntity candidate) {
        return BossTargeting.canTrack(this, candidate) && (!KingLurkerRules.subject(candidate) || BossTargeting.isAggressor(this, candidate));
    }
    private void prowl() {
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 10 + random.nextDouble() * 14;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        if (level() instanceof ServerLevel server) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, goal);
            if (landing != null) goal = landing;
        }
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Ability selection ---
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), wounded = getHealth() < getMaxHealth() * 0.6F, above = target.getY() - getY() > 5;
        long near = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e)).size();
        int children = KingLurkerRules.children(this, server);
        if (ready(FIELD) && !KingLurkerRules.shielded(this) && (wounded && random.nextFloat() < 0.3F || random.nextFloat() < 0.06F)) begin(FIELD, 500);
        else if (near > 0 && ready(BLAST) && (near >= 2 || random.nextFloat() < 0.3F)) begin(BLAST, 400);
        else if (ready(CHILDREN) && children < 8 && random.nextFloat() < 0.14F) begin(CHILDREN, 1400);
        else if (ready(SOLDIERS) && KingLurkerRules.soldiers(this, server) < 4 && random.nextFloat() < 0.14F) begin(SOLDIERS, 1000);
        else if (ready(MAP) && children >= 3 && mapTicks == 0 && random.nextFloat() < 0.2F) begin(MAP, 1100);
        else if (ready(HEIR) && children >= 1 && heir(server) == null && random.nextFloat() < 0.15F) begin(HEIR, 1400);
        else if (ready(DECREE) && target instanceof Player && order == 0 && distance <= DECREE_RANGE - 8 && random.nextFloat() < 0.18F) begin(DECREE, 460);
        else if (ready(BARRIER) && distance < 14 && Math.abs(target.getY() - getY()) < 5 && random.nextFloat() < 0.12F) begin(BARRIER, 1300);
        else if (visible && distance <= GAMMA_RANGE - 4 && ready(GAMMA) && random.nextFloat() < 0.35F) begin(GAMMA, 260);
        else if (visible && distance > 7 && distance <= 32 && ready(STING) && random.nextFloat() < 0.3F) begin(STING, 220);
        else if (ready(LEAP) && (distance > 14 || above || !withinReach(target) && getNavigation().isDone()) && random.nextFloat() < 0.5F) startLeap(server, target);
        else if (ready(LEAP) && random.nextFloat() < 0.08F) startLeap(server, target);   // now and then it flanks even up close
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case SOLDIERS, MAP -> playSound(UCDM.KING_LURKER_ROAR.get(), 4, 0.9F);
            case CHILDREN -> { playSound(SoundEvents.SPIDER_AMBIENT, 4, 0.4F); brood.clear(); brood.addAll(KingLurkerRules.brood(random)); clutch = 0; }
            case BLAST -> playSound(UCDM.KING_LURKER_BLAST.get(), 5, 1);
            case DECREE -> playSound(SoundEvents.BELL_RESONATE, 4, 0.6F);
            case BARRIER -> playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.5F);
            case BREATHLESS -> playSound(UCDM.KING_LURKER_HURT.get(), 3, 0.6F);
            case STUNNED -> playSound(UCDM.KING_LURKER_HURT.get(), 4, 0.75F);
            default -> { }
        }
    }
    private void tickCast(ServerLevel server, @Nullable LivingEntity target) {
        int ability = cast(), t = ++castTicks;
        switch (ability) {
            case LEAP -> { tickLeap(server); return; }
            case BLAST -> { tickBlast(server); return; }
            case FIELD -> { if (t == FIELD_RAISE) { fieldHealth = skill("force_field"); KingLurkerRules.raiseField(this, FIELD_TICKS); } }
            case ARRIVE -> tickArrival(server, t);
            case BREATHLESS -> { if (t % 14 == 4) playSound(SoundEvents.RAVAGER_AMBIENT, 2, 0.5F); }
            case STUNNED -> { }
            default -> {
                if (target == null || !target.isAlive()) { endCast(); return; }
                if (ability != CHILDREN || t < EGGS_AT[0] - 4) turnTo(target, ability == GAMMA ? 7 : 12);
                setYHeadRot(yBodyRot);
                switch (ability) {
                    case CHILDREN -> { for (int at : EGGS_AT) if (t == at) layEgg(server); }
                    case SOLDIERS -> {
                        if (t < SOLDIERS_AT && t % 3 == 0) server.sendParticles(KingLurkerRules.GOLD, getX(), getY() + 5, getZ(), 12, 3, 1.5, 3, 0);
                        if (t == SOLDIERS_AT) { KingLurkerRules.summonSoldiers(this, server, target); playSound(SoundEvents.RAID_HORN.value(), 16, 0.7F); }
                    }
                    case GAMMA -> tickGamma(server, target);
                    case DECREE -> { if (t == DECREE_AT) decree(server, 1 + random.nextInt(3)); }
                    case STING -> { for (int at : STING_AT) if (t == at) spit(server, target); }
                    case MAP -> { if (t == MAP_AT) drawMap(server); }
                    case BARRIER -> { if (t == BARRIER_AT) raiseBarrier(server); }
                    case HEIR -> { if (t == HEIR_AT) crownHeir(server); }
                    default -> { }
                }
            }
        }
        if (t >= LENGTH[ability]) endCast();
    }
    void endCast() { finishLeap(); entityData.set(CAST, 0); globalCooldown = 16; rayVictims.clear(); }
    private void faceTarget(LivingEntity target) { turnTo(target, 360); setYHeadRot(yBodyRot); }
    /** The floor under that point, or the point itself when there is none near. */
    static Vec3 ground(ServerLevel server, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z).mutable();
        for (int i = 0; i < 14; i++, pos.move(0, -1, 0)) {
            var shape = server.getBlockState(pos).getCollisionShape(server, pos);
            if (!shape.isEmpty() && server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty()) return new Vec3(at.x, pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
        }
        return at;
    }
    @Nullable private KingWorkEntity work(ServerLevel server, int kind, Vec3 at, float yaw) {
        KingWorkEntity work = UCDM.KING_WORK.get().create(server);
        if (work == null) return null;
        work.moveTo(at.x, at.y, at.z, yaw, 0); work.setup(this, kind); server.addFreshEntity(work); return work;
    }

    // --- Force Field ---
    /** Blows never go through the field, but they wear it out: broken, it leaves him stunned. */
    private void strikeField(DamageSource source, float damage) {
        if (!(level() instanceof ServerLevel server) || !(source.getEntity() instanceof LivingEntity) || damage <= 0) return;
        float whole = skill("force_field");
        fieldHealth -= damage;
        Vec3 from = source.getSourcePosition() != null ? source.getSourcePosition() : position().add(0, 9, 0), way = from.subtract(position().add(0, FIELD_HEIGHT, 0)).normalize().yRot(yBodyRot * Mth.DEG_TO_RAD), at = shell(way);
        server.sendParticles(KingLurkerRules.ORANGE, at.x, at.y, at.z, 14, 0.4, 0.4, 0.4, 0.1); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.3);
        playSound(SoundEvents.GLASS_HIT, 3, 0.5F + 0.9F * Mth.clamp(1 - fieldHealth / whole, 0, 1));   // higher as it is about to go
        if (fieldHealth > 0) return;
        KingLurkerRules.dropField(this); KingLurkerRules.showField(this, 0);
        for (int i = 0; i < 90; i++) {
            Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = shell(d);
            server.sendParticles(i % 3 == 0 ? ParticleTypes.WAX_ON : KingLurkerRules.ORANGE, p.x, p.y, p.z, 0, d.x, d.y, d.z, 0.5);
        }
        playSound(SoundEvents.GLASS_BREAK, 5, 0.5F); playSound(SoundEvents.TOTEM_USE, 2, 0.6F);
        endCast(); begin(STUNNED, 0);
    }

    // --- My Children ---
    /** Out of the tip of his abdomen, one golden egg after another: ten to eighteen children among them. */
    private void layEgg(ServerLevel server) {
        Vec3 tip = onWorld("ferrao"), at = ground(server, tip.add(0, 0.5, 0));
        KingWorkEntity egg = work(server, KingWorkEntity.EGG, at, random.nextFloat() * 360);
        if (egg != null) {   // each rolls to a place of its own, in an arc behind him
            int place = (clutch % 2 == 0 ? 1 : -1) * ((clutch + 1) / 2);
            Vec3 nest = ground(server, local(place * 1.9, 0, -10.4 + Math.abs(place) * 0.7));
            if (Math.abs(nest.y - at.y) < 2 && server.noCollision(egg.getBoundingBox().move(nest.x - at.x, nest.y - at.y + 0.01, nest.z - at.z))) egg.roll(nest);
        }
        if (egg != null) { int left = EGGS_AT.length - clutch; if (clutch == 0) clutchSize = 10 + random.nextInt(9); egg.fill((clutchSize + left - 1) / left); clutchSize -= (clutchSize + left - 1) / left; clutch++; }
        server.sendParticles(KingLurkerRules.GOLD, tip.x, tip.y, tip.z, 16, 0.4, 0.4, 0.4, 0); playSound(SoundEvents.TURTLE_LAY_EGG, 3, 0.5F); playSound(SoundEvents.SLIME_SQUISH, 3, 0.5F);
    }
    private int clutchSize;

    // --- Royal Decree ---
    /** An order to every player who hears it, judged a moment later. */
    void decree(ServerLevel server, int kind) {
        order = kind; orderTicks = 0; stood.clear();
        for (ServerPlayer player : hearers(server)) KingLurkerRules.proclaim(player, kind);
        playSound(UCDM.KING_LURKER_ROAR.get(), 5, 0.75F); playSound(SoundEvents.BELL_BLOCK, 5, 0.5F);
    }
    private List<ServerPlayer> hearers(ServerLevel server) {
        return server.getPlayers(p -> BossTargeting.validVictim(this, p) && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(this) <= DECREE_RANGE * DECREE_RANGE);
    }
    private void tickOrder(ServerLevel server) {
        orderTicks++;
        if (orderTicks % 12 == 0 && orderTicks < DECREE_GRACE) for (ServerPlayer p : hearers(server)) p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.HOSTILE, 2, 0.6F + orderTicks * 0.012F);
        if (orderTicks == DECREE_GRACE - 8) for (ServerPlayer p : hearers(server)) stood.put(p.getUUID(), p.position());
        if (orderTicks < DECREE_GRACE) return;
        int kind = order; order = 0;
        for (ServerPlayer player : hearers(server)) {
            if (obeys(player, kind)) { KingLurkerRules.spare(player); continue; }
            Vec3 at = player.position();
            server.sendParticles(KingLurkerRules.GOLD, at.x, at.y + 3, at.z, 120, 0.25, 3, 0.25, 0); server.sendParticles(ParticleTypes.FLASH, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
            playSound(SoundEvents.BELL_BLOCK, 5, 0.4F); server.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2, 0.5F);
            strike(player, skill("royal_decree"), Vec3.ZERO, 0);
        }
    }
    boolean obeys(LivingEntity subject, int kind) {
        return switch (kind) {
            case KNEEL -> subject.isShiftKeyDown() || subject.isCrouching();
            case AVERT -> subject.getLookAngle().dot(onWorld("cabeca").subtract(subject.getEyePosition()).normalize()) < 0.55;
            default -> { Vec3 was = stood.get(subject.getUUID()); yield was == null || was.distanceToSqr(subject.position()) > 0.36; }
        };
    }

    // --- Royal Sting ---
    /** His abdomen curls over his back and flings a drop of acid where his prey is heading. */
    private void spit(ServerLevel server, LivingEntity target) {
        Vec3 from = onWorld("ferrao"), lead = target instanceof Player ? target.getKnownMovement() : target.getDeltaMovement(), to = target.position().add(0, target.getBbHeight() * 0.4, 0);
        int flight = Mth.clamp((int) (from.distanceTo(to) / 1.5), 8, 24);
        to = to.add(lead.x * flight * 0.6, 0, lead.z * flight * 0.6);
        KingWorkEntity drop = work(server, KingWorkEntity.BOLT, from, yBodyRot);
        if (drop != null) drop.fling(to.subtract(from).scale(1.0 / flight).add(0, KingWorkEntity.WEIGHT * (flight - 1) / 2, 0));
        server.sendParticles(GREEN, from.x, from.y, from.z, 12, 0.3, 0.3, 0.3, 0); playSound(SoundEvents.LLAMA_SPIT, 4, 0.5F); playSound(SoundEvents.SLIME_ATTACK, 3, 0.5F);
    }

    // --- Astral Map ---
    /** Threads of light from his crown to his children: they take half of every blow meant for him, until none of them is left. */
    void drawMap(ServerLevel server) {
        links.clear();
        KingLurkerRules.childrenOf(this, server).stream().sorted(Comparator.comparingDouble(this::distanceToSqr)).limit(8).forEach(m -> links.add(m.getUUID()));
        mapTicks = links.isEmpty() ? 0 : MAP_TICKS; sendLinks(server);
        if (mapTicks > 0) { playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.6F); playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 4, 0.5F); }
    }
    private List<Mob> linked(ServerLevel server) {
        List<Mob> list = new ArrayList<>();
        for (UUID id : links) if (server.getEntity(id) instanceof Mob mob && mob.isAlive() && mob.distanceToSqr(this) < 64 * 64) list.add(mob);
        return list;
    }
    private void sendLinks(ServerLevel server) {
        CompoundTag tag = new CompoundTag(); tag.putIntArray("Ids", linked(server).stream().mapToInt(Entity::getId).toArray());
        if (!tag.equals(entityData.get(LINKS))) entityData.set(LINKS, tag);
    }
    public int[] links() { return entityData.get(LINKS).getIntArray("Ids"); }
    boolean mapped() { return mapTicks > 0; }
    private void tickMap(ServerLevel server) {
        mapTicks--;
        if (mapTicks % 5 != 0) return;
        if (mapTicks > 0 && !linked(server).isEmpty()) { sendLinks(server); return; }
        if (mapTicks > 0) { playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 5, 0.5F); playSound(UCDM.KING_LURKER_HURT.get(), 4, 0.8F); }   // the last of them fell: the map is torn
        mapTicks = 0; links.clear(); entityData.set(LINKS, new CompoundTag());
    }
    /** What is left for him of a blow once his children have taken their share. */
    private float share(DamageSource source, float damage) {
        if (mapTicks == 0 || !(level() instanceof ServerLevel server) || sharing) return damage;
        List<Mob> children = linked(server);
        if (children.isEmpty()) return damage;
        sharing = true;
        for (Mob child : children) { child.invulnerableTime = 0; child.hurt(damageSources().magic(), damage / 2 / children.size()); server.sendParticles(KingLurkerRules.GOLD, child.getX(), child.getY(0.6), child.getZ(), 6, 0.3, 0.3, 0.3, 0); }
        sharing = false;
        return damage / 2;
    }
    private boolean sharing;

    // --- Primordial Barrier ---
    void raiseBarrier(ServerLevel server) {
        KingBarrierEntity barrier = UCDM.KING_BARRIER.get().create(server);
        if (barrier == null) return;
        Vec3 at = ground(server, position());
        barrier.moveTo(at.x, at.y, at.z, 0, 0); barrier.setup(this, skill("barrier_health")); server.addFreshEntity(barrier);
        stamp(server, position(), 5); playSound(SoundEvents.BEACON_POWER_SELECT, 5, 0.5F); playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.7F);
    }
    /** His own walls let him through. */
    @Override public boolean canCollideWith(Entity other) { return !(other instanceof KingBarrierEntity.Wall) && super.canCollideWith(other); }

    // --- The Heir ---
    @Nullable Mob heir(ServerLevel server) { return heir != null && server.getEntity(heir) instanceof Mob mob && mob.isAlive() ? mob : null; }
    void crownHeir(ServerLevel server) {
        Mob child = KingLurkerRules.childrenOf(this, server).stream().filter(m -> !KingLurkerRules.crowned(m)).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (child == null) return;
        heir = child.getUUID(); KingLurkerRules.crown(child);
        KingWorkEntity crown = work(server, KingWorkEntity.CROWN, child.position().add(0, child.getBbHeight(), 0), 0);
        if (crown != null) crown.sit(child);
        server.sendParticles(KingLurkerRules.GOLD, child.getX(), child.getY(1), child.getZ(), 60, 0.6, 0.6, 0.6, 0); server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, child.getX(), child.getY(1), child.getZ(), 40, 0.4, 0.4, 0.4, 0.3);
        playSound(SoundEvents.ARMOR_EQUIP_GOLD.value(), 4, 0.6F); playSound(SoundEvents.PLAYER_LEVELUP, 3, 0.5F);
    }

    // --- Coming for what is his ---
    /** He drops on top of whoever wore a crown like his. */
    public void beginArrival(LivingEntity usurper) {
        getPersistentData().putUUID("UcdmRevealedAggressor", usurper.getUUID()); setTarget(usurper);
        turnTo(usurper, 360); setYHeadRot(yBodyRot); begin(ARRIVE, 0);
        if (level() instanceof ServerLevel server) { flash(server, position(), 40); playSound(UCDM.KING_LURKER_LEAP.get(), 6, 0.6F); }
    }
    private void tickArrival(ServerLevel server, int t) {
        if (t == 6) { stamp(server, position(), 7); playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F); }
        if (t == 24) playSound(UCDM.KING_LURKER_ROAR.get(), 6, 0.8F);
    }

    // --- Gamma Ray ---
    /** Up to three foes: the target and the two nearest others around it, each burned by its own beam. */
    List<LivingEntity> rayTargets(ServerLevel server, LivingEntity target) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(14),
                e -> e != target && BossTargeting.validVictim(this, e) && !KingLurkerRules.subject(e) && e.distanceToSqr(this) <= GAMMA_RANGE * GAMMA_RANGE));
        list.sort(Comparator.comparingDouble(a -> a.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > GAMMA_TARGETS ? list.subList(0, GAMMA_TARGETS) : list;
    }
    private void tickGamma(ServerLevel server, LivingEntity target) {
        Vec3 head = onWorld("garganta");   // from deep inside his mouth, out between the teeth
        getLookControl().setLookAt(target, 30, 60);
        if (castTicks == 1) playSound(UCDM.KING_LURKER_GAMMA.get(), 4, 1);
        if (castTicks < GAMMA_START) return;
        if (castTicks == GAMMA_START) { rayVictims.clear(); rayVictims.addAll(rayTargets(server, target)); }
        if (castTicks <= GAMMA_END) {
            for (int i = 0; i < rayVictims.size(); i++) beam(server, head, rayVictims.get(i), i);
        }
    }
    /** One beam, refreshed every tick: 22 damage per tick, ignoring the victim's invulnerability frames. */
    void beam(ServerLevel server, Vec3 head, LivingEntity victim, int index) {
        Vec3 aim = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
        BlockHitResult block = server.clip(new ClipContext(head, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean clear = victim.isAlive() && block.getType() == HitResult.Type.MISS && head.distanceToSqr(aim) <= GAMMA_RANGE * GAMMA_RANGE;
        Vec3 end = clear ? aim : block.getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.GAMMA_RAY,
                ElectroniteArcPayload.FOREHEAD + index, clear ? victim.getId() : -1, head, end, 3));
        if (clear) { victim.invulnerableTime = 0; victim.hurt(EnergyBeams.source(this), skill("gamma_ray")); }
        if (castTicks % 2 == 0) server.sendParticles(VIOLET, end.x, end.y, end.z, 4, 0.25, 0.25, 0.25, 0.05);
    }

    // --- Temporal Leap ---
    /** It hurls itself to a spot beside its prey (any side: behind, flanking, above) so fast it is almost a teleport. */
    boolean startLeap(ServerLevel server, LivingEntity target) {
        Vec3 landing = null;
        for (int attempt = 0; attempt < 8 && landing == null; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = getBbWidth() / 2 + target.getBbWidth() / 2 + 1.5 + random.nextDouble() * 3;
            landing = BossMovement.nearbyLanding(server, this, target.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (landing == null || landing.distanceTo(position()) < 4) return false;
        begin(LEAP, 120);
        leapStart = position(); leapEnd = landing;
        faceTarget(target);
        playSound(SoundEvents.SPIDER_AMBIENT, 3, 0.5F);
        return true;
    }
    /** Sparks where he comes from nowhere, or is about to. */
    private static void flash(ServerLevel server, Vec3 at, int count) {
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.6, at.z, count, 1.6, 0.5, 1.6, 0.03);
        server.sendParticles(KingLurkerRules.ORANGE, at.x, at.y + 0.3, at.z, count / 4, 1.4, 0.2, 1.4, 0);
    }
    private void tickLeap(ServerLevel server) {
        if (leapStart == null) { endCast(); return; }
        if (castTicks < LEAP_WINDUP) { if (castTicks % 2 == 0) flash(server, leapEnd, 10); setDeltaMovement(0, getDeltaMovement().y, 0); return; }   // crouches, gathering itself
        if (castTicks == LEAP_WINDUP) {
            playSound(UCDM.KING_LURKER_LEAP.get(), 4, 1);
            noPhysics = true; setNoGravity(true);
        }
        int flight = castTicks - LEAP_WINDUP;
        if (flight <= LEAP_FLIGHT) {
            double t = flight / (double) LEAP_FLIGHT, eased = 1 - Math.pow(1 - t, 3);
            Vec3 previous = position();
            Vec3 flat = leapStart.lerp(leapEnd, eased);
            double y = Mth.lerp(eased, leapStart.y, leapEnd.y) + Math.sin(Math.PI * t) * 2.5;
            setPos(flat.x, y, flat.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
            Vec3 dir = leapEnd.subtract(leapStart);
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90);
            setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
            // An after-image trail: reverse portal light and orange sparks along the path.
            for (int i = 0; i < 6; i++) {
                Vec3 p = previous.lerp(position(), i / 6.0).add(0, getBbHeight() * 0.4, 0);
                server.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 6, getBbWidth() * 0.3, getBbHeight() * 0.3, getBbWidth() * 0.3, 0.02);
                server.sendParticles(KingLurkerRules.ORANGE, p.x, p.y, p.z, 2, getBbWidth() * 0.25, getBbHeight() * 0.25, getBbWidth() * 0.25, 0);
            }
            if (flight == LEAP_FLIGHT) {
                finishLeap();
                server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 4, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0);
                server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(blockPosition().below())),
                        getX(), getY() + 0.2, getZ(), 40, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0.2);
                playSound(SoundEvents.RAVAGER_STEP, 4, 0.5F);
            }
        }
        if (castTicks >= LENGTH[LEAP]) { entityData.set(CAST, 0); globalCooldown = 6; }
    }
    private void finishLeap() {
        if (leapStart == null) return;
        if (castTicks > LEAP_WINDUP && leapEnd != null) setPos(leapEnd);
        leapStart = null; leapEnd = null;
        noPhysics = false; setNoGravity(false); fallDistance = 0;
    }

    // --- Monstrous Explosion ---
    private boolean blastReaches(LivingEntity victim) {
        Vec3 center = core();
        AABB box = victim.getBoundingBox();
        double dx = Math.max(box.minX - center.x, Math.max(0, center.x - box.maxX)), dy = Math.max(box.minY - center.y, Math.max(0, center.y - box.maxY)),
                dz = Math.max(box.minZ - center.z, Math.max(0, center.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz <= BLAST_RADIUS * BLAST_RADIUS;
    }
    private void tickBlast(ServerLevel server) {
        Vec3 center = core();
        if (castTicks < BLAST_AT) {   // orange and green energy spirals into its body
            double angle = castTicks * 0.6, radius = BLAST_RADIUS * (1 - castTicks / (double) BLAST_AT) + 1;
            for (int i = 0; i < 4; i++) {
                double a = angle + i * Math.PI / 2;
                Vec3 p = center.add(Math.cos(a) * radius, Math.sin(a * 0.7) * 2, Math.sin(a) * radius);
                server.sendParticles(i % 2 == 0 ? KingLurkerRules.ORANGE : GREEN, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
            }
            return;
        }
        if (castTicks == BLAST_AT) explode(server);
        if (castTicks >= LENGTH[BLAST]) endCast();
    }
    /** An orange-and-green sphere bursts out to 8 blocks: 300 damage to everything it reaches. */
    void explode(ServerLevel server) {
        Vec3 center = core();
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS, KingLurkerRules.FIELD_COLOR, 22));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS * 0.85F, 0x6BFF3A, 28));
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 80; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            server.sendParticles(i % 2 == 0 ? KingLurkerRules.ORANGE : GREEN, center.x, center.y, center.z, 0, dir.x, dir.y, dir.z, 0.8 + random.nextDouble());
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e))) {
            if (!victim.hurt(damageSources().explosion(this, this), skill("monstrous_explosion"))) continue;
            Vec3 push = victim.position().subtract(position()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1e-4) victim.knockback(1.6, -push.x, -push.z);
        }
    }

    // --- Supernatural Sense ---
    /** Projectiles heading for it are seen coming: it dodges before they arrive (impacts are also always refused). */
    private void senseProjectiles(ServerLevel server) {
        if (dodgeTicks > 0 || isLeaping() || isCasting() || KingLurkerRules.shielded(this)) return;
        AABB body = getBoundingBox().inflate(0.8);
        for (Projectile projectile : server.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(12), p -> p.isAlive() && p.getOwner() != this
                && !(p.getOwner() instanceof LivingEntity owner && DryoskelRules.serves(owner, this)))) {
            Vec3 velocity = projectile.getDeltaMovement();
            if (velocity.lengthSqr() < 0.04) continue;
            Vec3 from = projectile.position(), to = from.add(velocity.scale(8));
            if (body.contains(from) || body.clip(from, to).isPresent()) { dodgeFrom(velocity); return; }
        }
    }
    /** A dodge away from a threat moving with {@code incoming} velocity (or from a blow when null): sideways, back, forward or a jump. */
    public void dodgeFrom(Vec3 incoming) {
        if (level().isClientSide || dodgeCooldown > 0 || isCasting() || KingLurkerRules.shielded(this) || !isAlive()) return;
        Vec3 forward = Vec3.directionFromRotation(0, yBodyRot), left = Vec3.directionFromRotation(0, yBodyRot - 90);
        List<Integer> options = new ArrayList<>(List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_BACK, DODGE_FORWARD, DODGE_JUMP));
        if (incoming != null) {   // across a projectile's path rather than along it
            Vec3 flat = incoming.multiply(1, 0, 1);
            if (flat.lengthSqr() > 0.01 && Math.abs(flat.normalize().dot(forward)) > 0.7) options = List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_LEFT, DODGE_RIGHT, DODGE_JUMP);
            else options = List.of(DODGE_BACK, DODGE_FORWARD, DODGE_JUMP);
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            int kind = options.get(random.nextInt(options.size()));
            Vec3 direction = switch (kind) {
                case DODGE_LEFT -> left; case DODGE_RIGHT -> left.scale(-1); case DODGE_BACK -> forward.scale(-1);
                case DODGE_FORWARD -> forward; default -> Vec3.ZERO;
            };
            if (kind != DODGE_JUMP && !level().noCollision(this, getBoundingBox().move(direction.scale(3.5)).deflate(0.01))) continue;
            startDodge(kind, direction);
            return;
        }
        startDodge(DODGE_JUMP, Vec3.ZERO);
    }
    private void startDodge(int kind, Vec3 direction) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        dodgesInRow = tickCount - lastDodge > BREATH_REST ? 1 : dodgesInRow + 1; lastDodge = tickCount;
        entityData.set(DODGE, kind);
        dodgeTicks = kind == DODGE_JUMP ? DODGE_JUMP_TICKS : DODGE_TICKS; dodgeCooldown = dodgeTicks + 2;
        dodgeVelocity = direction.scale(0.45);
        if (kind == DODGE_JUMP) setNoGravity(true);
        playSound(SoundEvents.SPIDER_STEP, 3, 0.5F); playSound(SoundEvents.PHANTOM_FLAP, 2.5F, 0.5F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 16, getBbWidth() * 0.4, 0.1, getBbWidth() * 0.4, 0.05);
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        int total = dodgeKind() == DODGE_JUMP ? DODGE_JUMP_TICKS : DODGE_TICKS, elapsed = total - dodgeTicks;
        if (dodgeKind() == DODGE_JUMP) {
            double vy = 0.5 * (1 - 2.0 * elapsed / total);   // about 3 blocks up and back down
            setDeltaMovement(getDeltaMovement().x * 0.8, vy, getDeltaMovement().z * 0.8);
        } else {
            double fade = 1 - elapsed / (double) total;
            setDeltaMovement(dodgeVelocity.x * (0.6 + fade), getDeltaMovement().y, dodgeVelocity.z * (0.6 + fade));
        }
        hurtMarked = true;
        if (--dodgeTicks == 0) {
            if (dodgeKind() == DODGE_JUMP) setNoGravity(false); entityData.set(DODGE, 0); fallDistance = 0;
            if (dodgesInRow >= BREATH) { dodgesInRow = 0; begin(BREATHLESS, 0); }   // that was one too many: he stops for breath
        }
    }

    // --- Breaking through to the target ---
    /** Anything but bedrock (and unbreakable blocks) gives way when it stands between King Lurker and its prey. */
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        boolean open = server.clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
        if (server.noCollision(this, ahead.deflate(0.00001)) && (open || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 12;
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        if (target.getY() > getY() + 2) cut = cut.expandTowards(0, 2, 0);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 90) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 6 == 0, this)) broken++;
        }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (cast() == ARRIVE) return false;
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        // Its own skills, its children and soldiers never hurt it; no monster but a boss even can.
        if (attacker == this || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (Config.KING_LURKER.passive("advanced_supremacy") && KingLurkerRules.subject(attacker)) return false;
        if (Config.KING_LURKER.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        if (KingLurkerRules.shielded(this)) { strikeField(source, damage); return false; }
        if (!level().isClientSide && !tired() && Config.KING_LURKER.passive("supernatural_sense")) {
            if (direct instanceof Projectile projectile) { dodgeFrom(projectile.getDeltaMovement()); return false; }   // every projectile
            if (attacker instanceof LivingEntity && direct == attacker && !source.is(DamageTypeTags.IS_PROJECTILE) && !isCasting() && random.nextDouble() < MELEE_DODGE_CHANCE) {
                dodgeFrom(null); return false;   // six blows in ten never land, but in the middle of a skill or out of breath
            }
        }
        boolean hit = super.hurt(source, share(source, damage)); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.KING_LURKER.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.KING_LURKER.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    /** The Grim Lurker's call and a spider's cry, both slowed far down. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.KING_LURKER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.KING_LURKER_HURT.get(); }
    @Override public float getVoicePitch() { return 0.9F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the feet come down
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "king_lurker"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void die(DamageSource source) { if (!level().isClientSide) { endCast(); mapTicks = 0; order = 0; entityData.set(LINKS, new CompoundTag()); } entityData.set(ATTACK, 0); entityData.set(DODGE, 0); dodgeTicks = 0; setNoGravity(false); super.die(source); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); finishLeap(); if (dodgeKind() == DODGE_JUMP) setNoGravity(false);
        bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (heir != null) tag.putUUID("Heir", heir);
        if (cast() == ARRIVE) tag.putInt("Arriving", castTicks);
        if (leapEnd != null) { tag.putDouble("LeapX", leapEnd.x); tag.putDouble("LeapY", leapEnd.y); tag.putDouble("LeapZ", leapEnd.z); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); heir = tag.hasUUID("Heir") ? tag.getUUID("Heir") : null;
        if (tag.contains("Arriving")) { entityData.set(CAST, ARRIVE); castTicks = tag.getInt("Arriving"); }
        if (tag.contains("LeapX")) { setPos(tag.getDouble("LeapX"), tag.getDouble("LeapY"), tag.getDouble("LeapZ")); setNoGravity(false); noPhysics = false; }
    }
}
