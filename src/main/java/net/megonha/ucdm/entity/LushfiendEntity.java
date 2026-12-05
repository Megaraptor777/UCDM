package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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

/**
 * Lushfiend, the Elder of Lushness. Rises out of the ground of a lush cave to punish whoever slaughtered its axolotls.
 * Fights with giant mossy hands, wild vines (which also let it swing up to high ground), burrows, mind-controlled
 * creatures and thrown boulders, while its presence spreads moss and flowers around it.
 */
public class LushfiendEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.LUSHFIEND, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.LUSHFIEND_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(LushfiendEntity.class, EntityDataSerializers.BOOLEAN);
    static final int HANDS = 1, VINES = 2, BURROW = 3, CALL = 4, ROCKS = 5, SWING = 6;
    static final int EMERGE_TICKS = 60, CALL_DURATION = 600, CALL_RADIUS = 32, ROCK_FIRST_THROW = 25, ROCK_INTERVAL = 12;
    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), castAnimation = new AnimationState(),
            holdAnimation = new AnimationState(), throwAnimation = new AnimationState(), swingAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[7];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, throwAnimationTicks, blockedTicks, lastHurtSound = -100, emergeTicks, buriedTicks;
    private long obstacleCheck = Long.MIN_VALUE, nextHandBreak;
    private double progress = Double.NaN;
    private Vec3 emergeSurface, travelStart, travelEnd;
    private double travelHeight;
    private boolean travelWasNoGravity;
    private UUID swingVine;
    private final ArrayList<UUID> rocks = new ArrayList<>();

    public LushfiendEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1000; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2200).add(Attributes.ATTACK_DAMAGE, 240)
                .add(Attributes.ARMOR, 24).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(HUNTING, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0 && emergeTicks == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public boolean isChanneling() { return entityData.get(CAST) != 0 || emergeTicks > 0; }
    public boolean isHunting() { return entityData.get(HUNTING); }
    int cast() { return entityData.get(CAST); }

    /** Summoning: start buried below the surface and claw out of it over 3 seconds, already hunting the player. */
    public void beginEmergence(LivingEntity victim) {
        emergeSurface = position(); emergeTicks = EMERGE_TICKS;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(emergeSurface.add(0, -getBbHeight() - 1, 0));
        getPersistentData().putUUID("UcdmRevealedAggressor", victim.getUUID()); setTarget(victim);
    }
    /** Under the open daytime sky Lushfiend regenerates four times faster. */
    public boolean basking() {
        return Config.LUSHFIEND.passive("solar_absorption") && level().dimensionType().hasSkyLight() && level().isDay() && !level().isRainingAt(blockPosition().above((int) getBbHeight()))
                && level().canSeeSky(BlockPos.containing(getX(), getEyeY() + 1, getZ()));
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isChanneling() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 15; }
        else if (event == 5) { throwAnimation.start(tickCount); throwAnimationTicks = 16; }
        else super.handleEntityEvent(event);
    }

    @Override public void tick() {
        if (isChanneling()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, travelStart != null || emergeTicks > 0 ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) {
            idleAnimation.animateWhen(!walkAnimation.isMoving() || isChanneling(), tickCount);
            int ability = cast();
            if (--throwAnimationTicks <= 0) throwAnimation.stop();
            holdAnimation.animateWhen(ability == ROCKS && throwAnimationTicks <= 0, tickCount);
            castAnimation.animateWhen(ability != 0 && ability != ROCKS && ability != SWING, tickCount);
            swingAnimation.animateWhen(ability == SWING, tickCount);
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (emergeTicks > 0) { tickEmergence(server); return; }
        if (travelStart == null) recoverIfStuck(server);
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.LUSHFIEND.regeneration() * (basking() ? 4 : 1));
        if (tickCount % 40 == 0) proliferateMoss(server);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(HUNTING, target != null);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (cast() != 0) { tickCast(server, target); return; }
        if (target == null || isNoAi()) return;
        smashObstacles(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    /**
     * Safety net: outside the burrow, swing and emergence Lushfiend must never float or stay inside the ground. If it
     * is left without gravity or keeps suffocating for a second, it is put back on the nearest safe ground.
     */
    private void recoverIfStuck(ServerLevel server) {
        if (noPhysics) noPhysics = false;
        if (isNoGravity()) setNoGravity(false);
        if (!isInWall()) { buriedTicks = 0; return; }
        if (++buriedTicks < 20) return;
        buriedTicks = 0;
        Vec3 spot = BossMovement.nearbyLanding(server, this, position());
        if (spot != null) { teleportTo(spot.x, spot.y, spot.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
    }
    private void tickEmergence(ServerLevel server) {
        getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        double depth = (getBbHeight() + 1) * --emergeTicks / EMERGE_TICKS;
        setPos(emergeSurface.add(0, -depth, 0)); hurtMarked = true;
        BlockState ground = server.getBlockState(BlockPos.containing(emergeSurface).below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), emergeSurface.x, emergeSurface.y + 0.2, emergeSurface.z, 25, 1.2, 0.2, 1.2, 0.1);
        server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, emergeSurface.x, emergeSurface.y + 1, emergeSurface.z, 6, 1.5, 1, 1.5, 0);
        if (emergeTicks % 15 == 0) playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.4F);
        if (emergeTicks == 0) { setPos(emergeSurface); emergeSurface = null; noPhysics = false; setNoGravity(false); globalCooldown = 30; playSound(UCDM.LUSHFIEND_AMBIENT.get(), 5, 0.7F); }
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target), rise = target.getY() - getY();
        if (rise > 5 && ready(SWING) && random.nextFloat() < 0.7) begin(SWING, 100);
        else if ((distance > 22 || !super.hasLineOfSight(target)) && ready(BURROW) && random.nextFloat() < 0.5) begin(BURROW, 200);
        else if (distance <= 24 && ready(HANDS) && random.nextFloat() < 0.35) begin(HANDS, 220);
        else if (distance <= 16 && ready(VINES) && random.nextFloat() < 0.35) begin(VINES, 180);
        else if (distance >= 8 && distance <= 48 && ready(ROCKS) && random.nextFloat() < 0.35) begin(ROCKS, 240);
        else if (ready(CALL) && !callable().isEmpty() && random.nextFloat() < 0.2) begin(CALL, 900);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if ((ability == BURROW || ability == SWING) && travelStart != null) { tickTravel(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (ability) {
            case HANDS -> { if (castTicks == 15) summonHands(server, target); if (castTicks >= 30) endCast(); }
            case VINES -> { if (castTicks == 10) summonVines(server, target); if (castTicks >= 25) endCast(); }
            case BURROW -> { if (castTicks == 10 && !startBurrow(server, target)) endCast(); }
            case SWING -> { if (castTicks == 5 && !startSwing(server, target)) endCast(); }
            case CALL -> { if (castTicks == 20) callOfNature(server, target); if (castTicks >= 30) endCast(); }
            case ROCKS -> {
                if (castTicks == 5) raiseRocks(server);
                if (castTicks >= ROCK_FIRST_THROW && (castTicks - ROCK_FIRST_THROW) % ROCK_INTERVAL == 0) throwRock(server, target, (castTicks - ROCK_FIRST_THROW) / ROCK_INTERVAL);
                if (castTicks >= ROCK_FIRST_THROW + Math.max(0, rocks.size() - 1) * ROCK_INTERVAL + 14) endCast();
            }
            default -> endCast();
        }
    }
    private void endCast() { finishTravel(); dropHeldRocks(); entityData.set(CAST, 0); globalCooldown = 25; }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 30 * 30));
        list.add(0, target); return list;
    }
    private static Vec3 ground(ServerLevel server, Vec3 point) {
        BlockPos pos = BlockPos.containing(point.x, point.y + 0.5, point.z);
        for (int i = 0; i < 6 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); i++) pos = pos.above();
        for (int i = 0; i < 10 && server.getBlockState(pos.below()).getCollisionShape(server, pos.below()).isEmpty(); i++) pos = pos.below();
        return new Vec3(point.x, pos.getY(), point.z);
    }

    // --- Lush Hands ---
    void summonHands(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8);
        int count = 2 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            int action = i == 0 && victim.getBbHeight() <= 3 ? LushHandEntity.GRAB : random.nextBoolean() ? LushHandEntity.PUNCH : LushHandEntity.SMASH;
            double angle = random.nextDouble() * Math.PI * 2, distance = action == LushHandEntity.GRAB ? 1.2 : action == LushHandEntity.SMASH ? 4 : 3;
            Vec3 base = ground(server, victim.position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
            spawnHand(server, base, victim, action, null);
        }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.WARDEN_DIG, 2, 0.6F);
    }
    LushHandEntity spawnHand(ServerLevel server, Vec3 base, LivingEntity target, int action, Vec3 facing) {
        var hand = UCDM.LUSH_HAND.get().create(server); if (hand == null) return null;
        Vec3 toward = facing != null ? facing : target.position().subtract(base).multiply(1, 0, 1);
        float yaw = toward.lengthSqr() < 0.01 ? getYRot() : (float) Math.toDegrees(Math.atan2(toward.z, toward.x)) - 90;
        hand.moveTo(base.x, base.y, base.z, yaw, 0);
        hand.setup(this, target, action, Config.LUSHFIEND.skill("lush_hands"), Config.LUSHFIEND.skill("hand_crush"));
        server.addFreshEntity(hand); return hand;
    }
    /** The hands also clear walls: when blocked for a second, one bursts up and smashes a wide path toward the target. */
    private void smashObstacles(ServerLevel server, LivingEntity target) {
        if (obstacleCheck == server.getGameTime()) return;
        obstacleCheck = server.getGameTime();
        if (withinReach(target) && clearAttackPath(target)) { blockedTicks = 0; return; }
        double distance = distanceTo(target); if (Double.isNaN(progress) || distance <= progress - 1) { progress = distance; blockedTicks = 0; }
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (server.noCollision(this, getBoundingBox().expandTowards(direction.scale(0.6)).deflate(0.00001)) && !(withinReach(target) && !clearAttackPath(target))) return;
        if (++blockedTicks < 20 || server.getGameTime() < nextHandBreak) return;
        nextHandBreak = server.getGameTime() + 40;
        Vec3 base = position().add(direction.scale(getBbWidth() / 2 + 0.5));
        spawnHand(server, base, target, LushHandEntity.BREAK, direction);
    }

    // --- Wild Vines ---
    void summonVines(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 6);
        int count = 3 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            int mode = i == 0 ? LushVineEntity.GRAB : i == 1 ? LushVineEntity.PULL : LushVineEntity.WHIP;
            double angle = i * Math.PI * 2 / count + random.nextDouble() * 0.5;
            Vec3 base = ground(server, position().add(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5));
            var vine = UCDM.LUSH_VINE.get().create(server); if (vine == null) continue;
            vine.moveTo(base.x, base.y, base.z, 0, 0);
            vine.setup(this, victim, mode, Config.LUSHFIEND.skill("wild_vine"), Config.LUSHFIEND.skill("vine_squeeze"), 8 + i * 3);
            server.addFreshEntity(vine);
        }
    }
    /** Vine swing: lash a vine onto the high ground near the target and swing up to it, like a grappling hook. */
    boolean startSwing(ServerLevel server, LivingEntity target) {
        Vec3 aim = target.position().add(0, 2, 0), from = position().add(0, getBbHeight(), 0);
        var hit = server.clip(new ClipContext(from, from.add(aim.subtract(from).normalize().scale(32)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 anchor = hit.getType() == HitResult.Type.MISS ? aim.add(0, 3, 0) : hit.getLocation();
        Vec3 landing = null;
        for (Vec3 offset : new Vec3[]{Vec3.ZERO, new Vec3(3, 0, 0), new Vec3(-3, 0, 0), new Vec3(0, 0, 3), new Vec3(0, 0, -3)}) {
            landing = BossMovement.nearbyLanding(server, this, target.position().add(offset)); if (landing != null) break;
        }
        if (landing == null) return false;
        var vine = UCDM.LUSH_VINE.get().create(server);
        if (vine != null) {
            vine.moveTo(anchor.x, anchor.y, anchor.z, 0, 0); vine.setup(this, this, LushVineEntity.SWING, 0, 0, 0);
            server.addFreshEntity(vine); swingVine = vine.getUUID();
        }
        playSound(UCDM.LUSHFIEND_WHIP.get(), 3, 0.8F);
        startTravel(landing, Math.max(3, anchor.y - Math.max(getY(), landing.y)) * 0.6);
        return true;
    }

    // --- Dangerous Burrow ---
    boolean startBurrow(ServerLevel server, LivingEntity target) {
        Vec3 forward = target.getLookAngle().multiply(1, 0, 1); forward = forward.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : forward.normalize();
        for (Vec3 side : new Vec3[]{forward, forward.scale(-1), new Vec3(-forward.z, 0, forward.x), new Vec3(forward.z, 0, -forward.x)}) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(side.scale(6)));
            if (landing == null) continue;
            playSound(SoundEvents.WARDEN_DIG, 3, 0.6F);
            startTravel(landing, -1);
            return true;
        }
        return false;
    }
    /** Shared by the burrow (height < 0: down, across underground, up) and the vine swing (an arc through the air). */
    private void startTravel(Vec3 destination, double arcHeight) {
        travelStart = position(); travelEnd = destination; travelHeight = arcHeight; travelWasNoGravity = isNoGravity();
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO); castTicks = 0;
    }
    private void tickTravel(ServerLevel server) {
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (travelHeight < 0) {   // burrow: 15 ticks down, 5 hidden, 15 up at the exit
            double depth = getBbHeight() + 1;
            Vec3 hole = castTicks <= 20 ? travelStart : travelEnd;
            if (castTicks <= 15) setPos(travelStart.add(0, -depth * castTicks / 15.0, 0));
            else if (castTicks <= 20) setPos(travelEnd.add(0, -depth, 0));
            else setPos(travelEnd.add(0, -depth * (35 - Math.min(35, castTicks)) / 15.0, 0));
            BlockState ground = server.getBlockState(BlockPos.containing(hole).below());
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), hole.x, hole.y + 0.2, hole.z, 12, 1, 0.2, 1, 0.1);
            if (castTicks >= 35) endCast();
        } else {                  // swing: an arc under the vine
            double fraction = Math.min(1, castTicks / 30.0);
            setPos(travelStart.lerp(travelEnd, fraction).add(0, Math.sin(Math.PI * fraction) * travelHeight, 0));
            if (castTicks >= 30) endCast();
        }
    }
    private void finishTravel() {
        if (travelStart != null) {
            setPos(castTicks >= 15 && travelEnd != null ? travelEnd : travelStart);
            noPhysics = false; setNoGravity(travelWasNoGravity); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
            travelStart = null; travelEnd = null;
        }
        if (swingVine != null && level() instanceof ServerLevel server && server.getEntity(swingVine) instanceof LushVineEntity vine) vine.discard();
        swingVine = null;
    }

    // --- Call of Monstrous Nature ---
    private List<Mob> callable() {
        return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(CALL_RADIUS), mob -> mob != this && mob.isAlive() && BossCategory.of(mob) == null
                && mob.getHealth() < getHealth() && mob.distanceToSqr(this) <= CALL_RADIUS * CALL_RADIUS && mob != getTarget());
    }
    void callOfNature(ServerLevel server, LivingEntity target) {
        for (Mob mob : callable()) {
            LushfiendCall.command(mob, this, target, CALL_DURATION);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), 6, 0.3, 0.3, 0.3, 0);
        }
        playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 3, 0.5F); playSound(SoundEvents.RAVAGER_ROAR, 3, 0.7F);
    }

    // --- Rock Throw ---
    void raiseRocks(ServerLevel server) {
        dropHeldRocks(); int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            var rock = UCDM.LUSH_ROCK.get().create(server); if (rock == null) continue;
            rock.hold(this, count == 1 ? 1 : count == 2 ? i * 2 : i, Config.LUSHFIEND.skill("rock_throw"));
            server.addFreshEntity(rock); rocks.add(rock.getUUID());
        }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.45F);
    }
    void throwRock(ServerLevel server, LivingEntity target, int index) {
        if (index >= rocks.size()) return;
        if (server.getEntity(rocks.get(index)) instanceof LushRockEntity rock && rock.isHeld()) {
            level().broadcastEntityEvent(this, (byte) 5);
            rock.launch(target.position().add(target.getDeltaMovement().scale(4)));
            playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.6F);
        }
    }
    private void dropHeldRocks() {
        if (level() instanceof ServerLevel server) for (UUID id : rocks)
            if (server.getEntity(id) instanceof LushRockEntity rock && rock.isHeld()) rock.discard();
        rocks.clear();
    }

    // --- Moss Proliferation ---
    /** Every two seconds a few blocks around Lushfiend turn mossy, and moss and grass sprout lush plants and flowers. */
    void proliferateMoss(ServerLevel server) {
        if (!Config.LUSHFIEND.passive("moss_proliferation")) return;
        for (int i = 0; i < 10; i++) {
            BlockPos pos = blockPosition().offset(random.nextInt(21) - 10, random.nextInt(9) - 4, random.nextInt(21) - 10);
            if (!server.hasChunkAt(pos) || server.getBlockEntity(pos) != null) continue;
            BlockState state = server.getBlockState(pos);
            BlockState mossy = mossyVersion(state);
            if (mossy != null && exposed(server, pos)) { server.setBlockAndUpdate(pos, mossy); continue; }
            BlockPos above = pos.above();
            if ((state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.GRASS_BLOCK)) && server.getBlockState(above).isAir() && random.nextFloat() < 0.4) {
                BlockState plant = plant();
                // Solid plants (azaleas) never sprout inside or right next to a creature: Lushfiend used to grow them in
                // its own body and get stuck, crawling and suffocating.
                boolean solid = !plant.getCollisionShape(server, above).isEmpty();
                if (plant.canSurvive(server, above) && (!solid || server.getEntitiesOfClass(LivingEntity.class, new AABB(above).inflate(1.5)).isEmpty()))
                    server.setBlockAndUpdate(above, plant);
            }
        }
    }
    private static boolean exposed(ServerLevel server, BlockPos pos) {
        for (Direction direction : Direction.values()) if (server.getBlockState(pos.relative(direction)).isAir()) return true;
        return false;
    }
    private static BlockState mossyVersion(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.COBBLESTONE) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (block == Blocks.STONE_BRICKS) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (block == Blocks.COBBLESTONE_STAIRS || block == Blocks.COBBLESTONE_SLAB || block == Blocks.COBBLESTONE_WALL) return null;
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
        if (emergeTicks > 0 && !source.is(DamageTypes.GENERIC_KILL)) return false;
        if (Config.LUSHFIEND.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.getEntity() instanceof LushfiendEntity
                || source.getDirectEntity() instanceof LushRockEntity || source.getDirectEntity() instanceof LushHandEntity || source.getDirectEntity() instanceof LushVineEntity)) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.LUSHFIEND.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.LUSHFIEND.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.LUSHFIEND_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.LUSHFIEND_HURT.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "lushfiend"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) { finishTravel(); dropHeldRocks(); } bossBar.removeAllPlayers(); super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (emergeSurface != null) { tag.putInt("EmergeTicks", emergeTicks); tag.putDouble("EmergeX", emergeSurface.x); tag.putDouble("EmergeY", emergeSurface.y); tag.putDouble("EmergeZ", emergeSurface.z); }
        ListTag ids = new ListTag(); for (UUID id : rocks) ids.add(NbtUtils.createUUID(id)); tag.put("Rocks", ids);
        if (travelStart != null) {   // saved mid-burrow or mid-swing: remember the safe ground it would end on, not the tunnel
            Vec3 safe = castTicks >= 15 && travelEnd != null ? travelEnd : travelStart;
            tag.putDouble("TravelSafeX", safe.x); tag.putDouble("TravelSafeY", safe.y); tag.putDouble("TravelSafeZ", safe.z);
            tag.putBoolean("TravelNoGravity", travelWasNoGravity);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.contains("EmergeX")) {
            emergeTicks = tag.getInt("EmergeTicks"); emergeSurface = new Vec3(tag.getDouble("EmergeX"), tag.getDouble("EmergeY"), tag.getDouble("EmergeZ"));
            if (emergeTicks > 0) { noPhysics = true; setNoGravity(true); }
        }
        rocks.clear(); ListTag ids = tag.getList("Rocks", Tag.TAG_INT_ARRAY); for (int i = 0; i < ids.size(); i++) rocks.add(NbtUtils.loadUUID(ids.get(i)));
        if (tag.contains("TravelSafeX")) {
            setPos(tag.getDouble("TravelSafeX"), tag.getDouble("TravelSafeY"), tag.getDouble("TravelSafeZ"));
            setNoGravity(tag.getBoolean("TravelNoGravity")); noPhysics = false;
        }
    }
}
