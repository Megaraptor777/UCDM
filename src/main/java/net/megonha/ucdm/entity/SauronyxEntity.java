package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Vector3f;

/**
 * Sauronyx: a green theropod of jungles and plains with neon spines, out at night and alone, with the animations of its own model
 * (Recursos/sauronyx); in the deserts, its place is taken by the {@link RustedEntity}. It roars as it sees its prey, and its spines light up
 * from its neck to its tail; bites the instant its jaws shut, with thermojurassic venom; swipes twice with its claws at who stands at its
 * chest and once with its tail at who is behind it; its throat swells and it spits neon ({@link NeonSpitEntity}), which stays on the ground
 * for some seconds; and it lowers its head and runs through whoever is in front, and through any wall of weak blocks
 * ({@link WallBreaking#weak}), leaving a hole as big as itself. Its head, neck, trunk and tail can be hit; its spines cannot.
 */
public class SauronyxEntity extends Monster {
    public static final int VENOM_TICKS = 140, MAX_BLOCKS = 128;
    /** Of the damage of its bite: each claw, its tail and what it spits. */
    public static final float CLAW = 0.5F, TAIL = 0.6F, SPITTLE = 0.5F;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 6, BITE_HIT = 9, BITE_TICKS = 19;
    /** Ticks. The claws: the right one, the left one, it is over. */
    public static final int CLAW_RIGHT = 7, CLAW_LEFT = 14, CLAW_TICKS = 23;
    /** Ticks. Its throat fills up, the neon comes out, it is over; and how long until the next one. */
    public static final int SPIT_HIT = 18, SPIT_TICKS = 32, SPIT_COOLDOWN = 130;
    /** Ticks. The tail sweeps from the one to the other, and it is over; and how long until the next one. */
    public static final int TAIL_FROM = 9, TAIL_TO = 15, TAIL_TICKS = 25, TAIL_COOLDOWN = 60;
    /** Ticks. Its roar at the sight of prey, and how long until the next one. */
    public static final int ROAR_TICKS = 48, ROAR_COOLDOWN = 600;
    /** Ticks. It lowers its head, runs for so long at the most, throws its head up; and how long until it does it again, in the open and against a wall. */
    public static final int BRACE_TICKS = 18, RAM_TICKS = 40, BUTT_TICKS = 14, RAM_COOLDOWN = 160, WALL_COOLDOWN = 30;
    /** From how near and from how far it rams in the open, in blocks; how fast, in blocks a tick; how much it turns, in degrees a tick. */
    public static final double RAM_NEAR = 7, RAM_FAR = 18, RAM_SPEED = 0.62, RAM_TURN = 2;
    public static final double SPIT_NEAR = 7, SPIT_FAR = 24;
    /** Ticks: its chest hits the ground, it falls on its side, its eyes shut, and it is gone. */
    public static final int CHEST = 23, FALLS = 36, SHUT = 40, DEATH_TICKS = 58;
    /** How much it turns as it hunts, in degrees a tick. */
    private static final float TURN = 16;
    /** Half as wide as it is, as tall as it is with its head up, and how far ahead of its feet its lowered head goes. */
    static final double HALF = 2.3, TALL = 7.9, HEAD = 7.6;
    /** Where its jaws shut, from its feet: ahead, the nearest, the farthest and up; and how low and how high; and how near a thing must be to be bitten. */
    static final double BITE_NEAR = 3.86, BITE_FAR = 7.12, BITE_UP = 5.07, BITE_LOW = 1.4, BITE_HIGH = 10.9, JAWS = 1.25;
    /** What it is doing. */
    public static final int NONE = 0, BITE = 1, CLAWS = 2, SPIT = 3, ROAR = 4, TAIL_R = 5, TAIL_L = 6, BRACE = 7, RAM = 8, BUTT = 9;
    private static final int[] LENGTHS = {0, BITE_TICKS, CLAW_TICKS, SPIT_TICKS, ROAR_TICKS, TAIL_TICKS, TAIL_TICKS, BRACE_TICKS, 0, BUTT_TICKS};
    private static final String[] CLIPS = {null, null, "claws", "spit", "roar", "tail_r", "tail_l", "brace", "ram", "butt"};
    private static final ModelPaths PATHS = new ModelPaths("sauronyx");
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as it begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(SauronyxEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SauronyxEntity.class, EntityDataSerializers.INT);

    private static final String[] PART_AT = {"cabeca", "boca", "papo", "pescoco", "cauda2", "cauda3", "cauda4"};
    private final BodyPart[] parts = {new BodyPart(this, 2.2F, 2.4F), new BodyPart(this, 1.5F, 1.5F), new BodyPart(this, 1.5F, 1.9F), new BodyPart(this, 1.9F, 2.2F),
            new BodyPart(this, 1.8F, 1.9F), new BodyPart(this, 1.7F, 1.5F), new BodyPart(this, 1.5F, 1.2F)};

    private int actionTicks, spitCooldown = 60, tailCooldown, roarCooldown, ramCooldown = 60, wallCooldown, strikeCooldown;
    private float lockedYaw;
    private boolean alert, wasRusted;
    /** Whom this ram, or this sweep of its tail, has already hit. */
    private final Set<LivingEntity> struck = new HashSet<>();

    public SauronyxEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); xpReward = 20;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.ATTACK_DAMAGE, 25).add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(BITE_AIM, new Vector3f()).define(ACTION, NONE); }
    /** Whether it is the brown one, with orange neon. */
    public boolean rusted() { return false; }
    /** Its neon, as drops of it. */
    public static DustParticleOptions drops(boolean rusted, float size) { return new DustParticleOptions(rusted ? new Vector3f(1F, 0.42F, 0.06F) : new Vector3f(0.45F, 1F, 0.08F), size); }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** Whether all of its body is at it; it bites and swipes as it walks. */
    public static boolean whole(int action) { return action >= SPIT; }
    public static int length(int action) { return LENGTHS[action]; }
    public static String clip(int action) { return CLIPS[action]; }
    private static boolean spared(LivingEntity e) { return e instanceof SauronyxEntity || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, SauronyxEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the fight ---
    class FightGoal extends Goal {
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return action() != NONE || getTarget() != null && getTarget().isAlive() && !spared(getTarget()); }
        @Override public void start() { setAggressive(getTarget() != null); }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { halt(); return; }
            setAggressive(true); getLookControl().setLookAt(target, 30, 30);
            if (whole(action()) || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide, distance = distanceTo(target) / size;
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE, firm = onGround() || isInWater();
            if (free && firm && tailCooldown <= 0) for (LivingEntity behind : new LivingEntity[]{target, getLastHurtByMob()}) if (behind != null && behind.isAlive() && !spared(behind) && behind(behind)) { act(local(behind.position()).x < 0 ? TAIL_R : TAIL_L); return; }
            if (free && onGround() && wallCooldown <= 0 && horizontalCollision && far > 2.5 && EventHooks.canEntityGrief(level(), SauronyxEntity.this)) {
                face(to, 30);
                if (!wallAhead().isEmpty()) { act(BRACE); return; }
            }
            if (free && sees && onGround() && spitCooldown <= 0 && distance >= SPIT_NEAR && distance * size <= SPIT_FAR && off(to) < 50 && random.nextInt(6) == 0) { act(SPIT); return; }
            if (free && sees && onGround() && ramCooldown <= 0 && distance >= RAM_NEAR && distance <= RAM_FAR && off(to) < 30 && Math.abs(to.y) < 1.5 && random.nextInt(8) == 0 && CloseIn.straight(SauronyxEntity.this, target)) { act(BRACE); return; }
            if (far > (free ? 3.9 : 4.6)) close(target, free ? 1.25 : 0.75); else { halt(); face(to, 12); }
            if (!free || strikeCooldown > 0 || !sees || !firm) return;
            boolean claws = at.z - wide < 4.7 && at.z > 1.2 && at.y < 4 && at.y > -1.2 && Math.abs(at.x) - wide < 1.8, bites = at.z - wide < BITE_FAR + 0.8 && at.z > 1.8 && at.y > -1.5 && at.y < BITE_HIGH + 1 && Math.abs(at.x) - wide < 1.3;
            if (claws && (!bites || random.nextInt(5) < 2)) act(CLAWS); else if (bites) act(BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(SauronyxEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); return; }
            if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed); else getNavigation().setSpeedModifier(speed);
            if (getNavigation().isDone()) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);   // no way round: into whatever stands in between
        }
    }
    /** Whether its tail reaches it, and its head does not. */
    private boolean behind(LivingEntity e) { Vec3 at = local(e.position()); double wide = e.getBbWidth() / 2 / size(); return at.z < -1.5 && at.z + wide > -6.5 && Math.abs(at.x) - wide < 3.6 && at.y < 3 && at.y > -2; }

    private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    /** How many degrees it is from facing that way; and turns its whole body so, at most so many. */
    private float off(Vec3 to) { return Mth.degreesDifferenceAbs(yBodyRot, yaw(to)); }
    private void face(Vec3 to, float most) { yBodyRot = Mth.approachDegrees(yBodyRot, yaw(to), most); setYRot(yBodyRot); lockedYaw = yBodyRot; }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    /** Its bite, or its claws, are on their way: it no longer turns after its prey. */
    private boolean locked() { return action() == BITE && ticks() > BITE_LOCK && ticks() <= BITE_HIT + 2 || action() == CLAWS && ticks() > CLAW_RIGHT - 3 && ticks() <= CLAW_LEFT + 1; }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        switch (action) {
            case BITE -> { aimBite(getTarget()); playSound(UCDM.SAURONYX_OPEN.get(), 1, pitch()); }
            case SPIT -> { halt(); playSound(UCDM.SAURONYX_GULP.get(), 2, pitch()); }
            case ROAR -> { halt(); roarCooldown = ROAR_COOLDOWN; }
            case TAIL_R, TAIL_L -> { halt(); struck.clear(); }
            case BRACE -> { halt(); playSound(UCDM.SAURONYX_BRACE.get(), 2, pitch()); }
            case RAM -> { struck.clear(); playSound(UCDM.SAURONYX_RAM.get(), 2, pitch()); }
            default -> { }
        }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (spitCooldown > 0) spitCooldown--;
        if (tailCooldown > 0) tailCooldown--;
        if (roarCooldown > 0) roarCooldown--;
        if (ramCooldown > 0) ramCooldown--;
        if (wallCooldown > 0) wallCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        LivingEntity target = getTarget();
        if (target == null) alert = false;
        else if (!alert && action() == NONE && onGround() && getSensing().hasLineOfSight(target)) {
            alert = true;
            if (roarCooldown <= 0 && distanceTo(target) > 9 * size()) act(ROAR);
        }
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        Vec3 to = target == null || !target.isAlive() ? null : target.position().subtract(position());
        switch (action) {
            case BITE -> {
                if (to != null && actionTicks <= BITE_LOCK) { face(to, 12); aimBite(target); }
                if (actionTicks == BITE_HIT) snap(server);
                if (actionTicks >= BITE_TICKS) { strikeCooldown = 4; act(NONE); }
            }
            case CLAWS -> {
                if (to != null && actionTicks <= CLAW_RIGHT - 3) face(to, 12);
                if (actionTicks == CLAW_RIGHT || actionTicks == CLAW_LEFT) {
                    playSound(UCDM.SAURONYX_CLAW.get(), 1.2F, pitch());
                    for (LivingEntity victim : within(server, 1.3, point(actionTicks == CLAW_RIGHT ? "mao_d" : "mao_e"), new Vec3(0, 1.4, 3.7))) strike(victim, CLAW, false);
                }
                if (actionTicks >= CLAW_TICKS) { strikeCooldown = 4; act(NONE); }
            }
            case SPIT -> {
                if (to != null && actionTicks < SPIT_HIT) face(to, 8);
                if (actionTicks == SPIT_HIT) spit(target);
                if (actionTicks >= SPIT_TICKS) { spitCooldown = SPIT_COOLDOWN + random.nextInt(60); act(NONE); }
            }
            case ROAR -> {
                if (to != null && actionTicks < 10) face(to, 10);
                if (actionTicks == 9) playSound(UCDM.SAURONYX_ROAR.get(), 3.5F, pitch());
                if (actionTicks >= ROAR_TICKS) act(NONE);
            }
            case TAIL_R, TAIL_L -> {
                if (actionTicks == TAIL_FROM) playSound(UCDM.SAURONYX_TAIL.get(), 1.6F, pitch());
                if (actionTicks >= TAIL_FROM && actionTicks <= TAIL_TO) sweep(server, action == TAIL_R ? 1 : -1);
                if (actionTicks >= TAIL_TICKS) { tailCooldown = TAIL_COOLDOWN; act(NONE); }
            }
            case BRACE -> { if (to != null) face(to, 8); if (actionTicks >= BRACE_TICKS) act(RAM); }
            case RAM -> ramTick(server, to);
            default -> { if (actionTicks >= BUTT_TICKS) act(NONE); }
        }
    }

    // --- its blows ---
    /** The bite: its damage, and thermojurassic venom for 7 seconds. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, VENOM_TICKS, 0), this);
        return hit;
    }
    /** What it does with anything else: that much of its bite's damage. */
    private boolean strike(LivingEntity victim, float part, boolean venom) {
        victim.invulnerableTime = 0;
        if (venom) return doHurtTarget(victim);
        setLastHurtMob(victim);
        return victim.hurt(damageSources().mobAttack(this), part * (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MonsterUpdate8.THERMOJURASSIC_VENOM) && super.canBeAffected(effect); }

    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut on what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.SAURONYX_BITE.get(), 1.4F, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) strike(victim, 1, true);
    }
    private void sweep(ServerLevel server, int way) {
        List<LivingEntity> victims = within(server, 1.1, point("cauda3"), point("cauda3").lerp(point("cauda4"), 0.5), point("cauda4")); victims.removeIf(e -> !struck.add(e));
        for (LivingEntity victim : victims) if (strike(victim, TAIL, false)) shove(victim, BodyPart.offset(yBodyRot, 0.8 * way, 0, -0.6), 0.9, 0.35);
        if (!victims.isEmpty()) playSound(UCDM.SAURONYX_CRASH.get(), 1, 1.3F * pitch());
    }
    private static void shove(LivingEntity victim, Vec3 way, double far, double up) {
        double k = 1 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (k <= 0) return;
        victim.setDeltaMovement(way.x * far * k, up * k, way.z * far * k); victim.hasImpulse = true; victim.hurtMarked = true; victim.setOnGround(false);
    }
    /** Neon from its throat, at where its prey is now: who keeps moving is not there any more as it lands. */
    @Nullable public NeonSpitEntity spit(@Nullable LivingEntity target) {
        Vec3 mouth = onWorld(point("boca")), at = target != null ? target.position().add(0, target.getBbHeight() * 0.3, 0) : mouth.add(BodyPart.offset(yBodyRot, 0, -3, 14));
        NeonSpitEntity spit = new NeonSpitEntity(level(), this, SPITTLE * (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        spit.setPos(mouth.x, mouth.y - 0.3, mouth.z); spit.aim(at); level().addFreshEntity(spit);
        playSound(UCDM.SAURONYX_SPIT.get(), 2, pitch());
        return spit;
    }

    // --- the ram ---
    /** Head down, hardly turning, through everyone and everything weak; what is too strong for it stops it. */
    private void ramTick(ServerLevel server, @Nullable Vec3 to) {
        if (to != null && off(to) < 80) face(to, (float) RAM_TURN);
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        int broken = smash(server);
        boolean prey = false;
        for (LivingEntity victim : inFront(server)) if (struck.add(victim)) {
            playSound(UCDM.SAURONYX_CRASH.get(), 1.4F, pitch());
            Vec3 aside = BodyPart.offset(yBodyRot, local(victim.position()).x < 0 ? -0.35 : 0.35, 0, 1);
            if (strike(victim, 1, false)) shove(victim, aside, 1.5, 0.5);
            prey |= victim == getTarget();
        }
        boolean stopped = broken == 0 && (horizontalCollision && actionTicks > 2 && wallAhead().isEmpty() || hitsItsHead());
        if (prey || stopped || actionTicks >= RAM_TICKS || !onGround() && getDeltaMovement().y < -0.5 || !safe(ahead)) {
            if (stopped) playSound(UCDM.SAURONYX_CRASH.get(), 1.8F, 0.8F * pitch());
            ramCooldown = RAM_COOLDOWN + random.nextInt(80); wallCooldown = WALL_COOLDOWN; setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2)); act(BUTT); return;
        }
        double speed = RAM_SPEED * Math.sqrt(size()); setDeltaMovement(ahead.x * speed, getDeltaMovement().y, ahead.z * speed); hasImpulse = true;
        if (actionTicks % 6 == 1) playSound(UCDM.SAURONYX_STEP.get(), 2, 0.85F * pitch());
    }
    /** Whether something it cannot break is where its lowered head goes. */
    private boolean hitsItsHead() { return level().clip(new ClipContext(onWorld(new Vec3(0, 3.5, 0.5)), onWorld(point("boca")), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK; }
    /** Whoever stands before it, from its chest to its snout and as wide as it is. */
    private List<LivingEntity> inFront(ServerLevel server) {
        double size = size();
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HEAD * size), e -> {
            if (!e.isAlive() || spared(e)) return false;
            Vec3 at = local(e.position()); double wide = e.getBbWidth() / 2 / size;
            return Math.abs(at.x) - wide < HALF && at.z + wide > 1 && at.z - wide < HEAD + 0.4 && at.y < 4.5 && at.y + e.getBbHeight() / size > -0.3 && !Breath.walled(this, onWorld(new Vec3(0, 3.5, 0.5)), e);
        });
    }
    /** The weak blocks in the way of its head and of its body (never one with contents, like a chest): the hole they leave is as big as it is. */
    public List<BlockPos> wallAhead() {
        double size = size(), half = HALF * size, tall = TALL * size, head = HEAD * size; List<BlockPos> wall = new ArrayList<>();
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1), side = BodyPart.offset(yBodyRot, 1, 0, 0), feet = position();
        double reach = head + half; AABB body = getBoundingBox().setMinY(getY() + 0.05).expandTowards(ahead.x, 0, ahead.z);
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(getX() - reach), Mth.floor(getY() + 0.05), Mth.floor(getZ() - reach), Mth.floor(getX() + reach), Mth.floor(getY() + tall - 0.05), Mth.floor(getZ() + reach))) {
            Vec3 at = Vec3.atCenterOf(pos).subtract(feet); double along = at.x * ahead.x + at.z * ahead.z, across = Math.abs(at.x * side.x + at.z * side.z);
            if (!(along > half && along < head && across < half + 0.2) && !body.intersects(new AABB(pos))) continue;
            if (WallBreaking.weak(level(), pos, level().getBlockState(pos))) wall.add(pos.immutable());
            if (wall.size() >= MAX_BLOCKS) break;
        }
        return wall;
    }
    /** Breaks them. Returns how many. */
    public int smash(ServerLevel server) {
        if (!EventHooks.canEntityGrief(server, this)) return 0;
        int broken = 0;
        for (BlockPos pos : wallAhead()) if (server.destroyBlock(pos, true, this)) broken++;
        if (broken > 0) playSound(UCDM.SAURONYX_CRASH.get(), 1.8F, pitch());
        return broken;
    }
    /** Ground no more than four blocks below where it is about to be. */
    private boolean safe(Vec3 ahead) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(ahead.scale((HALF + 0.6) * size())).add(0, 1.1, 0)).mutable();
        for (int down = 0; down < 6; down++, pos.move(Direction.DOWN)) {
            BlockState state = level().getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return false;
            if (!state.getCollisionShape(level(), pos).isEmpty()) return true;
        }
        return false;
    }

    // --- where things are ---
    private Vec3 onWorld(Vec3 at) { Vec3 to = at.scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.5, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 5, 0.5)), e);
            return false;
        });
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim.x).lerp(PATHS.at("bite_up", name, t), aim.y); }
        if (action != NONE) return PATHS.at(CLIPS[action], name, t);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(moved > 0.12 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }

    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (isDeadOrDying()) return;   // it falls as it was
                if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), TURN + 2); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (whole(action()) || locked()) { yBodyRot = lockedYaw; setYRot(yBodyRot); }
                else if (isAggressive()) { yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), TURN); setYRot(yBodyRot); }   // too big to turn on the spot
                else super.clientTick();
            }
        };
    }

    // --- every tick ---
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) { if (wasRusted) { become(server); return; } if (isAlive()) actionTick(server); } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }
    /** Until 0.90 the brown ones of the plains were a variant of this one. */
    private void become(ServerLevel server) {
        wasRusted = false; float health = getHealth(); CompoundTag kept = getPersistentData().copy();
        RustedEntity rusted = convertTo(MonsterUpdate8.RUSTED.get(), true);
        if (rusted == null) return;
        rusted.getPersistentData().merge(kept);
        if (kept.contains(Hatchling.AGE)) Hatchling.setAge(rusted, kept.getInt(Hatchling.AGE));
        rusted.setHealth(health); rusted.yBodyRot = yBodyRot; rusted.setYHeadRot(getYHeadRot());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); wasRusted = !rusted() && tag.getInt("Variant") == 1; }

    // --- client: what the renderer needs ---
    public int actionStarted = -100, hurtStarted = -100, landed = -100;
    private int shown, body, bodyStarted = -100, blink = 40;
    private boolean falling;
    private float stride, strideO, pace, paceO, gait, gaitO, air, airO, far, farO, high, highO, whole, wholeO;
    /** How far along its step it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 1 falling; 1 with all of its body at something. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float whole(float partial) { return Mth.lerp(partial, wholeO, whole); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= SHUT : blink < 3 || tickCount - hurtStarted < 5 && tickCount >= hurtStarted; }
    /** What it is doing with its head and arms, or did last; and with all of its body, and since when. */
    public int shown() { return shown; }
    public int body() { return body; }
    public int bodyStarted() { return bodyStarted; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (whole(shown)) { body = shown; bodyStarted = tickCount; }
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; airO = air; farO = far; highO = high; wholeO = whole;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.25F); high = Mth.approach(high, bite.y, 0.25F); }
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 50 + random.nextInt(110);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean all = whole(action), up = !onGround() && !isInWater() && !all && !isDeadOrDying();
        whole = Mth.approach(whole, all ? 1 : 0, 0.25F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.18F : 0.34F);
        if (up && climbed < -0.3F) falling = true; else if (onGround()) { if (falling) { landed = tickCount; dust(1); } falling = false; } else if (isInWater() || all) falling = false;
        if (isAlive()) {
            if (action == RAM) { if (t % 3 == 0) dust(0.4F); }
            else if (action == BRACE && (t == 6 || t == 12)) dust(0.4F);
            else if ((action == TAIL_R || action == TAIL_L) && t == 12) dust(0.3F);
            glint(action, t);
        }
        pace = Mth.approach(pace, all ? 0 : onGround() ? Math.min(1, moved / 0.05F) : pace > 0.05F ? pace - 0.04F : 0, 0.15F);
        gait = Mth.approach(gait, moved > 0.34F ? 1 : 0, 0.1F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        if (!all) stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
    }
    /** Neon that drips from its mouth as its throat fills up, and sparks along its back as its spines light up, from its neck to its tail. */
    private void glint(int action, int t) {
        if (action == SPIT && t > 4 && t <= SPIT_HIT + 6) {
            Vec3 lips = onWorld(point(t % 2 == 0 ? "boca" : "goela")); level().addParticle(drops(rusted(), 1.4F * size()), lips.x + random.nextGaussian() * 0.25 * size(), lips.y - 0.2 * size(), lips.z + random.nextGaussian() * 0.25 * size(), 0, -0.1, 0);
        }
        if (action != ROAR || t < 10 || t > 28) return;
        double along = (t - 10) / 18.0 * (SPARKS.length - 1); int i = Math.min((int) along, SPARKS.length - 2);
        Vec3 at = onWorld(point(SPARKS[i]).lerp(point(SPARKS[i + 1]), along - i).add(0, i == 1 ? 1.2 : 0.9, 0));
        for (int n = 0; n < 3; n++) level().addParticle(drops(rusted(), 1.6F * size()), at.x + random.nextGaussian() * 0.35, at.y + random.nextDouble() * 0.6, at.z + random.nextGaussian() * 0.35, 0, 0.1, 0);
    }
    private static final String[] SPARKS = {"pescoco", "dorso", "garupa", "cauda1", "cauda2", "cauda3", "cauda4"};
    private void dust(float level) {
        if (level >= 1 && !isSilent()) level().playLocalSound(getX(), getY(), getZ(), UCDM.SAURONYX_FALL.get(), SoundSource.HOSTILE, 1.4F * level, pitch(), false);
        BlockState under = getBlockStateOn(); if (under.isAir() || !under.getFluidState().isEmpty()) return;
        for (int i = 0; i < 26 * level; i++) { double a = random.nextDouble() * Math.PI * 2, r = (1.4 + random.nextDouble()) * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.15, 0.12, Math.sin(a) * 0.15); }
    }

    /** Its knees give way, its chest hits the ground, it falls on its side, and its neon goes out. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == CHEST || deathTime == FALLS)) {
            level().playLocalSound(getX(), getY(), getZ(), UCDM.SAURONYX_FALL.get(), SoundSource.HOSTILE, 2, (deathTime == CHEST ? 0.95F : 0.8F) * pitch(), false);
            for (int i = 0; i < 24; i++) level().addParticle(ParticleTypes.POOF, getX() + random.nextGaussian() * 1.6 * size(), getY() + 0.1, getZ() + random.nextGaussian() * 1.6 * size(), random.nextGaussian() * 0.06, 0.03, random.nextGaussian() * 0.06);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** At night, on the surface. */
    public static boolean canSpawn(EntityType<? extends SauronyxEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && level.canSeeSky(pos);
    }
    /** Just out of the egg (see {@link Hatchling}) its voice is a small one. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    @Override protected SoundEvent getAmbientSound() { return action() == NONE ? UCDM.SAURONYX_IDLE.get() : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SAURONYX_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SAURONYX_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.SAURONYX_STEP.get(), 0.9F, pitch() * (0.92F + random.nextFloat() * 0.16F)); }
    @Override protected float nextStep() { return moveDist + 2.8F * size(); }
    @Override protected float getSoundVolume() { return 1.6F; }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    @Override public int getAmbientSoundInterval() { return 160; }
    /** Its head, its tail and its spines reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(7 * size(), 3 * size(), 7 * size()); }
}
