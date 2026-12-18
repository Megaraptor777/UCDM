package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Scathrax, the Demon of Black Blood (Pentagon Demon). A gaunt vampire whose black blood answers its will: spikes
 * bursting from floors, walls and ceilings, twin jets from its palms, pools it dives into and climbs out of anywhere
 * around its prey, blood slashes, a crown of spears (sometimes fused into one great homing spear) and tentacles that
 * seize from the surrounding pools. It regenerates fastest of the five Pentagon Demons, every victim it kills becomes
 * a pool of black blood it drains to heal, and every wound it deals binds the victim's regeneration to it.
 */
public class ScathraxEntity extends Monster implements BloodCaster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.SCATHRAX, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.SCATHRAX_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(ScathraxEntity.class, EntityDataSerializers.INT);
    public static final int SPIKES = 1, JET = 2, PORTAL = 3, SLASH = 4, SPEARS = 5, TENTACLES = 6, ABILITY_COUNT = 7;
    static final int BOND_TICKS = 200, PORTAL_SINK = 14, PORTAL_RISE = 14, EMERGE_TICKS = 60;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.06F), 1.8F);
    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState();
    public final AnimationState[] castAnimations = new AnimationState[ABILITY_COUNT];
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, spearCount;
    private long nextBreak;
    private boolean merging;
    private final List<UUID> spears = new ArrayList<>();
    private UUID greatSpear;
    private Vec3 portalStart, portalExit;
    private boolean portalAerial, cautious;
    private UUID portalTarget;
    private int emergeTicks;
    private Vec3 emergeSurface;

    public ScathraxEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setPersistenceRequired(); xpReward = 900; Config.initialize(this);
        for (int i = 0; i < ABILITY_COUNT; i++) castAnimations[i] = new AnimationState();
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1100).add(Attributes.ATTACK_DAMAGE, 85)
                .add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0 && !cautious) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }
    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }

    /** Summoning: start buried under the blood pool and climb out of it over three seconds, already hunting the killer. */
    public void beginEmergence(LivingEntity victim) {
        emergeSurface = position(); emergeTicks = EMERGE_TICKS;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(emergeSurface.add(0, -getBbHeight() - 1, 0));
        entityData.set(CAST, PORTAL);   // plays the portal's burst-out pose while it rises
        getPersistentData().putUUID("UcdmRevealedAggressor", victim.getUUID()); setTarget(victim);
    }
    private void tickEmergence(ServerLevel server) {
        getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        double depth = (getBbHeight() + 1) * --emergeTicks / EMERGE_TICKS;
        setPos(emergeSurface.add(0, -depth, 0)); hurtMarked = true;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, emergeSurface.x, emergeSurface.y + 0.3, emergeSurface.z, 25, 3, 0.3, 3, 0.05);
        server.sendParticles(BLOOD, emergeSurface.x, emergeSurface.y + 0.5, emergeSurface.z, 8, 2.5, 0.5, 2.5, 0);
        if (emergeTicks % 12 == 0) playSound(UCDM.SCATHRAX_PORTAL.get(), 4, 0.6F + random.nextFloat() * 0.2F);
        if (emergeTicks == 0) {
            setPos(emergeSurface); emergeSurface = null; noPhysics = false; setNoGravity(false); entityData.set(CAST, 0); globalCooldown = 20;
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 3, getZ(), 120, 1.5, 2.5, 1.5, 0.3);
            playSound(UCDM.SCATHRAX_HURT.get(), 4, 0.5F);
        }
    }
    public boolean isEmerging() { return emergeTicks > 0; }
    private float skill(String name) { return Config.SCATHRAX.skill(name); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    /** Every wound Scathrax deals binds the victim's regeneration to it (Contamination). */
    @Override public boolean harm(LivingEntity victim, float damage) {
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage);
        if (hit && Config.SCATHRAX.passive("contamination")) RegenerativeBondEffect.apply(victim, this, BOND_TICKS);
        if (hit && level() instanceof ServerLevel server)
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        return hit;
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(UCDM.SCATHRAX_SLASH.get(), 2, 1.2F);
        return harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 16; } else super.handleEntityEvent(event);
    }

    // --- Positions (blocks; the model is drawn at 1.5x) ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    Vec3 palm(boolean right) { return local(right ? 0.7 : -0.7, 4.1, 2.1); }
    Vec3 chest() { return local(0, 3.9, 0.3); }

    @Override public void tick() {
        if (isCasting()) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); if (portalStart == null) setDeltaMovement(0, getDeltaMovement().y, 0); }
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (emergeTicks > 0) { tickEmergence(server); return; }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(Config.SCATHRAX.regeneration());
        if (tickCount % 10 == 0) absorbPools(server);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        cautious = target != null && outmatched(target);
        if (target == null || isNoAi()) return;
        if (cautious) keepDistance(target); else breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    private void clientTick() {
        int ability = cast();
        idleAnimation.animateWhen(!walkAnimation.isMoving() && ability == 0, tickCount);
        for (int i = 1; i < ABILITY_COUNT; i++) castAnimations[i].animateWhen(ability == i, tickCount);
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        // Black blood forever seeping from its body and dripping from its claws and cape.
        if (random.nextInt(2) == 0) level().addParticle(BloodPoolEntity.BLACK_BLOOD, getRandomX(0.6), getY() + 1 + random.nextDouble() * (getBbHeight() - 1.5), getRandomZ(0.6), 0, -0.05, 0);
        if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, getRandomX(0.9), getY() + 0.5 + random.nextDouble() * 3, getRandomZ(0.9), 0, 0, 0);
        if (random.nextInt(6) == 0) level().addParticle(BLOOD, getRandomX(0.5), getY() + 3.5 + random.nextDouble() * 1.5, getRandomZ(0.5), 0, -0.02, 0);
    }

    /**
     * An opponent with more health or more base damage than Scathrax is fought from a distance: it backs away when
     * approached, circles at range, closes in only when the prey gets too far, and leans on its ranged skills.
     */
    boolean outmatched(LivingEntity target) {
        var damage = target.getAttribute(Attributes.ATTACK_DAMAGE);
        return target.getMaxHealth() > getMaxHealth() || damage != null && damage.getValue() > getAttributeValue(Attributes.ATTACK_DAMAGE);
    }
    public boolean isCautious() { return cautious; }
    private void keepDistance(LivingEntity target) {
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % 10 != 0) return;
        double distance = distanceTo(target);
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
        Vec3 goal;
        if (distance < 11) goal = position().add(away.scale(9));                                     // back off
        else if (distance > 20) goal = target.position().add(away.scale(15));                        // don't lose it
        else goal = target.position().add(away.yRot((random.nextBoolean() ? 1 : -1) * 0.6F).scale(14));   // circle at range
        getNavigation().moveTo(goal.x, goal.y, goal.z, 1.15);
    }

    // --- Ability selection ---
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target);
        if (cautious) {   // keep it at arm's length: escape through a pool when cornered, otherwise strike from afar
            if (distance < 7 && ready(PORTAL) && random.nextFloat() < 0.6) begin(PORTAL, 200);
            else if (distance <= 24 && visible && ready(JET) && random.nextFloat() < 0.45) begin(JET, 220);
            else if (distance >= 6 && distance <= 40 && ready(SPEARS) && random.nextFloat() < 0.45) begin(SPEARS, 240);
            else if (distance <= 22 && ready(SPIKES) && random.nextFloat() < 0.45) begin(SPIKES, 180);
            else if (distance <= 22 && ready(TENTACLES) && random.nextFloat() < 0.4) begin(TENTACLES, 260);
            else if (distance <= 6 && ready(SLASH) && random.nextFloat() < 0.4) begin(SLASH, 140);
            return;
        }
        if ((distance > 18 || !visible) && ready(PORTAL) && random.nextFloat() < 0.45) begin(PORTAL, 240);
        else if (distance <= 14 && ready(SLASH) && random.nextFloat() < 0.4) begin(SLASH, 140);
        else if (distance <= 24 && visible && ready(JET) && random.nextFloat() < 0.35) begin(JET, 220);
        else if (distance <= 20 && ready(SPIKES) && random.nextFloat() < 0.35) begin(SPIKES, 180);
        else if (distance <= 20 && ready(TENTACLES) && random.nextFloat() < 0.3) begin(TENTACLES, 260);
        else if (distance >= 6 && distance <= 40 && ready(SPEARS) && random.nextFloat() < 0.35) begin(SPEARS, 240);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown; merging = false;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (ability == PORTAL && portalStart != null) {
            // Underground its eyes are inside the ground, so the targeting loses sight of the prey: use the one it dived for.
            LivingEntity prey = portalTarget != null && server.getEntity(portalTarget) instanceof LivingEntity remembered && remembered.isAlive() ? remembered : target;
            tickPortal(server, prey); return;
        }
        if (ability == SPEARS && (merging || greatSpear != null)) { tickSpears(server, target); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (ability) {
            case SPIKES -> {
                if (castTicks < 15) { gather(server, palm(true)); gather(server, palm(false)); }
                if (castTicks == 15) spikes(server, target);
                if (castTicks >= 40) endCast();
            }
            case JET -> {
                if (castTicks < 15) { gather(server, palm(true)); gather(server, palm(false)); }
                if (castTicks == 15) playSound(UCDM.SCATHRAX_JET.get(), 3, 1);
                if (castTicks >= 15 && castTicks <= 65) jets(server, target);
                if (castTicks >= 70) endCast();
            }
            case PORTAL -> { if (castTicks == 1) openPortal(server); }
            case SLASH -> {
                if (castTicks == 8) slash(server, target, false, 1);
                if (castTicks == 16) slash(server, target, false, -1);
                if (castTicks == 24) { slash(server, target, true, 0); slash(server, target, false, 0); }
                if (castTicks >= 32) endCast();
            }
            case SPEARS -> tickSpears(server, target);
            case TENTACLES -> {
                if (castTicks < 10) gather(server, chest());
                if (castTicks == 10) tentacles(server, target);
                if (castTicks >= 40) endCast();
            }
            default -> endCast();
        }
    }
    void endCast() {
        finishPortal(); dropSpears();
        entityData.set(CAST, 0); globalCooldown = 20;
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 48 * 48));
        list.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    /** Black blood spiralling into a point (the palms or the chest) while a skill charges. */
    private void gather(ServerLevel server, Vec3 at) {
        for (int i = 0; i < 3; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = at.add(dir.scale(1.6)), v = dir.scale(-0.25);
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
        }
        server.sendParticles(BLOOD, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
    }
    private BloodPoolEntity pool(ServerLevel server, Vec3 at, Direction normal, float radius, int life, boolean absorbable) {
        var pool = UCDM.BLOOD_POOL.get().create(server); if (pool == null) return null;
        pool.setup(normal, radius, life, absorbable, this); pool.moveTo(at.x, at.y, at.z); server.addFreshEntity(pool); return pool;
    }
    /** A floor, ceiling or wall surface near {@code around}: its position just off the surface and its outward normal. */
    private record Surface(Vec3 at, Direction normal) { }
    private Surface surfaceNear(ServerLevel server, LivingEntity victim, boolean anyOrientation) {
        Vec3 center = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        List<Surface> options = new ArrayList<>();
        Vec3 floor = BossMovement.nearbyLanding(server, victim, victim.position().add(random.nextGaussian() * 1.2, 0, random.nextGaussian() * 1.2));
        options.add(new Surface(floor != null ? floor.add(0, 0.05, 0) : victim.position().add(0, 0.05, 0), Direction.UP));
        if (anyOrientation) {
            for (Direction direction : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                Vec3 probe = center.add(Vec3.atLowerCornerOf(direction.getNormal()).scale(8));
                BlockHitResult hit = server.clip(new ClipContext(center, probe, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, victim));
                if (hit.getType() == HitResult.Type.BLOCK) options.add(new Surface(hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.05)), hit.getDirection()));
            }
        }
        return options.get(random.nextInt(options.size()));
    }

    // --- Black Blood Spikes ---
    void spikes(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8, 4);
        int count = 4 + random.nextInt(6);
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            Surface surface = surfaceNear(server, victim, true);
            // Aim the spike at the victim: from the floor it erupts straight up; from walls and ceilings, straight out.
            var spike = UCDM.BLOOD_SPIKE.get().create(server); if (spike == null) continue;
            Vec3 at = surface.normal == Direction.UP ? new Vec3(victim.getX() + random.nextGaussian() * (i < victims.size() ? 0.2 : 1.6), surface.at.y, victim.getZ() + random.nextGaussian() * (i < victims.size() ? 0.2 : 1.6)) : surface.at;
            spike.setup(this, surface.normal, i * 2, skill("blood_spikes"));
            spike.moveTo(at.x, at.y, at.z);
            server.addFreshEntity(spike);
            pool(server, at, surface.normal, 1.1F, 50 + i * 2, false);
        }
        playSound(UCDM.SCATHRAX_SPIKE.get(), 3, 0.9F);
    }

    // --- Black Blood Jets ---
    void jets(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 2);
        for (int hand = 0; hand < 2; hand++) {
            LivingEntity victim = victims.get(Math.min(hand, victims.size() - 1));
            Vec3 from = palm(hand == 0), aim = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
            BlockHitResult block = server.clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean clear = block.getType() == HitResult.Type.MISS && from.distanceToSqr(aim) <= 32 * 32;
            Vec3 end = clear ? aim : block.getLocation();
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.BLOOD_JET,
                    hand == 0 ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, clear ? victim.getId() : -1, from, end, 3));
            if (clear) { victim.invulnerableTime = 0; harm(victim, skill("blood_jet")); }
            if (castTicks % 2 == 0) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, end.x, end.y, end.z, 6, 0.3, 0.3, 0.3, 0.15);
        }
    }

    // --- Black Blood Portal ---
    private void openPortal(ServerLevel server) {
        portalStart = position(); portalExit = null;
        portalTarget = getTarget() == null ? null : getTarget().getUUID();
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        pool(server, position().add(0, 0.05, 0), Direction.UP, 2.3F, PORTAL_SINK + 16, false);
        playSound(UCDM.SCATHRAX_PORTAL.get(), 3, 0.9F);
    }
    private void tickPortal(ServerLevel server, LivingEntity target) {
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        double depth = getBbHeight() + 0.5;
        if (castTicks <= PORTAL_SINK) {
            setPos(portalStart.add(0, -depth * castTicks / PORTAL_SINK, 0));
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, portalStart.x, portalStart.y + 0.2, portalStart.z, 8, 1, 0.1, 1, 0.05);
            return;
        }
        if (portalExit == null) {
            if (!choosePortalExit(server, target)) { setPos(portalStart.add(0, -depth, 0)); portalExit = portalStart; portalAerial = false; }
            pool(server, portalAerial ? portalExit.add(0, getBbHeight() + 0.05, 0) : portalExit.add(0, 0.05, 0), portalAerial ? Direction.DOWN : Direction.UP, 2.3F, PORTAL_RISE + 20, false);
            playSound(UCDM.SCATHRAX_PORTAL.get(), 3, 1.1F);
        }
        int rise = castTicks - PORTAL_SINK;
        double fraction = Math.min(1, rise / (double) PORTAL_RISE);
        // From the ground it climbs out of the pool; from a pool opened in the air above its prey, it drops out of it.
        setPos(portalAerial ? portalExit.add(0, getBbHeight() * (1 - fraction), 0) : portalExit.add(0, -depth * (1 - fraction), 0));
        Vec3 mouth = portalAerial ? portalExit.add(0, getBbHeight(), 0) : portalExit;
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, mouth.x, mouth.y + 0.2, mouth.z, 8, 1, 0.1, 1, 0.05);
        if (rise >= PORTAL_RISE) {
            finishPortal();
            if (target != null && target.isAlive()) setTarget(target);
            if (target != null && target.isAlive() && withinReach(target)) { faceTarget(target); doHurtTarget(target); }
            entityData.set(CAST, 0); globalCooldown = 15;
        }
    }
    /** Behind, beside, in front of, right under or above the target: anywhere a pool can open. */
    private boolean choosePortalExit(ServerLevel server, LivingEntity target) {
        if (target == null || !target.isAlive()) return false;
        Vec3 look = target.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        // Fighting cautiously it surfaces well away from its prey; otherwise right at its back, sides or feet.
        double range = cautious ? 13 : 4;
        Vec3[] offsets = cautious ? new Vec3[]{look.scale(-range), side.scale(range), side.scale(-range), look.scale(range)}
                : new Vec3[]{look.scale(-range), side.scale(range), side.scale(-range), look.scale(range), look.scale(1.5)};
        if (!cautious && random.nextFloat() < 0.25) {   // above: a pool opens in the air and Scathrax drops out of it onto its prey
            Vec3 air = target.position().add(0, 6, 0);
            AABB body = getDimensions(getPose()).makeBoundingBox(air);
            if (server.noCollision(this, body)) { portalExit = air; portalAerial = true; return true; }
        }
        int first = random.nextInt(offsets.length);
        for (int attempt = 0; attempt < offsets.length; attempt++) {   // every side in turn, so a blocked one never strands it at the start
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(offsets[(first + attempt) % offsets.length]));
            if (landing != null && landing.distanceToSqr(portalStart) > 9) { portalExit = landing; portalAerial = false; return true; }
        }
        return false;
    }
    private void finishPortal() {
        if (portalStart == null) return;
        Vec3 safe = portalExit != null && castTicks > PORTAL_SINK ? portalExit : portalStart;
        setPos(safe); noPhysics = false; setNoGravity(false); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        portalStart = null; portalExit = null; portalAerial = false; portalTarget = null;
    }

    // --- Black Blood Slashes ---
    void slash(ServerLevel server, LivingEntity target, boolean vertical, int sideOffset) {
        Vec3 origin = chest(), direction = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x).normalize();
        origin = origin.add(sideways.scale(sideOffset * 0.8));
        double length = 15, halfWidth = 2.2;
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 128, new SlashVisualPayload(origin, direction, (float) length, (float) halfWidth, vertical, false, SlashVisualPayload.BLOOD));
        Vec3 up = direction.cross(sideways).normalize(), blade = vertical ? up : sideways, normal = vertical ? sideways : up;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(halfWidth + 1), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction), across = Math.abs(offset.dot(blade)), thick = Math.abs(offset.dot(normal));
            if (forward >= 0 && forward <= length && across <= halfWidth + victim.getBbWidth() / 2 && thick <= 1.5 + victim.getBbHeight() / 2) {
                victim.invulnerableTime = 0; harm(victim, skill("blood_slash"));
            }
        }
        int cut = 0;   // like Zasworder's cuts, the blade carves a thin slice through the terrain
        for (double d = 1; d <= length && cut < 60; d += 0.6)
            for (double a = -halfWidth; a <= halfWidth && cut < 60; a += 0.6) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(d)).add(blade.scale(a)));
                if (!server.hasChunkAt(pos) || pos.getY() < Mth.floor(getY())) continue;
                BlockState state = server.getBlockState(pos);
                if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) cut++;
            }
        playSound(UCDM.SCATHRAX_SLASH.get(), 3, 0.9F + random.nextFloat() * 0.2F);
    }

    // --- Black Blood Spears ---
    private void tickSpears(ServerLevel server, LivingEntity target) {
        if (castTicks == 5) {
            spearCount = 3 + random.nextInt(3);
            for (int i = 0; i < spearCount; i++) {
                var spear = UCDM.BLOOD_SPEAR.get().create(server); if (spear == null) continue;
                spear.setup(this, skill("blood_spear"), false); spear.orbit(this, i * Math.PI * 2 / spearCount);
                server.addFreshEntity(spear); spears.add(spear.getUUID());
            }
            server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 4.2, getZ(), 40, 2, 0.5, 2, 0.1);
            playSound(UCDM.SCATHRAX_SPEAR.get(), 2.5F, 0.7F);
        }
        if (castTicks == 30) merging = spears.size() >= 3 && random.nextFloat() < 0.3F;
        Vec3 crown = position().add(0, getBbHeight() + 1.5, 0);
        if (merging) {   // the spears converge above its head and fuse into one great homing spear
            if (castTicks <= 42) {
                for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear) { spear.hold(); spear.moveHeld(spear.position().lerp(crown, 0.3)); }
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, crown.x, crown.y, crown.z, 6, 0.4, 0.4, 0.4, 0.05);
            }
            if (castTicks == 42) {
                dropSpears();
                var great = UCDM.BLOOD_SPEAR.get().create(server);
                if (great != null) {
                    great.setup(this, skill("great_spear"), true); great.hold(); great.moveTo(crown.x, crown.y, crown.z);
                    server.addFreshEntity(great); greatSpear = great.getUUID();
                }
                server.sendParticles(ParticleTypes.FLASH, crown.x, crown.y, crown.z, 1, 0, 0, 0, 0);
                playSound(UCDM.SCATHRAX_SPEAR.get(), 4, 0.4F);
                merging = false;
            }
            return;
        }
        if (greatSpear != null) {
            if (server.getEntity(greatSpear) instanceof BloodSpearEntity great && target != null) {
                great.moveHeld(crown);
                if (castTicks == 50) { great.launch(target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(crown), target); greatSpear = null; playSound(UCDM.SCATHRAX_SPEAR.get(), 4, 0.6F); }
            } else greatSpear = null;
            return;
        }
        if (target == null || !target.isAlive()) { endCast(); return; }
        if (castTicks >= 30 && (castTicks - 30) % 5 == 0 && !spears.isEmpty()) {
            UUID id = spears.remove(0);
            if (server.getEntity(id) instanceof BloodSpearEntity spear) {
                spear.launch(target.position().add(target.getDeltaMovement().scale(4)).add(0, target.getBbHeight() * 0.5, 0).subtract(spear.position()), target);
                playSound(UCDM.SCATHRAX_SPEAR.get(), 2, 1.1F);
            }
        }
        if (castTicks >= 30 && spears.isEmpty() && greatSpear == null && castTicks >= 36) endCast();
    }
    private void dropSpears() {
        if (level() instanceof ServerLevel server) for (UUID id : spears) if (server.getEntity(id) instanceof BloodSpearEntity spear && spear.state() != BloodSpearEntity.FLYING) spear.discard();
        spears.clear();
        if (greatSpear != null && level() instanceof ServerLevel server && server.getEntity(greatSpear) instanceof BloodSpearEntity great && great.state() != BloodSpearEntity.FLYING) great.discard();
        greatSpear = null;
    }

    // --- Black Blood Tentacles ---
    void tentacles(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 8, 3);
        int count = Math.max(victims.size(), 2 + random.nextInt(3));
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            Surface surface = surfaceNear(server, victim, true);
            var tentacle = UCDM.BLOOD_TENTACLE.get().create(server); if (tentacle == null) continue;
            Vec3 at = surface.normal == Direction.UP ? surface.at.add(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5) : surface.at;
            tentacle.setup(this, victim, surface.normal, skill("tentacle_grab"));
            tentacle.moveTo(at.x, at.y, at.z); server.addFreshEntity(tentacle);
            pool(server, at, surface.normal, 1.3F, BloodTentacleEntity.LATCH + BloodTentacleEntity.HOLD + 10, false);
        }
        playSound(UCDM.SCATHRAX_TENTACLE.get(), 3, 0.7F);
    }

    // --- Black Blood Absorption ---
    /** Victims' pools within 24 blocks are drained: their blood streams into Scathrax and heals it. */
    private void absorbPools(ServerLevel server) {
        if (!Config.SCATHRAX.passive("black_blood_absorption")) return;
        Vec3 into = chest();
        for (BloodPoolEntity pool : server.getEntitiesOfClass(BloodPoolEntity.class, getBoundingBox().inflate(24), p -> p.absorbable() && p.distanceToSqr(this) <= 24 * 24)) {
            heal(skill("pool_absorption") / 2);
            for (int i = 0; i < 6; i++) {
                Vec3 from = pool.position().add(random.nextGaussian() * pool.radius() * 0.4, 0.2, random.nextGaussian() * pool.radius() * 0.4);
                Vec3 v = into.subtract(from).scale(0.08);
                server.sendParticles(BloodPoolEntity.BLACK_BLOOD, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
            }
            pool.shrink(0.85F);
        }
    }
    /** Every victim Scathrax kills melts into an absorbable pool of black blood. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ScathraxEntity scathrax) || !(event.getEntity().level() instanceof ServerLevel server)) return;
        LivingEntity victim = event.getEntity();
        if (victim instanceof ScathraxEntity) return;
        var pool = UCDM.BLOOD_POOL.get().create(server); if (pool == null) return;
        Vec3 at = BossMovement.nearbyLanding(server, victim, victim.position());
        at = at == null ? victim.position() : at;
        pool.setup(Direction.UP, Math.max(1F, victim.getBbWidth() * 0.9F + 0.6F), 1200, true, scathrax);
        pool.moveTo(at.x, at.y + 0.05, at.z); server.addFreshEntity(pool);
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(), 40, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.1);
    }

    // --- Reaching the target ---
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 15;
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 40) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { level().broadcastEntityEvent(this, (byte) 4); server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0.1); }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if ((emergeTicks > 0 || portalStart != null && castTicks <= PORTAL_SINK + PORTAL_RISE) && !source.is(DamageTypes.GENERIC_KILL)) return false;   // inside the pool
        if (Config.SCATHRAX.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.CACTUS) || source.getEntity() instanceof ScathraxEntity || source.getDirectEntity() instanceof BloodSpearEntity)) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.SCATHRAX.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.SCATHRAX.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.SCATHRAX_AMBIENT.get(); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected float getSoundVolume() { return 2.2F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SCATHRAX_HURT.get(); }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 25) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "scathrax"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); if (reason.shouldDestroy()) { finishPortal(); dropSpears(); } bossBar.removeAllPlayers(); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (emergeSurface != null) { tag.putInt("EmergeTicks", emergeTicks); tag.putDouble("EmergeX", emergeSurface.x); tag.putDouble("EmergeY", emergeSurface.y); tag.putDouble("EmergeZ", emergeSurface.z); }
        if (portalStart != null) {   // saved inside a portal: come back out on solid ground
            Vec3 safe = portalExit != null && castTicks > PORTAL_SINK && !portalAerial ? portalExit : portalStart;
            tag.putDouble("PortalSafeX", safe.x); tag.putDouble("PortalSafeY", safe.y); tag.putDouble("PortalSafeZ", safe.z);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.contains("EmergeX")) {   // saved mid-emergence: finish climbing out of the pool
            emergeTicks = tag.getInt("EmergeTicks"); emergeSurface = new Vec3(tag.getDouble("EmergeX"), tag.getDouble("EmergeY"), tag.getDouble("EmergeZ"));
            if (emergeTicks > 0) { noPhysics = true; setNoGravity(true); } else { setPos(emergeSurface); emergeSurface = null; }
        }
        if (tag.contains("PortalSafeX")) { setPos(tag.getDouble("PortalSafeX"), tag.getDouble("PortalSafeY"), tag.getDouble("PortalSafeZ")); setNoGravity(false); noPhysics = false; }
    }
}
