package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.ChromaticBeamPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.LightMarkPayload;
import net.megonha.ucdm.network.MonochromeWorldPayload;
import net.megonha.ucdm.network.PrismBeamPayload;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Monochromatic, a serpent of light some fifty-five blocks long at 3x: he slithers over the ground with his chest reared, and flies
 * stretched out to prey that is far or high; whatever he does, his body lies where his chest passed ({@link SerpentTrail}). His blows and skills happen at the moment of the model's own
 * animations (Recursos/monochromatic/animacoes.py): the hitboxes follow the body and the beams leave from his hands ({@link ModelPaths}).
 */
public class MonochromaticEntity extends Monster implements Releases.Caster {
    public static final float SCALE = 3;
    /** Death: arches, goes limp from head to tail and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.MONOCHROMATIC, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.MONOCHROMATIC_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHIELD = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.BOOLEAN);
    /** The crown: resting, lit in the final phase, or broken. */
    private static final EntityDataAccessor<Integer> CROWN_STATE = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.INT);
    /** Whether his belly is on the ground, where he slithers, or he is in the air. */
    private static final EntityDataAccessor<Boolean> GROUND = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int CROWN_RESTING = 0, CROWN_LIT = 1, CROWN_BROKEN = 2;
    static final int CHROMATIC = 1, SOLAR_BURST = 2, LIGHT_SPEED = 3, TELEPORT = 4, THERMAL_SHIELD = 5, STAR_METEOR = 6, GLARE = 7,
            BITE = 8, CROWN = 9, WHIP = 10, EMERGENCE = 11, PRISM = 12, GRACE = 13, WORLD = 14, NOON = 15, DAZED = 16;
    /** Each one's animation and how many ticks it lasts; the blows land at BITE_HIT, CROWN_HIT and WHIP_HIT. */
    private static final String[] ANIMATIONS = {null, "raio", "sol", "luz", "salto", "escudo", "meteoro", "olhar", "bote", "coroada", "rabada", "despertar", "prisma", "graca", "mundo", "meiodia", "tonto"};
    private static final int[] DURATIONS = {0, 110, 54, 90, 22, 38, 96, 36, 22, 24, 40, 90, 132, 66, 52, 84, 102};
    /** What each one asks of his body behind the chest: nothing, it goes on as it was; a gesture along his path; or to leave the path. */
    private static final int[] TAIL = {0, 1, 1, 1, 2, 1, 1, 0, 0, 0, 2, 2, 1, 1, 1, 1, 1};
    static final int BITE_HIT = 9, CROWN_HIT = 10, WHIP_HIT = 21;
    /** Blocks a tick. He flies to prey farther than FLY_BEYOND, or higher or lower than TOO_HIGH, and lands again once it is within LAND_WITHIN. */
    static final double CRAWL = 0.42, FLIGHT = 0.75, FLY_BEYOND = 30, LAND_WITHIN = 22, TOO_HIGH = 7;
    private static final double WHIP_RADIUS = 13;
    /** The Solar Explosion's reach, in blocks: small enough for the server to clear it without stopping. */
    public static final int BURST_RADIUS = 12;
    /** His rays go where his prey was this many ticks ago: whoever keeps moving is never under them. */
    public static final int RAY_LAG = 15;
    /** Light Speed: three charges, each one shown for DASH_SHOWN ticks before he flies it in DASH_FLIGHT, through whatever is in the way. */
    static final int DASHES = 3, DASH = 26, DASH_SHOWN = 12, DASH_FLIGHT = 8;
    /** The Stellar Meteor is marked on the ground at METEOR_MARK and thrown at METEOR_THROW; it lands METEOR_WARNING after the mark. */
    static final int METEOR_MARK = 45, METEOR_THROW = 80, METEOR_WARNING = 60;
    static final int PRISM_START = 40, PRISM_END = 120, MIRRORS = 3;
    static final int WORLD_FADES = 24, WORLD_TICKS = 400, COLOURS = 7;
    static final int NOON_LIT = 60, SPEAR_FALL = 30, SPEAR_GAP = 12;
    private static final double SPEAR_RADIUS = 2;
    /** A blow of at least this much of his life stops the Solar Regeneration for REGENERATION_PAUSE ticks. */
    private static final double STRONG_BLOW = 0.01;
    private static final int REGENERATION_PAUSE = 60;
    private static final ModelPaths PATHS = new ModelPaths("monochromatic");
    /** Blocks from the chest's middle to the first joint behind it, and from each joint to the next: there are BODY of them. */
    public static final double CHEST = 5 * SCALE / 16, SEGMENT = 10 * SCALE / 16;
    public static final int BODY = 24;
    private static final double CHEST_HEIGHT = 23 * SCALE / 16;
    /** The hitboxes along him: the point of the model each follows, and which piece of the body it is (0: ahead of the chest). */
    private record Piece(String point, int segment, float width, float height) { }
    private static final Piece[] PIECES = {new Piece("cabeca", 0, 2.6F, 2.2F), new Piece("pescoco2", 0, 2, 2), new Piece("pescoco4", 0, 2, 2), new Piece("corpo3", 3, 2, 2), new Piece("corpo6", 6, 2, 2),
            new Piece("corpo9", 9, 2, 2), new Piece("corpo12", 12, 2, 2), new Piece("corpo15", 15, 1.8F, 1.8F), new Piece("corpo18", 18, 1.5F, 1.5F), new Piece("corpo21", 21, 1.2F, 1.2F), new Piece("corpo24", 24, 0.9F, 0.9F), new Piece("coroa", 0, 2.6F, 2.2F)};
    private final BodyPart[] parts = new BodyPart[PIECES.length];
    private final SerpentTrail trail = new SerpentTrail(CHEST + SEGMENT * (BODY + 1));
    /** What the model shows: the last animation, for how many ticks, and how much of it; how much he flies, and the flight wave's turns. */
    private int shown, shownTicks;
    private float acting, actingO, tail, tailO, loose, looseO, pace, paceO, air, airO, stride, strideO, crawled, crawledO, climb, climbO, bank, bankO, lift, liftO;
    private boolean overFloor;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final ArrayDeque<BlockPos> destruction = new ArrayDeque<>();
    private final int[] cooldowns = new int[ANIMATIONS.length];
    private int castTicks, globalCooldown = 60, shieldTicks, glareTicks, sunlightTicks, meleeCooldown, blockedTicks;
    private boolean struck;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progressDistance = Double.NaN;
    /** Where his prey's eyes were on the last RAY_LAG ticks, oldest first. */
    private final ArrayDeque<Vec3> trailOfPrey = new ArrayDeque<>();
    private int preyId = -1;
    /** How he flies: his speed now, the way round what is before him, which side he took and until when he keeps to it; and how he slithers. */
    private Vec3 drift = Vec3.ZERO, course;
    private int steerAt, side = 1, landAfter, held, offGround, outOfReach;
    private boolean soaring;
    private double crawl, falling;
    private Vec3 teleportSpot, meteorSpot;
    /** The charge he is on: where it starts, where it bends to run level (past his prey), where it ends, and how far along it he is. */
    private Vec3 dashFrom, dashBend, dashTo;
    private double dashed;
    private final HashSet<Integer> rammed = new HashSet<>();
    private final LightMirrorEntity[] mirrors = new LightMirrorEntity[MIRRORS];
    int worldTicks;
    private int echoTicks, regenerationPause, shadeTicks, skyTicks;
    private boolean graced;
    private float crownHealth;
    private long skyGoal;
    /** How many of the seven colours each player has given back to their world, and when they gave the last one. */
    private final Map<UUID, int[]> colourless = new HashMap<>();
    private record Spear(Vec3 at, long lands) { }
    private final ArrayDeque<Spear> spears = new ArrayDeque<>();

    public MonochromaticEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setNoGravity(true); setPersistenceRequired(); xpReward = 4000;
        Config.initialize(this);
        for (int i = 0; i < parts.length; i++) parts[i] = PIECES[i].point.equals("coroa") ? new Crown(PIECES[i].width, PIECES[i].height) : new BodyPart(this, PIECES[i].width, PIECES[i].height);
        crownHealth = Config.MONOCHROMATIC.skill("crown_health");
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) if (parts[i] != null) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    /** His eyes are far above his chest: the ceiling over it is not something he chokes in. */
    @Override public boolean isInWall() { return false; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 13000).add(Attributes.ATTACK_DAMAGE, 1100)
                .add(Attributes.ARMOR, 80).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2.6);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(SHIELD, false); builder.define(CROWN_STATE, CROWN_RESTING); builder.define(GROUND, false); }
    @Override protected void registerGoals() { }
    @Override public int cast() { return entityData.get(CAST); }
    public boolean isCastingBeam() { return entityData.get(CAST) == CHROMATIC; }
    public boolean isShielded() { return entityData.get(SHIELD); }
    public boolean isConjuringPrism() { return entityData.get(CAST) == PRISM; }
    public boolean isDazed() { return entityData.get(CAST) == DAZED; }
    public boolean isEmerging() { return entityData.get(CAST) == EMERGENCE; }
    public boolean isGrounded() { return entityData.get(GROUND); }
    public int crown() { return entityData.get(CROWN_STATE); }
    /** Dust of the rainbow: {@code hue} from 0 to 1. */
    static DustParticleOptions dust(float hue, float size) {
        int rgb = Mth.hsvToRgb(Mth.positiveModulo(hue, 1), 0.9F, 1);
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), size);
    }
    /** The tip of that hand's middle claw as he holds the beam. */
    public Vec3 armEmitter(boolean right, float partialTick) {
        boolean casting = isCastingBeam();
        Vec3 at = PATHS.at("raio", right ? "mao_d" : "mao_e", casting ? shownTicks + partialTick : 60);
        return stand(partialTick).add(BodyPart.offset(Mth.rotLerp(partialTick, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }

    // --- What the model shows ---
    /** The animation of his last blow or skill, or null if there was none yet; it fades by {@link #acting}. */
    public String shownAnimation() { return ANIMATIONS[shown]; }
    public float shownSeconds(float partial) { return Math.min(shownTicks + partial, DURATIONS[shown]) / 20F; }
    /** 0 to 1: how much of that animation shows, on his chest, neck and arms, and on the body behind them. */
    public float acting(float partial) { return smooth(Mth.lerp(partial, actingO, acting)); }
    public float tailActing(float partial) { return smooth(Mth.lerp(partial, tailO, tail)); }
    /** 0 to 1: reared in place, or on the move. */
    public float pace(float partial) { return smooth(Mth.lerp(partial, paceO, pace)); }
    /** 0 to 1: on the ground, or in the air. */
    public float airborne(float partial) { return smooth(Mth.lerp(partial, airO, air)); }
    /** Turns of the wave of his flight and of his slither, by the distance covered: on the ground his body never slides. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float crawled(float partial) { return Mth.lerp(partial, crawledO, crawled); }
    /** How steeply his chest points up as he flies, and how much it leans into a turn; radians. */
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb) * (1 - acting(partial)); }
    public float bank(float partial) { return Mth.lerp(partial, bankO, bank) * (1 - acting(partial)); }
    /** 0 to 1: how much of his body lies along the path he has made. */
    public float trailing(float partial) { return 1 - smooth(Mth.lerp(partial, looseO, loose)); }
    /** Where he is seen to stand: he glides over the steps of the ground instead of jumping them. */
    public float lift(float partial) { return Mth.lerp(partial, liftO, lift); }
    private Vec3 stand(float partial) { return getPosition(partial).add(0, lift(partial), 0); }
    public SerpentTrail.Path path(float partial) { return trail.path(stand(partial), BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), 0, 0, -1)); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && entityData.get(CAST) != 0) { shown = Math.min(entityData.get(CAST), ANIMATIONS.length - 1); shownTicks = 0; if (shown == EMERGENCE) acting = actingO = tail = tailO = loose = looseO = 1; }   // he starts as small as the statue
    }
    private void tickModel() {
        actingO = acting; tailO = tail; looseO = loose; paceO = pace; airO = air; strideO = stride; crawledO = crawled; climbO = climb; bankO = bank; liftO = lift;
        boolean casting = entityData.get(CAST) != 0, grounded = isGrounded();
        if (shown != 0) shownTicks++;
        acting = Mth.approach(acting, casting ? 1 : 0, casting ? 0.2F : 0.11F);
        tail = Mth.approach(tail, casting && TAIL[shown] > 0 ? 1 : 0, casting ? 0.12F : 0.07F);
        loose = Mth.approach(loose, casting && TAIL[shown] == 2 ? 1 : 0, casting ? 0.1F : 0.05F);
        Vec3 went = position().subtract(xo, yo, zo); double moved = went.length(), flat = went.horizontalDistance();
        if (tickCount % 5 == 1 || moved > 0.01) overFloor = !level().noCollision(this, getBoundingBox().move(0, -0.35, 0));
        air = Mth.approach(air, grounded || overFloor && moved < 0.05 ? 0 : 1, 0.06F);
        if (moved > 20 || shown == TELEPORT && moved > 2.5) { trail.clear(); moved = flat = 0; }   // he comes out somewhere else
        pace = Mth.approach(pace, moved > (grounded ? 0.06 : 0.12) && !(casting && shown != LIGHT_SPEED) ? 1 : 0, 0.06F);
        stride += (float) Math.min(moved, 1.2) / PATHS.stride("fly"); crawled += (float) Math.min(flat, 1.2) / PATHS.stride("rasteja");
        float steep = grounded || moved < 0.1 ? 0 : (float) Mth.clamp(Math.atan2(went.y, Math.max(flat, 0.05)), -1.1, 1.1) * (float) Math.min(1, moved / 0.4);
        climb += (steep - climb) * 0.14F;
        float turned = Mth.wrapDegrees(yBodyRot - yBodyRotO);
        bank += (Mth.clamp(turned * (grounded ? 0.02F : 0.07F), -0.5F, 0.5F) * pace - bank) * 0.12F;
        // over a step or a drop of the ground he glides
        lift = grounded && Math.abs(went.y) < 4 ? (float) Mth.clamp(lift - went.y, -3, 3) * 0.8F : lift * 0.8F;
        trail.record(position().add(0, lift, 0), BodyPart.offset(yBodyRot, 0, 0, -1));
        placeParts();
    }
    /** Each hitbox where the model has that piece of him: the ones behind the chest along his path, as the renderer bends it. */
    private void placeParts() {
        float act = acting(1), behind = tailActing(1), fly = pace(1), up = airborne(1), follow = trailing(1), climbing = climb(1);
        SerpentTrail.Path path = path(1); Vec3 stands = stand(1);
        for (int i = 0; i < parts.length; i++) {
            Piece piece = PIECES[i];
            float shows = piece.segment > 4 ? behind : act, rest = 1 - shows;
            Vec3 at = Vec3.ZERO;
            if (shows > 0) at = at.add(PATHS.at(ANIMATIONS[shown], piece.point, Math.min(shownTicks, DURATIONS[shown])).scale(shows));
            if (rest > 0) {
                Vec3 still = PATHS.at("idle", piece.point, tickCount).lerp(PATHS.at("paira", piece.point, tickCount), up);
                Vec3 moving = PATHS.at("rasteja", piece.point, crawled * 40).lerp(PATHS.at("fly", piece.point, stride * 40), up);
                at = at.add(still.lerp(moving, fly).scale(rest));
            }
            if (piece.segment == 0 && climbing != 0) {   // the neck and head tilt with the chest
                double y = at.y - CHEST_HEIGHT, sin = Math.sin(climbing), cos = Math.cos(climbing);
                at = new Vec3(at.x, CHEST_HEIGHT + y * cos + at.z * sin, at.z * cos - y * sin);
            }
            Vec3 world = stands.add(BodyPart.offset(yBodyRot, at.x, at.y, at.z));
            if (follow > 0 && piece.segment > 0) {
                Vec3 on = path.at(-at.z), way = path.heading(-at.z).multiply(1, 0, 1);
                way = way.lengthSqr() < 1e-3 ? BodyPart.offset(yBodyRot, 0, 0, 1) : way.normalize();
                world = world.lerp(on.add(-way.z * at.x, at.y, way.x * at.x), follow);
            }
            parts[i].put(piece.point.equals("coroa") ? world.subtract(0, 0.7, 0) : world);
        }
    }

    @Override public void tick() {
        setNoGravity(true); super.tick();
        if (level().isClientSide) { yBodyRot = getYRot(); tickModel(); return; }
        yBodyRot = getYRot();
        if (isAlive()) tickMind();
        else { pursuit.clear(); returnColours(); }
        tickModel();
    }
    private void tickMind() {
        ServerLevel server = (ServerLevel) level(); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        sunlightTicks = underSun() ? sunlightTicks + 1 : 0;
        if (regenerationPause > 0) regenerationPause--;
        if (tickCount % 20 == 0) heal(Config.MONOCHROMATIC.passive("solar_regeneration") && regenerationPause == 0 && underSun() ? 300 : Config.MONOCHROMATIC.regeneration());
        if (shieldTicks > 0) tickShield(server);
        if (glareTicks > 0) { if (tickCount % 5 == 0) blindLookingCreatures(server); glareTicks--; }
        setGlowingTag(shieldTicks > 0 || glareTicks > 0);
        LightAreaEffects.breakBatch(server, this, destruction, 512);
        tickSky(server); PrimordialEnergy.during(Release.LIGHT, () -> { tickColourless(server); tickSpears(server); });
        if (meleeCooldown > 0) meleeCooldown--;
        if (globalCooldown > 0) globalCooldown--;
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        BossTargeting.validateCurrent(this); if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        LivingEntity target = getTarget(); pursuit.update(this, target); followPrey(target); tickEchoes(server, target);
        if (target != null && !isNoAi()) recoverObstacle(server, target);
        if (entityData.get(CAST) != 0) { if (!isNoAi()) coast(server); tickCast(server, target); return; }
        if (isNoAi()) return;
        boolean hunting = target != null && BossTargeting.validVictim(this, target);
        if (isGrounded()) {
            if (hunting) faceTarget(target, 7);
            if (mustFly(server, hunting ? target : null)) takeOff(); else crawl(server, hunting && !withinReach(target) ? CRAWL : 0);
        } else if (!comeDown(server, hunting ? target : null)) { if (hunting) flyToward(server, target, FLIGHT); else glide(server, Vec3.ZERO); }
        if (!hunting) return;
        if (globalCooldown == 0 && (struck || tickCount % 10 == 0)) chooseAbility(target);
        struck = false;
        if (entityData.get(CAST) == 0 && meleeCooldown == 0 && withinReach(target)) strike(server, target);
    }

    // --- Blows ---
    /** The tail when several surround him or his prey got behind him; otherwise the jaws or the crown. */
    private void strike(ServerLevel server, LivingEntity target) {
        int around = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WHIP_RADIUS, 2, WHIP_RADIUS), victim -> BossTargeting.validVictim(this, victim)).size();
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        boolean behind = to.lengthSqr() > 1 && BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize()) < 0.2;
        start(random.nextFloat() < (behind ? 0.8F : around > 1 ? 0.5F : 0.15F) ? WHIP : random.nextBoolean() ? BITE : CROWN);
    }
    void blow(int kind) { start(kind); }
    private void start(int act) { entityData.set(CAST, 0); entityData.set(CAST, act); castTicks = 0; setDeltaMovement(Vec3.ZERO); }
    private void tickBlow(ServerLevel server, LivingEntity target, int blow) {
        if (blow == BITE && castTicks == BITE_HIT - 4) playSound(SoundEvents.PHANTOM_BITE, 3, 0.6F);
        if (blow == CROWN && castTicks == CROWN_HIT - 3 || blow == WHIP && castTicks == WHIP_HIT - 5) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        if (blow == BITE && castTicks == BITE_HIT && target != null && withinReach(target, 2)) {
            doHurtTarget(target);
            server.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.12);
        }
        if (blow == CROWN && castTicks == CROWN_HIT) {
            Vec3 point = position().add(ahead.scale(5));
            server.sendParticles(LightAreaEffects.GOLD, point.x, point.y + 1, point.z, 40, 1.6, 0.8, 1.6, 0.1); playSound(SoundEvents.MACE_SMASH_GROUND, 2, 0.8F);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(3.5, 5, 3.5), victim -> victim == target || BossTargeting.validVictim(this, victim))) doHurtTarget(victim);
            if (target != null && withinReach(target, 2) && target.distanceToSqr(point) > 3.5 * 3.5) doHurtTarget(target);
        }
        if (blow == WHIP && castTicks == WHIP_HIT) {
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WHIP_RADIUS, 2, WHIP_RADIUS), victim -> victim == target || BossTargeting.validVictim(this, victim))) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
                if (away.length() > WHIP_RADIUS || !doHurtTarget(victim)) continue;
                victim.setDeltaMovement(victim.getDeltaMovement().add(away.lengthSqr() < 1e-4 ? ahead : away.normalize().scale(1.3)).add(0, 0.45, 0)); victim.hurtMarked = true;
            }
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12;
                server.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(angle) * 9, getY() + 0.6, getZ() + Math.sin(angle) * 9, 1, 0.3, 0.1, 0.3, 0.05);
            }
        }
    }

    // --- Emergence ---
    /** He leaves his statue: as small as it is and in its very pose, he grows out of the broken stone. Nothing hurts him meanwhile. */
    public void emerge() { entityData.set(GROUND, floorBelow((ServerLevel) level(), 1) >= 0); start(EMERGENCE); }
    private void tickEmergence(ServerLevel server) {
        Vec3 head = PATHS.at("despertar", "cabeca", castTicks), at = position().add(BodyPart.offset(yBodyRot, head.x, head.y, head.z));
        if (castTicks > 14 && castTicks < 56) {   // the seven colours turn around him as he grows
            for (int i = 0; i < COLOURS; i++) {
                double angle = castTicks * 0.35 + i * Math.PI * 2 / COLOURS, radius = 1.4 + at.distanceTo(position()) * 0.6;
                server.sendParticles(dust(i / (float) COLOURS, castTicks < 34 ? 1 : 2.5F), getX() + Math.cos(angle) * radius, getY() + (castTicks - 14) * 0.2, getZ() + Math.sin(angle) * radius, 2, 0.1, 0.1, 0.1, 0);
            }
            server.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, 4, 0.4, 0.4, 0.4, 0.05);
        }
        if (castTicks == 16) playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.6F);
        if (castTicks == 58) {
            LightAreaEffects.goldenSphere(server, position().add(0, 4, 0), 10); playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.6F); playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 1.5F);
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new EnergySpherePayload(position().add(0, 5, 0), 14, 0xFFF6D8, 26));
        }
    }

    // --- His prey, seen late ---
    private void followPrey(LivingEntity target) {
        if (target == null) { trailOfPrey.clear(); preyId = -1; return; }
        if (target.getId() != preyId) { trailOfPrey.clear(); preyId = target.getId(); }
        trailOfPrey.addLast(target.getEyePosition());
        while (trailOfPrey.size() > RAY_LAG + 1) trailOfPrey.removeFirst();
    }
    /** Where the rays are aimed: at where his prey was RAY_LAG ticks ago. */
    private Vec3 lateAim(LivingEntity target) { return trailOfPrey.isEmpty() ? target.getEyePosition() : trailOfPrey.peekFirst(); }
    public boolean underSun() {
        BlockPos top = BlockPos.containing(getX(), getBoundingBox().maxY + 1, getZ());
        return level().dimensionType().hasSkyLight() && level().isDay() && level().canSeeSky(top) && !level().isRaining();
    }
    private boolean withinReach(LivingEntity target) { return withinReach(target, 0); }
    private boolean withinReach(LivingEntity target, double more) {
        double reach = 3.25 + more;
        return getBoundingBox().inflate(reach).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(reach + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        boolean hit = super.doHurtTarget(victim); if (hit) MonochromaticSupremacy.flee(victim, this); return hit;
    }
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target); float life = getHealth() / getMaxHealth();
        if (life <= 0.25F && crown() == CROWN_RESTING) { begin(NOON, 0); return; }
        if (life <= 0.5F && !graced) { begin(GRACE, 0); return; }
        if ((distance > 40 || !super.hasLineOfSight(target)) && ready(TELEPORT) && random.nextFloat() < 0.35 && (teleportSpot = findSpot((ServerLevel) level(), target)) != null) begin(TELEPORT, 180);
        else if ((distance > 20 || target.isFallFlying()) && ready(LIGHT_SPEED) && random.nextFloat() < 0.7) begin(LIGHT_SPEED, 160);
        else if (life < 0.8F && distance <= 60 && worldTicks == 0 && target instanceof Player && ready(WORLD) && random.nextFloat() < 0.2) begin(WORLD, 1600);
        else if (distance <= 48 && ready(PRISM) && random.nextFloat() < 0.25) begin(PRISM, 600);
        else if (underSun() && sunlightTicks >= 60 && ready(THERMAL_SHIELD) && random.nextFloat() < 0.2) begin(THERMAL_SHIELD, 400);
        else if (distance <= BURST_RADIUS + 2 && ready(SOLAR_BURST) && random.nextFloat() < 0.3) begin(SOLAR_BURST, 300);
        else if (distance <= 128 && ready(STAR_METEOR) && random.nextFloat() < 0.15) begin(STAR_METEOR, 800);
        else if (distance <= 60 && ready(GLARE) && random.nextFloat() < 0.2) begin(GLARE, 300);
        else if (distance <= 128 && ready(CHROMATIC) && random.nextFloat() < 0.5) begin(CHROMATIC, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    /** For so long he casts nothing. */
    void quiet(int ticks) { globalCooldown = ticks; }
    boolean busy() { return entityData.get(CAST) != 0; }
    void begin(int ability, int cooldown) { start(ability); cooldowns[ability] = cooldown; }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int act = entityData.get(CAST);
        if (act == EMERGENCE) tickEmergence(server);
        else if (act == DAZED) tickDaze(server);
        else if (target == null || !target.isAlive()) { if (skill(act)) { endCast(); return; } }   // a blow already thrown is finished
        else if (act != LIGHT_SPEED && act != CHROMATIC && act != PRISM) faceTarget(target);
        switch (act) {
            case BITE, CROWN, WHIP -> tickBlow(server, target, act);
            case CHROMATIC -> {
                if (castTicks < 20) faceDirection(lateAim(target).subtract(position()), 14);
                if (castTicks < 20 && castTicks > 4) for (int hand = 0; hand < 2; hand++) {   // the light gathers in his hands
                    Vec3 at = armEmitter(hand == 1, 1);
                    server.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.35, 0.35, 0.35, 0.02);
                }
                if (castTicks == 20) EnergyBeams.startSound(this, 0.8F);
                if (castTicks >= 20 && castTicks <= 100) chromaticRay(server, target);
            }
            case SOLAR_BURST -> {
                if (castTicks < 40) {   // sunlight drawn into the coil, closer and closer
                    Vec3 centre = position().add(0, 4, 0); double radius = 9 * (1 - castTicks / 44.0);
                    for (int i = 0; i < 6; i++) { double angle = castTicks * 0.45 + i * Math.PI / 3; server.sendParticles(LightAreaEffects.GOLD, centre.x + Math.cos(angle) * radius, centre.y + Math.sin(castTicks * 0.3 + i) * 2, centre.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0); }
                    if (castTicks == 4) playSound(SoundEvents.BEACON_AMBIENT, 4, 1.6F);
                }
                if (castTicks == 40) solarExplosion(server);
            }
            case LIGHT_SPEED -> tickDashes(server, target);
            case TELEPORT -> {
                LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), Math.min(1, castTicks / 10.0));
                if (castTicks == 10) temporalTeleport(server, target);
            }
            case THERMAL_SHIELD -> { if (castTicks == 20 && underSun()) activateShield(100); }
            case STAR_METEOR -> {
                if (castTicks == METEOR_MARK) markMeteor(server, target);
                if (castTicks == METEOR_THROW) starMeteor(server, target);
            }
            case PRISM -> tickPrism(server, target);
            case GRACE -> tickGrace(server);
            case WORLD -> tickWorld(server);
            case NOON -> tickNoon(server);
            case GLARE -> { if (castTicks == 20) { glareTicks = 100; setGlowingTag(true); blindLookingCreatures(server); } }
        }
        if (entityData.get(CAST) == act && castTicks >= DURATIONS[act]) endCast();
    }
    private void endCast() {
        int act = entityData.get(CAST);
        if (act == CHROMATIC && castTicks >= 20 && castTicks < 100 || act == PRISM && castTicks >= PRISM_START && castTicks < PRISM_END) EnergyBeams.stopSound(this);
        entityData.set(CAST, 0); dashTo = null;
        if (skill(act)) globalCooldown = 20;
        else if (act == EMERGENCE || act == DAZED) globalCooldown = 10;
        else { meleeCooldown = 3; struck = true; }   // after each blow he may cast instead of striking again
    }
    /** A skill, given up if there is no prey left; not a blow, his emergence or a daze. */
    private static boolean skill(int act) { return act != 0 && act < BITE || act >= PRISM && act <= NOON; }

    // --- Thermal Shield ---
    /** It lasts for its time, but the light it is made of dies in the shade: half a second under a roof breaks it. */
    private void tickShield(ServerLevel server) {
        shadeTicks = server.dimensionType().hasSkyLight() && !server.canSeeSky(BlockPos.containing(getX(), getBoundingBox().maxY + 1, getZ())) ? shadeTicks + 1 : 0;
        if (shadeTicks >= 10) {
            shieldTicks = 0; Vec3 at = getBoundingBox().getCenter();
            server.sendParticles(dust(0.02F, 3), at.x, at.y, at.z, 90, 2.5, 3.5, 2.5, 0.2); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 60, 2.5, 3.5, 2.5, 0.6);
            playSound(SoundEvents.GLASS_BREAK, 4, 0.5F); playSound(SoundEvents.SHIELD_BREAK, 3, 0.6F);
        } else shieldTicks--;
        if (shieldTicks == 0) entityData.set(SHIELD, false);
    }
    private void reflect(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == this || !attacker.isAlive() || !canAffect(attacker)) return;
        PrimordialEnergy.hurt(attacker, damageSources().thorns(this), Math.min(amount * Config.MONOCHROMATIC.skill("shield_reflect_percent") / 100, attacker.getMaxHealth() / 2), Release.LIGHT);
        playSound(SoundEvents.SHIELD_BLOCK, 2, 0.6F);
    }
    void activateShield(int ticks) { shadeTicks = 0; shieldTicks = ticks; entityData.set(SHIELD, true); setGlowingTag(true); }
    @Override public int getTeamColor() { return isShielded() ? 0xFF3018 : 0xFFFFEE; }

    /** Turns his chest to it, no faster than so long a body can, and his head up or down to it. */
    private void faceTarget(LivingEntity target) { faceTarget(target, 12); }
    private void faceTarget(LivingEntity target, float most) {
        faceDirection(target.position().subtract(position()), most); lookAt(target);
    }
    /** His head is on his prey before his body is. */
    private void lookAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position());
        if (to.horizontalDistanceSqr() > 0.01) setYHeadRot(getYRot() + Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90 - getYRot()), -55, 55));
        setXRot(Mth.clamp((float) Math.toDegrees(Math.atan2(getEyeY() - target.getEyeY(), Math.max(4, to.horizontalDistance()))), -35, 35));
    }
    private void faceDirection(Vec3 direction, float most) {
        if (direction.horizontalDistanceSqr() < 0.000001) return;
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90, most);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    // --- On his belly ---
    /** Slithers ahead at up to {@code speed}, felling the trees in his way, and falls: his weight is his to carry on the ground, as in the air he has none. */
    private void crawl(ServerLevel server, double speed) {
        LivingEntity target = getTarget();
        if (speed > 0 && target != null) {   // he goes where he faces: turning round, he slows down
            Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
            double facing = to.lengthSqr() < 0.01 ? 1 : BodyPart.offset(yBodyRot, 0, 0, 1).dot(to.normalize());
            speed *= Mth.clamp((facing + 0.2) / 0.7, 0.25, 1);
        }
        crawl += Mth.clamp(speed - crawl, -0.05, 0.03);
        falling = onGround() || offGround == 0 ? 0.5 : Math.min(1.8, falling + 0.1);
        Vec3 before = position(), step = BodyPart.offset(yBodyRot, 0, 0, crawl);
        if (crawl > 0.05) plough(server, step);
        move(MoverType.SELF, new Vec3(step.x, -falling, step.z)); setDeltaMovement(Vec3.ZERO); hurtMarked = true; fallDistance = 0;
        if (verticalCollisionBelow) { if (offGround > 8) land(server); offGround = 0; } else offGround++;
        double went = position().subtract(before).horizontalDistance();
        held = crawl > 0.12 && went < crawl * 0.35 ? held + 1 : Math.max(0, held - 2);
        if (crawl > 0.2 && tickCount % 5 == 0) {   // the ground gives under him
            var ground = server.getBlockState(BlockPos.containing(getX(), getY() - 0.3, getZ()));
            if (!ground.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 6, 1.4, 0.05, 1.4, 0.05);
            if (tickCount % 10 == 0) playSound(SoundEvents.SAND_STEP, 1.6F, 0.5F + random.nextFloat() * 0.1F);
        }
    }
    /** Leaves and trunks do not stop so big a creature, on the ground or in the air: only what is right before him falls. */
    private void plough(ServerLevel server, Vec3 step) {
        AABB way = getBoundingBox().expandTowards(step.normalize().scale(1.2)).inflate(0.2, 0, 0.2); int felled = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(way.minX, way.minY + 0.05, way.minZ), BlockPos.containing(way.maxX, way.maxY, way.maxZ))) {
            if (!server.hasChunkAt(pos) || !tree(server.getBlockState(pos))) continue;
            if (LightAreaEffects.erase(server, this, pos.immutable(), felled % 6 == 0) && ++felled >= 48) return;
        }
    }
    private static boolean tree(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(Blocks.VINE);
    }
    /** Whether slithering will not do: his prey is far off, up high or down below, a wall will not let him by, or there is no ground to lie on. */
    private boolean mustFly(ServerLevel server, LivingEntity target) {
        if (offGround > 6) return true;
        if (isInWater() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 2.5 || isInLava()) return true;
        if (target == null) { outOfReach = held = 0; return false; }
        outOfReach = Math.abs(target.getY() - getY()) > TOO_HIGH ? outOfReach + 1 : 0;
        return held >= 10 || outOfReach >= 10 || target.position().subtract(position()).horizontalDistance() > FLY_BEYOND;
    }
    private void takeOff() {
        entityData.set(GROUND, false); soaring = true; landAfter = tickCount + (held >= 10 ? 60 : 30);
        drift = BodyPart.offset(yBodyRot, 0, 0, crawl).add(0, offGround > 6 ? 0 : 0.3, 0); course = null; crawl = falling = 0; held = outOfReach = offGround = 0;
        playSound(SoundEvents.PHANTOM_FLAP, 3, 0.5F);
    }
    private void settle(ServerLevel server) {
        entityData.set(GROUND, true); crawl = drift.horizontalDistance(); falling = 0; drift = Vec3.ZERO; course = null; held = outOfReach = offGround = 0;
        if (soaring) land(server); soaring = false;
    }
    private void land(ServerLevel server) {
        var ground = server.getBlockState(BlockPos.containing(getX(), getY() - 0.3, getZ()));
        if (!ground.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 60, 2, 0.1, 2, 0.2);
        playSound(SoundEvents.RAVAGER_STEP, 2.5F, 0.5F);
    }
    /** How far below him there is dry ground to lie on, or -1 when there is none within {@code depth}. */
    private double floorBelow(ServerLevel server, double depth) {
        BlockPos feet = blockPosition();
        for (int i = 0; i <= depth; i++) {
            BlockPos pos = feet.below(i + 1);
            if (pos.getY() < server.getMinBuildHeight() || !server.hasChunkAt(pos) || !server.getFluidState(pos).isEmpty()) return -1;
            var shape = server.getBlockState(pos).getCollisionShape(server, pos);
            if (!shape.isEmpty() && !tree(server.getBlockState(pos))) return Math.max(0, getY() - pos.getY() - shape.max(net.minecraft.core.Direction.Axis.Y));
        }
        return -1;
    }

    // --- In the air ---
    /** With nothing up there to fly for, he glides down to the ground. Returns false when he must go on flying. */
    private boolean comeDown(ServerLevel server, LivingEntity target) {
        double floor = floorBelow(server, 40);
        if (floor < 0) return false;
        if (floor < 2.5 && !soaring) { settle(server); return true; }   // he was already lying on it, or about to
        soaring = true;
        if (tickCount < landAfter) return false;
        Vec3 ahead = Vec3.ZERO;
        if (target != null) {
            double ground = getY() - floor; Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > LAND_WITHIN || Math.abs(target.getY() - ground) > TOO_HIGH - 1.5) return false;
            if (!wayOnFoot(server, to, ground)) { landAfter = tickCount + 10; return false; }
            if (to.length() > 6) ahead = to.normalize().scale(0.4);
            faceTarget(target, 7);
        }
        Vec3 before = position();
        glide(server, ahead.add(0, -Math.min(0.6, 0.16 + floor * 0.08), 0));
        if (verticalCollisionBelow || floorBelow(server, 1) >= 0 && floorBelow(server, 1) < 0.3) settle(server);
        else if (position().distanceToSqr(before) < 0.0004) landAfter = tickCount + 40;   // something will not let him land here
        return true;
    }
    /** Whether, down there, he could slither on to his prey: nothing stands between them that he could not climb. */
    private boolean wayOnFoot(ServerLevel server, Vec3 to, double ground) {
        double far = to.length() - 3; Vec3 way = to.normalize(); AABB body = getBoundingBox().move(0, ground + maxUpStep() + 0.1 - getY(), 0).deflate(0.05);
        for (double along = 0; along <= far; along += 2) if (blocked(server, body.move(way.scale(along)), false)) return false;
        return true;
    }
    /** While he strikes or casts he does not stop dead: he glides out what speed he had, and lies on the ground if he was on it. */
    private void coast(ServerLevel server) {
        int act = entityData.get(CAST);
        if (act == LIGHT_SPEED && castTicks < DASHES * DASH) return;
        if (isGrounded()) crawl(server, 0); else if (act != TELEPORT) glide(server, Vec3.ZERO);
    }
    /** Changes his speed toward that one, little by little, and moves; what he runs into turns him along it. */
    private void glide(ServerLevel server, Vec3 wanted) {
        Vec3 change = wanted.subtract(drift); double most = wanted.lengthSqr() < drift.lengthSqr() ? 0.09 : 0.05;
        drift = change.length() <= most ? wanted : drift.add(change.normalize().scale(most));
        if (drift.lengthSqr() < 1e-5) { drift = Vec3.ZERO; return; }
        double top = server.getMaxBuildHeight() - getBbHeight() - 1;
        Vec3 step = drift.y < 0 && getY() + drift.y < server.getMinBuildHeight() || drift.y > 0 && getY() + drift.y > top ? drift.multiply(1, 0, 1) : drift;
        plough(server, step); Vec3 before = position();
        move(MoverType.SELF, step); setDeltaMovement(Vec3.ZERO); hurtMarked = true; fallDistance = 0;
        Vec3 went = position().subtract(before);
        if (went.distanceToSqr(step) > 1e-4) { drift = went; steerAt = 0; }
    }
    /** Flies to it, round what stands between them, slowing down as he arrives. */
    void flyToward(ServerLevel server, LivingEntity target, double speed) {
        recoverObstacle(server, target);
        Vec3 to = target.position().add(0, 1.2, 0).subtract(position()); double far = to.length();
        if (withinReach(target) || far < 0.1) { glide(server, Vec3.ZERO); faceTarget(target, 9); return; }
        soaring = true;
        glide(server, steer(server, to.normalize(), far).scale(Math.min(speed, 0.14 + far * 0.05)));
        if (far > 9 && drift.horizontalDistance() > 0.2) { faceDirection(drift, 9); lookAt(target); } else faceTarget(target, 9);
    }
    /** Turns away from straight ahead that he tries, in degrees (to the side, up), the smallest first. */
    private static final int[][] WAYS = {{0, 25}, {35, 0}, {25, 30}, {0, 55}, {65, 10}, {50, 45}, {0, 85}, {95, 10}, {35, -35}, {130, 20}};
    /** The way to fly: straight if it is clear, or else the nearest one that is, on the side he had already taken. */
    private Vec3 steer(ServerLevel server, Vec3 straight, double far) {
        if (course != null && tickCount < steerAt) return course;
        steerAt = tickCount + 5; double look = Math.min(10, Math.max(1.5, far - 3));
        if (open(server, straight, look)) return course = straight;
        double yaw = Math.atan2(straight.z, straight.x), pitch = Math.asin(Mth.clamp(straight.y, -1, 1));
        for (int[] way : WAYS) for (int turn = 0; turn < (way[0] == 0 ? 1 : 2); turn++) {
            int hand = turn == 0 ? side : -side;
            double a = yaw + Math.toRadians(way[0] * hand), b = Mth.clamp(pitch + Math.toRadians(way[1]), -1.5, 1.5);
            Vec3 other = new Vec3(Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b));
            if (open(server, other, Math.max(look, 5))) { side = hand; steerAt = tickCount + 8; return course = other; }
        }
        return course = straight;   // shut in: recoverObstacle makes the way
    }
    /** Whether nothing but trees is that way for so many blocks. */
    private boolean open(ServerLevel server, Vec3 way, double far) {
        AABB body = getBoundingBox().deflate(0.05);
        for (double along = 1.5; ; along += 1.5) {
            if (blocked(server, body.move(way.scale(Math.min(along, far))), false)) return false;
            if (along >= far) return true;
        }
    }
    /** Whether something stops him there: anything solid but trees or, if he {@code bores} through the rest, only what nothing breaks. */
    private boolean blocked(ServerLevel server, AABB box, boolean bores) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!server.hasChunkAt(pos)) return true;
            var state = server.getBlockState(pos);
            if (state.isAir() || !bores && tree(state)) continue;
            if (bores && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0) continue;
            var shape = state.getCollisionShape(server, pos);
            if (!shape.isEmpty() && (bores || shape.bounds().move(pos).intersects(box))) return true;
        }
        return false;
    }
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (server.getGameTime() == obstacleCheck) return; obstacleCheck = server.getGameTime();
        if (!BossTargeting.validVictim(this, target) || withinReach(target)) return;
        Vec3 delta = target.position().add(0, 1.2, 0).subtract(position());
        if (Double.isNaN(progressDistance) || delta.length() <= progressDistance - 1) { blockedTicks = 0; progressDistance = delta.length(); }
        Vec3 motion = delta.normalize().scale(0.6);
        if (server.noCollision(this, getBoundingBox().expandTowards(motion).deflate(0.00001))) return;
        if (++blockedTicks < 40 || server.getGameTime() < nextBreak) return;
        nextBreak = server.getGameTime() + 10;
        AABB box = getBoundingBox().expandTowards(delta.normalize().scale(1.25)); int broken = 0;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 40) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0
                    && server.getBlockEntity(pos) == null && !state.getCollisionShape(server, pos).isEmpty() && LightAreaEffects.erase(server, this, pos.immutable(), broken % 5 == 0)) broken++;
        }
    }
    private void lightTrail(ServerLevel server) {
        Vec3 point = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 18, 2, 2, 2, 0.08);
        server.sendParticles(LightAreaEffects.BLUE, point.x, point.y, point.z, 10, 2, 1, 2, 0.04);
        server.sendParticles(LightAreaEffects.GOLD, point.x, point.y, point.z, 10, 2, 1, 2, 0.04);
    }

    void chromaticRay(ServerLevel server, LivingEntity target) {
        Vec3 aim = lateAim(target);
        faceDirection(aim.subtract(position()), 180);
        Vec3 left = armEmitter(false, 1), right = armEmitter(true, 1);
        var hitVictims = new HashSet<LivingEntity>();
        Vec3 leftEnd = traceBeam(server, left, aim, hitVictims);
        Vec3 rightEnd = traceBeam(server, right, aim, hitVictims);
        for (LivingEntity victim : hitVictims) if (EnergyBeams.hit(this, victim, Config.MONOCHROMATIC.skill("chromatic_beam"), 0)) MonochromaticSupremacy.flee(victim, this);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192,
                new ChromaticBeamPayload(getId(), -1, left, right, leftEnd, rightEnd));
    }
    /** Along the way to {@code target} it bores through up to 32 blocks; past it, the first block stops it. */
    private Vec3 traceBeam(ServerLevel server, Vec3 origin, Vec3 target, HashSet<LivingEntity> victims) {
        Vec3 difference = target.subtract(origin), direction = difference.normalize(), end = origin;
        double aimed = Math.min(128, difference.length()), length = Math.min(128, aimed + 48); int broken = 0;
        for (int i = 0; i <= Math.ceil(length * 2); i++) {
            Vec3 point = origin.add(direction.scale(Math.min(length, i * 0.5))); BlockPos pos = BlockPos.containing(point);
            if (!server.hasChunkAt(pos)) break; end = point;
            var state = server.getBlockState(pos);
            if (!state.getCollisionShape(server, pos).isEmpty()) {
                if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || broken >= 32 || i * 0.5 >= aimed) break;
                server.destroyBlock(pos, false, this); broken++;
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(2), this::canAffect)) {
            AABB body = victim.getBoundingBox().inflate(1.25);
            if (body.contains(origin) || body.clip(origin, end).isPresent()) victims.add(victim);
        }
        return end;
    }
    boolean canAffect(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof MonochromaticEntity) && (!BossCategory.sameFamily(this, entity) || BossTargeting.isAggressor(this, entity))
                && (entity instanceof Mob || entity instanceof Player) && (!(entity instanceof Player p) || !p.isCreative() && !p.isSpectator());
    }
    void damageVictim(LivingEntity victim, float damage, int fire) {
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().mobAttack(this), damage)) { if (fire > 0) victim.igniteForSeconds(fire); MonochromaticSupremacy.flee(victim, this); }
    }
    void solarExplosion(ServerLevel server) {
        Vec3 center = getBoundingBox().getCenter();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(BURST_RADIUS), this::canAffect))
            if (victim.position().distanceToSqr(center) <= BURST_RADIUS * BURST_RADIUS && !LightAreaEffects.sheltered(server, center, victim)) damageVictim(victim, Config.MONOCHROMATIC.skill("solar_explosion"), 10);
        LightAreaEffects.queueSphere(BlockPos.containing(center), BURST_RADIUS, destruction);
        LightAreaEffects.goldenSphere(server, center, BURST_RADIUS);
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, BURST_RADIUS, 0xFFD24A, 16)); playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F);
    }
    boolean temporalTeleport(ServerLevel server, LivingEntity target) {
        // the place found before the animation, if it is still free and his prey still near it; otherwise another one
        Vec3 point = teleportSpot != null && fits(server, teleportSpot) && teleportSpot.distanceToSqr(target.position()) < 40 * 40 ? teleportSpot : findSpot(server, target);
        if (point == null && teleportSpot != null && fits(server, teleportSpot)) point = teleportSpot;
        teleportSpot = null;
        if (point == null) return false;
        LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), 1); teleportTo(point.x, point.y, point.z);
        setDeltaMovement(Vec3.ZERO); hurtMarked = true; faceDirection(target.position().subtract(position()), 180);
        entityData.set(GROUND, false); soaring = true; drift = Vec3.ZERO; course = null; crawl = 0; landAfter = tickCount;
        LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), 0.5); playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.7F); return true;
    }
    private boolean fits(ServerLevel server, Vec3 point) {
        return server.hasChunkAt(BlockPos.containing(point)) && point.y + getBbHeight() < server.getMaxBuildHeight() && server.getWorldBorder().isWithinBounds(BlockPos.containing(point))
                && server.noCollision(this, getBoundingBox().move(point.subtract(position())));
    }
    /** Somewhere to come out near his prey: in front of it or behind it if he can, then around it, farther and higher. He does not start without one. */
    private Vec3 findSpot(ServerLevel server, LivingEntity target) {
        Vec3 look = target.getLookAngle().multiply(1, 0, 1).normalize(); if (look.lengthSqr() < 0.01) look = new Vec3(0, 0, 1);
        int side = random.nextBoolean() ? 1 : -1;
        for (int[] ring : new int[][]{{8, 3}, {12, 3}, {8, 9}, {16, 6}, {14, 14}, {20, 22}, {4, 30}}) for (int i = 0; i < 8; i++) {
            double angle = Math.atan2(look.z, look.x) + i * Math.PI / 4;
            Vec3 point = target.position().add(Math.cos(angle) * ring[0] * side, ring[1], Math.sin(angle) * ring[0] * side);
            if (fits(server, point)) return point;
        }
        return null;
    }
    private static void mark(ServerLevel server, int kind, Vec3 from, Vec3 to, double radius, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, from.x, from.y, from.z, 192, new LightMarkPayload(kind, from, to, (float) radius, ticks));
    }
    /** The ground under that point, no more than 24 blocks below it. */
    private static Vec3 floorUnder(ServerLevel server, Vec3 point) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(point.x, point.y + 0.01, point.z).mutable();
        for (int i = 0; i < 24 && pos.getY() > server.getMinBuildHeight(); i++, pos.move(0, -1, 0)) {
            var shape = server.getBlockState(pos.below()).getCollisionShape(server, pos.below());
            if (!shape.isEmpty()) return new Vec3(point.x, pos.getY() - 1 + shape.max(net.minecraft.core.Direction.Axis.Y), point.z);
        }
        return point;
    }

    // --- Light Speed: three charges ---
    private void tickDashes(ServerLevel server, LivingEntity target) {
        int charge = (castTicks - 1) / DASH, at = (castTicks - 1) % DASH + 1;
        if (charge >= DASHES) { faceTarget(target); return; }
        if (at == 1) planDash(server, target);
        if (dashTo == null) return;
        if (at <= DASH_SHOWN) { faceDirection(dashTo.subtract(position()), 24); return; }
        if (at > DASH_SHOWN + DASH_FLIGHT) { faceTarget(target); return; }
        if (at == DASH_SHOWN + 1) {
            rammed.clear(); dashed = 0; entityData.set(GROUND, false); soaring = true; drift = Vec3.ZERO; course = null; crawl = 0; landAfter = tickCount;
            playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 4, 0.7F + charge * 0.15F);
        }
        double whole = dashFrom.distanceTo(dashBend) + dashBend.distanceTo(dashTo);
        dashed = Math.min(whole, dashed + whole / DASH_FLIGHT);
        AABB swept = getBoundingBox(); Vec3 step = alongDash(dashed).subtract(position());
        if (bore(server, step) > 0) playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 1.2F);
        move(MoverType.SELF, step); setDeltaMovement(Vec3.ZERO); hurtMarked = true; fallDistance = 0; faceDirection(step, 60); lightTrail(server);
        swept = swept.minmax(getBoundingBox()).inflate(1.5, 1, 1.5);
        Vec3 path = step.multiply(1, 0, 1).normalize();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, swept, victim -> victim == target || BossTargeting.validVictim(this, victim))) {
            Vec3 to = victim.position().subtract(position()); double aside = Math.abs(to.x * path.z - to.z * path.x);
            if (aside <= getBbWidth() / 2 + 1 && !rammed.contains(victim.getId()) && canAffect(victim)) { rammed.add(victim.getId()); doHurtTarget(victim); }
        }
    }
    private Vec3 alongDash(double far) {
        double first = dashFrom.distanceTo(dashBend);
        return far <= first ? first < 1e-6 ? dashFrom : dashFrom.lerp(dashBend, far / first) : dashBend.lerp(dashTo, Math.min(1, (far - first) / Math.max(1e-6, dashBend.distanceTo(dashTo))));
    }
    /** At the speed of light nothing holds him: every block on that step is gone, except what nothing breaks. The floor he skims stays. */
    private int bore(ServerLevel server, Vec3 step) {
        AABB body = getBoundingBox(); body = new AABB(body.minX - 0.6, body.minY + 0.01, body.minZ - 0.6, body.maxX + 0.6, body.maxY + 0.6, body.maxZ + 0.6);
        var way = new java.util.LinkedHashSet<BlockPos>(); int pieces = Math.max(1, (int) Math.ceil(step.length())), broken = 0;
        for (int i = 0; i <= pieces; i++) {
            AABB box = body.move(step.scale(i / (double) pieces));
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
                if (server.hasChunkAt(pos) && !server.getBlockState(pos).isAir() && !(server.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) way.add(pos.immutable());
        }
        for (BlockPos pos : way) if (LightAreaEffects.erase(server, this, pos, broken % 20 == 0)) broken++;
        return broken;
    }
    /** Straight through his prey and ten blocks beyond it, whatever is in the way, shown as a line of light before he goes. If he comes from above he levels out at his prey's feet instead of digging on. */
    private void planDash(ServerLevel server, LivingEntity target) {
        dashFrom = dashBend = position(); dashTo = null;
        Vec3 way = target.position().add(0, 0.3, 0).subtract(dashFrom), flat = way.multiply(1, 0, 1); double prey = Math.min(86, way.length());
        way = way.lengthSqr() < 0.25 ? BodyPart.offset(getYRot(), 0, 0, 1) : way.normalize();
        Vec3 beyond = way.y > 0 || flat.lengthSqr() < 0.25 ? way : flat.normalize(), reached = dashFrom; AABB body = getBoundingBox();
        double length = Math.max(12, prey + 10); boolean bent = false;
        for (double along = 1; along <= length; along++) {
            Vec3 next = along <= prey ? dashFrom.add(way.scale(along)) : dashFrom.add(way.scale(prey)).add(beyond.scale(along - prey));
            if (next.y < server.getMinBuildHeight() || next.y + getBbHeight() >= server.getMaxBuildHeight() || !server.getWorldBorder().isWithinBounds(BlockPos.containing(next))
                    || blocked(server, body.move(next.subtract(dashFrom)).deflate(0.05), true)) break;
            if (along > prey && !bent) { dashBend = reached; bent = true; }
            reached = next;
        }
        if (reached.distanceToSqr(dashFrom) < 4) return;
        dashTo = reached; if (!bent) dashBend = reached;
        Vec3 middle = new Vec3(0, 2, 0);
        mark(server, LightMarkPayload.DASH, dashFrom.add(middle), dashBend.add(middle), getBbWidth() / 2, DASH_SHOWN + 2);
        if (dashBend.distanceToSqr(dashTo) > 1) mark(server, LightMarkPayload.DASH, dashBend.add(middle), dashTo.add(middle), getBbWidth() / 2, DASH_SHOWN + 2);
        playSound(SoundEvents.BEACON_POWER_SELECT, 3, 1.8F);
    }

    // --- Living Prism ---
    /** Three mirrors of light around his prey, and his ray from one to the next until the last throws it at where his prey was. */
    private void tickPrism(ServerLevel server, LivingEntity target) {
        for (int i = 0; i < MIRRORS; i++) if (castTicks == 12 + i * 7) {
            Vec3 back = position().subtract(target.position()).multiply(1, 0, 1); double angle = Math.atan2(back.z, back.x) + Math.PI / 3 * (random.nextBoolean() || i > 0 ? 1 : -1) + i * Math.PI * 2 / 3;
            Vec3 at = i == 0 || mirrors[0] == null ? target.position().add(Math.cos(angle) * 10, 1.5, Math.sin(angle) * 10) : around(mirrors[0].position(), prismCentre, i * Math.PI * 2 / 3);
            if (i == 0) prismCentre = target.position();
            for (int up = 0; up < 8 && !server.getBlockState(BlockPos.containing(at.add(0, 2, 0))).getCollisionShape(server, BlockPos.containing(at.add(0, 2, 0))).isEmpty(); up++) at = at.add(0, 1, 0);
            var mirror = UCDM.LIGHT_MIRROR.get().create(server); if (mirror == null) continue;
            mirror.setOwner(this, i); mirror.setPos(at); mirror.face(getEyePosition(), target.getEyePosition()); server.addFreshEntity(mirror); mirrors[i] = mirror;
            Vec3 heart = mirror.heart();
            server.sendParticles(dust(i / 3F, 2), heart.x, heart.y, heart.z, 40, 0.8, 1.4, 0.8, 0.05); server.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4, 0.7F + i * 0.25F);
        }
        if (castTicks < PRISM_START) {
            faceTarget(target); Vec3 hands = armEmitter(false, 1).lerp(armEmitter(true, 1), 0.5);
            if (castTicks > 26) server.sendParticles(dust(castTicks / 14F, 2), hands.x, hands.y, hands.z, 6, 0.4, 0.4, 0.4, 0);
            return;
        }
        if (castTicks > PRISM_END) return;
        if (castTicks == PRISM_START) EnergyBeams.startSound(this, 1.2F);
        List<LightMirrorEntity> standing = new ArrayList<>();
        for (LightMirrorEntity mirror : mirrors) if (mirror != null && !mirror.isRemoved()) standing.add(mirror);
        if (standing.isEmpty()) { endCast(); return; }   // no mirror left: the light has nowhere to go
        Vec3 aim = lateAim(target); List<Vec3> points = new ArrayList<>(); boolean open = true;
        points.add(armEmitter(false, 1).lerp(armEmitter(true, 1), 0.5)); faceDirection(standing.get(0).heart().subtract(position()), 14);
        for (int i = 0; i < standing.size() && open; i++) {
            Vec3 from = points.getLast(), heart = standing.get(i).heart(), end = ray(server, from, heart);
            standing.get(i).face(from, i + 1 < standing.size() ? standing.get(i + 1).heart() : aim);
            points.add(end); open = end.distanceToSqr(heart) < 1;
        }
        if (open) { Vec3 from = points.getLast(); points.add(ray(server, from, from.add(aim.subtract(from).normalize().scale(72)))); }
        var hit = new java.util.HashMap<LivingEntity, Vec3>();   // and where the leg that touches them comes from
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i), b = points.get(i + 1);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1.5), this::canAffect)) {
                AABB body = victim.getBoundingBox().inflate(0.6);
                if (body.contains(a) || body.clip(a, b).isPresent()) hit.put(victim, a);
            }
        }
        hit.forEach((victim, from) -> { if (EnergyBeams.hit(this, victim, from, Config.MONOCHROMATIC.skill("prism_beam"), 0)) MonochromaticSupremacy.flee(victim, this); });
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new PrismBeamPayload(getId(), points));
        // the last leg follows his prey, a little late: whoever draws it across him turns his own light on him, once
        if (open && castTicks > PRISM_START + 5 && crosses(points.get(points.size() - 2), points.getLast())) ricochet(server);
    }
    private Vec3 prismCentre = Vec3.ZERO;
    private static Vec3 around(Vec3 first, Vec3 centre, double turn) {
        double x = first.x - centre.x, z = first.z - centre.z, cos = Math.cos(turn), sin = Math.sin(turn);
        return new Vec3(centre.x + x * cos - z * sin, centre.y + 1.5, centre.z + x * sin + z * cos);
    }
    private Vec3 ray(ServerLevel server, Vec3 from, Vec3 to) { return server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation(); }
    private boolean crosses(Vec3 from, Vec3 to) {
        if (getBoundingBox().clip(from, to).isPresent()) return true;
        for (BodyPart part : parts) if (!(part instanceof Crown) && part.getBoundingBox().clip(from, to).isPresent()) return true;
        return false;
    }
    /** His own ray comes back to him: it wounds him instead of feeding him, a single time, and the prism falls apart. */
    void ricochet(ServerLevel server) {
        Vec3 at = getBoundingBox().getCenter(); invulnerableTime = 0; turnedOnHim = true;
        try { hurt(new DamageSource(server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(RICOCHET)), Config.MONOCHROMATIC.skill("prism_ricochet")); }
        finally { turnedOnHim = false; }
        for (int i = 0; i < COLOURS; i++) server.sendParticles(dust(i / (float) COLOURS, 3), at.x, at.y, at.z, 24, 2, 3, 2, 0.2);
        server.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        playSound(SoundEvents.GLASS_BREAK, 4, 0.5F); playSound(SoundEvents.WITHER_HURT, 4, 0.6F);
        if (isAlive()) endCast();
    }
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> RICOCHET = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ricochet"));
    private boolean turnedOnHim;

    // --- The Leader's Grace ---
    private void tickGrace(ServerLevel server) {
        if (castTicks == 4) playSound(SoundEvents.BEACON_AMBIENT, 4, 1.2F);
        if (castTicks > 14 && castTicks < 46) for (int i = 0; i < 4; i++) {
            double angle = castTicks * 0.3 + i * Math.PI / 2, radius = 6 - castTicks * 0.08;
            server.sendParticles(LightAreaEffects.GOLD, getX() + Math.cos(angle) * radius, getY() + castTicks * 0.22, getZ() + Math.sin(angle) * radius, 3, 0.1, 0.1, 0.1, 0);
        }
        if (castTicks != 30) return;
        graced = true; echoTicks = 1; playSound(SoundEvents.TOTEM_USE, 4, 0.6F); playSound(SoundEvents.BELL_RESONATE, 4, 0.8F);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new EnergySpherePayload(getEyePosition(), 12, 0xFFE9A8, 24));
        for (ServerPlayer player : server.players()) if (player.distanceToSqr(this) < 96 * 96) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ucdm.monochromatic.grace").withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }
    /** Gaia, Pyrotitan, Electronite and Aerocolossus, a second and a quarter apart. */
    private void tickEchoes(ServerLevel server, LivingEntity target) {
        if (echoTicks == 0) return;
        int kind = (echoTicks - 1) / 25;
        if ((echoTicks - 1) % 25 == 0 && target != null) LightEchoEntity.call(server, this, kind, floorUnder(server, target.position().add(0, 0.5, 0)), random.nextDouble() * Math.PI * 2);
        if (++echoTicks > LightEchoEntity.KINDS * 25) echoTicks = 0;
    }

    // --- Monochrome World ---
    private void tickWorld(ServerLevel server) {
        if (castTicks < WORLD_FADES && castTicks > 3) for (int i = 0; i < COLOURS; i++) {   // the colours are drawn into his chest
            double angle = castTicks * 0.3 + i * Math.PI * 2 / COLOURS, radius = 14 * (1 - castTicks / (double) WORLD_FADES);
            server.sendParticles(dust(i / (float) COLOURS, 3), getX() + Math.cos(angle) * radius, getY() + 4 + Math.sin(angle * 2), getZ() + Math.sin(angle) * radius, 3, 0.15, 0.15, 0.15, 0);
        }
        if (castTicks == 4) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.6F);
        if (castTicks != WORLD_FADES) return;
        colourless.clear();
        for (ServerPlayer player : server.players()) if (player.distanceToSqr(this) <= 96 * 96 && canAffect(player)) { colourless.put(player.getUUID(), new int[]{0, 0}); show(player, 0, WORLD_TICKS, false); }
        worldTicks = colourless.isEmpty() ? 0 : WORLD_TICKS;
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.5F); playSound(SoundEvents.BEACON_DEACTIVATE, 5, 0.5F);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new EnergySpherePayload(getBoundingBox().getCenter(), 30, 0xC8C8C8, 20));
    }
    private void show(ServerPlayer player, int restored, int ticks, boolean flash) {
        if (player.connection.hasChannel(MonochromeWorldPayload.TYPE)) PacketDistributor.sendToPlayer(player, new MonochromeWorldPayload(getId(), restored, ticks, flash));
    }
    /** How many colours that player has given back, or -1 if their world is whole. */
    int restored(Player player) { int[] state = colourless.get(player.getUUID()); return state == null ? -1 : state[0]; }
    /** A blow of theirs gives one colour back to their own world; the seventh gives it back whole. */
    private void restoreColour(ServerPlayer player) {
        int[] state = colourless.get(player.getUUID());
        if (state == null || tickCount - state[1] < 8) return;
        state[0]++; state[1] = tickCount;
        boolean whole = state[0] >= COLOURS;
        show(player, state[0], whole ? 0 : worldTicks, false);
        player.playNotifySound(whole ? SoundEvents.PLAYER_LEVELUP : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, whole ? 1 : (float) Math.pow(2, state[0] / 7.0) * 0.8F);
        ((ServerLevel) level()).sendParticles(dust((state[0] - 1) / (float) COLOURS, 3), getX(), getY(0.8), getZ(), 30, 1.5, 2, 1.5, 0.1);
        if (whole) colourless.remove(player.getUUID());
    }
    private void tickColourless(ServerLevel server) {
        if (worldTicks == 0) return;
        if (--worldTicks > 0 && !colourless.isEmpty()) return;
        worldTicks = 0;
        for (UUID id : List.copyOf(colourless.keySet())) if (server.getPlayerByUUID(id) instanceof ServerPlayer player) {   // time is up: every colour comes back at once
            show(player, COLOURS, 0, true);
            if (!canAffect(player)) continue;
            damageVictim(player, Config.MONOCHROMATIC.skill("colorless_flash"), 0); player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80));
            server.sendParticles(ParticleTypes.FLASH, player.getX(), player.getEyeY(), player.getZ(), 1, 0, 0, 0, 0);
            player.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.5F, 1.8F);
        }
        colourless.clear();
    }
    /** Without him there is nobody to hold the colours. */
    private void returnColours() {
        if (level() instanceof ServerLevel server) for (UUID id : colourless.keySet()) if (server.getPlayerByUUID(id) instanceof ServerPlayer player) show(player, COLOURS, 0, false);
        colourless.clear(); worldTicks = 0;
    }

    // --- Crown of Noon ---
    private void tickNoon(ServerLevel server) {
        Vec3 crown = crownPosition(1);
        if (castTicks == 10) { bringSky(server, 6000, NOON_LIT - 10, true); playSound(SoundEvents.BEACON_ACTIVATE, 5, 0.5F); }
        if (castTicks > 10 && castTicks < NOON_LIT) for (int i = 0; i < 5; i++) {
            double angle = castTicks * 0.4 + i * Math.PI * 2 / 5, radius = 5 * (1 - castTicks / 64.0);
            server.sendParticles(LightAreaEffects.GOLD, crown.x + Math.cos(angle) * radius, crown.y + radius * 0.4, crown.z + Math.sin(angle) * radius, 2, 0.05, 0.05, 0.05, 0);
        }
        if (castTicks != NOON_LIT) return;
        entityData.set(CROWN_STATE, CROWN_LIT); crownHealth = Config.MONOCHROMATIC.skill("crown_health");
        server.sendParticles(ParticleTypes.FLASH, crown.x, crown.y, crown.z, 1, 0, 0, 0, 0);
        playSound(SoundEvents.TOTEM_USE, 5, 0.5F); playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 1.2F);
        PacketDistributor.sendToPlayersNear(server, null, crown.x, crown.y, crown.z, 192, new EnergySpherePayload(crown, 18, 0xFFE070, 30));
        for (ServerPlayer player : server.players()) if (player.distanceToSqr(this) < 96 * 96) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ucdm.monochromatic.noon").withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }
    public Vec3 crownPosition(float partial) {
        Piece[] pieces = PIECES; BodyPart crown = parts[pieces.length - 1];
        return new Vec3(Mth.lerp(partial, crown.xo, crown.getX()), Mth.lerp(partial, crown.yo, crown.getY()) + 1.1, Mth.lerp(partial, crown.zo, crown.getZ()));
    }
    /** Rolls the sky forward to that hour over so many ticks; the day is left alone if the sun is already up. */
    private void bringSky(ServerLevel server, long hour, int ticks, boolean day) {
        if (!server.dimensionType().hasSkyLight() || server.dimensionType().hasFixedTime()) return;
        if (day && server.isRaining()) server.setWeatherParameters(6000, 0, false, false);
        long now = server.getDayTime(), of = Math.floorMod(now, 24000L);
        if (day && of < 11000) return;
        skyGoal = now - of + hour + (of > hour ? 24000 : 0); skyTicks = ticks;
    }
    private void tickSky(ServerLevel server) {
        if (skyTicks == 0) return;
        server.setDayTime(server.getDayTime() + (skyGoal - server.getDayTime()) / skyTicks--);
        server.getServer().getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(server.getGameTime(), server.getDayTime(), server.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)), server.dimension());
    }
    /** While the crown shines, spears of light rain on everyone near him that stands under the sky; each one's shadow is seen first. */
    private void tickSpears(ServerLevel server) {
        while (!spears.isEmpty() && spears.peekFirst().lands <= server.getGameTime()) {
            Vec3 at = spears.removeFirst().at;
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPEAR_RADIUS + 1, 0, SPEAR_RADIUS + 1).expandTowards(0, 4, 0).inflate(0, 0.5, 0), this::canAffect))
                if (victim.position().subtract(at).horizontalDistance() <= SPEAR_RADIUS + victim.getBbWidth() / 2) damageVictim(victim, Config.MONOCHROMATIC.skill("light_spear"), 3);
            server.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 16, 0.5, 0.3, 0.5, 0.12); server.sendParticles(LightAreaEffects.GOLD, at.x, at.y + 0.3, at.z, 14, 0.8, 0.2, 0.8, 0);
            server.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1.6F, 0.7F + random.nextFloat() * 0.3F);
        }
        if (crown() != CROWN_LIT || isNoAi() || isDazed() || tickCount % SPEAR_GAP != 0 || spears.size() > 48) return;
        int prey = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(64), victim -> victim == getTarget() || victim instanceof Player && canAffect(victim))) {
            if (++prey > 6) break;
            Vec3 ahead = victim.getDeltaMovement().multiply(1, 0, 1).scale(6);
            for (int i = 0; i < 2; i++) {   // one after the prey, one at random around it
                double angle = random.nextDouble() * Math.PI * 2, far = i == 0 ? random.nextDouble() * 2 : 4 + random.nextDouble() * 9;
                rainSpear(server, victim.position().add(i == 0 ? ahead : Vec3.ZERO).add(Math.cos(angle) * far, 0, Math.sin(angle) * far));
            }
        }
    }
    void rainSpear(ServerLevel server, Vec3 toward) {
        BlockPos column = BlockPos.containing(toward);
        if (!server.hasChunkAt(column)) return;
        Vec3 at = new Vec3(toward.x, server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()), toward.z);
        spears.addLast(new Spear(at, server.getGameTime() + SPEAR_FALL)); mark(server, LightMarkPayload.SPEAR, at, at, SPEAR_RADIUS, SPEAR_FALL);
    }
    /** A blow on the lit crown wounds him and cracks it; once broken, the sun goes out with it and he reels. */
    private void crackCrown(float amount) {
        if (!(level() instanceof ServerLevel server) || crown() != CROWN_LIT || !isAlive()) return;
        crownHealth -= amount; Vec3 at = crownPosition(1);
        server.sendParticles(LightAreaEffects.GOLD, at.x, at.y, at.z, 16, 0.8, 0.5, 0.8, 0.1); playSound(SoundEvents.ANVIL_LAND, 1.5F, 1.8F);
        if (crownHealth > 0) return;
        entityData.set(CROWN_STATE, CROWN_BROKEN); spears.clear(); skyTicks = 0; bringSky(server, 18000, 30, false);
        if (entityData.get(CAST) != 0) endCast();
        start(DAZED);
        server.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_BLOCK)), at.x, at.y, at.z, 90, 1, 0.7, 1, 0.25);
        for (int i = 0; i < COLOURS; i++) server.sendParticles(dust(i / (float) COLOURS, 2), at.x, at.y, at.z, 10, 1, 0.7, 1, 0.2);
        playSound(SoundEvents.GLASS_BREAK, 5, 0.4F); playSound(SoundEvents.BEACON_DEACTIVATE, 5, 0.5F); playSound(SoundEvents.WITHER_HURT, 5, 0.5F);
        for (ServerPlayer player : server.players()) if (player.distanceToSqr(this) < 96 * 96) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ucdm.monochromatic.crown_broken").withStyle(net.minecraft.ChatFormatting.GRAY), true);
    }
    private void tickDaze(ServerLevel server) {
        if (castTicks % 4 != 0 || castTicks > 84) return;
        Vec3 head = parts[0].position().add(0, 2.4, 0);
        for (int i = 0; i < 3; i++) { double angle = castTicks * 0.25 + i * Math.PI * 2 / 3; server.sendParticles(ParticleTypes.CRIT, head.x + Math.cos(angle) * 1.6, head.y, head.z + Math.sin(angle) * 1.6, 1, 0, 0, 0, 0); }
    }
    /** The crown's hitbox: there only while it shines. */
    private final class Crown extends BodyPart {
        Crown(float width, float height) { super(MonochromaticEntity.this, width, height); }
        @Override public boolean isPickable() { return super.isPickable() && crown() == CROWN_LIT; }
        @Override public boolean hurt(DamageSource source, float amount) {
            boolean hit = super.hurt(source, amount); if (hit) crackCrown(amount); return hit;
        }
    }

    /** Where the meteor will fall is chosen, and shown, three seconds before it lands. */
    private void markMeteor(ServerLevel server, LivingEntity target) {
        meteorSpot = floorUnder(server, target.position().add(0, 0.5, 0));
        mark(server, LightMarkPayload.METEOR, meteorSpot, meteorSpot, StellarMeteorEntity.RADIUS, METEOR_WARNING);
        server.playSound(null, meteorSpot.x, meteorSpot.y, meteorSpot.z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 5, 0.6F);
    }
    private void starMeteor(ServerLevel server, LivingEntity target) {
        var meteor = UCDM.STAR_METEOR.get().create(server); if (meteor == null) return;
        Vec3 spot = meteorSpot == null ? target.position() : meteorSpot; meteorSpot = null;
        meteor.setOwner(this); meteor.setPos(spot.x, Math.min(server.getMaxBuildHeight() - 16, spot.y + 64), spot.z);
        meteor.setDeltaMovement(0, -1, 0); server.addFreshEntity(meteor);
        LightAreaEffects.goldenSphere(server, getBoundingBox().getCenter(), 8);
    }
    void blindLookingCreatures(ServerLevel server) {
        Vec3 brightPoint = getEyePosition();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(60), this::canAffect)) {
            if (distanceToSqr(victim) > 3600) continue;
            Vec3 toward = brightPoint.subtract(victim.getEyePosition()).normalize();
            if (victim.getLookAngle().normalize().dot(toward) > 0.94 && victim.hasLineOfSight(this)) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
        }
        lightTrail(server);
    }
    public void absorbBeam(float amount) { if (Config.MONOCHROMATIC.passive("beam_absorption") && isAlive() && amount > 0) heal(amount); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (turnedOnHim) return super.hurt(source, amount);
        if (isEmerging() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (Config.MONOCHROMATIC.passive("immunities") && (source.getEntity() instanceof MonochromaticEntity || source.getDirectEntity() instanceof StellarMeteorEntity)) return false;
        if (Config.MONOCHROMATIC.passive("beam_absorption") && EnergyBeams.isBeam(source)) { if (!level().isClientSide) absorbBeam(amount); return false; }
        if (isShielded() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { if (!level().isClientSide) reflect(source, amount); return false; }
        if (Config.MONOCHROMATIC.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS))
                || Config.MONOCHROMATIC.passive("supremacy") && source.getEntity() instanceof Mob mob && !MonochromaticSupremacy.exempt(mob)) return false;
        float before = getHealth(); boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            BossTargeting.revealAggressor(this, source);
            if (before - getHealth() >= getMaxHealth() * STRONG_BLOW) regenerationPause = REGENERATION_PAUSE;
            if (source.getEntity() instanceof ServerPlayer player) restoreColour(player);
        }
        return hit;
    }
    @Override public boolean hasLineOfSight(Entity entity) { return BossTargeting.canSee(this, entity); }
    @Override public boolean fireImmune() { return Config.MONOCHROMATIC.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.MONOCHROMATIC.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.MONOCHROMATIC.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 0.5F); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "monochromatic"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { returnColours(); pursuit.clear(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("ShieldTicks", shieldTicks); tag.putInt("GlareTicks", glareTicks); tag.putInt("SunlightTicks", sunlightTicks);
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        tag.putBoolean("Graced", graced); tag.putInt("Crown", crown()); tag.putBoolean("Ground", isGrounded()); tag.putFloat("CrownHealth", crownHealth);
        tag.putLongArray("Destruction", destruction.stream().mapToLong(BlockPos::asLong).toArray());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); shieldTicks = tag.getInt("ShieldTicks"); glareTicks = tag.getInt("GlareTicks"); sunlightTicks = tag.getInt("SunlightTicks");
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability < ANIMATIONS.length) entityData.set(CAST, ability); castTicks = tag.getInt("CastTicks");
        graced = tag.getBoolean("Graced"); entityData.set(CROWN_STATE, tag.getInt("Crown")); entityData.set(GROUND, tag.getBoolean("Ground")); if (tag.contains("CrownHealth")) crownHealth = tag.getFloat("CrownHealth");
        entityData.set(SHIELD, shieldTicks > 0); setGlowingTag(shieldTicks > 0 || glareTicks > 0); setNoGravity(true);
        destruction.clear(); for (long position : tag.getLongArray("Destruction")) destruction.add(BlockPos.of(position));
    }
}
