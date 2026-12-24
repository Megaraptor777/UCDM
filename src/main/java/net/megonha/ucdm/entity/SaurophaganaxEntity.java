package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.tags.BlockTags;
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
 * Royal Saurophaganax, an Anomaly: a huge slate-grey theropod with a smouldering red-orange crest and a crown of yellow
 * horns. It feeds on heat (fire, lava and magma heal it), heals continuously faster than the Elders and tears through
 * anything but bedrock to reach its prey. It breathes a huge, wide jet of fire that carbonizes the ground and whoever it
 * touches, spits volleys of exploding fireballs, roars a rain of magma balls out of the sky, swells a colossal sun in its
 * jaws and hurls it (Scorching Fire: it erases everything in its path until it burns out) and, with Mayfly, gathers the
 * wind around it, runs so fast it vanishes and strikes its prey from every side at once in a storm of red blurs.
 */
public class SaurophaganaxEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SAUROPHAGANAX, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SAUROPHAGANAX_DEATH.get(); }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(SaurophaganaxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(SaurophaganaxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> VANISHED = SynchedEntityData.defineId(SaurophaganaxEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int FLAME = 1, FIREBALLS = 2, MAGMA_RAIN = 3, SCORCHING = 4, MAYFLY = 5, ABILITY_COUNT = 6;
    public static final int FLAME_START = 15, FLAME_END = 75, FLAME_CAST = 85;
    public static final int FIREBALL_FIRST = 14, FIREBALL_GAP = 6, FIREBALL_CAST = 54;
    public static final int RAIN_SPEW = 30, RAIN_END = 90, RAIN_CAST = 100, RAIN_BALLS = 20;
    public static final int SCORCH_LAUNCH = 80, SCORCH_CAST = 100;
    public static final int MAYFLY_VANISH = 30, MAYFLY_DASH = 6, MAYFLY_REAPPEAR = 112, MAYFLY_CAST = 125;
    static final double FLAME_RANGE = 56, RAIN_RADIUS = 14, SUN_RADIUS = 13, DASH_RADIUS = 15;
    /** Model pixels to blocks: the model is drawn at four times its size. */
    static final double PX = 4 / 16.0;
    public static final int ORANGE = 0xFF6A1C, BLUE = 0x6FC8FF, RED = 0xFF1E1E;
    static final DustParticleOptions BLUE_DUST = new DustParticleOptions(new Vector3f(0.45F, 0.78F, 1F), 1.6F),
            RED_DUST = new DustParticleOptions(new Vector3f(1F, 0.12F, 0.1F), 1.8F), ASH = new DustParticleOptions(new Vector3f(0.12F, 0.11F, 0.11F), 1.5F);

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), castAnimation = new AnimationState();
    /** Client: the cast being animated (kept after it ends, so the pose can blend out). */
    public int shownCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, idleTicks, ballsDropped;
    private long nextBreak;
    private Vec3 aim, dashFrom, dashTo;
    private ScorchingSunEntity sun;
    private LivingEntity prey;
    private final Set<UUID> dashed = new HashSet<>();

    public SaurophaganaxEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 1200; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3200).add(Attributes.ATTACK_DAMAGE, 380)
                .add(Attributes.ARMOR, 25).add(Attributes.MOVEMENT_SPEED, 0.55).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(COUNT, 3); builder.define(VANISHED, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int castTicks() { return castTicks; }
    /** How many fireballs the current volley spits (3 to 5). */
    public int fireballCount() { return entityData.get(COUNT); }
    /** Whether Mayfly has made it so fast that it cannot be seen (or hit). */
    public boolean isVanished() { return entityData.get(VANISHED); }
    /** Whether Mayfly is gathering the wind around it, before it vanishes. */
    public boolean gatheringWind() { return cast() == MAYFLY && castTicks < MAYFLY_VANISH; }
    float skill(String name) { return Config.SAUROPHAGANAX.skill(name); }
    static float fireballDamage() { return Config.SAUROPHAGANAX.skill("fireballs"); }
    static float magmaDamage() { return Config.SAUROPHAGANAX.skill("magma_rain"); }
    static float sunDamage() { return Config.SAUROPHAGANAX.skill("scorching_fire"); }
    boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)).intersects(target.getBoundingBox());
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.5F);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 12; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** The front of the jaws, 20.5 px up and 29 px ahead on the model. */
    public Vec3 mouth() { return local(0, 20.5 * PX, 29 * PX); }
    /** Where the sun swells while it is held: just in front of the jaws, the bigger it grows, the further out. */
    Vec3 sunHold(double radius) { return local(0, 20.5 * PX + radius * 0.35, 29 * PX + radius * 0.9); }
    Vec3 core() { return position().add(0, getBbHeight() * 0.5, 0); }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting() && cast() != MAYFLY) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        heal(Config.SAUROPHAGANAX.regeneration() / 20F);   // continuous: a little every tick
        if (tickCount % 20 == 0 && Config.SAUROPHAGANAX.passive("heat_absorption") && touchingHeat()) absorbHeat(server);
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
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() && !isCasting(), tickCount);
        if (cast() != 0 && (cast() != shownCast || !castAnimation.isStarted())) { shownCast = cast(); castAnimation.start(tickCount); }
        if (cast() == 0 && castAnimation.isStarted()) castAnimation.stop();
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        if (cast() != 0) castTicks++; else castTicks = 0;
        if (isVanished()) return;
        // Embers drift up from the crest; smoke curls out of the nostrils.
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.4), getY() + getBbHeight() * (0.6 + random.nextDouble() * 0.4), getRandomZ(0.4), 0, 0.03, 0);
        if (random.nextInt(8) == 0) { Vec3 m = mouth(); level().addParticle(ParticleTypes.SMOKE, m.x, m.y + 0.3, m.z, 0, 0.04, 0); }
        if (gatheringWind()) {   // blue gusts spiralling tighter and faster around it
            double spin = tickCount * 0.6, radius = getBbWidth() * (1 - 0.5 * castTicks / (double) MAYFLY_VANISH);
            for (int i = 0; i < 3; i++) {
                double a = spin + i * Math.PI * 2 / 3, h = getBbHeight() * (0.2 + 0.3 * i);
                double x = getX() + Math.cos(a) * radius, z = getZ() + Math.sin(a) * radius;
                level().addParticle(BLUE_DUST, x, getY() + h, z, -Math.sin(a) * 0.4, 0.02, Math.cos(a) * 0.4);
                if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.SMALL_GUST, x, getY() + h, z, 0, 0, 0);
            }
        }
    }

    // --- Passives ---
    private boolean touchingHeat() {
        if (isInLava() || isOnFire()) return true;
        AABB box = getBoundingBox().inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level().getBlockState(pos);
            if (state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA) || state.getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }
    /** Heat Absorption: any touch of fire, lava or magma heals it 3% of its health (once a second). */
    void absorbHeat(ServerLevel server) {
        heal(getMaxHealth() * 0.03F);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY() + getBbHeight() * 0.4, getZ(), 12, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.02);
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
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target);
        if (distance >= 10 && ready(SCORCHING) && random.nextFloat() < 0.15F) begin(SCORCHING, 900);
        else if (distance <= 40 && ready(MAYFLY) && random.nextFloat() < 0.25F) begin(MAYFLY, 500);
        else if (distance <= 48 && ready(MAGMA_RAIN) && random.nextFloat() < 0.25F) begin(MAGMA_RAIN, 400);
        else if (visible && distance <= FLAME_RANGE - 6 && ready(FLAME) && random.nextFloat() < 0.35F) begin(FLAME, 240);
        else if (visible && distance >= 6 && distance <= 64 && ready(FIREBALLS) && random.nextFloat() < 0.35F) begin(FIREBALLS, 160);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        aim = null; prey = getTarget(); ballsDropped = 0; dashed.clear();
        switch (ability) {
            case FLAME -> playSound(UCDM.SAUROPHAGANAX_FLAMETHROWER.get(), 5, 1);
            case FIREBALLS -> entityData.set(COUNT, 3 + random.nextInt(3));
            case MAGMA_RAIN -> playSound(UCDM.SAUROPHAGANAX_ROAR.get(), 6, 1);
            case SCORCHING -> playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 1);
            case MAYFLY -> playSound(UCDM.SAUROPHAGANAX_WIND.get(), 5, 1);
            default -> { }
        }
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        switch (cast()) {
            case FLAME -> tickFlame(server, target);
            case FIREBALLS -> tickFireballs(server, target);
            case MAGMA_RAIN -> tickRain(server, target);
            case SCORCHING -> tickScorching(server, target);
            case MAYFLY -> tickMayfly(server);
            default -> endCast();
        }
    }
    void endCast() {
        if (isVanished()) reappear();
        entityData.set(CAST, 0); globalCooldown = 16; aim = null; prey = null; dashFrom = dashTo = null; dashed.clear();
        if (sun != null && sun.isHeld()) sun.discard(); sun = null;
    }
    private void faceTarget(Vec3 point) {
        Vec3 direction = point.subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    // --- Lança-chamas ---
    /**
     * A deep breath, then a huge, wide jet of fire from the jaws, sweeping after its prey for 3 s: 18 damage per tick
     * (ignoring invulnerability) to everything in the cone, which is carbonized and set alight; the ground it washes
     * over is carbonized too.
     */
    private void tickFlame(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) { endCast(); return; }
        Vec3 wanted = target.position().add(0, target.getBbHeight() * 0.4, 0);
        aim = aim == null ? wanted : aim.lerp(wanted, 0.12);
        faceTarget(aim);
        Vec3 from = mouth();
        if (castTicks < FLAME_START) {   // embers and smoke gather in its throat
            server.sendParticles(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, 4, 0.3, 0.2, 0.3, 0.01);
            if (castTicks % 3 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 0.3, from.z, 2, 0.2, 0.1, 0.2, 0.02);
            return;
        }
        if (castTicks <= FLAME_END) breathe(server, from, aim);
        if (castTicks >= FLAME_CAST) endCast();
    }
    /** The cone's radius at a distance from the mouth: half a block at the jaws, widening to 4 blocks far out. */
    static double flameRadius(double along) { return Math.min(4, 0.5 + along * 0.09); }
    /** One tick of the jet from {@code from} toward {@code toward}; returns where it ended. */
    Vec3 breathe(ServerLevel server, Vec3 from, Vec3 toward) {
        Vec3 direction = toward.subtract(from).normalize(), far = from.add(direction.scale(FLAME_RANGE));
        BlockHitResult block = server.clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        double length = from.distanceTo(end);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.FLAME_JET, ElectroniteArcPayload.SAURO_MOUTH, -1, from, end, 3));
        for (int i = 0; i < 16; i++) {   // the jet itself is fire: flames streaming out along the cone
            double along = random.nextDouble() * length, spread = flameRadius(along) * 0.6;
            Vec3 p = from.add(direction.scale(along)).add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread);
            server.sendParticles(i % 4 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.x, p.y, p.z, 0, direction.x, direction.y, direction.z, 0.6 + random.nextDouble() * 0.5);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(4.5), e -> BossTargeting.validVictim(this, e))) {
            Vec3 center = victim.getBoundingBox().getCenter(), offset = center.subtract(from);
            double along = offset.dot(direction);
            if (along < 0 || along > length + victim.getBbWidth()) continue;
            if (offset.subtract(direction.scale(along)).length() > flameRadius(along) + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2) continue;
            victim.invulnerableTime = 0;
            if (victim.hurt(flame(this), skill("flamethrower"))) carbonize(victim);
        }
        if (block.getType() == HitResult.Type.BLOCK && castTicks % 2 == 0) scorch(server, block.getLocation(), flameRadius(length));
        return end;
    }
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> FLAMETHROWER = net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.DAMAGE_TYPE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "flamethrower"));
    /**
     * A flamethrower's fire (Royal Saurophaganax's and Pyrotitan's): its own damage type, credited to the caster, that
     * armour, enchantments and effects reduce like any blow and that difficulty does not scale (it used to be indirect
     * magic, which ignores armour and is scaled by difficulty: struck every tick, it killed a player in full armour outright).
     */
    static DamageSource flame(LivingEntity caster) {
        return new DamageSource(caster.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(FLAMETHROWER), caster);
    }
    /** Carbonized: set alight and blackened, slowed and smoking, for 8 s. */
    static void carbonize(LivingEntity victim) {
        victim.igniteForSeconds(8);
        victim.addEffect(new MobEffectInstance(UCDM.CARBONIZED, 160, 0));
    }
    /** The ground the fire washes over is carbonized: wood turns to charcoal, soil and stone to blackstone, plants and snow burn away. */
    int scorch(ServerLevel server, Vec3 center, double radius) { return scorch(server, random, center, radius); }
    static int scorch(ServerLevel server, net.minecraft.util.RandomSource random, Vec3 center, double radius) {
        BlockPos middle = BlockPos.containing(center);
        int r = Mth.ceil(radius), changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (changed >= 40 || pos.distToCenterSqr(center) > radius * radius || !server.hasChunkAt(pos) || random.nextFloat() < 0.35F) continue;
            BlockState state = server.getBlockState(pos), burnt = carbonized(server, pos, state);
            if (burnt == null) continue;
            server.setBlockAndUpdate(pos, burnt); changed++;
            BlockPos above = pos.above();
            if (burnt.isAir()) { if (BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos)); }
            else if (server.getBlockState(above).isAir() && random.nextInt(3) == 0 && BaseFireBlock.canBePlacedAt(server, above, Direction.UP)) server.setBlockAndUpdate(above, BaseFireBlock.getState(server, above));
            if (changed % 4 == 0) server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
        }
        return changed;
    }
    /** What a block becomes once carbonized, or null if it stays as it is. */
    static BlockState carbonized(ServerLevel server, BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(Blocks.BLACKSTONE) || state.is(Blocks.COAL_BLOCK) || server.getBlockEntity(pos) != null || !ElectroniteEntity.breakable(server, pos, state)) return null;
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS)) return Blocks.COAL_BLOCK.defaultBlockState();
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.SNOW) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.WOOL) || state.is(BlockTags.CROPS)
                || state.canBeReplaced()) return state.getFluidState().isEmpty() ? Blocks.AIR.defaultBlockState() : null;
        if (state.isCollisionShapeFullBlock(server, pos) && state.getDestroySpeed(server, pos) < 30) return Blocks.BLACKSTONE.defaultBlockState();
        return null;
    }

    // --- Bolas de Fogo ---
    /** 3 to 5 fireballs spat one after another at its prey, each a little off: 35 damage on impact, and each explodes. */
    private void tickFireballs(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        int since = castTicks - FIREBALL_FIRST;
        if (since >= 0 && since % FIREBALL_GAP == 0 && since / FIREBALL_GAP < fireballCount() && target != null && target.isAlive()) spit(server, target);
        else if (castTicks < FIREBALL_FIRST) { Vec3 m = mouth(); server.sendParticles(ParticleTypes.FLAME, m.x, m.y, m.z, 3, 0.2, 0.2, 0.2, 0.02); }
        if (castTicks >= FIREBALL_CAST) endCast();
    }
    SaurophaganaxFireballEntity spit(ServerLevel server, LivingEntity target) {
        Vec3 from = mouth(), to = target.position().add(0, target.getBbHeight() * 0.5, 0);
        Vec3 direction = to.subtract(from).normalize().add(random.nextGaussian() * 0.06, random.nextGaussian() * 0.04, random.nextGaussian() * 0.06).normalize();
        SaurophaganaxFireballEntity ball = UCDM.SAUROPHAGANAX_FIREBALL.get().create(server);
        if (ball == null) return null;
        ball.setup(this, false, direction.scale(1.6));
        ball.moveTo(from.x, from.y - 0.4, from.z);
        server.addFreshEntity(ball);
        server.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 12, 0.3, 0.3, 0.3, 0.08);
        playSound(UCDM.SAUROPHAGANAX_SPIT.get(), 4, 0.9F + random.nextFloat() * 0.2F);
        return ball;
    }

    // --- Chuva de Magma ---
    /** It roars at the sky and spews lava straight up; then balls of magma rain down around its prey: 400 damage where each lands, and each explodes. */
    private void tickRain(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        Vec3 m = mouth();
        if (castTicks >= 12 && castTicks < RAIN_SPEW + 10) {   // a fountain of lava from its jaws
            for (int i = 0; i < 6; i++) server.sendParticles(ParticleTypes.LAVA, m.x, m.y + 0.5, m.z, 0, random.nextGaussian() * 0.15, 1, random.nextGaussian() * 0.15, 1.2);
            server.sendParticles(ParticleTypes.FLAME, m.x, m.y + 1, m.z, 0, 0, 1, 0, 0.8);
        }
        if (castTicks >= RAIN_SPEW && castTicks < RAIN_END && castTicks % 3 == 0 && ballsDropped < RAIN_BALLS) {
            LivingEntity around = target != null && target.isAlive() ? target : prey;
            Vec3 center = around != null ? around.position() : position();
            // The first ball always falls right on the prey; the others are scattered around it.
            double angle = random.nextDouble() * Math.PI * 2, distance = ballsDropped == 0 ? 0 : Math.sqrt(random.nextDouble()) * RAIN_RADIUS;
            dropMagma(server, center.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
            ballsDropped++;
        }
        if (castTicks >= RAIN_CAST) endCast();
    }
    SaurophaganaxFireballEntity dropMagma(ServerLevel server, Vec3 over) {
        SaurophaganaxFireballEntity ball = UCDM.SAUROPHAGANAX_FIREBALL.get().create(server);
        if (ball == null) return null;
        ball.setup(this, true, new Vec3(random.nextGaussian() * 0.05, -0.6, random.nextGaussian() * 0.05));
        ball.moveTo(over.x, Math.min(over.y + 28, server.getMaxBuildHeight() - 2), over.z);
        server.addFreshEntity(ball);
        return ball;
    }

    // --- Fogo Escaldante ---
    /**
     * It swells a colossal fireball in its jaws, like a little sun, bigger than itself, then hurls it at its prey. The
     * sun never explodes: it erases every block it touches (bedrock aside) and everything in its path, fading over
     * about 15 s until it is gone.
     */
    private void tickScorching(ServerLevel server, LivingEntity target) {
        if (target != null && target.isAlive()) faceTarget(target.position());
        double radius = SUN_RADIUS * Math.min(1, castTicks / (double) SCORCH_LAUNCH);
        if (castTicks < SCORCH_LAUNCH) {
            if (sun == null || sun.isRemoved()) {
                sun = UCDM.SCORCHING_SUN.get().create(server);
                if (sun == null) { endCast(); return; }
                sun.setup(this, 0.4F);
                Vec3 at = sunHold(0.4); sun.moveTo(at.x, at.y, at.z);
                server.addFreshEntity(sun);
            }
            sun.holdAt(sunHold(radius), (float) Math.max(0.4, radius));
            Vec3 m = mouth();   // fire streams into it from all around
            for (int i = 0; i < 4; i++) {
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize(), p = sun.position().add(dir.scale(radius + 3));
                Vec3 v = dir.scale(-0.35);
                server.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
            }
            server.sendParticles(ParticleTypes.SMALL_FLAME, m.x, m.y, m.z, 2, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        if (castTicks == SCORCH_LAUNCH && sun != null && !sun.isRemoved()) {
            Vec3 toward = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.5, 0) : sun.position().add(Vec3.directionFromRotation(0, yBodyRot).scale(10));
            sun.launch(toward.subtract(sun.position()).normalize().scale(ScorchingSunEntity.SPEED), (float) SUN_RADIUS);
            playSound(UCDM.SAUROPHAGANAX_SCORCHING_FIRE.get(), 6, 0.7F);
            playSound(UCDM.SAUROPHAGANAX_ROAR.get(), 5, 1.2F);
            sun = null;
        }
        if (castTicks >= SCORCH_CAST) endCast();
    }

    // --- Mayfly ---
    /**
     * It charges at its prey gathering blue gusts of wind around it, until it is so fast it blurs away into the wind.
     * Then it crosses the arena around its prey from every side, faster than the eye can follow, a red spiky blur
     * slashing through it again and again (200 damage each dash), until it reappears.
     */
    private void tickMayfly(ServerLevel server) {
        LivingEntity victim = prey != null && prey.isAlive() ? prey : getTarget();
        if (victim == null || !victim.isAlive()) { endCast(); return; }
        if (castTicks < MAYFLY_VANISH) {   // the run-up, faster and faster
            faceTarget(victim.position());
            Vec3 toward = victim.position().subtract(position()).multiply(1, 0, 1);
            double speed = 0.35 + 0.9 * castTicks / (double) MAYFLY_VANISH;
            if (toward.length() > getBbWidth() / 2 + 3) { toward = toward.normalize().scale(speed); setDeltaMovement(toward.x, getDeltaMovement().y, toward.z); hurtMarked = true; }
            if (castTicks % 2 == 0) breakthrough(server, victim);
            server.sendParticles(BLUE_DUST, getX(), getY() + 2, getZ(), 10, 3, 2, 3, 0.05);
            if (castTicks % 4 == 0) server.sendParticles(ParticleTypes.GUST, getRandomX(1), getY() + random.nextDouble() * getBbHeight(), getRandomZ(1), 1, 0, 0, 0, 0);
            return;
        }
        if (castTicks == MAYFLY_VANISH) vanish(server);
        if (castTicks < MAYFLY_REAPPEAR) {
            int step = (castTicks - MAYFLY_VANISH) % MAYFLY_DASH;
            if (step == 0) startDash(server, victim);
            if (dashFrom != null && step < 4) {
                Vec3 at = dashFrom.lerp(dashTo, (step + 1) / 4.0);
                setPos(at.x, at.y, at.z); setDeltaMovement(Vec3.ZERO);
                if (step == 1 || step == 2) strikeAlong(server, dashFrom, dashTo);
            }
            return;
        }
        if (castTicks == MAYFLY_REAPPEAR) {
            Vec3 side = position().subtract(victim.position()).multiply(1, 0, 1);
            side = side.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 landing = victim.position().add(side.scale(6));
            Vec3 ground = BossMovement.nearbyLanding(server, this, landing);
            setPos(ground != null ? ground : landing);
            reappear();
            faceTarget(victim.position());
        }
        if (castTicks >= MAYFLY_CAST) endCast();
    }
    void vanish(ServerLevel server) {
        entityData.set(VANISHED, true); noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        server.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, getX(), getY() + 1.5, getZ(), 1, 0, 0, 0, 0);
        server.sendParticles(BLUE_DUST, getX(), getY() + 1.5, getZ(), 40, 2, 1.5, 2, 0.3);
        playSound(UCDM.SAUROPHAGANAX_VANISH.get(), 5, 1);
    }
    private void reappear() {
        entityData.set(VANISHED, false); noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(RED_DUST, getX(), getY() + 1.5, getZ(), 40, 2, 1.5, 2, 0.2);
            server.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        }
        playSound(UCDM.SAUROPHAGANAX_VANISH.get(), 5, 0.7F);
    }
    /** A dash straight through its prey, from a random side of a 9-block ring around it to the other. */
    private void startDash(ServerLevel server, LivingEntity victim) {
        double angle = random.nextDouble() * Math.PI * 2, lift = random.nextDouble() * 1.0;
        Vec3 center = victim.position().add(0, lift, 0), offset = new Vec3(Math.cos(angle), 0, Math.sin(angle)).scale(DASH_RADIUS);
        dashFrom = center.add(offset); dashTo = center.subtract(offset);
        dashed.clear();
        setPos(dashFrom.x, dashFrom.y, dashFrom.z);
        faceTarget(dashTo);
        Vec3 a = dashFrom.add(0, getBbHeight() * 0.4, 0), b = dashTo.add(0, getBbHeight() * 0.4, 0);
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 160, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.MAYFLY_STREAK, ElectroniteArcPayload.NONE, -1, a, b, 8));
        playSound(UCDM.SAUROPHAGANAX_DASH.get(), 4, 0.9F + random.nextFloat() * 0.3F);
    }
    /** Everything on the dash's line is struck once per dash. */
    int strikeAlong(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 direction = to.subtract(from).normalize();
        double length = from.distanceTo(to);
        int hit = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(2.5), e -> BossTargeting.validVictim(this, e) && !dashed.contains(e.getUUID()))) {
            // Its whole body sweeps along the line: struck if the victim is within its width and its height.
            Vec3 offset = victim.position().subtract(from).multiply(1, 0, 1), flat = direction.multiply(1, 0, 1).normalize();
            double along = offset.dot(flat);
            if (along < -1 || along > length + 1 || offset.subtract(flat.scale(along)).length() > (getBbWidth() + victim.getBbWidth()) / 2) continue;
            if (victim.getY() > from.y + getBbHeight() || victim.getY() + victim.getBbHeight() < from.y - 0.5) continue;
            dashed.add(victim.getUUID());
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("mayfly"))) {
                hit++;
                victim.knockback(0.6, -direction.x, -direction.z);
                server.sendParticles(RED_DUST, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 14, 0.4, 0.5, 0.4, 0.2);
                server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 1, 0, 0, 0, 0);
            }
        }
        return hit;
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
            if (broken >= 80) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, broken % 6 == 0, this)) broken++;
        }
        if (broken > 0 && !isCasting()) level().broadcastEntityEvent(this, (byte) 4);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (isVanished()) return false;   // nothing can catch it while it is a blur in the wind
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        if (attacker == this || direct instanceof SaurophaganaxFireballEntity || direct instanceof ScorchingSunEntity) return false;   // nothing of its own skills hurts it
        if (Config.SAUROPHAGANAX.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.SAUROPHAGANAX.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.SAUROPHAGANAX.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPickable() { return !isVanished() && super.isPickable(); }
    /** A ravager's grumbles and cries, played much slower and deeper. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.SAUROPHAGANAX_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SAUROPHAGANAX_HURT.get(); }
    @Override public float getVoicePitch() { return 0.95F + random.nextFloat() * 0.1F; }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 3.5F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { if (!isVanished()) playSound(SoundEvents.RAVAGER_STEP, 1.6F, 0.6F); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 16) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "saurophaganax"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (sun != null && sun.isHeld()) sun.discard(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        setNoGravity(false); noPhysics = false;   // a save in the middle of Mayfly brings it back visible and solid
    }
}
