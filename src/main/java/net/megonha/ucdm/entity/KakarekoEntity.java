package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.NightmareBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Kakareko, the Demon of Enigmatic Nightmares. The same class serves three roles: the real boss, its clones
 * (die to any damage, vanish with their owner) and the dream version met after sleeping, which only becomes
 * the real boss when caught with a Nightmare Catcher.
 */
public class KakarekoEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.KAKAREKO, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.KAKAREKO_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLONE = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DREAM = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    static final int LASER = 1, TORNADO = 2, CLONING = 3, FALSE_WALL = 4, NIGHTMARE = 5;
    static final int LASER_START = 20, LASER_END = 100, CLONE_LIFETIME = 600, NIGHTMARE_DURATION = 600;
    static final int DREAM_DURATION = 900, DREAM_APPROACH = 160;
    /** Model-space eye: the red eye on the small cube above the head, relative to the head pivot, in model pixels. */
    private static final Vector3f EYE_FROM_NECK = new Vector3f(0, 5.5F, 5.1F);
    private static final double SCALE = 2, PIXEL = SCALE / 16, NECK_HEIGHT = (1.501 + 15 / 16.0) * SCALE, NECK_FORWARD = 4 * PIXEL;
    private static final DustParticleOptions RED_DUST = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 2.5F);

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), castAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[6];
    private int castTicks, globalCooldown = 60, meleeAnimationTicks, blockedTicks, lastHurtSound = -100;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    // Clone
    private UUID cloneOwner;
    private int cloneLife;
    // False Wall
    private final Map<BlockPos, BlockState> portalBlocks = new LinkedHashMap<>();
    private Vec3 wallStart, wallEntry, wallExit, wallEnd;
    private boolean wallWasNoGravity;
    // Enigmatic Nightmare session (this boss took a target into the nightmare dimension)
    private UUID nightmareTarget;
    private int nightmareTicks;
    private ResourceKey<Level> returnLevel;
    private Vec3 returnPos;
    // Dream (first nightmare after sleeping)
    private UUID dreamer;
    private int dreamTicks, dreamApproach;

    public KakarekoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 450; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 950).add(Attributes.ATTACK_DAMAGE, 75)
                .add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.47).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(CLONE, false); builder.define(DREAM, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0 && dreamApproach == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public boolean isClone() { return entityData.get(CLONE); }
    public boolean isDream() { return entityData.get(DREAM); }
    public boolean isChanneling() { return entityData.get(CAST) != 0; }
    public boolean isFiringLaser() { return entityData.get(CAST) == LASER && castTicks >= LASER_START; }
    /** Skills are five times stronger inside the nightmare dimension. */
    public float power() { return level().dimension() == NightmareRealm.LEVEL ? 5 : 1; }

    void makeClone(KakarekoEntity owner) {
        entityData.set(CLONE, true); cloneOwner = owner.getUUID(); cloneLife = CLONE_LIFETIME; xpReward = 0;
        Arrays.fill(cooldowns, 0); cooldowns[CLONING] = Integer.MAX_VALUE; cooldowns[NIGHTMARE] = Integer.MAX_VALUE; globalCooldown = 20 + random.nextInt(40);
    }
    void makeDream(ServerPlayer player) {
        entityData.set(DREAM, true); dreamer = player.getUUID(); dreamTicks = DREAM_DURATION; dreamApproach = DREAM_APPROACH; xpReward = 0;
        cooldowns[NIGHTMARE] = Integer.MAX_VALUE; setTarget(player);
    }

    /** World position of the red eye, following body yaw, head yaw and head pitch like the model does. */
    public Vec3 eyeEmitter(float partial) {
        float bodyYaw = Mth.rotLerp(partial, yBodyRotO, yBodyRot), headYaw = Mth.rotLerp(partial, yHeadRotO, yHeadRot);
        float pitch = Mth.clamp(Mth.lerp(partial, xRotO, getXRot()), -30, 30);
        Vec3 neck = getPosition(partial).add(0, NECK_HEIGHT, 0).add(Vec3.directionFromRotation(0, bodyYaw).scale(NECK_FORWARD));
        Vec3 forward = Vec3.directionFromRotation(pitch, headYaw), up = Vec3.directionFromRotation(pitch - 90, headYaw);
        return neck.add(up.scale(EYE_FROM_NECK.y * PIXEL)).add(forward.scale(EYE_FROM_NECK.z * PIXEL));
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isChanneling() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (dreamApproach > 0 || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 16; } else super.handleEntityEvent(event);
    }

    @Override public void tick() {
        if (isChanneling()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, wallStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) {
            idleAnimation.animateWhen(!walkAnimation.isMoving() || isChanneling(), tickCount);
            castAnimation.animateWhen(isChanneling() && entityData.get(CAST) != FALSE_WALL, tickCount);
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (isClone() && tickClone(server)) return;
        if (isDream() && tickDream(server)) return;
        if (nightmareTarget != null && tickNightmare(server)) return;
        if (!isClone()) { bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth()); }
        if (tickCount % 20 == 0) { heal(Config.KAKAREKO.regeneration()); if (!isDream() && nightmareTarget == null) BossTargeting.acquire(this, server); }
        if (!isDream() && nightmareTarget == null) BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0 && cooldowns[i] != Integer.MAX_VALUE) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (dreamApproach > 0) { approachDreamer(target); return; }
        if (!isNoAi() && target != null && !isChanneling()) recoverObstacle(server, target);
        if (isChanneling()) { tickCast(server, target); return; }
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (target != null && BossTargeting.validVictim(this, target)) chooseAbility(target);
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean realBoss = !isClone(), canTravel = realBoss && !isDream() && level().dimension() != NightmareRealm.LEVEL;
        if ((distance > 20 || !super.hasLineOfSight(target)) && ready(FALSE_WALL) && random.nextFloat() < 0.6) begin(FALSE_WALL, 160);
        else if (canTravel && target instanceof Player && distance <= 32 && ready(NIGHTMARE) && random.nextFloat() < 0.1) begin(NIGHTMARE, 900);   // only players are dragged into the nightmare
        else if (realBoss && distance <= 40 && ready(CLONING) && random.nextFloat() < 0.2) begin(CLONING, 700);
        else if (distance <= 40 && ready(TORNADO) && random.nextFloat() < 0.3) begin(TORNADO, 200);
        else if (distance <= 64 && ready(LASER) && random.nextFloat() < 0.4) begin(LASER, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = entityData.get(CAST);
        if (ability == FALSE_WALL && wallStart != null) { tickWall(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        if (castTicks % 4 == 0) server.sendParticles(RED_DUST, getX(), getY() + getBbHeight() * 0.8, getZ(), 6, 1.2, 0.8, 1.2, 0);
        switch (ability) {
            case LASER -> {
                if (castTicks == LASER_START) EnergyBeams.startSound(this, 0.6F);
                if (castTicks >= LASER_START && castTicks <= LASER_END) eyeLaser(server, target);
                if (castTicks >= LASER_END + 10) endCast();
            }
            case TORNADO -> {
                if (castTicks == 20 || castTicks == 40) terrorStorm(server, target);
                if (castTicks >= 55) endCast();
            }
            case CLONING -> {
                if (castTicks == 20) clone(server);
                if (castTicks >= 30) endCast();
            }
            case FALSE_WALL -> { if (castTicks == 5 && !startWall(server, target)) endCast(); }
            case NIGHTMARE -> {
                if (castTicks % 2 == 0) server.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY() + 1, target.getZ(), 8, 0.6, 1, 0.6, 0.02);
                if (castTicks == 30) { endCast(); if (target instanceof Player) startNightmare(server, target); }
            }
            default -> endCast();
        }
    }
    private void endCast() {
        if (entityData.get(CAST) == LASER && castTicks >= LASER_START && castTicks < LASER_END) EnergyBeams.stopSound(this);
        finishWall(); entityData.set(CAST, 0); globalCooldown = 25;
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.getEyePosition().subtract(eyeEmitter(1));
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(Mth.clamp(pitch, -30, 30));
    }

    // --- Eye laser ---
    void eyeLaser(ServerLevel server, LivingEntity target) {
        Vec3 origin = eyeEmitter(1), end = SolarBeamGeometry.visualEnd(server, origin, target.getEyePosition());
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1),
                entity -> BossTargeting.validVictim(this, entity) || entity instanceof MonochromaticEntity)) {
            var body = victim.getBoundingBox().inflate(0.35);
            if (body.contains(origin) || body.clip(origin, end).isPresent()) EnergyBeams.hit(this, victim, Config.KAKAREKO.skill("eye_laser") * power(), 0);
        }
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new NightmareBeamPayload(getId(), target.getId(), origin, end));
    }

    // --- Terror Storm ---
    void terrorStorm(ServerLevel server, LivingEntity target) {
        var tornado = UCDM.TERROR_TORNADO.get().create(server); if (tornado == null) return;
        Vec3 aim = target.position().subtract(position()).multiply(1, 0, 1);
        if (aim.lengthSqr() < 0.01) aim = getLookAngle().multiply(1, 0, 1);
        // Deliberately imprecise: each tornado veers up to ±18 degrees from the target.
        double spread = Math.toRadians((random.nextDouble() * 2 - 1) * 18), cos = Math.cos(spread), sin = Math.sin(spread);
        aim = aim.normalize(); Vec3 heading = new Vec3(aim.x * cos - aim.z * sin, 0, aim.x * sin + aim.z * cos);
        tornado.setup(this, heading, Config.KAKAREKO.skill("terror_storm") * power());
        tornado.setPos(position().add(heading.scale(getBbWidth() / 2 + 3)));
        server.addFreshEntity(tornado);
        playSound(SoundEvents.ELYTRA_FLYING, 2.5F, 0.5F);
    }

    // --- Evil Cloning ---
    void clone(ServerLevel server) {
        int count = 4 + random.nextInt(4);
        List<Vec3> slots = new ArrayList<>();
        double phase = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i <= count; i++) {
            double angle = phase + i * Math.PI * 2 / (count + 1);
            Vec3 slot = BossMovement.nearbyLanding(server, this, position().add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6));
            if (slot != null) slots.add(slot);
        }
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        LivingEntity target = getTarget();
        for (int i = 0; i < slots.size(); i++) {
            Vec3 slot = slots.get(i);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, slot.x, slot.y + 2, slot.z, 30, 1, 1.5, 1, 0.02);
            server.sendParticles(ParticleTypes.SQUID_INK, slot.x, slot.y + 2, slot.z, 20, 1, 1.5, 1, 0.05);
            // One slot is kept for the original, so it hides among its copies.
            if (i == 0) { teleportTo(slot.x, slot.y, slot.z); continue; }
            var copy = UCDM.KAKAREKO.get().create(server); if (copy == null) continue;
            copy.makeClone(this); copy.moveTo(slot.x, slot.y, slot.z, getYRot(), 0); copy.setYHeadRot(getYRot()); copy.setYBodyRot(getYRot());
            copy.setHealth(getHealth()); if (target != null) copy.setTarget(target);
            server.addFreshEntity(copy);
        }
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.5F);
    }
    private boolean tickClone(ServerLevel server) {
        if (--cloneLife <= 0) { vanish(server); return true; }
        if (tickCount % 20 == 0) {
            Entity owner = cloneOwner == null ? null : server.getEntity(cloneOwner);
            if (!(owner instanceof KakarekoEntity boss) || !boss.isAlive()) { vanish(server); return true; }
            if (getTarget() == null && boss.getTarget() != null) setTarget(boss.getTarget());
        }
        return false;
    }
    private void vanish(ServerLevel server) {
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 40, 1, getBbHeight() / 3, 1, 0.03);
        server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 25, 1, getBbHeight() / 3, 1, 0.05);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.5F, 0.7F);
        endCast(); discard();
    }

    // --- False Wall ---
    boolean startWall(ServerLevel server, LivingEntity target) {
        Vec3 forward = target.position().subtract(position()).multiply(1, 0, 1);
        forward = forward.lengthSqr() < 0.01 ? getLookAngle().multiply(1, 0, 1).normalize() : forward.normalize();
        Vec3 look = target.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? forward : look.normalize();
        List<Vec3> sides = new ArrayList<>(List.of(look, look.scale(-1), new Vec3(-look.z, 0, look.x), new Vec3(look.z, 0, -look.x)));
        Collections.shuffle(sides, new java.util.Random(random.nextLong()));
        Vec3 exit = null;
        for (Vec3 side : sides) { exit = BossMovement.nearbyLanding(server, this, target.position().add(side.scale(7))); if (exit != null) break; }
        if (exit == null) return false;
        Vec3 toTarget = target.position().subtract(exit).multiply(1, 0, 1);
        toTarget = toTarget.lengthSqr() < 0.01 ? forward : toTarget.normalize();
        wallStart = position(); wallEntry = position().add(forward.scale(getBbWidth() / 2 + 2.5));
        wallExit = exit.subtract(toTarget.scale(1.5)); wallEnd = exit.add(toTarget.scale(2));
        portal(server, wallEntry, forward); portal(server, exit, toTarget);
        wallWasNoGravity = isNoGravity(); noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2.5F, 0.5F);
        return true;
    }
    /** Vertical ellipse, 7 wide and 10 tall, snapped to the closest cardinal plane: coal rim, redstone core. */
    private void portal(ServerLevel server, Vec3 center, Vec3 normal) {
        boolean spansZ = Math.abs(normal.x) > Math.abs(normal.z);
        BlockPos base = BlockPos.containing(center);
        for (int across = -3; across <= 3; across++) for (int up = 0; up <= 9; up++) {
            if (!insideEllipse(across, up)) continue;
            boolean rim = !insideEllipse(across - 1, up) || !insideEllipse(across + 1, up) || !insideEllipse(across, up - 1) || !insideEllipse(across, up + 1);
            BlockPos pos = spansZ ? base.offset(0, up, across) : base.offset(across, up, 0);
            if (!server.hasChunkAt(pos)) continue;
            BlockState original = server.getBlockState(pos);
            if (original.is(Blocks.BEDROCK) || original.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            portalBlocks.putIfAbsent(pos.immutable(), original);
            server.setBlock(pos, (rim ? Blocks.COAL_BLOCK : Blocks.REDSTONE_BLOCK).defaultBlockState(), 2);
        }
    }
    private static boolean insideEllipse(int across, int up) {
        double x = across / 3.5, y = (up - 4.5) / 5.0; return x * x + y * y <= 1;
    }
    private void tickWall(ServerLevel server) {
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        int t = castTicks - 5;
        if (t <= 20) { moveAlong(wallStart, wallEntry, t / 20.0); setInvisible(t >= 18); }
        else if (t <= 26) { setPos(wallExit); setInvisible(true); }
        else if (t <= 42) { moveAlong(wallExit, wallEnd, (t - 26) / 16.0); setInvisible(false); }
        for (Vec3 portal : new Vec3[]{wallEntry, wallExit}) server.sendParticles(RED_DUST, portal.x, portal.y + 4.5, portal.z, 8, 1, 2.5, 1, 0);
        if (t == 20) playSound(SoundEvents.ENDERMAN_TELEPORT, 2.5F, 0.4F);
        if (t >= 52) endCast();
    }
    private void moveAlong(Vec3 from, Vec3 to, double fraction) {
        Vec3 point = from.lerp(to, Math.min(1, fraction)); setPos(point);
        Vec3 direction = to.subtract(from);
        if (direction.horizontalDistanceSqr() > 0.01) { float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90; setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); }
    }
    private void finishWall() {
        if (wallStart != null) {
            if (castTicks - 5 > 20 && wallEnd != null) setPos(wallEnd);
            noPhysics = false; setNoGravity(wallWasNoGravity); setInvisible(false); setDeltaMovement(Vec3.ZERO);
            wallStart = null; wallEntry = null; wallExit = null; wallEnd = null;
        }
        restorePortals();
    }
    private void restorePortals() {
        if (portalBlocks.isEmpty() || !(level() instanceof ServerLevel server)) return;
        portalBlocks.forEach((pos, original) -> {
            if (!server.hasChunkAt(pos)) return;
            BlockState current = server.getBlockState(pos);
            if (current.is(Blocks.COAL_BLOCK) || current.is(Blocks.REDSTONE_BLOCK)) server.setBlock(pos, original, 3);
        });
        portalBlocks.clear();
    }

    // --- Enigmatic Nightmare ---
    void startNightmare(ServerLevel server, LivingEntity target) {
        if (!(target instanceof Player)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL); if (nightmare == null) return;
        BlockPos center = NightmareRealm.buildArena(nightmare, getUUID());
        NightmareRealm.rememberReturn(target, getUUID());
        Entity moved = NightmareRealm.send(target, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, -9)), 0);
        if (moved == null) return;
        nightmareTarget = moved.getUUID(); nightmareTicks = NIGHTMARE_DURATION;
        returnLevel = server.dimension(); returnPos = position();
        playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.8F);
        NightmareRealm.send(this, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, 9)), 180);
    }
    /** @return true when this tick was consumed by the session ending. */
    private boolean tickNightmare(ServerLevel server) {
        if (server.dimension() != NightmareRealm.LEVEL) { releaseNightmareTarget(); return false; }   // never made it in
        Entity target = server.getEntity(nightmareTarget);
        if (target instanceof LivingEntity living && living.isAlive()) setTarget(living);
        if (--nightmareTicks > 0 && target != null && target.isAlive()) return false;
        // Time is up, or the target died or left: both go back, or Kakareko returns alone and early.
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        endCast(); nightmareTarget = null;
        ServerLevel home = returnLevel == null ? null : server.getServer().getLevel(returnLevel);
        if (home == null) home = server.getServer().overworld();
        Vec3 back = returnPos == null ? Vec3.atBottomCenterOf(home.getSharedSpawnPos()) : returnPos;
        returnLevel = null; returnPos = null;
        NightmareRealm.send(this, home, back, getYRot());
        return true;
    }
    private void releaseNightmareTarget() {
        if (nightmareTarget == null || !(level() instanceof ServerLevel server)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL);
        Entity target = nightmare == null ? null : nightmare.getEntity(nightmareTarget);
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        nightmareTarget = null;
    }

    // --- Dream (first nightmare) ---
    private boolean tickDream(ServerLevel server) {
        Entity player = dreamer == null ? null : server.getEntity(dreamer);
        if (!(player instanceof ServerPlayer dreaming) || !dreaming.isAlive()) { discard(); return true; }
        if (--dreamTicks <= 0) {
            NightmareRealm.returnFromNightmare(dreaming);
            dreaming.displayClientMessage(Component.translatable("message.ucdm.kakareko.woke_up"), true);
            discard(); return true;
        }
        setTarget(dreaming);
        if (dreamApproach > 0 && --dreamApproach == 0) playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.9F);
        return false;
    }
    /** Slow, silent advance during the opening seconds of the first nightmare, giving time to use the catcher. */
    private void approachDreamer(LivingEntity target) {
        if (target == null) return;
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % 10 == 0 && distanceTo(target) > 5) getNavigation().moveTo(target, 0.35);
        else if (distanceTo(target) <= 5) getNavigation().stop();
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!isDream() || !stack.is(UCDM.NIGHTMARE_CATCHER.get()) || !player.getUUID().equals(dreamer)) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer dreaming && level() instanceof ServerLevel) {
            stack.consume(1, player);
            NightmareRealm.bringIntoReality(dreaming, this);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // --- Obstacles: break blocks to reach the target ---
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (obstacleCheck == server.getGameTime()) return;
        obstacleCheck = server.getGameTime();
        if (withinReach(target) && clearAttackPath(target)) { blockedTicks = 0; return; }
        double distance = distanceTo(target); if (Double.isNaN(progress) || distance <= progress - 1) { progress = distance; blockedTicks = 0; }
        Vec3 direction = target.position().subtract(position()).normalize(); var box = getBoundingBox().expandTowards(direction.scale(0.6));
        if (server.noCollision(this, box.deflate(0.00001)) && !(withinReach(target) && !clearAttackPath(target))) return;
        if (++blockedTicks < 60 || server.getGameTime() < nextBreak) return; nextBreak = server.getGameTime() + 10;
        box = getBoundingBox().expandTowards(direction.scale(1.25)); int broken = 0;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 8) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && server.getBlockEntity(pos) == null
                    && !state.getCollisionShape(server, pos).isEmpty() && server.destroyBlock(pos, false, this)) broken++;
        }
    }

    // --- Damage, death and passives ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (Config.KAKAREKO.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof KakarekoEntity || source.getDirectEntity() instanceof TerrorTornadoEntity)) return false;
        if (isClone() && !level().isClientSide && !isInvulnerableTo(source) && !source.is(DamageTypes.GENERIC_KILL)) {
            vanish((ServerLevel) level()); return true;   // clones break at the first hit
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    /** Nightmare Fuel: killing a target restores half of the maximum health; kills by clones feed the original. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel server) || !(event.getSource().getEntity() instanceof KakarekoEntity killer)) return;
        if (!Config.KAKAREKO.passive("nightmare_fuel") || event.getEntity() instanceof KakarekoEntity) return;
        KakarekoEntity fed = killer;
        if (killer.isClone() && killer.cloneOwner != null && server.getEntity(killer.cloneOwner) instanceof KakarekoEntity owner) fed = owner;
        if (!fed.isAlive() || fed.isClone()) return;
        fed.heal(fed.getMaxHealth() * 0.5F);
        server.sendParticles(RED_DUST, fed.getX(), fed.getY() + fed.getBbHeight() / 2, fed.getZ(), 40, 1, 1.5, 1, 0);
        fed.playSound(UCDM.KAKAREKO_LAUGH.get(), 3, 1.1F);
    }
    /** Killed inside the nightmare: the loot goes straight into the player's inventory, so it is not left behind there. */
    public static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof KakarekoEntity kakareko) || !(kakareko.level() instanceof ServerLevel server) || server.dimension() != NightmareRealm.LEVEL) return;
        ServerPlayer receiver = event.getSource().getEntity() instanceof ServerPlayer killer ? killer
                : kakareko.nightmareTarget != null && server.getEntity(kakareko.nightmareTarget) instanceof ServerPlayer target ? target : null;
        if (receiver == null) return;
        for (var drop : event.getDrops()) NightmareRealm.deliver(receiver, drop.getItem().copy());
        event.setCanceled(true);
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.KAKAREKO.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.KAKAREKO.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return isClone() ? null : UCDM.KAKAREKO_LAUGH.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.KAKAREKO_HURT.get(); }
    /** The slowed ghast cry lasts ~3 s, so it is limited to once every 1.5 s instead of on every hit. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldDropExperience() { return !isClone() && !isDream() && super.shouldDropExperience(); }
    @Override protected boolean shouldDropLoot() { return !isClone() && !isDream() && super.shouldDropLoot(); }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); if (!isClone()) net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "kakareko"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear();
        if (reason.shouldDestroy()) { finishWall(); releaseNightmareTarget(); }
        bossBar.removeAllPlayers(); super.remove(reason);
    }

    // --- Persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (!isClone() && !isDream()) tag.putBoolean("UcdmTrueForm", true);   // only the real one counts for the advancement
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        if (isClone()) { tag.putBoolean("Clone", true); tag.putInt("CloneLife", cloneLife); if (cloneOwner != null) tag.putUUID("CloneOwner", cloneOwner); }
        if (isDream() && dreamer != null) { tag.putUUID("Dreamer", dreamer); tag.putInt("DreamTicks", dreamTicks); tag.putInt("DreamApproach", dreamApproach); }
        if (nightmareTarget != null) {
            tag.putUUID("NightmareTarget", nightmareTarget); tag.putInt("NightmareTicks", nightmareTicks);
            if (returnLevel != null) tag.putString("ReturnLevel", returnLevel.location().toString());
            if (returnPos != null) { tag.putDouble("ReturnX", returnPos.x); tag.putDouble("ReturnY", returnPos.y); tag.putDouble("ReturnZ", returnPos.z); }
        }
        if (wallStart != null) {
            tag.put("WallPath", vectors(wallStart, wallEntry, wallExit, wallEnd)); tag.putBoolean("WallGravity", wallWasNoGravity);
        }
        ListTag portals = new ListTag();
        portalBlocks.forEach((pos, state) -> { CompoundTag entry = new CompoundTag(); entry.putLong("Pos", pos.asLong()); entry.put("State", NbtUtils.writeBlockState(state)); portals.add(entry); });
        tag.put("PortalBlocks", portals);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); castTicks = tag.getInt("CastTicks");
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= NIGHTMARE) entityData.set(CAST, ability);
        if (tag.getBoolean("Clone")) { entityData.set(CLONE, true); cloneLife = tag.getInt("CloneLife"); cloneOwner = tag.hasUUID("CloneOwner") ? tag.getUUID("CloneOwner") : null; xpReward = 0; }
        if (tag.hasUUID("Dreamer")) { entityData.set(DREAM, true); dreamer = tag.getUUID("Dreamer"); dreamTicks = tag.getInt("DreamTicks"); dreamApproach = tag.getInt("DreamApproach"); xpReward = 0; }
        if (tag.hasUUID("NightmareTarget")) {
            nightmareTarget = tag.getUUID("NightmareTarget"); nightmareTicks = tag.getInt("NightmareTicks");
            if (tag.contains("ReturnLevel")) returnLevel = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("ReturnLevel")));
            if (tag.contains("ReturnX")) returnPos = new Vec3(tag.getDouble("ReturnX"), tag.getDouble("ReturnY"), tag.getDouble("ReturnZ"));
        }
        if (tag.contains("WallPath")) {
            ListTag path = tag.getList("WallPath", Tag.TAG_LIST);
            wallStart = vector(path.getList(0)); wallEntry = vector(path.getList(1)); wallExit = vector(path.getList(2)); wallEnd = vector(path.getList(3));
            wallWasNoGravity = tag.getBoolean("WallGravity"); noPhysics = true; setNoGravity(true);
        }
        portalBlocks.clear();
        var blocks = level().holderLookup(Registries.BLOCK);
        for (Tag entry : tag.getList("PortalBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) entry;
            portalBlocks.put(BlockPos.of(compound.getLong("Pos")), NbtUtils.readBlockState(blocks, compound.getCompound("State")));
        }
    }
    private ListTag vectors(Vec3... points) {
        ListTag list = new ListTag();
        for (Vec3 point : points) list.add(newDoubleList(point.x, point.y, point.z));
        return list;
    }
    private static Vec3 vector(ListTag list) { return new Vec3(list.getDouble(0), list.getDouble(1), list.getDouble(2)); }
}
