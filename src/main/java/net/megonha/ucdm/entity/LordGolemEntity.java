package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Lord Golem, the Ideal Elder: a towering construct of black stone traced with cyan light and one red eye. It heals
 * faster than any other Elder and tears through anything but bedrock to reach its prey. Its eye fires a wide red laser
 * that sets everything alight and, held long enough on a block, melts even obsidian and netherite; sometimes the laser
 * swells into a Concentrated Ray that disintegrates the ground it touches. It curls into a black-and-cyan cube and
 * rolls through everything like an armadillo, bursts in a cyan Ideal Explosion, raises giant Ideal Spikes under its
 * foes and rips a huge chunk out of the ground or a wall to hurl at them.
 */
public class LordGolemEntity extends Monster implements Releases.Caster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.LORD_GOLEM, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.LORD_GOLEM_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(LordGolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CONCENTRATED = SynchedEntityData.defineId(LordGolemEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int LASER = 1, ROLL = 2, BLAST = 3, SPIKES = 4, BOULDER = 5, ABILITY_COUNT = 6;
    public static final int LASER_START = 16, LASER_END = 76, LASER_CAST = 84;
    public static final int ROLL_CURL = 10, ROLL_END = 70, ROLL_CAST = 80, BLAST_AT = 30, BLAST_CAST = 46, SPIKES_AT = 18, SPIKES_CAST = 40, SPIKE_TARGETS = 10;
    public static final int BOULDER_RIP = 16, BOULDER_THROW = 34, BOULDER_CAST = 44;
    static final double LASER_RANGE = 40, BIG_LASER_RANGE = 64, LASER_RADIUS = 1.0, BIG_LASER_RADIUS = 2.6, BLAST_RADIUS = 9, SPIKE_RANGE = 24, ROLL_SPEED = 1.0;
    static final float CONCENTRATED_CHANCE = 0.3F;
    /** Model pixels to blocks: the model is drawn at three times its size. */
    static final double PX = 3 / 16.0;
    public static final int CYAN = 0x3CF0FF;
    static final DustParticleOptions CYAN_DUST = new DustParticleOptions(new Vector3f(0.24F, 0.94F, 1F), 1.8F),
            BLACK_DUST = new DustParticleOptions(new Vector3f(0.06F, 0.07F, 0.08F), 2F), RED_DUST = new DustParticleOptions(new Vector3f(1F, 0.12F, 0.08F), 1.6F);

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), castAnimation = new AnimationState();
    /** Client: the cast being animated (kept after it ends, so the pose can blend out). */
    public int shownCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, idleTicks;
    private long nextBreak;
    private Vec3 aim, rollDirection;
    private final Map<BlockPos, Float> heat = new HashMap<>();
    private final Set<UUID> rolledOver = new HashSet<>();
    private GolemBoulderEntity boulder;
    /** The prey the cube was aimed at when it curled up: it keeps rolling at it even through walls that hide it. */
    private LivingEntity rollTarget;

    public LordGolemEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1100; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3000).add(Attributes.ATTACK_DAMAGE, 300)
                .add(Attributes.ARMOR, 32).add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(CONCENTRATED, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    /** Whether the current laser is the huge Concentrated Ray. */
    public boolean concentrated() { return entityData.get(CONCENTRATED); }
    public int castTicks() { return castTicks; }
    /** Whether it is curled up into its rolling cube right now. */
    public boolean isRolling() { return cast() == ROLL && castTicks >= ROLL_CURL && castTicks < ROLL_END; }
    float skill(String name) { return Config.LORD_GOLEM.skill(name); }
    static float boulderDamage() { return Config.LORD_GOLEM.skill("municipal_boulder"); }
    boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.IRON_GOLEM_ATTACK, 3, 0.5F);
        boolean hit = victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hit) victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.6, 0));   // thrown up like an iron golem's toss
        return hit;
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** The single red eye, 61.5 px up and 4 px ahead on the model. */
    public Vec3 eye() { return local(0, 61.5 * PX, 4.5 * PX); }
    /** Where the boulder is held, above its head between the raised hands. */
    public Vec3 hands() { return local(0, 72 * PX, 2 * PX); }
    Vec3 core() { return position().add(0, getBbHeight() * 0.45, 0); }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting() && !isRolling()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        heal(Config.LORD_GOLEM.regeneration() / 20F);   // continuous: a little every tick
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
        // Cyan sparks crawl over its seams; the eye smoulders.
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.6), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.6), 0, 0, 0);
        if (random.nextInt(6) == 0) { Vec3 e = eye(); level().addParticle(RED_DUST, e.x, e.y, e.z, 0, 0.01, 0); }
        if (isRolling() && random.nextInt(2) == 0) level().addParticle(CYAN_DUST, getRandomX(0.7), getY() + random.nextDouble() * 3, getRandomZ(0.7), 0, 0, 0);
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
        if (near > 0 && ready(BLAST) && (near >= 2 || random.nextFloat() < 0.3F)) begin(BLAST, 440);
        else if (distance <= SPIKE_RANGE && ready(SPIKES) && random.nextFloat() < 0.3F) begin(SPIKES, 300);
        else if (distance >= 8 && distance <= 40 && ready(ROLL) && random.nextFloat() < 0.3F) begin(ROLL, 360);
        else if (visible && distance <= LASER_RANGE - 4 && ready(LASER) && random.nextFloat() < 0.35F) beginLaser(random.nextFloat() < CONCENTRATED_CHANCE);
        else if (visible && distance >= 6 && distance <= 40 && ready(BOULDER) && random.nextFloat() < 0.3F) begin(BOULDER, 320);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case ROLL -> playSound(UCDM.LORD_GOLEM_TRANSFORM.get(), 4, 1);
            case BLAST -> playSound(UCDM.LORD_GOLEM_BLAST.get(), 5, 1);
            case SPIKES -> playSound(UCDM.LORD_GOLEM_TRANSFORM.get(), 3, 0.7F);
            default -> { }
        }
    }
    void beginLaser(boolean big) {
        begin(LASER, big ? 420 : 260);
        entityData.set(CONCENTRATED, big); aim = null; heat.clear();
        playSound(big ? UCDM.LORD_GOLEM_LASER_BIG.get() : UCDM.LORD_GOLEM_LASER.get(), 4, 1);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case LASER -> tickLaser(server, target);
            case ROLL -> tickRoll(server, target);
            case BLAST -> tickBlast(server);
            case SPIKES -> tickSpikes(server, target);
            case BOULDER -> tickBoulder(server, target);
            default -> endCast();
        }
    }
    void endCast() {
        entityData.set(CAST, 0); entityData.set(CONCENTRATED, false); globalCooldown = 16;
        heat.clear(); rolledOver.clear(); rollDirection = null; rollTarget = null;
        if (boulder != null && boulder.isHeld()) boulder.drop(); boulder = null;
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    // --- Elite Eye Ray ---
    /**
     * A wide red laser from the eye, following its prey: 32 damage per tick to everything in the beam, setting it alight
     * and ignoring invulnerability frames. Held on one block, it heats it until it gives way (obsidian and netherite
     * included). The Concentrated Ray is much wider, twice as strong, reaches further and disintegrates the ground it hits.
     */
    private void tickLaser(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        Vec3 wanted = target.position().add(0, target.getBbHeight() * 0.5, 0);
        aim = aim == null ? wanted : aim.lerp(wanted, concentrated() ? 0.08 : 0.15);   // it sweeps after its prey rather than snapping to it
        faceTarget(aim);
        Vec3 from = eye();
        if (castTicks < LASER_START) {
            for (int i = 0; i < (concentrated() ? 6 : 3); i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = from.add(dir.scale(concentrated() ? 3 : 1.5)), v = dir.scale(-0.25);
                server.sendParticles(RED_DUST, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            return;
        }
        if (castTicks <= LASER_END) fireLaser(server, from, aim);
        if (castTicks >= LASER_CAST) endCast();
    }
    /** One tick of the laser from {@code from} toward {@code toward}; returns where it ended. */
    Vec3 fireLaser(ServerLevel server, Vec3 from, Vec3 toward) {
        boolean big = concentrated();
        double range = big ? BIG_LASER_RANGE : LASER_RANGE, radius = big ? BIG_LASER_RADIUS : LASER_RADIUS;
        Vec3 direction = toward.subtract(from).normalize(), far = from.add(direction.scale(range));
        BlockHitResult block = server.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new ElectroniteArcPayload(getId(),
                big ? ElectroniteArcPayload.GOLEM_LASER_BIG : ElectroniteArcPayload.GOLEM_LASER, ElectroniteArcPayload.GOLEM_EYE, -1, from, end, 3));
        double length = from.distanceTo(end);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(radius + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double along = offset.dot(direction);
            if (along < 0 || along > length + victim.getBbWidth()) continue;
            if (offset.subtract(direction.scale(along)).length() > radius + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2) continue;
            EnergyBeams.hit(this, victim, from, skill(big ? "concentrated_laser" : "eye_laser"), 6);
        }
        if (block.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            if (big) disintegrate(server, end, BIG_LASER_RADIUS + 0.4);
            else melt(server, pos);
            if (castTicks % 4 == 0) ignite(server, pos.relative(block.getDirection()));
            server.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, big ? 3 : 1, 0.2, 0.2, 0.2, 0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, end.x, end.y, end.z, big ? 4 : 1, 0.3, 0.3, 0.3, 0.02);
        }
        return end;
    }
    /** Heat builds in the block the laser rests on; it gives way after about 0.8 tick per point of hardness (obsidian: 2 s). */
    void melt(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) return;
        float needed = Math.max(1, state.getDestroySpeed(server, pos) * 0.8F), now = heat.merge(pos.immutable(), 1F, Float::sum);
        if (now % 3 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        if (now >= needed) { server.destroyBlock(pos, false, this); heat.remove(pos); server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05); }
    }
    /** The Concentrated Ray leaves almost nothing of what it touches: every breakable block around the impact is vaporised. */
    void disintegrate(ServerLevel server, Vec3 center, double radius) {
        BlockPos middle = BlockPos.containing(center);
        int r = Mth.ceil(radius), gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (gone >= 40 || pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && random.nextFloat() < 0.85F) { server.removeBlock(pos, false); gone++; }
        }
        if (gone > 0) server.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 20, radius * 0.5, radius * 0.5, radius * 0.5, 0.05);
    }
    private void ignite(ServerLevel server, BlockPos pos) {
        if (server.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP) && !Jets.shelters(server, pos, getEyePosition())) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
    }

    // --- Scaled Armadillo ---
    /** It curls into a black-and-cyan cube and rolls at its prey, flattening (500) everything in the way and ploughing through blocks. */
    private void tickRoll(ServerLevel server, LivingEntity target) {
        if (castTicks < ROLL_CURL) { if (target != null) { faceTarget(target.position()); rollTarget = target; } return; }
        if (castTicks < ROLL_END) {
            Vec3 wanted = rollTarget != null && rollTarget.isAlive() ? rollTarget.position().subtract(position()).multiply(1, 0, 1) : Vec3.directionFromRotation(0, yBodyRot);
            wanted = wanted.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : wanted.normalize();
            rollDirection = rollDirection == null ? wanted : rollDirection.lerp(wanted, 0.12).normalize();   // it can be dodged: it turns slowly
            setDeltaMovement(rollDirection.x * ROLL_SPEED, getDeltaMovement().y, rollDirection.z * ROLL_SPEED); hurtMarked = true;
            faceTarget(position().add(rollDirection));
            plough(server);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), e -> BossTargeting.validVictim(this, e) && !rolledOver.contains(e.getUUID()))) {
                rolledOver.add(victim.getUUID());
                if (victim.hurt(damageSources().mobAttack(this), skill("armadillo"))) victim.knockback(2.5, -rollDirection.x, -rollDirection.z);
            }
            if (castTicks % 8 == 0) playSound(UCDM.LORD_GOLEM_ROLL.get(), 4, 0.9F + random.nextFloat() * 0.2F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(blockPosition().below())), getX(), getY() + 0.2, getZ(), 8, 1.5, 0.1, 1.5, 0.1);
            return;
        }
        if (castTicks == ROLL_END) { setDeltaMovement(0, getDeltaMovement().y, 0); playSound(UCDM.LORD_GOLEM_TRANSFORM.get(), 4, 1.2F); }
        if (castTicks >= ROLL_CAST) endCast();
    }
    /** Everything but bedrock in front of the rolling cube is smashed (the floor it rolls on is spared). */
    private void plough(ServerLevel server) {
        AABB ahead = getBoundingBox().expandTowards(rollDirection.scale(2)).inflate(0.2, 0, 0.2);
        int floor = Mth.floor(getY() + 0.01), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(ahead.minX, ahead.minY, ahead.minZ), BlockPos.containing(ahead.maxX, ahead.maxY, ahead.maxZ))) {
            if (broken >= 80) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 8 == 0, this)) broken++;
        }
    }
    public Set<UUID> rolledOver() { return rolledOver; }

    // --- Ideal Explosion ---
    private boolean blastReaches(LivingEntity victim) {
        Vec3 center = core(); AABB box = victim.getBoundingBox();
        double dx = Math.max(box.minX - center.x, Math.max(0, center.x - box.maxX)), dy = Math.max(box.minY - center.y, Math.max(0, center.y - box.maxY)),
                dz = Math.max(box.minZ - center.z, Math.max(0, center.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz <= BLAST_RADIUS * BLAST_RADIUS;
    }
    private void tickBlast(ServerLevel server) {
        Vec3 center = core();
        if (castTicks < BLAST_AT) {   // cyan light pours along its seams and gathers in its chest
            double angle = castTicks * 0.5, radius = BLAST_RADIUS * (1 - castTicks / (double) BLAST_AT) + 1;
            for (int i = 0; i < 6; i++) {
                double a = angle + i * Math.PI / 3;
                Vec3 p = center.add(Math.cos(a) * radius, Math.sin(a * 0.5) * 2.5, Math.sin(a) * radius);
                server.sendParticles(i % 3 == 0 ? BLACK_DUST : CYAN_DUST, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
            }
            if (castTicks % 4 == 0) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 10, 1.5, 2, 1.5, 0.1);
            return;
        }
        if (castTicks == BLAST_AT) explode(server);
        if (castTicks >= BLAST_CAST) endCast();
    }
    /** A cyan sphere bursts out to 9 blocks: 600 damage and paralysis to everything it reaches. */
    void explode(ServerLevel server) {
        Vec3 center = core();
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS, CYAN, 24));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) BLAST_RADIUS * 0.8F, 0x0E6F80, 30));
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 90; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            server.sendParticles(i % 4 == 0 ? BLACK_DUST : CYAN_DUST, center.x, center.y, center.z, 0, dir.x, dir.y, dir.z, 0.9 + random.nextDouble());
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS), e -> BossTargeting.validVictim(this, e) && blastReaches(e))) {
            if (!victim.hurt(damageSources().explosion(this, this), skill("ideal_explosion"))) continue;
            paralyze(victim, 100);
        }
    }
    static void paralyze(LivingEntity victim, int ticks) {
        Paralysis.apply(victim, ticks);
        victim.addEffect(new MobEffectInstance(UCDM.PARALYSIS, ticks, 0));
    }

    // --- Ideal Spikes ---
    /** Giant black-and-cyan spikes burst out of the ground under up to ten foes: 300 damage and paralysis each. */
    private void tickSpikes(ServerLevel server, LivingEntity target) {
        if (castTicks < SPIKES_AT) {   // it slams both fists down; cracks of cyan light run out across the ground
            if (castTicks % 2 == 0) for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4, d = castTicks / (double) SPIKES_AT * SPIKE_RANGE * 0.6;
                server.sendParticles(CYAN_DUST, getX() + Math.cos(a) * d, getY() + 0.15, getZ() + Math.sin(a) * d, 2, 0.3, 0, 0.3, 0);
            }
            return;
        }
        if (castTicks == SPIKES_AT) impale(server, target);
        if (castTicks >= SPIKES_CAST) endCast();
    }
    int impale(ServerLevel server, LivingEntity target) {
        List<LivingEntity> victims = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SPIKE_RANGE),
                e -> BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= SPIKE_RANGE * SPIKE_RANGE));
        victims.sort(Comparator.comparingDouble(e -> e == target ? -1 : e.distanceToSqr(this)));
        int hit = 0;
        for (LivingEntity victim : victims.subList(0, Math.min(SPIKE_TARGETS, victims.size()))) {
            spike(server, victim.position(), 1);
            for (int k = 0; k < 2; k++) spike(server, victim.position().add(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5), 0.55F);   // a few smaller ones around it
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("ideal_spikes"))) { paralyze(victim, 60); hit++; }
            victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.5, 0)); victim.hurtMarked = true;
        }
        playSound(UCDM.LORD_GOLEM_SPIKES.get(), 5, 1);
        return hit;
    }
    private void spike(ServerLevel server, Vec3 at, float size) {
        IdealSpikeEntity spike = UCDM.IDEAL_SPIKE.get().create(server);
        if (spike == null) return;
        BlockPos ground = BlockPos.containing(at);
        for (int i = 0; i < 4 && server.getBlockState(ground.below()).isAir(); i++) ground = ground.below();
        spike.setup(size, random.nextFloat() * 360);
        spike.moveTo(at.x, ground.getY(), at.z);
        server.addFreshEntity(spike);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(ground.below())), at.x, ground.getY() + 0.2, at.z, 20, 0.6, 0.2, 0.6, 0.15);
        server.sendParticles(CYAN_DUST, at.x, ground.getY() + 1, at.z, 10, 0.4, 1, 0.4, 0);
    }

    // --- Municipal Boulder ---
    /** It tears a huge chunk out of the ground (or the wall in front of it), lifts it overhead and hurls it at its prey: 800 damage. */
    private void tickBoulder(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        if (castTicks == BOULDER_RIP) {
            boulder = rip(server);
            if (boulder == null) { endCast(); return; }
        }
        if (castTicks > BOULDER_RIP && castTicks < BOULDER_THROW && boulder != null) boulder.holdAt(hands());
        if (castTicks == BOULDER_THROW && boulder != null) {
            if (target != null && target.isAlive()) boulder.launchAt(target);
            else boulder.drop();
            playSound(UCDM.LORD_GOLEM_THROW.get(), 4, 1);
            boulder = null;
        }
        if (castTicks >= BOULDER_CAST) endCast();
    }
    /** Up to 90 blocks within 4 of a spot in front of it, on the wall at chest height if there is one, else in the ground. */
    GolemBoulderEntity rip(ServerLevel server) {
        Vec3 wall = local(0, 4, getBbWidth() / 2 + 1.5), ground = local(0, -2, getBbWidth() / 2 + 4.5);
        Vec3 center = server.getBlockState(BlockPos.containing(wall)).isAir() ? ground : wall;
        List<BlockState> taken = new ArrayList<>();
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, -4, -4), middle.offset(4, 4, 4))) {
            if (taken.size() >= 90 || pos.distToCenterSqr(center) > 4 * 4 || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            taken.add(state);
            if (taken.size() % 3 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.1);
            server.removeBlock(pos, false);
        }
        if (taken.size() < 6) return null;
        GolemBoulderEntity rock = UCDM.GOLEM_BOULDER.get().create(server);
        if (rock == null) return null;
        rock.setup(this, taken);
        rock.moveTo(center.x, center.y, center.z);
        server.addFreshEntity(rock);
        playSound(UCDM.LORD_GOLEM_RIP.get(), 4, 1);
        return rock;
    }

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
            if (broken >= 100) break;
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
        if (attacker == this || direct instanceof GolemBoulderEntity || direct instanceof IdealSpikeEntity) return false;   // nothing of its own skills hurts it
        if (Config.LORD_GOLEM.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.LORD_GOLEM.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.LORD_GOLEM.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    /** A blaze's breath and cry, both slowed far down. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.LORD_GOLEM_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.LORD_GOLEM_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.IRON_GOLEM_STEP, 2, 0.5F); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "lord_golem"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (boulder != null && boulder.isHeld()) boulder.drop(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
    }
}
