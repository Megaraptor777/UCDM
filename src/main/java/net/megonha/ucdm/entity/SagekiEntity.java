package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Sageki Kyiozaki, an Anomaly: an interdimensional blood-drinker, a colossal chupacabra of red flesh and black tentacles.
 * He regenerates as fast as Gaia, drains the pools of blood his victims become, heals a tenth of every claw and bite,
 * never takes damage from his own skills and tears through any block but bedrock to reach his prey; when it flees he
 * turns the tentacles on his back into wings and runs it down at supersonic speed, even on elytra. Abilities: Blood
 * Portals, Rotten Tentacles, Blood Spears, Invisible Dimensional Cuts, Bone Manipulation, Bone Spikes, the Chupacabra
 * summoning, the Hematophagous Transfiguration, the Perfect Defense, the Bizarre Amalgam and, as his last act, the
 * Ideal Form: a sealed sphere of indestructible bloodbone in which he grows stronger and bone spikes never stop.
 */
public class SagekiEntity extends Monster implements BloodCaster, Releases.Caster {
    /** The renderer draws the model 1.22 times its size: three quarters of Made In Sauron as drawn. */
    public static final float SCALE = 1.22F;
    public static final int DOMAIN_RADIUS = 20, DOMAIN_TICKS = 600, PUDDLE_TICKS = 70, SHELL_CLOSE_TICKS = 40;
    public static final int PORTAL = 1, TENTACLES = 2, SPEARS = 3, SLASH = 4, BONES = 5, SPIKES = 6, SUMMON = 7, TRANSFIGURE = 8,
            AMALGAM = 9, DOMAIN = 10, RUSH = 11, LEAP = 12, BREATH = 13, ABILITY_COUNT = 14;
    public static final int FLYING = 1, PUDDLE = 2, SUPERSONIC = 4, DOMAIN_OPEN = 8;
    static final int PORTAL_SINK = 14, PORTAL_RISE = 16, SEAL_TICKS = 40, MAX_SERVANTS = 24;
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(SagekiEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(SagekiEntity.class, EntityDataSerializers.BYTE);
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.02F, 0.05F), 1.8F),
            BONE = new DustParticleOptions(new Vector3f(0.92F, 0.88F, 0.76F), 1.4F);
    private static final ResourceLocation PUDDLE_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sageki_puddle"),
            DOMAIN_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sageki_domain_speed"),
            DOMAIN_STRENGTH = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sageki_domain_strength");

    // --- client animation clocks (ticks when each started) ---
    public final AnimationState deathAnimation = new AnimationState();
    public int castStarted, lastCast, meleeStarted = -100, meleeKind, flagsChanged = -100, lastFlags;
    /** Client: when his leap touched the ground (0: still in the air), and when his last rush ended. */
    public int leapLanded, rushEnded = -100;
    /** Blocks his feet cover in one cycle of each gait of the model (measured on the planted paws, at his scale). */
    private static final float WALK_STRIDE = 1.78F, RUN_STRIDE = 3.81F, RUSH_STRIDE = 4.2F;
    // Client: cycles walked, how much he is running (0 walk, 1 run), moving at all, and flying; wing beats. All from the distance he really covers.
    private float stride, strideO, gait, gaitO, pace, paceO, flight, flightO, flap, flapO, rushStride, rushStrideO, haste, hasteO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float flight(float partial) { return Mth.lerp(partial, flightO, flight); }
    public float flap(float partial) { return Mth.lerp(partial, flapO, flap); }
    public float rushStride(float partial) { return Mth.lerp(partial, rushStrideO, rushStride); }
    /** 1 at supersonic speed. */
    public float haste(float partial) { return Mth.lerp(partial, hasteO, haste); }

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, lastHurtSound = -100, modeTicks, puddleTicks, domainTicks, meleeCooldown, stuckTicks, boomCooldown, meleeCount;
    private long nextBreak;
    // per-cast state
    private Vec3 portalStart, portalExit, slashDirection, castPoint;
    private boolean portalAerial, portalUnder;
    private UUID castTarget;
    private final List<UUID> spears = new ArrayList<>(), chosen = new ArrayList<>();
    private final Map<UUID, Integer> actions = new HashMap<>();
    private final List<UUID> rushed = new ArrayList<>();
    private int slashCount;
    // the domain
    private Vec3 domainCenter;
    private final Map<BlockPos, BlockState> domainShell = new HashMap<>();
    /** Shell blocks still to be laid while the sphere closes, from the equator toward both poles. */
    private final List<BlockPos> shellToClose = new ArrayList<>();
    private int shellLaid;
    /** The floor inside the sphere turns to nether wart, spreading out from him; the spikes rise from random spots of it. */
    private final List<BlockPos> floorToCover = new ArrayList<>(), domainFloor = new ArrayList<>();
    private int floorLaid, domainSpikeTimer;
    /** Every Sageki whose domain stands (server side): what a bloodbone block asks to know if it is still held. */
    private static final java.util.Set<SagekiEntity> OPEN_DOMAINS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Whether {@code pos} belongs to a domain that is open, wherever inside (or outside) it he may have gone. */
    static boolean holdsShell(Level level, BlockPos pos) {
        for (SagekiEntity sageki : OPEN_DOMAINS) if (sageki.level() == level && !sageki.isRemoved() && sageki.domainShell.containsKey(pos)) return true;
        return false;
    }

    public SagekiEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 1500; Config.initialize(this);
        cooldowns[DOMAIN] = 600; cooldowns[AMALGAM] = 400; cooldowns[SUMMON] = 160;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4200).add(Attributes.ATTACK_DAMAGE, 400)
                .add(Attributes.ARMOR, 20).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(FLAGS, (byte) 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !isCasting() && !flag(FLYING)) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && !flag(PUDDLE); }
        });
    }
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public boolean flag(int flag) { return (entityData.get(FLAGS) & flag) != 0; }
    private void setFlag(int flag, boolean on) {
        byte flags = entityData.get(FLAGS);
        entityData.set(FLAGS, (byte) (on ? flags | flag : flags & ~flag));
    }
    public boolean domainOpen() { return flag(DOMAIN_OPEN); }
    private float skill(String name) { return Config.SAGEKI.skill(name); }

    // --- Positions (blocks; the model is drawn at 1.22x) ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    Vec3 mouth() { return local(0, 4.3, 4.0); }
    Vec3 hand(boolean right) { return local(right ? -1.6 : 1.6, 1.0, 3.3); }
    Vec3 chest() { return local(0, 3.0, 1.6); }

    private boolean withinReach(LivingEntity target) {
        double reach = getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        return getBoundingBox().inflate(reach).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(reach + 1.5 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    // --- Striking ---
    /** A blow from one of his skills. */
    @Override public boolean harm(LivingEntity victim, float damage) {
        if (!canHurt(victim)) return false;
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage * strength());
        if (hit && level() instanceof ServerLevel server)
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        return hit;
    }
    boolean canHurt(LivingEntity victim) { return victim != this && BossTargeting.validVictim(this, victim); }
    /** Inside his domain he hits 30% harder. */
    float strength() { return domainOpen() ? 1 + skill("domain_bonus_percent") / 100F : 1; }
    /** Claws and bites: Interdimensional Hematophagy heals a tenth of the damage they actually dealt; weak mobs he touches turn. */
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !canHurt(victim) || flag(PUDDLE)) return false;
        boolean bite = meleeCount++ % 3 == 2;
        level().broadcastEntityEvent(this, bite ? (byte) 5 : (byte) 4);
        playSound(bite ? UCDM.SAGEKI_BITE.get() : UCDM.SCATHRAX_SLASH.get(), 3, bite ? 0.8F : 0.6F);
        float before = victim.getHealth() + victim.getAbsorptionAmount();
        boolean hit = victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hit) {
            float dealt = Math.max(0, before - victim.getHealth() - victim.getAbsorptionAmount());
            if (Config.SAGEKI.passive("hematophagy") && dealt > 0) {
                heal(dealt * skill("hematophagy_percent") / 100F);
                if (level() instanceof ServerLevel server) drain(server, victim.position().add(0, victim.getBbHeight() * 0.6, 0), mouth(), 6);
            }
            if (victim.isAlive() && transfigurable(victim)) transfigure(victim);
        }
        return hit;
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4 || event == 5) { meleeStarted = tickCount; meleeKind = event; } else super.handleEntityEvent(event);
    }

    // --- The main loop ---
    @Override public void tick() {
        boolean anchored = isCasting() && cast() != PORTAL && cast() != RUSH && cast() != LEAP && !flag(FLYING);
        if (anchored) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.SAGEKI.regeneration());
        if (tickCount % 10 == 0) absorbPools(server, cast() == BREATH ? 3 : 1);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (meleeCooldown > 0) meleeCooldown--;
        if (boomCooldown > 0) boomCooldown--;
        modeTicks++;
        LivingEntity target = getTarget();
        if (tickCount % 20 == 0) rallyCourt(server, target);
        if (puddleTicks > 0 && --puddleTicks == 0) endPuddle(server);
        if (flag(PUDDLE) && tickCount % 3 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.2, getZ(), 6, 1.6, 0.05, 1.6, 0.02);
        if (domainOpen()) tickDomain(server);
        pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null || isNoAi()) { if (flag(FLYING) && modeTicks > 20) land(); return; }
        if (flag(FLYING)) {
            if (shouldLand(target)) land();
            else {
                flyPursue(server, target);
                if (withinReach(target) && meleeCooldown == 0) { doHurtTarget(target); meleeCooldown = 20; }
            }
        } else {
            if (shouldTakeOff(server, target)) takeOff(server);
            else breakthrough(server, target);
        }
        if (globalCooldown > 0 || tickCount % 10 != 0 || flag(PUDDLE)) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    /** Every step of the animation is a step on the ground: the gait advances with the distance covered, whatever his speed. */
    private void trackStride() {
        strideO = stride; gaitO = gait; paceO = pace; flightO = flight; flapO = flap; rushStrideO = rushStride; hasteO = haste;
        double dx = getX() - xo, dz = getZ() - zo;
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        boolean flying = flag(FLYING);
        if (moved > 3 && !flying) moved = 0;   // a portal is not a stride
        flight = Mth.approach(flight, flying ? 1 : 0, 0.15F);
        haste = Mth.approach(haste, flag(SUPERSONIC) ? 1 : 0, 0.1F);
        flap += (1.2F + haste) / 20F;
        if (flying) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.06F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.12F : 0.17F) ? 1 : 0, 0.2F);
        stride += moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        rushStride += moved / RUSH_STRIDE;
    }
    private void clientTick() {
        if (cast() != lastCast) {
            if (lastCast == RUSH) rushEnded = tickCount;
            lastCast = cast(); castStarted = tickCount; leapLanded = 0;
        }
        if (cast() == LEAP && leapLanded == 0 && tickCount - castStarted > LEAP_LAUNCH + 3 && onGround()) leapLanded = tickCount;
        trackStride();
        byte flags = entityData.get(FLAGS);
        if ((flags & PUDDLE) != (lastFlags & PUDDLE)) flagsChanged = tickCount;
        lastFlags = flags;
        if (isDeadOrDying()) deathAnimation.startIfStopped(tickCount);
        // black blood dripping from his jaws and tentacles, more of it while he flies
        if (!flag(PUDDLE) && random.nextInt(3) == 0)
            level().addParticle(BloodPoolEntity.BLACK_BLOOD, getRandomX(0.8), getY() + 2 + random.nextDouble() * 3, getRandomZ(0.8), 0, -0.05, 0);
        if (!flag(PUDDLE) && random.nextInt(5) == 0) level().addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, getRandomX(0.6), getY() + 3.5, getRandomZ(0.6), 0, 0, 0);
        if (flag(SUPERSONIC) && random.nextInt(2) == 0) level().addParticle(ParticleTypes.CLOUD, getRandomX(1.2), getY() + 3, getRandomZ(1.2), 0, 0, 0);
    }

    // --- Ability selection ---
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), low = getHealth() < getMaxHealth() * 0.5F;
        float roll = random.nextFloat();
        if (flag(FLYING)) {   // from the air only the spears and the cuts
            if (distance <= 48 && ready(SLASH) && visible && roll < 0.25F) begin(SLASH, 240);
            else if (distance <= 48 && ready(SPEARS) && roll < 0.45F) begin(SPEARS, 260);
            return;
        }
        if (low && !domainOpen() && ready(DOMAIN) && distance <= DOMAIN_RADIUS - 2 && roll < 0.5F) { begin(DOMAIN, 1800); return; }
        LivingEntity weak = weakMobNear(server);
        if (weak != null && ready(TRANSFIGURE) && roll < 0.5F) { castTarget = weak.getUUID(); begin(TRANSFIGURE, 80); return; }
        int servants = servants(server).size();
        if (!domainOpen() && servants >= 8 && ready(AMALGAM) && amalgams(server) < 2 && roll < 0.35F) { begin(AMALGAM, 900); return; }
        if (!domainOpen() && servants < MAX_SERVANTS - 8 && ready(SUMMON) && roll < 0.2F) { begin(SUMMON, 700); return; }
        if (ready(BONES) && !manipulable(server).isEmpty() && roll < 0.3F) { begin(BONES, 220); return; }
        if (ready(BREATH) && distance > 10 && hasPools(server) && roll < 0.35F) { begin(BREATH, 300); return; }
        roll = random.nextFloat();
        if (!domainOpen() && (distance > 20 || !visible) && ready(PORTAL) && roll < 0.4F) begin(PORTAL, 240);
        else if (distance >= 12 && distance <= 32 && ready(RUSH) && visible && roll < 0.3F) begin(RUSH, 200);
        else if (distance >= 6 && distance <= 18 && ready(LEAP) && roll < 0.25F) begin(LEAP, 160);
        else if (distance <= 18 && ready(TENTACLES) && roll < 0.35F) begin(TENTACLES, 180);
        else if (distance <= 40 && visible && ready(SLASH) && roll < 0.3F) begin(SLASH, 240);
        else if (distance <= 22 && ready(SPIKES) && roll < 0.35F) begin(SPIKES, 220);
        else if (distance >= 5 && distance <= 48 && ready(SPEARS) && roll < 0.35F) begin(SPEARS, 260);
        else if (distance <= 12 && ready(PORTAL) && !domainOpen() && roll < 0.1F) begin(PORTAL, 240);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    /** Keeps him from choosing a new ability for a while (used by the tests to watch one thing at a time). */
    void holdAbilities(int ticks) { globalCooldown = ticks; }
    void begin(int ability, int cooldown) {
        if (flag(PUDDLE)) return;   // as a pool of blood he can only flee and dodge: no special skill
        entityData.set(CAST, ability); castTicks = 0; leapRecovery = 0; cooldowns[ability] = cooldown;
        if (ability != TRANSFIGURE) castTarget = getTarget() == null ? null : getTarget().getUUID();
        chosen.clear(); actions.clear(); rushed.clear(); castPoint = null; slashDirection = null;
        if (!flag(FLYING)) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
    }
    void endCast() {
        finishPortal(); dropSpears(); releaseChosen();
        entityData.set(CAST, 0); globalCooldown = 20;
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        if (flag(PUDDLE)) { endCast(); return; }
        castTicks++;
        int ability = cast();
        LivingEntity prey = castTarget != null && server.getEntity(castTarget) instanceof LivingEntity remembered && remembered.isAlive() ? remembered : target;
        switch (ability) {
            case PORTAL -> tickPortal(server, prey);
            case TENTACLES -> {
                if (prey == null) { endCast(); return; }
                faceTarget(prey.position());
                if (castTicks < 10) gather(server, chest(), BloodPoolEntity.BLACK_BLOOD);
                if (castTicks == 10) tentacles(server, prey);
                if (castTicks >= 80) endCast();
            }
            case SPEARS -> tickSpears(server, prey);
            case SLASH -> tickSlash(server, prey);
            case BONES -> tickBones(server, prey);
            case SPIKES -> {
                if (prey == null) { endCast(); return; }
                faceTarget(prey.position());
                if (castTicks == 12) spikes(server, prey);
                if (castTicks >= 30) endCast();
            }
            case SUMMON -> {
                if (castTicks == 8) playSound(UCDM.SAGEKI_ROAR.get(), 6, 0.6F);
                if (castTicks >= 14 && castTicks <= 34 && castTicks % 2 == 0) summon(server, castTicks == 14 ? 8 + random.nextInt(9) : 0);
                if (castTicks >= 42) endCast();
            }
            case TRANSFIGURE -> {
                if (prey == null || !prey.isAlive()) { endCast(); return; }
                faceTarget(prey.position());
                Vec3 to = prey.position().subtract(position()).multiply(1, 0, 1);
                if (castTicks < 8 && to.length() > getBbWidth() / 2 + 3) move(MoverType.SELF, to.normalize().scale(0.5));
                if (castTicks == 8 && transfigurable(prey) && prey.distanceTo(this) <= getBbWidth() / 2 + 6) transfigure(prey);
                if (castTicks >= 20) endCast();
            }
            case AMALGAM -> tickAmalgam(server);
            case DOMAIN -> {
                if (castTicks < 30) { gather(server, local(0, 3.2, 1.8), BloodPoolEntity.BLACK_BLOOD); gather(server, local(0, 3.2, 1.8), BONE); }
                if (castTicks == 4) playSound(UCDM.SAGEKI_DOMAIN.get(), 6, 0.7F);
                if (castTicks == 30) openDomain(server);
                if (castTicks >= SEAL_TICKS) endCast();
            }
            case RUSH -> tickRush(server, prey);
            case LEAP -> tickLeap(server, prey);
            case BREATH -> {
                if (castTicks >= 64 || !hasPools(server) && castTicks > 20) endCast();
            }
            default -> endCast();
        }
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private void turnToward(Vec3 point, float rate) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.approachDegrees(yBodyRot, (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90, rate);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && canHurt(e) && e.distanceToSqr(this) <= 48 * 48));
        list.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    /** Blood (or bone dust) spiralling into a point while a skill charges. */
    private void gather(ServerLevel server, Vec3 at, net.minecraft.core.particles.ParticleOptions particle) {
        for (int i = 0; i < 3; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = at.add(dir.scale(2.2)), v = dir.scale(-0.3);
            server.sendParticles(particle, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
        }
    }
    /** A stream of blood from {@code from} into {@code into}. */
    private void drain(ServerLevel server, Vec3 from, Vec3 into, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 start = from.add(random.nextGaussian() * 0.3, random.nextGaussian() * 0.3, random.nextGaussian() * 0.3);
            Vec3 v = into.subtract(start).scale(0.09);
            server.sendParticles(BLOOD, start.x, start.y, start.z, 0, v.x, v.y, v.z, 1);
        }
    }
    private BloodPoolEntity pool(ServerLevel server, Vec3 at, Direction normal, float radius, int life) {
        var pool = UCDM.BLOOD_POOL.get().create(server); if (pool == null) return null;
        pool.setup(normal, radius, life, false, this); pool.moveTo(at.x, at.y, at.z); server.addFreshEntity(pool); return pool;
    }

    // --- Flight: the tentacles on his back become wings ---
    /** He only takes wing after players: any other prey he chases on foot (or through his portals). */
    boolean shouldTakeOff(ServerLevel server, LivingEntity target) {
        if (!(target instanceof Player) || domainOpen() || flag(PUDDLE) || modeTicks < 40 || !Config.SAGEKI.passive("supersonic_flight")) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        stuckTicks = getNavigation().isDone() && !withinReach(target) ? stuckTicks + 1 : 0;
        return target.isFallFlying() || target.getY() - getY() > 8 && !target.onGround() || target.getY() - getY() > 14
                || dx * dx + dz * dz > 48 * 48 || stuckTicks > 80;
    }
    private boolean shouldLand(LivingEntity target) {
        if (!(target instanceof Player)) return true;   // a new prey that is not a player: back on foot
        if (modeTicks < 60 || target.isFallFlying()) return false;
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        return target.onGround() && dx * dx + dz * dz < 20 * 20 && Math.abs(target.getY() - getY()) < 12 || domainOpen();
    }
    private void takeOff(ServerLevel server) {
        setFlag(FLYING, true); setNoGravity(true); modeTicks = 0; stuckTicks = 0; getNavigation().stop();
        playSound(UCDM.SAGEKI_WINGS.get(), 5, 0.7F);
        server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 30, 3, 0.3, 3, 0.2);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 4, getZ(), 40, 3, 1, 3, 0.1);
        flyStep(server, new Vec3(0, 1.5, 0), true);
    }
    private void land() {
        setFlag(FLYING, false); setFlag(SUPERSONIC, false); setNoGravity(false); modeTicks = 0; fallDistance = 0;
    }
    private void setSupersonic(ServerLevel server, boolean on) {
        if (on == flag(SUPERSONIC)) return;
        setFlag(SUPERSONIC, on);
        if (on && boomCooldown == 0) {   // the sound barrier breaks
            Vec3 c = chest();
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 50, 2.5, 1.2, 2.5, 0.4);
            playSound(UCDM.AEROCOLOSSUS_BOOM.get(), 8, 0.7F + random.nextFloat() * 0.2F);
            boomCooldown = 60;
        }
    }
    /** The chase in the air: close in at a glide, or supersonic when the prey is far or flees on elytra (he leads it). */
    private void flyPursue(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean fast = distance > 24 || target.isFallFlying();
        setSupersonic(server, fast);
        Vec3 goal = fast ? target.position().add(target.getDeltaMovement().scale(6)).add(0, 1, 0) : target.position().add(0, 1.5, 0);
        double speed = fast ? Mth.clamp(target.getDeltaMovement().length() + 2.2, 5, 9.5) : 1.0;
        turnToward(goal, fast ? 20 : 10);
        Vec3 difference = goal.subtract(position());
        if (withinReach(target) || difference.lengthSqr() < 0.25) return;
        flyStep(server, difference.normalize().scale(Math.min(speed, difference.length())), true);
        if (fast && tickCount % 2 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 3, getZ(), 6, 1.5, 0.6, 1.5, 0.02);
    }
    /** One step of flight; blocks in the way are torn apart (never bedrock or unbreakable blocks). */
    private boolean flyStep(ServerLevel server, Vec3 motion, boolean smash) {
        if (getY() + motion.y < server.getMinBuildHeight() + 1 || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) motion = new Vec3(motion.x, 0, motion.z);
        if (!server.hasChunkAt(BlockPos.containing(position().add(motion)))) return false;
        AABB swept = getBoundingBox().expandTowards(motion).deflate(1.0E-5);
        boolean blocked = !server.noCollision(this, swept);
        if (blocked && smash) carve(server, swept, 260);
        noPhysics = smash && blocked;   // what he could not break (bedrock) does not trap him either
        Vec3 start = position();
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        noPhysics = false; fallDistance = 0;
        return position().distanceToSqr(start) > 1.0E-6;
    }
    /** The blocks of his own domain (the bloodbone shell and the nether wart floor) never break under his skills. */
    public boolean domainProtects(BlockPos pos, BlockState state) {
        return state.is(UCDM.BLOODBONE.get()) || domainShell.containsKey(pos);
    }
    private int carve(ServerLevel server, AABB box, int limit) {
        int broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= limit) break;
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && !domainProtects(pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        return broken;
    }

    // --- Reaching the target on foot ---
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 12;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3).setMinY(floor);
        if (carve(server, cut, 60) > 0) { level().broadcastEntityEvent(this, (byte) 4); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0.1); }
    }

    // --- Blood Portals ---
    private void tickPortal(ServerLevel server, LivingEntity target) {
        if (castTicks == 1) {
            portalStart = position(); portalExit = null; portalUnder = false;
            noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
            if (flag(FLYING)) land();
            pool(server, position().add(0, 0.05, 0), Direction.UP, 3.2F, PORTAL_SINK + 16);
            playSound(UCDM.SCATHRAX_PORTAL.get(), 4, 0.6F);
        }
        if (portalStart == null) { endCast(); return; }
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        double depth = getBbHeight() + 0.5;
        if (castTicks <= PORTAL_SINK) {
            setPos(portalStart.add(0, -depth * castTicks / PORTAL_SINK, 0));
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, portalStart.x, portalStart.y + 0.2, portalStart.z, 10, 1.6, 0.1, 1.6, 0.05);
            return;
        }
        if (portalExit == null) {
            if (!choosePortalExit(server, target)) { portalExit = portalStart; portalAerial = false; }
            Vec3 mouth = portalAerial ? portalExit.add(0, getBbHeight() + 0.05, 0) : portalExit.add(0, 0.05, 0);
            pool(server, mouth, portalAerial ? Direction.DOWN : Direction.UP, 3.2F, PORTAL_RISE + 20);
            playSound(UCDM.SCATHRAX_PORTAL.get(), 4, 0.8F);
        }
        int rise = castTicks - PORTAL_SINK;
        double fraction = Math.min(1, rise / (double) PORTAL_RISE);
        setPos(portalAerial ? portalExit.add(0, getBbHeight() * (1 - fraction), 0) : portalExit.add(0, -depth * (1 - fraction), 0));
        Vec3 mouth = portalAerial ? portalExit.add(0, getBbHeight(), 0) : portalExit;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, mouth.x, mouth.y + 0.2, mouth.z, 10, 1.6, 0.1, 1.6, 0.05);
        if (portalUnder && rise == 4 && target != null && target.isAlive()) {   // from right below: the prey is thrown into the air
            harm(target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F);
            target.setDeltaMovement(target.getDeltaMovement().add(0, 1.6, 0)); target.hurtMarked = true;
        }
        if (rise >= PORTAL_RISE) {
            finishPortal();
            if (target != null && target.isAlive()) { setTarget(target); faceTarget(target.position()); if (withinReach(target)) doHurtTarget(target); }
            entityData.set(CAST, 0); globalCooldown = 12;
        }
    }
    /** Behind, beside, in front of, right under or above the prey: anywhere a pool can open. */
    private boolean choosePortalExit(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) return false;
        Vec3 look = target.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        float roll = random.nextFloat();
        if (roll < 0.2F) {   // above: a pool opens in the air and he drops out of it
            Vec3 air = target.position().add(0, 7, 0);
            if (server.noCollision(this, getDimensions(getPose()).makeBoundingBox(air))) { portalExit = air; portalAerial = true; return true; }
        }
        if (roll < 0.4F && target.onGround()) {   // below: he bursts out right under it
            Vec3 under = BossMovement.nearbyLanding(server, this, target.position());
            if (under != null) { portalExit = under; portalAerial = false; portalUnder = true; return true; }
        }
        double range = 5;
        Vec3[] offsets = {look.scale(-range), side.scale(range), side.scale(-range), look.scale(range)};
        int first = random.nextInt(offsets.length);
        for (int attempt = 0; attempt < offsets.length; attempt++) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(offsets[(first + attempt) % offsets.length]));
            if (landing != null && landing.distanceToSqr(portalStart) > 9) { portalExit = landing; portalAerial = false; return true; }
        }
        return false;
    }
    private void finishPortal() {
        if (portalStart == null) return;
        Vec3 safe = portalExit != null && castTicks > PORTAL_SINK ? portalExit : portalStart;
        setPos(safe); noPhysics = false; setNoGravity(flag(FLYING)); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        portalStart = null; portalExit = null; portalAerial = false; portalUnder = false;
    }

    // --- Rotten Tentacles ---
    private void tentacles(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 12, 4);
        for (int slot = 0; slot < 4; slot++) {
            LivingEntity victim = victims.get(slot % victims.size());
            if (victim.distanceTo(this) > RottenTentacleEntity.RANGE) continue;
            int mode = switch (random.nextInt(4)) { case 0, 1 -> RottenTentacleEntity.WHIP; case 2 -> RottenTentacleEntity.GRAB; default -> RottenTentacleEntity.PUSH; };
            float damage = mode == RottenTentacleEntity.WHIP ? skill("tentacle_whip") : mode == RottenTentacleEntity.GRAB ? skill("tentacle_grab") : skill("tentacle_push");
            var tentacle = UCDM.ROTTEN_TENTACLE.get().create(server); if (tentacle == null) continue;
            tentacle.setup(this, victim, mode, slot, damage);
            server.addFreshEntity(tentacle);
        }
        playSound(UCDM.SCATHRAX_TENTACLE.get(), 4, 0.5F);
    }

    // --- Blood Spears: a semicircular crown around his body, on the axis he faces ---
    private Vec3 crown(int index, int count) {
        double angle = Math.PI * (index + 0.5) / count;   // from his left side, over his back, to his right side
        Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 90), ahead = Vec3.directionFromRotation(0, yBodyRot);
        return position().add(0, getBbHeight() * 0.45, 0).add(ahead.scale(-0.5)).add(side.scale(Math.cos(angle) * 5.2)).add(0, Math.sin(angle) * 5.2, 0);
    }
    private void tickSpears(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (!flag(FLYING)) faceTarget(target.position());
        if (castTicks == 8) {
            int count = 8 + random.nextInt(5);
            for (int i = 0; i < count; i++) {
                var spear = UCDM.BLOOD_SPEAR.get().create(server); if (spear == null) continue;
                Vec3 at = crown(i, count);
                spear.setup(this, skill("blood_spear"), false); spear.hold(); spear.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(spear); spears.add(spear.getUUID());
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.05);
            }
            playSound(UCDM.SCATHRAX_SPEAR.get(), 3, 0.5F);
        }
        Vec3 aim = target.position().add(target.getDeltaMovement().scale(4)).add(0, target.getBbHeight() * 0.5, 0);
        int count = spears.size(), launched = 0;
        for (int i = 0; i < count; i++) {
            if (!(server.getEntity(spears.get(i)) instanceof BloodSpearEntity spear) || spear.state() == BloodSpearEntity.FLYING) { launched++; continue; }
            Vec3 at = crown(i, count);
            spear.moveHeld(at); spear.point(aim.subtract(at));
            if (castTicks >= 30 && (castTicks - 30) / 2 >= i) { spear.launch(aim.subtract(at), target); playSound(UCDM.SCATHRAX_SPEAR.get(), 2, 1.1F); }
        }
        if (castTicks >= 30 && (launched >= count || castTicks > 30 + count * 2 + 8)) { spears.clear(); endCast(); }
    }
    private void dropSpears() {
        if (level() instanceof ServerLevel server)
            for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear && spear.state() != BloodSpearEntity.FLYING) spear.discard();
        spears.clear();
    }

    // --- Invisible Dimensional Cuts: one hand pointed for 1.3 s ---
    private void tickSlash(ServerLevel server, LivingEntity target) {
        if (slashDirection == null) {
            if (target == null) { endCast(); return; }
            slashCount = 5 + random.nextInt(7);
            playSound(UCDM.SAGEKI_SLASH.get(), 3, 0.5F);
        }
        int first = 6, last = 6 + 26;   // the 1.3 s he keeps the hand pointed
        if (target != null && target.isAlive() && castTicks <= last) {   // the hand follows the prey: every cut flies straight from it to the prey's body
            faceTarget(target.position());
            Vec3 aim = target.getBoundingBox().getCenter().subtract(hand(true));
            if (aim.lengthSqr() > 1.0E-4) slashDirection = aim.normalize();
        }
        if (slashDirection == null) slashDirection = getLookAngle();
        if (castTicks >= first && castTicks <= last) {
            int index = castTicks - first, spacing = Math.max(1, 26 / slashCount);
            if (index % spacing == 0 && index / spacing < slashCount) cut(server, index / spacing);
            if (castTicks % 3 == 0) server.sendParticles(ParticleTypes.REVERSE_PORTAL, hand(true).x, hand(true).y, hand(true).z, 4, 0.2, 0.2, 0.2, 0.02);
        }
        if (castTicks >= last + 6) endCast();
    }
    private void cut(ServerLevel server, int index) {
        // every cut flies straight at the prey from his pointed hand; only the angle of the blade turns from one to the next
        Vec3 origin = hand(true), direction = slashDirection;
        double roll = random.nextDouble() * Math.PI;
        double length = 40, halfWidth = 3;
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x);
        sideways = sideways.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : sideways.normalize();
        Vec3 up = direction.cross(sideways).normalize();
        Vec3 blade = sideways.scale(Math.cos(roll)).add(up.scale(Math.sin(roll))), normal = direction.cross(blade).normalize();
        boolean vertical = Math.abs(Math.sin(roll)) > 0.7071;
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 128,
                new SlashVisualPayload(origin, direction, (float) length, (float) halfWidth, vertical, false, SlashVisualPayload.INVISIBLE));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), this::canHurt)) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction), across = Math.abs(offset.dot(blade)), thick = Math.abs(offset.dot(normal));
            double size = Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2;
            if (forward >= 0 && forward <= length && across <= halfWidth + size && thick <= 1 + size) {
                victim.invulnerableTime = 0; harm(victim, skill("invisible_slash"));
            }
        }
        int carved = 0;   // the cut slices a thin plane through the terrain
        for (double d = 1; d <= length && carved < 240; d += 0.6)
            for (double a = -halfWidth; a <= halfWidth && carved < 240; a += 0.6) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(d)).add(blade.scale(a)));
                if (!server.hasChunkAt(pos)) continue;
                BlockState state = server.getBlockState(pos);
                if (ElectroniteEntity.breakable(server, pos, state) && !domainProtects(pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) carved++;
            }
        playSound(UCDM.SAGEKI_SLASH.get(), 2.5F, 0.9F + index * 0.05F);
    }

    // --- Bone Manipulation: telekinesis over mobs (never players) with up to 100 health ---
    private List<Mob> manipulable(ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24), e -> SagekiRules.plainMob(this, e) && e.getMaxHealth() <= skill("bone_max_health")
                && !(e instanceof ChupacabraEntity));
    }
    private void tickBones(ServerLevel server, LivingEntity target) {
        if (castTicks == 6) {
            List<Mob> mobs = manipulable(server);
            mobs.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
            for (Mob mob : mobs.subList(0, Math.min(8, mobs.size()))) {
                chosen.add(mob.getUUID());
                actions.put(mob.getUUID(), random.nextInt(5));   // 0 push, 1 pull, 2 hurl far, 3 throw up, 4 crush
                mob.setNoGravity(true);
            }
            if (chosen.isEmpty()) { endCast(); return; }
            playSound(UCDM.SAGEKI_BONES.get(), 3, 0.6F);
        }
        for (UUID id : chosen) {
            if (!(server.getEntity(id) instanceof Mob mob) || !mob.isAlive()) continue;
            int action = actions.getOrDefault(id, 0);
            server.sendParticles(BONE, mob.getX(), mob.getY(0.5), mob.getZ(), 2, mob.getBbWidth() * 0.5, mob.getBbHeight() * 0.4, mob.getBbWidth() * 0.5, 0);
            if (castTicks > 6 && castTicks < 12) { mob.setDeltaMovement(0, 0.12, 0); mob.hurtMarked = true; }   // lifted, bones creaking
            if (castTicks == 12) {
                mob.setNoGravity(action == 4);
                Vec3 away = mob.position().subtract(position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                Vec3 v = switch (action) {
                    case 0 -> away.scale(2.6).add(0, 0.5, 0);
                    case 1 -> away.scale(-2.0).add(0, 0.4, 0);
                    case 2 -> new Vec3(random.nextGaussian(), 0, random.nextGaussian()).normalize().scale(3.6).add(0, 1.0, 0);
                    case 3 -> new Vec3(0, 2.6, 0);
                    default -> Vec3.ZERO;
                };
                mob.setDeltaMovement(v); mob.hurtMarked = true;
                if (action != 4) mob.playSound(SoundEvents.BONE_BLOCK_BREAK, 1.5F, 0.6F);
            }
            if (action == 4 && castTicks >= 12) {   // crushed from inside: four squeezes are enough to kill
                mob.setDeltaMovement(Vec3.ZERO); mob.hurtMarked = true;
                if ((castTicks - 12) % 8 == 0 && (castTicks - 12) / 8 < 4) {
                    mob.invulnerableTime = 0;
                    mob.hurt(damageSources().mobAttack(this), mob.getMaxHealth() / 4F + 0.5F);
                    mob.playSound(SoundEvents.BONE_BLOCK_BREAK, 2, 0.4F + random.nextFloat() * 0.2F);
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), mob.getX(), mob.getY(0.5), mob.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                }
            }
        }
        if (castTicks >= 46) endCast();
    }
    private void releaseChosen() {
        if (!(level() instanceof ServerLevel server)) return;
        if (cast() == BONES) for (UUID id : chosen) if (server.getEntity(id) instanceof Mob mob) mob.setNoGravity(false);
        if (cast() == AMALGAM) for (UUID id : chosen) if (server.getEntity(id) instanceof Mob mob) mob.setNoGravity(false);
        chosen.clear(); actions.clear();
    }

    // --- Bone Spikes ---
    private void spikes(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 16, 20);
        for (int i = 0; i < victims.size(); i++) spike(server, victims.get(i), i, false);
        for (int i = 0; i < 6; i++) {   // and a ring of them around himself
            double a = i * Math.PI / 3 + random.nextDouble() * 0.4;
            Vec3 around = position().add(Math.cos(a) * (getBbWidth() / 2 + 2), 0, Math.sin(a) * (getBbWidth() / 2 + 2));
            Vec3 ground = BossMovement.nearbyLanding(server, this, around);
            spikeAt(server, ground == null ? around : ground, 2 + i, 4.5F, 0.7F, false);
        }
        playSound(UCDM.SAGEKI_SPIKES.get(), 5, 0.6F);
    }
    private void spike(ServerLevel server, LivingEntity victim, int delay, boolean domainOnly) {
        spikeAt(server, groundUnder(server, victim.position()), delay, 6.5F + random.nextFloat() * 1.5F, 1.0F, domainOnly);
    }
    private static Vec3 groundUnder(ServerLevel server, Vec3 at) {
        BlockPos below = BlockPos.containing(at).below();
        for (int i = 0; i < 6 && server.getBlockState(below).isAir() && below.getY() > server.getMinBuildHeight(); i++) below = below.below();
        return new Vec3(at.x, below.getY() + 1, at.z);
    }
    private void spikeAt(ServerLevel server, Vec3 at, int delay, float height, float radius, boolean domainOnly) {
        var spike = UCDM.BONE_SPIKE.get().create(server); if (spike == null) return;
        spike.setup(this, delay, height, radius, domainOnly ? skill("domain_spikes") : skill("bone_spikes"), domainOnly);
        spike.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        server.addFreshEntity(spike);
    }

    // --- The Chupacabras ---
    private int summonLeft;
    private void summon(ServerLevel server, int total) {
        if (total > 0) summonLeft = total;
        for (int i = 0; i < 2 && summonLeft > 0; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = getBbWidth() / 2 + 3 + random.nextDouble() * 6;
            Vec3 ground = BossMovement.nearbyLanding(server, this, position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
            if (ground == null) ground = position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            pool(server, ground.add(0, 0.05, 0), Direction.UP, 1.3F, 40);
            ChupacabraEntity chupacabra = SagekiRules.spawnServant(server, this, ground);
            if (chupacabra != null) {
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, ground.x, ground.y + 0.5, ground.z, 25, 0.5, 0.5, 0.5, 0.15);
                chupacabra.playSound(SoundEvents.ZOGLIN_ANGRY, 1, 0.7F);
            }
            summonLeft--;
        }
    }
    List<ChupacabraEntity> servants(ServerLevel server) {
        return server.getEntitiesOfClass(ChupacabraEntity.class, getBoundingBox().inflate(48), e -> e.isAlive() && SagekiRules.serves(e, this));
    }
    private int amalgams(ServerLevel server) {
        return server.getEntitiesOfClass(AmalgamEntity.class, getBoundingBox().inflate(64), e -> e.isAlive() && SagekiRules.serves(e, this)).size();
    }
    /** Natural chupacabras nearby join him; the whole court hunts whatever he hunts. */
    private void rallyCourt(ServerLevel server, LivingEntity target) {
        if (!Config.SAGEKI.passive("chupacabra_court")) return;
        for (ChupacabraEntity chupacabra : server.getEntitiesOfClass(ChupacabraEntity.class, getBoundingBox().inflate(32), e -> e.isAlive() && SagekiRules.master(e) == null)) {
            SagekiRules.enlist(chupacabra, this);
            server.sendParticles(BLOOD, chupacabra.getX(), chupacabra.getY() + 1, chupacabra.getZ(), 10, 0.3, 0.3, 0.3, 0);
        }
        if (target == null) return;
        for (ChupacabraEntity chupacabra : servants(server)) {
            LivingEntity theirs = chupacabra.getTarget();
            if (theirs == null || !theirs.isAlive() || SagekiRules.allied(chupacabra, theirs)) chupacabra.setTarget(target);
        }
    }

    // --- Hematophagous Transfiguration ---
    boolean transfigurable(LivingEntity victim) {
        return SagekiRules.plainMob(this, victim) && !(victim instanceof ChupacabraEntity) && victim.getHealth() <= skill("transfigure_max_health");
    }
    private LivingEntity weakMobNear(ServerLevel server) {
        return server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(6), this::transfigurable).stream()
                .min((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this))).orElse(null);
    }
    /** His touch turns the creature into chupacabras: one for every 20 points of its base health, up to six. */
    void transfigure(LivingEntity victim) {
        if (!(level() instanceof ServerLevel server)) return;
        int count = Mth.clamp((int) Math.ceil(victim.getMaxHealth() / 20F), 1, 6);
        Vec3 at = victim.position();
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, at.x, at.y + victim.getBbHeight() * 0.5, at.z, 60, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.2);
        server.sendParticles(BLOOD, at.x, at.y + victim.getBbHeight() * 0.5, at.z, 30, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.1);
        victim.playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 2, 0.5F);
        victim.discard();
        for (int i = 0; i < count; i++) SagekiRules.spawnServant(server, this, at.add(random.nextGaussian() * 0.6, 0, random.nextGaussian() * 0.6));
    }

    // --- Perfect Defense: a pool of blood for a few seconds ---
    void startPuddle(ServerLevel server) {
        if (flag(PUDDLE) || !Config.SAGEKI.passive("perfect_defense")) return;
        if (isCasting()) endCast();
        if (flag(FLYING)) land();
        // the tentacles he was driving fall apart with him
        for (RottenTentacleEntity tentacle : server.getEntitiesOfClass(RottenTentacleEntity.class, getBoundingBox().inflate(32), t -> t.owner() == this)) tentacle.discard();
        setFlag(PUDDLE, true); puddleTicks = PUDDLE_TICKS;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(PUDDLE_SPEED))
            speed.addTransientModifier(new AttributeModifier(PUDDLE_SPEED, skill("puddle_speed") - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        playSound(UCDM.SAGEKI_PUDDLE.get(), 4, 0.6F);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 2, getZ(), 120, 1.6, 1.5, 1.6, 0.2);
    }
    private void endPuddle(ServerLevel server) {
        setFlag(PUDDLE, false);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(PUDDLE_SPEED);
        playSound(UCDM.SAGEKI_PUDDLE.get(), 4, 0.9F);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 1, getZ(), 80, 1.6, 0.6, 1.6, 0.3);
        globalCooldown = Math.min(globalCooldown, 6);
    }
    private int puddleCooldown;

    // --- Bizarre Amalgam ---
    private void tickAmalgam(ServerLevel server) {
        if (castTicks == 1) {
            castPoint = local(0, 0, getBbWidth() / 2 + 5);
            Vec3 ground = BossMovement.nearbyLanding(server, this, castPoint);
            if (ground != null) castPoint = ground;
            List<ChupacabraEntity> court = servants(server);
            court.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
            for (ChupacabraEntity chupacabra : court.subList(0, Math.min(8, court.size()))) { chosen.add(chupacabra.getUUID()); chupacabra.setNoGravity(true); }
            if (chosen.size() < 8) { endCast(); return; }
            pool(server, castPoint.add(0, 0.05, 0), Direction.UP, 3.5F, 60);
            playSound(UCDM.AMALGAM_SQUELCH.get(), 4, 0.5F);
        }
        if (castPoint == null) { endCast(); return; }
        faceTarget(castPoint);
        Vec3 heart = castPoint.add(0, 1.5, 0);
        for (UUID id : chosen) {   // dragged through the air into one heap of flesh
            if (!(server.getEntity(id) instanceof Mob chupacabra) || !chupacabra.isAlive()) continue;
            Vec3 step = heart.subtract(chupacabra.position());
            chupacabra.setPos(chupacabra.position().add(step.scale(Math.min(1, 0.12 + castTicks * 0.004))));
            chupacabra.setDeltaMovement(Vec3.ZERO); chupacabra.hurtMarked = true; chupacabra.getNavigation().stop();
            if (castTicks % 3 == 0) drain(server, chupacabra.position().add(0, 0.5, 0), heart, 2);
        }
        if (castTicks % 4 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, heart.x, heart.y, heart.z, 15, 1, 1, 1, 0.05);
        if (castTicks == 32) {
            int fused = 0;
            for (UUID id : chosen) if (server.getEntity(id) instanceof Mob chupacabra && chupacabra.isAlive()) { chupacabra.discard(); fused++; }
            chosen.clear();
            if (fused > 0) {
                var amalgam = UCDM.AMALGAM.get().create(server);
                if (amalgam != null) {
                    amalgam.moveTo(castPoint.x, castPoint.y, castPoint.z, yBodyRot, 0);
                    amalgam.serve(this);
                    server.addFreshEntity(amalgam);
                }
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, heart.x, heart.y, heart.z, 150, 1.5, 1.5, 1.5, 0.3);
                server.sendParticles(ParticleTypes.EXPLOSION, heart.x, heart.y, heart.z, 2, 0.5, 0.5, 0.5, 0);
                playSound(UCDM.AMALGAM_SQUELCH.get(), 5, 0.4F);
            }
        }
        if (castTicks >= 40) endCast();
    }

    // --- Final Act: Ideal Form (its shell is also restored where something turned it, or the floor, to air) ---
    private void openDomain(ServerLevel server) {
        domainCenter = Vec3.atCenterOf(BlockPos.containing(position().add(0, 1, 0)));   // on a block centre, so the sphere is symmetric
        domainShell.clear(); shellToClose.clear(); shellLaid = 0;
        BlockPos center = BlockPos.containing(domainCenter);
        int r = DOMAIN_RADIUS;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r - 1, -r - 1, -r - 1), center.offset(r + 1, r + 1, r + 1))) {
            double d = Math.sqrt(pos.distToCenterSqr(domainCenter));
            if (d < r - 0.5 || d >= r + 0.5 || pos.getY() < server.getMinBuildHeight() || pos.getY() >= server.getMaxBuildHeight()) continue;
            shellToClose.add(pos.immutable());
        }
        // the sphere does not appear at once: it grows from the ring around him (the equator) and closes over the top and under the bottom
        shellToClose.sort(java.util.Comparator.comparingDouble(pos -> Math.abs(pos.getCenter().y - domainCenter.y)));
        floorToCover.clear(); domainFloor.clear(); floorLaid = 0; domainSpikeTimer = SHELL_CLOSE_TICKS;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, 0, r)))   // the ground under him: solid blocks open to the air, inside the shell
            if (pos.getCenter().distanceTo(domainCenter) < r - 0.5 && floorCandidate(server, pos)) floorToCover.add(pos.immutable());
        floorToCover.sort(java.util.Comparator.comparingDouble(pos -> Math.hypot(pos.getX() + 0.5 - domainCenter.x, pos.getZ() + 0.5 - domainCenter.z)));
        setFlag(DOMAIN_OPEN, true); domainTicks = DOMAIN_TICKS; OPEN_DOMAINS.add(this);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        float bonus = skill("domain_bonus_percent") / 100F;
        if (speed != null && !speed.hasModifier(DOMAIN_SPEED)) speed.addTransientModifier(new AttributeModifier(DOMAIN_SPEED, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && !damage.hasModifier(DOMAIN_STRENGTH)) damage.addTransientModifier(new AttributeModifier(DOMAIN_STRENGTH, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        server.sendParticles(ParticleTypes.FLASH, domainCenter.x, domainCenter.y, domainCenter.z, 1, 0, 0, 0, 0);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, domainCenter.x, domainCenter.y, domainCenter.z, 400, r * 0.5, r * 0.5, r * 0.5, 0.4);
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 6, 0.5F);
        playSound(UCDM.SAGEKI_ROAR.get(), 6, 0.45F);
    }
    public boolean insideDomain(Entity entity) {
        return domainCenter != null && entity.getBoundingBox().getCenter().distanceToSqr(domainCenter) < (DOMAIN_RADIUS - 0.5) * (DOMAIN_RADIUS - 0.5);
    }
    private static boolean floorCandidate(ServerLevel server, BlockPos pos) {
        if (pos.getY() < server.getMinBuildHeight() || !server.hasChunkAt(pos)) return false;
        BlockState state = server.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.BEDROCK) || state.is(Blocks.NETHER_WART_BLOCK) || state.is(UCDM.BLOODBONE.get()) || state.getDestroySpeed(server, pos) < 0
                || server.getBlockEntity(pos) != null || !state.isCollisionShapeFullBlock(server, pos)) return false;
        BlockPos above = pos.above();
        return server.getBlockState(above).getCollisionShape(server, above).isEmpty();
    }
    /** Turns the floor to nether wart from his feet outward, at the pace the shell closes. */
    private void coverFloor(ServerLevel server) {
        if (floorLaid >= floorToCover.size()) return;
        int elapsed = DOMAIN_TICKS - domainTicks;
        double reach = Math.min(1, elapsed / (double) SHELL_CLOSE_TICKS) * (DOMAIN_RADIUS + 0.5);
        BlockState wart = Blocks.NETHER_WART_BLOCK.defaultBlockState();
        while (floorLaid < floorToCover.size()) {
            BlockPos pos = floorToCover.get(floorLaid);
            if (Math.hypot(pos.getX() + 0.5 - domainCenter.x, pos.getZ() + 0.5 - domainCenter.z) > reach) break;
            floorLaid++;
            if (!floorCandidate(server, pos)) continue;
            domainShell.put(pos, server.getBlockState(pos));
            server.setBlock(pos, wart, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            domainFloor.add(pos);
            if ((floorLaid & 15) == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wart), pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.05);
        }
        if (elapsed % 5 == 0) playSound(SoundEvents.WART_BLOCK_PLACE, 5, 0.5F + random.nextFloat() * 0.2F);
    }
    /** Every second or so one to three spikes shoot out of random spots of the floor; only now and then one aims under somebody. */
    private void domainSpikes(ServerLevel server, List<LivingEntity> inside) {
        if (--domainSpikeTimer > 0 || flag(PUDDLE)) return;
        domainSpikeTimer = 14 + random.nextInt(20);
        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            Vec3 at;
            if (!inside.isEmpty() && random.nextFloat() < 0.15F) at = groundUnder(server, inside.get(random.nextInt(inside.size())).position());
            else if (!domainFloor.isEmpty()) at = Vec3.atBottomCenterOf(domainFloor.get(random.nextInt(domainFloor.size())).above());
            else continue;
            spikeAt(server, at, 16, 5F + random.nextFloat() * 3F, 1.0F, true);   // the floor bubbles for almost a second before it strikes
        }
    }
    /** Lays the shell blocks up to the latitude the closing sphere has reached by now. */
    private void closeShell(ServerLevel server) {
        if (shellLaid >= shellToClose.size()) return;
        int elapsed = DOMAIN_TICKS - domainTicks;
        double reach = Math.sin(Math.min(1, elapsed / (double) SHELL_CLOSE_TICKS) * Math.PI / 2) * (DOMAIN_RADIUS + 0.5);
        BlockState shell = UCDM.BLOODBONE.get().defaultBlockState();
        int before = shellLaid;
        while (shellLaid < shellToClose.size() && Math.abs(shellToClose.get(shellLaid).getCenter().y - domainCenter.y) <= reach) {
            BlockPos pos = shellToClose.get(shellLaid++);
            if (!server.hasChunkAt(pos)) continue;
            BlockState old = server.getBlockState(pos);
            if (old.is(Blocks.BEDROCK) || old.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null || old.is(shell.getBlock())) continue;
            domainShell.put(pos, old);
            server.setBlock(pos, shell, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if ((shellLaid & 7) == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
        }
        if (shellLaid > before && elapsed % 4 == 0) playSound(SoundEvents.BONE_BLOCK_PLACE, 6, 0.4F + elapsed / (float) SHELL_CLOSE_TICKS * 0.5F);
        if (shellLaid >= shellToClose.size()) {   // sealed
            shellToClose.clear(); shellLaid = 0;
            playSound(SoundEvents.WARDEN_SONIC_BOOM, 6, 0.4F);
            server.sendParticles(ParticleTypes.FLASH, domainCenter.x, domainCenter.y, domainCenter.z, 1, 0, 0, 0, 0);
        }
    }
    private void tickDomain(ServerLevel server) {
        if (domainCenter == null) { closeDomain(server); return; }
        domainTicks--;
        closeShell(server);
        coverFloor(server);
        List<LivingEntity> inside = server.getEntitiesOfClass(LivingEntity.class, new AABB(domainCenter, domainCenter).inflate(DOMAIN_RADIUS), e -> canHurt(e) && insideDomain(e));
        if (domainTicks <= 0 || inside.isEmpty() && domainTicks < DOMAIN_TICKS - SHELL_CLOSE_TICKS) { closeDomain(server); return; }
        domainSpikes(server, inside);
        if (domainTicks % 4 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, domainCenter.x, domainCenter.y, domainCenter.z, 10, DOMAIN_RADIUS * 0.4, DOMAIN_RADIUS * 0.3, DOMAIN_RADIUS * 0.4, 0.02);
    }
    private void closeDomain(ServerLevel server) {
        OPEN_DOMAINS.remove(this);
        BlockState shell = UCDM.BLOODBONE.get().defaultBlockState();
        for (var entry : domainShell.entrySet()) {   // the shell and the nether wart floor go back to what they were
            BlockPos pos = entry.getKey();
            if (!server.hasChunkAt(pos)) continue;
            BlockState now = server.getBlockState(pos);
            if (now.is(shell.getBlock()) || now.is(Blocks.NETHER_WART_BLOCK) || now.isAir()) server.setBlock(pos, entry.getValue(), Block.UPDATE_ALL);
        }
        if (domainCenter != null) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shell), domainCenter.x, domainCenter.y, domainCenter.z, 300, DOMAIN_RADIUS * 0.6, DOMAIN_RADIUS * 0.6, DOMAIN_RADIUS * 0.6, 0.2);
            playSound(SoundEvents.BONE_BLOCK_BREAK, 6, 0.4F);
        }
        domainShell.clear(); shellToClose.clear(); shellLaid = 0; floorToCover.clear(); domainFloor.clear(); floorLaid = 0; domainCenter = null; setFlag(DOMAIN_OPEN, false); domainTicks = 0;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED); if (speed != null) speed.removeModifier(DOMAIN_SPEED);
        var damage = getAttribute(Attributes.ATTACK_DAMAGE); if (damage != null) damage.removeModifier(DOMAIN_STRENGTH);
    }

    // --- Rush and Leap (his own animations) ---
    public static final int RUSH_LAUNCH = 8, LEAP_LAUNCH = 12, LEAP_RECOVERY = 14;
    /** Blocks per tick of the rush: as fast as his gallop can still be followed. */
    private static final double RUSH_SPEED = 0.95;
    private int leapRecovery;
    private void tickRush(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive() || castTicks > 60) { endCast(); return; }
        turnToward(target.position(), 12);
        if (castTicks < RUSH_LAUNCH) return;   // crouching to launch
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot).scale(RUSH_SPEED);
        AABB swept = getBoundingBox().expandTowards(ahead).setMinY(getY() + 0.3);
        if (!server.noCollision(this, swept.deflate(1.0E-5))) carve(server, swept, 80);
        move(MoverType.SELF, new Vec3(ahead.x, getDeltaMovement().y, ahead.z));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), e -> canHurt(e) && !rushed.contains(e.getUUID()))) {
            rushed.add(victim.getUUID());
            victim.invulnerableTime = 0; harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6F / strength());
            victim.setDeltaMovement(ahead.x * 2, 0.9, ahead.z * 2); victim.hurtMarked = true;
        }
        if (castTicks % 3 == 0) {
            BlockState below = server.getBlockState(blockPosition().below());
            if (!below.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.2, getZ(), 10, 1.2, 0.1, 1.2, 0.1);
        }
        if (withinReach(target)) { doHurtTarget(target); endCast(); }
    }
    private void tickLeap(ServerLevel server, LivingEntity target) {
        if (leapRecovery > 0) {   // on the ground again: he takes the weight of the fall before moving on
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (--leapRecovery == 0) endCast();
            return;
        }
        if (target == null || !target.isAlive()) { if (onGround()) endCast(); else if (castTicks > 44) endCast(); return; }
        if (castTicks <= LEAP_LAUNCH) faceTarget(target.position());
        if (castTicks == LEAP_LAUNCH) {
            Vec3 to = target.position().subtract(position());
            double horizontal = Math.sqrt(to.x * to.x + to.z * to.z), time = 16;
            setDeltaMovement(to.x / time, Mth.clamp(to.y / time + 0.08 * time / 2, 0.6, 2.2), to.z / time); hurtMarked = true;
            playSound(UCDM.SAGEKI_ROAR.get(), 3, 0.9F);
            castPoint = position();
            if (horizontal < 1) castPoint = null;
        }
        if (castTicks > 16 && (onGround() || castTicks > 44)) {
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4), this::canHurt)) {
                victim.invulnerableTime = 0; harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8F / strength());
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 1.0E-4) { away = away.normalize(); victim.setDeltaMovement(away.x * 1.5, 0.7, away.z * 1.5); victim.hurtMarked = true; }
            }
            BlockState below = server.getBlockState(blockPosition().below());
            if (!below.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.2, getZ(), 60, 3, 0.2, 3, 0.2);
            playSound(SoundEvents.HOSTILE_BIG_FALL, 5, 0.5F);
            fallDistance = 0; leapRecovery = LEAP_RECOVERY; setDeltaMovement(0, getDeltaMovement().y, 0);
        }
    }

    // --- Blood Absorption ---
    private boolean hasPools(ServerLevel server) {
        return !server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(24), p -> p.absorbable() && p.distanceToSqr(this) <= 24 * 24).isEmpty();
    }
    /** Victims' pools within 24 blocks are drained into his jaws and heal him (three times as fast while he inhales them). */
    private void absorbPools(ServerLevel server, int rate) {
        if (!Config.SAGEKI.passive("blood_absorption")) return;
        Vec3 into = mouth();
        for (BloodPoolEntity pool : server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(24), p -> p.absorbable() && p.distanceToSqr(this) <= 24 * 24)) {
            heal(skill("pool_absorption") / 2 * rate);
            drain(server, pool.position().add(0, 0.2, 0), into, 4 * rate);
            for (int i = 0; i < rate; i++) pool.shrink(0.85F);
        }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (portalStart != null && !source.is(DamageTypes.GENERIC_KILL)) return false;   // inside a pool
        Entity attacker = source.getEntity();
        if (Config.SAGEKI.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FLY_INTO_WALL)
                || attacker == this || attacker != null && SagekiRules.allied(this, attacker))) return false;
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, damage);
        boolean projectile = source.getDirectEntity() instanceof Projectile || source.is(DamageTypeTags.IS_PROJECTILE);
        if (flag(PUDDLE) && (projectile || random.nextFloat() < 0.5F)) {   // Perfect Defense: everything thrown and half of every blow slips through the blood
            if (level() instanceof ServerLevel server) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.3, getZ(), 15, 1, 0.1, 1, 0.1);
            return false;
        }
        if (domainOpen()) damage /= strength();
        boolean hit = super.hurt(source, damage);
        if (hit) {
            BossTargeting.revealAggressor(this, source);
            // the Perfect Defense answers projectiles and heavy blows
            if (level() instanceof ServerLevel server && puddleCooldown <= 0 && !flag(PUDDLE) && cast() != DOMAIN && cast() != AMALGAM
                    && (projectile ? random.nextFloat() < 0.35F : random.nextFloat() < 0.08F)) { startPuddle(server); puddleCooldown = 300; }
        }
        return hit;
    }
    @Override public void aiStep() { super.aiStep(); if (puddleCooldown > 0) puddleCooldown--; }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.SAGEKI.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.SAGEKI.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public boolean isPushable() { return false; }
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SAGEKI, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SAGEKI_DEATH.get(); }
    @Override protected SoundEvent getAmbientSound() { return flag(PUDDLE) ? null : UCDM.SAGEKI_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 3F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SAGEKI_HURT.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 25) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "sageki_kyiozaki"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear();
        if (level() instanceof ServerLevel server) {
            if (reason.shouldDestroy()) { finishPortal(); dropSpears(); releaseChosen(); }
            if (reason.shouldDestroy() && domainOpen()) closeDomain(server);
            OPEN_DOMAINS.remove(this);
        }
        bossBar.removeAllPlayers(); super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putBoolean("Flying", flag(FLYING));
        if (portalStart != null) {   // saved inside a portal: come back out on solid ground
            Vec3 safe = portalExit != null && castTicks > PORTAL_SINK && !portalAerial ? portalExit : portalStart;
            tag.putDouble("PortalSafeX", safe.x); tag.putDouble("PortalSafeY", safe.y); tag.putDouble("PortalSafeZ", safe.z);
        }
        if (!domainShell.isEmpty()) {   // the shell is always restored, even if the world closes inside the domain
            ListTag shell = new ListTag();
            for (var entry : domainShell.entrySet()) {
                CompoundTag block = new CompoundTag();
                block.put("Pos", NbtUtils.writeBlockPos(entry.getKey())); block.put("State", NbtUtils.writeBlockState(entry.getValue()));
                shell.add(block);
            }
            tag.put("DomainShell", shell);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.getBoolean("Flying")) { setFlag(FLYING, true); setNoGravity(true); }
        if (tag.contains("PortalSafeX")) { setPos(tag.getDouble("PortalSafeX"), tag.getDouble("PortalSafeY"), tag.getDouble("PortalSafeZ")); noPhysics = false; setNoGravity(flag(FLYING)); }
        if (tag.contains("DomainShell")) {   // the domain does not survive a reload: its shell is put back the way it was
            var lookup = level().registryAccess().lookupOrThrow(Registries.BLOCK);
            for (Tag entry : tag.getList("DomainShell", Tag.TAG_COMPOUND)) {
                CompoundTag block = (CompoundTag) entry;
                NbtUtils.readBlockPos(block, "Pos").ifPresent(pos -> domainShell.put(pos, NbtUtils.readBlockState(lookup, block.getCompound("State"))));
            }
            restoreShellLater = true;
        }
    }
    private boolean restoreShellLater;
    @Override public void baseTick() {
        super.baseTick();
        if (restoreShellLater && level() instanceof ServerLevel server) { restoreShellLater = false; closeDomain(server); }
    }
}
