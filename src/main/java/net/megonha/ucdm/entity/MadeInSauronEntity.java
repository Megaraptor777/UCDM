package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class MadeInSauronEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SAURON, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.SAURON_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.INT);
    private static final int FLAME = 1, FIREBALLS = 2, QUAKE = 3, PULL = 4, PUSH = 5, THUNDER = 6, METEORS = 7, LEAP = 8;
    private static final int QUAKE_RADIUS = 16;
    private static final int LEAP_RADIUS = 12, LEAP_FLIGHT_DURATION = 60;
    private static final double FIREBALL_SPACING = 3.0;
    private static final DustParticleOptions RED_GRAVITY = new DustParticleOptions(new Vector3f(1F, 0.15F, 0.1F), 2.5F),
            BLUE_GRAVITY = new DustParticleOptions(new Vector3f(0.2F, 0.5F, 1F), 2.5F), EMBER = new DustParticleOptions(new Vector3f(1F, 0.55F, 0.1F), 1.6F);
    static final int PULL_COLOR = 0x3C8CFF, PUSH_COLOR = 0xFF2A1E;   // blue pull, red push
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState attackAnimation = new AnimationState(), landAnimation = new AnimationState();
    /** One animation per skill, indexed by ability id (see MadeInSauronAnimation.CAST). */
    public final AnimationState[] castAnimations = new AnimationState[9];
    private int landAnimationTicks;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
    private final Map<String, Adaptation> adaptations = new HashMap<>();
    private final Map<UUID, GravityFlight> flights = new HashMap<>();
    private final ArrayDeque<BlockPos> terrainQueue = new ArrayDeque<>();
    private final int[] cooldowns = new int[9];
    private int castTicks, globalCooldown = 60, unreachableTicks, meleeAnimationTicks;
    private float recentDamage;
    private Vec3 previousPosition = Vec3.ZERO;
    private BlockPos quakeCenter;
    private final BossPursuitActivity pursuitActivity = new BossPursuitActivity();
    private Vec3 leapStart, leapDestination;
    private int leapFlightTicks;
    private double leapHeight;
    private boolean leapWasNoGravity;

    public MadeInSauronEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 1000;
        setPersistenceRequired();
        Config.initialize(this);
        for (int i = 0; i < castAnimations.length; i++) castAnimations[i] = new AnimationState();
    }
    public boolean isCasting() { return entityData.get(CAST) != 0; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4000)
                .add(Attributes.ATTACK_DAMAGE, 300).add(Attributes.ARMOR, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.425).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 512).add(Attributes.STEP_HEIGHT, 2);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0);
        builder.define(FROZEN, false);
    }

    // --- Inert in the Laboratório Maximus's cryogenic chamber (see MaximusLabFeature) ---
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(MadeInSauronEntity.class, EntityDataSerializers.BOOLEAN);
    public boolean isFrozen() { return entityData.get(FROZEN); }
    /** Put to sleep in the cryogenic chamber: it does not move, think, make a sound, show its boss bar or take damage. */
    public void freeze() { entityData.set(FROZEN, true); setTarget(null); getNavigation().stop(); setDeltaMovement(Vec3.ZERO); }
    /** Woken up: the boss bar appears to everyone nearby and it turns on whoever woke it. */
    public void thaw(@javax.annotation.Nullable LivingEntity waker) {
        if (!isFrozen()) return;
        entityData.set(FROZEN, false);
        if (level() instanceof ServerLevel server) {
            for (ServerPlayer player : server.getPlayers(p -> p.distanceToSqr(this) < 128 * 128)) net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "sauron");
            if (waker != null && !(waker instanceof Player player && (player.isCreative() || player.isSpectator()))) setTarget(waker);
            globalCooldown = 40;
        }
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) {
                return isTimeToAttack() && withinReach(target) && getSensing().hasLineOfSight(target);
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 32));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }

    @Override public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(target);
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; }
        else if (id == 5) { landAnimation.start(tickCount); landAnimationTicks = 18; }
        else super.handleEntityEvent(id);
    }

    @Override public void tick() {
        super.tick();
        if (isFrozen()) {   // asleep in the ice: frost drifting off it, nothing else
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            if (level().isClientSide) {
                idleAnimation.stop();
                if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, -0.02, 0);
            } else { setTarget(null); getNavigation().stop(); }
            return;
        }
        if (level().isClientSide) {
            int cast = entityData.get(CAST);
            idleAnimation.animateWhen(cast == 0 && !walkAnimation.isMoving(), tickCount);
            for (int i = 1; i < castAnimations.length; i++) castAnimations[i].animateWhen(cast == i, tickCount);
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            if (--landAnimationTicks <= 0) landAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuitActivity.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName());
        bossBar.setProgress(getHealth() / getMaxHealth());
        tickGravity(server);
        for (int i = 0; i < 512 && !terrainQueue.isEmpty(); i++) {
            BlockPos pos = terrainQueue.removeFirst();
            if (server.hasChunkAt(pos)) {
                BlockState state = server.getBlockState(pos);
                if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0)
                    server.destroyBlock(pos, false, this);
            }
        }
        if (tickCount % 20 == 0) {
            heal(Config.SAURON.regeneration());
            if (Config.SAURON.passive("heat_absorption") && touchingHeat()) heal(getMaxHealth() * 0.03F);
            if (!Config.SAURON.passive("adaptation")) adaptations.clear();
            adaptations.entrySet().removeIf(e -> server.getGameTime() - e.getValue().started >= 400);
        }
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) acquireTarget(server);
        LivingEntity target = getTarget();
        pursuitActivity.update(this, target);
        if (entityData.get(CAST) != 0) {
            getNavigation().stop();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            tickCast(server, target);
            return;
        }
        if (target == null || !target.isAlive() || isNoAi()) return;
        if (tickCount % 20 == 0) {
            boolean stuck = position().distanceToSqr(previousPosition) < 0.5;
            if (!withinReach(target) && (!hasLineOfSight(target) || (stuck && getNavigation().isDone()) || Math.abs(target.getY() - getY()) > 6))
                unreachableTicks += 20;
            else unreachableTicks = Math.max(0, unreachableTicks - 20);
            previousPosition = position();
        }
        if (tickCount % 10 == 0 && globalCooldown == 0) chooseAbility(target);
        if (tickCount % 100 == 0) recentDamage = 0;
    }

    private void acquireTarget(ServerLevel server) {
        BossTargeting.acquire(this, server);
    }

    private boolean touchingHeat() {
        if (isInLava() || isOnFire()) return true;
        AABB box = getBoundingBox().inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level().getBlockState(pos);
            if (state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA) || state.getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if (unreachableTicks >= 60 && distance <= 32 && ready(QUAKE)) {
            quakeCenter = target.getY() < getY() - 3 ? target.blockPosition() : blockPosition();
            begin(QUAKE, 300);
        } else if ((distance > 30 || unreachableTicks >= 60) && distance <= 125 && ready(PULL) && random.nextFloat() < 0.65F) {
            begin(ready(LEAP) && random.nextBoolean() ? LEAP : PULL, 200);
        } else if (distance <= 16 && ready(PUSH) && (recentDamage < 20 || unreachableTicks >= 40) && random.nextFloat() < 0.25F) {
            begin(PUSH, 240);
        } else if (distance <= 20 && ready(THUNDER) && random.nextFloat() < 0.20F) {
            begin(THUNDER, 300);
        } else if (distance <= 96 && ready(METEORS) && random.nextFloat() < 0.12F) {
            begin(METEORS, 600);
        } else if (distance <= 64 && ready(FIREBALLS) && random.nextFloat() < 0.30F) {
            begin(FIREBALLS, 160);
        } else if (distance <= 24 && hasLineOfSight(target) && ready(FLAME) && random.nextFloat() < 0.45F) {
            begin(FLAME, 120);
        }
    }

    private boolean ready(int ability) { return cooldowns[ability] == 0; }

    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability);
        castTicks = 0;
        cooldowns[ability] = cooldown;
        // Both gap-closing alternatives share a cooldown; neither can chain immediately into the other.
        if (ability == PULL || ability == LEAP) {
            cooldowns[PULL] = cooldown;
            cooldowns[LEAP] = cooldown;
        }
        getNavigation().stop();
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 2, 0.7F);
    }

    private void tickCast(ServerLevel server, LivingEntity target) {
        int ability = entityData.get(CAST);
        castTicks++;
        Vec3 head = headPosition();
        server.sendParticles(ParticleTypes.FLAME, head.x, head.y, head.z, 5, 0.4, 0.3, 0.4, 0.02);
        castEffects(server, ability, target, head);
        // Once airborne, finish the jump even if its original target dies or disappears.
        if (ability == LEAP && leapStart != null) { tickLeap(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        switch (ability) {
            case FLAME -> { if (castTicks >= 20 && castTicks <= 60 && castTicks % 4 == 0) flamethrower(server, target); }
            case FIREBALLS -> { if (castTicks == 25) fireballs(server, target); }
            case QUAKE -> { if (castTicks == 40) quake(server); }
            case PULL -> { if (castTicks == 20 && distanceTo(target) <= 125) flights.put(target.getUUID(), new GravityFlight(true, target.position(), Vec3.ZERO, 100)); }
            case LEAP -> { if (castTicks == 20) launchLeap(target); }
            case PUSH -> {
                if (castTicks == 20) {
                    strike(target, Config.SAURON.skill("gravity_push"));
                    Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                    if (direction.lengthSqr() < 0.1) direction = getLookAngle().multiply(1, 0, 1).normalize();
                    flights.put(target.getUUID(), new GravityFlight(false, target.position(), direction, 100));
                }
            }
            case THUNDER -> { if (castTicks == 30) thunder(server); }
            case METEORS -> { if (castTicks >= 30 && castTicks <= 110 && castTicks % 10 == 0) meteor(server, target); }
        }
        int duration = ability == FLAME ? 65 : ability == METEORS ? 120 : ability == QUAKE ? 50 : 40;
        if (castTicks >= duration) endCast();
    }

    // --- Visual feedback ---
    private Vec3 core() { return position().add(0, getBbHeight() * 0.45, 0); }
    /** Particles pouring from a shell of the given radius around {@code from} toward {@code to} (inward) or away (outward). */
    private void stream(ServerLevel server, ParticleOptions particle, Vec3 center, double radius, int count, boolean inward, double speed) {
        for (int i = 0; i < count; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            Vec3 at = inward ? center.add(dir.scale(radius)) : center.add(dir.scale(0.6));
            Vec3 velocity = inward ? dir.scale(-speed) : dir.scale(speed);
            server.sendParticles(particle, at.x, at.y, at.z, 0, velocity.x, velocity.y, velocity.z, 1);
        }
    }
    /** A flat ring of particles on the ground. */
    private void ring(ServerLevel server, ParticleOptions particle, Vec3 center, double radius, int points, double lift) {
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2 / points;
            server.sendParticles(particle, center.x + Math.cos(angle) * radius, center.y + 0.3, center.z + Math.sin(angle) * radius, 1, 0.1, lift, 0.1, 0.02);
        }
    }
    private void sphere(ServerLevel server, Vec3 center, float radius, int color, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 192, new EnergySpherePayload(center, radius, color, ticks));
    }
    private void groundRings(ServerLevel server, Vec3 center, int step, int radius) {
        double r = Math.min(radius, step * radius / 4.0);
        BlockState ground = server.getBlockState(BlockPos.containing(center).below());
        if (!ground.isAir()) ring(server, new BlockParticleOption(ParticleTypes.BLOCK, ground), center, r, (int) (r * 6), 0.3);
        ring(server, ParticleTypes.LARGE_SMOKE, center, r, (int) (r * 3), 0.2);
        ring(server, ParticleTypes.LAVA, center, r * 0.9, (int) (r * 1.5), 0.1);
    }

    /**
     * Each skill builds up and releases with its own effects, in step with its animation: the flamethrower's inhale,
     * the fireballs charging in the jaws, the ground cracking before the quake and shockwaves after it, the blue sphere of
     * the gravity pull and the red one of the push, the storm gathering before the thunder, a column of fire calling
     * the meteors, and the leap's crouch, take-off and flaming trail.
     */
    private void castEffects(ServerLevel server, int ability, LivingEntity target, Vec3 head) {
        Vec3 core = core(), feet = position();
        switch (ability) {
            case FLAME -> {
                if (castTicks < 20) { stream(server, ParticleTypes.SMOKE, head, 3, 4, true, 0.25); stream(server, EMBER, head, 2.5, 3, true, 0.2); }
                if (castTicks == 2) playSound(SoundEvents.BLAZE_AMBIENT, 3, 0.4F);
                if (castTicks == 20) { playSound(SoundEvents.ENDER_DRAGON_SHOOT, 4, 0.6F); server.sendParticles(ParticleTypes.EXPLOSION, head.x, head.y, head.z, 1, 0, 0, 0, 0); }
                if (castTicks > 20 && castTicks <= 60) {
                    server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 2, 0.3, 0.2, 0.3, 0);
                    if (castTicks % 8 == 0) playSound(SoundEvents.FIRECHARGE_USE, 3, 0.6F);
                }
            }
            case FIREBALLS -> {
                if (castTicks >= 4 && castTicks < 25) {   // a ball of fire swelling in the jaws
                    double r = 0.4 + castTicks * 0.04;
                    for (int i = 0; i < 6; i++) {
                        double a = (castTicks * 0.6 + i * Math.PI / 3);
                        server.sendParticles(ParticleTypes.FLAME, head.x + Math.cos(a) * r, head.y + Math.sin(a * 0.7) * r, head.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                    }
                    if (castTicks % 6 == 0) playSound(SoundEvents.BLAZE_BURN, 2, 0.7F);
                }
                if (castTicks == 25) { server.sendParticles(ParticleTypes.EXPLOSION, head.x, head.y, head.z, 2, 0.4, 0.4, 0.4, 0); stream(server, ParticleTypes.FLAME, head, 0, 30, false, 0.4); }
            }
            case QUAKE -> {
                if (castTicks >= 10 && castTicks < 40 && castTicks % 3 == 0) {   // the ground cracks and smokes under it
                    BlockState ground = server.getBlockState(blockPosition().below());
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x, feet.y + 0.2, feet.z, 20, 3, 0.1, 3, 0.15);
                    server.sendParticles(ParticleTypes.LAVA, feet.x, feet.y + 0.3, feet.z, 3, 3, 0.1, 3, 0);
                }
                if (castTicks == 10) playSound(SoundEvents.WARDEN_DIG, 4, 0.5F);
                Vec3 epicentre = quakeCenter == null ? feet : Vec3.atBottomCenterOf(quakeCenter);
                if (castTicks >= 40 && castTicks <= 48 && castTicks % 2 == 0) groundRings(server, epicentre, (castTicks - 38) / 2, QUAKE_RADIUS);
                if (castTicks == 40) { server.sendParticles(ParticleTypes.FLASH, epicentre.x, epicentre.y + 1, epicentre.z, 1, 0, 0, 0, 0); playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F); }
            }
            case PULL -> {
                if (castTicks < 20) {   // blue gravity gathering into the chest
                    stream(server, BLUE_GRAVITY, core, 7 - castTicks * 0.2, 10, true, 0.45);
                    stream(server, ParticleTypes.SOUL_FIRE_FLAME, core, 5, 3, true, 0.3);
                    if (castTicks % 5 == 1) playSound(SoundEvents.BEACON_AMBIENT, 3, 0.5F + castTicks * 0.04F);
                }
                if (castTicks == 20) {
                    sphere(server, core, 11, PULL_COLOR, 18);
                    stream(server, BLUE_GRAVITY, core, 0, 80, false, 0.9);
                    playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.6F); playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.4F);
                    if (target != null) {
                        Vec3 at = target.position().add(0, target.getBbHeight() / 2, 0);
                        sphere(server, at, 3.5F, PULL_COLOR, 14);
                        stream(server, BLUE_GRAVITY, at, 2.5, 40, true, 0.4);
                    }
                }
            }
            case PUSH -> {
                if (castTicks < 20) {   // red gravity condensing in front of the chest
                    stream(server, RED_GRAVITY, core, 6 - castTicks * 0.18, 10, true, 0.45);
                    stream(server, ParticleTypes.FLAME, core, 4, 3, true, 0.3);
                    if (castTicks % 5 == 1) playSound(SoundEvents.BEACON_AMBIENT, 3, 1.2F + castTicks * 0.03F);
                }
                if (castTicks == 20) {
                    sphere(server, core, 13, PUSH_COLOR, 18);
                    stream(server, RED_GRAVITY, core, 0, 100, false, 1.2);
                    stream(server, ParticleTypes.FLAME, core, 0, 50, false, 0.9);
                    server.sendParticles(ParticleTypes.SONIC_BOOM, core.x, core.y, core.z, 1, 0, 0, 0, 0);
                    ring(server, ParticleTypes.CLOUD, feet, 5, 30, 0.1);
                    playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.8F);
                }
            }
            case THUNDER -> {
                if (castTicks >= 6 && castTicks < 30) {   // a storm gathering over its back
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, core.x, core.y + 2, core.z, 8, 2.5, 2, 2.5, 0.3);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, core.x, core.y + 6, core.z, 3, 3, 0.5, 3, 0.01);
                }
                if (castTicks == 8) playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 2, 0.4F);
                if (castTicks == 30) server.sendParticles(ParticleTypes.FLASH, core.x, core.y + 3, core.z, 1, 0, 0, 0, 0);
            }
            case METEORS -> {
                if (castTicks % 2 == 0) {   // a column of fire and ash rising from its jaws to the sky
                    server.sendParticles(ParticleTypes.FLAME, head.x, head.y + 1, head.z, 0, 0, 0.9, 0, 1);
                    server.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 1, 0.3, 0.3, 0.3, 0);
                    server.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, head.x, head.y + 1, head.z, 0, 0, 0.25, 0, 1);
                }
                if (castTicks >= 30 && castTicks <= 110 && castTicks % 10 == 0) { server.sendParticles(ParticleTypes.FLASH, head.x, head.y + 2, head.z, 1, 0, 0, 0, 0); playSound(SoundEvents.BLAZE_SHOOT, 3, 0.5F); }
            }
            case LEAP -> {
                if (leapStart == null && castTicks < 20) {   // dust and smoke kicked up by the crouch
                    BlockState ground = server.getBlockState(blockPosition().below());
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x, feet.y + 0.2, feet.z, 8, 2, 0.1, 2, 0.1);
                    server.sendParticles(ParticleTypes.SMOKE, feet.x, feet.y + 0.3, feet.z, 4, 2, 0.1, 2, 0.02);
                }
                if (leapStart != null) {
                    server.sendParticles(ParticleTypes.FLAME, feet.x, feet.y + 1, feet.z, 10, 1.2, 0.6, 1.2, 0.02);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, feet.x, feet.y + 1, feet.z, 3, 1, 0.5, 1, 0.01);
                }
            }
            default -> { }
        }
    }

    private void launchLeap(LivingEntity target) {
        if (distanceTo(target) > 125) { endCast(); return; }
        leapStart = position();
        leapDestination = target.position();
        leapFlightTicks = 0;
        double ceiling = level().getMaxBuildHeight() - getBbHeight() - 1;
        leapHeight = Math.max(0, Math.min(32, ceiling - Math.max(leapStart.y, leapDestination.y)));
        leapWasNoGravity = isNoGravity();
        setNoGravity(true);
        setOnGround(false);
        setDeltaMovement(Vec3.ZERO);
        hurtMarked = true;
        playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.65F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1.5, 0.2, 1.5, 0);
            ring(server, ParticleTypes.CLOUD, position(), 3, 24, 0.1);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
        }
    }

    private Vec3 leapPosition(int flightTick) {
        double progress = Math.min(1, flightTick / (double) LEAP_FLIGHT_DURATION);
        return leapStart.lerp(leapDestination, progress).add(0, Math.sin(Math.PI * progress) * leapHeight, 0);
    }

    private void tickLeap(ServerLevel server) {
        leapFlightTicks++;
        // Move the server-authoritative body along the arc, using normal collision checks.
        // Keep vanilla travel from applying the same displacement a second time.
        move(MoverType.SELF, leapPosition(leapFlightTicks).subtract(position()));
        setDeltaMovement(Vec3.ZERO);
        hurtMarked = true;
        fallDistance = 0;
        server.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 10, 1.5, 0.3, 1.5, 0.03);
        boolean landed = leapFlightTicks > LEAP_FLIGHT_DURATION / 2 && (onGround() || verticalCollision);
        boolean hitWall = leapFlightTicks > 3 && horizontalCollision;
        if (landed || hitWall || leapFlightTicks >= LEAP_FLIGHT_DURATION) {
            BlockPos center = blockPosition();
            stopLeap();
            level().broadcastEntityEvent(this, (byte) 5);
            for (int step = 1; step <= 4; step++) groundRings(server, Vec3.atBottomCenterOf(center), step, LEAP_RADIUS);
            areaImpact(server, center, LEAP_RADIUS, Config.SAURON.skill("devastating_leap"));
            endCast();
            return;
        }
    }

    private void stopLeap() {
        if (leapStart == null) return;
        setNoGravity(leapWasNoGravity);
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        leapStart = null;
        leapDestination = null;
        hurtMarked = true;
    }

    private void endCast() { entityData.set(CAST, 0); globalCooldown = 30; }

    /**
     * Center of the model's head in world space. The neck pivot sits 23 px in front of and 37 px above the
     * model origin, and the skull extends about 6 px further forward and 4 px up, all at the renderer's 2.5x scale.
     * The neck follows the body yaw; the skull follows the head yaw.
     */
    Vec3 headPosition() {
        double pixel = 2.5 / 16;
        Vec3 neck = Vec3.directionFromRotation(0, yBodyRot).scale(23 * pixel).add(0, 37 * pixel, 0);
        Vec3 skull = Vec3.directionFromRotation(0, yHeadRot).scale(6 * pixel).add(0, 4 * pixel, 0);
        return position().add(neck).add(skull);
    }

    private Vec3 mouth(LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        return position().add(0, 6.5, 0).add(direction.scale(5.5));
    }

    private void flamethrower(ServerLevel server, LivingEntity target) {
        Vec3 origin = mouth(target);
        Vec3 direction = target.getEyePosition().subtract(origin).normalize();
        Vec3 end = origin;
        for (int i = 0; i <= 48; i++) {
            Vec3 point = origin.add(direction.scale(i * 0.5));
            BlockPos pos = BlockPos.containing(point);
            if (!server.hasChunkAt(pos)) break;
            server.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 4, 0.7, 0.7, 0.7, 0.025);
            ignite(server, pos);
            end = point;
            if (server.getBlockState(pos).isSolidRender(server, pos)) break;
        }
        Vec3 segment = end.subtract(origin);
        double lengthSq = segment.lengthSqr();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(2), this::validVictim)) {
            Vec3 center = victim.getBoundingBox().getCenter();
            double t = lengthSq == 0 ? 0 : Math.max(0, Math.min(1, center.subtract(origin).dot(segment) / lengthSq));
            if (center.distanceToSqr(origin.add(segment.scale(t))) <= Math.pow(1.5 + victim.getBbWidth() / 2, 2)) {
                strike(victim, Config.SAURON.skill("flamethrower"));
                victim.igniteForSeconds(8);
                ignite(server, victim.blockPosition());
                ignite(server, victim.blockPosition().below());
            }
        }
    }

    void fireballs(ServerLevel server, LivingEntity target) {
        Vec3 mouth = mouth(target);
        Vec3 forward = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.1) forward = new Vec3(0, 0, 1);
        Vec3 sideways = new Vec3(-forward.z, 0, forward.x);
        for (int i = 0, count = 3 + random.nextInt(3); i < count; i++) {
            // Fan out the spawn positions instead of overlapping all projectile hitboxes.
            Vec3 origin = mouth.add(sideways.scale((i - (count - 1) / 2.0) * FIREBALL_SPACING));
            Vec3 direction = target.getEyePosition().subtract(origin).normalize()
                    .add(random.nextGaussian() * 0.09, random.nextGaussian() * 0.05, random.nextGaussian() * 0.09).normalize();
            LargeFireball fireball = new LargeFireball(server, this, direction, Math.round(Config.number(Config.FIREBALL_POWER)));
            fireball.getPersistentData().putBoolean("SauronSkill", true);
            fireball.setPos(origin);
            server.addFreshEntity(fireball);
        }
        playSound(SoundEvents.GHAST_SHOOT, 3, 0.65F);
    }

    private void quake(ServerLevel server) {
        BlockPos center = quakeCenter == null ? blockPosition() : quakeCenter;
        areaImpact(server, center, QUAKE_RADIUS, Config.SAURON.skill("quake"));
    }

    private void areaImpact(ServerLevel server, BlockPos center, int radius, float damage) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center).inflate(radius), this::validVictim)) {
            if (victim.position().distanceToSqr(Vec3.atCenterOf(center)) <= radius * radius) strike(victim, damage);
        }
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x * x + z * z > radius * radius) continue;
            for (int y = -1; y <= 12; y++) terrainQueue.add(center.offset(x, y, z));
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.getX(), center.getY() + 1, center.getZ(), 40, radius * 0.65, 1, radius * 0.65, 0);
        server.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5, 0.5F);
        unreachableTicks = 0;
    }

    private void thunder(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(20), this::validVictim)) {
            if (distanceToSqr(victim) > 400) continue;
            var lightning = EntityType.LIGHTNING_BOLT.create(server);
            if (lightning != null) {
                lightning.moveTo(victim.position());
                lightning.setVisualOnly(true);
                server.addFreshEntity(lightning);
            }
            strike(victim, Config.SAURON.skill("thunder"));
        }
        playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5, 0.8F);
    }

    private void meteor(ServerLevel server, LivingEntity target) {
        MeteorEntity meteor = UCDM.METEOR.get().create(server);
        if (meteor == null) return;
        double x = target.getX() + (random.nextDouble() - 0.5) * 24;
        double z = target.getZ() + (random.nextDouble() - 0.5) * 24;
        double y = Math.min(server.getMaxBuildHeight() - 3, target.getY() + 40);
        meteor.setPos(x, y, z);
        meteor.setOwner(this);
        meteor.setDeltaMovement(0, -0.6, 0);
        server.addFreshEntity(meteor);
    }

    private boolean validVictim(LivingEntity entity) {
        return BossTargeting.validVictim(this, entity);
    }

    private void strike(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), damage);
    }

    static void ignite(ServerLevel server, BlockPos pos) {
        if (server.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(server, pos, net.minecraft.core.Direction.UP))
            server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
    }

    private void tickGravity(ServerLevel server) {
        var iterator = flights.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Entity entity = server.getEntity(entry.getKey());
            GravityFlight flight = entry.getValue();
            if (!(entity instanceof LivingEntity victim) || !validVictim(victim)) { iterator.remove(); continue; }
            if (--flight.remaining <= 0) { stopFlight(victim); iterator.remove(); continue; }
            Vec3 motion;
            if (flight.pull) {
                Vec3 destination = position().add(flight.start.subtract(position()).multiply(1, 0, 1).normalize().scale(4));
                double distance = victim.position().multiply(1, 0, 1).distanceTo(destination.multiply(1, 0, 1));
                if (distance < 4) { stopFlight(victim); iterator.remove(); continue; }
                double altitude = Math.max(flight.start.y, getY()) + 5;
                motion = new Vec3(0, Math.max(-0.5, Math.min(0.75, altitude - victim.getY())), 0);
                if (victim.getY() >= altitude - 1) motion = motion.add(destination.subtract(victim.position()).multiply(1, 0, 1).normalize().scale(Math.min(2.5, distance)));
                victim.fallDistance = 0;
            } else {
                if (victim.position().distanceToSqr(flight.start) >= 300 * 300) { stopFlight(victim); iterator.remove(); continue; }
                motion = flight.direction.scale(3).add(0, flight.remaining > 85 ? 0.6 : -0.15, 0);
            }
            victim.setDeltaMovement(motion);
            victim.hurtMarked = true;
            server.sendParticles(flight.pull ? BLUE_GRAVITY : RED_GRAVITY, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 4,
                    victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0);
            if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(victim));
        }
    }

    private void stopFlight(LivingEntity victim) {
        victim.setDeltaMovement(0, victim.getDeltaMovement().y, 0);
        victim.hurtMarked = true;
        if (victim instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(victim));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isFrozen() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // the ice protects it
        if (Config.SAURON.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS) || source.getEntity() instanceof MadeInSauronEntity
                || source.getDirectEntity() instanceof MeteorEntity
                || source.getDirectEntity() != null && source.getDirectEntity().getPersistentData().getBoolean("SauronSkill"))) return false;
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        String category = damageCategory(source);
        long now = level().getGameTime();
        if (!Config.SAURON.passive("adaptation")) adaptations.clear();
        Adaptation adaptation = Config.SAURON.passive("adaptation") ? adaptations.computeIfAbsent(category, k -> new Adaptation(now)) : new Adaptation(now);
        if (now - adaptation.started >= 400) { adaptation = new Adaptation(now); adaptations.put(category, adaptation); }
        float reduced = amount * (1 - adaptation.level * 0.25F);
        if (reduced <= 0) return false;
        float before = getHealth();
        boolean hit = super.hurt(source, reduced);
        if (hit) {
            recentDamage += Math.max(0, before - getHealth());
            adaptation.hits++;
            adaptation.level = Math.min(4, adaptation.hits / 3);
            BossTargeting.revealAggressor(this, source);
        }
        return hit;
    }

    private String damageCategory(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return "explosion";
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return "projectile";
        if (source.getEntity() instanceof LivingEntity attacker) return attacker.getMainHandItem().isEmpty() ? "unarmed" : "armed";
        return source.getMsgId();
    }

    @Override protected SoundEvent getAmbientSound() { return isFrozen() ? null : UCDM.SAURON_AMBIENT.get(); }
    @Override public boolean isPushable() { return !isFrozen() && super.isPushable(); }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override public boolean fireImmune() { return Config.SAURON.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.SAURON.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.SAURON.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); if (!isFrozen()) net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "sauron"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuitActivity.clear(); stopLeap(); bossBar.removeAllPlayers(); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns);
        tag.putInt("GlobalCooldown", globalCooldown);
        if (isFrozen()) tag.putBoolean("UcdmFrozen", true);
        if (leapStart != null) {
            CompoundTag leap = new CompoundTag();
            leap.putDouble("StartX", leapStart.x); leap.putDouble("StartY", leapStart.y); leap.putDouble("StartZ", leapStart.z);
            leap.putDouble("TargetX", leapDestination.x); leap.putDouble("TargetY", leapDestination.y); leap.putDouble("TargetZ", leapDestination.z);
            leap.putInt("FlightTicks", leapFlightTicks);
            leap.putDouble("Height", leapHeight);
            leap.putBoolean("WasNoGravity", leapWasNoGravity);
            tag.put("DevastatingLeap", leap);
        }
        CompoundTag savedAdaptations = new CompoundTag();
        adaptations.forEach((category, adaptation) -> {
            CompoundTag value = new CompoundTag();
            value.putInt("Hits", adaptation.hits);
            value.putLong("Remaining", Math.max(0, 400 - (level().getGameTime() - adaptation.started)));
            savedAdaptations.put(category, value);
        });
        tag.put("Adaptations", savedAdaptations);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        entityData.set(FROZEN, tag.getBoolean("UcdmFrozen"));
        if (tag.contains("DevastatingLeap")) {
            CompoundTag leap = tag.getCompound("DevastatingLeap");
            leapStart = new Vec3(leap.getDouble("StartX"), leap.getDouble("StartY"), leap.getDouble("StartZ"));
            leapDestination = new Vec3(leap.getDouble("TargetX"), leap.getDouble("TargetY"), leap.getDouble("TargetZ"));
            leapFlightTicks = Math.max(0, Math.min(LEAP_FLIGHT_DURATION, leap.getInt("FlightTicks")));
            leapHeight = leap.getDouble("Height");
            leapWasNoGravity = leap.getBoolean("WasNoGravity");
            setNoGravity(true);
            entityData.set(CAST, LEAP);
            castTicks = 20 + leapFlightTicks;
        }
        adaptations.clear();
        CompoundTag savedAdaptations = tag.getCompound("Adaptations");
        for (String category : savedAdaptations.getAllKeys()) {
            CompoundTag value = savedAdaptations.getCompound(category);
            long remaining = Math.max(0, Math.min(400, value.getLong("Remaining")));
            if (remaining == 0) continue;
            Adaptation adaptation = new Adaptation(level().getGameTime() - 400 + remaining);
            adaptation.hits = Math.max(0, value.getInt("Hits"));
            adaptation.level = Math.min(4, adaptation.hits / 3);
            adaptations.put(category, adaptation);
        }
    }

    private static class Adaptation {
        final long started;
        int hits, level;
        Adaptation(long started) { this.started = started; }
    }

    private static class GravityFlight {
        final boolean pull;
        final Vec3 start, direction;
        int remaining;
        GravityFlight(boolean pull, Vec3 start, Vec3 direction, int remaining) {
            this.pull = pull; this.start = start; this.direction = direction; this.remaining = remaining;
        }
    }
}
