package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Pyrotitan, the Elemental Guardian of Fire: a winged minotaur of red skin, black horns curled down and dragon wings, a
 * little taller than Mater Natura Gaia. He commands four fires (common, blue, green and black: each hotter, rarer and
 * deadlier than the last) and his skin takes the colour of the fire he burns. He fights in three phases: on the ground
 * with brute force (above 60% of his health), in the air (to 25%) and, at the end, both, with the black fire unleashed
 * and the Supernova. Everything he touches burns; heat (fire, lava, magma) heals him, he regenerates like Gaia, the air
 * around him boils water and melts ice, and he tears through any block but bedrock to reach his prey.
 */
public class PyrotitanEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.PYROTITAN, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.PYROTITAN_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAME = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GRABBING = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EXPOSED = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> COUNTDOWN = SynchedEntityData.defineId(PyrotitanEntity.class, EntityDataSerializers.INT);

    public static final int FLAMETHROWER = 1, FIREBALLS = 2, PYRODAMA = 3, DRAG = 4, DIVE = 5, PISTON = 6, SEISMIC = 7, MOUNTAIN = 8, SUPERNOVA = 9, ROAR = 10,
            ABILITY_COUNT = 11;
    public static final int FLAME_START = 20, FLAME_END = 80, FLAME_CAST = 90;
    public static final int FIREBALL_LAUNCH = 30, FIREBALL_GAP = 3, FIREBALL_CAST = 75;
    public static final int PYRODAMA_LAUNCH = 90, PYRODAMA_CAST = 110;
    public static final int DRAG_REACH = 50, DRAG_TICKS = 40, DRAG_LANDING = 40;
    /** How deep the prey's feet are pressed under the surface while dragged. */
    static final double DRAG_SINK = 0.15;
    public static final int DIVE_AIM = 30, DIVE_FALL = 40;
    public static final int PISTON_CHARGE = 20, PISTON_FLIGHT = 15, PISTON_CAST = 40;
    public static final int SEISMIC_SLAM = 15, SEISMIC_WAVE = 30, SEISMIC_CAST = 50;
    public static final int MOUNTAIN_RIP = 15, MOUNTAIN_THROW = 40, MOUNTAIN_CAST = 55;
    public static final int SUPERNOVA_BLAST = 160, SUPERNOVA_CAST = 175, EXPOSED_TICKS = 80;
    public static final int ROAR_CAST = 40;
    static final double FLAME_RANGE = 80, SEISMIC_RADIUS = 28, CRATER_RADIUS = 15, CRATER_DEPTH = 7, AURA_RADIUS = 12, SUPERNOVA_RADIUS = 48,
            PYRODAMA_RADIUS = 18, PISTON_DISTANCE = 30, BOULDER_RADIUS = 4.5;
    /** Model pixels to blocks: the model is drawn at 3.3 times its size. */
    static final double PX = 3.3 / 16.0;
    /** The four fires: common, blue, green and black, each hotter than the last. */
    public static final int COMMON = 0, BLUE = 1, GREEN = 2, BLACK = 3;
    public static final float[] MULTIPLIER = {1, 1.4F, 2.2F, 3.5F};
    public static final int[] COLOR = {0xFF7A1C, 0x5AB4FF, 0x5CFF6E, 0x8C3CDC};
    /** Chances of the blue, green and black fire at each stage of his health (above 75%, 50%, 25% and below). */
    static final float[][] CHANCES = {{0.15F, 0, 0}, {0.25F, 0.10F, 0}, {0.30F, 0.20F, 0.05F}, {0.30F, 0.30F, 0.15F}};
    static final DustParticleOptions[] DUST = {dust(COLOR[0]), dust(COLOR[1]), dust(COLOR[2]), dust(COLOR[3])};
    private static DustParticleOptions dust(int rgb) { return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), 2F); }

    public final AnimationState attackAnimation = new AnimationState(), castAnimation = new AnimationState();
    /** Client: the cast being animated (kept after it ends, so the pose can blend out). */
    public int shownCast;
    private boolean rightAttack;
    private float flight, flightO;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeCooldown, meleeAnimationTicks, lastHurtSound = -100, flashTicks, flyHold, exposedTicks, lastPhase,
            idleTicks, grabbedAt = -1, fireballCount, launched, punchTicks;
    private long nextBreak;
    private float supernovaDamage;
    private boolean vertical, impacted, landed;
    private float dragYaw;
    private Vec3 aim, aim2, dragDirection, divePoint, punchDirection;
    private LivingEntity second, punched;
    private final List<LivingEntity> held = new ArrayList<>();
    private final List<Vec3> pinned = new ArrayList<>(), furrow = new ArrayList<>();
    private final List<PyrotitanProjectileEntity> ring = new ArrayList<>();
    private PyrotitanProjectileEntity boulder;
    private ScorchingSunEntity sun;
    private final Set<UUID> struck = new HashSet<>();

    public PyrotitanEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1800; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 6500).add(Attributes.ATTACK_DAMAGE, 550)
                .add(Attributes.ARMOR, 60).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(FLAME, COMMON); builder.define(FLYING, false); builder.define(GRABBING, false);
        builder.define(EXPOSED, false); builder.define(COUNTDOWN, 0);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && !isFlying()) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target, 0); }
        });
    }

    // --- State ---
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int castTicks() { return castTicks; }
    /** The fire he burns right now (COMMON to BLACK): his skin and every flame take its colour. */
    public int flame() { return entityData.get(FLAME); }
    public boolean isFlying() { return entityData.get(FLYING); }
    public boolean grabbing() { return entityData.get(GRABBING); }
    /** Whether his chest lies open after an interrupted Supernova (he takes double damage). */
    public boolean exposed() { return entityData.get(EXPOSED); }
    /** Seconds left before the Supernova, or 0. */
    public int countdown() { return entityData.get(COUNTDOWN); }
    public boolean attackWithRight() { return rightAttack; }
    /** Client: 0 on the ground, 1 in the air, eased in between. */
    public float flightBlend(float partial) { return Mth.lerp(partial, flightO, flight); }
    /** 1 above 60% of his health (the ground), 2 to 25% (the air) and 3 below (both, and the Supernova). */
    public int phase() { float f = getHealth() / getMaxHealth(); return f > 0.6F ? 1 : f > 0.25F ? 2 : 3; }
    /** How far the magma veins have spread over his body: 0 (none) to 3, at 75%, 50% and 25% of his health. */
    public int veins() { float f = getHealth() / getMaxHealth(); return f > 0.75F ? 0 : f > 0.5F ? 1 : f > 0.25F ? 2 : 3; }
    /** The fire his skin rests in, by how hurt he is: common, then blue, green and black. */
    public int restingFlame() { return veins(); }
    float skill(String name) { return Config.PYROTITAN.skill(name); }
    /** A skill's damage in the fire he is burning. */
    float power(String name) { return skill(name) * MULTIPLIER[flame()]; }
    static float projectileDamage(String name, int flame) { return Config.PYROTITAN.skill(name) * MULTIPLIER[flame]; }

    /**
     * Picks a fire: the lower his health, the hotter the fires he has (blue above 75%, then green, then black) and the
     * likelier he burns them; against a stronger foe he reaches one stage further and twice as often.
     */
    public static int pickFlame(float healthFraction, boolean strongFoe, float roll) {
        int row = healthFraction > 0.75F ? 0 : healthFraction > 0.5F ? 1 : healthFraction > 0.25F ? 2 : 3;
        float scale = 1;
        if (strongFoe) { row = Math.min(3, row + 1); scale = 2; }
        float black = CHANCES[row][2] * scale, green = CHANCES[row][1] * scale, blue = CHANCES[row][0] * scale;
        if (roll < black) return BLACK;
        if (roll < black + green) return GREEN;
        if (roll < black + green + blue) return BLUE;
        return COMMON;
    }
    /** Another boss, anything with 300 health or more, or a player in 20 armour or more. */
    public static boolean strongFoe(LivingEntity foe) {
        return foe != null && (BossCategory.of(foe) != null || foe.getType().is(Tags.EntityTypes.BOSSES) || foe.getMaxHealth() >= 300
                || foe instanceof Player player && player.getArmorValue() >= 20);
    }
    void chooseFlame(LivingEntity foe) {
        int chosen = Config.PYROTITAN.passive("pyrokinesis") ? pickFlame(getHealth() / getMaxHealth(), strongFoe(foe), random.nextFloat()) : COMMON;
        entityData.set(FLAME, chosen);
    }

    boolean withinReach(LivingEntity target, double extra) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + extra).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        chooseFlame(victim); flashTicks = 16;
        rightAttack = !rightAttack;
        level().broadcastEntityEvent(this, rightAttack ? (byte) 4 : (byte) 71);
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.45F);
        victim.invulnerableTime = 0;
        boolean hit = victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * MULTIPLIER[flame()]);
        if (hit) touch(victim, 5);
        return hit;
    }
    /** Incandescent Touch: whatever he hits is set alight. */
    void touch(LivingEntity victim, int seconds) {
        if (Config.PYROTITAN.passive("incandescent_touch")) victim.igniteForSeconds(seconds);
        if (level() instanceof ServerLevel server) server.sendParticles(DUST[flame()], victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
    }
    /** His Seismic Hammer, for the echo of light Monochromatic calls. */
    void echoSlam() { entityData.set(CAST, SEISMIC); }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4 || event == 71) { rightAttack = event == 4; attackAnimation.start(tickCount); meleeAnimationTicks = 12; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** A fist, thrust forward at his prey (the flamethrower) or wherever the drag holds it. */
    public Vec3 hand(boolean right, boolean forward) {
        double side = right ? 17.5 * PX : -17.5 * PX;
        return forward ? local(side, 56 * PX, 34 * PX) : local(side, 24 * PX, 0);
    }
    Vec3 core() { return position().add(0, 54 * PX, 0); }
    /** The ring the fireballs kindle in, upright behind his head. */
    Vec3 ringCenter() { return local(0, 72 * PX, -14 * PX); }
    Vec3 aboveHead(double radius) { return local(0, 96 * PX + radius, 4 * PX); }

    // --- Main loop ---
    @Override public void tick() {
        boolean flying = isFlying();
        if (!level().isClientSide) setNoGravity(flying || noPhysics);
        if (isCasting() && !flying && cast() != DRAG) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        flightO = flight; flight = Mth.approach(flight, flying ? 1 : 0, 0.08F);
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (flying || noPhysics) { setDeltaMovement(Vec3.ZERO); fallDistance = 0; }
        bossBar.setName(countdown() > 0 ? Component.translatable("boss.ucdm.pyrotitan.supernova", getDisplayName(), countdown()) : getDisplayName());
        bossBar.setColor(countdown() > 0 ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.RED);
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.PYROTITAN.regeneration());
        if (tickCount % 20 == 0 && Config.PYROTITAN.passive("heat_absorption") && touchingHeat()) absorbHeat(server);
        if (tickCount % 20 == 10 && Config.PYROTITAN.passive("thermal_aura")) thermalAura(server);
        if (flashTicks > 0) flashTicks--;
        if (!isCasting() && flashTicks == 0 && flame() != restingFlame()) entityData.set(FLAME, restingFlame());
        if (exposedTicks > 0 && --exposedTicks == 0) entityData.set(EXPOSED, false);
        if (meleeCooldown > 0) meleeCooldown--;
        if (flyHold > 0) flyHold--;
        if (flying && tickCount % 24 == 0) playSound(UCDM.PYROTITAN_WINGS.get(), 4, 0.9F + random.nextFloat() * 0.1F);
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        int phase = phase();
        if (lastPhase == 0) lastPhase = phase;
        if (isCasting()) { tickCast(server, target); return; }
        if (phase > lastPhase && !isNoAi()) { lastPhase = phase; begin(ROAR, 0); return; }
        if (target == null || !BossTargeting.validVictim(this, target)) { if (!isNoAi()) prowl(server); return; }
        idleTicks = 0;
        if (isNoAi()) return;
        if (tickCount % 20 == 0) chooseMode(target, phase);
        if (isFlying()) {
            faceTarget(target.position());
            if (!withinReach(target, 0)) flyToward(server, target.position().add(0, 1, 0), 0.65);
            if (meleeCooldown == 0 && withinReach(target, 0)) { doHurtTarget(target); meleeCooldown = 20; }
        } else breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        chooseAbility(target, phase);
    }
    private void clientTick() {
        if (cast() != 0 && (cast() != shownCast || !castAnimation.isStarted())) { shownCast = cast(); castAnimation.start(tickCount); }
        if (cast() == 0 && castAnimation.isStarted()) castAnimation.stop();
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        if (cast() != 0) castTicks++; else castTicks = 0;
        // Smoke from the nostrils, embers from the shoulders and the tuft of the tail, hotter as he weakens.
        int color = flame();
        if (random.nextInt(6) == 0) { Vec3 nose = local(0, 66 * PX, 17 * PX); level().addParticle(ParticleTypes.SMOKE, nose.x, nose.y, nose.z, 0, 0.05, 0); }
        if (random.nextInt(4 - Math.min(3, veins())) == 0)
            level().addParticle(color == COMMON ? ParticleTypes.FLAME : DUST[color], getRandomX(0.5), getY() + getBbHeight() * (0.4 + random.nextDouble() * 0.5), getRandomZ(0.5), 0, 0.04, 0);
        if (exposed() && random.nextInt(2) == 0) { Vec3 c = core(); level().addParticle(ParticleTypes.LAVA, c.x, c.y, c.z, 0, 0, 0); }
        if (cast() == PISTON && castTicks < PISTON_CHARGE) { Vec3 h = hand(true, false); level().addParticle(ParticleTypes.FLAME, h.x, h.y, h.z, random.nextGaussian() * 0.05, 0.05, random.nextGaussian() * 0.05); }
    }

    // --- Ground or air ---
    /** The ground in the first phase (unless his prey is out of reach above him), the air in the second, both in the third. */
    private void chooseMode(LivingEntity target, int phase) {
        boolean out = target.getY() - getY() > 8 || target.isFallFlying();
        boolean air = switch (phase) { case 1 -> out; case 2 -> true; default -> out || (tickCount / 300) % 2 == 1; };
        if (flyHold > 0) air = true;
        setFlying(air);
    }
    void setFlying(boolean flying) {
        if (flying == isFlying()) return;
        entityData.set(FLYING, flying); getNavigation().stop();
        if (flying) { playSound(UCDM.PYROTITAN_WINGS.get(), 5, 0.8F); setDeltaMovement(0, 0.6, 0); hurtMarked = true; }
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    void flyToward(ServerLevel server, Vec3 destination, double speed) {
        Vec3 difference = destination.subtract(position());
        if (difference.lengthSqr() < 0.01) return;
        flyStep(server, difference.normalize().scale(Math.min(speed, difference.length())), true);
    }
    /** One step of flight; if a block is in the way he smashes through it (never bedrock or unbreakable blocks). */
    boolean flyStep(ServerLevel server, Vec3 motion, boolean smash) {
        if (getY() + motion.y < server.getMinBuildHeight() + 1 || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) motion = new Vec3(motion.x, 0, motion.z);
        AABB swept = getBoundingBox().expandTowards(motion).deflate(1.0E-5);
        if (!server.noCollision(this, swept)) { if (!smash) return false; carve(server, swept, 160, false); }
        Vec3 start = position();
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        return position().distanceToSqr(start) > 1.0E-6;
    }
    /** Every breakable block (no inventories, no bedrock) in the box is gone; returns how many. */
    int carve(ServerLevel server, AABB box, int budget, boolean fire) {
        int gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (gone >= budget) break;
            if (!server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (gone % 9 == 0) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.1);
            if (fire && random.nextInt(6) == 0 && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
            gone++;
        }
        return gone;
    }
    private void prowl(ServerLevel server) {
        if (isFlying() && phase() == 1) setFlying(false);
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0 || isFlying()) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 10 + random.nextDouble() * 14;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        Vec3 landing = BossMovement.nearbyLanding(server, this, goal); if (landing != null) goal = landing;
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Passives ---
    private boolean touchingHeat() {
        if (isInLava() || isOnFire()) return true;
        AABB box = getBoundingBox().inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.minY + 1, box.maxZ))) {
            BlockState state = level().getBlockState(pos);
            if (state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA) || state.getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }
    /** Heat Absorption: any touch of fire, lava or magma heals him 4% of his health (once a second). */
    void absorbHeat(ServerLevel server) {
        heal(getMaxHealth() * 0.04F);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY() + getBbHeight() * 0.4, getZ(), 16, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.03);
    }
    /**
     * Thermal Aura (once a second): within 12 blocks the water boils away, ice and snow melt away, and every creature
     * burns (40 damage, ignoring invulnerability) and catches fire. Returns how many blocks it changed.
     */
    int thermalAura(ServerLevel server) {
        Vec3 center = position().add(0, Math.min(6, getBbHeight() / 2), 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(AURA_RADIUS + 2),
                e -> BossTargeting.validVictim(this, e) && e.getBoundingBox().getCenter().distanceTo(center) <= AURA_RADIUS + e.getBbWidth() / 2)) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().onFire(), skill("thermal_aura"))) victim.igniteForSeconds(4);
        }
        BlockPos middle = BlockPos.containing(center);
        int r = (int) AURA_RADIUS, changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (changed >= 400) break;
            if (pos.distToCenterSqr(center) > AURA_RADIUS * AURA_RADIUS || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos), next = boiled(state);
            if (next == null) continue;
            server.setBlockAndUpdate(pos, next); changed++;
            if (changed % 3 == 0) server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
        }
        if (changed > 0) playSound(SoundEvents.FIRE_EXTINGUISH, 1.5F, 0.7F);
        return changed;
    }
    /** What the heat makes of a block: water boils away, ice and snow melt away; null if it stays. */
    static BlockState boiled(BlockState state) {
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) return state.setValue(BlockStateProperties.WATERLOGGED, false);
        if (state.getFluidState().is(FluidTags.WATER) && (state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN) || state.canBeReplaced())) return Blocks.AIR.defaultBlockState();
        if (state.is(BlockTags.ICE) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) return Blocks.AIR.defaultBlockState();
        return null;
    }

    // --- Ability selection ---
    private void chooseAbility(LivingEntity target, int phase) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target), air = isFlying();
        if (phase == 3 && ready(SUPERNOVA) && random.nextFloat() < 0.12F) begin(SUPERNOVA, 1200);
        else if (phase >= 2 && distance >= 12 && ready(PYRODAMA) && random.nextFloat() < 0.15F) begin(PYRODAMA, 900);
        else if (phase >= 2 && air && distance <= 64 && ready(DIVE) && random.nextFloat() < 0.25F) begin(DIVE, 500);
        else if (!air && distance <= getBbWidth() / 2 + 8 && ready(PISTON) && random.nextFloat() < 0.4F) begin(PISTON, 160);
        else if (!air && onGround() && distance <= SEISMIC_RADIUS - 4 && target.onGround() && ready(SEISMIC) && random.nextFloat() < 0.3F) begin(SEISMIC, 240);
        else if (!air && onGround() && distance >= 10 && distance <= 64 && ready(MOUNTAIN) && random.nextFloat() < 0.25F) begin(MOUNTAIN, 360);
        else if (distance <= 32 && ready(DRAG) && random.nextFloat() < 0.2F) begin(DRAG, 400);
        else if (visible && distance <= FLAME_RANGE - 8 && ready(FLAMETHROWER) && random.nextFloat() < 0.3F) begin(FLAMETHROWER, 220);
        else if (visible && distance >= 6 && distance <= 80 && ready(FIREBALLS) && random.nextFloat() < 0.3F) begin(FIREBALLS, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        aim = aim2 = null; second = null; struck.clear(); held.clear(); grabbedAt = -1; impacted = false; launched = 0; supernovaDamage = 0;
        LivingEntity target = getTarget();
        if (ability != ROAR) chooseFlame(target);
        switch (ability) {
            case FLAMETHROWER -> playSound(UCDM.SAUROPHAGANAX_FLAMETHROWER.get(), 5, 0.8F);
            case FIREBALLS -> { fireballCount = 7 + random.nextInt(6); playSound(UCDM.PYROTITAN_ROAR.get(), 5, 1.1F); }
            case PYRODAMA -> { setFlying(true); playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 0.7F); }
            case DIVE -> { setFlying(true); playSound(UCDM.PYROTITAN_ROAR.get(), 6, 0.9F); }
            case SUPERNOVA -> { setFlying(true); entityData.set(COUNTDOWN, SUPERNOVA_BLAST / 20); playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.5F); }
            case ROAR -> { playSound(UCDM.PYROTITAN_ROAR.get(), 8, 0.8F); flyHold = phase() >= 2 ? 200 : 0; }
            case PISTON -> playSound(SoundEvents.BLAZE_AMBIENT, 4, 0.5F);
            case MOUNTAIN, SEISMIC -> playSound(UCDM.PYROTITAN_ROAR.get(), 4, 1.2F);
            default -> { }
        }
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case FLAMETHROWER -> tickFlame(server, target);
            case FIREBALLS -> tickFireballs(server, target);
            case PYRODAMA -> tickPyrodama(server, target);
            case DRAG -> tickDrag(server, target);
            case DIVE -> tickDive(server, target);
            case PISTON -> tickPiston(server, target);
            case SEISMIC -> tickSeismic(server, target);
            case MOUNTAIN -> tickMountain(server, target);
            case SUPERNOVA -> tickSupernova(server);
            case ROAR -> tickRoar(server);
            default -> endCast();
        }
    }
    void endCast() {
        if (grabbing()) release();
        entityData.set(CAST, 0); entityData.set(COUNTDOWN, 0); globalCooldown = 16; aim = aim2 = null; second = null; punched = null;
        noPhysics = false;
        for (var ball : ring) if (ball.isHeld()) ball.discard();
        ring.clear();
        if (boulder != null && boulder.isHeld()) boulder.discard();
        boulder = null;
        if (sun != null && sun.isHeld()) sun.discard();
        sun = null;
    }

    // --- Lança-chamas ---
    /**
     * Both arms thrust out and a wide jet of fire pours from each hand, each after its own prey (two at most), for 3 s:
     * 25 damage per tick per jet (ignoring invulnerability), carbonizing whoever it touches and the ground it washes.
     */
    private void tickFlame(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (second == null || !second.isAlive() || !BossTargeting.validVictim(this, second)) second = secondPrey(server, target, 24);
        LivingEntity other = second != null ? second : target;
        aim = aim == null ? target.position().add(0, target.getBbHeight() * 0.4, 0) : aim.lerp(target.position().add(0, target.getBbHeight() * 0.4, 0), 0.12);
        aim2 = aim2 == null ? other.position().add(0, other.getBbHeight() * 0.4, 0) : aim2.lerp(other.position().add(0, other.getBbHeight() * 0.4, 0), 0.12);
        faceTarget(aim.add(aim2).scale(0.5));
        if (castTicks < FLAME_START) {   // the fire gathers in his palms
            for (boolean right : new boolean[]{true, false}) { Vec3 h = hand(right, true); server.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 4, 0.4, 0.4, 0.4, 0.02); }
            return;
        }
        if (castTicks <= FLAME_END) {
            jet(server, hand(true, true), aim, ElectroniteArcPayload.PYRO_RIGHT_HAND);
            jet(server, hand(false, true), aim2, ElectroniteArcPayload.PYRO_LEFT_HAND);
        }
        if (castTicks >= FLAME_CAST) endCast();
    }
    /** The nearest other prey within reach of the first, for a second jet, a second grab and so on. */
    LivingEntity secondPrey(ServerLevel server, LivingEntity first, double range) {
        LivingEntity best = null; double bestDistance = range * range;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(range), e -> e != first && BossTargeting.validVictim(this, e))) {
            double d = candidate.distanceToSqr(first);
            if (d < bestDistance) { bestDistance = d; best = candidate; }
        }
        return best;
    }
    /** The cone's radius at a distance from the hand: half a block at the palm, widening to 4.5 blocks far out. */
    static double flameRadius(double along) { return Math.min(4.5, 0.6 + along * 0.08); }
    Vec3 jet(ServerLevel server, Vec3 from, Vec3 toward, int anchor) {
        Vec3 direction = toward.subtract(from).normalize(), far = from.add(direction.scale(FLAME_RANGE));
        BlockHitResult block = server.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        double length = from.distanceTo(end);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.PYRO_JET + flame(), anchor, -1, from, end, 3));
        for (int i = 0; i < 10; i++) {
            double along = random.nextDouble() * length, spread = flameRadius(along) * 0.6;
            Vec3 p = from.add(direction.scale(along)).add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread);
            server.sendParticles(flame() == COMMON ? ParticleTypes.FLAME : DUST[flame()], p.x, p.y, p.z, 0, direction.x, direction.y, direction.z, 0.6 + random.nextDouble() * 0.5);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(5), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double along = offset.dot(direction);
            if (along < 0 || along > length + victim.getBbWidth()) continue;
            if (offset.subtract(direction.scale(along)).length() > flameRadius(along) + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(SaurophaganaxEntity.flame(this), power("flamethrower"))) { SaurophaganaxEntity.carbonize(victim); touch(victim, 8); }
        }
        if (block.getType() == HitResult.Type.BLOCK && castTicks % 2 == 0) scorch(server, block.getLocation(), flameRadius(length));
        return end;
    }
    /** The ground the fire washes over is carbonized (as by Royal Saurophaganax's fire). */
    int scorch(ServerLevel server, Vec3 center, double radius) {
        BlockPos middle = BlockPos.containing(center);
        int r = Mth.ceil(radius), changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (changed >= 40 || pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos) || random.nextFloat() < 0.35F) continue;
            BlockState burnt = SaurophaganaxEntity.carbonized(server, pos, server.getBlockState(pos));
            if (burnt == null) continue;
            server.setBlockAndUpdate(pos, burnt); changed++;
            BlockPos above = pos.above();
            if (server.getBlockState(above).isAir() && random.nextInt(3) == 0 && BaseFireBlock.canBePlacedAt(server, above, Direction.UP)) server.setBlockAndUpdate(above, BaseFireBlock.getState(server, above));
        }
        return changed;
    }

    // --- Bolas de Fogo ---
    /**
     * 7 to 12 fireballs kindle one by one in an upright ring behind his head; then he hurls them at his prey one after
     * another, each a little off: 75 damage on impact, and each explodes.
     */
    private void tickFireballs(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        double spin = castTicks * 0.05;
        if (castTicks < FIREBALL_LAUNCH) {
            int due = Math.min(fireballCount, 1 + castTicks * fireballCount / FIREBALL_LAUNCH);
            while (ring.size() < due) {
                var ball = UCDM.PYROTITAN_PROJECTILE.get().create(server);
                if (ball == null) break;
                ball.setup(this, PyrotitanProjectileEntity.FIREBALL, flame(), Vec3.ZERO, true);
                Vec3 at = ringPoint(ring.size(), spin); ball.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(ball); ring.add(ball);
                server.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.05);
                playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
            }
        }
        for (int i = 0; i < ring.size(); i++) { var ball = ring.get(i); if (ball.isHeld()) ball.holdAt(ringPoint(i, spin)); }
        int since = castTicks - FIREBALL_LAUNCH;
        if (since >= 0 && since % FIREBALL_GAP == 0 && launched < ring.size()) {
            var ball = ring.get(launched++);
            if (target != null && target.isAlive() && !ball.isRemoved()) {
                Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
                Vec3 direction = to.subtract(ball.position()).normalize().add(random.nextGaussian() * 0.07, random.nextGaussian() * 0.05, random.nextGaussian() * 0.07).normalize();
                ball.launch(direction.scale(1.8));
                playSound(UCDM.SAUROPHAGANAX_SPIT.get(), 4, 0.7F + random.nextFloat() * 0.2F);
            } else ball.discard();
        }
        if (launched >= fireballCount && since > FIREBALL_GAP * 2 || castTicks >= FIREBALL_LAUNCH + 12 * FIREBALL_GAP + 20) endCast();
    }
    /** The i-th place of the ring: a circle of 5 blocks, upright and facing his prey, turning slowly. */
    Vec3 ringPoint(int index, double spin) {
        double angle = spin + index * Math.PI * 2 / Math.max(1, fireballCount);
        Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return ringCenter().add(side.scale(Math.cos(angle) * 5)).add(0, Math.sin(angle) * 5, 0);
    }

    // --- Pyrodama ---
    /**
     * Arms raised, he swells a colossal fireball over his head, bigger than Royal Saurophaganax's sun, then hurls it.
     * It erases every block it touches (bedrock aside) and burns away everything in its path (500 per tick), fading over
     * about 22 s.
     */
    private void tickPyrodama(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        double radius = PYRODAMA_RADIUS * Math.min(1, castTicks / (double) PYRODAMA_LAUNCH);
        if (castTicks < PYRODAMA_LAUNCH) {
            if (sun == null || sun.isRemoved()) {
                sun = UCDM.SCORCHING_SUN.get().create(server);
                if (sun == null) { endCast(); return; }
                sun.setup(this, 0.4F);
                sun.configure(power("pyrodama"), ScorchingSunEntity.LIFE * 3 / 2, COLOR[flame()]);
                Vec3 at = aboveHead(0.4); sun.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(sun);
            }
            sun.holdAt(aboveHead(radius), (float) Math.max(0.4, radius));
            for (int i = 0; i < 4; i++) {   // fire streams up into it from all around
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = sun.position().add(dir.scale(radius + 4));
                Vec3 v = dir.scale(-0.4);
                server.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            return;
        }
        if (castTicks == PYRODAMA_LAUNCH && sun != null && !sun.isRemoved()) {
            Vec3 toward = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.5, 0) : sun.position().add(Vec3.directionFromRotation(0, yBodyRot).scale(10));
            sun.launch(toward.subtract(sun.position()).normalize().scale(ScorchingSunEntity.SPEED), (float) PYRODAMA_RADIUS);
            playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 0.6F);
            playSound(UCDM.PYROTITAN_ROAR.get(), 6, 1F);
            sun = null;
        }
        if (castTicks >= PYRODAMA_CAST) endCast();
    }

    // --- Passeio no Asfalto ---
    /**
     * He charges his prey (running or flying) and grabs it (and a second one beside it, if there is one) in his fists;
     * caught in the air, he first dives with them to the ground. Then, bent double with his fists on the ground, he
     * drags them pressed into it, along the surface (ploughing a trench) or straight down (digging a pit): they are
     * never held in the air. 500 damage every 2 ticks to those he holds, 240 to whatever is in his way. Then he flings them away.
     */
    private void tickDrag(ServerLevel server, LivingEntity target) {
        if (grabbedAt < 0) {
            if (target == null || !target.isAlive() || castTicks > DRAG_REACH) { endCast(); return; }
            faceTarget(target.position());
            Vec3 toward = target.position().subtract(position());
            // In the air he swoops to the spot that puts his prey right under his fists, not on top of it.
            Vec3 flat = toward.multiply(1, 0, 1);
            if (isFlying()) flyToward(server, target.position().subtract(flat.lengthSqr() < 0.01 ? Vec3.ZERO : flat.normalize().scale(34.6 * PX)), 1.6);
            else {
                Vec3 run = flat.normalize().scale(0.9);
                setDeltaMovement(run.x, getDeltaMovement().y, run.z); hurtMarked = true;
                if (castTicks % 2 == 0) breakthrough(server, target);
            }
            if (castTicks % 3 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 4, 1.5, 0.5, 1.5, 0.02);
            if (withinReach(target, 2)) grab(server, target);
            return;
        }
        held.removeIf(victim -> !victim.isAlive());
        if (held.isEmpty() || castTicks - grabbedAt > DRAG_TICKS + DRAG_LANDING) { endCast(); return; }
        setYRot(dragYaw); setYBodyRot(dragYaw); setYHeadRot(dragYaw);
        if (!landed) {   // caught in the air: down to the ground first, his prey in his fists
            Double ground = surface(server, getX(), getZ(), getY() + 1, 64);
            if (ground == null || getY() - ground <= 0.6 || castTicks - grabbedAt >= DRAG_LANDING) {
                if (ground != null && getY() - ground <= 2) setPos(getX(), ground, getZ());
                landed = true; grabbedAt = castTicks; setFlying(false);
                Vec3 c = position();
                server.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1, c.z, 3, 2, 0.5, 2, 0);
                PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 64, new PyrotitanShakePayload(c, 32, 0.7F, 12));
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
            } else {
                double drop = Math.min(1.6, getY() - ground);
                carve(server, getBoundingBox().move(0, -drop, 0), 700, false);
                setPos(getX(), getY() - drop, getZ());
                // Meanwhile they stay pinned to the ground where he caught them, until his fists come down on them.
                for (int i = 0; i < held.size() && i < pinned.size(); i++) hold(held.get(i), pinned.get(i));
                return;
            }
        }
        int t = castTicks - grabbedAt;
        if (t > DRAG_TICKS) { endCast(); return; }
        double x = getX(), y = getY(), z = getZ();
        if (vertical) {   // straight down, digging a pit: his feet and their bodies on the bottom of it
            if (y - 0.8 > server.getMinBuildHeight() + 6) y -= 0.8;
        } else {          // along the surface, following it up and down
            Vec3 step = dragDirection.scale(1.1);
            AABB ahead = getBoundingBox().move(step.x, 0, step.z);
            if (!blockedByUnbreakable(server, ahead)) { x += step.x; z += step.z; }
            Double ground = surface(server, x, z, y + 2.5, 6);
            y = ground != null ? ground : y - 1;   // off a ledge he drops, still dragging
        }
        AABB body = getBoundingBox().move(x - getX(), y - getY(), z - getZ());
        carve(server, body.minmax(getBoundingBox()), 700, true);
        setPos(x, y, z);
        for (int i = 0; i < held.size(); i++) {
            LivingEntity victim = held.get(i);
            Vec3 palm = grip(i == 0);
            // Ground down under his fist: resting on the surface (never more than a block under his own feet), with
            // whatever stands above it torn away, while the furrow opens up in the ground just behind them.
            Double found = vertical ? Double.valueOf(y) : surface(server, palm.x, palm.z, y + 2.5, 6);
            double ground = found == null ? y : Mth.clamp(found, y - 1, y + 2.5), feet = ground - DRAG_SINK;
            AABB box = victim.getDimensions(victim.getPose()).makeBoundingBox(palm.x, ground + 0.01, palm.z);
            if (!blockedByUnbreakable(server, box)) carve(server, box, 60, false);
            Vec3 last = i < furrow.size() ? furrow.get(i) : null;
            if (last != null && !vertical && (Mth.floor(last.x) != Mth.floor(palm.x) || Mth.floor(last.z) != Mth.floor(palm.z))) {
                BlockPos trench = BlockPos.containing(last.x, last.y - 0.5, last.z);
                BlockState dug = server.getBlockState(trench);
                if (ElectroniteEntity.breakable(server, trench, dug) && server.getBlockEntity(trench) == null) server.setBlock(trench, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (i < furrow.size()) furrow.set(i, new Vec3(palm.x, ground, palm.z)); else furrow.add(new Vec3(palm.x, ground, palm.z));
            hold(victim, new Vec3(palm.x, feet, palm.z));
            BlockState under = server.getBlockState(BlockPos.containing(palm.x, feet - 0.5, palm.z));
            if (!under.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), palm.x, feet + 0.2, palm.z, 8, 0.4, 0.1, 0.4, 0.2);
            server.sendParticles(ParticleTypes.FLAME, palm.x, feet + 0.3, palm.z, 3, 0.3, 0.1, 0.3, 0.02);
            if (t % 2 == 0) { victim.invulnerableTime = 0; if (victim.hurt(damageSources().mobAttack(this), power("drag"))) touch(victim, 6); }
        }
        if (t % 3 == 0) playSound(SoundEvents.GRAVEL_BREAK, 3, 0.5F);
        for (LivingEntity bystander : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.5),
                e -> !held.contains(e) && !struck.contains(e.getUUID()) && BossTargeting.validVictim(this, e))) {
            struck.add(bystander.getUUID());
            bystander.invulnerableTime = 0;
            if (bystander.hurt(damageSources().mobAttack(this), power("drag_path"))) touch(bystander, 5);
        }
        if (t % 2 == 0) server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 6, 2, 0.5, 2, 0.1);
        if (t % 4 == 0) playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6F);
    }
    /**
     * Where a fist holds its prey during the drag: bent double, the fists on the ground 7 blocks in front of his feet
     * and 3.6 to each side (34.6 and 17.5 model pixels; the drag pose in the model puts them exactly there). The prey
     * is pinned against the front of the knuckles: the fist is almost 2 blocks wide, and inside it, it would vanish.
     */
    Vec3 grip(boolean right) { return local(right ? 17.5 * PX : -17.5 * PX, 0, 34.6 * PX + 1.4); }
    /** Whether this drag goes straight down into a pit rather than along the surface. */
    boolean dragsDown() { return vertical; }
    /** The top of the ground under a column, searching down from {@code from} at most {@code depth} blocks; null if none. */
    static Double surface(ServerLevel server, double x, double z, double from, int depth) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(from), Mth.floor(z));
        for (int i = 0; i <= depth; i++, pos.move(Direction.DOWN)) {
            if (!server.hasChunkAt(pos)) return null;
            var shape = server.getBlockState(pos).getCollisionShape(server, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return null;
    }
    void grab(ServerLevel server, LivingEntity target) {
        held.add(target);
        LivingEntity other = secondPrey(server, target, 8);
        if (other != null) held.add(other);
        grabbedAt = castTicks; vertical = random.nextFloat() < 0.35F;
        dragDirection = Vec3.directionFromRotation(0, yBodyRot); dragYaw = yBodyRot;
        pinned.clear(); furrow.clear();
        for (LivingEntity victim : held) {
            Double under = surface(server, victim.getX(), victim.getZ(), victim.getY() + 0.5, 64);
            pinned.add(new Vec3(victim.getX(), under != null ? under : victim.getY(), victim.getZ()));
        }
        Double ground = surface(server, getX(), getZ(), getY() + 1, 2);
        landed = !isFlying() && ground != null;
        entityData.set(GRABBING, true); noPhysics = true; setNoGravity(true); getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        playSound(UCDM.PYROTITAN_ROAR.get(), 6, 1.1F);
    }
    private static void hold(LivingEntity victim, Vec3 at) {
        if (victim instanceof ServerPlayer player) player.teleportTo(at.x, at.y, at.z); else { victim.setPos(at); victim.setDeltaMovement(Vec3.ZERO); }
        victim.fallDistance = 0;
    }
    private void release() {
        entityData.set(GRABBING, false); noPhysics = false;
        Vec3 fling = (dragDirection == null ? Vec3.directionFromRotation(0, yBodyRot) : dragDirection).scale(1.2).add(0, 0.8, 0);
        for (LivingEntity victim : held) launch(victim, fling);
        held.clear();
        if (vertical) flyHold = 160;   // climbing back out of the pit
        if (!isFlying() && vertical) setFlying(true);
    }
    static void launch(LivingEntity victim, Vec3 velocity) {
        victim.setDeltaMovement(velocity); victim.hurtMarked = true;
        if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
    private boolean blockedByUnbreakable(ServerLevel server, AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = server.getBlockState(pos);
            if (!state.isAir() && (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0)) return true;
        }
        return false;
    }

    // --- Mergulho Nuclear ---
    /**
     * He soars 30 blocks up, takes aim and dives on his prey with such force that he opens a crater 30 blocks across,
     * shaking everything around: 800 damage to everything in it.
     */
    private void tickDive(ServerLevel server, LivingEntity target) {
        if (castTicks <= DIVE_AIM) {
            flyStep(server, new Vec3(0, 1.0, 0), true);
            if (target != null && target.isAlive()) faceTarget(target.position());
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 4, 1.5, 0.3, 1.5, 0.02);
            if (castTicks == DIVE_AIM) divePoint = target != null && target.isAlive() ? target.position() : position().subtract(0, 30, 0);
            return;
        }
        if (impacted) { if (castTicks >= DIVE_AIM + DIVE_FALL + 15 || castTicks - launched >= 15) endCast(); return; }
        if (target != null && target.isAlive()) divePoint = divePoint.lerp(target.position(), 0.15);
        noPhysics = true;
        Vec3 difference = divePoint.subtract(position());
        Vec3 step = difference.length() <= 2.6 ? difference : difference.normalize().scale(2.6);
        faceTarget(divePoint);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        server.sendParticles(DUST[flame()], getX(), getY() + getBbHeight() * 0.5, getZ(), 12, 2, 4, 2, 0.1);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 10, 1.5, 1, 1.5, 0.1);
        boolean landed = castTicks > DIVE_AIM + 3 && !server.getBlockState(BlockPos.containing(getX(), getY() - 0.6, getZ())).getCollisionShape(server, blockPosition().below()).isEmpty();
        if (difference.length() <= 2.6 || landed || castTicks >= DIVE_AIM + DIVE_FALL) { impact(server); impacted = true; launched = castTicks; noPhysics = false; }
    }
    /** The impact: a bowl 30 blocks across and 7 deep blown out of the ground, 800 damage in it, and the shock. */
    void impact(ServerLevel server) {
        Vec3 center = position();
        BlockPos middle = BlockPos.containing(center);
        int r = (int) CRATER_RADIUS, depth = (int) CRATER_DEPTH, gone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -depth, -r), middle.offset(r, 4, r))) {
            double dx = pos.getX() + 0.5 - center.x, dz = pos.getZ() + 0.5 - center.z, dy = Math.min(0, pos.getY() + 0.5 - center.y);
            if (dx * dx / (CRATER_RADIUS * CRATER_RADIUS) + dz * dz / (CRATER_RADIUS * CRATER_RADIUS) + dy * dy / (CRATER_DEPTH * CRATER_DEPTH) > 1 || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!ElectroniteEntity.breakable(server, pos, state) || server.getBlockEntity(pos) != null) continue;
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); gone++;
        }
        // Its floor glows: magma and fire scattered over the bottom of the bowl.
        for (int i = 0; i < 30; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = Math.sqrt(random.nextDouble()) * (CRATER_RADIUS - 1);
            BlockPos column = BlockPos.containing(center.x + Math.cos(angle) * distance, center.y + 2, center.z + Math.sin(angle) * distance);
            for (int dy = 0; dy < depth + 8; dy++) {
                BlockPos pos = column.below(dy), below = pos.below();
                if (!server.getBlockState(pos).isAir()) continue;
                BlockState ground = server.getBlockState(below);
                if (ground.isAir()) continue;
                if (random.nextBoolean() && ElectroniteEntity.breakable(server, below, ground) && server.getBlockEntity(below) == null) server.setBlockAndUpdate(below, Blocks.MAGMA_BLOCK.defaultBlockState());
                else if (BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
                break;
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(CRATER_RADIUS, 12, CRATER_RADIUS),
                e -> BossTargeting.validVictim(this, e) && e.position().subtract(center).horizontalDistance() <= CRATER_RADIUS + e.getBbWidth())) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), power("nuclear_dive"))) { touch(victim, 10); launch(victim, victim.position().subtract(center).multiply(1, 0, 1).normalize().scale(1.4).add(0, 1.1, 0)); }
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1, center.z, 3, 4, 1, 4, 0);
        server.sendParticles(ParticleTypes.LAVA, center.x, center.y + 1, center.z, 80, CRATER_RADIUS / 2, 1, CRATER_RADIUS / 2, 0.6);
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new EnergySpherePayload(center, (float) CRATER_RADIUS, COLOR[flame()], 16));
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 96, new PyrotitanShakePayload(center, 64, 1.6F, 30));
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 8, 0.4F);
        playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 8, 0.5F);
    }

    // --- Punho Pistão ---
    /**
     * He draws his right arm back while it glows from red to white (1 s), then drives his fist out: 1100 damage, and the
     * victim is hurled 30 blocks in a straight line, through every block in its way (80 more for each block).
     */
    private void tickPiston(ServerLevel server, LivingEntity target) {
        if (castTicks < PISTON_CHARGE) {
            if (target != null && target.isAlive()) faceTarget(target.position());
            if (castTicks % 4 == 0) playSound(SoundEvents.FIRECHARGE_USE, 2, 0.5F + castTicks / (float) PISTON_CHARGE);
            return;
        }
        if (castTicks == PISTON_CHARGE) {
            if (target != null && target.isAlive() && BossTargeting.validVictim(this, target) && withinReach(target, 5)) {
                target.invulnerableTime = 0;
                if (target.hurt(damageSources().mobAttack(this), power("piston_punch"))) {
                    touch(target, 8);
                    punched = target; punchTicks = 0;
                    Vec3 away = target.position().subtract(position()).multiply(1, 0, 1);
                    punchDirection = (away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : away.normalize()).add(0, 0.08, 0).normalize();
                }
                Vec3 h = hand(true, true);
                server.sendParticles(ParticleTypes.EXPLOSION, h.x, h.y, h.z, 2, 0.5, 0.5, 0.5, 0);
                playSound(SoundEvents.ANVIL_LAND, 4, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.8F);
            } else playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5F);
        }
        if (punched != null && punched.isAlive() && punchTicks < PISTON_FLIGHT) {
            punchTicks++;
            fling(server, punched, punchDirection, PISTON_DISTANCE / PISTON_FLIGHT);
            if (punchTicks >= PISTON_FLIGHT) { launch(punched, punchDirection.scale(0.4)); punched = null; }
        }
        if (castTicks >= PISTON_CAST && (punched == null || !punched.isAlive())) endCast();
    }
    /** One step of a punched victim's flight: every block it ploughs through is gone and hurts it a little more. */
    int fling(ServerLevel server, LivingEntity victim, Vec3 direction, double distance) {
        Vec3 next = victim.position().add(direction.scale(distance));
        AABB box = victim.getBoundingBox().move(direction.scale(distance)).minmax(victim.getBoundingBox());
        if (blockedByUnbreakable(server, box)) { punchTicks = PISTON_FLIGHT; return 0; }
        int blocks = carve(server, box, 200, false);
        hold(victim, next);
        if (blocks > 0) { victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), power("piston_block") * blocks); }
        server.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
        return blocks;
    }

    // --- Martelo Sísmico ---
    /**
     * Both fists raised and brought down on the ground: a wave of earth runs out in a ring to 28 blocks. Whoever is on
     * the ground when it passes takes 450 and is thrown 8 blocks up; whoever is in the air (jumping, flying) is spared.
     */
    private void tickSeismic(ServerLevel server, LivingEntity target) {
        if (castTicks < SEISMIC_SLAM) { if (target != null && target.isAlive()) faceTarget(target.position()); return; }
        if (castTicks == SEISMIC_SLAM) {
            Vec3 c = local(0, 0.2, 6);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F); playSound(UCDM.SAUROPHAGANAX_MAGMA_IMPACT.get(), 6, 0.6F);
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 64, new PyrotitanShakePayload(c, 40, 0.8F, 20));
        }
        int t = castTicks - SEISMIC_SLAM;
        if (t <= SEISMIC_WAVE) {
            double radius = SEISMIC_RADIUS * t / SEISMIC_WAVE;
            wave(server, position(), radius);
        }
        if (castTicks >= SEISMIC_CAST) endCast();
    }
    /** The wave at one radius: earth thrown up along the ring, and whoever stands on the ground there struck. */
    int wave(ServerLevel server, Vec3 center, double radius) {
        int points = Math.max(12, (int) (radius * 5)), hit = 0;
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            int x = Mth.floor(center.x + Math.cos(a) * radius), z = Mth.floor(center.z + Math.sin(a) * radius);
            BlockPos ground = null;
            for (int dy = 3; dy >= -4; dy--) {
                BlockPos pos = new BlockPos(x, Mth.floor(center.y) + dy, z);
                if (!server.getBlockState(pos).isAir() && server.getBlockState(pos.above()).isAir()) { ground = pos; break; }
            }
            if (ground == null || i % 2 == 1 && radius > 10) continue;
            BlockState state = server.getBlockState(ground);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.3);
            if (i % 3 == 0) server.sendParticles(ParticleTypes.DUST_PLUME, ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.05);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 2, 6, radius + 2),
                e -> BossTargeting.validVictim(this, e) && !struck.contains(e.getUUID()))) {
            double distance = victim.position().subtract(center).horizontalDistance();
            if (Math.abs(distance - radius) > 1.6 + victim.getBbWidth() / 2 || !grounded(victim)) continue;
            struck.add(victim.getUUID());
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), power("seismic_hammer"))) { touch(victim, 4); launch(victim, new Vec3(0, 1.25, 0)); hit++; }
        }
        return hit;
    }
    /** On the ground (or nearly: a step off it still counts); jumping, flying or falling does not. */
    static boolean grounded(LivingEntity victim) {
        if (victim.onGround()) return true;
        if (victim.isFallFlying() || victim instanceof Player player && player.getAbilities().flying) return false;
        return victim.getDeltaMovement().y > -0.1 && victim.getDeltaMovement().y < 0.05
                && !victim.level().getBlockState(BlockPos.containing(victim.getX(), victim.getY() - 0.2, victim.getZ())).isAir();
    }

    // --- Arremesso de Montanha ---
    /**
     * He tears a block of ground 5×5×5 out of the earth in front of him, sets the rock alight, heaves it overhead and
     * hurls it: 700 on impact and an explosion, and the rock bursts into 6 to 10 burning fragments that bounce around
     * (150 each).
     */
    private void tickMountain(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        if (castTicks == MOUNTAIN_RIP) {
            Vec3 front = local(0, 0, 9);
            BlockPos corner = BlockPos.containing(front).offset(-2, -5, -2);
            int torn = carve(server, new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + 5, corner.getY() + 5, corner.getZ() + 5).deflate(0.01), 125, false);
            boulder = UCDM.PYROTITAN_PROJECTILE.get().create(server);
            if (boulder == null) { endCast(); return; }
            boulder.setup(this, PyrotitanProjectileEntity.BOULDER, flame(), Vec3.ZERO, true);
            boulder.moveTo(front.x, front.y, front.z); server.addFreshEntity(boulder);
            server.sendParticles(ParticleTypes.EXPLOSION, front.x, front.y, front.z, 3, 2, 1, 2, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 4, 0.4F);
            if (torn == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, front.x, front.y, front.z, 20, 2, 1, 2, 0.05);
        }
        if (boulder != null && boulder.isHeld() && castTicks > MOUNTAIN_RIP && castTicks < MOUNTAIN_THROW) {
            Vec3 from = local(0, 0, 9), over = aboveHead(3);
            boulder.holdAt(from.lerp(over, Mth.clamp((castTicks - MOUNTAIN_RIP) / 15.0, 0, 1)));
        }
        if (castTicks == MOUNTAIN_THROW && boulder != null && !boulder.isRemoved()) {
            Vec3 to = target != null && target.isAlive() ? target.position() : local(0, 0, 30);
            boulder.launch(PyrotitanProjectileEntity.ballistic(boulder.position(), to, 1.5));
            playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 5, 0.4F); playSound(UCDM.PYROTITAN_ROAR.get(), 5, 1.2F);
            boulder = null;
        }
        if (castTicks >= MOUNTAIN_CAST) endCast();
    }

    // --- Supernova ---
    /**
     * Only at the end (below 25% of his health), at most once a minute: he stops in the air, glowing, and counts down 8
     * seconds (on his health bar). 650 damage in that time interrupts him and leaves his core exposed for 4 s (double
     * damage). Otherwise the blast covers the arena: 3000 damage within 48 blocks, and only those with obsidian (or a
     * block as resistant) between them and him survive it.
     */
    private void tickSupernova(ServerLevel server) {
        setFlying(true);
        int left = Math.max(0, (SUPERNOVA_BLAST - castTicks + 19) / 20);
        if (castTicks < SUPERNOVA_BLAST) entityData.set(COUNTDOWN, left);
        Vec3 c = core();
        if (castTicks < SUPERNOVA_BLAST) {
            double pull = 6 + 10 * (1 - castTicks / (double) SUPERNOVA_BLAST);
            for (int i = 0; i < 6; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = c.add(dir.scale(pull));
                server.sendParticles(DUST[flame()], p.x, p.y, p.z, 0, -dir.x, -dir.y, -dir.z, 0.6);
            }
            if (castTicks % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 6, 0.5F + castTicks / (float) SUPERNOVA_BLAST);
            if (supernovaDamage >= skill("supernova_interrupt")) {   // interrupted: the core lies open
                exposedTicks = EXPOSED_TICKS; entityData.set(EXPOSED, true);
                server.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 40, 2, 2, 2, 0.4);
                playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 6, 0.5F); playSound(UCDM.PYROTITAN_HURT.get(), 6, 0.7F);
                endCast(); return;
            }
            return;
        }
        if (castTicks == SUPERNOVA_BLAST) { supernova(server); entityData.set(COUNTDOWN, 0); }
        if (castTicks >= SUPERNOVA_CAST) endCast();
    }
    /** The blast: 3000 within 48 blocks to everyone not sheltered behind obsidian (or as resistant a block). Returns how many it struck. */
    int supernova(ServerLevel server) {
        Vec3 c = core();
        int hit = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(SUPERNOVA_RADIUS),
                e -> BossTargeting.validVictim(this, e) && e.getBoundingBox().getCenter().distanceTo(c) <= SUPERNOVA_RADIUS)) {
            if (sheltered(server, c, victim)) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().explosion(this, this), power("supernova"))) { touch(victim, 15); hit++; }
        }
        server.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 8, 8, 6, 8, 0);
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 256, new EnergySpherePayload(c, (float) SUPERNOVA_RADIUS, COLOR[flame()], 30));
        PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 160, new PyrotitanShakePayload(c, 96, 2.2F, 40));
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 10, 0.3F); playSound(SoundEvents.WARDEN_SONIC_BOOM, 10, 0.5F);
        return hit;
    }
    /** Whether a block as resistant as obsidian (1200) or more lies between the blast and the victim. */
    static boolean sheltered(ServerLevel server, Vec3 from, LivingEntity victim) {
        Vec3 to = victim.getBoundingBox().getCenter(), step = to.subtract(from);
        double length = step.length();
        step = step.normalize().scale(0.4);
        BlockPos last = null;
        for (double along = 0; along < length; along += 0.4) {
            BlockPos pos = BlockPos.containing(from.add(step.scale(along / 0.4)));
            if (pos.equals(last)) continue;
            last = pos;
            if (server.getBlockState(pos).getBlock().getExplosionResistance() >= 1200) return true;
        }
        return false;
    }

    // --- Rugido (change of phase) ---
    private void tickRoar(ServerLevel server) {
        Vec3 c = core();
        if (castTicks % 4 == 0) server.sendParticles(DUST[flame()], c.x, c.y, c.z, 20, 3, 4, 3, 0.2);
        if (castTicks == 10) {
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 160, new EnergySpherePayload(c, 12, COLOR[restingFlame()], 14));
            PacketDistributor.sendToPlayersNear(server, null, c.x, c.y, c.z, 80, new PyrotitanShakePayload(c, 48, 0.6F, 20));
        }
        if (castTicks >= ROAR_CAST) { endCast(); if (phase() >= 2) setFlying(true); }
    }

    // --- Breaking through to the target ---
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target, 0) || server.getGameTime() < nextBreak) return;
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
        if (broken > 0 && !isCasting()) level().broadcastEntityEvent(this, (byte) 4);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == this || direct instanceof PyrotitanProjectileEntity || direct instanceof ScorchingSunEntity && ((ScorchingSunEntity) direct).getOwner() == this) return false;
        if (Config.PYROTITAN.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.IN_WALL))) return false;
        if (exposed()) damage *= 2;
        float before = getHealth();
        boolean hit = super.hurt(source, damage);
        if (hit) { BossTargeting.revealAggressor(this, source); if (cast() == SUPERNOVA) supernovaDamage += Math.max(0, before - getHealth()); }
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.PYROTITAN.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.PYROTITAN.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean fireImmune() { return true; }
    /** The Ender Dragon's growls and cries, played much slower and deeper. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.PYROTITAN_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.PYROTITAN_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return 4F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 1.8F, 0.5F); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "pyrotitan"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear();
        for (var ball : ring) if (ball.isHeld()) ball.discard();
        if (boulder != null && boulder.isHeld()) boulder.discard();
        if (sun != null && sun.isHeld()) sun.discard();
        bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putBoolean("Flying", isFlying()); tag.putInt("Phase", lastPhase);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); entityData.set(FLYING, tag.getBoolean("Flying")); lastPhase = tag.getInt("Phase");
        noPhysics = false;
    }
}
