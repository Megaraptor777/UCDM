package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import org.joml.Vector3f;

/**
 * Vankyu, the Demon of Cold Fire. A sentinel: it never picks a target on its own and stands guard where it was
 * placed, until something hurts it. Then it fights with the Cryogenic Blade, blizzards, fear, an ice rink, grabs and the
 * Glacial Slam (the blade raised overhead and driven into the ground, freezing it).
 */
public class VankyuEntity extends Monster implements Releases.Caster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.VANKYU, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.VANKYU_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(VankyuEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BLADE = SynchedEntityData.defineId(VankyuEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ALERT = SynchedEntityData.defineId(VankyuEntity.class, EntityDataSerializers.BOOLEAN);
    static final int CRYO_BLADE = 1, BLIZZARD = 2, AURA = 3, RINK = 4, GRAB = 5, FROZEN_NINJA = 6, GLACIAL_SLAM = 7;
    /** Glacial Slam: the blade comes down at 1.15 s of the 2 s animation, 4.5 blocks ahead, hitting everything within 7. */
    static final int SLAM_IMPACT = 23, SLAM_END = 40, SLAM_THAW = 600;
    static final double SLAM_REACH = 4.5, SLAM_RADIUS = 7;
    static final int BLADE_DURATION = 240, BLIZZARD_DURATION = 160, RINK_DURATION = 400, FEAR_DURATION = 200;
    static final double BLIZZARD_RADIUS = 8, RINK_RADIUS = 16, AURA_RADIUS = 32;
    /**
     * Left-arm keyframes of the grab (seconds, x, y, z degrees), shared with the client animation so the server
     * places the victim exactly in the animated palm. The hold phase is still: the arm stays at chest height.
     */
    public static final float[] GRAB_ARM_KEYS = {0, 0, 0, 0, 0.5F, -60, 0, -5, 0.8F, -85, 0, 10, 1.9F, -85, 0, 10, 2.25F, 0, 0, 0};
    /** arm2 pivot and left palm centre (relative to that pivot) in model pixels, from VankyuModel. */
    private static final Vector3f ARM2_PIVOT = new Vector3f(10, -56, 0), GRAB_PALM = new Vector3f(19.331F, 49.3562F, -14.0411F);
    static final float BLADE_MULTIPLIER = 2.5F;
    private static final ResourceLocation RINK_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "vankyu_rink_speed");
    private static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.15F, 0.35F, 1F), 2F),
            CYAN = new DustParticleOptions(new Vector3f(0.3F, 1F, 1F), 1.6F), BLACK = new DustParticleOptions(new Vector3f(0.03F, 0.03F, 0.06F), 2.2F);

    public final AnimationState sentinelAnimation = new AnimationState(), idleAnimation = new AnimationState(), attackAnimation = new AnimationState(),
            castAnimation = new AnimationState(), grabAnimation = new AnimationState(), slamAnimation = new AnimationState();
    /** Client-side blend weights (current and previous tick) that fade the looping poses in and out instead of snapping. */
    public float sentinelBlend, sentinelBlendO, idleBlend, idleBlendO, castBlend, castBlendO;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    static final int BAR_LINGER = 100;
    /** Whether players currently see the boss bar (only after being provoked). */
    public boolean bossBarVisible() { return bossBar.isVisible(); }
    private int barLinger;
    private final int[] cooldowns = new int[8];
    private final ArrayList<UUID> stars = new ArrayList<>();
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, blockedTicks, lastHurtSound = -100, bladeTicks, blizzardTicks, rinkTicks, sprintAttackCooldown;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    private Vec3 post;
    private float postYaw;
    private BlockPos rinkCenter;
    private final Map<BlockPos, BlockState> rinkBlocks = new LinkedHashMap<>(), slamBlocks = new LinkedHashMap<>();
    private int thawTicks;
    private UUID grabbed;
    private float grabYaw;

    public VankyuEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); bossBar.setVisible(false); xpReward = 600; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1350).add(Attributes.ATTACK_DAMAGE, 95)
                .add(Attributes.ARMOR, 12).add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(BLADE, false); builder.define(ALERT, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0 && !sprintingOnRink()) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public boolean hasBlade() { return entityData.get(BLADE); }
    public boolean isAlert() { return entityData.get(ALERT); }
    public boolean isChanneling() { return entityData.get(CAST) != 0; }
    @Override public int cast() { return entityData.get(CAST); }
    public boolean isGrabbing() { return entityData.get(CAST) == GRAB; }
    /** Raising the blade overhead and bringing it down on the ground (the blade is in its hands for the whole move). */
    public boolean isSlamming() { return entityData.get(CAST) == GLACIAL_SLAM; }
    public boolean isBlizzardActive() { return blizzardTicks > 0; }

    /** Temperature Blessing: extreme cold or heat doubles regeneration and skill damage. */
    public boolean blessed() {
        if (!Config.VANKYU.passive("temperature_blessing")) return false;
        if (level().dimensionType().ultraWarm()) return true;
        float temperature = level().getBiome(blockPosition()).value().getBaseTemperature();
        return temperature <= 0.0F || temperature >= 1.5F;
    }
    float skill(String name) { return Config.VANKYU.skill(name) * (blessed() ? 2 : 1); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isChanneling() && super.isPushable(); }
    /** Melee: a claw strike, or with the Cryogenic Blade a burning slash of 100 base damage amplified 2.5x. */
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        if (!hasBlade()) return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        victim.invulnerableTime = 0;
        boolean hit = PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), skill("cryo_blade") * BLADE_MULTIPLIER, Release.ICE);
        if (hit) victim.igniteForSeconds(8);
        bladeEffects();
        return hit;
    }
    private void bladeEffects() {
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 front = position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(2.5)).add(0, 3, 0);
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 3, 1, 0.5, 1, 0);
        server.sendParticles(ParticleTypes.SNOWFLAKE, front.x, front.y, front.z, 25, 1.5, 1, 1.5, 0.05);
        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, front.x, front.y, front.z, 15, 1.2, 1, 1.2, 0.03);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.5F, 0.55F); playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.6F);
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 26; } else super.handleEntityEvent(event);
    }

    /** Moves a pose's weight toward on/off, keeping its animation running while it is still visible. */
    private float fade(AnimationState state, float blend, boolean on, float rate) {
        blend = Mth.approach(blend, on ? 1 : 0, rate);
        if (blend > 0) state.startIfStopped(tickCount); else state.stop();
        return blend;
    }

    @Override public void tick() {
        if (isChanneling()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        if (!level().isClientSide && sprintingOnRink()) sprintTowardTarget();
        super.tick();
        if (level().isClientSide) {
            boolean still = !walkAnimation.isMoving() || isChanneling();
            sentinelBlendO = sentinelBlend; idleBlendO = idleBlend; castBlendO = castBlend;
            sentinelBlend = fade(sentinelAnimation, sentinelBlend, still && !isAlert() && !isChanneling(), 1 / 20F);   // 1 s to settle onto the sword
            idleBlend = fade(idleAnimation, idleBlend, still && isAlert() && !isChanneling(), 1 / 8F);
            castBlend = fade(castAnimation, castBlend, isChanneling() && !isGrabbing() && !isSlamming(), 1 / 6F);
            grabAnimation.animateWhen(isGrabbing(), tickCount);
            slamAnimation.animateWhen(isSlamming(), tickCount);
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            if (tickCount % 3 == 0 && isAlert()) clientAura();
            return;
        }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (post == null) { post = position(); postYaw = getYRot(); }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        // The bar only shows once it has been provoked: hidden while idle or asleep, lingering 5 s after a fight.
        barLinger = getTarget() != null || isChanneling() ? BAR_LINGER : Math.max(0, barLinger - 1);
        bossBar.setVisible(barLinger > 0);
        if (tickCount % 20 == 0) { heal(Config.VANKYU.regeneration() * (blessed() ? 2 : 1)); absorbTemperature(server); }
        BossTargeting.validateCurrent(this);   // never acquires a target by itself: only provocation sets one
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (sprintAttackCooldown > 0) sprintAttackCooldown--;
        tickBlade(); PrimordialEnergy.during(Release.ICE, () -> tickBlizzard(server)); tickRink(server); tickThaw(); freezeWater(server);
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(ALERT, target != null || isChanneling());
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isChanneling()) { tickCast(server, target); return; }
        if (target == null) { returnToPost(); return; }
        if (!isNoAi()) { if (hasBlade()) bladeBreakthrough(server, target); else recoverObstacle(server, target); }
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }

    /** Sentinel duty: walk back to the guard post and stand facing the original direction. */
    private void returnToPost() {
        if (post == null || isNoAi()) return;
        if (position().distanceToSqr(post) > 4) { if (tickCount % 20 == 0) getNavigation().moveTo(post.x, post.y, post.z, 0.8); return; }
        getNavigation().stop();
        setYRot(Mth.approachDegrees(getYRot(), postYaw, 6)); setYBodyRot(getYRot()); setYHeadRot(getYRot());
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean small = target.getBbHeight() <= 3 && target.getBbWidth() <= 2.5;
        if (small && distance <= 3 + getBbWidth() / 2 + 2 && ready(GRAB) && random.nextFloat() < 0.35) begin(GRAB, 160);
        else if (distance <= SLAM_REACH + SLAM_RADIUS - 2 && ready(GLACIAL_SLAM) && random.nextFloat() < 0.3) begin(GLACIAL_SLAM, 360);
        else if (!hasBlade() && ready(CRYO_BLADE) && random.nextFloat() < 0.3) begin(CRYO_BLADE, 500);
        else if (distance <= BLIZZARD_RADIUS + 2 && blizzardTicks == 0 && ready(BLIZZARD) && random.nextFloat() < 0.3) begin(BLIZZARD, 300);
        else if (ready(AURA) && hasWeakerMobsAround() && random.nextFloat() < 0.2) begin(AURA, 400);
        else if (distance > 10 && distance <= 48 && ready(FROZEN_NINJA) && random.nextFloat() < 0.35) begin(FROZEN_NINJA, 200);
        else if (distance > 6 && rinkTicks == 0 && ready(RINK) && random.nextFloat() < 0.25) begin(RINK, 600);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = entityData.get(CAST);
        if (ability == GRAB) { tickGrab(server, target); return; }
        if (ability == GLACIAL_SLAM) { tickSlam(server, target); return; }
        if (target != null) faceTarget(target);
        if (castTicks % 3 == 0) server.sendParticles(CYAN, getX(), getY() + 4, getZ(), 6, 1.5, 1.5, 1.5, 0);
        switch (ability) {
            case CRYO_BLADE -> { if (castTicks == 12) summonBlade(server); if (castTicks >= 20) endCast(); }
            case BLIZZARD -> { if (castTicks == 15) startBlizzard(); if (castTicks >= 20) endCast(); }
            case AURA -> { if (castTicks == 15) antiWillAura(server); if (castTicks >= 25) endCast(); }
            case RINK -> { if (castTicks == 15) skatingRink(server); if (castTicks >= 20) endCast(); }
            case FROZEN_NINJA -> {
                if (castTicks == 10) manifestStars(server);
                if (target != null && castTicks >= 25 && (castTicks - 25) % 8 == 0) releaseStar(server, target, (castTicks - 25) / 8);
                if (castTicks >= 25 + Math.max(0, stars.size() - 1) * 8 + 12) endCast();
            }
            default -> endCast();
        }
    }
    private void endCast() { releaseGrab(); discardStagedStars(); entityData.set(CAST, 0); globalCooldown = 25; }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    // --- Legendary Cryogenic Blade ---
    void summonBlade(ServerLevel server) {
        bladeTicks = BLADE_DURATION; entityData.set(BLADE, true);
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 3, getZ(), 60, 1.5, 2, 1.5, 0.08);
        server.sendParticles(BLACK, getX(), getY() + 3, getZ(), 30, 1.2, 2, 1.2, 0);
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.5F); playSound(SoundEvents.FIRECHARGE_USE, 2, 0.5F);
    }
    private void tickBlade() {
        if (bladeTicks > 0 && --bladeTicks == 0) { entityData.set(BLADE, false); playSound(SoundEvents.GLASS_BREAK, 2, 0.5F); }
    }
    /** With the blade, Vankyu does not wait to be stuck: blocked paths are slashed open at once. */
    private void bladeBreakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && clearAttackPath(target)) return;
        nextBreak = server.getGameTime() + 15;
        AABB cut = getBoundingBox().expandTowards(direction.scale(3)).inflate(0.5, 0, 0.5);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 40) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && server.getBlockEntity(pos) == null
                    && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { level().broadcastEntityEvent(this, (byte) 4); faceTarget(target); bladeEffects(); }
    }

    // --- Frozen Ninja (thrown like Penasyd's spears) ---
    /** Three to five spinning ice-and-coal stars appear and circle Vankyu before being thrown one by one. */
    void manifestStars(ServerLevel server) {
        discardStagedStars(); int count = 3 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            var star = UCDM.FROZEN_SHURIKEN.get().create(server); if (star == null) continue;
            star.setOwner(this, skill("frozen_ninja")); star.orbit(this, i * Math.PI * 2 / count, 4.5 + i % 2 * 1.2);
            server.addFreshEntity(star); stars.add(star.getUUID());
        }
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 5, getZ(), 40, 3, 1, 3, 0.05);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.5F);
    }
    void releaseStar(ServerLevel server, LivingEntity target, int index) {
        if (index >= stars.size()) return;
        if (server.getEntity(stars.get(index)) instanceof FrozenShurikenEntity star && star.isStaged())
            star.launch(target.getEyePosition().add(target.getDeltaMovement().scale(3)).subtract(star.position()));
    }
    private void discardStagedStars() {
        if (level() instanceof ServerLevel server) for (UUID id : stars)
            if (server.getEntity(id) instanceof FrozenShurikenEntity star && star.isStaged()) star.discard();
        stars.clear();
    }

    // --- Glacial Slam ---
    /** Raises the blade overhead (aiming until just before the swing), then brings it down at SLAM_IMPACT. */
    private void tickSlam(ServerLevel server, LivingEntity target) {
        if (target != null && castTicks < SLAM_IMPACT - 5) faceTarget(target);
        if (castTicks < SLAM_IMPACT && castTicks % 4 == 0) {   // frost gathering along the raised blade
            server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 7, getZ(), 6, 0.6, 0.8, 0.6, 0.02);
            server.sendParticles(CYAN, getX(), getY() + 7, getZ(), 3, 0.4, 0.6, 0.4, 0);
        }
        if (castTicks == 8) playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.4F);
        if (castTicks == SLAM_IMPACT) glacialSlam(server);
        if (castTicks >= SLAM_END) endCast();
    }
    /** Where the blade strikes the ground: in front of Vankyu, at the height of its feet. */
    Vec3 slamPoint() { return position().add(Vec3.directionFromRotation(0, getYRot()).scale(SLAM_REACH)); }
    /**
     * The blade hits the ground: 150 damage to everything around the point of impact, flung up and chilled to the
     * bone, and part of the ground there freezes into ice and packed snow (it thaws back on its own after 30 s).
     */
    void glacialSlam(ServerLevel server) {
        Vec3 impact = slamPoint();
        AABB area = new AABB(impact, impact).inflate(SLAM_RADIUS, 3, SLAM_RADIUS).expandTowards(0, 2, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.position().subtract(impact).horizontalDistanceSqr() <= SLAM_RADIUS * SLAM_RADIUS && BossTargeting.validVictim(this, entity))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("glacial_slam"))) {
                Vec3 away = victim.position().subtract(impact).multiply(1, 0, 1);
                away = away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize();
                victim.push(away.x * 0.8, 0.7, away.z * 0.8); victim.hurtMarked = true;
                victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 100));
                victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 100, 3), this);
            }
        }
        freezeGround(server, BlockPos.containing(impact));
        server.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y + 0.5, impact.z, 3, 1, 0.2, 1, 0);
        server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                impact.x, impact.y + 0.3, impact.z, 140, SLAM_RADIUS / 2, 0.3, SLAM_RADIUS / 2, 0.3);
        for (int i = 0; i < 64; i++) {   // a ring of frost racing outward
            double angle = i * Math.PI / 32;
            server.sendParticles(i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.SOUL_FIRE_FLAME, impact.x + Math.cos(angle) * 1.5, impact.y + 0.2,
                    impact.z + Math.sin(angle) * 1.5, 0, Math.cos(angle), 0.05, Math.sin(angle), 0.6);
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F); playSound(SoundEvents.GLASS_BREAK, 3, 0.4F); playSound(SoundEvents.ANVIL_LAND, 2, 0.5F);
    }
    /** About 60% of the solid ground in the struck circle turns to ice, packed ice or snow, remembered so it can thaw. */
    private void freezeGround(ServerLevel server, BlockPos center) {
        int radius = (int) SLAM_RADIUS;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > SLAM_RADIUS * SLAM_RADIUS || random.nextFloat() > 0.6F) continue;
            BlockPos column = center.offset(x, 0, z);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos pos = column.offset(0, dy - 1, 0);
                if (!server.hasChunkAt(pos)) break;
                BlockState state = server.getBlockState(pos);
                if (!state.isCollisionShapeFullBlock(server, pos) || !server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty()) continue;
                if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null || rinkBlocks.containsKey(pos)) break;
                if (state.is(BlockTags.ICE) || state.is(Blocks.SNOW_BLOCK)) break;
                slamBlocks.putIfAbsent(pos.immutable(), state);
                float roll = random.nextFloat();
                server.setBlock(pos, (roll < 0.45F ? Blocks.PACKED_ICE : roll < 0.75F ? Blocks.ICE : Blocks.SNOW_BLOCK).defaultBlockState(), 2);
                break;
            }
        }
        if (!slamBlocks.isEmpty()) thawTicks = SLAM_THAW;
    }
    private void tickThaw() { if (thawTicks > 0 && --thawTicks == 0) thaw(); }
    /** Puts back what the slam froze, unless something else has replaced it meanwhile. */
    private void thaw() {
        if (slamBlocks.isEmpty() || !(level() instanceof ServerLevel server)) return;
        slamBlocks.forEach((pos, original) -> {
            if (!server.hasChunkAt(pos)) return;
            BlockState current = server.getBlockState(pos);
            if (current.is(Blocks.PACKED_ICE) || current.is(Blocks.ICE) || current.is(Blocks.SNOW_BLOCK)) server.setBlock(pos, original, 3);
        });
        slamBlocks.clear(); thawTicks = 0;
    }
    public boolean hasFrozenGround() { return !slamBlocks.isEmpty(); }

    // --- Mystic Blizzard ---
    void startBlizzard() { blizzardTicks = BLIZZARD_DURATION; playSound(SoundEvents.POWDER_SNOW_STEP, 3, 0.4F); playSound(SoundEvents.ELYTRA_FLYING, 2, 0.4F); }
    private void tickBlizzard(ServerLevel server) {
        if (blizzardTicks <= 0) return;
        blizzardTicks--;
        if (tickCount % 2 == 0) for (int i = 0; i < 6; i++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = Math.sqrt(random.nextDouble()) * BLIZZARD_RADIUS;
            double x = getX() + Math.cos(angle) * radius, z = getZ() + Math.sin(angle) * radius, y = getY() + random.nextDouble() * 5;
            server.sendParticles(i % 3 == 0 ? BLUE : i % 3 == 1 ? CYAN : BLACK, x, y, z, 2, 0.3, 0.3, 0.3, 0);
            server.sendParticles(i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 1, 0.2, 0.2, 0.2, 0.05);
        }
        if (blizzardTicks % 20 != 0) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLIZZARD_RADIUS),
                entity -> entity.distanceToSqr(this) <= BLIZZARD_RADIUS * BLIZZARD_RADIUS && BossTargeting.validVictim(this, entity))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().indirectMagic(this, this), skill("mystic_blizzard"))) {
                // Vanilla fire thaws frozen ticks, so the freezing is also applied as a slow that burning cannot undo.
                victim.igniteForSeconds(4); victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 60));
                victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 2), this);
            }
        }
    }

    // --- Anti-Will Aura ---
    private boolean hasWeakerMobsAround() {
        return !level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(AURA_RADIUS), this::frightenable).isEmpty();
    }
    private boolean frightenable(Mob mob) {
        return mob != this && mob.isAlive() && !(mob instanceof VankyuEntity) && mob.getHealth() < getHealth() && mob.distanceToSqr(this) <= AURA_RADIUS * AURA_RADIUS;
    }
    void antiWillAura(ServerLevel server) {
        for (Mob mob : server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(AURA_RADIUS), this::frightenable)) {
            VankyuAura.frighten(mob, this, FEAR_DURATION);
            server.sendParticles(BLACK, mob.getX(), mob.getEyeY(), mob.getZ(), 6, 0.3, 0.3, 0.3, 0);
        }
        for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI / 24;
            server.sendParticles(i % 2 == 0 ? BLUE : BLACK, getX() + Math.cos(angle) * 6, getY() + 1, getZ() + Math.sin(angle) * 6, 3, 0.2, 0.4, 0.2, 0);
        }
        playSound(SoundEvents.RAVAGER_ROAR, 4, 0.45F);
    }

    // --- Skating Rink ---
    void skatingRink(ServerLevel server) {
        restoreRink();
        rinkCenter = blockPosition(); rinkTicks = RINK_DURATION;
        int radius = (int) RINK_RADIUS;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > RINK_RADIUS * RINK_RADIUS) continue;
            BlockPos column = rinkCenter.offset(x, 0, z);
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos pos = column.offset(0, dy - 1, 0);
                if (!server.hasChunkAt(pos)) break;
                BlockState state = server.getBlockState(pos);
                boolean water = state.is(Blocks.WATER) && state.getFluidState().isSource();
                if (!water && (!state.isCollisionShapeFullBlock(server, pos) || !server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty())) continue;
                if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) break;
                rinkBlocks.putIfAbsent(pos.immutable(), state);
                server.setBlock(pos, (random.nextFloat() < 0.65F ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(), 2);
                break;
            }
        }
        server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.5, getZ(), 120, RINK_RADIUS / 2, 0.2, RINK_RADIUS / 2, 0.02);
        playSound(SoundEvents.GLASS_PLACE, 3, 0.5F); playSound(SoundEvents.POWDER_SNOW_PLACE, 3, 0.5F);
    }
    private void tickRink(ServerLevel server) {
        if (rinkTicks > 0 && --rinkTicks == 0) restoreRink();
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        boolean boost = sprintingOnRink();
        if (boost && !speed.hasModifier(RINK_SPEED)) speed.addTransientModifier(new AttributeModifier(RINK_SPEED, 3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else if (!boost && speed.hasModifier(RINK_SPEED)) speed.removeModifier(RINK_SPEED);
    }
    public boolean onRink() {
        if (rinkTicks <= 0 || rinkCenter == null || position().distanceToSqr(Vec3.atBottomCenterOf(rinkCenter)) > RINK_RADIUS * RINK_RADIUS) return false;
        BlockState below = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        return below.is(Blocks.PACKED_ICE) || below.is(Blocks.BLUE_ICE);
    }
    private boolean sprintingOnRink() { return !level().isClientSide && getTarget() != null && !isChanneling() && onRink(); }
    /**
     * On its own ice Vankyu skates four times faster with full grip: velocity is set directly toward the target every
     * tick instead of accelerating against ice friction, so it never slides past or drifts on turns.
     */
    private void sprintTowardTarget() {
        LivingEntity target = getTarget(); if (target == null) return;
        getNavigation().stop();
        if (withinReach(target)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (sprintAttackCooldown == 0 && clearAttackPath(target)) { doHurtTarget(target); sprintAttackCooldown = 20; }
        } else {
            Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            double velocity = getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.45;
            setDeltaMovement(direction.x * velocity, getDeltaMovement().y, direction.z * velocity);
        }
        faceTarget(target);
    }
    private void restoreRink() {
        if (rinkBlocks.isEmpty() || !(level() instanceof ServerLevel server)) return;
        rinkBlocks.forEach((pos, original) -> {
            if (!server.hasChunkAt(pos)) return;
            BlockState current = server.getBlockState(pos);
            if (current.is(Blocks.PACKED_ICE) || current.is(Blocks.BLUE_ICE)) server.setBlock(pos, original, 3);
        });
        rinkBlocks.clear(); rinkCenter = null; rinkTicks = 0;
    }

    // --- Weakness Recognition (grab) ---
    private void tickGrab(ServerLevel server, LivingEntity target) {
        if (castTicks == 10) {
            if (target != null && target.isAlive() && target.getBbHeight() <= 3 && distanceTo(target) <= 3 + getBbWidth() / 2 + 2.5) {
                faceTarget(target); grabYaw = getYRot();   // locked: turning toward the held victim would spin forever
                grabbed = target.getUUID(); playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.5F, 0.5F);
            } else { endCast(); return; }
        }
        Entity held = grabbed == null ? null : server.getEntity(grabbed);
        if (castTicks > 10 && (!(held instanceof LivingEntity victim) || !victim.isAlive())) { endCast(); return; }
        if (castTicks < 10 && target != null) faceTarget(target);
        if (held instanceof LivingEntity victim) {
            setYRot(grabYaw); setYBodyRot(grabYaw); setYHeadRot(grabYaw);
            Vec3 hand = grabHand(castTicks / 20F);
            if (victim instanceof ServerPlayer player) player.teleportTo(hand.x, hand.y - victim.getBbHeight() / 2, hand.z);
            else victim.setPos(hand.x, hand.y - victim.getBbHeight() / 2, hand.z);
            victim.setDeltaMovement(Vec3.ZERO); victim.fallDistance = 0; victim.hurtMarked = true;
            victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 20)); victim.igniteForSeconds(3);
            if (castTicks % 4 == 0) {
                server.sendParticles(ParticleTypes.SNOWFLAKE, hand.x, hand.y, hand.z, 6, 0.4, 0.4, 0.4, 0.02);
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hand.x, hand.y, hand.z, 4, 0.4, 0.4, 0.4, 0.02);
            }
            if (castTicks == 38) {
                victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("weakness_crush"));
                playSound(SoundEvents.IRON_GOLEM_DAMAGE, 3, 0.4F); playSound(SoundEvents.GLASS_BREAK, 2, 0.5F);
            }
        }
        if (castTicks >= 45) endCast();
    }
    /**
     * World position of the left palm at a moment of the grab animation: the arm keyframes are interpolated, applied
     * to the palm like ModelPart does (Z, Y, X order), then taken from model space to the world (model +x is the
     * entity's left, model y points down from the 1.501-block ground line, model -z is forward).
     */
    Vec3 grabHand(float seconds) {
        float[] k = GRAB_ARM_KEYS; int i = 0;
        while (i + 4 < k.length - 4 && seconds > k[i + 4]) i += 4;
        float span = k[i + 4] - k[i], t = span <= 0 ? 0 : Mth.clamp((seconds - k[i]) / span, 0, 1);
        float x = Mth.lerp(t, k[i + 1], k[i + 5]), y = Mth.lerp(t, k[i + 2], k[i + 6]), z = Mth.lerp(t, k[i + 3], k[i + 7]);
        Vector3f palm = new Vector3f(GRAB_PALM).rotate(new org.joml.Quaternionf().rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD)).add(ARM2_PIVOT);
        Vec3 forward = Vec3.directionFromRotation(0, yBodyRot), left = Vec3.directionFromRotation(0, yBodyRot - 90);
        return position().add(left.scale(palm.x / 16)).add(0, 1.501 - palm.y / 16, 0).add(forward.scale(-palm.z / 16));
    }
    private void releaseGrab() {
        if (grabbed == null || !(level() instanceof ServerLevel server)) { grabbed = null; return; }
        Entity held = server.getEntity(grabbed); grabbed = null;
        if (held instanceof LivingEntity victim && victim.isAlive()) {
            Vec3 drop = position().add(Vec3.directionFromRotation(0, getYRot()).scale(3.5));
            Vec3 ground = BossMovement.nearbyLanding(server, victim, drop);
            Vec3 spot = ground == null ? drop : ground;
            if (victim instanceof ServerPlayer player) player.teleportTo(spot.x, spot.y, spot.z); else victim.setPos(spot);
            victim.setDeltaMovement(Vec3.ZERO); victim.hurtMarked = true;
        }
    }

    // --- Obstacles without the blade: break blocks after being stuck for 3 s ---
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

    // --- Frost walk ---
    /**
     * Water under and around Vankyu turns into frosted ice, like Frost Walker but sized to its body, and melts back on
     * its own. If it is already wading, it steps up onto the surface first so it keeps walking over the water.
     */
    private void freezeWater(ServerLevel server) {
        if (!Config.VANKYU.passive("frost_walk")) return;
        BlockPos feet = blockPosition();
        int surface = feet.getY() - 1;
        if (isInWater()) {
            surface = Integer.MIN_VALUE;
            for (int dy = 0; dy <= Math.ceil(getBbHeight()); dy++) {
                BlockPos pos = feet.above(dy);
                if (isWaterSource(server, pos) && server.getBlockState(pos.above()).isAir()) { surface = pos.getY(); break; }
            }
            if (surface == Integer.MIN_VALUE) return;   // fully submerged: there is no surface within reach
        }
        double radius = getBbWidth() / 2 + 2.5;
        int range = (int) Math.ceil(radius), frozen = 0;
        for (int x = -range; x <= range; x++) for (int z = -range; z <= range; z++) {
            if (x * x + z * z > radius * radius) continue;
            BlockPos pos = new BlockPos(feet.getX() + x, surface, feet.getZ() + z);
            if (!isWaterSource(server, pos) || !server.getBlockState(pos.above()).isAir()) continue;
            server.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
            server.scheduleTick(pos, Blocks.FROSTED_ICE, Mth.nextInt(random, 60, 120));
            frozen++;
        }
        if (isInWater() && server.getBlockState(new BlockPos(feet.getX(), surface, feet.getZ())).is(Blocks.FROSTED_ICE)) {
            setPos(getX(), surface + 1, getZ()); setDeltaMovement(getDeltaMovement().x, 0, getDeltaMovement().z); hurtMarked = true;
        }
        if (frozen > 0 && tickCount % 10 == 0) server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), surface + 1.1, getZ(), 6, radius / 2, 0.1, radius / 2, 0.01);
    }
    private static boolean isWaterSource(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        return state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    // --- Temperature Absorption ---
    /** Touching fire, lava, magma, ice or snow heals; damage from fire, lava or freezing heals instead of hurting. */
    private void absorbTemperature(ServerLevel server) {
        if (!Config.VANKYU.passive("temperature_absorption")) return;
        AABB touch = getBoundingBox().inflate(0.05).expandTowards(0, -0.2, 0);
        boolean contact = server.getBlockStates(touch).anyMatch(state -> state.is(BlockTags.FIRE) || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(BlockTags.CAMPFIRES) || state.is(BlockTags.ICE) || state.is(BlockTags.SNOW) || state.is(Blocks.POWDER_SNOW));
        if (contact && getHealth() < getMaxHealth()) {
            heal(10); server.sendParticles(CYAN, getX(), getY() + 1, getZ(), 8, 0.8, 0.5, 0.8, 0);
        }
    }
    private static boolean temperatureDamage(DamageSource source) {
        return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.FREEZE) || source.is(DamageTypes.HOT_FLOOR);
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (Config.VANKYU.passive("temperature_absorption") && temperatureDamage(source)) {
            if (!level().isClientSide && getHealth() < getMaxHealth()) heal(damage * 2);
            return false;
        }
        if (Config.VANKYU.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || temperatureDamage(source) || source.getEntity() instanceof VankyuEntity)) return false;
        boolean hit = super.hurt(source, damage);
        if (hit) BossTargeting.revealAggressor(this, source);   // the only way Vankyu gets a target
        return hit;
    }
    @Override public boolean fireImmune() { return Config.VANKYU.passive("immunities") || Config.VANKYU.passive("temperature_absorption"); }
    @Override public boolean canFreeze() { return !Config.VANKYU.passive("immunities") && super.canFreeze(); }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.VANKYU.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.VANKYU.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.VANKYU_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.VANKYU_HURT.get(); }
    /** The slowed golem cry is long, so it plays at most once per second instead of on every hit. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 20) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    /** Cold blue flames licking around the body while Vankyu is in combat. */
    private void clientAura() {
        double angle = random.nextDouble() * Math.PI * 2;
        level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(angle) * 1.5, getY() + random.nextDouble() * getBbHeight(), getZ() + Math.sin(angle) * 1.5, 0, 0.02, 0);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "vankyu"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) { releaseGrab(); restoreRink(); thaw(); discardStagedStars(); } bossBar.removeAllPlayers(); super.remove(reason);
    }

    // --- Persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("BladeTicks", bladeTicks); tag.putInt("BlizzardTicks", blizzardTicks); tag.putInt("RinkTicks", rinkTicks);
        if (post != null) { tag.putDouble("PostX", post.x); tag.putDouble("PostY", post.y); tag.putDouble("PostZ", post.z); tag.putFloat("PostYaw", postYaw); }
        if (rinkCenter != null) tag.putLong("RinkCenter", rinkCenter.asLong());
        ListTag rink = new ListTag();
        rinkBlocks.forEach((pos, state) -> { CompoundTag entry = new CompoundTag(); entry.putLong("Pos", pos.asLong()); entry.put("State", NbtUtils.writeBlockState(state)); rink.add(entry); });
        tag.put("RinkBlocks", rink);
        ListTag slam = new ListTag();
        slamBlocks.forEach((pos, state) -> { CompoundTag entry = new CompoundTag(); entry.putLong("Pos", pos.asLong()); entry.put("State", NbtUtils.writeBlockState(state)); slam.add(entry); });
        tag.put("SlamBlocks", slam); tag.putInt("ThawTicks", thawTicks);
        ListTag starIds = new ListTag(); for (UUID id : stars) starIds.add(NbtUtils.createUUID(id)); tag.put("Stars", starIds);
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); bladeTicks = tag.getInt("BladeTicks"); blizzardTicks = tag.getInt("BlizzardTicks"); rinkTicks = tag.getInt("RinkTicks");
        entityData.set(BLADE, bladeTicks > 0);
        if (tag.contains("PostX")) { post = new Vec3(tag.getDouble("PostX"), tag.getDouble("PostY"), tag.getDouble("PostZ")); postYaw = tag.getFloat("PostYaw"); }
        rinkCenter = tag.contains("RinkCenter") ? BlockPos.of(tag.getLong("RinkCenter")) : null;
        stars.clear(); ListTag starIds = tag.getList("Stars", Tag.TAG_INT_ARRAY); for (int i = 0; i < starIds.size(); i++) stars.add(NbtUtils.loadUUID(starIds.get(i)));
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= GLACIAL_SLAM && ability != GRAB) { entityData.set(CAST, ability); castTicks = tag.getInt("CastTicks"); }
        rinkBlocks.clear();
        var blocks = level().holderLookup(Registries.BLOCK);
        for (Tag entry : tag.getList("RinkBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) entry;
            rinkBlocks.put(BlockPos.of(compound.getLong("Pos")), NbtUtils.readBlockState(blocks, compound.getCompound("State")));
        }
        slamBlocks.clear(); thawTicks = tag.getInt("ThawTicks");
        for (Tag entry : tag.getList("SlamBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) entry;
            slamBlocks.put(BlockPos.of(compound.getLong("Pos")), NbtUtils.readBlockState(blocks, compound.getCompound("State")));
        }
        if (!slamBlocks.isEmpty() && thawTicks <= 0) thawTicks = 1;
    }
}
