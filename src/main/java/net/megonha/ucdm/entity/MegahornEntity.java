package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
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
 * Megahorn, King Lurker's soldier: a hulking violet rhinoceros beetle that walks on two legs and flies on hard wing cases.
 * It switches between walking and a faster flight in battle, fires its fists as missiles that burst on contact, blows
 * a cloud of poison from the spike on its nose and dodges one attack in five, to the side or straight up. It tears
 * through anything but bedrock to reach its prey.
 * Four or five threatened Gigahorns can also fuse into one for half a minute (see GigahornEntity): such a Megahorn
 * breaks no blocks, and splits back into the swarm when its time runs out.
 */
public class MegahornEntity extends Monster {
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DODGE = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.INT);
    public static final int MISSILE_RIGHT = 1, MISSILE_LEFT = 2, MISSILE_BOTH = 3, POISON = 4;
    public static final int DODGE_LEFT = 1, DODGE_RIGHT = 2, DODGE_UP = 3;
    public static final int MISSILE_FIRE = 9, MISSILE_CAST = 18, POISON_FIRE = 10, POISON_CAST = 22, CLOUD_TICKS = 60, DODGE_TICKS = 10;
    static final double REACH = 2, FLIGHT_SPEED = 0.55, CLOUD_RADIUS = 4, DODGE_CHANCE = 0.2;
    /** Model pixels to blocks: the model is drawn at 40% of its size. */
    static final double PX = 0.4 / 16;
    static final DustParticleOptions TOXIC = new DustParticleOptions(new Vector3f(0.55F, 0.95F, 0.2F), 1.8F);
    static final net.minecraft.core.particles.ColorParticleOption CLOUD_EFFECT = net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF87A363);

    public final AnimationState attackAnimation = new AnimationState(), castAnimation = new AnimationState(), dodgeAnimation = new AnimationState();
    /** Client: the cast and dodge being animated; eased weight of the flying pose. */
    public int shownCast, shownDodge;
    public float flyBlend, flyBlendO;
    private int castTicks, missileCooldown = 40, poisonCooldown = 60, meleeCooldown, meleeAnimationTicks, modeTicks, stuckTicks, dodgeTicks, dodgeCooldown, cloudTicks;
    private long nextBreak;
    /** Fused from Gigahorns: ticks left before it splits apart (0: a true Megahorn), and how many it splits into. */
    private int fusionTicks, fusedCount;
    private Vec3 dodgeVelocity = Vec3.ZERO, cloudCenter;

    public MegahornEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 40; modeTicks = 120 + random.nextInt(120); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240).add(Attributes.ATTACK_DAMAGE, 50).add(Attributes.ARMOR, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE)
                .add(Attributes.FLYING_SPEED, FLIGHT_SPEED).add(Attributes.STEP_HEIGHT, 1.5).add(Attributes.ENTITY_INTERACTION_RANGE, REACH);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(FLYING, false); builder.define(CAST, 0); builder.define(DODGE, 0);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !isFlying() && cast() == 0 && dodgeKind() == 0 && !guarding) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target); }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    public boolean isFlying() { return entityData.get(FLYING); }
    public int cast() { return entityData.get(CAST); }
    public int dodgeKind() { return entityData.get(DODGE); }
    public int castTicks() { return castTicks; }
    boolean withinReach(LivingEntity target) { return getBoundingBox().inflate(REACH).intersects(target.getBoundingBox()); }
    /** Whether this creature may be hit by its skills: never its own side (its master King Lurker and his other servants). */
    boolean foe(LivingEntity victim) { return BossTargeting.validVictim(this, victim) && !DryoskelRules.allied(this, victim); }

    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !foe(victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.RAVAGER_ATTACK, 1.4F, 0.8F);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 14; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    /** A fist thrust forward at shoulder height, where a missile leaves. */
    Vec3 fist(boolean right) { return local(right ? 21 * PX : -21 * PX, 92 * PX, 70 * PX); }
    /** The spike on its nose. */
    Vec3 nose() { return local(0, 100 * PX, 30 * PX); }

    // --- Main loop ---
    @Override public void tick() {
        if (cast() != 0 || dodgeTicks > 0) getNavigation().stop();
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) return;
        if (fusionTicks > 0 && --fusionTicks == 0) { GigahornEntity.split(server(), this, fusedCount); discard(); return; }
        ServerLevel server = (ServerLevel) level();
        if (dodgeCooldown > 0) dodgeCooldown--;
        if (missileCooldown > 0) missileCooldown--;
        if (poisonCooldown > 0) poisonCooldown--;
        if (meleeCooldown > 0) meleeCooldown--;
        tickDodge();
        tickCloud(server);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !foe(target))) { setTarget(null); target = null; }
        if (tickGuard(server, target)) {   // from its post it only throws its fists
            if (cast() != 0) tickCast(server, target);
            else if (!incoming && target != null && !isNoAi() && missileCooldown == 0 && tickCount % 10 == 0 && distanceTo(target) <= 32 && hasLineOfSight(target) && random.nextFloat() < 0.4F) begin(random.nextBoolean() ? MISSILE_RIGHT : MISSILE_LEFT);
            return;
        }
        tickMode(target);
        if (cast() != 0) { tickCast(server, target); return; }
        if (isFlying()) fly(target);
        if (target == null || isNoAi() || dodgeTicks > 0) return;
        if (!isFused()) breakthrough(server, target);
        if (tickCount % 10 != 0) return;
        double distance = distanceTo(target);
        if (poisonCooldown == 0 && distance <= CLOUD_RADIUS + 1 && random.nextFloat() < 0.5F) begin(POISON);
        else if (missileCooldown == 0 && distance >= 4 && distance <= 32 && hasLineOfSight(target) && random.nextFloat() < 0.4F)
            begin(random.nextFloat() < 0.4F ? MISSILE_BOTH : random.nextBoolean() ? MISSILE_RIGHT : MISSILE_LEFT);
    }
    private void clientTick() {
        if (cast() != 0 && (cast() != shownCast || !castAnimation.isStarted())) { shownCast = cast(); castAnimation.start(tickCount); }
        if (cast() == 0 && castAnimation.isStarted()) castAnimation.stop();
        if (dodgeKind() != 0 && dodgeKind() != shownDodge) { shownDodge = dodgeKind(); dodgeAnimation.start(tickCount); }
        if (dodgeKind() == 0) shownDodge = 0;
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        flyBlendO = flyBlend;
        flyBlend = Mth.approach(flyBlend, isFlying() ? 1 : 0, 0.15F);
        if (cast() == POISON && castTicks() < POISON_FIRE && random.nextInt(2) == 0) {
            Vec3 tip = nose();
            level().addParticle(TOXIC, tip.x, tip.y, tip.z, 0, 0.02, 0);
        }
    }
    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide && cast() != 0) castTicks++;
        if (level().isClientSide && cast() == 0) castTicks = 0;
    }

    // --- Guarding the king ---
    /** How far from him their posts are, and how close to him a foe has to come for them to leave their posts. */
    static final double POST = 9.5, ALARM = 17;
    private java.util.UUID king;
    private int post, posts, incomingTicks;
    private boolean incoming, guarding;
    /** Flies in with the others and stands guard around him, {@code post} of {@code posts}. */
    void guard(KingLurkerEntity king, int post, int posts) { this.king = king.getUUID(); this.post = post; this.posts = posts; incoming = guarding = true; setFlying(true); setDeltaMovement(Vec3.ZERO); }
    boolean arriving() { return incoming; }
    /** Whether it is keeping to its post (or flying to it), so nothing but a foe near the king may draw it away. */
    boolean onGuard() { return guarding; }
    /** Returns whether it keeps to its post this tick; it fights as usual once a foe is near the king or has struck it. */
    private boolean tickGuard(ServerLevel server, LivingEntity target) {
        guarding = false;
        if (king == null || isNoAi()) return false;
        if (!(server.getEntity(king) instanceof KingLurkerEntity lord) || !lord.isAlive()) { king = null; incoming = false; noPhysics = false; return false; }
        double angle = Math.PI * 2 * post / posts;
        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle)), at = lord.position().add(out.scale(POST));
        if (incoming) {
            guarding = true; noPhysics = true;
            Vec3 way = at.add(0, 0.4, 0).subtract(position()); double far = way.length(), flat = way.horizontalDistance();
            if (flat > 9) way = way.add(0, 5.5, 0);   // it keeps its height until it is over him, and only then comes down
            if (tickCount % 20 == 0) playSound(UCDM.MEGAHORN_BUZZ.get(), 2, 0.95F);
            setDeltaMovement(getDeltaMovement().scale(0.6).add(way.normalize().scale(Math.min(0.75, 0.12 + far * 0.1) * 0.4)));
            face(way, 25);
            if (far < 1.2 || ++incomingTicks > 100) { incoming = false; noPhysics = false; setPos(BossMovement.beside(server, this, position())); setFlying(false); playSound(SoundEvents.IRON_GOLEM_STEP, 2, 0.6F); }
            return true;
        }
        if (target != null && (target.distanceToSqr(lord) < ALARM * ALARM || getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 100) || distanceToSqr(lord) > 48 * 48) return false;
        guarding = true;
        if (isFlying() && onGround()) setFlying(false);
        Vec3 way = at.subtract(position());
        if (way.horizontalDistance() > 2) {
            if (isFlying()) { setDeltaMovement(getDeltaMovement().scale(0.7).add(way.normalize().scale(FLIGHT_SPEED * 0.3))); face(way, 20); }
            else { if (tickCount % 10 == 0 && !getNavigation().moveTo(at.x, at.y, at.z, 1) || Math.abs(way.y) > 4) setFlying(true); }
        } else {
            getNavigation().stop(); face(target != null ? target.position().subtract(position()) : out, 12);
            if (isFlying()) setFlying(false);
        }
        return true;
    }
    private void face(Vec3 way, float step) {
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, step)); setYBodyRot(getYRot()); setYHeadRot(getYRot());
    }

    // --- Walking and flying ---
    /**
     * It takes to the air every so often, and always when its prey is out of reach on foot (high above, or stuck behind
     * a path it cannot find); it lands again after a while.
     */
    private void tickMode(LivingEntity target) {
        if (isNoAi()) return;
        boolean unreachable = target != null && (target.getY() - getY() > 3 || !onGround() && !isFlying() && fallDistance > 3);
        if (!isFlying() && target != null && getNavigation().isDone() && !withinReach(target)) stuckTicks++; else stuckTicks = 0;
        if (--modeTicks <= 0 || !isFlying() && (unreachable || stuckTicks > 40)) {
            setFlying(!isFlying() || unreachable);
            modeTicks = isFlying() ? 140 + random.nextInt(140) : 160 + random.nextInt(160);
            stuckTicks = 0;
        }
    }
    void setFlying(boolean flying) {
        if (flying == isFlying()) return;
        entityData.set(FLYING, flying); setNoGravity(flying); fallDistance = 0;
        if (flying) { setDeltaMovement(getDeltaMovement().add(0, 0.5, 0)); playSound(UCDM.MEGAHORN_BUZZ.get(), 1.5F, 1); getNavigation().stop(); }
    }
    /** Flight: straight at its prey, faster than it walks, hovering a little above it and striking when close. */
    private void fly(LivingEntity target) {
        if (tickCount % 20 == 0) playSound(UCDM.MEGAHORN_BUZZ.get(), 1.2F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 goal = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : position().add(0, Math.sin(tickCount * 0.05) * 0.3, 0);
        if (target != null && !withinReach(target)) goal = goal.add(0, 0.6, 0);
        Vec3 toward = goal.subtract(position().add(0, getBbHeight() * 0.4, 0));
        double speed = target == null ? 0.08 : FLIGHT_SPEED;
        Vec3 wanted = toward.lengthSqr() > 0.25 ? toward.normalize().scale(Math.min(speed, toward.length() * 0.4)) : Vec3.ZERO;
        if (dodgeTicks == 0) setDeltaMovement(getDeltaMovement().scale(0.7).add(wanted.scale(0.3)));
        if (target != null) {
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(toward.z, toward.x)) - 90);
            setYRot(Mth.approachDegrees(getYRot(), yaw, 20)); setYBodyRot(getYRot()); setYHeadRot(getYRot());
            if (withinReach(target) && meleeCooldown == 0 && cast() == 0) { meleeCooldown = 20; swing(net.minecraft.world.InteractionHand.MAIN_HAND); doHurtTarget(target); }
        }
    }

    // --- Skills ---
    void begin(int skill) {
        entityData.set(CAST, skill); castTicks = 0;
        if (skill == POISON) poisonCooldown = 160; else missileCooldown = 70;
        if (!isFlying()) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        if (isFlying()) setDeltaMovement(getDeltaMovement().scale(0.6)); else setDeltaMovement(0, getDeltaMovement().y, 0);
        if (target != null) faceTarget(target);
        int skill = cast();
        if (skill == POISON) {
            if (castTicks == 4) playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.6F, 0.5F);
            if (castTicks == POISON_FIRE) poisonCloud(server);
            if (castTicks >= POISON_CAST) entityData.set(CAST, 0);
            return;
        }
        if (castTicks == MISSILE_FIRE && target != null) {
            if (skill != MISSILE_LEFT) fire(server, true, target);
            if (skill != MISSILE_RIGHT) fire(server, false, target);
        }
        if (castTicks >= MISSILE_CAST) entityData.set(CAST, 0);
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    /** Fist Missile: the fist detaches on a jet of flame and flies at the prey, bursting on contact. */
    MegahornMissileEntity fire(ServerLevel server, boolean right, LivingEntity target) {
        Vec3 from = fist(right), aim = target.position().add(0, target.getBbHeight() * 0.5, 0);
        MegahornMissileEntity missile = new MegahornMissileEntity(UCDM.MEGAHORN_MISSILE.get(), server);
        missile.setOwner(this);
        missile.moveTo(from.x, from.y, from.z, getYRot(), 0);
        missile.launch(aim.subtract(from), target);
        server.addFreshEntity(missile);
        playSound(UCDM.MEGAHORN_MISSILE_LAUNCH.get(), 1.8F, 0.9F + random.nextFloat() * 0.2F);
        server.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 8, 0.1, 0.1, 0.1, 0.05);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 4, 0.1, 0.1, 0.1, 0.02);
        return missile;
    }
    /** Poison Cloud: a gust of green poison from the nose spike, lingering 3 s and poisoning every foe within 4 blocks. */
    void poisonCloud(ServerLevel server) {
        cloudCenter = position().add(0, getBbHeight() * 0.5, 0); cloudTicks = CLOUD_TICKS;
        Vec3 tip = nose(), ahead = Vec3.directionFromRotation(0, yBodyRot);
        for (int i = 0; i < 40; i++) {
            Vec3 v = ahead.scale(0.25 + random.nextDouble() * 0.3).add(random.nextGaussian() * 0.15, random.nextGaussian() * 0.1, random.nextGaussian() * 0.15);
            server.sendParticles(TOXIC, tip.x, tip.y, tip.z, 0, v.x, v.y, v.z, 1);
        }
        playSound(UCDM.MEGAHORN_SPRAY.get(), 1.8F, 1);
        poisonAround(server);
    }
    private void tickCloud(ServerLevel server) {
        if (cloudTicks <= 0 || cloudCenter == null) return;
        cloudTicks--;
        if (cloudTicks % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * CLOUD_RADIUS;
                server.sendParticles(i % 3 == 0 ? CLOUD_EFFECT : TOXIC, cloudCenter.x + Math.cos(a) * r, cloudCenter.y - 0.8 + random.nextDouble() * 1.6,
                        cloudCenter.z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0);
            }
        }
        if (cloudTicks % 10 == 0) poisonAround(server);
        if (cloudTicks == 0) cloudCenter = null;
    }
    private void poisonAround(ServerLevel server) {
        if (cloudCenter == null) return;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(cloudCenter, cloudCenter).inflate(CLOUD_RADIUS),
                e -> e != this && e.isAlive() && foe(e) && e.distanceToSqr(cloudCenter) <= CLOUD_RADIUS * CLOUD_RADIUS + e.getBbHeight()))
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this);
    }
    public boolean cloudActive() { return cloudTicks > 0; }

    // --- Dodge ---
    void dodge() {
        if (level().isClientSide || dodgeCooldown > 0 || !isAlive()) return;
        Vec3 left = Vec3.directionFromRotation(0, yBodyRot - 90);
        List<Integer> options = new ArrayList<>(List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_UP));
        java.util.Collections.shuffle(options, new java.util.Random(random.nextLong()));
        for (int kind : options) {
            Vec3 direction = kind == DODGE_LEFT ? left : kind == DODGE_RIGHT ? left.scale(-1) : new Vec3(0, 1, 0);
            if (!level().noCollision(this, getBoundingBox().move(direction.scale(2)).deflate(0.01))) continue;
            entityData.set(DODGE, kind); dodgeTicks = DODGE_TICKS; dodgeCooldown = DODGE_TICKS + 4;
            dodgeVelocity = kind == DODGE_UP ? new Vec3(0, 0.75, 0) : direction.scale(0.6);
            if (kind == DODGE_UP) setNoGravity(true);
            playSound(UCDM.MEGAHORN_BUZZ.get(), 1.4F, 1.3F);
            return;
        }
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        double fade = dodgeTicks / (double) DODGE_TICKS;
        if (dodgeKind() == DODGE_UP) setDeltaMovement(getDeltaMovement().x * 0.6, dodgeVelocity.y * fade, getDeltaMovement().z * 0.6);
        else setDeltaMovement(dodgeVelocity.x * (0.4 + fade), getDeltaMovement().y, dodgeVelocity.z * (0.4 + fade));
        hurtMarked = true;
        if (--dodgeTicks == 0) { if (dodgeKind() == DODGE_UP && !isFlying()) setNoGravity(false); entityData.set(DODGE, 0); fallDistance = 0; }
    }
    public boolean isDodging() { return dodgeTicks > 0; }

    // --- Breaking through to the target ---
    /** On foot it cuts a level tunnel toward its prey; in flight it bores straight at it, up or down. */
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().add(0, target.getBbHeight() / 2, 0).subtract(position().add(0, getBbHeight() / 2, 0));
        if (!isFlying()) direction = direction.multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(0.8));
        boolean open = server.clip(new ClipContext(getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
        if (server.noCollision(this, ahead.deflate(0.00001)) && (open || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 20;
        AABB cut = getBoundingBox().expandTowards(direction.scale(1.2)).inflate(0.2, 0, 0.2);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001) - (isFlying() && target.getY() < getY() ? 1 : 0), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 12) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, true, this)) broken++;
        }
        if (broken > 0) level().broadcastEntityEvent(this, (byte) 4);
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity();
        if (attacker == this || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)) return false;   // its own missiles' blasts too
        if (attacker != null && !level().isClientSide && random.nextDouble() < DODGE_CHANCE) { dodge(); return false; }   // one attack in five misses
        return super.hurt(source, damage);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { if (!isFlying()) super.checkFallDamage(y, onGround, state, pos); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    /** A spider's hiss and a ravager's grunt, twisted together into something that is neither. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.MEGAHORN_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.MEGAHORN_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.MEGAHORN_HURT.get(); }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected float getSoundVolume() { return 1.4F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.4F, 1.3F); }
    /** Becomes a Megahorn fused from {@code count} Gigahorns, for {@code ticks}. */
    public void fuseFrom(int count, int ticks) { fusedCount = count; fusionTicks = ticks; }
    public boolean isFused() { return fusionTicks > 0; }
    public int fusionTicks() { return fusionTicks; }
    public int fusedCount() { return fusedCount; }
    private ServerLevel server() { return (ServerLevel) level(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putBoolean("Flying", isFlying());
        if (isFused()) { tag.putInt("UcdmFusionTicks", fusionTicks); tag.putInt("UcdmFusedCount", fusedCount); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); setFlying(tag.getBoolean("Flying"));
        fusionTicks = tag.getInt("UcdmFusionTicks"); fusedCount = tag.getInt("UcdmFusedCount");
    }
}
