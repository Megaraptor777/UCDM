package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Arrays;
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
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Xal'thurion, the Elder of Humanity: a black and gold centaur twelve blocks tall with four arms, four hoofless legs, a crown of horns,
 * a barbed tail and six eyes that can be put out one by one. He hammers, hooks, stamps, kicks and lashes his tail; burns with a ray from
 * each open eye or each palm, folds time and leaves an echo of himself behind, bursts, lifts foes, rocks, trees and arrows with his mind,
 * calls a demon of the Pentagon, cuts with each arm, crushes the ground, pulls the strings of a mind, laughs until courage fails and hides
 * among false villagers. At half his health the seal of the elders binds him for a while, and he breaks it; near the end he calls the Five Signs.
 * Every blow happens where and when the model shows it (Recursos/xalthurion, {@link ModelPaths}).
 */
public class XalthurionEntity extends Monster implements BloodCaster {
    public final AnimationState deathAnimation = new AnimationState();
    public static final int DEATH_TICKS = 120, DEATH_SINKS = 92;
    @Override protected void tickDeath() {
        BossDeath.tick(this, BossDeath.Style.XALTHURION, deathAnimation, DEATH_TICKS);
        if (!(level() instanceof ServerLevel server)) return;
        int t = BossDeath.ticks(this);
        if (t == 4 || t == 34) playSound(SoundEvents.CHAIN_PLACE, 5, 0.4F);
        if (t % 9 == 5) playSound(SoundEvents.CHAIN_STEP, 4, 0.4F + random.nextFloat() * 0.2F);
        if (t == 52) { playSound(SoundEvents.RAVAGER_ROAR, 5, 0.35F); dust(server, position(), 80, 3); }
        if (t == DEATH_SINKS) playSound(SoundEvents.WARDEN_DIG, 5, 0.5F);
        if (t >= DEATH_SINKS && t % 2 == 0) dust(server, position(), 14, 2.6);
    }
    @Override protected SoundEvent getDeathSound() { return UCDM.XALTHURION_HURT.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.INT), ATTACK = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.INT),
            SHUT = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.INT), THREAD = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> UNBOUND = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.BOOLEAN);

    // --- Skills ---
    public static final int DEATH_RAY = 1, LEAP = 2, BLAST = 3, TELEKINESIS = 4, PENTAGON = 5, DISSECT = 6, PALMS = 7, WEIGHT = 8, CONTROL = 9, LAUGH = 10, AVATAR = 11, HIDDEN = 12, EMERGE = 13,
            STUNNED = 14, CHAINED = 15, SIGNS = 16, ARRIVE = 17, REWIND = 18, ABILITY_COUNT = 19;
    private static final String[] ANIMATION = {null, "ray", "leap", "blast", "telekinesis", "pentagon", "dissect", "palms", "weight", "control", "laugh", "vanish", "vanish", "emerge", "stun", "chained", "signs", "arrive", "rewind"};
    public static final int RAY_START = 20, RAY_END = 60, RAY_CAST = 68, RAY_TARGETS = 6;
    public static final int LEAP_GONE = 8, LEAP_BACK = 13, LEAP_CAST = 24, REWIND_GONE = 8, REWIND_BACK = 11, BLAST_AT = 30, BLAST_CAST = 48;
    public static final int TELE_GRAB = 10, TELE_THROW = 36, TELE_CAST = 48, TELE_TARGETS = 4, STRUGGLES = 5;
    public static final int PENTAGON_STAR = 24, PENTAGON_RISE = 100, PENTAGON_CAST = 116, PALMS_START = 24, PALMS_END = 84, WEIGHT_AT = 14, CONTROL_AT = 16, THREAD_TICKS = 80, LAUGH_AT = 14, TERROR_TICKS = 400;
    public static final int HIDE_TICKS = 260, AVATARS = 6, EMERGE_AT = 10, CHAINS_PULL = 9, CHAINS_BREAK = 104, SIGNS_FIRST = 38, SIGNS_EVERY = 40, EYE_TICKS = 600, BLIND_TICKS = 120;
    private static final int[] LENGTH = {0, RAY_CAST, LEAP_CAST, BLAST_CAST, TELE_CAST, PENTAGON_CAST, 46, 100, 92, 36, 52, 20, HIDE_TICKS, 32, 60, 132, 248, 80, 20};
    /** When each cut of Dissect flies, and the hand that makes it. */
    static final int[] CUT_AT = {14, 20, 26, 32}, CUT_HAND = {0, 3, 1, 2};
    static final int CUT_WARNING = 9;
    /** His hands, in the order of their anchors: the upper right and left, the lower right and left. */
    private static final String[] PALM = {"palma_d", "palma_e", "palmab_d", "palmab_e"};
    private static final String[] EYE = {"olho1_d", "olho1_e", "olho2_d", "olho2_e", "olho3_d", "olho3_e"};
    static final double RAY_RANGE = 48, BLAST_RADIUS = 8, TELE_RANGE = 24, SLASH_LENGTH = 24, SLASH_HALF_WIDTH = 2.6, LAUGH_RANGE = 40, CONTROL_RANGE = 32;
    /** Blocks a tick that a Death Ray follows its prey: slower than a player walks. */
    static final double RAY_FOLLOW = 0.16;
    /** Degrees a tick that he turns with a ray in each palm, how far they run along the ground and where they strike it. */
    static final float PALMS_TURN = 1.6F;
    static final double PALM_REACH = 24, PALM_FLOOR = 5;
    private static final float[] PALM_WAY = {135, -135, 45, -45};
    public static final int THROW_UP = 0, THROW_AWAY = 1, THROW_PULL = 2;
    /** The renderer draws the model this many times its size: 12.4 blocks to the tips of the horns. */
    public static final float SCALE = 1.65F;
    private static final ModelPaths PATHS = new ModelPaths("xalthurion");
    private static final ResourceLocation UNBOUND_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "xalthurion_unbound");

    // --- Physical attacks ---
    public static final int HAMMER = 1, HOOK = 2, STOMP = 3, KICK = 4, TAIL = 5;
    private static final String[] BLOW = {null, "hammer", "hook", "stomp", "kick", "tail"};
    private static final int[] ATTACK_LENGTH = {0, 32, 26, 46, 30, 30};
    static final int[] ATTACK_HIT = {0, 14, 11, 24, 13, 10};
    static final int TAIL_END = 15;
    public static final double HAMMER_REACH = 7.4, HOOK_REACH = 5.4, STOMP_RADIUS = 5.2, KICK_REACH = 8, TAIL_REACH = 8.4;
    private double standoff = 5.6;
    private final Set<Entity> struck = new HashSet<>();
    private int attackTicks, attackCooldown, stompCooldown, kickCooldown, tailCooldown;

    /** One of his six eyes: put out, it stays shut for half a minute and there is one Death Ray less. */
    private final class Eye extends BodyPart {
        final int index;
        Eye(int index) { super(XalthurionEntity.this, 0.72F, 0.44F); this.index = index; }
        @Override public boolean isPickable() { return super.isPickable() && open(index) && touchable(); }
        @Override public boolean hurt(DamageSource source, float amount) { boolean hit = XalthurionEntity.this.hurt(source, amount); if (hit) shut(index); return hit; }
    }
    /** A horn: a blow on it cuts the thread of Mind Control. */
    private final class Horn extends BodyPart {
        Horn() { super(XalthurionEntity.this, 1.2F, 1.7F); }
        @Override public boolean isPickable() { return super.isPickable() && touchable(); }
        @Override public boolean hurt(DamageSource source, float amount) { boolean hit = XalthurionEntity.this.hurt(source, amount); if (hit) cutThread(); return hit; }
    }
    private final class Limb extends BodyPart {
        Limb(float width, float height) { super(XalthurionEntity.this, width, height); }
        @Override public boolean isPickable() { return super.isPickable() && touchable(); }
    }
    private final BodyPart head = new Limb(2F, 2.5F), trunk = new Limb(3.4F, 3.6F), waist = new Limb(3F, 3.2F), rump = new Limb(3.2F, 3F), forelegs = new Limb(3.8F, 2.8F), hindlegs = new Limb(3.4F, 2.8F),
            tail = new Limb(1.7F, 1.6F), sting = new Limb(1.6F, 1.6F), rightArm = new Limb(1.5F, 3F), leftArm = new Limb(1.5F, 3F), rightHorn = new Horn(), leftHorn = new Horn();
    private final Eye[] eyes = {new Eye(0), new Eye(1), new Eye(2), new Eye(3), new Eye(4), new Eye(5)};
    private final BodyPart[] parts = {head, trunk, waist, rump, forelegs, hindlegs, tail, sting, rightArm, leftArm, rightHorn, leftHorn, eyes[0], eyes[1], eyes[2], eyes[3], eyes[4], eyes[5]};
    private final int[] eyeTicks = new int[6];

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    int globalCooldown = 40;
    private int castTicks, stunTicks, lastHurtSound = -100, idleTicks, threadTicks, echoTicks;
    private boolean signed, found, bound;
    private long nextBreak;
    private int clearing, clearArm, through;
    private Vec3 leapEnd;
    private final List<LivingEntity> rayVictims = new ArrayList<>(), held = new ArrayList<>();
    private final Vec3[] rayAims = new Vec3[6], cuts = new Vec3[4];
    private final List<Vec3> holdPoints = new ArrayList<>();
    private final List<Integer> throwModes = new ArrayList<>();
    private final Map<UUID, int[]> struggles = new HashMap<>();
    private final Map<Projectile, Vec3> caught = new HashMap<>();
    private final List<XalWorkEntity> lifted = new ArrayList<>();
    private final List<XalAvatarEntity> avatars = new ArrayList<>();
    @Nullable private XalWorkEntity echo, star, sigil;

    public XalthurionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 1000; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
        moveControl = new MoveControl(this) {   // so long a body turns little by little, and slows down to do it
            @Override protected float rotlerp(float from, float to, float most) { return super.rotlerp(from, to, Math.min(most, TURN)); }
            @Override public void tick() {
                super.tick();
                double x = wantedX - getX(), z = wantedZ - getZ();
                if (mob.getSpeed() > 0 && x * x + z * z > 1 && Mth.degreesDifferenceAbs(getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90) > 50) mob.setSpeed(mob.getSpeed() * 0.45F);
            }
        };
    }
    /** The most degrees he turns in a tick. */
    static final float TURN = 7;
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    /** Only his parts can be aimed at: the box he walks with is much emptier than he is. */
    @Override public boolean isPickable() { return false; }
    boolean touchable() { return !vanished() && !(cast() == ARRIVE && castTicks() < 12); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2600).add(Attributes.ATTACK_DAMAGE, 280)
                .add(Attributes.ARMOR, 20).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(SHUT, 0); builder.define(THREAD, -1); builder.define(UNBOUND, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0) {
            @Override public void tick() {
                super.tick();
                LivingEntity target = getTarget();
                if (target == null) return;
                getNavigation().setSpeedModifier(flatDistance(target) < 11 ? 0.74 : 1);   // he gallops, and trots the last stretch
                if (through > 0 && !withinReach(target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), getY(), target.getZ(), 1); }   // straight through the gap he is opening, not round the wall
            }
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                if (flatDistance(target) < standoff && beside(target) && ahead(target) > 0.6 && getSensing().hasLineOfSight(target)) { getNavigation().stop(); turnTo(target, TURN); }   // near enough: he does not walk over his prey
                if (attack() != 0 || cast() != 0 || attackCooldown > 0 || !BossTargeting.validVictim(XalthurionEntity.this, target) || !getSensing().hasLineOfSight(target)) return;
                int kind = chooseAttack(target);
                if (kind != 0) { startAttack(kind); standoff = random.nextBoolean() ? 5.6 : 3.6; }
                else if (withinReach(target)) turnTo(target, TURN);
            }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int attack() { return entityData.get(ATTACK); }
    public boolean isLeaping() { return leapEnd != null; }
    public boolean isUnbound() { return entityData.get(UNBOUND); }
    public int castTicks() { return level().isClientSide ? cast() == 0 ? 0 : tickCount - castStarted : castTicks; }
    static float skill(String name) { return Config.XALTHURION.skill(name); }
    /** Nowhere to be seen: folded in time, or behind a human face. */
    public boolean vanished() { int t = castTicks(); return switch (cast()) { case LEAP -> t >= LEAP_GONE && t < LEAP_BACK; case REWIND -> t >= REWIND_GONE && t < REWIND_BACK; case AVATAR -> t >= 18; case HIDDEN -> true; default -> false; }; }
    /** The chains of the elders hold him. */
    public boolean chained() { return cast() == CHAINED && castTicks() >= CHAINS_PULL && castTicks() < CHAINS_BREAK; }

    // --- Eyes ---
    public boolean open(int eye) { return (entityData.get(SHUT) & 1 << eye) == 0; }
    public int openEyes() { return 6 - Integer.bitCount(entityData.get(SHUT)); }
    void shut(int eye) {
        if (!(level() instanceof ServerLevel server) || !open(eye)) return;
        entityData.set(SHUT, entityData.get(SHUT) | 1 << eye); eyeTicks[eye] = EYE_TICKS;
        Vec3 at = eye(eye);
        server.sendParticles(XalthurionRules.YELLOW, at.x, at.y, at.z, 25, 0.2, 0.2, 0.2, 0.1); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.4);
        playSound(SoundEvents.GLASS_BREAK, 3, 0.5F); playSound(UCDM.XALTHURION_HURT.get(), 3, 1.2F);
        if (openEyes() > 0) return;
        Arrays.fill(eyeTicks, BLIND_TICKS);   // blind: he reels until they open, all at once
        stun(BLIND_TICKS);
        playSound(SoundEvents.RAVAGER_ROAR, 5, 0.4F);
    }
    private void tickEyes() {
        int mask = entityData.get(SHUT);
        for (int i = 0; i < 6; i++) if (eyeTicks[i] > 0 && --eyeTicks[i] == 0) mask &= ~(1 << i);
        entityData.set(SHUT, mask);
    }
    /** Leaves him reeling for that long, whatever he was doing. */
    void stun(int ticks) { if (!isAlive() || cast() == CHAINED || cast() == ARRIVE) return; endCast(); begin(STUNNED, 0); stunTicks = ticks; playSound(UCDM.XALTHURION_HURT.get(), 4, 0.7F); }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() { return attack() != 0 ? BLOW[attack()] : ANIMATION[cast()]; }
    /** How far into the animation from {@link #acting()} he is, in ticks. */
    public int actingTicks() { return attack() != 0 ? level().isClientSide ? tickCount - attackStarted : attackTicks : cast() == HIDDEN ? 20 : castTicks(); }
    private Vec3 onModel(String point) {
        String animation = acting();
        return animation != null ? PATHS.at(animation, point, actingTicks()) : PATHS.at("idle", point, tickCount);
    }
    Vec3 onWorld(String point) { Vec3 at = onModel(point); return local(at.x, at.y, at.z); }
    /** A point {@code right}, {@code up} and {@code forward} blocks from his feet, as his body is turned. */
    Vec3 local(double right, double up, double forward) { return position().add(BodyPart.offset(yBodyRot, right, up, forward)); }
    /** Where a point of the model is on this frame, for the renderers. */
    public Vec3 pointAt(String point, float partial) {
        String animation = isDeadOrDying() ? "death" : acting(); int tick = isDeadOrDying() ? BossDeath.ticks(this) : animation != null ? actingTicks() : tickCount;
        if (animation == null) animation = "idle";
        Vec3 at = PATHS.at(animation, point, tick).lerp(PATHS.at(animation, point, tick + 1), partial);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }
    public Vec3 eye(int index) { return onWorld(EYE[index]); }
    Vec3 palm(int index) { return onWorld(PALM[index]); }
    Vec3 core() { return position().add(0, 5, 0); }
    private void place(BodyPart part, Vec3 at, double down, double ahead) { part.place(at.x, at.y - down, at.z + ahead); }
    @Override public void aiStep() {
        super.aiStep();
        Vec3 chest = onModel("peito"), hip = onModel("garupa"), face = onModel(EYE[2]).add(onModel(EYE[3])).scale(0.5);
        place(head, face, 1.35, -0.95); place(trunk, chest, 1.8, 0); place(waist, chest.lerp(hip, 0.35), 2.2, 0.4); place(rump, hip, 1.4, 0);
        forelegs.place(0, 0, 0.7); hindlegs.place(hip.x, Math.max(0, hip.y - 4.2), hip.z - 0.3);
        place(tail, onModel("rabo"), 0.8, 0); place(sting, onModel("ferrao"), 0.8, 0);
        place(rightArm, onModel(PALM[0]), 0.6, -0.4); place(leftArm, onModel(PALM[1]), 0.6, -0.4);
        place(rightHorn, onModel("chifre_d"), 1.2, 0); place(leftHorn, onModel("chifre_e"), 1.2, 0);
        for (int i = 0; i < 6; i++) place(eyes[i], onModel(EYE[i]), 0.22, 0.12);
    }

    // --- Physical attacks ---
    /** Whether some blow of his reaches it from where he is. */
    boolean withinReach(LivingEntity target) { return flatDistance(target) <= HAMMER_REACH + target.getBbWidth() / 2 && beside(target); }
    private double flatDistance(Entity entity) { return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ()); }
    /** Neither over his head nor under his feet. */
    private boolean beside(Entity entity) { return entity.getY() < getY() + 7 && entity.getY() + entity.getBbHeight() > getY() - 1.5; }
    private double ahead(Entity entity) {
        Vec3 to = entity.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
    }
    private double toTheRight(Entity entity) { return BodyPart.offset(yBodyRot, 1, 0, 0).dot(entity.position().subtract(position())); }
    void turnTo(Entity target, float step) {
        float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step)); yBodyRot = getYRot();
    }
    private void face(float yaw) { setYRot(yaw); yRotO = yBodyRot = yBodyRotO = yHeadRot = yaw; }
    private List<LivingEntity> victims(double range, Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> BossTargeting.validVictim(this, e) && beside(e) && test.test(e));
    }
    /** Whoever stands between those two distances ahead of him (behind, when negative), no further to the side than {@code half}. */
    private List<LivingEntity> lane(double near, double far, double half) {
        return victims(Math.max(Math.abs(near), Math.abs(far)), e -> { double w = e.getBbWidth() / 2, d = ahead(e) * flatDistance(e); return d >= near - w && d <= far + w && Math.abs(toTheRight(e)) <= half + w; });
    }
    private List<LivingEntity> around(Vec3 at, double radius) { return victims(radius + 5, e -> Math.hypot(e.getX() - at.x, e.getZ() - at.z) <= radius + e.getBbWidth() / 2); }
    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!beside(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target), side = Math.abs(toTheRight(target));
        if (ahead < -0.1) {
            boolean straight = side < 1.6 + half && ahead * distance < -2;
            if (straight && kickCooldown == 0 && distance <= KICK_REACH - 0.6 + half) return KICK;
            if (tailCooldown == 0 && distance <= TAIL_REACH - 0.6 + half) return TAIL;
        }
        if (stompCooldown == 0 && onGround() && distance <= STOMP_RADIUS + half && ahead > -0.3 && (ahead < 0.6 || distance < 3 || random.nextInt(3) == 0)) return STOMP;
        if (ahead < 0.7) return 0;
        if (distance <= HOOK_REACH - 0.4 + half && random.nextInt(5) < 3) return HOOK;
        return distance <= HAMMER_REACH - 0.5 + half && side < 2 + half ? HAMMER : 0;
    }
    void startAttack(int kind) {
        attackTicks = 0; struck.clear(); entityData.set(ATTACK, kind); getNavigation().stop();
        playSound(SoundEvents.RAVAGER_ROAR, 1.8F, kind == STOMP ? 0.38F : 0.48F);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind], t = ++attackTicks;
        LivingEntity target = getTarget();
        if (target != null && kind != KICK && kind != TAIL && t < hit - 3) turnTo(target, TURN);
        if (t == hit - 3) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.4F, 0.4F);
        switch (kind) {
            case HAMMER -> {   // both upper fists come down together
                if (t == hit) {
                    for (LivingEntity victim : lane(1.4, HAMMER_REACH, 2.2)) wound(victim, 1, Vec3.ZERO, 0);
                    Vec3 fists = palm(0).lerp(palm(1), 0.5); stamp(server, new Vec3(fists.x, getY(), fists.z), 2.6);
                    playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.6F);
                }
            }
            case HOOK -> {   // the two lower hands close in from the sides
                if (t == hit) {
                    for (LivingEntity victim : lane(0.4, HOOK_REACH, 3.2)) wound(victim, 0.85F, BodyPart.offset(yBodyRot, toTheRight(victim) > 0 ? -0.8 : 0.8, 0, 0.5), 0.35);
                    for (int hand = 2; hand < 4; hand++) { Vec3 at = palm(hand); server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 3, 0.6, 0.3, 0.6, 0); }
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 3, 0.45F);
                }
            }
            case STOMP -> {
                if (t == hit) {
                    Vec3 feet = local(0, 0, 1.9);
                    for (LivingEntity victim : around(feet, STOMP_RADIUS)) wound(victim, Math.hypot(victim.getX() - feet.x, victim.getZ() - feet.z) < 2.6 ? 1.15F : 0.7F, away(feet, victim).scale(0.8), 0.7);
                    stamp(server, feet, STOMP_RADIUS);
                }
            }
            case KICK -> {
                if (t == hit) {
                    for (LivingEntity victim : lane(-KICK_REACH, -2, 1.9)) wound(victim, 0.95F, away(position(), victim).scale(2.4), 0.7);
                    Vec3 hooves = local(0, 2, -6.4);
                    server.sendParticles(ParticleTypes.EXPLOSION, hooves.x, hooves.y, hooves.z, 2, 0.8, 0.5, 0.8, 0); dust(server, local(0, 0, -5), 30, 1);
                    playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 3, 0.45F);
                }
            }
            case TAIL -> { if (t >= hit && t <= TAIL_END) sweepTail(server); }
            default -> { }
        }
        if (t < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0); attackTicks = 0; attackCooldown = isUnbound() ? 3 : 6;
        if (kind == STOMP) stompCooldown = 90;
        if (kind == KICK) kickCooldown = 50;
        if (kind == TAIL) tailCooldown = 40;
    }
    /** This tick's stretch of the tail's way round behind him: whoever stands in it is hit, once each attack. */
    private void sweepTail(ServerLevel server) {
        Vec3 before = PATHS.at("tail", "ferrao", attackTicks - 1), now = PATHS.at("tail", "ferrao", attackTicks);
        double from = Math.atan2(before.x, -before.z), to = Math.atan2(now.x, -now.z);   // 0: straight behind
        for (LivingEntity victim : victims(TAIL_REACH, e -> flatDistance(e) <= TAIL_REACH + e.getBbWidth() / 2)) {
            double angle = Math.atan2(toTheRight(victim), -ahead(victim) * flatDistance(victim)), margin = 0.2 + (1 + victim.getBbWidth() / 2) / Math.max(2, flatDistance(victim));
            if (angle < Math.min(from, to) - margin || angle > Math.max(from, to) + margin || struck.contains(victim)) continue;
            wound(victim, 0.8F, away(position(), victim).add(BodyPart.offset(yBodyRot, 1, 0, 0)).normalize().scale(1.7), 0.4);
        }
        Vec3 end = local(now.x, now.y, now.z);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 2, 0.5, 0.4, 0.5, 0); dust(server, new Vec3(end.x, getY(), end.z), 8, 0.8);
    }
    static Vec3 away(Vec3 from, Entity victim) {
        Vec3 out = victim.position().subtract(from).multiply(1, 0, 1);
        return out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
    }
    /** A share of his base damage, once per blow, and the throw that goes with it. */
    private void wound(LivingEntity victim, float share, Vec3 push, double up) { if (struck.add(victim)) strike(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share, push, up); }
    boolean strike(LivingEntity victim, float damage, Vec3 push, double up) {
        victim.invulnerableTime = 0;
        if (!victim.hurt(damageSources().mobAttack(this), damage)) return false;
        if (up > 0 || push.lengthSqr() > 0) { victim.push(push.x, up, push.z); victim.hurtMarked = true; }
        return true;
    }
    @Override public boolean harm(LivingEntity victim, float damage) { return strike(victim, damage, Vec3.ZERO, 0); }
    static void dust(ServerLevel server, Vec3 at, int count, double spread) {
        BlockState ground = server.getBlockState(BlockPos.containing(at.x, at.y - 0.6, at.z));
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, 0.15);
    }
    private void stamp(ServerLevel server, Vec3 at, double radius) {
        dust(server, at, 50, radius * 0.35);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * i / 12;
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + Math.cos(a), at.y + 0.2, at.z + Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.03 * radius);
            dust(server, at.add(Math.cos(a) * radius * 0.7, 0, Math.sin(a) * radius * 0.7), 3, 0.3);
        }
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5F, 0.5F);
    }
    @Override public boolean doHurtTarget(Entity target) { return target instanceof LivingEntity victim && BossTargeting.validVictim(this, victim) && harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE)); }

    // --- Main loop ---
    @Override public void tick() {
        boolean busy = isCasting() || attack() != 0;
        if (busy) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, vanished() ? 0 : getDeltaMovement().y, 0); }
        super.tick();
        if (tickCount > 2) yBodyRot = Mth.approachDegrees(yBodyRotO, yBodyRot, TURN);
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth()); bossBar.setVisible(cast() != HIDDEN);
        heal(Config.XALTHURION.regeneration() / 20F);   // continuous: a little every tick
        tickEyes(); tickThread();
        if (!isNoAi() && fall.lands(this, isInWater() || isInLava() || vanished()) && cast() == 0) stamp(server, position(), 4);
        if (tickCount % 20 == 0 && !vanished()) hunt(server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (isUnbound() && tickCount % 3 == 0) for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;   // out of the seal, they come back a third sooner
        if (globalCooldown > 0) globalCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (stompCooldown > 0) stompCooldown--;
        if (kickCooldown > 0) kickCooldown--;
        if (tailCooldown > 0) tailCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (cast() != HIDDEN && BossTargeting.afraid(this)) { if (isCasting()) endCast(); entityData.set(ATTACK, 0); return; }
        if (attack() != 0) { tickAttack(server); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (!isNoAi() && !bound && getHealth() < getMaxHealth() * 0.5F) { begin(CHAINED, 0); return; }
        if (!isNoAi() && !signed && target != null && getHealth() < getMaxHealth() * 0.3F) { begin(SIGNS, 0); return; }
        if (echoTicks > 0 && --echoTicks == 0 && echo != null && !echo.isRemoved() && target != null) { begin(REWIND, 0); return; }
        if (target == null) { if (!isNoAi()) prowl(); return; }
        idleTicks = 0;
        if (isNoAi()) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    public int castStarted = -100, attackStarted = -100;
    /** When each arm last swiped at what stood in his way, in the order of {@link #CLEAR_CLIPS}. */
    public final int[] clearStarted = {-100, -100, -100, -100};
    final BossFall fall = new BossFall();
    private static final float WALK_STRIDE = PATHS.stride("walk"), TROT_STRIDE = PATHS.stride("trot"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO, turning, turningO, turned, turnedO;
    private final float[] lids = new float[6], lidsO = new float[6];
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 trotting, 2 galloping. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    /** How much he is stepping round on the spot, and how many times he has gone through those steps. */
    public float turning(float partial) { return Mth.lerp(partial, turningO, turning); }
    public float turned(float partial) { return Mth.lerp(partial, turnedO, turned); }
    /** How closed that eye is. */
    public float lid(int eye, float partial) { return Mth.lerp(partial, lidsO[eye], lids[eye]); }
    private void animateSteps() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling; turningO = turning; turnedO = turned;
        for (int i = 0; i < 6; i++) { lidsO[i] = lids[i]; lids[i] = Mth.approach(lids[i], open(i) ? 0 : 1, 0.3F); }
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo), spun = Mth.degreesDifference(yBodyRotO, yBodyRot);
        boolean busy = acting() != null, grounded = onGround() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3) moved = 0;
        fall.track(getY(), busy || grounded);
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, fall.seen() ? 1 : 0, 0.34F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 1.5F ? 0.31F : 0.36F) ? 2 : moved > (gait > 0.5F ? 0.15F : 0.19F) ? 1 : 0, 0.16F);
        turning = Mth.approach(turning, Math.abs(spun) > 1 && moved < 0.05F && !busy ? 1 : 0, 0.2F); turned += spun / 60;
        float before = stride, length = gait < 1 ? Mth.lerp(gait, WALK_STRIDE, TROT_STRIDE) : Mth.lerp(gait - 1, TROT_STRIDE, RUN_STRIDE);
        stride += moved / length;
        if (grounded && !busy && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // two feet come down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.4F + gait * 0.3F, 0.5F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 6; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(1), getY() + 0.1, getRandomZ(1), 0, 0.1, 0);
        }
    }
    @Override public void handleEntityEvent(byte id) { if (id == BossFall.EVENT) fall.announce(); else if (id >= CLEAR_EVENT && id < CLEAR_EVENT + 4) clearStarted[id - CLEAR_EVENT] = tickCount; else super.handleEntityEvent(id); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
    }
    private void clientTick() {
        animateSteps();
        if (vanished() || isDeadOrDying()) return;
        if (random.nextInt(4) == 0) { Vec3 at = onWorld(random.nextBoolean() ? "chifre_d" : "chifre_e"); level().addParticle(ParticleTypes.WAX_ON, at.x, at.y, at.z, 0, 0.03, 0); }
        if (random.nextInt(4) == 0) level().addParticle(XalthurionRules.BLACK, getRandomX(0.7), getY() + random.nextDouble() * 7, getRandomZ(0.7), 0, 0.02, 0);
        int t = castTicks();
        if (cast() == DEATH_RAY && t < RAY_START) for (int i = 0; i < 6; i++) if (open(i)) { Vec3 e = eye(i); level().addParticle(XalthurionRules.YELLOW, e.x, e.y, e.z, 0, 0, 0); }
        if (cast() == PALMS && t < PALMS_START || cast() == TELEKINESIS && t < TELE_THROW) for (String palm : PALM) { Vec3 p = onWorld(palm); level().addParticle(XalthurionRules.YELLOW, p.x + random.nextGaussian() * 0.3, p.y + random.nextGaussian() * 0.3, p.z + random.nextGaussian() * 0.3, 0, 0, 0); }
        if (cast() == STUNNED && tickCount % 3 == 0) { Vec3 top = eye(0).lerp(eye(1), 0.5); double a = tickCount * 0.35; level().addParticle(ParticleTypes.ENCHANTED_HIT, top.x + Math.cos(a) * 1.8, top.y + 1.6, top.z + Math.sin(a) * 1.8, 0, 0, 0); }
        if (cast() == AVATAR && t > 6 || cast() == EMERGE && t < 12) for (int i = 0; i < 10; i++) level().addParticle(ParticleTypes.LARGE_SMOKE, getRandomX(0.8), getY() + random.nextDouble() * 9, getRandomZ(0.8), 0, 0.03, 0);
    }

    // --- Finding prey ---
    private void hunt(ServerLevel server) {
        if (isNoAi()) return;
        if (BossTargeting.afraid(this)) { setTarget(null); return; }
        if (BossTargeting.switchToVisiblePlayer(this, server)) return;
        LivingEntity current = getTarget();
        if (current != null && current.isAlive() && (current instanceof Player || !hasNearbyPlayer(server))) return;
        LivingEntity best = null; double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BossTargeting.TRACKING_RANGE), e -> BossTargeting.canTrack(this, e))) {
            double score = distanceTo(candidate) - (candidate instanceof Player ? 64 : 0);
            if (score < bestScore) { bestScore = score; best = candidate; }
        }
        if (best != null && best != current) setTarget(best);
    }
    private boolean hasNearbyPlayer(ServerLevel server) { return !server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(64), e -> BossTargeting.canTrack(this, e)).isEmpty(); }
    private void prowl() {
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 10 + random.nextDouble() * 14;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        if (level() instanceof ServerLevel server) { Vec3 landing = BossMovement.nearbyLanding(server, this, goal); if (landing != null) goal = landing; }
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Ability selection ---
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), player = target instanceof Player;
        long near = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e)).size();
        if (near > 0 && ready(BLAST) && (near >= 2 || random.nextFloat() < 0.3F)) begin(BLAST, 420);
        else if (ready(PENTAGON) && XalthurionRules.servant(this, server) == null && random.nextFloat() < 0.12F) begin(PENTAGON, 1500);
        else if (ready(LAUGH) && visible && distance <= LAUGH_RANGE - 8 && random.nextFloat() < 0.1F) begin(LAUGH, 1100);
        else if (ready(AVATAR) && player && distance <= 40 && random.nextFloat() < 0.08F) begin(AVATAR, 1800);
        else if (ready(CONTROL) && player && visible && distance <= CONTROL_RANGE - 4 && random.nextFloat() < 0.18F) begin(CONTROL, 520);
        else if (distance <= SLASH_LENGTH - 2 && ready(DISSECT) && random.nextFloat() < 0.32F) begin(DISSECT, 220);
        else if (visible && distance <= RAY_RANGE - 4 && openEyes() > 0 && ready(DEATH_RAY) && random.nextFloat() < 0.32F) begin(DEATH_RAY, 280);
        else if (ready(PALMS) && distance <= PALM_REACH - 6 && onGround() && Math.abs(target.getY() - getY()) < 4 && random.nextFloat() < 0.18F) begin(PALMS, 500);
        else if (ready(WEIGHT) && visible && distance <= 28 && target.onGround() && random.nextFloat() < 0.2F) begin(WEIGHT, 420);
        else if (visible && distance <= TELE_RANGE && ready(TELEKINESIS) && random.nextFloat() < 0.28F) begin(TELEKINESIS, 300);
        else if (ready(LEAP) && (distance > 14 || target.getY() - getY() > 5 || !withinReach(target) && getNavigation().isDone()) && random.nextFloat() < 0.5F) startLeap(server, target);
        else if (ready(LEAP) && random.nextFloat() < 0.06F) startLeap(server, target);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case DEATH_RAY -> playSound(UCDM.XALTHURION_DEATH_RAY.get(), 4, 1);
            case BLAST -> playSound(UCDM.XALTHURION_BLAST.get(), 5, 1);
            case TELEKINESIS, WEIGHT -> playSound(UCDM.XALTHURION_TELEKINESIS.get(), 4, ability == WEIGHT ? 0.7F : 1);
            case PENTAGON, SIGNS -> playSound(UCDM.XALTHURION_PENTAGON.get(), 6, ability == SIGNS ? 0.75F : 1);
            case PALMS -> playSound(UCDM.XALTHURION_PALMS.get(), 5, 1);
            case CONTROL -> playSound(UCDM.XALTHURION_CONTROL.get(), 4, 1);
            case AVATAR -> playSound(UCDM.XALTHURION_VANISH.get(), 4, 1);
            case CHAINED -> { bound = true; playSound(UCDM.XALTHURION_CHAINS.get(), 6, 1); }
            case REWIND -> playSound(UCDM.XALTHURION_REWIND.get(), 4, 1);
            default -> { }
        }
        if (ability == SIGNS) signed = true;
        if (ability == STUNNED) stunTicks = LENGTH[STUNNED];
    }
    private void tickCast(ServerLevel server, @Nullable LivingEntity target) {
        int ability = cast(), t = ++castTicks;
        boolean prey = target != null && target.isAlive();
        switch (ability) {
            case LEAP -> tickLeap(server, t);
            case REWIND -> tickRewind(server, t);
            case BLAST -> { if (t == BLAST_AT) explode(server); }
            case AVATAR -> { if (t >= LENGTH[AVATAR]) { hide(server, target); return; } }
            case HIDDEN -> { if (tickHidden(server, t)) return; }
            case EMERGE -> tickEmerge(server, t);
            case STUNNED -> { if (t >= stunTicks) endCast(); return; }
            case CHAINED -> tickChains(server, t);
            case SIGNS -> tickSigns(server, target, t);
            case ARRIVE -> tickArrival(server, t);
            case LAUGH -> { if (prey && t < LAUGH_AT) turnTo(target, TURN); if (t == LAUGH_AT) laugh(server); }
            case PALMS -> { if (prey && t < PALMS_START - 6) turnTo(target, 4); tickPalms(server, t); }
            default -> {
                if (!prey) { endCast(); return; }
                turnTo(target, ability == DEATH_RAY ? 3 : TURN); setYHeadRot(yBodyRot);
                switch (ability) {
                    case DEATH_RAY -> tickRay(server, target, t);
                    case TELEKINESIS -> tickTelekinesis(server, target, t);
                    case PENTAGON -> tickPentagon(server, target, t);
                    case DISSECT -> tickDissect(server, target, t);
                    case WEIGHT -> { if (t == WEIGHT_AT) { XalWorkEntity area = XalWorkEntity.spawn(server, this, XalWorkEntity.WEIGHT, ground(server, target.position()), 5); if (area != null) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.5F); } }
                    case CONTROL -> { if (t == CONTROL_AT) seize(server, target); }
                    default -> { }
                }
            }
        }
        if (cast() == ability && t >= LENGTH[ability]) endCast();
    }
    void endCast() {
        finishLeap(); releaseHeld(); rayVictims.clear(); Arrays.fill(cuts, null);
        if (star != null) star.discard();
        if (sigil != null) sigil.discard();
        star = sigil = null;
        if (cast() == HIDDEN) { avatars.forEach(Entity::discard); avatars.clear(); noPhysics = false; setNoGravity(false); }
        entityData.set(CAST, 0); globalCooldown = isUnbound() ? 8 : 16;
    }
    /** The floor under that point, or the point itself when there is none near. */
    static Vec3 ground(ServerLevel server, Vec3 at) { return KingLurkerEntity.ground(server, at); }
    /** The target and the nearest other foes around it, up to {@code max}. */
    List<LivingEntity> foesAround(ServerLevel server, LivingEntity target, double radius, double range, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= range * range));
        list.sort(Comparator.comparingDouble(a -> a.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    private void send(int kind, int anchor, int target, Vec3 from, Vec3 to, int ticks) {
        PacketDistributor.sendToPlayersNear((ServerLevel) level(), null, getX(), getY(), getZ(), 160, new ElectroniteArcPayload(getId(), kind, anchor, target, from, to, ticks));
    }
    private Vec3 clip(Vec3 from, Vec3 to) { return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation(); }
    private static Vec3 middle(LivingEntity victim) { return victim.position().add(0, victim.getBbHeight() * 0.6, 0); }
    /** Every foe on the line between two points, that much around it. */
    private List<LivingEntity> online(ServerLevel server, Vec3 from, Vec3 to, double margin) {
        return server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(margin + 1), e -> BossTargeting.validVictim(this, e) && (e.getBoundingBox().inflate(margin).clip(from, to).isPresent() || e.getBoundingBox().inflate(margin).contains(from)));
    }
    /** The way from one point to another, no longer than that. */
    static Vec3 follow(Vec3 from, Vec3 to, double most) { Vec3 way = to.subtract(from); double length = way.length(); return length <= most ? to : from.add(way.scale(most / length)); }

    // --- Death Ray ---
    private void tickRay(ServerLevel server, LivingEntity target, int t) {
        if (t == RAY_START) {
            rayVictims.clear(); rayVictims.addAll(foesAround(server, target, 16, RAY_RANGE, RAY_TARGETS));
            for (int i = 0; i < 6; i++) rayAims[i] = middle(rayVictims.get(i % rayVictims.size())).add(BodyPart.offset(yBodyRot, (i % 2 == 0 ? 1 : -1) * (2.2 + i / 2 * 0.9), 0, -1));
        }
        if (t < RAY_START || t > RAY_END || rayVictims.isEmpty()) return;
        Set<LivingEntity> burned = new HashSet<>();
        for (int i = 0; i < 6; i++) {
            LivingEntity victim = rayVictims.get(i % rayVictims.size());
            if (victim.isAlive()) rayAims[i] = follow(rayAims[i], middle(victim), RAY_FOLLOW);   // it comes after them, always a step behind
            if (!open(i)) continue;
            Vec3 from = eye(i), way = rayAims[i].subtract(from), end = clip(from, rayAims[i].add(way.normalize().scale(8)));
            send(ElectroniteArcPayload.DEATH_RAY, ElectroniteArcPayload.EYE + i, -1, from, end, 3);
            if (t % 3 == i % 3) server.sendParticles(XalthurionRules.BLACK, end.x, end.y, end.z, 2, 0.2, 0.2, 0.2, 0.02);
            burned.addAll(online(server, from, end, 0.3));
        }
        for (LivingEntity victim : burned) { victim.invulnerableTime = 0; if (victim.hurt(EnergyBeams.source(this), skill("death_ray"))) victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), this); }
    }

    // --- Four Hands ---
    /** The ray of that palm: where it leaves it, where it strikes the ground, and how far it runs along it. The same on both sides. */
    public Vec3[] palmRay(int hand, float partial) {
        Vec3 palm = pointAt(PALM[hand], partial), here = getPosition(partial);
        float yaw = Mth.rotLerp(partial, yBodyRotO, yBodyRot) + PALM_WAY[hand]; Vec3 way = Vec3.directionFromRotation(0, yaw);
        Vec3 floor = here.add(way.scale(PALM_FLOOR)).add(0, 0.9, 0), bend = clip(palm, floor), end = bend.distanceToSqr(floor) > 0.01 ? bend : clip(floor, floor.add(way.scale(PALM_REACH - PALM_FLOOR)));
        return new Vec3[]{palm, bend, end};
    }
    private void tickPalms(ServerLevel server, int t) {
        if (t < PALMS_START || t > PALMS_END) return;
        setYRot(yBodyRot + PALMS_TURN); yBodyRot = getYRot(); setYHeadRot(yBodyRot);
        if (t % 4 != 0) return;
        Set<LivingEntity> burned = new HashSet<>();
        for (int hand = 0; hand < 4; hand++) {
            Vec3[] ray = palmRay(hand, 1);
            burned.addAll(online(server, ray[0], ray[1], 0.35)); burned.addAll(online(server, ray[1], ray[2], 0.35));
            dust(server, ray[1], 4, 0.4);
        }
        for (LivingEntity victim : burned) { victim.invulnerableTime = 0; if (victim.hurt(EnergyBeams.source(this), skill("palm_rays"))) victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), this); }
    }

    // --- Temporal Leap ---
    boolean startLeap(ServerLevel server, LivingEntity target) {
        Vec3 landing = null;
        for (int attempt = 0; attempt < 8 && landing == null; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = getBbWidth() / 2 + target.getBbWidth() / 2 + 1.5 + random.nextDouble() * 3;
            landing = BossMovement.nearbyLanding(server, this, target.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (landing == null || landing.distanceTo(position()) < 4) return false;
        begin(LEAP, 120); leapEnd = landing;
        return true;
    }
    private void tickLeap(ServerLevel server, int t) {
        LivingEntity target = getTarget();
        if (t < LEAP_GONE && target != null) turnTo(target, TURN);
        if (t == LEAP_GONE && leapEnd != null) {   // his outline stays where he was
            playSound(UCDM.XALTHURION_LEAP.get(), 4, 1);
            if (echo != null) echo.discard();
            echo = XalWorkEntity.spawn(server, this, XalWorkEntity.ECHO, position(), 1); if (echo != null) echo.setYRot(yBodyRot);
            echoTicks = random.nextFloat() < 0.4F ? 40 + random.nextInt(50) : 0;
            Vec3 from = core(), to = leapEnd.add(0, 5, 0);
            for (int i = 0; i <= 16; i++) { Vec3 p = from.lerp(to, i / 16.0); server.sendParticles(XalthurionRules.YELLOW, p.x, p.y, p.z, 4, 0.8, 1.6, 0.8, 0); server.sendParticles(XalthurionRules.BLACK, p.x, p.y, p.z, 4, 1, 2, 1, 0.02); }
            setPos(leapEnd); fallDistance = 0; hurtMarked = true;
            if (target != null) face((float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90);
        }
        if (t == LEAP_BACK) { leapEnd = null; arriveHere(server); }
    }
    private void tickRewind(ServerLevel server, int t) {
        if (t != REWIND_GONE && t != REWIND_BACK) return;
        if (t == REWIND_BACK) { arriveHere(server); return; }
        if (echo == null || echo.isRemoved()) return;
        Vec3 back = echo.position(); float yaw = echo.getYRot(); echo.discard(); echo = null;
        for (int i = 0; i <= 16; i++) { Vec3 p = core().lerp(back.add(0, 5, 0), i / 16.0); server.sendParticles(XalthurionRules.YELLOW, p.x, p.y, p.z, 6, 0.8, 1.6, 0.8, 0); }
        if (BossMovement.safe(server, this, back)) { setPos(back); fallDistance = 0; hurtMarked = true; face(yaw); }
    }
    private void arriveHere(ServerLevel server) { server.sendParticles(ParticleTypes.FLASH, getX(), getY() + 5, getZ(), 1, 0, 0, 0, 0); stamp(server, position(), 3); }
    private void finishLeap() { if (leapEnd != null && castTicks >= LEAP_GONE) setPos(leapEnd); leapEnd = null; }

    // --- Demonic Explosion ---
    /** Within its radius and with nothing solid in between: a wall is shelter. */
    private boolean blastReaches(LivingEntity victim) {
        Vec3 center = core(); AABB box = victim.getBoundingBox();
        if (box.distanceToSqr(center) > BLAST_RADIUS * BLAST_RADIUS) return false;
        for (Vec3 at : new Vec3[]{victim.getEyePosition(), box.getCenter()}) if (level().clip(new ClipContext(center, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    /** A sphere of gold and black bursts out to 8 blocks. */
    void explode(ServerLevel server) {
        Vec3 center = core();
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS, 0xFFD21E, 22));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS * 0.85F, 0x0C0A08, 28));
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0); server.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 80; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            server.sendParticles(i % 2 == 0 ? XalthurionRules.YELLOW : XalthurionRules.BLACK, center.x, center.y, center.z, 0, dir.x, dir.y, dir.z, 0.8 + random.nextDouble());
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.45F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e))) {
            if (!victim.hurt(damageSources().explosion(this, this), skill("demonic_explosion"))) continue;
            victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 1), this);
            Vec3 push = victim.position().subtract(position()).multiply(1, 0, 1);
            if (push.lengthSqr() > 1e-4) victim.knockback(1.6, -push.x, -push.z);
        }
    }

    // --- Demonic Telekinesis ---
    /** Lifts up to four foes, two boulders and a tree, holds arrows still in the air, and hurls it all. Crouching again and again breaks free. */
    private void tickTelekinesis(ServerLevel server, LivingEntity target, int t) {
        if (t == TELE_GRAB) {
            releaseHeld();
            for (LivingEntity victim : foesAround(server, target, 12, TELE_RANGE, TELE_TARGETS)) if (hasLineOfSight(victim)) { held.add(victim); holdPoints.add(victim.position().add(0, 3, 0)); throwModes.add(random.nextInt(3)); }
            uproot(server);
        }
        if (t >= TELE_GRAB && t < TELE_THROW) {
            catchArrows(server);
            for (int i = held.size() - 1; i >= 0; i--) {
                LivingEntity victim = held.get(i);
                if (!victim.isAlive() || victim instanceof Player && struggle(victim.getUUID(), victim.isShiftKeyDown())) { held.remove(i); holdPoints.remove(i); throwModes.remove(i); if (victim.isAlive()) playSound(SoundEvents.GLASS_BREAK, 3, 1.4F); continue; }
                Vec3 hold = holdPoints.get(i).add(0, Math.sin((t + i * 7) * 0.4) * 0.15, 0);
                victim.setDeltaMovement(hold.subtract(victim.position()).scale(0.3)); victim.hurtMarked = true; victim.fallDistance = 0;
                send(ElectroniteArcPayload.TELEKINESIS, ElectroniteArcPayload.TELEKINESIS_ANCHOR + i, victim.getId(), onWorld(i % 2 == 0 ? "chifre_d" : "chifre_e"), victim.position().add(0, victim.getBbHeight() / 2, 0), 3);
            }
            for (int i = 0; i < lifted.size(); i++) { double a = (yBodyRot + 90 + (i - 1) * 62) * Mth.DEG_TO_RAD; lifted.get(i).lift(position().add(Math.cos(a) * 6.5, 8.5 + i % 2 * 1.6 + Math.sin((t + i * 9) * 0.25) * 0.3, Math.sin(a) * 6.5)); }
        }
        if (t == TELE_THROW) {
            for (int i = 0; i < held.size(); i++) hurl(server, held.get(i), throwModes.get(i));
            held.clear(); holdPoints.clear(); throwModes.clear();
            for (XalWorkEntity thing : lifted) thing.fling(target.position().add(random.nextGaussian() * 1.5, 0.5, random.nextGaussian() * 1.5));
            lifted.clear(); returnArrows();
            playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 0.5F);
        }
    }
    /** One more look at whether it crouches: five times down, and his mind lets go. */
    boolean struggle(UUID victim, boolean crouching) {
        int[] seen = struggles.computeIfAbsent(victim, id -> new int[2]);
        if (crouching && seen[1] == 0) seen[0]++;
        seen[1] = crouching ? 1 : 0;
        return seen[0] >= STRUGGLES;
    }
    /** Tears two lumps out of the ground around him, and the nearest tree. */
    private void uproot(ServerLevel server) {
        for (int i = 0; i < 24 && lifted.size() < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 5 + random.nextDouble() * 6; Vec3 at = ground(server, position().add(Math.cos(a) * r, 0, Math.sin(a) * r)); BlockPos top = BlockPos.containing(at).below();
            BlockState state = server.getBlockState(top);
            if (!state.isCollisionShapeFullBlock(server, top) || !ElectroniteEntity.breakable(server, top, state)) continue;
            for (BlockPos pos : BlockPos.betweenClosed(top.offset(-1, -1, -1), top.offset(1, 0, 1))) { BlockState there = server.getBlockState(pos); if (pos.distManhattan(top) <= 2 && ElectroniteEntity.breakable(server, pos, there) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this); }
            lift(server, XalWorkEntity.ROCK, at, state);
        }
        BlockPos trunk = null;
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), 14, 4, 14)) if (server.getBlockState(pos).is(BlockTags.LOGS) && !server.getBlockState(pos.below()).is(BlockTags.LOGS) && crown(server, pos) != null) { trunk = pos.immutable(); break; }
        if (trunk == null) return;
        BlockState wood = server.getBlockState(trunk);
        for (BlockPos pos : crown(server, trunk)) server.removeBlock(pos, false);
        dust(server, Vec3.atBottomCenterOf(trunk), 40, 1); lift(server, XalWorkEntity.TREE, Vec3.atBottomCenterOf(trunk), wood);
    }
    /** The logs and leaves of the tree that stands on that log, or null when it is not one: a house has no leaves. */
    @Nullable private static Set<BlockPos> crown(ServerLevel server, BlockPos trunk) {
        Set<BlockPos> tree = new HashSet<>(); List<BlockPos> open = new ArrayList<>(List.of(trunk)); int leaves = 0, logs = 0;
        while (!open.isEmpty() && tree.size() < 160) {
            BlockPos pos = open.removeLast(); if (!tree.add(pos)) continue;
            if (server.getBlockState(pos).is(BlockTags.LEAVES)) leaves++; else logs++;
            for (Direction way : Direction.values()) { BlockPos next = pos.relative(way); BlockState state = server.getBlockState(next); if (!tree.contains(next) && Math.abs(next.getX() - trunk.getX()) < 5 && Math.abs(next.getZ() - trunk.getZ()) < 5 && (state.is(BlockTags.LOGS) && server.getBlockState(pos).is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) && !state.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).orElse(false))) open.add(next); }
        }
        return leaves > 8 && logs < 40 ? tree : null;
    }
    private void lift(ServerLevel server, int kind, Vec3 at, BlockState state) { XalWorkEntity thing = XalWorkEntity.spawn(server, this, kind, at, 1); if (thing != null) { thing.made(state); lifted.add(thing); playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); } }
    /** Whatever is shot at him hangs in the air. */
    private void catchArrows(ServerLevel server) {
        if (caught.size() < 32) for (Projectile shot : server.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(9), p -> !caught.containsKey(p) && p.getOwner() instanceof LivingEntity shooter && shooter != this && !DryoskelRules.serves(shooter, this) && !(p instanceof AbstractArrow && p.getDeltaMovement().lengthSqr() < 0.01))) caught.put(shot, shot.position());
        caught.forEach((shot, at) -> { shot.setNoGravity(true); shot.setDeltaMovement(Vec3.ZERO); shot.setPos(at); shot.hurtMarked = true; if (tickCount % 4 == 0) server.sendParticles(XalthurionRules.YELLOW, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0); });
    }
    /** And goes back to whoever shot it. */
    private void returnArrows() {
        caught.forEach((shot, at) -> {
            shot.setNoGravity(false);
            if (shot.isRemoved() || !(shot.getOwner() instanceof LivingEntity shooter)) return;
            Vec3 way = middle(shooter).add(0, shooter.distanceTo(shot) * 0.03, 0).subtract(at).normalize();
            shot.setOwner(this); shot.shoot(way.x, way.y, way.z, 2.6F, 0); shot.hurtMarked = true;
        });
        caught.clear();
    }
    List<Projectile> caughtShots() { return List.copyOf(caught.keySet()); }
    /** Up into the sky, far away from him, or straight to his feet. Only the landing hurts. */
    void hurl(ServerLevel server, LivingEntity victim, int mode) {
        if (!victim.isAlive()) return;
        Vec3 away = away(position(), victim), velocity = switch (mode) {
            case THROW_UP -> new Vec3(0, 2.4, 0);
            case THROW_AWAY -> away.scale(2.6).add(0, 0.8, 0);
            default -> away.scale(-Math.min(2.2, victim.distanceTo(this) * 0.16)).add(0, 0.5, 0);
        };
        victim.setDeltaMovement(velocity); victim.hurtMarked = true; victim.fallDistance = 0;
        server.sendParticles(XalthurionRules.YELLOW, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 16, 0.4, 0.5, 0.4, 0.1); server.sendParticles(XalthurionRules.BLACK, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 16, 0.4, 0.5, 0.4, 0.1);
    }
    private void releaseHeld() {
        held.clear(); holdPoints.clear(); throwModes.clear(); struggles.clear();
        caught.keySet().forEach(shot -> shot.setNoGravity(false)); caught.clear();
        lifted.forEach(XalWorkEntity::drop); lifted.clear();
    }
    public List<LivingEntity> heldVictims() { return held; }

    // --- Pentagon ---
    private void tickPentagon(ServerLevel server, LivingEntity target, int t) {
        if (t == PENTAGON_STAR) { star = XalWorkEntity.spawn(server, this, XalWorkEntity.STAR, ground(server, local(0, 0, 8.5)), 5); if (star != null) star.points(server, this); }
        if (star != null && t > PENTAGON_STAR && t < PENTAGON_RISE && star.allOut()) { stun(60); return; }   // every point put out: nobody comes
        if (t == PENTAGON_RISE) {
            XalthurionRules.summon(this, server, target, star != null ? star.position() : local(0, 0, 8.5));
            if (star != null) star.discard();
            star = null;
        }
    }

    // --- Dissect ---
    private void tickDissect(ServerLevel server, LivingEntity target, int t) {
        for (int i = 0; i < 4; i++) {
            int hand = CUT_HAND[i];
            if (t == CUT_AT[i] - CUT_WARNING) {   // a thread of gold shows where it will pass
                Vec3 at = PATHS.at("dissect", PALM[hand], CUT_AT[i]), from = local(at.x, at.y, at.z);
                cuts[i] = middle(target).subtract(from).normalize();
                send(ElectroniteArcPayload.GOLD_THREAD, ElectroniteArcPayload.PALM + hand, -1, from, from.add(cuts[i].scale(SLASH_LENGTH)), CUT_WARNING);
            }
            if (t == CUT_AT[i] && cuts[i] != null) { slash(server, palm(hand), cuts[i], hand < 2); if (isUnbound()) slash(server, palm(hand), cuts[i], hand >= 2); }
        }
    }
    /** One black, gold-rimmed cut from that point, reaching much further than Zasworder's and Scathrax's, carving the terrain as it goes. */
    void slash(ServerLevel server, Vec3 origin, Vec3 direction, boolean vertical) {
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x);
        sideways = sideways.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : sideways.normalize();
        double length = SLASH_LENGTH, halfWidth = SLASH_HALF_WIDTH;
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 160, new SlashVisualPayload(origin, direction, (float) length, (float) halfWidth, vertical, false, SlashVisualPayload.DEMON));
        Vec3 up = direction.cross(sideways).normalize(), blade = vertical ? up : sideways, normal = vertical ? sideways : up;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction), across = Math.abs(offset.dot(blade)), thick = Math.abs(offset.dot(normal));
            if (forward >= 0 && forward <= length && across <= halfWidth + victim.getBbWidth() / 2 && thick <= 1 + victim.getBbHeight() / 2) harm(victim, skill("dissect"));
        }
        int cut = 0;
        for (double d = 1; d <= length && cut < 60; d += 0.6)
            for (double a = -halfWidth; a <= halfWidth && cut < 60; a += 0.6) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(d)).add(blade.scale(a)));
                if (!server.hasChunkAt(pos) || pos.getY() < Mth.floor(getY())) continue;
                BlockState state = server.getBlockState(pos);
                if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) cut++;
            }
        playSound(UCDM.XALTHURION_SLASH.get(), 3, 0.85F + random.nextFloat() * 0.3F);
    }

    // --- Mind Control ---
    /** The one at the other end of the thread from his right horn, or null. */
    @Nullable public Entity puppet() { int id = entityData.get(THREAD); return id < 0 ? null : level().getEntity(id); }
    void seize(ServerLevel server, LivingEntity target) {
        if (distanceTo(target) > CONTROL_RANGE || !hasLineOfSight(target)) return;
        entityData.set(THREAD, target.getId()); threadTicks = THREAD_TICKS;
        target.addEffect(new MobEffectInstance(UCDM.MIND_CONTROL, THREAD_TICKS, 0, false, false, true), this);
        server.playSound(null, target.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.2F, 1.4F);
    }
    private void tickThread() {
        if (threadTicks <= 0) return;
        Entity puppet = puppet();
        if (--threadTicks == 0 || puppet == null || !puppet.isAlive() || distanceTo(puppet) > CONTROL_RANGE * 1.5) release();
    }
    private void release() { if (puppet() instanceof LivingEntity victim) victim.removeEffect(UCDM.MIND_CONTROL); entityData.set(THREAD, -1); threadTicks = 0; }
    void cutThread() {
        if (threadTicks <= 0 || !(level() instanceof ServerLevel server)) return;
        release(); Vec3 at = onWorld("chifre_d"); server.sendParticles(XalthurionRules.YELLOW, at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.2);
        playSound(SoundEvents.LEASH_KNOT_BREAK, 4, 0.6F); playSound(UCDM.XALTHURION_HURT.get(), 3, 1.1F);
    }

    // --- Laugh of Terror ---
    void laugh(ServerLevel server) {
        playSound(UCDM.XALTHURION_LAUGH.get(), 6, 0.9F);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new EnergySpherePayload(onWorld("boca"), 20, 0x2A1E08, 24));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LAUGH_RANGE), e -> BossTargeting.validVictim(this, e))) victim.addEffect(new MobEffectInstance(UCDM.TERROR, TERROR_TICKS, 0), this);
    }

    // --- Human Avatar ---
    /** He is gone, and there are villagers around his prey that were not there. */
    private void hide(ServerLevel server, @Nullable LivingEntity target) {
        Vec3 around = target != null ? target.position() : position(); found = false; avatars.clear();
        int truth = random.nextInt(AVATARS); float turn = random.nextFloat() * 360;
        for (int i = 0; i < AVATARS; i++) {
            Vec3 spot = null;
            for (int tries = 0; tries < 6 && spot == null; tries++) { double a = (turn + i * 360F / AVATARS + random.nextInt(30)) * Mth.DEG_TO_RAD, r = 6 + random.nextDouble() * 5; Vec3 at = ground(server, around.add(Math.cos(a) * r, 0, Math.sin(a) * r)); if (Math.abs(at.y - around.y) < 5) spot = at; }
            XalAvatarEntity avatar = XalAvatarEntity.spawn(server, this, spot == null ? around : spot, i == truth);
            if (avatar != null) avatars.add(avatar);
        }
        if (avatars.stream().noneMatch(XalAvatarEntity::isTrue)) { endCast(); return; }
        entityData.set(CAST, HIDDEN); castTicks = 0; noPhysics = true; setNoGravity(true);
    }
    public List<XalAvatarEntity> avatars() { return avatars; }
    /** Goes where his true face goes. Returns whether he has come out. */
    private boolean tickHidden(ServerLevel server, int t) {
        XalAvatarEntity face = avatars.stream().filter(a -> a.isTrue() && a.isAlive() && !a.isRemoved()).findFirst().orElse(null);
        if (face != null && t < HIDE_TICKS) { setPos(face.position()); setDeltaMovement(Vec3.ZERO); return true; }
        unmask(server, false); return true;
    }
    /** Out of the disguise: reeling, if someone saw through it. */
    void unmask(ServerLevel server, boolean caughtOut) {
        if (cast() != HIDDEN) return;
        Vec3 here = position(), spot = BossMovement.nearbyLanding(server, this, here);
        avatars.forEach(a -> a.puff(server)); avatars.clear();
        noPhysics = false; setNoGravity(false); fallDistance = 0; setPos(spot == null || spot.distanceTo(here) > 8 ? here : spot);
        if (getTarget() != null) face((float) Math.toDegrees(Math.atan2(getTarget().getZ() - getZ(), getTarget().getX() - getX())) - 90);
        found = caughtOut; begin(EMERGE, 0);
    }
    private void tickEmerge(ServerLevel server, int t) {
        if (t == EMERGE_AT) {
            playSound(UCDM.XALTHURION_ROAR.get(), 5, 1); server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 4, getZ(), 8, 2, 3, 2, 0); struck.clear();
            if (!found) for (LivingEntity victim : around(position(), 5)) wound(victim, 0.6F, away(position(), victim).scale(1.2), 0.5);
        }
        if (t >= LENGTH[EMERGE] - 1 && found) stun(90);
    }

    // --- The seal of the elders ---
    private void tickChains(ServerLevel server, int t) {
        if (t == CHAINS_PULL) stamp(server, position(), 4);
        if (t > CHAINS_PULL && t < CHAINS_BREAK && t % 14 == 0) playSound(SoundEvents.CHAIN_STEP, 4, 0.4F + random.nextFloat() * 0.2F);
        if (t != CHAINS_BREAK) return;
        setUnbound(true); struck.clear();
        playSound(UCDM.XALTHURION_ROAR.get(), 6, 0.85F); playSound(SoundEvents.CHAIN_BREAK, 6, 0.4F); playSound(SoundEvents.ANVIL_LAND, 3, 0.5F);
        for (int i = 0; i < 4; i++) { Vec3 p = palm(i); server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CHAIN.defaultBlockState()), p.x, p.y, p.z, 30, 0.6, 0.6, 0.6, 0.2); }
        for (LivingEntity victim : around(position(), 7)) wound(victim, 0.4F, away(position(), victim).scale(1.6), 0.6);
        stamp(server, position(), 7);
    }
    void setUnbound(boolean free) {
        entityData.set(UNBOUND, free); bound |= free;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED); if (speed == null) return;
        speed.removeModifier(UNBOUND_SPEED);
        if (free) speed.addTransientModifier(new AttributeModifier(UNBOUND_SPEED, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // --- The Five Signs ---
    private Vec3 laser; private int laserTicks;
    private void tickSigns(ServerLevel server, @Nullable LivingEntity target, int t) {
        if (t == 1) { laser = null; laserTicks = 0; }
        if (t == 10) { stamp(server, position(), 5); sigil = XalWorkEntity.spawn(server, this, XalWorkEntity.SIGIL, position(), 16); if (sigil != null) sigil.setYRot(yBodyRot); }
        if (target == null || !target.isAlive()) return;
        turnTo(target, 2);
        int sign = (t - SIGNS_FIRST) / SIGNS_EVERY;
        if (t >= SIGNS_FIRST && (t - SIGNS_FIRST) % SIGNS_EVERY == 0 && sign < 5) release(server, target, sign);
        if (laserTicks > 0 && laser != null && sigil != null) {
            laserTicks--; laser = follow(laser, middle(target), 0.25);
            Vec3 from = sigil.tip(1).add(0, 3, 0), end = clip(from, laser.add(laser.subtract(from).normalize().scale(6)));
            send(ElectroniteArcPayload.GOLD_RAY, ElectroniteArcPayload.NONE, -1, from, end, 3);
            if (t % 2 == 0) for (LivingEntity victim : online(server, from, end, 0.35)) { victim.invulnerableTime = 0; victim.hurt(EnergyBeams.source(this), skill("sign_laser")); }
        }
    }
    /** One of the points of the great pentagram lets out the power of its demon: Kakareko's whirlwind, Penasyd's gold, Scathrax's blood, Dryoskel's breath and Vankyu's ice. */
    void release(ServerLevel server, LivingEntity target, int sign) {
        Vec3 from = sigil != null ? sigil.tip(sign) : local(0, 0, 6), at = ground(server, target.position()), way = away(from, target);
        playSound(UCDM.XALTHURION_PENTAGON.get(), 5, 1.1F + sign * 0.1F);
        server.sendParticles(ParticleTypes.FLASH, from.x, from.y + 1, from.z, 1, 0, 0, 0, 0);
        switch (sign) {
            case 0 -> { var tornado = UCDM.TERROR_TORNADO.get().create(server); if (tornado != null) { tornado.setup(this, way, skill("sign_tornado")); tornado.setPos(from); server.addFreshEntity(tornado); playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 5, 0.4F); } }
            case 1 -> { laser = middle(target).add(way.yRot(Mth.HALF_PI).scale(4)); laserTicks = 34; EnergyBeams.startSound(this, 1.2F); }
            case 2 -> {
                double length = Math.min(30, from.distanceTo(at) + 5);
                for (int i = 0; i * 2.2 < length; i++) stake(server, ground(server, from.add(way.scale(i * 2.2))), 4 + i);
                for (int i = 0; i < 6; i++) { double a = i * Math.PI / 3; stake(server, ground(server, at.add(Math.cos(a) * 3, 0, Math.sin(a) * 3)), 22); }
            }
            case 3 -> { XalWorkEntity.spawn(server, this, XalWorkEntity.CLOUD, at, 4.5F); playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 5, 0.5F); }
            default -> { for (int i = 0; i < 3; i++) XalWorkEntity.spawn(server, this, XalWorkEntity.ICE, i == 0 ? at : ground(server, at.add(way.yRot(i == 1 ? 1.2F : -1.2F).scale(5.5))), 3.2F); playSound(SoundEvents.PLAYER_HURT_FREEZE, 5, 0.5F); }
        }
    }
    private void stake(ServerLevel server, Vec3 at, int delay) {
        var spike = UCDM.BLOOD_SPIKE.get().create(server); if (spike == null) return;
        spike.setup(this, Direction.UP, delay, skill("sign_stakes")); spike.moveTo(at.x, at.y, at.z); server.addFreshEntity(spike);
    }

    // --- His arrival ---
    private void tickArrival(ServerLevel server, int t) {
        if (t == 12) { playSound(UCDM.XALTHURION_ROAR.get(), 6, 1); server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 3, getZ(), 10, 2, 3, 2, 0); stamp(server, position(), 6); }
        if (t < 16) { server.sendParticles(XalthurionRules.BLACK, getX(), getY() + 3, getZ(), 30, 1.6, 2.5, 1.6, 0.04); server.sendParticles(XalthurionRules.YELLOW, getX(), getY() + 2, getZ(), 12, 1.4, 2, 1.4, 0.05); }
        if (t == 55) playSound(UCDM.XALTHURION_LAUGH.get(), 6, 0.9F);
        if (getTarget() != null && t > 20) turnTo(getTarget(), 3);
    }

    // --- Breaking through to the target ---
    /** A quick swipe of one arm, then of the next, without breaking his stride: what stands in the way gives as the claws go through it. */
    static final byte CLEAR_EVENT = 91;
    static final int CLEAR_AT = 4, CLEAR_EVERY = 7, THROUGH = 14;
    public static final String[] CLEAR_CLIPS = {"clear_d", "clear_be", "clear_e", "clear_bd"};
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (through > 0) through--;
        if (clearing > 0) { if (--clearing == 0) clear(server, target); return; }
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        boolean open = server.clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
        if (server.noCollision(this, ahead.deflate(0.00001)) && (open || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + CLEAR_EVERY; clearing = CLEAR_AT;
        level().broadcastEntityEvent(this, (byte) (CLEAR_EVENT + clearArm)); clearArm = (clearArm + 1) % 4; playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, 0.45F);
    }
    private void clear(ServerLevel server, LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        if (target.getY() > getY() + 2) cut = cut.expandTowards(0, 2, 0);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 200) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 6 == 0, this)) broken++;
        }
        if (broken > 0) { through = THROUGH; dust(server, position().add(direction.scale(3)), 24, 1.2); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.4F, 0.5F); }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity();
        // Its own skills and its summoned demon never hurt it; no Pentagon or Primordial Demon even can.
        if (attacker == this || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (vanished() || cast() == ARRIVE) return false;
        if (Config.XALTHURION.passive("demonic_supremacy") && attacker != null && XalthurionRules.demon(attacker)) return false;
        if (Config.XALTHURION.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, chained() ? damage * 1.5F : damage);
        if (hit) { BossTargeting.revealAggressor(this, source); if (attacker != null) XalthurionRules.takeHeart(this); }
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.XALTHURION.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.XALTHURION.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.XALTHURION_LAUGH.get(); }
    @Override public void playAmbientSound() { if (cast() == 0) super.playAmbientSound(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.XALTHURION_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 320; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps are heard when the model takes them
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "xalthurion"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    /** All that hangs from him goes with him. */
    private void letGo() { release(); endCast(); if (echo != null) echo.discard(); echo = null; }
    @Override public void die(DamageSource source) { if (!level().isClientSide) { letGo(); entityData.set(ATTACK, 0); XalthurionRules.takeHeart(this); } super.die(source); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (!level().isClientSide) letGo(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown); tag.putIntArray("EyeTicks", eyeTicks);
        tag.putBoolean("Bound", bound && cast() != CHAINED); tag.putBoolean("Unbound", isUnbound()); tag.putBoolean("Signed", signed); tag.putBoolean("Arriving", cast() == ARRIVE); tag.putBoolean("Hiding", cast() == HIDDEN);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        int[] shut = tag.getIntArray("EyeTicks"); int mask = 0; for (int i = 0; i < Math.min(6, shut.length); i++) { eyeTicks[i] = shut[i]; if (shut[i] > 0) mask |= 1 << i; }
        entityData.set(SHUT, mask); globalCooldown = tag.getInt("GlobalCooldown"); bound = tag.getBoolean("Bound"); signed = tag.getBoolean("Signed"); setUnbound(tag.getBoolean("Unbound"));
        if (tag.getBoolean("Hiding")) { setNoGravity(false); noPhysics = false; }   // he comes back with his own face
        if (tag.getBoolean("Arriving")) begin(ARRIVE, 0);
    }
}
