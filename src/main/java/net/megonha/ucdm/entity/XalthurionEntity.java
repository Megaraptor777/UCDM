package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Mob;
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
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Xal'thurion, the Elder of Humanity: a four-armed, four-legged giant of gold and black with a crown of horns and six
 * eyes. It heals without pause and tears through anything but bedrock to reach its prey, and no demon of the Pentagon
 * nor any Primordial Demon will ever raise a hand against it. It burns up to six foes with black-and-yellow Death Rays
 * from its eyes, hurls itself across the field almost like a teleport, bursts in a Demonic Explosion, throws its prey
 * around with its mind, calls one of the five Pentagon Demons to its side and Dissects everything around it with
 * black, gold-rimmed cuts.
 */
public class XalthurionEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.XALTHURION, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.XALTHURION_LAUGH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(XalthurionEntity.class, EntityDataSerializers.INT);
    public static final int DEATH_RAY = 1, LEAP = 2, BLAST = 3, TELEKINESIS = 4, PENTAGON = 5, DISSECT = 6, ABILITY_COUNT = 7;
    public static final int RAY_START = 20, RAY_END = 60, RAY_CAST = 68, RAY_TARGETS = 6;
    public static final int LEAP_WINDUP = 8, LEAP_FLIGHT = 6, LEAP_CAST = 24, BLAST_AT = 30, BLAST_CAST = 46;
    public static final int TELE_GRAB = 10, TELE_THROW = 36, TELE_CAST = 46, TELE_TARGETS = 4;
    public static final int PENTAGON_RISE = 35, PENTAGON_CAST = 55, DISSECT_FIRST = 10, DISSECT_EVERY = 3;
    static final double RAY_RANGE = 48, BLAST_RADIUS = 8, TELE_RANGE = 24, SLASH_LENGTH = 24, SLASH_HALF_WIDTH = 2.6;
    public static final int THROW_UP = 0, THROW_AWAY = 1, THROW_PULL = 2;
    /** Model pixels to blocks: the model is drawn at twice its size. */
    static final double PX = 2 / 16.0;
    /** The six eyes (Blockbench x and y, in pixels): three down each side of the face, which is 17 px ahead of its feet. */
    static final double[][] EYES = {{4, 79.8}, {-4, 79.8}, {4, 75.8}, {-4, 75.8}, {4, 71.8}, {-4, 71.8}};

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), castAnimation = new AnimationState();
    /** Client: the cast being animated (kept after it ends, so the pose can blend out). */
    public int shownCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, idleTicks, slashes;
    private long nextBreak;
    private Vec3 leapStart, leapEnd;
    private final List<LivingEntity> rayVictims = new ArrayList<>(), held = new ArrayList<>();
    private final List<Vec3> holdPoints = new ArrayList<>();
    private final List<Integer> throwModes = new ArrayList<>();

    public XalthurionEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1000; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2600).add(Attributes.ATTACK_DAMAGE, 280)
                .add(Attributes.ARMOR, 20).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public boolean isLeaping() { return leapStart != null; }
    public int castTicks() { return castTicks; }
    float skill(String name) { return Config.XALTHURION.skill(name); }
    boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.55F); playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    public Vec3 eye(int index) { return local(EYES[index][0] * PX, EYES[index][1] * PX, 17.4 * PX); }
    /** The tip of a horn (the right one at Blockbench x 28, the left at -27, 91 px up and 11 px ahead). */
    public Vec3 horn(boolean right) { return local((right ? 28 : -27) * PX, 91 * PX, 11 * PX); }
    Vec3 chest() { return local(0, 55 * PX, 10 * PX); }
    Vec3 core() { return position().add(0, getBbHeight() * 0.45, 0); }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if (isCasting() && !isLeaping()) setDeltaMovement(0, getDeltaMovement().y, 0);
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        heal(Config.XALTHURION.regeneration() / 20F);   // continuous: a little every tick
        if (tickCount % 20 == 0) hunt(server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null) { if (!isNoAi()) prowl(); return; }
        idleTicks = 0;
        if (isNoAi()) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() && !isCasting(), tickCount);
        if (cast() != 0 && (cast() != shownCast || !castAnimation.isStarted())) { shownCast = cast(); castAnimation.start(tickCount); }
        if (cast() == 0 && castAnimation.isStarted()) castAnimation.stop();
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        if (cast() != 0) castTicks++; else castTicks = 0;
        // Black motes drift off its body and a few golden sparks rise from the horns.
        if (random.nextInt(3) == 0) level().addParticle(XalthurionRules.BLACK, getRandomX(0.6), getY() + random.nextDouble() * getBbHeight() * 0.8, getRandomZ(0.6), 0, 0.02, 0);
        if (random.nextInt(5) == 0) { Vec3 tip = horn(random.nextBoolean()); level().addParticle(ParticleTypes.WAX_ON, tip.x, tip.y, tip.z, 0, 0.03, 0); }
        if (cast() == DEATH_RAY && castTicks < RAY_START)
            for (int i = 0; i < 6; i++) { Vec3 e = eye(i); level().addParticle(XalthurionRules.YELLOW, e.x, e.y, e.z, 0, 0, 0); }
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
    private boolean hasNearbyPlayer(ServerLevel server) {
        return !server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(64), e -> BossTargeting.canTrack(this, e)).isEmpty();
    }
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
        boolean visible = hasLineOfSight(target);
        long near = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e)).size();
        if (near > 0 && ready(BLAST) && (near >= 2 || random.nextFloat() < 0.3F)) begin(BLAST, 420);
        else if (ready(PENTAGON) && XalthurionRules.servant(this, server) == null && random.nextFloat() < 0.12F) begin(PENTAGON, 1500);
        else if (distance <= SLASH_LENGTH - 2 && ready(DISSECT) && random.nextFloat() < 0.35F) beginDissect();
        else if (visible && distance <= RAY_RANGE - 4 && ready(DEATH_RAY) && random.nextFloat() < 0.35F) begin(DEATH_RAY, 280);
        else if (visible && distance <= TELE_RANGE && ready(TELEKINESIS) && random.nextFloat() < 0.3F) begin(TELEKINESIS, 300);
        else if (ready(LEAP) && (distance > 12 || target.getY() - getY() > 5 || !withinReach(target) && getNavigation().isDone()) && random.nextFloat() < 0.5F) startLeap(server, target);
        else if (ready(LEAP) && random.nextFloat() < 0.06F) startLeap(server, target);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case DEATH_RAY -> playSound(UCDM.XALTHURION_DEATH_RAY.get(), 4, 1);
            case BLAST -> playSound(UCDM.XALTHURION_BLAST.get(), 5, 1);
            case TELEKINESIS -> playSound(UCDM.XALTHURION_TELEKINESIS.get(), 4, 1);
            case PENTAGON -> playSound(UCDM.XALTHURION_PENTAGON.get(), 5, 1);
            default -> { }
        }
    }
    void beginDissect() { begin(DISSECT, 220); slashes = 6 + random.nextInt(6); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case LEAP -> tickLeap(server);
            case BLAST -> tickBlast(server);
            case TELEKINESIS -> tickTelekinesis(server, target);
            case PENTAGON -> tickPentagon(server, target);
            case DISSECT -> tickDissect(server, target);
            case DEATH_RAY -> {
                if (target == null || !target.isAlive()) { endCast(); return; }
                faceTarget(target); tickRay(server, target);
            }
            default -> endCast();
        }
    }
    void endCast() { finishLeap(); releaseHeld(); entityData.set(CAST, 0); globalCooldown = 16; rayVictims.clear(); }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    /** The target and the nearest other foes around it, up to {@code max}. */
    List<LivingEntity> foesAround(ServerLevel server, LivingEntity target, double radius, double range, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= range * range));
        list.sort(Comparator.comparingDouble(a -> a.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }

    // --- Death Ray ---
    private void tickRay(ServerLevel server, LivingEntity target) {
        if (castTicks < RAY_START) {   // the six eyes kindle, gold light gathering over the black
            if (castTicks % 2 == 0) for (int i = 0; i < 6; i++) { Vec3 e = eye(i); server.sendParticles(XalthurionRules.YELLOW, e.x, e.y, e.z, 1, 0.15, 0.15, 0.15, 0); }
            return;
        }
        if (castTicks == RAY_START) { rayVictims.clear(); rayVictims.addAll(foesAround(server, target, 16, RAY_RANGE, RAY_TARGETS)); }
        if (castTicks <= RAY_END) {
            List<LivingEntity> burned = new ArrayList<>();
            for (int i = 0; i < 6 && !rayVictims.isEmpty(); i++) {
                LivingEntity victim = rayVictims.get(i % rayVictims.size());
                if (ray(server, i, victim) && !burned.contains(victim)) burned.add(victim);
            }
            for (LivingEntity victim : burned) {   // 25 damage and wither per tick for each victim, ignoring its invulnerability frames
                victim.invulnerableTime = 0;
                if (victim.hurt(EnergyBeams.source(this), skill("death_ray"))) victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), this);
            }
        }
        if (castTicks >= RAY_CAST) endCast();
    }
    /** One eye's beam, refreshed every tick; true if it reaches its victim. */
    boolean ray(ServerLevel server, int eyeIndex, LivingEntity victim) {
        Vec3 from = eye(eyeIndex), aim = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
        BlockHitResult block = server.clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean clear = victim.isAlive() && block.getType() == HitResult.Type.MISS && from.distanceToSqr(aim) <= RAY_RANGE * RAY_RANGE;
        Vec3 end = clear ? aim : block.getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.DEATH_RAY,
                ElectroniteArcPayload.EYE + eyeIndex, clear ? victim.getId() : -1, from, end, 3));
        if (castTicks % 3 == eyeIndex % 3) server.sendParticles(XalthurionRules.BLACK, end.x, end.y, end.z, 2, 0.2, 0.2, 0.2, 0.02);
        return clear;
    }

    // --- Temporal Leap ---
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
        return true;
    }
    private void tickLeap(ServerLevel server) {
        if (leapStart == null) { endCast(); return; }
        if (castTicks < LEAP_WINDUP) { setDeltaMovement(0, getDeltaMovement().y, 0); return; }
        if (castTicks == LEAP_WINDUP) { playSound(UCDM.XALTHURION_LEAP.get(), 4, 1); noPhysics = true; setNoGravity(true); }
        int flight = castTicks - LEAP_WINDUP;
        if (flight <= LEAP_FLIGHT) {
            double t = flight / (double) LEAP_FLIGHT, eased = 1 - Math.pow(1 - t, 3);
            Vec3 previous = position(), flat = leapStart.lerp(leapEnd, eased);
            setPos(flat.x, Mth.lerp(eased, leapStart.y, leapEnd.y) + Math.sin(Math.PI * t) * 3, flat.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
            Vec3 dir = leapEnd.subtract(leapStart);
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90);
            setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
            for (int i = 0; i < 6; i++) {   // a trail of black after-images shot through with gold
                Vec3 p = previous.lerp(position(), i / 6.0).add(0, getBbHeight() * 0.4, 0);
                server.sendParticles(XalthurionRules.BLACK, p.x, p.y, p.z, 8, getBbWidth() * 0.3, getBbHeight() * 0.3, getBbWidth() * 0.3, 0.02);
                server.sendParticles(XalthurionRules.YELLOW, p.x, p.y, p.z, 3, getBbWidth() * 0.25, getBbHeight() * 0.25, getBbWidth() * 0.25, 0);
            }
            if (flight == LEAP_FLIGHT) {
                finishLeap();
                server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 4, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0);
                server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(blockPosition().below())),
                        getX(), getY() + 0.2, getZ(), 40, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0.2);
                playSound(SoundEvents.RAVAGER_STEP, 4, 0.5F);
            }
        }
        if (castTicks >= LEAP_CAST) { entityData.set(CAST, 0); globalCooldown = 6; }
    }
    private void finishLeap() {
        if (leapStart == null) return;
        if (castTicks > LEAP_WINDUP && leapEnd != null) setPos(leapEnd);
        leapStart = null; leapEnd = null;
        noPhysics = false; setNoGravity(false); fallDistance = 0;
    }

    // --- Demonic Explosion ---
    private boolean blastReaches(LivingEntity victim) {
        Vec3 center = core(); AABB box = victim.getBoundingBox();
        double dx = Math.max(box.minX - center.x, Math.max(0, center.x - box.maxX)), dy = Math.max(box.minY - center.y, Math.max(0, center.y - box.maxY)),
                dz = Math.max(box.minZ - center.z, Math.max(0, center.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz <= BLAST_RADIUS * BLAST_RADIUS;
    }
    private void tickBlast(ServerLevel server) {
        Vec3 center = core();
        if (castTicks < BLAST_AT) {   // black and gold spiral into the four raised hands
            double angle = castTicks * 0.6, radius = BLAST_RADIUS * (1 - castTicks / (double) BLAST_AT) + 1;
            for (int i = 0; i < 4; i++) {
                double a = angle + i * Math.PI / 2;
                Vec3 p = center.add(Math.cos(a) * radius, Math.sin(a * 0.7) * 2, Math.sin(a) * radius);
                server.sendParticles(i % 2 == 0 ? XalthurionRules.YELLOW : XalthurionRules.BLACK, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
            }
            return;
        }
        if (castTicks == BLAST_AT) explode(server);
        if (castTicks >= BLAST_CAST) endCast();
    }
    /** A sphere of gold and black bursts out to 8 blocks: 360 damage and wither to everything it reaches. */
    void explode(ServerLevel server) {
        Vec3 center = core();
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS, 0xFFD21E, 22));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS * 0.85F, 0x0C0A08, 28));
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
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
    /** Grabs up to four foes with its mind, lifts them and holds them in the air, then hurls each one up, away or toward itself. */
    private void tickTelekinesis(ServerLevel server, LivingEntity target) {
        if (castTicks < TELE_GRAB) { if (target != null) faceTarget(target); return; }
        if (castTicks == TELE_GRAB) {
            releaseHeld();
            if (target == null || !target.isAlive()) { endCast(); return; }
            for (LivingEntity victim : foesAround(server, target, 12, TELE_RANGE, TELE_TARGETS)) {
                if (!hasLineOfSight(victim)) continue;
                held.add(victim); holdPoints.add(victim.position().add(0, 3, 0)); throwModes.add(random.nextInt(3));
            }
            if (held.isEmpty()) { endCast(); return; }
        }
        if (castTicks < TELE_THROW) {
            for (int i = 0; i < held.size(); i++) {
                LivingEntity victim = held.get(i);
                if (!victim.isAlive()) continue;
                Vec3 hold = holdPoints.get(i).add(0, Math.sin((castTicks + i * 7) * 0.4) * 0.15, 0);
                victim.setDeltaMovement(hold.subtract(victim.position()).scale(0.3)); victim.hurtMarked = true; victim.fallDistance = 0;
                PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.TELEKINESIS,
                        ElectroniteArcPayload.TELEKINESIS_ANCHOR + i, victim.getId(), horn(i % 2 == 0), victim.position().add(0, victim.getBbHeight() / 2, 0), 3));
                if (castTicks % 3 == 0) server.sendParticles(castTicks % 6 == 0 ? XalthurionRules.YELLOW : XalthurionRules.BLACK, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(),
                        3, victim.getBbWidth() * 0.6, victim.getBbHeight() * 0.5, victim.getBbWidth() * 0.6, 0);
            }
        }
        if (castTicks == TELE_THROW) {
            for (int i = 0; i < held.size(); i++) hurl(server, held.get(i), throwModes.get(i));
            held.clear(); holdPoints.clear(); throwModes.clear();
            playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 0.5F);
        }
        if (castTicks >= TELE_CAST) endCast();
    }
    /** Up into the sky, far away from it, or straight to its feet. Only the landing hurts. */
    void hurl(ServerLevel server, LivingEntity victim, int mode) {
        if (!victim.isAlive()) return;
        Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : away.normalize();
        Vec3 velocity = switch (mode) {
            case THROW_UP -> new Vec3(0, 2.4, 0);
            case THROW_AWAY -> away.scale(2.6).add(0, 0.8, 0);
            default -> away.scale(-Math.min(2.2, victim.distanceTo(this) * 0.16)).add(0, 0.5, 0);
        };
        victim.setDeltaMovement(velocity); victim.hurtMarked = true; victim.fallDistance = 0;
        server.sendParticles(XalthurionRules.YELLOW, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 16, 0.4, 0.5, 0.4, 0.1);
        server.sendParticles(XalthurionRules.BLACK, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 16, 0.4, 0.5, 0.4, 0.1);
    }
    private void releaseHeld() { held.clear(); holdPoints.clear(); throwModes.clear(); }
    public List<LivingEntity> heldVictims() { return held; }

    // --- Pentagon ---
    private void tickPentagon(ServerLevel server, LivingEntity target) {
        Vec3 spot = local(0, 0, getBbWidth() / 2 + 4);
        if (castTicks < PENTAGON_RISE && castTicks % 2 == 0) {   // a pentagram traced on the ground in gold, smoke pouring out of it
            double radius = 3.5, turn = castTicks * 0.05;
            for (int k = 0; k < 5; k++) {
                double a = turn + k * Math.PI * 2 / 5, b = turn + (k + 2) * Math.PI * 2 / 5;
                for (int s = 0; s <= 8; s++) {
                    double t = s / 8.0, x = Mth.lerp(t, Math.cos(a), Math.cos(b)) * radius, z = Mth.lerp(t, Math.sin(a), Math.sin(b)) * radius;
                    server.sendParticles(XalthurionRules.YELLOW, spot.x + x, spot.y + 0.15, spot.z + z, 1, 0, 0, 0, 0);
                }
            }
            for (int k = 0; k < 20; k++) {
                double a = k * Math.PI * 2 / 20;
                server.sendParticles(XalthurionRules.BLACK, spot.x + Math.cos(a) * radius, spot.y + 0.2, spot.z + Math.sin(a) * radius, 1, 0, 0.1, 0, 0);
            }
        }
        if (castTicks == PENTAGON_RISE) XalthurionRules.summon(this, server, target, spot);
        if (castTicks >= PENTAGON_CAST) endCast();
    }

    // --- Dissect ---
    private void tickDissect(ServerLevel server, LivingEntity target) {
        int first = DISSECT_FIRST, last = first + (slashes - 1) * DISSECT_EVERY;
        if (castTicks >= first && castTicks <= last && (castTicks - first) % DISSECT_EVERY == 0) {
            int index = (castTicks - first) / DISSECT_EVERY;
            Vec3 direction;
            if (target != null && target.isAlive() && index % 2 == 0) {   // every other cut aims near the prey, the rest fly anywhere
                direction = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(chest()).normalize();
                direction = direction.yRot((float) (random.nextGaussian() * 0.2)).add(0, random.nextGaussian() * 0.1, 0).normalize();
            } else direction = Vec3.directionFromRotation((float) (random.nextGaussian() * 15), random.nextFloat() * 360);
            slash(server, direction, random.nextBoolean(), index);
        }
        if (castTicks >= last + 12) endCast();
    }
    /** One black, gold-rimmed cut, reaching much further than Zasworder's and Scathrax's, carving the terrain as it goes. */
    void slash(ServerLevel server, Vec3 direction, boolean vertical, int index) {
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x);
        sideways = sideways.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : sideways.normalize();
        Vec3 origin = chest().add(sideways.scale((index % 3 - 1) * 1.2));
        double length = SLASH_LENGTH, halfWidth = SLASH_HALF_WIDTH;
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 160,
                new SlashVisualPayload(origin, direction, (float) length, (float) halfWidth, vertical, false, SlashVisualPayload.DEMON));
        Vec3 up = direction.cross(sideways).normalize(), blade = vertical ? up : sideways, normal = vertical ? sideways : up;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction), across = Math.abs(offset.dot(blade)), thick = Math.abs(offset.dot(normal));
            if (forward >= 0 && forward <= length && across <= halfWidth + victim.getBbWidth() / 2 && thick <= 1.5 + victim.getBbHeight() / 2) {
                victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("dissect"));
            }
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
    public int slashCount() { return slashes; }

    // --- Breaking through to the target ---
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
            if (broken >= 120) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 6 == 0, this)) broken++;
        }
        if (broken > 0) level().broadcastEntityEvent(this, (byte) 4);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity();
        // Its own skills and its summoned demon never hurt it; no Pentagon or Primordial Demon even can.
        if (attacker == this || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (Config.XALTHURION.passive("demonic_supremacy") && attacker != null && XalthurionRules.demon(attacker)) return false;
        if (Config.XALTHURION.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.XALTHURION.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.XALTHURION.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    /** Its own laugh; a ravager's cry, slowed far down, when hurt. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.XALTHURION_LAUGH.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.XALTHURION_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 320; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 1.4F, 0.5F); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "xalthurion"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); finishLeap(); releaseHeld(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (leapEnd != null) { tag.putDouble("LeapX", leapEnd.x); tag.putDouble("LeapY", leapEnd.y); tag.putDouble("LeapZ", leapEnd.z); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.contains("LeapX")) { setPos(tag.getDouble("LeapX"), tag.getDouble("LeapY"), tag.getDouble("LeapZ")); setNoGravity(false); noPhysics = false; }
    }
}
