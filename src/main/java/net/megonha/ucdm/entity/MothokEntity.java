package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.joml.Vector3f;

/**
 * Mothok, the Elder of Hostility. Found asleep in the middle of its ancient cave; once woken by damage it hunts like
 * any other boss, and goes back to sleep at its lair after 30 s without prey.
 */
public class MothokEntity extends Monster implements Releases.Caster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.MOTHOK, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.MOTHOK_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MothokEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SLEEPING = SynchedEntityData.defineId(MothokEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(MothokEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FURY = SynchedEntityData.defineId(MothokEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AIRBORNE = SynchedEntityData.defineId(MothokEntity.class, EntityDataSerializers.BOOLEAN);
    static final int SPIKES = 1, THORNS = 2, BLOOD = 3, LEAP = 4;
    static final int ADAPT_WINDOW = 600, ADAPT_HITS = 3, ADAPT_MAX = 3, CARRION_KILLS = 5, CARRION_WINDOW = 100, FURY_DURATION = 400;
    static final int SPIKE_LINES = 3, SPIKE_STEPS = 20, BLOOD_START = 15, BLOOD_END = 55, RESLEEP_TICKS = 600;
    static final float ADAPT_FACTOR = 0.66F, LIFESTEAL = 0.2F, BERSERK_HEALTH = 0.4F;
    static final double SPIKE_SPACING = 1.2, BLOOD_RANGE = 24, LEAP_RADIUS = 6;
    /** Scale 2: the snout tip is 62 px ahead of the origin and the mouth line 21 px above the ground. */
    /** Scale 2: asleep, the lowered head sits about 34 px ahead and its crown 22 px above the ground. */
    private static final double SLEEPING_HEAD_FORWARD = 34 / 16.0 * 2, SLEEPING_HEAD_HEIGHT = 22 / 16.0 * 2;
    private static final double MOUTH_FORWARD = 62 / 16.0 * 2, MOUTH_HEIGHT = 21 / 16.0 * 2;
    private static final ResourceLocation FURY_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "mothok_fury_speed");
    private static final DustParticleOptions BLOOD_DUST = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.03F), 1.8F);

    public final AnimationState sleepAnimation = new AnimationState(), idleAnimation = new AnimationState(),
            attackAnimation = new AnimationState(), roarAnimation = new AnimationState(), crouchAnimation = new AnimationState(), leapAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    static final int BAR_LINGER = 100;
    /** Whether players currently see the boss bar (only after being provoked). */
    public boolean bossBarVisible() { return bossBar.isVisible(); }
    private int barLinger;
    private final int[] cooldowns = new int[5];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, blockedTicks, lastHurtSound = -100, idleTicks, furyTicks, flightTicks;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN, jumpHeight;
    private Vec3 post, jumpStart, jumpDestination, spikeOrigin;
    private float postYaw;
    private boolean movementWasNoGravity;
    private final Vec3[] spikeDirections = new Vec3[SPIKE_LINES];
    private final Set<UUID> spikeVictims = new HashSet<>();
    private final ArrayList<UUID> thorns = new ArrayList<>();
    private final ArrayDeque<Long> recentKills = new ArrayDeque<>();
    private final Map<String, Adaptation> adaptations = new HashMap<>();

    public MothokEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); bossBar.setVisible(false); xpReward = 900; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2000).add(Attributes.ATTACK_DAMAGE, 200)
                .add(Attributes.ARMOR, 20).add(Attributes.MOVEMENT_SPEED, 0.37).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(SLEEPING, false); builder.define(HUNTING, false); builder.define(FURY, false); builder.define(AIRBORNE, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0 && !isSleeping()) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public boolean isSleeping() { return entityData.get(SLEEPING); }
    public boolean isHunting() { return entityData.get(HUNTING); }
    public boolean inFury() { return entityData.get(FURY); }
    public boolean isChanneling() { return entityData.get(CAST) != 0; }
    @Override public int cast() { return entityData.get(CAST); }
    /** In the air during the Ferocious Leap (the renderer tilts the body along the jump). */
    public boolean isAirborne() { return entityData.get(AIRBORNE); }
    /** Puts Mothok to sleep where it stands; that spot becomes the lair it returns to. */
    public void fallAsleep() {
        entityData.set(SLEEPING, true); entityData.set(HUNTING, false); setTarget(null); getNavigation().stop();
        post = position(); postYaw = getYRot(); idleTicks = 0;
    }
    /** Berserk: below 40% health every attack and skill deals double damage. */
    public float power() { return Config.MOTHOK.passive("berserk") && getHealth() < getMaxHealth() * BERSERK_HEALTH ? 2 : 1; }
    float skill(String name) { return Config.MOTHOK.skill(name) * power(); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isChanneling() && !isSleeping() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (isSleeping() || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * power());
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; } else super.handleEntityEvent(event);
    }

    @Override public void tick() {
        if (isChanneling() || isSleeping()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, jumpStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) {
            sleepAnimation.animateWhen(isSleeping(), tickCount);
            idleAnimation.animateWhen(!isSleeping() && (!walkAnimation.isMoving() || isChanneling()), tickCount);
            roarAnimation.animateWhen(isChanneling() && entityData.get(CAST) != LEAP, tickCount);
            crouchAnimation.animateWhen(entityData.get(CAST) == LEAP && !isAirborne(), tickCount);
            leapAnimation.animateWhen(isAirborne(), tickCount);
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            if (inFury() && tickCount % 2 == 0)
                level().addParticle(ParticleTypes.ANGRY_VILLAGER, getRandomX(1), getRandomY() + 1, getRandomZ(1), 0, 0, 0);
            if (isSleeping() && tickCount % 25 == 0) {   // a "Z" rising from the head, which rests low and forward while asleep
                Vec3 head = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(SLEEPING_HEAD_FORWARD)).add(0, SLEEPING_HEAD_HEIGHT, 0);
                level().addParticle(UCDM.SLEEP_Z.get(), head.x + (random.nextDouble() - 0.5) * 0.6, head.y, head.z + (random.nextDouble() - 0.5) * 0.6,
                        (random.nextDouble() - 0.5) * 0.02, 0, (random.nextDouble() - 0.5) * 0.02);
            }
            return;
        }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (post == null) { post = position(); postYaw = getYRot(); }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        // The bar only shows once it has been provoked: hidden while idle or asleep, lingering 5 s after a fight.
        barLinger = !isSleeping() && (getTarget() != null || isChanneling()) ? BAR_LINGER : Math.max(0, barLinger - 1);
        bossBar.setVisible(barLinger > 0);
        if (tickCount % 20 == 0) heal(Config.MOTHOK.regeneration());
        adaptations.values().removeIf(adaptation -> server.getGameTime() - adaptation.started >= ADAPT_WINDOW);
        tickFury();
        if (isSleeping()) {
            setTarget(null);
            // Snores once per breath of the 4-second sleep animation, on the inhale.
            if (tickCount % 80 == 0) playSound(UCDM.MOTHOK_SNORE.get(), 1.6F, 0.9F + random.nextFloat() * 0.2F);
            return;
        }
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(HUNTING, target != null);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isChanneling()) { tickCast(server, target); return; }
        if (target == null) { returnToLair(); return; }
        idleTicks = 0;
        if (!isNoAi()) recoverObstacle(server, target);
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }

    /**
     * Without prey, Mothok heads back toward its lair; after 30 s with no target available it curls up and sleeps
     * again, at the lair if it got there or wherever it is otherwise (that spot becomes its new lair).
     */
    private void returnToLair() {
        if (post == null || isNoAi()) return;
        idleTicks++;
        boolean home = position().distanceToSqr(post) <= 4;
        if (idleTicks >= RESLEEP_TICKS) {
            float yaw = home ? postYaw : getYRot();
            getNavigation().stop(); fallAsleep(); postYaw = yaw;
            return;
        }
        if (!home) { if (tickCount % 20 == 0) getNavigation().moveTo(post.x, post.y, post.z, 0.7); return; }
        getNavigation().stop();
        setYRot(Mth.approachDegrees(getYRot(), postYaw, 4)); setYBodyRot(getYRot());
    }
    private void wake() {
        if (!isSleeping()) return;
        entityData.set(SLEEPING, false); globalCooldown = 20; idleTicks = 0;
        playSound(SoundEvents.RAVAGER_ROAR, 4, 0.4F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.POOF, getX(), getY() + 2, getZ(), 30, 2, 1, 2, 0.05);
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if (distance >= 10 && distance <= 48 && ready(LEAP) && random.nextFloat() < 0.3) begin(LEAP, 240);
        else if (distance <= 30 && ready(SPIKES) && random.nextFloat() < 0.35) begin(SPIKES, 160);
        else if (distance >= 8 && distance <= 48 && ready(THORNS) && random.nextFloat() < 0.35) begin(THORNS, 200);
        else if (distance <= BLOOD_RANGE - 4 && ready(BLOOD) && random.nextFloat() < 0.35) begin(BLOOD, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
        if (ability != LEAP) { playSound(SoundEvents.RAVAGER_ROAR, 3, 0.55F); roarGust(); }
    }
    /** A minecraft:gust bursting from the jaws; the head is thrown back while roaring, so the mouth sits higher. */
    void roarGust() {
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 mouth = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(MOUTH_FORWARD * 0.8)).add(0, MOUTH_HEIGHT + 2.2, 0);
        server.sendParticles(ParticleTypes.GUST, mouth.x, mouth.y, mouth.z, 3, 0.4, 0.3, 0.4, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = entityData.get(CAST);
        if (ability == LEAP && jumpStart != null) { tickLeap(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (!(ability == SPIKES && castTicks > 15)) faceTarget(target);
        if (ability != LEAP && castTicks % 15 == 0) roarGust();
        switch (ability) {
            case SPIKES -> {
                if (castTicks == 15) startSpikes(target);
                if (castTicks > 15 && castTicks <= 15 + SPIKE_STEPS) advanceSpikes(server, castTicks - 15);
                if (castTicks >= 15 + SPIKE_STEPS + 10) endCast();
            }
            case THORNS -> {
                if (castTicks == 10) manifestThorns(server);
                if (castTicks >= 25 && (castTicks - 25) % 3 == 0) releaseThorn(server, target, (castTicks - 25) / 3);
                if (castTicks >= 25 + Math.max(0, thorns.size() - 1) * 3 + 10) endCast();
            }
            case BLOOD -> {
                if (castTicks >= BLOOD_START && castTicks <= BLOOD_END) bloodJet(server, target);
                if (castTicks >= BLOOD_END + 8) endCast();
            }
            case LEAP -> { if (castTicks == 15) launchLeap(target); }
            default -> endCast();
        }
    }
    private void endCast() { finishLeap(); discardStagedThorns(); entityData.set(CAST, 0); globalCooldown = 25; }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    Vec3 mouth() { return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(MOUTH_FORWARD)).add(0, MOUTH_HEIGHT, 0); }

    // --- Territorial Spikes ---
    void startSpikes(LivingEntity target) {
        Vec3 aim = target.position().subtract(position()).multiply(1, 0, 1);
        aim = aim.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : aim.normalize();
        spikeOrigin = position().add(aim.scale(getBbWidth() / 2 + 1));
        for (int i = 0; i < SPIKE_LINES; i++) spikeDirections[i] = aim.yRot((float) Math.toRadians((i - 1) * 18));
        spikeVictims.clear();
    }
    /** Each tick, every line erupts one spike further out; anyone standing at a spike is hit once per cast. */
    void advanceSpikes(ServerLevel server, int step) {
        for (Vec3 direction : spikeDirections) {
            Vec3 point = spikeOrigin.add(direction.scale(step * SPIKE_SPACING));
            double ground = groundAt(server, point);
            var spike = UCDM.MOTHOK_SPIKE.get().create(server);
            if (spike != null) { spike.moveTo(point.x, ground, point.z, random.nextFloat() * 360, 0); server.addFreshEntity(spike); }
            AABB area = new AABB(point.x - 1.3, ground - 0.5, point.z - 1.3, point.x + 1.3, ground + 3, point.z + 1.3);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, area, e -> BossTargeting.validVictim(this, e))) {
                if (!spikeVictims.add(victim.getUUID())) continue;
                victim.invulnerableTime = 0;
                if (victim.hurt(damageSources().mobAttack(this), skill("territorial_spikes"))) victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.7, 0));
                victim.hurtMarked = true;
            }
        }
        if (step % 3 == 0) playSound(SoundEvents.POINTED_DRIPSTONE_LAND, 3, 0.5F);
    }
    private static double groundAt(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + 0.5, point.z);
        for (int i = 0; i < 6 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos = pos.above();
        for (int i = 0; i < 8 && server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty(); i++) pos = pos.below();
        return pos.getY();
    }

    // --- Thorn Barrage (thrown like Penasyd's spears) ---
    void manifestThorns(ServerLevel server) {
        discardStagedThorns(); int count = 7 + random.nextInt(7);
        for (int i = 0; i < count; i++) {
            var thorn = UCDM.MOTHOK_THORN.get().create(server); if (thorn == null) continue;
            thorn.setOwner(this, skill("thorn_barrage")); thorn.orbit(this, i * Math.PI * 2 / count, 5.2 + i % 3 * 0.6);
            server.addFreshEntity(thorn); thorns.add(thorn.getUUID());
        }
    }
    void releaseThorn(ServerLevel server, LivingEntity target, int index) {
        if (index >= thorns.size()) return;
        if (server.getEntity(thorns.get(index)) instanceof MothokThornEntity thorn && thorn.isStaged())
            thorn.launch(target.getEyePosition().subtract(thorn.position()));
    }
    private void discardStagedThorns() {
        if (level() instanceof ServerLevel server) for (UUID id : thorns)
            if (server.getEntity(id) instanceof MothokThornEntity thorn && thorn.isStaged()) thorn.discard();
        thorns.clear();
    }

    // --- Blood Valley ---
    /** A jet of blood from the jaw: every tick, 20 damage to everything along it, ignoring invulnerability frames. */
    void bloodJet(ServerLevel server, LivingEntity target) {
        Vec3 origin = mouth(), aim = target.getEyePosition().subtract(origin);
        Vec3 end = origin.add(aim.normalize().scale(Math.min(BLOOD_RANGE, aim.length() + 2)));
        var hit = server.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.MISS) end = hit.getLocation();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1), e -> BossTargeting.validVictim(this, e))) {
            var body = victim.getBoundingBox().inflate(0.4);
            if (!body.contains(origin) && body.clip(origin, end).isEmpty()) continue;
            if (Jets.stopped(victim, origin)) continue;
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("blood_valley"));
        }
        double length = origin.distanceTo(end);
        for (double d = 0; d < length; d += 0.7) {
            Vec3 point = origin.lerp(end, d / length);
            server.sendParticles(BLOOD_DUST, point.x, point.y, point.z, 1, 0.08, 0.08, 0.08, 0);
        }
        server.sendParticles(ParticleTypes.DRIPPING_LAVA, end.x, end.y, end.z, 3, 0.3, 0.3, 0.3, 0);
        if (castTicks % 6 == 0) playSound(SoundEvents.HONEY_BLOCK_SLIDE, 2.5F, 0.4F);
    }

    // --- Ferocious Leap ---
    private void launchLeap(LivingEntity target) {
        jumpStart = position(); jumpDestination = target.position(); flightTicks = 0;
        jumpHeight = Math.max(0, Math.min(18, level().getMaxBuildHeight() - getBbHeight() - 1 - Math.max(jumpStart.y, jumpDestination.y)));
        movementWasNoGravity = isNoGravity(); setNoGravity(true); setDeltaMovement(Vec3.ZERO); setOnGround(false);
        entityData.set(AIRBORNE, true);
        playSound(SoundEvents.RAVAGER_ROAR, 4, 0.6F); playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.4F);
        if (level() instanceof ServerLevel server) {   // the ground bursts under the hind legs
            BlockState ground = server.getBlockState(blockPosition().below());
            if (!ground.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 50, 2, 0.2, 2, 0.2);
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 30, 1.8, 0.2, 1.8, 0.08);
            server.sendParticles(ParticleTypes.GUST, getX(), getY() + 0.5, getZ(), 2, 1, 0, 1, 0);
        }
    }
    private void tickLeap(ServerLevel server) {
        double fraction = Math.min(1, ++flightTicks / 35.0);
        Vec3 desired = jumpStart.lerp(jumpDestination, fraction).add(0, Math.sin(Math.PI * fraction) * jumpHeight, 0);
        move(MoverType.SELF, desired.subtract(position()));
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        // A streak of dust and torn air behind it; as it starts falling, the air ahead of it whistles.
        server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() * 0.4, getZ(), 4, 1.2, 0.8, 1.2, 0.02);
        server.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() * 0.5, getZ(), 6, 1.2, 1, 1.2, 0.1);
        if (flightTicks % 3 == 0) server.sendParticles(ParticleTypes.GUST, getX(), getY() + getBbHeight() * 0.5, getZ(), 1, 0.8, 0.6, 0.8, 0);
        if (flightTicks == 18) playSound(SoundEvents.PHANTOM_SWOOP, 3, 0.5F);
        if (flightTicks >= 35 || (flightTicks > 18 && (onGround() || verticalCollision)) || (flightTicks > 3 && horizontalCollision)) {
            finishLeap(); leapImpact(server); endCast();
        }
    }
    /** Landing: everything within 6 blocks takes 300 damage and the ground is levelled, clearing what stands above it. */
    void leapImpact(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LEAP_RADIUS),
                e -> e.distanceToSqr(this) <= Math.pow(LEAP_RADIUS + getBbWidth() / 2, 2) && BossTargeting.validVictim(this, e))) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("ferocious_leap"));
        }
        BlockPos center = blockPosition(); int radius = (int) LEAP_RADIUS;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > LEAP_RADIUS * LEAP_RADIUS) continue;
            for (int y = 0; y <= 6; y++) {
                BlockPos pos = center.offset(x, y, z); BlockState state = server.getBlockState(pos);
                if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
                server.destroyBlock(pos, false, this);
            }
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 2, 2, 0.5, 2, 0);
        BlockState floor = server.getBlockState(blockPosition().below());
        for (int i = 0; i < 40; i++) {   // a ring of debris racing outward along the ground
            double angle = i * Math.PI * 2 / 40;
            double x = getX() + Math.cos(angle) * LEAP_RADIUS, z = getZ() + Math.sin(angle) * LEAP_RADIUS;
            if (!floor.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), x, getY() + 0.2, z, 4, 0.3, 0.2, 0.3, 0.15);
            server.sendParticles(ParticleTypes.CLOUD, x, getY() + 0.3, z, 1, 0.2, 0.1, 0.2, 0.05);
        }
        server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.5, getZ(), 40, LEAP_RADIUS / 2, 0.3, LEAP_RADIUS / 2, 0.02);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F);
    }
    private void finishLeap() {
        if (jumpStart == null) return;
        jumpStart = null; jumpDestination = null; setNoGravity(movementWasNoGravity); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        entityData.set(AIRBORNE, false);
    }

    // --- Carrion Scent ---
    /** Five kills within 5 seconds send Mothok into a fury: faster, and smashing through much more terrain. */
    void recordKill() {
        long now = level().getGameTime();
        recentKills.addLast(now);
        while (!recentKills.isEmpty() && now - recentKills.peekFirst() > CARRION_WINDOW) recentKills.removeFirst();
        if (recentKills.size() >= CARRION_KILLS) {
            recentKills.clear(); furyTicks = FURY_DURATION; entityData.set(FURY, true);
            playSound(SoundEvents.RAVAGER_ROAR, 5, 0.35F);
        }
    }
    private void tickFury() {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (furyTicks > 0 && --furyTicks == 0) entityData.set(FURY, false);
        boolean fury = furyTicks > 0;
        if (fury && !speed.hasModifier(FURY_SPEED)) speed.addTransientModifier(new AttributeModifier(FURY_SPEED, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else if (!fury && speed.hasModifier(FURY_SPEED)) speed.removeModifier(FURY_SPEED);
    }

    // --- Obstacles: break blocks to reach the target; in fury, sooner and through a much larger area ---
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (obstacleCheck == server.getGameTime()) return;
        obstacleCheck = server.getGameTime();
        if (withinReach(target) && clearAttackPath(target)) { blockedTicks = 0; return; }
        double distance = distanceTo(target); if (Double.isNaN(progress) || distance <= progress - 1) { progress = distance; blockedTicks = 0; }
        Vec3 direction = target.position().subtract(position()).normalize(); var box = getBoundingBox().expandTowards(direction.scale(0.6));
        if (server.noCollision(this, box.deflate(0.00001)) && !(withinReach(target) && !clearAttackPath(target))) return;
        boolean fury = inFury();
        if (++blockedTicks < (fury ? 15 : 60) || server.getGameTime() < nextBreak) return; nextBreak = server.getGameTime() + 10;
        box = getBoundingBox().expandTowards(direction.scale(fury ? 3 : 1.25)).inflate(fury ? 1 : 0, 0, fury ? 1 : 0);
        int broken = 0, limit = fury ? 40 : 8;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= limit) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && server.getBlockEntity(pos) == null
                    && !state.getCollisionShape(server, pos).isEmpty() && server.destroyBlock(pos, false, this)) broken++;
        }
    }

    // --- Damage, passives and events ---
    @Override public boolean hurt(DamageSource source, float amount) {
        if (Config.MOTHOK.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof MothokEntity || source.getDirectEntity() instanceof MothokThornEntity)) return false;
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        Adaptation adaptation = null;
        float reduced = amount;
        if (Config.MOTHOK.passive("adaptation") && !source.is(DamageTypes.GENERIC_KILL)) {
            long now = level().getGameTime();
            adaptation = adaptations.computeIfAbsent(damageCategory(source), k -> new Adaptation(now));
            reduced = amount * (float) Math.pow(ADAPT_FACTOR, adaptation.level);
        }
        boolean hit = super.hurt(source, reduced);
        if (hit) {
            if (adaptation != null && ++adaptation.hits % ADAPT_HITS == 0 && adaptation.level < ADAPT_MAX) adaptation.level++;
            wake(); BossTargeting.revealAggressor(this, source);
        }
        return hit;
    }
    /** The same damage families as Made In Sauron's adaptation: unarmed, armed, projectile, explosion, or the damage type. */
    static String damageCategory(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return "explosion";
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return "projectile";
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) return attacker.getMainHandItem().isEmpty() ? "unarmed" : "armed";
        return source.getMsgId();
    }
    public int adaptationLevel(String category) { var adaptation = adaptations.get(category); return adaptation == null ? 0 : adaptation.level; }

    /** Life Steal: 20% of all damage Mothok or its skills deal heals it. */
    public static void onDamageDealt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof MothokEntity mothok && mothok.isAlive() && event.getEntity() != mothok
                && Config.MOTHOK.passive("life_steal")) mothok.heal(event.getNewDamage() * LIFESTEAL);
    }
    /** Carrion Scent counts every kill made by Mothok or its skills. */
    public static void onKill(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof MothokEntity mothok && event.getEntity() != mothok && Config.MOTHOK.passive("carrion_scent")) mothok.recordKill();
    }

    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.MOTHOK.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.MOTHOK.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return isSleeping() ? null : UCDM.MOTHOK_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.MOTHOK_HURT.get(); }
    /** The slowed ravager cry lasts ~4 s, so it plays at most once every 1.5 s. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "mothok"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) { finishLeap(); discardStagedThorns(); } bossBar.removeAllPlayers(); super.remove(reason);
    }

    // --- Persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Sleeping", isSleeping()); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("FuryTicks", furyTicks); tag.putInt("IdleTicks", idleTicks);
        if (post != null) { tag.putDouble("PostX", post.x); tag.putDouble("PostY", post.y); tag.putDouble("PostZ", post.z); tag.putFloat("PostYaw", postYaw); }
        CompoundTag saved = new CompoundTag();
        adaptations.forEach((category, adaptation) -> {
            CompoundTag value = new CompoundTag(); value.putInt("Hits", adaptation.hits); value.putInt("Level", adaptation.level);
            value.putLong("Remaining", Math.max(0, ADAPT_WINDOW - (level().getGameTime() - adaptation.started))); saved.put(category, value);
        });
        tag.put("Adaptations", saved);
        ListTag ids = new ListTag(); for (UUID id : thorns) ids.add(NbtUtils.createUUID(id)); tag.put("Thorns", ids);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SLEEPING, tag.getBoolean("Sleeping"));
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); furyTicks = tag.getInt("FuryTicks"); idleTicks = tag.getInt("IdleTicks"); entityData.set(FURY, furyTicks > 0);
        if (tag.contains("PostX")) { post = new Vec3(tag.getDouble("PostX"), tag.getDouble("PostY"), tag.getDouble("PostZ")); postYaw = tag.getFloat("PostYaw"); }
        adaptations.clear();
        CompoundTag savedAdaptations = tag.getCompound("Adaptations");
        for (String category : savedAdaptations.getAllKeys()) {
            CompoundTag value = savedAdaptations.getCompound(category);
            Adaptation adaptation = new Adaptation(level().getGameTime() - ADAPT_WINDOW + value.getLong("Remaining"));
            adaptation.hits = value.getInt("Hits"); adaptation.level = Math.min(ADAPT_MAX, value.getInt("Level"));
            adaptations.put(category, adaptation);
        }
        thorns.clear(); ListTag ids = tag.getList("Thorns", Tag.TAG_INT_ARRAY); for (int i = 0; i < ids.size(); i++) thorns.add(NbtUtils.loadUUID(ids.get(i)));
    }

    /** Hits taken from one damage family within the 30-second window, and how adapted Mothok is to it (0 to 3). */
    private static class Adaptation {
        final long started; int hits, level;
        Adaptation(long started) { this.started = started; }
    }
}
