package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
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
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Nexus Drake, an Anomaly: a white war-machine drake with violet cores that crosses the battlefield in a flash of light,
 * carries an arsenal on its own frame (a shoulder turret, weapons formed on its claws and the hammer at the end of its
 * tail), cuts with a violet chest laser, launches combat drones, paralyses everything around it with an electromagnetic
 * pulse and hides behind a cyan shield that turns every blow back on whoever struck it. It regenerates far faster than
 * the Elders, is immune to its own skills and drinks energy beams instead of being hurt by them.
 */
public class NexusDrakeEntity extends Monster implements Releases.Caster {
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(NexusDrakeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WEAPON = SynchedEntityData.defineId(NexusDrakeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(NexusDrakeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHIELDED = SynchedEntityData.defineId(NexusDrakeEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int LIGHT_STEP = 1, TURRET = 2, ARMS = 3, TAIL = 4, LASER = 5, DRONES = 6, EMP = 7, SHIELD = 8, ABILITY_COUNT = 9;
    public static final int HAMMER = 0, SAW = 1, SCYTHE = 2;
    public static final int MAX_DRONES = 15, EMP_RADIUS = 12, PARALYSIS_TICKS = 80, SHIELD_TICKS = 140, STEP_WINDUP = 8;
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.62F, 0.3F, 1F), 2.2F);
    static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(0.82F, 0.62F, 1F), 2.5F);
    static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.3F, 0.95F, 1F), 1.8F);

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), deathAnimation = new AnimationState();
    public final AnimationState[] castAnimations = new AnimationState[ABILITY_COUNT];
    /** Client: tick the current skill began, so the weapons and turret unfold in step with it. */
    public int clientCastStart;
    private int lastClientCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, shieldTicks, nextShot;
    private long nextBreak;
    private Vec3 laserAim, stepFrom, stepTo;

    public NexusDrakeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 1500; Config.initialize(this);
        for (int i = 0; i < ABILITY_COUNT; i++) castAnimations[i] = new AnimationState();
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3600).add(Attributes.ATTACK_DAMAGE, 360)
                .add(Attributes.ARMOR, 30).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(WEAPON, HAMMER); builder.define(AIM, -1); builder.define(SHIELDED, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int weapon() { return entityData.get(WEAPON); }
    public int aimTarget() { return entityData.get(AIM); }
    public boolean isShielded() { return entityData.get(SHIELDED); }
    private float skill(String name) { return Config.NEXUS_DRAKE.skill(name); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isCasting() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.IRON_GOLEM_ATTACK, 3, 0.6F);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 15; }
        else super.handleEntityEvent(event);
    }
    /** Its drones lose their power source with it and slowly run down. */
    @Override public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server)
            for (NexusDroneEntity drone : server.getEntitiesOfClass(NexusDroneEntity.class, getBoundingBox().inflate(128), d -> getUUID().equals(d.ownerId()))) drone.losePower();
    }
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.NEXUS_DRAKE, deathAnimation); }

    // --- Positions (blocks; the model is drawn at twice its size, so 1 model pixel = 0.125 block) ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    Vec3 chestPosition() { return local(0, 6.0, 1.1); }          // the violet core in the chest
    Vec3 turretMuzzle() { return local(0.9, 8.1, 1.4); }         // the cannon on the right shoulder
    Vec3 tailImpact() { return local(0, 0, 5.2); }               // the tail hammer lands in front after whipping over the head

    @Override public void tick() {
        if (isCasting() && cast() != LIGHT_STEP) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 5 == 0) heal(Config.NEXUS_DRAKE.regeneration() / 4);   // advanced regeneration, in quarter-second steps
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (shieldTicks > 0 && --shieldTicks == 0) dropShield();
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(AIM, target == null ? -1 : target.getId());
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null || isNoAi()) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() || isCasting(), tickCount);
        int ability = cast();
        if (ability != lastClientCast) { clientCastStart = tickCount; lastClientCast = ability; }
        for (int i = 1; i < ABILITY_COUNT; i++) castAnimations[i].animateWhen(ability == i, tickCount);
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        // Violet motes drifting off the cores, and a cyan shimmer around the frame while the shield holds.
        if (random.nextInt(3) == 0) {
            Vec3 core = local(random.nextGaussian() * 0.6, 3 + random.nextDouble() * 5, random.nextGaussian() * 0.6);
            level().addParticle(random.nextBoolean() ? ParticleTypes.PORTAL : ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 0, 0.02, 0);
        }
        if (isShielded() && tickCount % 2 == 0) {
            double angle = random.nextDouble() * Math.PI * 2, lift = random.nextDouble() * 2 - 1;
            double rx = getBbWidth() * 0.95, ry = getBbHeight() * 0.62, flat = Math.sqrt(1 - lift * lift);
            level().addParticle(CYAN, getX() + Math.cos(angle) * flat * rx, getY() + getBbHeight() * 0.5 + lift * ry, getZ() + Math.sin(angle) * flat * rx, 0, 0, 0);
        }
        if (ability == EMP && tickCount - clientCastStart < 24) {   // charge sucked into the core
            Vec3 core = chestPosition(), from = core.add(random.nextGaussian() * 4, random.nextGaussian() * 3, random.nextGaussian() * 4);
            Vec3 pull = core.subtract(from).scale(0.12);
            level().addParticle(LILAC, from.x, from.y, from.z, pull.x, pull.y, pull.z);
        }
        if (ability == LASER && tickCount - clientCastStart < 10) {
            Vec3 core = chestPosition();
            level().addParticle(ParticleTypes.END_ROD, core.x, core.y, core.z, random.nextGaussian() * 0.1, random.nextGaussian() * 0.1, random.nextGaussian() * 0.1);
        }
    }

    // --- Ability selection ---
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        float hurt = 1 - getHealth() / getMaxHealth();
        if (!isShielded() && ready(SHIELD) && random.nextFloat() < 0.1 + hurt * 0.3) begin(SHIELD, 520);
        else if (distance > 14 && distance <= 96 && ready(LIGHT_STEP) && random.nextFloat() < 0.5) begin(LIGHT_STEP, 120);
        else if (distance <= EMP_RADIUS && ready(EMP) && random.nextFloat() < 0.2) begin(EMP, 480);
        else if (ready(DRONES) && droneCount(server) < MAX_DRONES && random.nextFloat() < 0.25) begin(DRONES, 600);
        else if (distance <= 8 && ready(TAIL) && random.nextFloat() < 0.4) begin(TAIL, 160);
        else if (distance <= 9 && ready(ARMS) && random.nextFloat() < 0.4) beginArms(random.nextInt(3));
        else if (distance >= 6 && distance <= 48 && ready(LASER) && random.nextFloat() < 0.3) begin(LASER, 300);
        else if (distance <= 40 && ready(TURRET) && random.nextFloat() < 0.4) begin(TURRET, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    void beginArms(int weapon) { entityData.set(WEAPON, weapon); begin(ARMS, 200); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (ability == SHIELD) { tickShieldCast(server); return; }
        if (ability == DRONES) { tickDrones(server, target); return; }
        if (ability == EMP) { tickEmp(server); return; }
        if (ability == LIGHT_STEP && stepTo != null) { tickStep(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (ability) {
            case LIGHT_STEP -> {
                if (castTicks == 1) { playSound(SoundEvents.BEACON_POWER_SELECT, 4, 1.8F); playSound(UCDM.ELECTRONITE_SERVO.get(), 3, 1.4F); }
                server.sendParticles(VIOLET, getX(), getY() + 0.3, getZ(), 6, getBbWidth() * 0.5, 0.1, getBbWidth() * 0.5, 0.02);
                if (castTicks >= STEP_WINDUP && !startStep(server, target)) endCast();
            }
            case TURRET -> {
                if (castTicks == 1) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 1.1F);
                if (castTicks >= 10 && castTicks <= 76 && castTicks % 2 == 0) turretShot(server, target);
                if (castTicks >= 80) endCast();
            }
            case ARMS -> tickArms(server, target);
            case TAIL -> {
                if (castTicks == 2) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.6F);
                if (castTicks == 16) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.4F);
                if (castTicks == 20) tailSlam(server);
                if (castTicks >= 40) endCast();
            }
            case LASER -> tickLaser(server, target);
            default -> endCast();
        }
    }
    void endCast() {
        if (cast() == LASER) EnergyBeams.stopSound(this);
        finishStep();
        entityData.set(CAST, 0); globalCooldown = 16;
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private List<LivingEntity> victims(ServerLevel server, AABB box) { return server.getEntitiesOfClass(LivingEntity.class, box, e -> BossTargeting.validVictim(this, e)); }
    private void send(ServerLevel server, CustomPacketPayload payload) { PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, payload); }
    private void arc(ServerLevel server, int kind, int anchor, Entity target, Vec3 from, Vec3 to, int ticks) {
        send(server, new ElectroniteArcPayload(getId(), kind, anchor, target == null ? -1 : target.getId(), from, to, ticks));
    }
    private BlockHitResult clip(Vec3 from, Vec3 to) { return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)); }
    private static Vec3 chest(LivingEntity victim) { return victim.position().add(0, victim.getBbHeight() * 0.6, 0); }
    private static double flatDistance(Entity a, Vec3 b) { return Math.sqrt(Math.pow(a.getX() - b.x, 2) + Math.pow(a.getZ() - b.z, 2)); }

    // --- Passo da Luz ---
    /** A supersonic dash so fast it reads as a teleport: three ticks along a violet streak, a sonic boom at each end. */
    private boolean startStep(ServerLevel server, LivingEntity target) {
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < 1) return false;
        Vec3 spot = target.position().subtract(toward.normalize().scale(getBbWidth() / 2 + target.getBbWidth() / 2 + 2));
        Vec3 landing = BossMovement.nearbyLanding(server, this, spot);
        if (landing == null) landing = BossMovement.nearbyLanding(server, this, target.position());
        if (landing == null) return false;
        stepFrom = position(); stepTo = landing; castTicks = 0;
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        boom(server, position().add(0, getBbHeight() * 0.4, 0));
        return true;
    }
    private void tickStep(ServerLevel server) {
        double fraction = Math.min(1, castTicks / 3.0);
        Vec3 before = position(), next = stepFrom.lerp(stepTo, fraction);
        Vec3 direction = stepTo.subtract(stepFrom);
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        setPos(next); hurtMarked = true; fallDistance = 0;
        // The streak: a dense violet line along the path with white sparks, as if it had become light.
        double length = before.distanceTo(next);
        for (int i = 0; i <= length * 3; i++) {
            Vec3 p = before.lerp(next, i / Math.max(1, length * 3)).add(0, getBbHeight() * 0.45, 0);
            server.sendParticles(VIOLET, p.x, p.y, p.z, 2, 0.4, 1.2, 0.4, 0);
            if (i % 3 == 0) server.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.3, 1, 0.3, 0.02);
        }
        if (fraction >= 1) {
            finishStep();
            Vec3 center = position().add(0, getBbHeight() * 0.4, 0);
            boom(server, center);
            for (LivingEntity victim : victims(server, getBoundingBox().inflate(3, 1, 3))) {
                victim.invulnerableTime = 0;
                if (victim.hurt(damageSources().mobAttack(this), skill("light_step"))) {
                    Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
                    away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
                    victim.setDeltaMovement(away.scale(1.2).add(0, 0.5, 0)); victim.hurtMarked = true;
                }
            }
            endCast();
        }
    }
    private void boom(ServerLevel server, Vec3 center) {
        server.sendParticles(ParticleTypes.SONIC_BOOM, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 60, 1.2, 2.5, 1.2, 0.4);
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 1.4F); playSound(SoundEvents.ENDERMAN_TELEPORT, 4, 0.5F);
    }
    /** Ends a dash wherever it stopped by putting Nexus Drake on its landing spot, never left inside blocks. */
    private void finishStep() {
        if (stepTo != null) { setPos(stepTo); noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
        stepFrom = null; stepTo = null;
    }

    // --- Arsenal: shoulder turret ---
    /** The shoulder cannon fires violet bolts that ignore invulnerability frames. */
    void turretShot(ServerLevel server, LivingEntity target) {
        Vec3 from = turretMuzzle(), aim = chest(target).add(random.nextGaussian() * 0.25, random.nextGaussian() * 0.25, random.nextGaussian() * 0.25);
        Vec3 direction = aim.subtract(from).normalize(), far = from.add(direction.scale(48));
        BlockHitResult block = clip(from, far);
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        LivingEntity hit = firstVictimOnSegment(server, from, end, 0.4);
        if (hit != null) {
            end = chest(hit);
            hit.invulnerableTime = 0; hit.hurt(damageSources().mobAttack(this), skill("turret"));
            server.sendParticles(VIOLET, end.x, end.y, end.z, 3, 0.15, 0.15, 0.15, 0);
        } else if (block.getType() != HitResult.Type.MISS)
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(block.getBlockPos())), end.x, end.y, end.z, 4, 0.1, 0.1, 0.1, 0.1);
        arc(server, ElectroniteArcPayload.VIOLET_TRACER, ElectroniteArcPayload.RIGHT_TURRET, null, from, end, 2);
        server.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 1, 0.05, 0.05, 0.05, 0.01);
        playSound(UCDM.ELECTRONITE_GUN.get(), 2.5F, 1.25F + random.nextFloat() * 0.2F);
    }
    private LivingEntity firstVictimOnSegment(ServerLevel server, Vec3 from, Vec3 to, double inflate) {
        LivingEntity best = null; double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : victims(server, new AABB(from, to).inflate(inflate + 2))) {
            var clip = candidate.getBoundingBox().inflate(inflate).clip(from, to);
            if (clip.isPresent() && from.distanceToSqr(clip.get()) < bestDistance) { best = candidate; bestDistance = from.distanceToSqr(clip.get()); }
        }
        return best;
    }

    // --- Arsenal: armed arms ---
    private void tickArms(ServerLevel server, LivingEntity target) {
        if (castTicks == 2) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.9F);
        switch (weapon()) {
            case HAMMER -> { if (castTicks == 18) hammers(server); }
            case SAW -> { if (castTicks >= 18 && castTicks <= 38 && castTicks % 2 == 0) saws(server); }
            case SCYTHE -> { if (castTicks == 19) scythes(server); }
            default -> { }
        }
        if (castTicks >= 44) endCast();
    }
    /** Two hammers formed on the claws crash down on both sides in front of it. */
    void hammers(ServerLevel server) {
        for (boolean right : new boolean[]{true, false}) {
            Vec3 strike = local(right ? 1.6 : -1.6, 0, 3.6);
            for (LivingEntity crushed : victims(server, new AABB(strike, strike).inflate(3, 3, 3))) {
                crushed.invulnerableTime = 0;
                if (crushed.hurt(damageSources().mobAttack(this), skill("hammer"))) { crushed.setDeltaMovement(0, -1.2, 0); crushed.hurtMarked = true; }
            }
            BlockState ground = server.getBlockState(BlockPos.containing(strike).below());
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), strike.x, strike.y + 0.2, strike.z, 40, 1.2, 0.2, 1.2, 0.2);
            server.sendParticles(ParticleTypes.EXPLOSION, strike.x, strike.y + 0.5, strike.z, 2, 0.5, 0.2, 0.5, 0);
            server.sendParticles(VIOLET, strike.x, strike.y + 0.5, strike.z, 20, 1, 0.3, 1, 0);
        }
        playSound(SoundEvents.ANVIL_LAND, 4, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
    }
    /** Spinning saws on both claws grind everything in front of it, ignoring invulnerability frames. */
    void saws(ServerLevel server) {
        Vec3 center = local(0, 2.5, 3);
        for (LivingEntity victim : victims(server, new AABB(center, center).inflate(4, 3.5, 4))) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("saw"));
            server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 6, 0.3, 0.3, 0.3, 0.3);
        }
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 8, 1.5, 0.6, 1.5, 0.4);
        if (castTicks % 12 == 6) playSound(UCDM.ELECTRONITE_SAW.get(), 4, 1.1F + random.nextFloat() * 0.2F);
    }
    /** Scythes reap one full circle around it, carving the blocks of the ring as well. */
    void scythes(ServerLevel server) {
        double outer = 8.5, inner = 3.5;
        for (LivingEntity victim : victims(server, getBoundingBox().inflate(outer, 4, outer))) {
            if (flatDistance(victim, position()) > outer + victim.getBbWidth() / 2) continue;
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("scythe"));
        }
        int floor = Mth.floor(getY() + 0.5);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getX() - outer, floor, getZ() - outer), BlockPos.containing(getX() + outer, floor + 6, getZ() + outer))) {
            double distance = Math.sqrt(Math.pow(pos.getX() + 0.5 - getX(), 2) + Math.pow(pos.getZ() + 0.5 - getZ(), 2));
            if (distance < inner || distance > outer || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this);
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2 / 24;
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(angle) * outer * 0.7, getY() + 2.5, getZ() + Math.sin(angle) * outer * 0.7, 1, 0, 0, 0, 0);
            server.sendParticles(VIOLET, getX() + Math.cos(angle) * outer, getY() + 1.5, getZ() + Math.sin(angle) * outer, 2, 0.2, 0.4, 0.2, 0);
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5F); playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 1.4F);
    }

    // --- Arsenal: tail hammer ---
    /** The tail whips over its head and the hammer craters the ground in front of it, crushing everything around the impact. */
    void tailSlam(ServerLevel server) {
        Vec3 impact = tailImpact();
        double radius = 6;
        for (LivingEntity victim : victims(server, new AABB(impact, impact).inflate(radius, 4, radius))) {
            if (flatDistance(victim, impact) > radius + victim.getBbWidth() / 2) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("tail_slam"))) {
                Vec3 away = victim.position().subtract(impact).multiply(1, 0, 1);
                away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
                victim.setDeltaMovement(away.scale(1.3).add(0, 0.9, 0)); victim.hurtMarked = true;
            }
        }
        BlockState ground = server.getBlockState(BlockPos.containing(impact).below());
        for (int i = 0; i < 32; i++) {   // a ring of debris rolling out to the impact radius
            double angle = i * Math.PI * 2 / 32, x = impact.x + Math.cos(angle) * radius, z = impact.z + Math.sin(angle) * radius;
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, impact.y + 0.3, z, 6, 0.4, 0.2, 0.4, 0.1);
            server.sendParticles(VIOLET, x, impact.y + 0.4, z, 2, 0.2, 0.2, 0.2, 0);
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 0.5, impact.z, 1, 0, 0, 0, 0);
        send(server, new EnergySpherePayload(impact, (float) radius, 0x9B4DFF, 10));
        playSound(UCDM.ELECTRONITE_LAND.get(), 5, 0.8F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F); playSound(SoundEvents.ANVIL_LAND, 4, 0.4F);
    }

    // --- Laser ---
    /** A violet laser from the chest core sweeps onto the target, cutting and igniting blocks and ignoring invulnerability frames. */
    private void tickLaser(ServerLevel server, LivingEntity target) {
        Vec3 from = chestPosition(), goal = chest(target);
        if (castTicks == 1) playSound(SoundEvents.BEACON_ACTIVATE, 4, 1.6F);
        if (castTicks == 10) {
            Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 90).scale(random.nextBoolean() ? 5 : -5);
            laserAim = goal.add(side).add(0, -2, 0); EnergyBeams.startSound(this, 0.75F);
        }
        if (castTicks >= 10 && castTicks <= 86 && laserAim != null) {
            Vec3 toGoal = goal.subtract(laserAim);
            laserAim = laserAim.add(toGoal.lengthSqr() < 0.36 ? toGoal : toGoal.normalize().scale(0.6));
            Vec3 far = from.add(laserAim.subtract(from).normalize().scale(48));
            BlockHitResult block = clip(from, far);
            Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
            for (LivingEntity victim : victims(server, new AABB(from, end).inflate(1.5)))
                if (victim.getBoundingBox().inflate(0.3).clip(from, end).isPresent()) EnergyBeams.hit(this, victim, from, skill("laser"), 5);
            if (block.getType() != HitResult.Type.MISS && castTicks % 2 == 0) {
                BlockPos pos = block.getBlockPos(); BlockState state = server.getBlockState(pos);
                if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this);
                BlockPos fire = pos.relative(block.getDirection());
                if (server.getBlockState(fire).isAir() && BaseFireBlock.canBePlacedAt(server, fire, block.getDirection()) && !Jets.shelters(server, fire, from)) server.setBlockAndUpdate(fire, BaseFireBlock.getState(server, fire));
                server.sendParticles(VIOLET, end.x, end.y, end.z, 4, 0.2, 0.2, 0.2, 0);
                server.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 1, 0.1, 0.1, 0.1, 0);
            }
            arc(server, ElectroniteArcPayload.VIOLET_LASER, ElectroniteArcPayload.CHEST, null, from, end, 2);
        }
        if (castTicks >= 90) endCast();
    }

    // --- Drones ---
    int droneCount(ServerLevel server) {
        return server.getEntitiesOfClass(NexusDroneEntity.class, getBoundingBox().inflate(128), drone -> drone.isAlive() && getUUID().equals(drone.ownerId())).size();
    }
    private void tickDrones(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target);
        if (castTicks == 4) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 1.2F);
        if (castTicks == 20) launchDrones(server, Math.min(3 + random.nextInt(3), MAX_DRONES - droneCount(server)));
        if (castTicks >= 40) endCast();
    }
    /** Drones burst from hatches on its back and climb into formation around it. */
    void launchDrones(ServerLevel server, int count) {
        for (int i = 0; i < count; i++) {
            var drone = UCDM.NEXUS_DRONE.get().create(server); if (drone == null) return;
            Vec3 hatch = local((i % 2 == 0 ? 1 : -1) * (0.6 + i * 0.15), 6.5 + i * 0.2, -0.8);
            drone.moveTo(hatch.x, hatch.y, hatch.z, getYRot(), 0);
            drone.setOwner(this);
            double angle = Math.PI * 2 * i / Math.max(1, count);
            drone.setDeltaMovement(Math.cos(angle) * 0.5, 0.6, Math.sin(angle) * 0.5);
            server.addFreshEntity(drone);
            server.sendParticles(ParticleTypes.CLOUD, hatch.x, hatch.y, hatch.z, 6, 0.2, 0.2, 0.2, 0.05);
            server.sendParticles(VIOLET, hatch.x, hatch.y, hatch.z, 8, 0.3, 0.3, 0.3, 0);
        }
        if (count > 0) playSound(UCDM.ELECTRONITE_MISSILE.get(), 4, 1.3F);
    }

    // --- Electromagnetic Pulse ---
    private void tickEmp(ServerLevel server) {
        if (castTicks == 2) playSound(UCDM.ELECTRONITE_EMP_CHARGE.get(), 4, 1.15F);
        if (castTicks == 25) pulse(server);
        if (castTicks >= 36) endCast();
    }
    /** A lilac sphere expands from the core and paralyses EVERYTHING within 12 blocks (except itself and its drones). */
    void pulse(ServerLevel server) {
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        double radius = EMP_RADIUS;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> e != this && e.isAlive() && !(e instanceof NexusDroneEntity) && e.distanceToSqr(center) <= radius * radius))
            Paralysis.apply(victim, PARALYSIS_TICKS);
        send(server, new EnergySpherePayload(center, (float) radius, 0xD2A0FF, 18));
        server.sendParticles(LILAC, center.x, center.y, center.z, 220, radius * 0.4, radius * 0.3, radius * 0.4, 0);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 120, radius * 0.4, radius * 0.3, radius * 0.4, 0.5);
        playSound(UCDM.ELECTRONITE_EMP.get(), 5, 1.1F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F);
    }

    // --- Reflector Shield ---
    private void tickShieldCast(ServerLevel server) {
        if (castTicks == 2) playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.7F);
        if (castTicks == 16) raiseShield(server);
        if (castTicks >= 30) endCast();
    }
    void raiseShield(ServerLevel server) {
        entityData.set(SHIELDED, true); shieldTicks = SHIELD_TICKS;
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        send(server, new EnergySpherePayload(center, getBbHeight() * 0.65F, 0x40F0FF, 10));
        server.sendParticles(CYAN, center.x, center.y, center.z, 120, getBbWidth(), getBbHeight() * 0.4, getBbWidth(), 0);
        playSound(SoundEvents.BEACON_ACTIVATE, 4, 1.3F); playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 4, 0.6F);
    }
    private void dropShield() {
        entityData.set(SHIELDED, false); shieldTicks = 0;
        playSound(SoundEvents.BEACON_DEACTIVATE, 4, 1.3F);
    }
    /** Every blow is turned away and half of it goes back to whoever dealt it, from the point it struck. */
    private void reflect(DamageSource source, float damage) {
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 point = source.getSourcePosition() != null ? source.getSourcePosition() : position().add(0, getBbHeight() * 0.5, 0);
        server.sendParticles(CYAN, point.x, point.y, point.z, 20, 0.4, 0.4, 0.4, 0.05);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 8, 0.3, 0.3, 0.3, 0.3);
        playSound(SoundEvents.SHIELD_BLOCK, 3, 0.7F); playSound(SoundEvents.AMETHYST_BLOCK_HIT, 3, 0.5F);
        if (source.is(DamageTypes.THORNS) || !(source.getEntity() instanceof LivingEntity attacker) || attacker == this || attacker instanceof NexusDroneEntity) return;
        attacker.invulnerableTime = 0;
        attacker.hurt(damageSources().thorns(this), damage * skill("reflect_fraction"));
    }

    // --- Reaching the target ---
    /** When walls stand between it and the target, Nexus Drake tears through them (never bedrock). */
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 12;
        AABB cut = getBoundingBox().expandTowards(direction.scale(2.5)).inflate(0.4, 0, 0.4);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 200) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { level().broadcastEntityEvent(this, (byte) 4); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 3, 0.5F); }
    }

    // --- Damage and passives ---
    /** Its own skills and its drones never hurt it. */
    static boolean ownSkill(DamageSource source) {
        return source.getEntity() instanceof NexusDrakeEntity || source.getEntity() instanceof NexusDroneEntity
                || source.getDirectEntity() instanceof NexusDrakeEntity || source.getDirectEntity() instanceof NexusDroneEntity;
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (isInvulnerableTo(source) || !isAlive()) return false;
        boolean immune = Config.NEXUS_DRAKE.passive("immunities");
        if (immune && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) && !EnergyBeams.isBeam(source)
                || source.is(DamageTypes.WITHER) || ownSkill(source))) return false;
        if (Config.NEXUS_DRAKE.passive("beam_absorption") && EnergyBeams.isBeam(source)) {
            if (!level().isClientSide) {
                heal(damage);
                ((ServerLevel) level()).sendParticles(VIOLET, getX(), getY() + getBbHeight() * 0.5, getZ(), 12, 1, 2, 1, 0);
            }
            return false;
        }
        if (isShielded() && Config.NEXUS_DRAKE.passive("reflector_shield") && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (!level().isClientSide) reflect(source, damage);
            return false;
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.NEXUS_DRAKE.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.NEXUS_DRAKE.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.ELECTRONITE_STEP.get(), 1.8F, 1.2F + random.nextFloat() * 0.2F); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.NEXUS_DRAKE_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 3F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.NEXUS_DRAKE_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.NEXUS_DRAKE_DEATH.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 20) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "nexus_drake"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) { if (cast() == LASER) EnergyBeams.stopSound(this); finishStep(); } bossBar.removeAllPlayers(); super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown); tag.putInt("ShieldTicks", shieldTicks);
        if (stepTo != null) { tag.putDouble("StepSafeX", stepTo.x); tag.putDouble("StepSafeY", stepTo.y); tag.putDouble("StepSafeZ", stepTo.z); }   // saved mid-dash: arrive on reload
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        shieldTicks = tag.getInt("ShieldTicks"); entityData.set(SHIELDED, shieldTicks > 0);
        if (tag.contains("StepSafeX")) { setPos(tag.getDouble("StepSafeX"), tag.getDouble("StepSafeY"), tag.getDouble("StepSafeZ")); setNoGravity(false); noPhysics = false; }
    }
}
