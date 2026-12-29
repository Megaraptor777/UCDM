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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Electronite, the Elemental Guardian of Thunder. A walking power plant that hunts players (other creatures only when
 * provoked) with lightning poured from its hands, a Storm Arsenal manifested on its own frame (shoulder machine guns,
 * mechanical arms, grenades and bombs, a crown laser, missiles, a taser, a shockwave grenade and a thrown refrigerator),
 * an unstoppable charge and an electromagnetic pulse. The arsenal drains its energy, which it recovers by standing still
 * to recharge; recharging too long overloads it, doubling its damage and stretching its reach by 20%.
 */
public class ElectroniteEntity extends Monster implements Releases.Caster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.ELECTRONITE, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.ELECTRONITE_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> OVERLOADED = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> WEAPON = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ARM_COUNT = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> AIRBORNE = SynchedEntityData.defineId(ElectroniteEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int DISCHARGE = 1, TURRETS = 2, ARMS = 3, ORDNANCE = 4, LASER = 5, MISSILES = 6, TASER = 7, SHOCK = 8, FRIDGE = 9,
            NO_BRAKES = 10, EMP = 11, CHARGE = 12, LEAP = 13, ABILITY_COUNT = 14;
    public static final int HAMMER = 0, SAW = 1, SCYTHE = 2, HARPOON = 3;
    /** Energy each arsenal piece drains (Recharge restores 100). */
    private static final int[] ENERGY_COST = {0, 0, 20, 20, 15, 25, 30, 5, 10, 25, 0, 0, 0, 0};
    static final int LEAP_WINDUP = 12;
    static final int CHARGE_TICKS = 100, OVERCHARGE_TICKS = 170, OVERLOAD_TICKS = 600, EMP_RADIUS = 15, PARALYSIS_TICKS = 80;
    private static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(0.8F, 0.55F, 1F), 2.5F);
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.25F, 0.9F, 1F), 1.5F);

    public final AnimationState leapAirAnimation = new AnimationState(), landAnimation = new AnimationState();
    private int landAnimationTicks, leapDuration;
    private double leapHeight;
    private Vec3 leapStart, leapEnd;
    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(), throwAnimation = new AnimationState(),
            fridgeThrowAnimation = new AnimationState();
    public final AnimationState[] castAnimations = new AnimationState[ABILITY_COUNT];
    /** Client: tick the current skill began, so the attached arsenal can unfold in step with it. */
    public int clientCastStart;
    private int lastClientCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, throwAnimationTicks, fridgeThrowTicks, lastHurtSound = -100, overloadTicks, volleys, nextShot;
    private float energy = 100;
    private boolean overcharging;
    private long nextBreak;
    private Vec3 laserAim, dashDirection, dashStart;
    private final Set<UUID> dashHit = new HashSet<>();
    private final List<UUID> harpooned = new ArrayList<>();
    private UUID heldFridge;

    public ElectroniteEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 2500; Config.initialize(this);
        for (int i = 0; i < ABILITY_COUNT; i++) castAnimations[i] = new AnimationState();
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 7800).add(Attributes.ATTACK_DAMAGE, 650)
                .add(Attributes.ARMOR, 75).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0); builder.define(HUNTING, false); builder.define(OVERLOADED, false);
        builder.define(WEAPON, HAMMER); builder.define(ARM_COUNT, 0); builder.define(AIM, -1); builder.define(AIRBORNE, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isChanneling() { return cast() != 0; }
    public boolean isHunting() { return entityData.get(HUNTING); }
    public boolean isOverloaded() { return entityData.get(OVERLOADED); }
    public int weapon() { return entityData.get(WEAPON); }
    public int armCount() { return entityData.get(ARM_COUNT); }
    public int aimTarget() { return entityData.get(AIM); }
    public boolean isAirborne() { return entityData.get(AIRBORNE); }
    public float energy() { return energy; }
    /** Every skill range grows by 20% while overloaded. */
    double reach(double range) { return range * (isOverloaded() ? 1.2 : 1); }
    /** Solar Panels: under the open daytime sky, without rain, it regenerates twice as fast. */
    public boolean sunlit() {
        return Config.ELECTRONITE.passive("solar_panels") && level().dimensionType().hasSkyLight() && level().isDay()
                && !level().isRainingAt(blockPosition().above((int) getBbHeight())) && level().canSeeSky(BlockPos.containing(getX(), getEyeY() + 1, getZ()));
    }
    private float skill(String name) { return Config.ELECTRONITE.skill(name); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !isChanneling() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.IRON_GOLEM_ATTACK, 3, 0.5F);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    /** His Brutal Discharge, for the echo of light Monochromatic calls. */
    void echoDischarge() { entityData.set(CAST, DISCHARGE); }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 15; }
        else if (event == 5) { throwAnimation.start(tickCount); throwAnimationTicks = 14; }
        else if (event == 6) { fridgeThrowAnimation.start(tickCount); fridgeThrowTicks = 12; }
        else if (event == 7) { landAnimation.start(tickCount); landAnimationTicks = 16; }
        else super.handleEntityEvent(event);
    }

    // --- Positions (blocks, relative to the body) ---
    /** Offsets in blocks, measured on the model drawn at four times its size (1 model pixel = 0.25 block). */
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    Vec3 handPosition(boolean right) { return local(right ? 3.2 : -3.2, 10.7, 6.5); }   // arms thrust forward
    Vec3 chestPosition() { return local(0, 9.75, 3.2); }                                // the round hatch
    Vec3 laserMuzzle() { return local(0, 21.5, 2.75); }                                 // turret on the cone's tip
    Vec3 turretMuzzle(boolean right) { return local(right ? 4 : -4, 12.9, 3.5); }       // guns on the shoulder balls

    @Override public void tick() {
        if (isChanneling()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.ELECTRONITE.regeneration() * (sunlit() ? 2 : 1));
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        if (overloadTicks > 0 && --overloadTicks == 0) entityData.set(OVERLOADED, false);
        LivingEntity target = getTarget(); pursuit.update(this, target);
        entityData.set(HUNTING, target != null); entityData.set(AIM, target == null ? -1 : target.getId());
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isChanneling()) { tickCast(server, target); return; }
        if (target == null || isNoAi()) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() || isChanneling(), tickCount);
        int ability = cast();
        if (ability != lastClientCast) { clientCastStart = tickCount; lastClientCast = ability; }
        if (--fridgeThrowTicks <= 0) fridgeThrowAnimation.stop();
        if (--throwAnimationTicks <= 0) throwAnimation.stop();
        for (int i = 1; i < ABILITY_COUNT; i++) castAnimations[i].animateWhen(ability == i && !(i == FRIDGE && fridgeThrowTicks > 0) && !(i == LEAP && isAirborne()), tickCount);
        leapAirAnimation.animateWhen(isAirborne(), tickCount);
        if (--landAnimationTicks <= 0) landAnimation.stop();
        if (isAirborne()) {   // thrusters under the feet
            for (boolean right : new boolean[]{true, false}) {
                Vec3 foot = local(right ? 1.75 : -1.75, 0.2, 0);
                level().addParticle(ParticleTypes.FLAME, foot.x, foot.y, foot.z, random.nextGaussian() * 0.05, -0.4, random.nextGaussian() * 0.05);
                level().addParticle(ParticleTypes.LARGE_SMOKE, foot.x, foot.y - 0.5, foot.z, 0, -0.15, 0);
            }
        }
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        naturalSparks();
        if (isOverloaded() && tickCount % 2 == 0)   // overloaded: arcs crawling all over the frame
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.8), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.8), 0, 0, 0);
        if (ability == CHARGE) {
            Vec3 core = position().add(0, 5.5, 0), from = core.add(random.nextGaussian() * 3, random.nextGaussian() * 2, random.nextGaussian() * 3);
            Vec3 pull = core.subtract(from).scale(0.12);
            level().addParticle(CYAN, from.x, from.y, from.z, pull.x, pull.y, pull.z);
            if (tickCount - clientCastStart > CHARGE_TICKS) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(1), getY() + random.nextDouble() * getBbHeight(), getRandomZ(1), 0, 0.1, 0);
        }
    }

    /**
     * A machine leaking power: sparks spit from random points of the frame, with an occasional burst from a shoulder or
     * hip joint (and a puff of smoke), more often while the arsenal is out.
     */
    private void naturalSparks() {
        int chance = isChanneling() ? 2 : 4;
        if (random.nextInt(chance) == 0) {
            double angle = random.nextDouble() * Math.PI * 2, radius = getBbWidth() * (0.35 + random.nextDouble() * 0.2);
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX() + Math.cos(angle) * radius, getY() + 3 + random.nextDouble() * (getBbHeight() - 4),
                    getZ() + Math.sin(angle) * radius, Math.cos(angle) * 0.15, 0.05, Math.sin(angle) * 0.15);
        }
        if (random.nextInt(60) == 0) {
            boolean shoulder = random.nextBoolean(), right = random.nextBoolean();
            Vec3 joint = local(right ? 3.25 : -3.25, shoulder ? 10.75 : 3.5, 0);
            for (int i = 0; i < 8; i++)
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, joint.x, joint.y, joint.z, random.nextGaussian() * 0.25, random.nextDouble() * 0.25, random.nextGaussian() * 0.25);
            level().addParticle(ParticleTypes.SMOKE, joint.x, joint.y, joint.z, 0, 0.05, 0);
        }
    }

    // --- Ability selection ---
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if (energy < 25 && ready(CHARGE)) { begin(CHARGE, 300); return; }
        if (distance > 12 && distance <= reach(40) && ready(LEAP) && random.nextFloat() < 0.3) begin(LEAP, 240);
        else if (distance > 14 && distance <= reach(48) && ready(NO_BRAKES) && random.nextFloat() < 0.25) begin(NO_BRAKES, 260);
        else if (distance <= reach(EMP_RADIUS) && ready(EMP) && random.nextFloat() < 0.2) begin(EMP, 500);
        else if (distance <= reach(28) && ready(DISCHARGE) && random.nextFloat() < 0.35) begin(DISCHARGE, 160);
        else if (distance <= reach(18) && affordable(ARMS) && ready(ARMS) && random.nextFloat() < 0.4) beginArms();
        else if (distance <= reach(32) && affordable(TURRETS) && ready(TURRETS) && random.nextFloat() < 0.35) begin(TURRETS, 200);
        else if (distance >= 6 && distance <= reach(40) && affordable(LASER) && ready(LASER) && random.nextFloat() < 0.3) begin(LASER, 260);
        else if (distance >= 8 && distance <= reach(60) && affordable(MISSILES) && ready(MISSILES) && random.nextFloat() < 0.3) begin(MISSILES, 300);
        else if (distance >= 5 && distance <= reach(30) && affordable(ORDNANCE) && ready(ORDNANCE) && random.nextFloat() < 0.35) begin(ORDNANCE, 200);
        else if (distance >= 6 && distance <= reach(30) && affordable(FRIDGE) && ready(FRIDGE) && random.nextFloat() < 0.2) begin(FRIDGE, 400);
        else if (distance <= reach(9) && affordable(SHOCK) && ready(SHOCK) && random.nextFloat() < 0.3) begin(SHOCK, 240);
        else if (distance <= reach(20) && affordable(TASER) && ready(TASER) && random.nextFloat() < 0.3) begin(TASER, 180);
        else if (energy < 60 && ready(CHARGE) && random.nextFloat() < 0.15) begin(CHARGE, 300);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    private boolean affordable(int ability) { return energy >= ENERGY_COST[ability]; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown; volleys = 0;
        energy = Math.max(0, energy - ENERGY_COST[ability]);
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
        switch (ability) {
            case ORDNANCE -> volleys = 3 + random.nextInt(3);
            case MISSILES -> volleys = 2 + random.nextInt(3);
            case CHARGE -> overcharging = Config.ELECTRONITE.passive("overload") && random.nextFloat() < Config.number(Config.ELECTRONITE_OVERLOAD_CHANCE);
            default -> { }
        }
    }
    void beginArms() { beginArms(random.nextInt(4), 1 + random.nextInt(4)); }
    void beginArms(int weapon, int count) { entityData.set(WEAPON, weapon); entityData.set(ARM_COUNT, count); begin(ARMS, 220); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (ability == CHARGE) { tickCharge(server); return; }
        if (ability == NO_BRAKES && dashDirection != null) { tickDash(server, target); return; }
        if (ability == LEAP && leapStart != null) { tickLeap(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (ability != NO_BRAKES) faceTarget(target);
        switch (ability) {
            case DISCHARGE -> { if (castTicks >= 8 && castTicks <= 44 && castTicks % 3 == 2) discharge(server, target); if (castTicks >= 50) endCast(); }
            case TURRETS -> { if (castTicks == 1) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 1); if (castTicks >= 10 && castTicks <= 76 && castTicks % 2 == 0) turretShot(server, target); if (castTicks >= 80) endCast(); }
            case ARMS -> tickArms(server, target);
            case ORDNANCE, SHOCK -> {
                int count = ability == SHOCK ? 1 : volleys, release = 6 + 8;
                for (int i = 0; i < count; i++) {
                    if (castTicks == 6 + i * 14) level().broadcastEntityEvent(this, (byte) 5);
                    if (castTicks == release + i * 14) throwOrdnance(server, target, ability == SHOCK ? ElectroniteOrdnanceEntity.SHOCK : randomCharge());
                }
                if (castTicks >= release + (count - 1) * 14 + 12) endCast();
            }
            case LASER -> tickLaser(server, target);
            case MISSILES -> { if (castTicks == 1) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.9F); for (int i = 0; i < volleys; i++) if (castTicks == 8 + i * 6) launchMissile(server, target, i); if (castTicks >= 8 + volleys * 6 + 10) endCast(); }
            case TASER -> { if (castTicks == 10) taser(server, target); if (castTicks >= 20) endCast(); }
            case FRIDGE -> tickFridge(server, target);
            case NO_BRAKES -> { if (castTicks == 1) roarStart(); if (castTicks >= 10) startDash(target); }
            case LEAP -> {
                if (castTicks == 1) { playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.7F); playSound(UCDM.ELECTRONITE_LEAP.get(), 5, 1); }
                if (castTicks >= LEAP_WINDUP && !startLeap(server, target)) endCast();
            }
            case EMP -> { if (castTicks == 2) playSound(UCDM.ELECTRONITE_EMP_CHARGE.get(), 4, 1); if (castTicks == 25) pulse(server); if (castTicks >= 34) endCast(); }
            default -> endCast();
        }
    }
    void endCast() {
        if (cast() == LASER) stopLaserSound();
        finishDash(); finishLeap(); dropFridge(); harpooned.clear();
        entityData.set(CAST, 0); entityData.set(ARM_COUNT, 0); globalCooldown = 20;
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 64 * 64));
        list.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    private void send(ServerLevel server, CustomPacketPayload payload) { PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192, payload); }
    private void arc(ServerLevel server, int kind, int anchor, Entity target, Vec3 from, Vec3 to, int ticks) {
        send(server, new ElectroniteArcPayload(getId(), kind, anchor, target == null ? -1 : target.getId(), from, to, ticks));
    }
    /** First block hit between two points, or {@code to} when the way is clear. */
    private BlockHitResult clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }
    private static Vec3 chest(LivingEntity victim) { return victim.position().add(0, victim.getBbHeight() * 0.6, 0); }
    /** Sets fire on flammable blocks around a point (the lightning's and laser's ignition). */
    private void igniteAround(ServerLevel server, BlockPos center, int radius) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 1, radius))) {
            BlockState state = server.getBlockState(pos);
            if (state.isAir() || !state.isFlammable(server, pos, Direction.UP)) continue;
            for (Direction side : Direction.values()) {
                BlockPos fire = pos.relative(side);
                if (server.getBlockState(fire).isAir() && BaseFireBlock.canBePlacedAt(server, fire, side.getOpposite()) && !Jets.shelters(server, fire, getEyePosition())) { server.setBlockAndUpdate(fire, BaseFireBlock.getState(server, fire)); break; }
            }
        }
    }

    // --- Brutal Discharge ---
    /** Sith-like lightning from both hands: dark blue (sometimes yellow), ignoring invulnerability frames. */
    void discharge(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, reach(8), 3);
        int index = 0;
        for (LivingEntity victim : victims) {
            boolean right = (castTicks / 3 + index++) % 2 == 0;
            Vec3 from = handPosition(right), aim = chest(victim);
            if (from.distanceToSqr(aim) > Math.pow(reach(32), 2)) continue;
            BlockHitResult block = clip(from, aim);
            boolean clear = block.getType() == HitResult.Type.MISS;
            Vec3 end = clear ? aim : block.getLocation();
            int kind = random.nextFloat() < 0.25 ? ElectroniteArcPayload.LIGHTNING_YELLOW : ElectroniteArcPayload.LIGHTNING_BLUE;
            arc(server, kind, right ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, clear ? victim : null, from, end, 4);
            boolean landed = !clear || EnergyBeams.hit(this, victim, from, skill("brutal_discharge"), 0);
            if (landed && random.nextFloat() < 0.35) igniteAround(server, BlockPos.containing(clear ? victim.position() : end), 1);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 12, 0.3, 0.3, 0.3, 0.3);
        }
        playSound(UCDM.ELECTRONITE_ZAP.get(), 3, 0.85F + random.nextFloat() * 0.3F);
        if (castTicks % 9 == 2) playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.8F);
    }

    // --- Turrets ---
    /** The shoulder machine guns take turns, spreading their fire over up to three targets. */
    void turretShot(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, reach(10), 3);
        LivingEntity victim = victims.get(nextShot++ % victims.size());
        boolean right = nextShot % 2 == 0;
        Vec3 from = turretMuzzle(right), aim = chest(victim).add(random.nextGaussian() * 0.25, random.nextGaussian() * 0.25, random.nextGaussian() * 0.25);
        Vec3 direction = aim.subtract(from).normalize(), far = from.add(direction.scale(reach(40)));
        BlockHitResult block = clip(from, far);
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        LivingEntity hit = firstVictimOnSegment(server, from, end, 0.4);
        if (hit != null) {
            end = chest(hit);
            hit.invulnerableTime = 0; hit.hurt(damageSources().mobAttack(this), skill("turret"));
        } else if (block.getType() != HitResult.Type.MISS)
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, server.getBlockState(block.getBlockPos())), end.x, end.y, end.z, 4, 0.1, 0.1, 0.1, 0.1);
        arc(server, ElectroniteArcPayload.TRACER, right ? ElectroniteArcPayload.RIGHT_TURRET : ElectroniteArcPayload.LEFT_TURRET, null, from, end, 2);
        server.sendParticles(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, 2, 0.05, 0.05, 0.05, 0.01);
        playSound(UCDM.ELECTRONITE_GUN.get(), 2.5F, 0.9F + random.nextFloat() * 0.25F);
    }
    private LivingEntity firstVictimOnSegment(ServerLevel server, Vec3 from, Vec3 to, double inflate) {
        LivingEntity best = null; double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(inflate + 2), e -> BossTargeting.validVictim(this, e))) {
            var clip = candidate.getBoundingBox().inflate(inflate).clip(from, to);
            if (clip.isPresent() && from.distanceToSqr(clip.get()) < bestDistance) { best = candidate; bestDistance = from.distanceToSqr(clip.get()); }
        }
        return best;
    }

    // --- Armed Arms ---
    private void tickArms(ServerLevel server, LivingEntity target) {
        int count = Math.max(1, armCount());
        switch (weapon()) {
            case HAMMER -> { if (castTicks == 18) hammer(server, target, count); }
            case SAW -> { if (castTicks >= 12 && castTicks <= 36 && castTicks % 2 == 0) saws(server); }
            case SCYTHE -> { if (castTicks == 20) scythe(server); }
            case HARPOON -> { if (castTicks == 12) harpoons(server, target, count); if (castTicks > 12) pullHarpooned(server); }
            default -> { }
        }
        if (castTicks == 2) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.8F);
        if (castTicks == 36) playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 0.7F);
        if (castTicks >= 44) endCast();
    }
    /** Hammers: each crushes a victim into the ground. */
    void hammer(ServerLevel server, LivingEntity target, int count) {
        var victims = victimsAround(server, target, reach(6), count);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            Vec3 strike = victim.distanceTo(this) <= reach(20) ? victim.position() : position().add(victim.position().subtract(position()).normalize().scale(reach(13)));
            for (LivingEntity crushed : server.getEntitiesOfClass(LivingEntity.class, new AABB(strike, strike).inflate(reach(4), 3, reach(4)), e -> BossTargeting.validVictim(this, e))) {
                crushed.invulnerableTime = 0;
                if (crushed.hurt(damageSources().mobAttack(this), skill("hammer"))) { crushed.setDeltaMovement(0, -1.5, 0); crushed.hurtMarked = true; }
            }
            BlockState ground = server.getBlockState(BlockPos.containing(strike).below());
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), strike.x, strike.y + 0.2, strike.z, 40, 1.2, 0.2, 1.2, 0.2);
            server.sendParticles(ParticleTypes.EXPLOSION, strike.x, strike.y + 0.5, strike.z, 2, 0.5, 0.2, 0.5, 0);
        }
        playSound(SoundEvents.ANVIL_LAND, 4, 0.5F); playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
    }
    /** Saws: everything close enough is cut on every pass, ignoring invulnerability frames. */
    void saws(ServerLevel server) {
        double radius = reach(13);
        Vec3 center = position().add(0, 8, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius, 9, radius),
                e -> BossTargeting.validVictim(this, e) && e.position().multiply(1, 0, 1).distanceTo(position().multiply(1, 0, 1)) <= radius)) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("saw"));
            server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 6, 0.3, 0.3, 0.3, 0.3);
        }
        if (castTicks % 12 == 0) playSound(UCDM.ELECTRONITE_SAW.get(), 4, 0.9F + random.nextFloat() * 0.2F);
    }
    /** Scythes: one circular reaping cut around Electronite that also carves the blocks in the ring. */
    void scythe(ServerLevel server) {
        double outer = reach(15), inner = 5.5;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(outer, 6, outer),
                e -> BossTargeting.validVictim(this, e) && e.position().multiply(1, 0, 1).distanceTo(position().multiply(1, 0, 1)) <= outer)) {
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("scythe"));
        }
        int floor = Mth.floor(getY() + 0.5);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getX() - outer, floor, getZ() - outer), BlockPos.containing(getX() + outer, floor + 8, getZ() + outer))) {
            double distance = Math.sqrt(Math.pow(pos.getX() + 0.5 - getX(), 2) + Math.pow(pos.getZ() + 0.5 - getZ(), 2));
            if (distance < inner || distance > outer || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (breakable(server, pos, state) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this);
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2 / 24;
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(angle) * outer * 0.7, getY() + 4, getZ() + Math.sin(angle) * outer * 0.7, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5F); playSound(UCDM.ELECTRONITE_SERVO.get(), 4, 1.3F);
    }
    /** Harpoons: pierce up to one victim per arm and reel them in toward Electronite. */
    void harpoons(ServerLevel server, LivingEntity target, int count) {
        for (LivingEntity victim : victimsAround(server, target, reach(10), count)) {
            if (victim.distanceTo(this) > reach(30) || !hasLineOfSight(victim)) continue;
            victim.invulnerableTime = 0; victim.hurt(damageSources().mobAttack(this), skill("harpoon"));
            harpooned.add(victim.getUUID());
            arc(server, ElectroniteArcPayload.HARPOON, ElectroniteArcPayload.ARM_TIP + harpooned.size() - 1, victim, local(0, 9, 2), chest(victim), 32);
        }
        playSound(UCDM.ELECTRONITE_GUN.get(), 4, 0.5F); playSound(SoundEvents.TRIDENT_THROW.value(), 3, 0.6F);
    }
    private void pullHarpooned(ServerLevel server) {
        for (UUID id : harpooned) {
            if (!(server.getEntity(id) instanceof LivingEntity victim) || !victim.isAlive() || victim.distanceTo(this) < getBbWidth() / 2 + 3) continue;
            Vec3 pull = position().add(0, 1, 0).subtract(victim.position()).normalize().scale(1.1).add(0, 0.12, 0);
            victim.setDeltaMovement(pull); victim.hurtMarked = true; victim.fallDistance = 0;
        }
    }

    // --- Grenades, TNT, bombs and the shockwave grenade ---
    private int randomCharge() {
        float roll = random.nextFloat();
        return roll < 0.45 ? ElectroniteOrdnanceEntity.GRENADE : roll < 0.75 ? ElectroniteOrdnanceEntity.TNT : ElectroniteOrdnanceEntity.BOMB;
    }
    void throwOrdnance(ServerLevel server, LivingEntity target, int kind) {
        var charge = UCDM.ELECTRONITE_ORDNANCE.get().create(server); if (charge == null) return;
        Vec3 hand = local(3.5, 13, 1);
        charge.setup(this, kind); charge.moveTo(hand.x, hand.y, hand.z, getYRot(), 0);
        Vec3 landing = target.position().add(target.getDeltaMovement().scale(6)).add(random.nextGaussian() * 0.8, 0, random.nextGaussian() * 0.8);
        charge.launchAt(landing, kind == ElectroniteOrdnanceEntity.TNT || kind == ElectroniteOrdnanceEntity.BOMB ? 0.9 : 1.1);
        server.addFreshEntity(charge);
        playSound(UCDM.ELECTRONITE_THROW.get(), 3, 0.9F + random.nextFloat() * 0.2F);
        if (kind != ElectroniteOrdnanceEntity.GRENADE && kind != ElectroniteOrdnanceEntity.SHOCK) playSound(SoundEvents.TNT_PRIMED, 2, 0.8F);
    }

    // --- Laser ---
    /** A red laser from the crown turret sweeps onto the target, cutting and igniting blocks and ignoring invulnerability frames. */
    private void tickLaser(ServerLevel server, LivingEntity target) {
        Vec3 from = laserMuzzle(), goal = chest(target);
        if (castTicks == 1) playSound(UCDM.ELECTRONITE_SERVO.get(), 3, 1.2F);
        if (castTicks == 10) {
            Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 90).scale(random.nextBoolean() ? 6 : -6);
            laserAim = goal.add(side).add(0, -2, 0); playSound(UCDM.ELECTRONITE_LASER.get(), 4, 1);
        }
        if (castTicks >= 10 && castTicks <= 86 && laserAim != null) {
            Vec3 toGoal = goal.subtract(laserAim);
            laserAim = laserAim.add(toGoal.lengthSqr() < 0.36 ? toGoal : toGoal.normalize().scale(0.6));
            Vec3 far = from.add(laserAim.subtract(from).normalize().scale(reach(48)));
            BlockHitResult block = clip(from, far);
            Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.5), e -> BossTargeting.validVictim(this, e)))
                if (victim.getBoundingBox().inflate(0.3).clip(from, end).isPresent()) EnergyBeams.hit(this, victim, from, skill("laser"), 5);
            if (block.getType() != HitResult.Type.MISS && castTicks % 2 == 0) {
                BlockPos pos = block.getBlockPos(); BlockState state = server.getBlockState(pos);
                if (breakable(server, pos, state) && server.getBlockEntity(pos) == null) server.destroyBlock(pos, false, this);
                BlockPos fire = pos.relative(block.getDirection());
                if (server.getBlockState(fire).isAir() && BaseFireBlock.canBePlacedAt(server, fire, block.getDirection()) && !Jets.shelters(server, fire, from)) server.setBlockAndUpdate(fire, BaseFireBlock.getState(server, fire));
                server.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 2, 0.1, 0.1, 0.1, 0);
            }
            arc(server, ElectroniteArcPayload.LASER, ElectroniteArcPayload.CROWN, null, from, end, 2);
        }
        if (castTicks >= 90) endCast();
    }

    // --- Missiles ---
    void launchMissile(ServerLevel server, LivingEntity target, int index) {
        var missile = UCDM.ELECTRONITE_ORDNANCE.get().create(server); if (missile == null) return;
        Vec3 pod = local(index % 2 == 0 ? 1.25 : -1.25, 13.8, -3.3);
        missile.setup(this, ElectroniteOrdnanceEntity.MISSILE); missile.moveTo(pod.x, pod.y, pod.z, getYRot(), -90);
        missile.launchMissile(new Vec3(random.nextGaussian() * 0.12, 0.9, random.nextGaussian() * 0.12), target);
        server.addFreshEntity(missile);
        server.sendParticles(ParticleTypes.CLOUD, pod.x, pod.y, pod.z, 8, 0.2, 0.2, 0.2, 0.05);
        playSound(UCDM.ELECTRONITE_MISSILE.get(), 4, 0.9F + random.nextFloat() * 0.2F);
    }

    // --- Taser ---
    void taser(ServerLevel server, LivingEntity target) {
        Vec3 from = chestPosition(), aim = chest(target);
        BlockHitResult block = clip(from, aim);
        boolean clear = block.getType() == HitResult.Type.MISS && from.distanceToSqr(aim) <= Math.pow(reach(24), 2);
        arc(server, ElectroniteArcPayload.TASER, ElectroniteArcPayload.CHEST, clear ? target : null, from, clear ? aim : block.getLocation(), 8);
        if (clear) shock(target);
        playSound(UCDM.ELECTRONITE_TASER.get(), 3, 1);
    }
    void shock(LivingEntity target) {
        if (Jets.stopped(target, chestPosition())) return;   // a shield keeps the paralysis off too
        target.invulnerableTime = 0;
        EnergyBeams.hit(this, target, skill("taser"), 0);
        Paralysis.apply(target, PARALYSIS_TICKS);
        target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0), this);
    }

    // --- Refrigerator ---
    private void tickFridge(ServerLevel server, LivingEntity target) {
        if (castTicks == 4) {
            var fridge = UCDM.ELECTRONITE_ORDNANCE.get().create(server);
            if (fridge == null) { endCast(); return; }
            fridge.hold(this); server.addFreshEntity(fridge); heldFridge = fridge.getUUID();
            playSound(SoundEvents.IRON_DOOR_OPEN, 3, 0.5F); playSound(SoundEvents.ANVIL_PLACE, 2, 0.6F);
        }
        if (castTicks == 30) level().broadcastEntityEvent(this, (byte) 6);
        if (castTicks == 37 && heldFridge != null && server.getEntity(heldFridge) instanceof ElectroniteOrdnanceEntity fridge) {
            fridge.launchAt(target.position().add(target.getDeltaMovement().scale(8)), 0.9);
            heldFridge = null; playSound(UCDM.ELECTRONITE_THROW.get(), 4, 0.6F); playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.5F);
        }
        if (castTicks >= 45) endCast();
    }
    private void dropFridge() {
        if (heldFridge != null && level() instanceof ServerLevel server && server.getEntity(heldFridge) instanceof ElectroniteOrdnanceEntity fridge && fridge.isHeld()) fridge.discard();
        heldFridge = null;
    }

    // --- No Brakes ---
    private void roarStart() { playSound(SoundEvents.RAVAGER_ROAR, 4, 0.5F); playSound(UCDM.ELECTRONITE_ENGINE.get(), 5, 1); }
    private void startDash(LivingEntity target) {
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) { endCast(); return; }
        dashDirection = direction.normalize(); dashStart = position(); dashHit.clear(); castTicks = 0;
    }
    /** Runs straight at twice the speed, smashing every block in the way (bedrock excepted) and spitting lightning. */
    private void tickDash(ServerLevel server, LivingEntity target) {
        setYRot((float) Math.toDegrees(Math.atan2(dashDirection.z, dashDirection.x)) - 90); setYBodyRot(getYRot()); setYHeadRot(getYRot());
        AABB ahead = getBoundingBox().move(dashDirection.scale(2)).inflate(0.3, 0, 0.3);
        int floor = Mth.floor(getY() + 0.5), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(ahead.minX, ahead.minY, ahead.minZ), BlockPos.containing(ahead.maxX, ahead.maxY, ahead.maxZ))) {
            if (broken >= 600 || pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (breakable(server, pos, state) && server.destroyBlock(pos, false, this)) broken++;
        }
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.5;
        Vec3 before = position();
        move(MoverType.SELF, dashDirection.scale(speed).add(0, onGround() ? -0.08 : -0.4, 0));
        hurtMarked = true;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), e -> BossTargeting.validVictim(this, e) && !dashHit.contains(e.getUUID()))) {
            dashHit.add(victim.getUUID()); victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("no_brakes"))) { victim.setDeltaMovement(dashDirection.scale(2.5).add(0, 0.8, 0)); victim.hurtMarked = true; }
        }
        if (random.nextInt(6) == 0) {
            var bolt = EntityType.LIGHTNING_BOLT.create(server);
            if (bolt != null) {
                Vec3 spot = position().add(random.nextGaussian() * 4, 0, random.nextGaussian() * 4);
                bolt.moveTo(spot.x, server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(spot.x), Mth.floor(spot.z)), spot.z);
                server.addFreshEntity(bolt);
            }
        }
        BlockState ground = server.getBlockState(blockPosition().below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 10, 1, 0.1, 1, 0.1);
        if (castTicks % 5 == 0) playSound(UCDM.ELECTRONITE_STEP.get(), 5, 1.2F);
        if (castTicks % 50 == 0) playSound(UCDM.ELECTRONITE_ENGINE.get(), 5, 1.15F);
        boolean stuck = position().distanceToSqr(before) < speed * speed * 0.04;
        boolean passed = target == null || !target.isAlive() || target.position().subtract(position()).dot(dashDirection) < -4;
        if (castTicks > 60 || stuck || passed || position().distanceTo(dashStart) > reach(48)) endCast();
    }
    private void finishDash() { dashDirection = null; dashStart = null; dashHit.clear(); }
    /** Everything but bedrock and unbreakable blocks (barriers, portals, command blocks...). */
    static boolean breakable(ServerLevel server, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && state.getFluidState().isEmpty();
    }

    // --- Directed Leap ---
    /**
     * After crouching for 0.6 s, thrusters fire under its feet and Electronite flies in a high arc to land right in front
     * of the target, slamming the ground: everything within 8 blocks of the landing takes the impact and is thrown back.
     */
    private boolean startLeap(ServerLevel server, LivingEntity target) {
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < 1) return false;
        Vec3 direction = toward.normalize(), spot = target.position().subtract(direction.scale(getBbWidth() / 2 + 2));
        Vec3 landing = BossMovement.nearbyLanding(server, this, spot);
        if (landing == null) landing = BossMovement.nearbyLanding(server, this, target.position());
        if (landing == null) return false;
        double distance = landing.subtract(position()).horizontalDistance();
        leapStart = position(); leapEnd = landing; leapDuration = Mth.clamp((int) (distance / 1.1), 16, 40); leapHeight = 6 + distance * 0.3;
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO); entityData.set(AIRBORNE, true); castTicks = 0;
        BlockState ground = server.getBlockState(blockPosition().below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 60, getBbWidth() * 0.5, 0.2, getBbWidth() * 0.5, 0.2);
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1.5, 0.2, 1.5, 0);
        server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 40, 1.5, 0.1, 1.5, 0.15);
        return true;
    }
    private void tickLeap(ServerLevel server) {
        double fraction = Math.min(1, castTicks / (double) leapDuration);
        Vec3 next = leapStart.lerp(leapEnd, fraction).add(0, Math.sin(Math.PI * fraction) * leapHeight, 0);
        Vec3 direction = leapEnd.subtract(leapStart);
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        setPos(next); hurtMarked = true; fallDistance = 0;
        if (fraction >= 1) land(server);
    }
    private void land(ServerLevel server) {
        setPos(leapEnd);
        finishLeap();
        double radius = reach(8);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 2, radius),
                e -> BossTargeting.validVictim(this, e) && e.position().multiply(1, 0, 1).distanceTo(position().multiply(1, 0, 1)) <= radius + getBbWidth() / 2)) {
            victim.invulnerableTime = 0;
            if (victim.hurt(damageSources().mobAttack(this), skill("leap_impact"))) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
                victim.setDeltaMovement(away.scale(1.6).add(0, 0.7, 0)); victim.hurtMarked = true;
            }
        }
        level().broadcastEntityEvent(this, (byte) 7);
        BlockState ground = server.getBlockState(blockPosition().below());
        for (int i = 0; i < 32; i++) {   // a ring of debris rolling out to the impact radius
            double angle = i * Math.PI * 2 / 32;
            double x = getX() + Math.cos(angle) * radius, z = getZ() + Math.sin(angle) * radius;
            if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, getY() + 0.3, z, 6, 0.4, 0.2, 0.4, 0.1);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, getY() + 0.5, z, 2, 0.2, 0.2, 0.2, 0.2);
        }
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        playSound(UCDM.ELECTRONITE_LAND.get(), 5, 1); playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F);
        endCast();
    }
    /** Ends a leap wherever it was interrupted by putting Electronite on its landing spot, never left floating. */
    private void finishLeap() {
        if (leapStart != null) {
            if (leapEnd != null) setPos(leapEnd);
            noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        }
        leapStart = null; leapEnd = null; entityData.set(AIRBORNE, false);
    }

    // --- Electromagnetic Pulse ---
    /** A lilac sphere bursts from the frame and paralyses EVERYTHING within 15 blocks for a few seconds. */
    void pulse(ServerLevel server) {
        double radius = reach(EMP_RADIUS);
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), e -> e != this && e.isAlive() && e.distanceToSqr(center) <= radius * radius))
            Paralysis.apply(victim, PARALYSIS_TICKS);
        send(server, new EnergySpherePayload(center, (float) radius, 0xC88CFF, 16));
        server.sendParticles(LILAC, center.x, center.y, center.z, 200, radius * 0.4, radius * 0.3, radius * 0.4, 0);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 120, radius * 0.4, radius * 0.3, radius * 0.4, 0.5);
        playSound(UCDM.ELECTRONITE_EMP.get(), 5, 1); playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5F);
    }

    // --- Recharge and Overload ---
    private void tickCharge(ServerLevel server) {
        int length = overcharging ? OVERCHARGE_TICKS : CHARGE_TICKS;
        energy = Math.min(100, energy + 100F / CHARGE_TICKS);
        if (castTicks == 1 || castTicks == CHARGE_TICKS + 1) playSound(UCDM.ELECTRONITE_CHARGE.get(), 4, castTicks > CHARGE_TICKS ? 1.5F : 1);
        if (castTicks > CHARGE_TICKS) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.5, getZ(), 6, 1.5, 3, 1.5, 0.3);
        if (castTicks >= length) {
            if (overcharging) overload(server);
            overcharging = false; energy = 100; endCast();
        }
    }
    void overload(ServerLevel server) {
        entityData.set(OVERLOADED, true); overloadTicks = OVERLOAD_TICKS;
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.5, getZ(), 150, 2, 4, 2, 0.8);
        server.sendParticles(ParticleTypes.FLASH, getX(), getY() + getBbHeight() * 0.5, getZ(), 1, 0, 0, 0, 0);
        playSound(UCDM.ELECTRONITE_OVERLOAD.get(), 5, 1); playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5, 0.6F);
    }
    /** Overloaded, everything Electronite deals hits twice as hard. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ElectroniteEntity electronite && electronite != event.getEntity() && electronite.isOverloaded())
            event.setAmount(event.getAmount() * 2);
    }

    // --- Reaching the target ---
    /** When walls stand between it and the target, Electronite simply tears through them (never bedrock). */
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 15;
        AABB cut = getBoundingBox().expandTowards(direction.scale(2.5)).inflate(0.4, 0, 0.4);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 320) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { level().broadcastEntityEvent(this, (byte) 4); playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 3, 0.5F); }
    }

    // --- Damage and passives ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (Config.ELECTRONITE.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.LIGHTNING_BOLT) || source.getEntity() instanceof ElectroniteEntity
                || source.getDirectEntity() instanceof ElectroniteOrdnanceEntity)) return false;
        if (Config.ELECTRONITE.passive("beam_absorption") && EnergyBeams.isBeam(source)) {
            if (!level().isClientSide) {
                heal(damage);
                ((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.5, getZ(), 10, 1, 2, 1, 0.2);
            }
            return false;
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public void thunderHit(ServerLevel level, LightningBolt bolt) { }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.ELECTRONITE_STEP.get(), 2.5F, 0.85F + random.nextFloat() * 0.2F); }
    /** Cuts the laser hum short when the beam stops before the sound ends. */
    private void stopLaserSound() {
        if (!(level() instanceof ServerLevel server)) return;
        var packet = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(UCDM.ELECTRONITE_LASER.getId(), getSoundSource());
        for (var player : server.players()) if (player.distanceToSqr(this) <= 64 * 64) player.connection.send(packet);
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.ELECTRONITE.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.ELECTRONITE.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.ELECTRONITE_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected float getSoundVolume() { return 3F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.ELECTRONITE_HURT.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "electronite"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) { if (cast() == LASER) stopLaserSound(); dropFridge(); finishLeap(); } bossBar.removeAllPlayers(); super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putFloat("Energy", energy); tag.putInt("OverloadTicks", overloadTicks);
        if (leapEnd != null) { tag.putDouble("LeapSafeX", leapEnd.x); tag.putDouble("LeapSafeY", leapEnd.y); tag.putDouble("LeapSafeZ", leapEnd.z); }   // saved mid-air: land on reload
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.contains("Energy")) energy = tag.getFloat("Energy");
        overloadTicks = tag.getInt("OverloadTicks"); entityData.set(OVERLOADED, overloadTicks > 0);
        if (tag.contains("LeapSafeX")) { setPos(tag.getDouble("LeapSafeX"), tag.getDouble("LeapSafeY"), tag.getDouble("LeapSafeZ")); setNoGravity(false); noPhysics = false; }
    }
    // Test hooks.
    void setEnergy(float value) { energy = value; }
    void forceOverload(boolean overloaded) { entityData.set(OVERLOADED, overloaded); overloadTicks = overloaded ? OVERLOAD_TICKS : 0; }
}
