package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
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
 * King Lurker, the Elder of the lurkers: a lurker grown twice the size of a house, crowned, that every monster bows to.
 * It heals without pause, climbs walls and tears through anything but bedrock to reach its prey, sees every projectile
 * coming and sidesteps six blows in ten. It shuts itself in an orange force field, calls its monster children and its
 * Megahorn soldiers, burns up to three foes at once with a violet Gamma Ray from its forehead, hurls itself across the
 * battlefield almost like a teleport and bursts in an orange-and-green Monstrous Explosion.
 */
public class KingLurkerEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.KING_LURKER, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.KING_LURKER_ROAR.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DODGE = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(KingLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int FIELD = 1, CHILDREN = 2, GAMMA = 3, LEAP = 4, BLAST = 5, SOLDIERS = 6, ABILITY_COUNT = 7;
    public static final int DODGE_LEFT = 1, DODGE_RIGHT = 2, DODGE_BACK = 3, DODGE_FORWARD = 4, DODGE_JUMP = 5;
    public static final int FIELD_RAISE = 8, FIELD_CAST = 18, FIELD_TICKS = 100, SUMMON_AT = 22, SUMMON_CAST = 42;
    public static final int GAMMA_START = 20, GAMMA_END = 50, GAMMA_CAST = 58, GAMMA_TARGETS = 3;
    public static final int LEAP_WINDUP = 8, LEAP_FLIGHT = 6, LEAP_CAST = 24, BLAST_AT = 30, BLAST_CAST = 46;
    public static final int DODGE_TICKS = 12, DODGE_JUMP_TICKS = 24;
    static final double GAMMA_RANGE = 48, BLAST_RADIUS = 8, MELEE_DODGE_CHANCE = 0.6;
    /** Model pixels to blocks: the model is drawn at twice its size. */
    static final double PX = 2 / 16.0;
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.62F, 0.25F, 1F), 1.6F),
            GREEN = new DustParticleOptions(new Vector3f(0.45F, 1F, 0.25F), 2F);

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(),
            castAnimation = new AnimationState(), dodgeAnimation = new AnimationState();
    /** Client: the cast and dodge being animated (kept after they end, so the pose can blend out); eased climbing pose. */
    public int shownCast, shownDodge;
    public float climbBlend, climbBlendO;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, dodgeTicks, dodgeCooldown, wallTicks, freeTicks, idleTicks;
    private long nextBreak;
    private Vec3 dodgeVelocity = Vec3.ZERO, leapStart, leapEnd;
    private final List<LivingEntity> rayVictims = new ArrayList<>();

    public KingLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 900; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2400).add(Attributes.ATTACK_DAMAGE, 260)
                .add(Attributes.ARMOR, 16).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(DODGE, 0); builder.define(CLIMBING, false);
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
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && dodgeKind() == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int dodgeKind() { return entityData.get(DODGE); }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    public boolean isDodging() { return dodgeTicks > 0; }
    public boolean isLeaping() { return leapStart != null; }
    public int castTicks() { return castTicks; }
    float skill(String name) { return Config.KING_LURKER.skill(name); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }

    /** Its claws reach 3 blocks beyond its body. */
    boolean withinReach(LivingEntity target) {
        double reach = getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        return getBoundingBox().inflate(reach).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.5F); playSound(SoundEvents.SPIDER_STEP, 3, 0.5F);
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
    /** The forehead above the jaws, where the Gamma Ray is born (54 px up, 34 px ahead on the model). */
    public Vec3 forehead() { return local(0, 54 * PX, 34 * PX); }
    Vec3 core() { return position().add(0, getBbHeight() * 0.45, 0); }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting() || dodgeTicks > 0) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if (isCasting() && !isLeaping()) setDeltaMovement(0, getDeltaMovement().y, 0);
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        heal(Config.KING_LURKER.regeneration() / 20F);   // continuous: a little every tick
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
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null) { if (!isNoAi() && dodgeTicks == 0) prowl(); return; }
        idleTicks = 0;
        if (isNoAi() || dodgeTicks > 0) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() && !isCasting(), tickCount);
        if (cast() != 0 && cast() != shownCast || cast() != 0 && !castAnimation.isStarted()) { shownCast = cast(); castAnimation.start(tickCount); }
        if (cast() == 0 && castAnimation.isStarted()) castAnimation.stop();
        if (dodgeKind() != 0 && dodgeKind() != shownDodge) { shownDodge = dodgeKind(); dodgeAnimation.start(tickCount); }
        if (dodgeKind() == 0) shownDodge = 0;
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        climbBlendO = climbBlend;
        climbBlend = Mth.approach(climbBlend, isClimbing() ? 1 : 0, 0.12F);
        // A golden glint over the crown and dark motes dripping from the body.
        if (random.nextInt(4) == 0) {
            Vec3 crown = local(0, 58 * PX, 22 * PX);
            level().addParticle(ParticleTypes.WAX_ON, crown.x + random.nextGaussian() * 0.5, crown.y + random.nextDouble() * 0.6, crown.z + random.nextGaussian() * 0.5, 0, 0.02, 0);
        }
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.7), getY() + random.nextDouble() * getBbHeight() * 0.7, getRandomZ(0.7), 0, -0.02, 0);
        if (cast() == GAMMA && castTicks() <= GAMMA_END) {
            Vec3 head = forehead();
            level().addParticle(VIOLET, head.x + random.nextGaussian() * 0.3, head.y + random.nextGaussian() * 0.3, head.z + random.nextGaussian() * 0.3, 0, 0, 0);
        }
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
        boolean visible = hasLineOfSight(target);
        boolean wounded = getHealth() < getMaxHealth() * 0.6F;
        long near = server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e)).size();
        boolean above = target.getY() - getY() > 5;
        if (ready(FIELD) && !KingLurkerRules.shielded(this) && (wounded && random.nextFloat() < 0.3F || random.nextFloat() < 0.06F)) begin(FIELD, 500);
        else if (near > 0 && ready(BLAST) && (near >= 2 || random.nextFloat() < 0.3F)) begin(BLAST, 400);
        else if (ready(CHILDREN) && KingLurkerRules.children(this, server) < 8 && random.nextFloat() < 0.12F) begin(CHILDREN, 1400);
        else if (ready(SOLDIERS) && KingLurkerRules.soldiers(this, server) < 4 && random.nextFloat() < 0.14F) begin(SOLDIERS, 1000);
        else if (visible && distance <= GAMMA_RANGE - 4 && ready(GAMMA) && random.nextFloat() < 0.35F) begin(GAMMA, 260);
        else if (ready(LEAP) && (distance > 12 || above || !withinReach(target) && getNavigation().isDone()) && random.nextFloat() < 0.5F) startLeap(server, target);
        else if (ready(LEAP) && random.nextFloat() < 0.08F) startLeap(server, target);   // now and then it flanks even up close
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        if (ability == CHILDREN || ability == SOLDIERS) playSound(UCDM.KING_LURKER_ROAR.get(), 4, 0.9F);
        if (ability == BLAST) playSound(UCDM.KING_LURKER_BLAST.get(), 5, 1);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (ability == LEAP) { tickLeap(server); return; }
        if (ability == FIELD) {
            if (castTicks == FIELD_RAISE) KingLurkerRules.raiseField(this, FIELD_TICKS);
            if (castTicks >= FIELD_CAST) endCast();
            return;
        }
        if (ability == BLAST) { tickBlast(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (ability) {
            case CHILDREN, SOLDIERS -> {
                if (castTicks < SUMMON_AT && castTicks % 3 == 0) server.sendParticles(KingLurkerRules.GOLD, getX(), getY() + getBbHeight() * 0.7, getZ(), 12, 3, 1.5, 3, 0);
                if (castTicks == SUMMON_AT) {
                    if (ability == CHILDREN) KingLurkerRules.summonChildren(this, server, target); else KingLurkerRules.summonSoldiers(this, server, target);
                    playSound(SoundEvents.WARDEN_EMERGE, 4, 0.6F);
                }
                if (castTicks >= SUMMON_CAST) endCast();
            }
            case GAMMA -> tickGamma(server, target);
            default -> endCast();
        }
    }
    void endCast() { finishLeap(); entityData.set(CAST, 0); globalCooldown = 16; rayVictims.clear(); }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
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
        Vec3 head = forehead();
        if (castTicks == 1) playSound(UCDM.KING_LURKER_GAMMA.get(), 4, 1);
        if (castTicks < GAMMA_START) {   // violet light gathers on the forehead
            for (int i = 0; i < 3; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), from = head.add(dir.scale(2.5)), v = dir.scale(-0.3);
                server.sendParticles(VIOLET, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
            }
            return;
        }
        if (castTicks == GAMMA_START) { rayVictims.clear(); rayVictims.addAll(rayTargets(server, target)); }
        if (castTicks <= GAMMA_END) {
            for (int i = 0; i < rayVictims.size(); i++) beam(server, head, rayVictims.get(i), i);
        }
        if (castTicks >= GAMMA_CAST) endCast();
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
    private void tickLeap(ServerLevel server) {
        if (leapStart == null) { endCast(); return; }
        if (castTicks < LEAP_WINDUP) { setDeltaMovement(0, getDeltaMovement().y, 0); return; }   // crouches, gathering itself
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
            // An after-image trail: rifts of reverse portal light and orange sparks along the path.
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
        if (castTicks >= LEAP_CAST) { entityData.set(CAST, 0); globalCooldown = 6; }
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
        if (castTicks >= BLAST_CAST) endCast();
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
        if (dodgeTicks > 0 || isLeaping()) return;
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
        if (level().isClientSide || dodgeCooldown > 0 || isLeaping() || !isAlive()) return;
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
        if (--dodgeTicks == 0) { if (dodgeKind() == DODGE_JUMP) setNoGravity(false); entityData.set(DODGE, 0); fallDistance = 0; }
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
        if (broken > 0) level().broadcastEntityEvent(this, (byte) 4);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        // Its own skills, its children and soldiers never hurt it; no monster but a boss even can.
        if (attacker == this || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (Config.KING_LURKER.passive("advanced_supremacy") && KingLurkerRules.subject(attacker)) return false;
        if (Config.KING_LURKER.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        if (KingLurkerRules.shielded(this)) return false;
        if (!level().isClientSide && Config.KING_LURKER.passive("supernatural_sense")) {
            if (direct instanceof Projectile projectile) { dodgeFrom(projectile.getDeltaMovement()); return false; }   // every projectile
            if (attacker instanceof LivingEntity && direct == attacker && !source.is(DamageTypeTags.IS_PROJECTILE) && random.nextDouble() < MELEE_DODGE_CHANCE && !isLeaping()) {
                dodgeFrom(null); return false;   // six blows in ten never land
            }
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.KING_LURKER.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.KING_LURKER.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    /** The Grim Lurker's call and a spider's cry, both slowed far down. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.KING_LURKER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.KING_LURKER_HURT.get(); }
    @Override public float getVoicePitch() { return 0.9F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 1.2F, 0.5F); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "king_lurker"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); finishLeap(); if (dodgeKind() == DODGE_JUMP) setNoGravity(false);
        bossBar.removeAllPlayers(); super.remove(reason);
    }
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
