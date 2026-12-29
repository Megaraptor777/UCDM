package net.megonha.ucdm.entity;

import java.util.ArrayList;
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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Lushfiend, the Elder of Lushness: eight blocks of mossy slate with a hot-pink flower for a mane. He bites, claws, stamps
 * and sweeps with his tail, and rules what grows and what lies under it: giant hands of stone (that also clap), vines, a
 * swim through the earth, torn-out terrain, spores, a ray from the emerald in his chest, his own back plates, waves of
 * moss, draining roots, carnivorous flowers and a silence nobody had better break. The emerald is his weak point while he
 * fires; fire burns his moss and stops his healing; below half his health his mane blooms and his skills combine.
 * Every blow happens where and when the model shows it (Recursos/lushfiend, {@link ModelPaths}).
 */
public class LushfiendEntity extends Monster implements Releases.Caster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.LUSHFIEND, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.LUSHFIEND_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.INT), STAGE = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.INT),
            ATTACK = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.INT), MANE = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN), BURNT = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN),
            BLOOMED = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN), BARE = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN), SILENT = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> RAY_AIM = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.VECTOR3);

    // --- Skills ---
    public static final int HANDS = 1, VINES = 2, BURROW = 3, CALL = 4, ROCKS = 5, SWING = 6, CLAP = 7, SILENCE = 8, SPORES = 9, EMERALD = 10, PLATES = 11, CARPET = 12, ROOTS = 13, GARDEN = 14,
            BLOOM = 15, STUNNED = 16, EMERGE = 17, ABILITY_COUNT = 18;
    private static final String[] ANIMATION = {null, "skill_hands", "skill_vines", null, "skill_call", "skill_rock", null, "skill_clap", "skill_silence", "skill_spores", "skill_emerald", "skill_plates",
            "skill_carpet", "skill_roots", "skill_garden", "skill_bloom", "stunned", "emerge"};
    /** How long each skill lasts; the burrow and the swing go by stages instead. */
    private static final int[] LENGTH = {0, 40, 34, 0, 44, 52, 0, 52, 36, 50, 120, 46, 40, 120, 36, 52, 70, 60};
    /** The stages of the burrow, and those of the vine swing. */
    public static final int DIVE = 0, SWIM = 1, UPPERCUT = 2, HANG = 0, SLAM = 1;
    static final int DIVE_TICKS = 20, SWIM_TICKS = 100, UPPERCUT_HIT = 8, UPPERCUT_TICKS = 30, SWING_START = 5, SWING_TICKS = 30, SLAM_HIT = 2, SLAM_TICKS = 26;
    static final int CALL_DURATION = 600, CALL_RADIUS = 32, ROCK_TEAR = 14, ROCK_THROW = 34, SILENCE_TICKS = 160, PLATE_COUNT = 7, PLATE_VOLLEY = 20, BARE_TICKS = 300, ROOT_GRIP = 12, ROOT_END = 108, BURN_TICKS = 160;
    public static final int RAY_START = 40, RAY_END_TICK = 100, GEM_OPEN = 16;
    static final double RAY_RANGE = 40, SILENCE_RADIUS = 28, SLAM_RADIUS = 7, SWIM_SPEED = 0.75;
    /** The renderer draws the model 1.44 times its size: eight blocks from the ground to the tips of the plates. */
    public static final float SCALE = 1.44F;
    private static final ModelPaths PATHS = new ModelPaths("lushfiend");

    // --- Physical attacks ---
    public static final int BITE = 1, CLAW = 2, TAIL = 3, STOMP = 4;
    private static final int[] ATTACK_LENGTH = {0, 22, 24, 28, 28};
    static final int[] ATTACK_HIT = {0, 10, 10, 15, 14};
    static final int CLAW_SECOND = 15;
    /** How far, from the middle of his body, the jaws, a hand and the tail reach, and how far around his foot a stomp is felt. */
    public static final double BITE_REACH = 5.6, CLAW_REACH = 4.4, TAIL_REACH = 6.9, STOMP_RADIUS = 4.5;
    private final Set<Entity> struck = new HashSet<>();
    private int attackTicks, attackCooldown, tailCooldown, stompCooldown;

    /** The emerald on his chest: hidden behind his ribs but while they open for the ray, when a blow to it stops everything. */
    private class Gem extends BodyPart {
        Gem() { super(LushfiendEntity.this, 1.3F, 1.3F); }
        @Override public boolean isPickable() { return gemExposed() && super.isPickable(); }
        @Override public boolean hurt(DamageSource source, float amount) { return hurtGem(source, amount); }
    }
    private final BodyPart head = new BodyPart(this, 1.9F, 1.8F), chest = new BodyPart(this, 2.6F, 2.2F), gem = new Gem(), tail1 = new BodyPart(this, 1.5F, 1.4F),
            tail2 = new BodyPart(this, 1.3F, 1.2F), tail3 = new BodyPart(this, 1.2F, 1.1F), tip = new BodyPart(this, 1.1F, 1F);
    private final BodyPart[] parts = {head, chest, gem, tail1, tail2, tail3, tip};

    static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(0.95F, 0.4F, 0.85F), 1.8F), VENOM = new DustParticleOptions(new Vector3f(0.45F, 0.85F, 0.2F), 1.8F), EMERALD_DUST = new DustParticleOptions(new Vector3f(0.3F, 1F, 0.25F), 1.4F);
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, stageTicks, globalCooldown = 40, lastHurtSound = -100, buriedTicks, silence, burnt, bare, bracing;
    private long nextBreak;
    private Vec3 aim, travelStart, travelEnd;
    private double travelHeight;
    private UUID swingVine, rock, root;
    private final List<LushGrowthEntity> plates = new ArrayList<>();
    private final Map<UUID, Double> heights = new HashMap<>();
    private final Map<UUID, Integer> scolded = new HashMap<>();

    public LushfiendEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1000; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after his own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2200).add(Attributes.ATTACK_DAMAGE, 240)
                .add(Attributes.ARMOR, 24).add(Attributes.MOVEMENT_SPEED, 0.38).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(STAGE, 0); builder.define(ATTACK, 0); builder.define(MANE, 1);
        builder.define(HUNTING, false); builder.define(BURNT, false); builder.define(BLOOMED, false); builder.define(BARE, false); builder.define(SILENT, false); builder.define(RAY_AIM, new Vector3f());
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && attack() == 0 && bracing == 0) {
            @Override protected void checkAndPerformAttack(LivingEntity target) {
                // goals are only weighed every other tick, so this one may still be running a tick into an attack or a skill
                if (attack() != 0 || cast() != 0 || attackCooldown > 0 || !getSensing().hasLineOfSight(target)) return;
                int kind = chooseAttack(target);
                if (kind != 0) startAttack(kind, target);
                else if (withinReach(target)) turnTo(target, 9);
            }
        });
        goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.RandomLookAroundGoal(this));
    }

    public int cast() { return entityData.get(CAST); }
    public int stage() { return entityData.get(STAGE); }
    public int castTicks() { return level().isClientSide ? cast() == 0 ? 0 : tickCount - castStarted : castTicks; }
    public int stageTicks() { return level().isClientSide ? tickCount - stageStarted : stageTicks; }
    public int attack() { return Math.abs(entityData.get(ATTACK)); }
    /** 1 when the attack goes as animated (the right claw first, the right foot), -1 mirrored. */
    public int side() { return entityData.get(ATTACK) < 0 ? -1 : 1; }
    public boolean isChanneling() { return cast() != 0; }
    public boolean isHunting() { return entityData.get(HUNTING); }
    /** 0 closed in the dark, 1 half open, 2 wide open under the sun. */
    public int mane() { return entityData.get(MANE); }
    public boolean isBurnt() { return entityData.get(BURNT); }
    /** The second phase: below half his health. */
    public boolean bloomed() { return entityData.get(BLOOMED); }
    /** Whether his back plates are still growing back. */
    public boolean isBare() { return entityData.get(BARE); }
    public boolean demandsSilence() { return entityData.get(SILENT); }
    public boolean swimming() { return cast() == BURROW && stage() == SWIM; }
    public boolean gemExposed() { return cast() == EMERALD && castTicks() >= GEM_OPEN && castTicks() <= RAY_END_TICK; }
    public boolean firingRay() { return cast() == EMERALD && castTicks() >= RAY_START && castTicks() < RAY_END_TICK; }
    /** Where his mouth points on the client while he aims the ray, and where the mouth is. */
    public final RayAim ray = new RayAim();
    /** Where a ray from his mouth through what he aims at ends: at the first wall, or as far as it goes. */
    public Vec3 rayEnd(Vec3 mouth, Vec3 aim) {
        Vec3 far = mouth.add(aim.subtract(mouth).normalize().scale(RAY_RANGE));
        var hit = level().clip(new ClipContext(mouth, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
    }
    static float skill(String name) { return Config.LUSHFIEND.skill(name); }

    // --- Where the model is ---
    /** The animation that moves the whole body, or null when none does: the name the renderer plays it by. */
    @Nullable public String acting() {
        String mirrored = side() > 0 ? "" : "_m";
        switch (attack()) { case BITE: return "attack_bite"; case CLAW: return "attack_claw" + mirrored; case TAIL: return "attack_tail" + mirrored; case STOMP: return "attack_stomp" + mirrored; default: break; }
        return switch (cast()) {
            case BURROW -> stage() == DIVE ? "burrow_dive" : stage() == SWIM ? "burrow_swim" : "burrow_uppercut";
            case SWING -> stage() == HANG ? "swing" : "swing_slam";
            default -> ANIMATION[cast()];
        };
    }
    /** How far into the animation from {@link #acting()} he is, in ticks. */
    public int actingTicks() {
        if (attack() != 0) return level().isClientSide ? tickCount - attackStarted : attackTicks;
        return cast() == BURROW || cast() == SWING ? stageTicks() : castTicks();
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
        return getPosition(partial).add(turned(point, partial));
    }
    private Vec3 turned(String point, float partial) {
        String animation = acting(); int tick = actingTicks();
        Vec3 a = animation != null ? PATHS.at(animation, point, tick) : PATHS.at("idle", point, tickCount), b = animation != null ? PATHS.at(animation, point, tick + 1) : PATHS.at("idle", point, tickCount + 1), at = a.lerp(b, partial);
        return BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z);
    }
    private void placeParts() {
        place(head, "cabeca", 0.9); place(tail1, "cauda_1", 0.7); place(tail2, "cauda_2", 0.6); place(tail3, "cauda_3", 0.55); place(tip, "ponta", 0.5);
        place(chest, swimming() ? "dorso" : "peito", swimming() ? 1.4 : 1.1);
        Vec3 at = onModel("gema"); gem.place(at.x, at.y - 0.65, at.z + 0.75);
    }
    private void place(BodyPart part, String point, double half) { Vec3 at = onModel(point); part.place(at.x, at.y - half, at.z); }
    @Override public void aiStep() { super.aiStep(); placeParts(); }
    /** Doubled up over the ray, on his knees or under the ground, he is that much lower. */
    @Override public EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        float height = swimming() ? 1 : switch (cast()) { case STUNNED -> 3.6F; case EMERALD -> 4.9F; default -> standing.height(); };
        return height == standing.height() ? standing : EntityDimensions.scalable(standing.width(), height).withEyeHeight(height * 0.85F);
    }

    // --- Summoning ---
    /** He digs himself out of the ground where he is, over three seconds, already hunting whoever cut his flower. */
    public void beginEmergence(LivingEntity victim) {
        getPersistentData().putUUID("UcdmRevealedAggressor", victim.getUUID()); setTarget(victim);
        turnTo(victim, 360);
        begin(EMERGE, 0);
        if (level() instanceof ServerLevel server) clearBody(server, 400);
    }
    /** Under the open daytime sky he regenerates four times faster. */
    public boolean basking() {
        return Config.LUSHFIEND.passive("solar_absorption") && level().dimensionType().hasSkyLight() && level().isDay() && !level().isRainingAt(blockPosition().above((int) getBbHeight()))
                && level().canSeeSky(BlockPos.containing(getX(), getEyeY() + 1, getZ()));
    }

    // --- Physical attacks ---
    boolean withinReach(LivingEntity target) { return flatDistance(target) <= BITE_REACH + target.getBbWidth() / 2 && beside(target); }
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
        float yaw = (float) (Math.atan2(to.z - getZ(), to.x - getX()) * 180 / Math.PI) - 90 + round;
        setYRot(Mth.approachDegrees(yBodyRot, yaw, step));
        yBodyRot = getYRot();
    }
    private List<LivingEntity> victims(double range, Predicate<LivingEntity> test) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1, range), e -> BossTargeting.validVictim(this, e) && beside(e) && test.test(e));
    }
    private List<LivingEntity> before(double reach, double minAhead) {
        return victims(reach, e -> flatDistance(e) <= reach + e.getBbWidth() / 2 && (ahead(e) >= minAhead || flatDistance(e) < 1.8));
    }
    private Vec3 foot() { return local(1.1 * side(), 0, 1.35); }
    private List<LivingEntity> around(Vec3 at, double radius) { return victims(radius + 3, e -> Math.hypot(e.getX() - at.x, e.getZ() - at.z) <= radius + e.getBbWidth() / 2); }
    /** Which attack suits where the target stands, or 0 when none reaches it. */
    private int chooseAttack(LivingEntity target) {
        if (!beside(target)) return 0;
        double half = target.getBbWidth() / 2, distance = flatDistance(target), ahead = ahead(target);
        if (ahead < 0.1 && tailCooldown == 0 && distance <= TAIL_REACH + half) return TAIL;
        if (stompCooldown == 0 && onGround() && distance <= STOMP_RADIUS - 0.5 + half && ahead > 0 && (around(foot(), STOMP_RADIUS).size() >= 2 || random.nextInt(5) == 0)) return STOMP;
        if (ahead < 0.6) return 0;
        if (distance <= CLAW_REACH + half && random.nextInt(2) == 0) return CLAW;
        return distance <= BITE_REACH + half ? BITE : 0;
    }
    /** Begins a physical attack, on the side his target (if any) is. */
    void startAttack(int kind, @Nullable LivingEntity target) {
        attackTicks = 0; struck.clear();
        entityData.set(ATTACK, kind != BITE && target != null && toTheRight(target) < 0 ? -kind : kind);
        getNavigation().stop();
        playSound(SoundEvents.RAVAGER_ROAR, 1.8F, kind == STOMP ? 0.5F : 0.65F); playSound(SoundEvents.DEEPSLATE_PLACE, 2, 0.5F);
    }
    private void tickAttack(ServerLevel server) {
        int kind = attack(), hit = ATTACK_HIT[kind];
        attackTicks++;
        LivingEntity target = getTarget();
        if (kind == TAIL) { if (target != null && attackTicks < hit - 4) turn(target.position(), 14, 180); setYHeadRot(yBodyRot); }
        else if (target != null && attackTicks < hit - 1) turnTo(target, 10);
        if (attackTicks == hit - 2) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.4F);
        switch (kind) {
            case BITE -> {
                if (attackTicks == hit) {
                    for (LivingEntity victim : before(BITE_REACH, 0.8)) wound(victim, 1, Vec3.ZERO, 0);
                    Vec3 jaws = onWorld("boca");
                    playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.5F); server.sendParticles(ParticleTypes.CRIT, jaws.x, jaws.y, jaws.z, 18, 0.5, 0.4, 0.5, 0.3);
                }
            }
            case CLAW -> {   // one hand and then the other
                if (attackTicks == hit || attackTicks == CLAW_SECOND) {
                    int hand = attackTicks == hit ? side() : -side();
                    struck.clear();
                    for (LivingEntity victim : before(CLAW_REACH, 0.3)) if (toTheRight(victim) * hand > -1.8 - victim.getBbWidth() / 2) wound(victim, 0.6F, BodyPart.offset(yBodyRot, -0.35 * hand, 0, 0.15), 0.1);
                    Vec3 claw = onWorld(hand > 0 ? "garra_d" : "garra_e");
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, claw.x, claw.y, claw.z, 3, 0.7, 0.4, 0.7, 0);
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 2, hand == side() ? 0.5F : 0.6F); playSound(SoundEvents.DEEPSLATE_BREAK, 1.5F, 0.7F);
                }
            }
            case TAIL -> { if (attackTicks >= hit - 1 && attackTicks <= hit + 3) sweepTail(server); }
            case STOMP -> {
                if (attackTicks == hit) {
                    Vec3 foot = foot();
                    for (LivingEntity victim : around(foot, STOMP_RADIUS)) wound(victim, 1, away(foot, victim).scale(0.8), 0.7);
                    stamp(server, foot, STOMP_RADIUS);
                }
            }
            default -> { }
        }
        if (attackTicks < ATTACK_LENGTH[kind]) return;
        entityData.set(ATTACK, 0);
        attackTicks = 0; attackCooldown = bloomed() ? 3 : 6;
        if (kind == TAIL) tailCooldown = 40;
        if (kind == STOMP) stompCooldown = 120;
    }
    /** This tick's stretch of the tail's way round behind him: whoever stands in it is hit, once each attack. */
    private void sweepTail(ServerLevel server) {
        Vec3 before = PATHS.at(acting(), "ponta", attackTicks - 1), now = PATHS.at(acting(), "ponta", attackTicks);
        double from = Math.atan2(before.x, -before.z), to = Math.atan2(now.x, -now.z);   // 0: straight behind
        for (LivingEntity victim : victims(TAIL_REACH, e -> flatDistance(e) <= TAIL_REACH + e.getBbWidth() / 2)) {
            double angle = Math.atan2(toTheRight(victim), -ahead(victim) * flatDistance(victim)), margin = 0.25 + (0.9 + victim.getBbWidth() / 2) / Math.max(2, flatDistance(victim));
            if (angle < Math.min(from, to) - margin || angle > Math.max(from, to) + margin || struck.contains(victim)) continue;
            wound(victim, 0.9F, away(position(), victim).add(BodyPart.offset(yBodyRot, side(), 0, 0)).normalize().scale(1.5), 0.45);
        }
        Vec3 end = local(now.x, now.y, now.z);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 2, 0.5, 0.4, 0.5, 0);
        dust(server, end, 8, 0.8);
    }
    private static Vec3 away(Vec3 from, Entity victim) {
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
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.MOSS_BLOCK.defaultBlockState() : ground), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, 0.15);
    }
    /** A foot or two fists coming down with all his weight: earth and dust thrown out in a ring. */
    private void stamp(ServerLevel server, Vec3 at, double radius) {
        Vec3 floor = new Vec3(at.x, getY(), at.z);
        dust(server, floor, 60, radius * 0.35);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * i / 12;
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + Math.cos(a) * 1.2, getY() + 0.2, at.z + Math.sin(a) * 1.2, 0, Math.cos(a), 0.05, Math.sin(a), 0.03 * radius);
            dust(server, floor.add(Math.cos(a) * radius * 0.7, 0, Math.sin(a) * radius * 0.7), 3, 0.3);
        }
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.7F);
    }
    @Override public boolean doHurtTarget(Entity target) {
        return target instanceof LivingEntity victim && BossTargeting.validVictim(this, victim) && victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    // --- Client: what the renderer needs to keep the feet where the ground is ---
    public int castStarted = -100, stageStarted = -100, attackStarted = -100, landStarted = -100;
    final BossFall fall = new BossFall();
    private static final float WALK_STRIDE = PATHS.stride("walk"), RUN_STRIDE = PATHS.stride("run");
    private float stride, strideO, gait, gaitO, pace, paceO, acting, actingO, falling, fallingO, petals = 1, petalsO = 1, growth = 1, growthO = 1;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float falling(float partial) { return Mth.lerp(partial, fallingO, falling); }
    /** How open the mane is: 0 shut, 1 as he usually wears it, 2 in full bloom. */
    public float petals(float partial) { return Mth.lerp(partial, petalsO, petals); }
    /** How much of his back plates has grown back, 0 to 1. */
    public float growth(float partial) { return Mth.lerp(partial, growthO, growth); }
    private void animateSteps() {
        strideO = stride; gaitO = gait; paceO = pace; actingO = acting; fallingO = falling; petalsO = petals; growthO = growth;
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo);
        boolean busy = acting() != null, grounded = onGround() || isNoGravity() || isInWater() || isInLava();
        if (moved > 3) moved = 0;
        fall.track(getY(), busy || grounded);
        if (fall.strikes(grounded && !busy)) landStarted = tickCount;
        acting = Mth.approach(acting, busy ? 1 : 0, busy ? 0.34F : 0.2F);
        falling = Mth.approach(falling, fall.seen() ? 1 : 0, 0.34F);
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.16F : 0.21F) ? 1 : 0, 0.2F);
        petals = Mth.approach(petals, bloomed() ? 2 : mane(), 0.05F);
        growth = isBare() ? 0 : Mth.approach(growth, 1, 0.025F);
        float before = stride;
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (grounded && !busy && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) {   // a foot comes down
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.5F, 0.5F, false);
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.DEEPSLATE_STEP, SoundSource.HOSTILE, 1.5F, 0.5F, false);
            BlockState ground = level().getBlockState(blockPosition().below());
            if (!ground.isAir()) for (int i = 0; i < 6; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(0.7), getY() + 0.1, getRandomZ(0.7), 0, 0.1, 0);
        }
    }
    @Override public void handleEntityEvent(byte id) { if (id == BossFall.EVENT) fall.announce(); else super.handleEntityEvent(id); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && cast() != 0) { castStarted = tickCount; stageStarted = tickCount; }
        if (STAGE.equals(key)) stageStarted = tickCount;
        if (ATTACK.equals(key) && attack() != 0) attackStarted = tickCount;
        if (CAST.equals(key) || STAGE.equals(key)) refreshDimensions();
    }
    private static Vec3 heart(LivingEntity target) { return target.position().add(0, target.getBbHeight() * 0.5, 0); }
    private void clientTick() {
        boolean aiming = cast() == EMERALD && castTicks() >= RAY_START - 12 && castTicks() < RAY_END_TICK; Vector3f aimed = entityData.get(RAY_AIM);
        ray.tick(aiming, aiming ? new Vec3(aimed.x, aimed.y, aimed.z) : null);
        animateSteps();
        Vec3 flower = onWorld("flor");
        if (!swimming() && random.nextInt(bloomed() ? 2 : 7) == 0) level().addParticle(random.nextBoolean() ? ParticleTypes.SPORE_BLOSSOM_AIR : ParticleTypes.CHERRY_LEAVES, flower.x + random.nextGaussian(), flower.y + random.nextGaussian() * 0.6, flower.z + random.nextGaussian(), 0, 0, 0);
        if (mane() == 2 && !isBurnt() && random.nextInt(4) == 0) level().addParticle(ParticleTypes.HAPPY_VILLAGER, flower.x + random.nextGaussian(), flower.y + random.nextGaussian(), flower.z + random.nextGaussian(), 0, 0, 0);
        if (isBurnt() && random.nextInt(2) == 0) level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, getRandomX(0.6), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.6), 0, 0.04, 0);
        if (cast() == EMERALD && castTicks() < RAY_START) {   // the light gathers in the gem
            Vec3 g = onWorld("gema").add(BodyPart.offset(yBodyRot, 0, 0, 0.4)), from = g.add(random.nextGaussian() * 1.6, random.nextGaussian() * 1.6, random.nextGaussian() * 1.6);
            level().addParticle(EMERALD_DUST, from.x, from.y, from.z, (g.x - from.x) * 0.1, (g.y - from.y) * 0.1, (g.z - from.z) * 0.1);
        }
        if (demandsSilence() && random.nextInt(3) == 0) level().addParticle(ParticleTypes.SCULK_CHARGE_POP, getRandomX(3), getY() + 0.2, getRandomZ(3), 0, 0.03, 0);
    }

    // --- Main loop ---
    @Override public void tick() {
        if (isChanneling()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, travelStart != null || swimming() ? 0 : getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (cast() == EMERGE) { tickEmergence(server); return; }
        if (cast() == 0) recoverIfStuck(server);
        tickState(server);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (tailCooldown > 0) tailCooldown--;
        if (stompCooldown > 0) stompCooldown--;
        if (bracing > 0) { bracing--; getNavigation().stop(); }
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(HUNTING, target != null);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        boolean landed = fall.lands(this, cast() != 0 || attack() != 0 || onGround() || isInWater() || isInLava());
        if (cast() != 0) { tickCast(server, target); return; }
        if (attack() != 0) { getNavigation().stop(); if (target != null && attack() != TAIL) getLookControl().setLookAt(target, 30, 30); tickAttack(server); return; }
        if (landed) { bracing = 14; stamp(server, position(), 3); }
        if (isNoAi()) return;
        if (!bloomed() && getHealth() < getMaxHealth() * 0.5F) { begin(BLOOM, 0); return; }
        if (target == null) return;
        breakthrough(server, target);
        if (attack() != 0 || bracing > 0 || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    /** What goes on whatever he is doing: healing, moss, the burn, the mane, the plates growing back and the silence he demanded. */
    private void tickState(ServerLevel server) {
        if (isInLava() || isOnFire()) scorch();
        if (burnt > 0 && --burnt == 0) entityData.set(BURNT, false);
        if (bare > 0 && --bare == 0) entityData.set(BARE, false);
        if (tickCount % 20 == 0) {
            boolean sun = basking();
            if (burnt == 0) heal(Config.LUSHFIEND.regeneration() * (sun ? 4 : 1));
            entityData.set(MANE, sun ? 2 : server.getMaxLocalRawBrightness(BlockPos.containing(getX(), getEyeY(), getZ())) <= 4 ? 0 : 1);
        }
        if (tickCount % 40 == 0 && burnt == 0 && !swimming()) proliferateMoss(server);
        if (silence > 0) tickSilence(server);
    }
    /** Fire chars his moss: for eight seconds he does not heal, nor does moss spread from him. */
    private void scorch() {
        if (burnt == 0) { playSound(SoundEvents.FIRECHARGE_USE, 2, 0.6F); playSound(UCDM.LUSHFIEND_HURT.get(), 2.5F, 0.8F); }
        burnt = BURN_TICKS; entityData.set(BURNT, true);
    }
    private void tickEmergence(ServerLevel server) {
        castTicks++;
        if (castTicks < 45) { dust(server, position(), 14, 1.6); server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1, getZ(), 6, 1.5, 1, 1.5, 0); }
        if (castTicks % 12 == 1 && castTicks < 45) playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.4F);
        if (castTicks == 40) playSound(UCDM.LUSHFIEND_AMBIENT.get(), 5, 0.7F);
        if (castTicks >= LENGTH[EMERGE]) { endCast(); globalCooldown = 30; }
    }
    /** Eight blocks of stone in a cave: whatever ends up inside him is crushed; if it cannot be, he is put on safe ground. */
    private void recoverIfStuck(ServerLevel server) {
        noPhysics = false; setNoGravity(false);
        if (!isInWall()) { buriedTicks = 0; return; }
        if (++buriedTicks == 10) clearBody(server, 200);
        if (buriedTicks < 30) return;
        buriedTicks = 0;
        Vec3 spot = BossMovement.nearbyLanding(server, this, position());
        if (spot != null) { teleportTo(spot.x, spot.y, spot.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
    }
    /** Breaks the blocks (never bedrock, nor those with something inside) his body fills where he stands. */
    private int clearBody(ServerLevel server, int most) { return crush(server, getBoundingBox().setMinY(getY() + 0.01).deflate(0.01, 0, 0.01), most); }
    private int crush(ServerLevel server, AABB box, int most) {
        int broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= most) break;
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            if (broken++ % 6 == 0) server.destroyBlock(pos, true, this); else server.removeBlock(pos, false);
        }
        return broken;
    }
    /** Walls and low ceilings between him and his prey do not stop him. */
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        boolean open = server.clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
        if (server.noCollision(this, getBoundingBox().expandTowards(direction.scale(1.2)).deflate(0.00001)) && (open || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 12;
        AABB cut = getBoundingBox().expandTowards(direction.scale(1.8)).inflate(0.3, 0, 0.3);
        if (target.getY() > getY() + 2) cut = cut.expandTowards(0, 2, 0);
        int broken = crush(server, cut.setMinY(Math.ceil(Math.min(getY(), Math.max(target.getY(), getY() - 1)) - 0.00001) + 0.01), 80);
        if (broken > 0) playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.5F);
        if (broken > 6 && attack() == 0 && attackCooldown == 0 && Math.hypot(getX() - xo, getZ() - zo) < 0.05) startAttack(CLAW, target);
    }

    // --- Choosing and running skills ---
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target), rise = target.getY() - getY();
        if (rise > 5 && ready(SWING) && random.nextFloat() < 0.7) { begin(SWING, 160); return; }
        if ((distance > 22 || !hasClearSight(target)) && ready(BURROW) && random.nextFloat() < 0.5) { begin(BURROW, 240); return; }
        if (random.nextFloat() > (bloomed() ? 0.75F : 0.55F)) return;
        List<int[]> can = new ArrayList<>();
        offer(can, HANDS, 220, distance <= 24); offer(can, CLAP, 260, distance <= 22); offer(can, VINES, 200, distance <= 15); offer(can, ROCKS, 260, distance >= 8 && distance <= 48);
        offer(can, SPORES, 320, distance <= 16); offer(can, EMERALD, 420, distance >= 6 && distance <= 34 && hasClearSight(target)); offer(can, PLATES, 440, distance <= 26 && bare == 0);
        offer(can, CARPET, 240, distance >= 5 && distance <= 24 && Math.abs(rise) < 3); offer(can, ROOTS, 360, distance <= 18 && target.onGround()); offer(can, GARDEN, 460, distance <= 24);
        offer(can, SILENCE, 700, distance <= 20 && silence == 0); offer(can, BURROW, 300, distance >= 10); offer(can, CALL, 900, !callable().isEmpty());
        if (can.isEmpty()) return;
        int[] pick = can.get(random.nextInt(can.size()));
        begin(pick[0], pick[1]);
    }
    private void offer(List<int[]> can, int ability, int cooldown, boolean suits) { if (suits && ready(ability)) can.add(new int[]{ability, bloomed() ? cooldown * 3 / 4 : cooldown}); }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    private boolean hasClearSight(LivingEntity target) { return level().clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); attackTicks = 0;
        entityData.set(STAGE, 0); entityData.set(CAST, ability); castTicks = 0; stageTicks = 0; cooldowns[ability] = cooldown; aim = null;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case BURROW -> { playSound(SoundEvents.WARDEN_DIG, 3, 0.6F); travelStart = position(); }
            case SPORES -> playSound(SoundEvents.SNIFFER_SCENTING, 3, 0.4F);
            case EMERALD -> { playSound(SoundEvents.BEACON_ACTIVATE, 3, 0.5F); if (getTarget() != null) entityData.set(RAY_AIM, heart(getTarget()).toVector3f()); }
            case ROCKS, HANDS, CLAP, GARDEN -> playSound(SoundEvents.RAVAGER_ROAR, 2, 0.55F);
            default -> { }
        }
    }
    private void setStage(int stage) { entityData.set(STAGE, stage); stageTicks = 0; }
    private void tickCast(ServerLevel server, @Nullable LivingEntity target) {
        castTicks++; stageTicks++;
        int ability = cast(), t = castTicks;
        if (ability == BURROW) { tickBurrow(server, target); return; }
        if (ability == SWING && (travelStart != null || stage() == SLAM)) { tickSwing(server); return; }
        if (ability == STUNNED) { if (t >= LENGTH[STUNNED]) endCast(); return; }
        if (ability == BLOOM) { tickBloom(server, t); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (ability != EMERALD || t < RAY_START || aim == null) turnTo(target, ability == EMERALD ? 10 : 12);
        else if (Math.hypot(aim.x - getX(), aim.z - getZ()) > 1.2) turn(aim, 6, 0);   // his body goes with the ray, so his neck never has to look behind him
        setYHeadRot(yBodyRot); getLookControl().setLookAt(target, 30, 30);
        switch (ability) {
            case HANDS -> { if (t == 15) summonHands(server, target); }
            case CLAP -> { if (t == ROCK_THROW - LushHandEntity.CLAP_HIT) clapHands(server, target); }
            case VINES -> { if (t == 6) summonVines(server, target, LushVineEntity.GRAB); if (t == 15) summonVines(server, target, LushVineEntity.PULL); }
            case SWING -> { if (t == SWING_START && !startSwing(server, target)) endCast(); }
            case CALL -> { if (t == 20) callOfNature(server, target); }
            case ROCKS -> { if (t == 8) dust(server, onWorld("mao_d"), 25, 0.8); if (t == ROCK_TEAR) tearRock(server); if (t == ROCK_THROW) throwRock(server, target); }
            case SILENCE -> { if (t == 12) demandSilence(server); }
            case SPORES -> { if (t == 20) release(server, target, false); if (t == 28) release(server, target, true); }
            case EMERALD -> tickRay(server, target, t);
            case PLATES -> { if (t == PLATE_VOLLEY) firePlates(server, target); if (t == PLATE_VOLLEY + LushGrowthEntity.FLIGHT + 2) tieFence(server); }
            case CARPET -> { if (t == 18) rollCarpet(server); }
            case ROOTS -> tickRoots(server, target, t);
            case GARDEN -> { if (t == 16) sowGarden(server, target.position(), 3 + random.nextInt(3) + (bloomed() ? 1 : 0)); }
            default -> { }
        }
        if (cast() == ability && ability != SWING && castTicks >= LENGTH[ability]) endCast();
    }
    /** Ends whatever he is doing, leaving nothing half done. */
    private void endCast() {
        if (cast() == EMERALD) EnergyBeams.stopSound(this);
        if (travelStart != null || swimming()) { noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
        travelStart = null; travelEnd = null;
        if (level() instanceof ServerLevel server) {
            if (swingVine != null && server.getEntity(swingVine) instanceof LushVineEntity vine) vine.discard();
            if (rock != null && server.getEntity(rock) instanceof LushRockEntity held && held.isHeld()) held.drop();
            if (root != null && server.getEntity(root) instanceof LushGrowthEntity grown) grown.wither();
        }
        swingVine = null; rock = null; root = null; plates.clear();
        entityData.set(CAST, 0); entityData.set(STAGE, 0); globalCooldown = bloomed() ? 14 : 24;
    }

    /** The ground under a point, or on top of what it is in. */
    static Vec3 ground(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + 0.5, point.z);
        for (int i = 0; i < 6 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos = pos.above();
        for (int i = 0; i < 10 && server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty(); i++) pos = pos.below();
        return new Vec3(point.x, pos.getY(), point.z);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius), e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 30 * 30));
        list.add(0, target); return list;
    }
    @Nullable LushGrowthEntity grow(ServerLevel server, int kind, Vec3 at, float yaw) {
        var growth = UCDM.LUSH_GROWTH.get().create(server); if (growth == null) return null;
        growth.moveTo(at.x, at.y, at.z, yaw, 0); growth.setup(this, kind);
        server.addFreshEntity(growth); return growth;
    }

    // --- Lush Hands ---
    void summonHands(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8);
        int count = 2 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            int action = i == 0 && victim.getBbHeight() <= 3 ? LushHandEntity.GRAB : random.nextBoolean() ? LushHandEntity.PUNCH : LushHandEntity.SMASH;
            double angle = random.nextDouble() * Math.PI * 2, distance = action == LushHandEntity.GRAB ? 1.2 : action == LushHandEntity.SMASH ? 4 : 3;
            spawnHand(server, ground(server, victim.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance)), victim, action, null);
        }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.WARDEN_DIG, 2, 0.6F);
    }
    LushHandEntity spawnHand(ServerLevel server, Vec3 base, LivingEntity target, int action, @Nullable Vec3 facing) {
        var hand = UCDM.LUSH_HAND.get().create(server); if (hand == null) return null;
        Vec3 toward = facing != null ? facing : target.position().subtract(base).multiply(1, 0, 1);
        float yaw = toward.lengthSqr() < 0.01 ? getYRot() : (float) Math.toDegrees(Math.atan2(toward.z, toward.x)) - 90;
        hand.moveTo(base.x, base.y, base.z, yaw, 0);
        hand.setup(this, target, action, skill(action == LushHandEntity.CLAP ? "palm" : action == LushHandEntity.SPROUT ? "silence_hand" : "lush_hands"), skill("hand_crush"));
        server.addFreshEntity(hand); return hand;
    }
    /** The Palm: two hands rise on either side of the target and clap together the moment his own do. */
    private void clapHands(ServerLevel server, LivingEntity target) {
        Vec3 side = target.position().subtract(position()).multiply(1, 0, 1); side = side.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : new Vec3(-side.z, 0, side.x).normalize();
        Vec3 middle = target.position().add(target.getDeltaMovement().multiply(4, 0, 4));
        for (int s : new int[]{-1, 1}) { Vec3 base = middle.add(side.scale(s * LushHandEntity.CLAP_APART)); spawnHand(server, new Vec3(base.x, ground(server, middle).y, base.z), target, LushHandEntity.CLAP, side.scale(-s)); }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.45F);
    }

    // --- Wild Vines ---
    /** Each crack of his arms brings vines out of the ground that lash as his hand comes down: the first may seize, the second drag. */
    void summonVines(ServerLevel server, LivingEntity target, int special) {
        var victims = victimsAround(server, target, 6);
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            double angle = i * Math.PI * 2 / count + random.nextDouble();
            Vec3 base = ground(server, victim.position().add(Math.cos(angle) * 2.6, 0, Math.sin(angle) * 2.6));
            var vine = UCDM.LUSH_VINE.get().create(server); if (vine == null) continue;
            vine.moveTo(base.x, base.y, base.z, 0, 0);
            vine.setup(this, victim, i == 0 ? special : LushVineEntity.WHIP, skill("wild_vine"), skill("vine_squeeze"), 4 + i * 2);
            server.addFreshEntity(vine);
        }
    }
    /** Vine swing: lash a vine onto the ceiling or the high ground near the target and swing up to it, landing with a stomp. */
    boolean startSwing(ServerLevel server, LivingEntity target) {
        Vec3 landing = null;
        for (Vec3 offset : new Vec3[]{new Vec3(3, 0, 0), new Vec3(-3, 0, 0), new Vec3(0, 0, 3), new Vec3(0, 0, -3), Vec3.ZERO}) {
            landing = BossMovement.nearbyLanding(server, this, target.position().add(offset)); if (landing != null && Math.abs(landing.y - target.getY()) < 4) break;
        }
        if (landing == null) return false;
        // From the ceiling, if there is one above the way over; otherwise from the ledge itself, which he hauls himself up to.
        Vec3 over = position().lerp(landing, 0.55); over = new Vec3(over.x, Math.max(getY(), landing.y) + getBbHeight() + 1, over.z);
        var hit = server.clip(new ClipContext(over, over.add(0, 24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean ceiling = hit.getType() != HitResult.Type.MISS && !hit.isInside(); Vec3 anchor = ceiling ? hit.getLocation() : landing;
        var vine = UCDM.LUSH_VINE.get().create(server);
        if (vine != null) { vine.moveTo(anchor.x, anchor.y, anchor.z, 0, 0); vine.setup(this, this, LushVineEntity.SWING, 0, 0, 0); server.addFreshEntity(vine); swingVine = vine.getUUID(); }
        playSound(UCDM.LUSHFIEND_WHIP.get(), 3, 0.8F);
        travelStart = position(); travelEnd = landing; travelHeight = ceiling ? 2 : 3.5;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        return true;
    }
    private void tickSwing(ServerLevel server) {
        setDeltaMovement(Vec3.ZERO);
        if (stage() == HANG) {   // an arc under the vine
            double fraction = Math.min(1, (stageTicks - SWING_START) / (double) SWING_TICKS);
            turn(travelEnd, 12, 0); setYHeadRot(yBodyRot);
            setPos(travelStart.lerp(travelEnd, fraction).add(0, Math.sin(Math.PI * fraction) * travelHeight, 0)); hurtMarked = true;
            if (fraction < 1) return;
            noPhysics = false; setNoGravity(false); fallDistance = 0; travelStart = null;
            if (swingVine != null && server.getEntity(swingVine) instanceof LushVineEntity vine) vine.discard();
            clearBody(server, 200); setStage(SLAM);
            return;
        }
        if (stageTicks == SLAM_HIT) {
            for (LivingEntity victim : around(position(), SLAM_RADIUS)) strike(victim, skill("swing_slam"), away(position(), victim).scale(1.1), 0.7);
            stamp(server, local(0, 0, 2), SLAM_RADIUS);
        }
        if (stageTicks >= SLAM_TICKS) endCast();
    }

    // --- Dangerous Burrow ---
    /** He dives into the ground, swims under it with only his plates showing, and bursts out under his prey with an uppercut. */
    private void tickBurrow(ServerLevel server, @Nullable LivingEntity target) {
        setDeltaMovement(Vec3.ZERO);
        if (stage() == DIVE) {
            if (target != null) { turnTo(target, 12); setYHeadRot(yBodyRot); }
            dust(server, position(), 12, 1.4);
            if (stageTicks >= DIVE_TICKS) { noPhysics = true; setNoGravity(true); setStage(SWIM); }
            return;
        }
        if (stage() == SWIM) {
            Vec3 to = target == null ? position() : target.position();
            double left = Math.hypot(to.x - getX(), to.z - getZ());
            turn(to, 9, 0); setYHeadRot(yBodyRot);
            Vec3 step = BodyPart.offset(yBodyRot, 0, 0, Math.min(SWIM_SPEED, left)), next = ground(server, position().add(step));
            setPos(next.x, Mth.approach((float) getY(), (float) next.y, 0.8F), next.z); hurtMarked = true;
            dust(server, position(), 8, 0.9); dust(server, local(0, 0, 2.3), 6, 0.5);
            if (stageTicks % 8 == 1) playSound(SoundEvents.ROOTED_DIRT_BREAK, 2.5F, 0.5F);
            for (LivingEntity victim : around(local(0, 0, 2), 1.6)) if (stageTicks % 10 == 0) strike(victim, skill("fin"), away(position(), victim).scale(0.7), 0.3);
            if (target != null && left > 2.2 && stageTicks < SWIM_TICKS) return;
            setPos(ground(server, position()));
            setStage(UPPERCUT); noPhysics = false; setNoGravity(false); fallDistance = 0; travelStart = null;
            clearBody(server, 200); struck.clear();
            playSound(SoundEvents.WARDEN_EMERGE, 3, 1.3F);
            return;
        }
        if (stageTicks == UPPERCUT_HIT - 2) { stamp(server, position(), 3); crush(server, new AABB(getX() - 1.5, getY() + 6, getZ() - 1.5, getX() + 1.5, getY() + 9, getZ() + 1.5), 60); }
        if (stageTicks == UPPERCUT_HIT) {
            for (LivingEntity victim : around(local(0, 0, 1.2), 4)) strike(victim, skill("burrow_uppercut"), away(position(), victim).scale(0.35), 1.25);
            playSound(SoundEvents.PLAYER_ATTACK_STRONG, 3, 0.4F); playSound(UCDM.LUSHFIEND_AMBIENT.get(), 3, 1.1F);
        }
        if (stageTicks == 16) stamp(server, position(), 3);
        if (stageTicks >= UPPERCUT_TICKS) endCast();
    }

    // --- Call of Monstrous Nature ---
    private List<Mob> callable() {
        return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(CALL_RADIUS), mob -> mob != this && mob.isAlive() && BossCategory.of(mob) == null
                && mob.getHealth() < getHealth() && mob.distanceToSqr(this) <= CALL_RADIUS * CALL_RADIUS && mob != getTarget());
    }
    /** A flower of his grows on the head of each creature he calls: while it is there, they are his. */
    void callOfNature(ServerLevel server, LivingEntity target) {
        for (Mob mob : callable()) {
            if (!LushfiendCall.controlled(mob)) { LushGrowthEntity bud = grow(server, LushGrowthEntity.BUD, mob.position().add(0, mob.getBbHeight(), 0), mob.yBodyRot); if (bud != null) bud.sit(mob); }
            LushfiendCall.command(mob, this, target, CALL_DURATION);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), 6, 0.3, 0.3, 0.3, 0);
        }
        playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 3, 0.5F); playSound(SoundEvents.RAVAGER_ROAR, 3, 0.7F);
    }

    // --- Rock Throw ---
    /** Where the piece of terrain is while he holds it: on both palms. */
    public Vec3 rockHold(float partial, float size) {
        return pointAt("mao_e", partial).lerp(pointAt("mao_d", partial), 0.5).add(0, size * 0.55, 0);
    }
    /** Tears out a real chunk of the ground before him. */
    void tearRock(ServerLevel server) {
        var torn = UCDM.LUSH_ROCK.get().create(server); if (torn == null) return;
        Vec3 center = local(0, -1.2, 3.4); BlockPos middle = BlockPos.containing(center); List<BlockState> taken = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -2, -3), middle.offset(3, 2, 3))) {
            if (pos.distToCenterSqr(center) > 2.7 * 2.7 || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null || state.getCollisionShape(server, pos).isEmpty()) continue;
            taken.add(state); server.removeBlock(pos, false);
        }
        torn.hold(this, taken, skill("rock_throw"), skill("rock_shrapnel"));
        server.addFreshEntity(torn); rock = torn.getUUID();
        dust(server, local(0, 0, 3.4), 60, 1.6);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.45F); playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.4F);
    }
    private void throwRock(ServerLevel server, LivingEntity target) {
        if (rock != null && server.getEntity(rock) instanceof LushRockEntity held) held.launch(target.position().add(target.getDeltaMovement().multiply(8, 0, 8)));
        rock = null;
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.6F);
    }

    // --- Silence! ---
    private void demandSilence(ServerLevel server) {
        silence = SILENCE_TICKS; entityData.set(SILENT, true); heights.clear(); scolded.clear();
        playSound(SoundEvents.WARDEN_ROAR, 4, 0.7F); playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 2, 0.5F);
        server.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getEyeY(), getZ(), 1, 0, 0, 0, 0);
    }
    /** Whoever runs, jumps, digs or strikes while he wants silence is found by a hand from below; crouching makes no noise. */
    private void tickSilence(ServerLevel server) {
        silence--;
        if (silence == 0) { entityData.set(SILENT, false); heights.clear(); return; }
        if (silence % 20 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 0.6F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SILENCE_RADIUS), e -> BossTargeting.validVictim(this, e))) {
            if (victim instanceof ServerPlayer player && silence % 10 == 0)
                player.displayClientMessage(Component.translatable("message.ucdm.lushfiend.silence", (silence + 19) / 20).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
            Double last = heights.put(victim.getUUID(), victim.getY());
            if (!noisy(victim, last == null ? 0 : victim.getY() - last) || scolded.getOrDefault(victim.getUUID(), 0) > tickCount) continue;
            scolded.put(victim.getUUID(), tickCount + 24);
            spawnHand(server, ground(server, victim.position()), victim, LushHandEntity.SPROUT, null);
            if (bloomed()) cloud(server, victim.position().add(0, 0.5, 0), Vec3.ZERO, true, 2.2F, 70);   // in full bloom the hand bursts out with spores
        }
    }
    private static boolean noisy(LivingEntity victim, double rise) {
        if (victim.swinging) return true;
        if (victim.isCrouching() || victim.isPassenger()) return false;
        if (rise > 0.2 && !victim.onGround()) return true;
        return victim instanceof net.minecraft.world.entity.player.Player ? victim.isSprinting() : Math.hypot(victim.getX() - victim.xo, victim.getZ() - victim.zo) > 0.17;
    }

    // --- Mane Spores ---
    private void release(ServerLevel server, LivingEntity target, boolean poison) {
        Vec3 flower = onWorld("flor"), way = target.position().add(0, 0.8, 0).subtract(flower), aside = new Vec3(-way.z, 0, way.x).normalize().scale(poison ? 2 : -2);
        cloud(server, flower, way.add(aside).scale(1 / 24.0), poison, 4.2F, 160);
        server.sendParticles(poison ? VENOM : PINK, flower.x, flower.y, flower.z, 60, 1, 0.8, 1, 0.1);
        playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 3, poison ? 0.5F : 0.7F);
    }
    private void cloud(ServerLevel server, Vec3 at, Vec3 drift, boolean poison, float radius, int life) {
        var spores = UCDM.LUSH_SPORES.get().create(server); if (spores == null) return;
        spores.moveTo(at.x, at.y, at.z, 0, 0); spores.setup(this, poison, drift, radius, life, skill("spores")); server.addFreshEntity(spores);
    }

    // --- Emerald Heart ---
    /** The plates light up from tail to nape, the ribs open, and the light of the gem leaves his mouth; stone spikes grow where it touches. */
    private void tickRay(ServerLevel server, LivingEntity target, int t) {
        if (t < RAY_START && t % 5 == 0) playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.5F + t * 0.02F);
        Vec3 heart = heart(target), mouth = onWorld("boca");
        if (t < RAY_START - 6 || aim == null) aim = heart;
        else if (t >= RAY_START) { Vec3 to = heart.subtract(aim); aim = to.length() <= 0.42 ? heart : aim.add(to.normalize().scale(0.42)); }
        Vec3 way = aim.subtract(mouth).normalize(), far = mouth.add(way.scale(RAY_RANGE));
        var hit = server.clip(new ClipContext(mouth, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
        entityData.set(RAY_AIM, aim.toVector3f());
        if (t == RAY_START) { EnergyBeams.startSound(this, 0.8F); playSound(UCDM.LUSHFIEND_AMBIENT.get(), 4, 0.9F); }
        if (t == RAY_END_TICK) EnergyBeams.stopSound(this);
        if (t < RAY_START || t >= RAY_END_TICK) return;
        if (t % 5 == 0) for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, end).inflate(1), e -> BossTargeting.validVictim(this, e)))
            if (victim.getBoundingBox().inflate(0.7).contains(mouth) || victim.getBoundingBox().inflate(0.7).clip(mouth, end).isPresent()) EnergyBeams.hit(this, victim, mouth, skill("emerald_ray"), 0);
        server.sendParticles(EMERALD_DUST, end.x, end.y, end.z, 6, 0.3, 0.3, 0.3, 0.1); server.sendParticles(ParticleTypes.HAPPY_VILLAGER, end.x, end.y, end.z, 2, 0.4, 0.4, 0.4, 0);
        if (t % 4 == 0 && hit.getType() != HitResult.Type.MISS) {
            Vec3 floor = ground(server, end.subtract(way.scale(0.3)));
            if (Math.abs(floor.y - end.y) < 4 && server.getEntitiesOfClass(LushGrowthEntity.class, AABB.ofSize(floor, 1.8, 3, 1.8), g -> g.kind() == LushGrowthEntity.SPIKE).size() < 2) grow(server, LushGrowthEntity.SPIKE, floor, random.nextFloat() * 360);
        }
    }
    /** A blow to the open chest: the ray dies out and he falls to his knees. */
    private boolean hurtGem(DamageSource source, float amount) {
        if (level().isClientSide) return hurt(source, amount);
        boolean open = gemExposed(), hit = hurt(source, amount * (open ? 1.5F : 1));
        if (hit && open && isAlive() && source.getEntity() != null) stagger((ServerLevel) level());
        return hit;
    }
    void stagger(ServerLevel server) {
        Vec3 g = onWorld("gema");
        endCast(); begin(STUNNED, 0);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.EMERALD_BLOCK.defaultBlockState()), g.x, g.y, g.z, 50, 0.4, 0.4, 0.4, 0.2); server.sendParticles(ParticleTypes.FLASH, g.x, g.y, g.z, 1, 0, 0, 0, 0);
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 4, 0.5F); playSound(SoundEvents.GLASS_BREAK, 3, 0.5F); playSound(UCDM.LUSHFIEND_HURT.get(), 4, 0.7F);
    }

    // --- Rain of Plates ---
    private void firePlates(ServerLevel server, LivingEntity target) {
        bare = BARE_TICKS; entityData.set(BARE, true); plates.clear();
        Vec3 from = onWorld("dorso").add(0, 1, 0);
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < PLATE_COUNT; i++) {
            double a = turn + i * Math.PI * 2 / PLATE_COUNT;
            Vec3 at = ground(server, target.position().add(Math.cos(a) * 4.2, 0, Math.sin(a) * 4.2));
            LushGrowthEntity plate = grow(server, LushGrowthEntity.PLATE, at, (float) Math.toDegrees(a));
            if (plate != null) { plate.flyFrom(from); plates.add(plate); }
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 4, 0.5F); playSound(SoundEvents.DEEPSLATE_BREAK, 3, 0.6F);
    }
    /** Vines run from plate to plate, closing the ring. */
    private void tieFence(ServerLevel server) {
        for (int i = 0; i < plates.size(); i++) {
            LushGrowthEntity a = plates.get(i), b = plates.get((i + 1) % plates.size());
            if (!a.isAlive() || !b.isAlive() || Math.abs(a.getY() - b.getY()) > 2.5) continue;
            Vec3 middle = a.position().lerp(b.position(), 0.5), along = b.position().subtract(a.position());
            LushGrowthEntity fence = grow(server, LushGrowthEntity.FENCE, middle, (float) Math.toDegrees(Math.atan2(along.z, along.x)));
            if (fence != null) fence.tie(a, b);
        }
        playSound(UCDM.LUSHFIEND_WHIP.get(), 3, 0.7F);
    }

    // --- Living Carpet ---
    private void rollCarpet(ServerLevel server) {
        Vec3 from = ground(server, local(0, 0.5, 2.6));
        var wave = UCDM.LUSH_WAVE.get().create(server);
        if (wave != null) { wave.moveTo(from.x, from.y, from.z, yBodyRot, 0); wave.setup(this, skill("living_carpet"), bloomed()); server.addFreshEntity(wave); }
        stamp(server, from, 3);
    }

    // --- Leeching Roots ---
    /** Roots close on the target and carry its life to him; cut, they let go and he stops. */
    private void tickRoots(ServerLevel server, LivingEntity target, int t) {
        if (t == ROOT_GRIP) {
            dust(server, onWorld("mao_d"), 30, 0.8); playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.WARDEN_DIG, 2, 0.8F);
            Vec3 at = ground(server, target.position());
            if (target.getY() - at.y < 1.6 && distanceTo(target) < 26 && BossTargeting.validVictim(this, target)) {
                LushGrowthEntity grown = grow(server, LushGrowthEntity.ROOT, at, random.nextFloat() * 360);
                if (grown != null) { grown.sit(target); root = grown.getUUID(); }
            }
            return;
        }
        if (t < ROOT_GRIP) return;
        if (root == null || !(server.getEntity(root) instanceof LushGrowthEntity grown) || !grown.holding()) { root = null; if (t > ROOT_GRIP + 1) endCast(); return; }
        if (t == ROOT_END) { grown.wither(); root = null; return; }
        if (t % 10 == 0) {
            float before = target.getHealth();
            strike(target, skill("root_drain"), Vec3.ZERO, 0);
            if (burnt == 0) heal(Math.max(0, before - target.getHealth()) * skill("root_heal_percent") / 100);
            playSound(SoundEvents.HONEY_DRINK, 2.5F, 0.5F);
        }
        Vec3 from = target.position().add(0, 0.3, 0), to = onWorld("mao_d");   // the life runs along the ground to his hand
        for (int i = 0; i < 3; i++) { Vec3 at = from.lerp(to, ((t * 0.06 + i / 3.0) % 1)); server.sendParticles(i == 0 ? ParticleTypes.DAMAGE_INDICATOR : EMERALD_DUST, at.x, at.y + 0.2, at.z, 1, 0.08, 0.05, 0.08, 0); }
    }
    /** The roots were cut. */
    void rootCut() { if (cast() == ROOTS) { root = null; endCast(); playSound(UCDM.LUSHFIEND_HURT.get(), 3, 0.9F); } }

    // --- Carnivorous Garden ---
    void sowGarden(ServerLevel server, Vec3 around, int count) {
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = turn + i * Math.PI * 2 / count, distance = 3 + random.nextDouble() * 2.5;
            Vec3 at = ground(server, around.add(Math.cos(a) * distance, 0, Math.sin(a) * distance));
            if (Math.abs(at.y - around.y) < 6) grow(server, LushGrowthEntity.PLANT, at, random.nextFloat() * 360);
        }
        playSound(SoundEvents.BONE_MEAL_USE, 4, 0.5F); playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.7F);
    }

    // --- Second phase ---
    private void tickBloom(ServerLevel server, int t) {
        if (t == 4) playSound(SoundEvents.WARDEN_AGITATED, 4, 0.5F);
        if (t == 26) {
            entityData.set(BLOOMED, true); burnt = 0; entityData.set(BURNT, false);
            Vec3 f = onWorld("flor");
            server.sendParticles(ParticleTypes.CHERRY_LEAVES, f.x, f.y, f.z, 160, 2, 1.5, 2, 0.3); server.sendParticles(PINK, f.x, f.y, f.z, 120, 2.5, 1.5, 2.5, 0.4); server.sendParticles(ParticleTypes.FLASH, f.x, f.y, f.z, 1, 0, 0, 0, 0);
            for (LivingEntity victim : around(position(), 7)) { Vec3 out = away(position(), victim); victim.push(out.x * 1.3, 0.5, out.z * 1.3); victim.hurtMarked = true; }
            playSound(UCDM.LUSHFIEND_AMBIENT.get(), 5, 0.6F); playSound(SoundEvents.CHERRY_LEAVES_BREAK, 4, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6F);
        }
        if (t >= LENGTH[BLOOM]) endCast();
    }

    // --- Moss Proliferation ---
    /** Every two seconds a few blocks around him turn mossy, and moss and grass sprout lush plants and flowers. */
    void proliferateMoss(ServerLevel server) {
        if (!Config.LUSHFIEND.passive("moss_proliferation")) return;
        for (int i = 0; i < 10; i++) {
            BlockPos pos = blockPosition().offset(random.nextInt(21) - 10, random.nextInt(9) - 4, random.nextInt(21) - 10);
            if (!server.hasChunkAt(pos) || server.getBlockEntity(pos) != null) continue;
            BlockState state = server.getBlockState(pos), mossy = mossyVersion(state);
            if (mossy != null && exposed(server, pos)) { server.setBlockAndUpdate(pos, mossy); continue; }
            BlockPos above = pos.above();
            if ((state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.GRASS_BLOCK)) && server.getBlockState(above).isAir() && random.nextFloat() < 0.4) {
                BlockState plant = plant();
                // Solid plants (azaleas) never sprout inside or right next to a creature.
                boolean solid = !plant.getCollisionShape(server, above).isEmpty();
                if (plant.canSurvive(server, above) && (!solid || server.getEntitiesOfClass(LivingEntity.class, new AABB(above).inflate(1.5)).isEmpty())) server.setBlockAndUpdate(above, plant);
            }
        }
    }
    private static boolean exposed(ServerLevel server, BlockPos pos) {
        for (Direction direction : Direction.values()) if (server.getBlockState(pos.relative(direction)).isAir()) return true;
        return false;
    }
    @Nullable static BlockState mossyVersion(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.COBBLESTONE) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (block == Blocks.STONE_BRICKS) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (block == Blocks.STONE || block == Blocks.DEEPSLATE || block == Blocks.COBBLED_DEEPSLATE || block == Blocks.GRANITE || block == Blocks.DIORITE
                || block == Blocks.ANDESITE || block == Blocks.TUFF || block == Blocks.CALCITE || block == Blocks.DIRT || block == Blocks.COARSE_DIRT
                || block == Blocks.GRAVEL || block == Blocks.CLAY) return Blocks.MOSS_BLOCK.defaultBlockState();
        return null;
    }
    private BlockState plant() {
        int roll = random.nextInt(100);
        if (roll < 25) return Blocks.MOSS_CARPET.defaultBlockState();
        if (roll < 35) return Blocks.AZALEA.defaultBlockState();
        if (roll < 45) return Blocks.FLOWERING_AZALEA.defaultBlockState();
        if (roll < 60) return Blocks.PINK_PETALS.defaultBlockState().setValue(PinkPetalsBlock.AMOUNT, 1 + random.nextInt(4)).setValue(PinkPetalsBlock.FACING, Direction.from2DDataValue(random.nextInt(4)));
        if (roll < 70) return Blocks.SHORT_GRASS.defaultBlockState();
        Block[] flowers = {Blocks.ALLIUM, Blocks.PINK_TULIP, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY};
        return flowers[random.nextInt(flowers.length)].defaultBlockState();
    }

    // --- Damage and passives ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (cast() == EMERGE) return false;
        Entity direct = source.getDirectEntity();
        if (source.is(DamageTypeTags.IS_FIRE) && !level().isClientSide) scorch();
        if (source.is(DamageTypes.IN_WALL) && cast() != 0) return false;
        if (Config.LUSHFIEND.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.getEntity() instanceof LushfiendEntity
                || direct instanceof LushRockEntity || direct instanceof LushHandEntity || direct instanceof LushVineEntity || direct instanceof LushGrowthEntity || direct instanceof LushWaveEntity)) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean isPickable() { return !swimming() && super.isPickable(); }   // only his plates are within reach under the earth
    @Override public boolean isPushable() { return false; }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.LUSHFIEND.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.LUSHFIEND.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { }   // nothing that grows holds him back
    @Override protected SoundEvent getAmbientSound() { return UCDM.LUSHFIEND_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.LUSHFIEND_HURT.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // his steps sound when the feet come down
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "lushfiend"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void die(DamageSource source) { if (!level().isClientSide && cast() != 0) endCast(); entityData.set(ATTACK, 0); entityData.set(SILENT, false); super.die(source); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (reason.shouldDestroy() && cast() != 0 && !level().isClientSide) endCast(); bossBar.removeAllPlayers(); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown); tag.putBoolean("Bloomed", bloomed()); tag.putInt("Burnt", burnt); tag.putInt("Bare", bare);
        if (cast() == EMERGE) tag.putInt("Emerging", castTicks);
        if (travelStart != null) {   // saved mid-burrow or mid-swing: remember the ground he left or was to land on, not the tunnel
            Vec3 safe = travelEnd != null && stageTicks > 20 ? travelEnd : travelStart;
            tag.putDouble("TravelSafeX", safe.x); tag.putDouble("TravelSafeY", safe.y); tag.putDouble("TravelSafeZ", safe.z);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); entityData.set(BLOOMED, tag.getBoolean("Bloomed"));
        burnt = tag.getInt("Burnt"); entityData.set(BURNT, burnt > 0); bare = tag.getInt("Bare"); entityData.set(BARE, bare > 0);
        if (tag.contains("Emerging")) { entityData.set(CAST, EMERGE); castTicks = tag.getInt("Emerging"); }
        if (tag.contains("TravelSafeX")) setPos(tag.getDouble("TravelSafeX"), tag.getDouble("TravelSafeY"), tag.getDouble("TravelSafeZ"));
        noPhysics = false; setNoGravity(false);
    }
}
