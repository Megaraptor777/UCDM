package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Jumpy Lurker: the smaller, bouncier cousin of the Grim Lurker, out on plains and meadows at night, with the animations of its own
 * model (Recursos/jumpy_lurker). It coils for half a second and leaps right to where its prey was as it left the ground, claws and jaws
 * first; it bites the instant its jaws shut, hops away and coils again. From farther away its throat swells and it spits venom out of its
 * mouth. In a pack only one of them attacks at a time: the others go round their prey and spit. It climbs with its belly against the wall,
 * and leaps from there too. Its head, neck, chest and abdomen can be hit, and neither poison nor a fall does anything to it.
 */
public class JumpyLurkerEntity extends Monster {
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 5, BITE_HIT = 8, BITE_TICKS = 16;
    /** Ticks. The spit: the throat swells, the venom flies, it is over; and how long until the next one, and up to how much longer. */
    public static final int SPIT_WINDUP = 12, SPIT_TICKS = 22, SPIT_COOLDOWN = 70, SPIT_LUCK = 40;
    /** Ticks. A leap: it coils, it lands, and its claws and its jaws are in its prey; and how long until the next one, after a bite, and otherwise. */
    public static final int COIL_TICKS = 10, LAND_TICKS = 12, LAND_HIT = 3, LEAP_AGAIN = 4, LEAP_COOLDOWN = 60, LEAP_LUCK = 40;
    /** Whoever watches it sees where it was that many ticks ago: the animation of the leap waits for it. */
    public static final int LAG = 2;
    /** Ticks. The hop away after a bite: it leaves the ground, how long it is off it, it is over; and how far it goes, in blocks. */
    public static final int BACK_JUMP = 2, BACK_FLIGHT = 8, BACK_TICKS = 16;
    public static final double BACK_FAR = 3.5;
    /** Ticks: it falls on its back, its legs have curled up, and it is gone. */
    public static final int FALLS = 13, STILL = 30, DEATH_TICKS = 48;
    /** How near and how far it leaps, in blocks. */
    public static final double LEAP_NEAR = 4, LEAP_FAR = 16;
    /** Of a pack, those waiting for their turn go round their prey that far from it, and bite only what comes this near. */
    public static final double CIRCLE = 5.5, TOO_NEAR = 2.2;
    static final double PACK = 20;
    /** The longest one of a pack keeps its turn without having attacked. Ticks. */
    static final int TURN = 100;
    private static final double SINK = 0.02;
    static final double GRAVITY = 0.08;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 1.16, BITE_FAR = 1.57, BITE_LOW = 0.6, BITE_HIGH = 1.8, BITE_UP = 1.17, JAWS = 0.7;
    /** What it is doing. */
    public static final int NONE = 0, BITE = 1, SPIT = 2, COIL = 3, LEAP = 4, LAND = 5, BACK = 6;
    /** On a wall it is drawn that far towards it, and up. */
    public static final double WALL_AHEAD = 0.6, WALL_UP = 1.3;
    private static final int[] LENGTHS = {0, BITE_TICKS, SPIT_TICKS, COIL_TICKS, 0, LAND_TICKS, BACK_TICKS};
    private static final byte CALL_EVENT = 74;
    private static final ParticleOptions VENOM = PoisonSpitEntity.VENOM;
    private static final ModelPaths PATHS = new ModelPaths("jumpy_lurker");
    /** How far and how high it bites, 0 to 1. Before the action, as the next two: the client must have them as it begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** Where it spits, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** How many ticks this leap takes. */
    private static final EntityDataAccessor<Integer> FLIGHT = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** It is about to run into a wall that it means to climb: it rears up before its head touches it. */
    private static final EntityDataAccessor<Boolean> REARS = SynchedEntityData.defineId(JumpyLurkerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca", "pescoco", "colo", "abdomen1", "abdomen2"};
    private final BodyPart[] parts = {new BodyPart(this, 0.6F, 0.55F), new BodyPart(this, 0.5F, 0.7F), new BodyPart(this, 0.7F, 0.7F), new BodyPart(this, 0.75F, 0.7F), new BodyPart(this, 0.65F, 0.6F)};

    private int actionTicks, spitCooldown = 30, leapCooldown = 20, strikeCooldown, wallTicks, freeTicks, circleTicks, spin = 1, turnTicks;
    /** When it last had its turn to attack, in the world's time. */
    private long lastTurn;
    private boolean myTurn = true;
    /** Thrown through the air, by a leap or by a hop: nothing slows it down until it touches something. */
    private boolean flies;
    @Nullable private Vec3 hop;
    /** Where its prey was as it leapt: who is there is hit as it lands, not before. */
    private Vec3 aimed = Vec3.ZERO;
    /** Whom this leap has already hit. */
    private final Set<LivingEntity> struck = new HashSet<>();
    private float lockedYaw;
    /** 0 on the ground, 1 with its belly against a wall; and which way that wall is. */
    private float wall, wallO;
    @Nullable private Direction wallSide;
    private int slips;

    public JumpyLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 12;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.47).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(AIM, new Vector3f()).define(FLIGHT, 12).define(ACTION, NONE).define(CLIMBING, false).define(REARS, false);
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** How many ticks its leap takes. */
    public int flight() { return entityData.get(FLIGHT); }
    /** Whether it is about to leap, leaping, landing or hopping away: all of its body is at it. */
    public static boolean jumps(int action) { return action >= COIL; }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return !flies && (horizontalCollision || isClimbing()); }
    @Override public boolean isPushable() { return !flies && super.isPushable(); }
    private boolean spared(LivingEntity e) { return e == this || e instanceof JumpyLurkerEntity && e != getTarget() || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.42));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the fight ---
    /** With its turn, it leaps at its prey or runs up to it and bites; without it, it goes round it. Either way, from far enough it spits. */
    class FightGoal extends Goal {
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return action() != NONE || getTarget() != null && getTarget().isAlive() && !(getTarget() instanceof Player p && (p.isCreative() || p.isSpectator())); }
        @Override public void start() { setAggressive(getTarget() != null); }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { halt(); return; }
            setAggressive(true); getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE && (action() != BITE || locked())) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide, distance = distanceTo(target) / size;
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE, mine = myTurn();
            boolean firm = onGround() && wall == 0, hangs = wall == 1 && !onGround();
            if (free && sees && mine && leapCooldown == 0 && distance >= LEAP_NEAR && distance <= LEAP_FAR && random.nextInt(4) == 0
                    && (firm && off(to) < 60 || hangs && leaves(to)) && way(target) > 0 && (myTurn = first(target))) { act(COIL); return; }
            if (free && sees && spitCooldown == 0 && distance >= 5 && distance <= LEAP_FAR && (firm && off(to) < 110 || hangs) && random.nextInt(4) == 0) { act(SPIT); return; }
            if (!mine && far > TOO_NEAR && !overhead(target)) { circle(target, distance); return; }
            if (far > (free ? 0.95 : 1.4) || overhead(target)) close(target, free ? 1 : 0.6); else { halt(); if (wall == 0) face(to, 16); }
            if (!free || !(onGround() || isInWater()) || strikeCooldown > 0 || !sees) return;
            if (at.z - wide < BITE_FAR + 0.35 && at.z > 0.3 && at.y > -0.8 && at.y < BITE_HIGH + 0.8 && Math.abs(at.x) - wide < 0.6) act(BITE);
        }
        /** On top of what it is at the foot of, out of its reach: up it goes. */
        private boolean overhead(LivingEntity target) { return target.getY() - getY() > (BITE_HIGH + 0.6) * size() && target.position().subtract(position()).horizontalDistance() < 5 * size(); }
        private void close(LivingEntity target, double speed) {
            if (overhead(target) || CloseIn.straight(JumpyLurkerEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
            else getNavigation().setSpeedModifier(speed);
        }
        /** Round and round, now this way and now that way. */
        private void circle(LivingEntity target, double distance) {
            if (distance > CIRCLE + 5) { close(target, 1); return; }
            if (--circleTicks > 0 && !getNavigation().isDone()) return;
            circleTicks = 8; if (horizontalCollision || random.nextInt(14) == 0) spin = -spin;
            Vec3 off = position().subtract(target.position()); double angle = Mth.atan2(off.z, off.x) + spin * 0.6, r = (CIRCLE + getId() % 3 * 0.6) * size();
            if (!getNavigation().moveTo(target.getX() + Math.cos(angle) * r, target.getY(), target.getZ() + Math.sin(angle) * r, 0.8)) spin = -spin;
        }
    }
    /** Of all of them after the same prey, only the one that has gone the longest without attacking may do so. */
    boolean myTurn() { return myTurn; }
    private void turnTick() {
        LivingEntity target = getTarget();
        if (target == null) { myTurn = true; turnTicks = 0; return; }
        if (action() != NONE) return;   // it does not lose it halfway
        if (tickCount % 4 == 0) myTurn = first(target);
        if (!myTurn) turnTicks = 0; else if (++turnTicks > TURN) passTurn();
    }
    private boolean first(LivingEntity target) {
        for (JumpyLurkerEntity other : level().getEntitiesOfClass(JumpyLurkerEntity.class, getBoundingBox().inflate(PACK), e -> e != this && e.isAlive() && e.getTarget() == target))
            if (other.lastTurn < lastTurn || other.lastTurn == lastTurn && other.getId() < getId() || other.strikes()) return false;
        return true;
    }
    private boolean strikes() { int action = action(); return action != NONE && action != SPIT; }
    private void passTurn() { lastTurn = level().getGameTime(); turnTicks = 0; }

    /** A spider's, but told to stop it stops: the vanilla one still walks to where it was last going. */
    @Override protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level) {
            private boolean halted;
            @Override public void stop() { super.stop(); halted = true; }
            @Override public Path createPath(BlockPos pos, int accuracy) { halted = false; return super.createPath(pos, accuracy); }
            @Override public Path createPath(Entity entity, int accuracy) { halted = false; return super.createPath(entity, accuracy); }
            @Override public void tick() { if (!halted || !isDone()) super.tick(); }
        };
    }
    private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    /** How many degrees it is from facing that way; and turns its whole body so, at most so many. */
    private float off(Vec3 to) { return Mth.degreesDifferenceAbs(yBodyRot, yaw(to)); }
    private void face(Vec3 to, float most) { yBodyRot = Mth.approachDegrees(yBodyRot, yaw(to), most); setYRot(yBodyRot); lockedYaw = yBodyRot; }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    /** Its bite is on its way: it no longer turns after its prey. */
    private boolean locked() { return action() == BITE && ticks() > BITE_LOCK && ticks() <= BITE_HIT + 2; }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action == SPIT) { halt(); playSound(UCDM.JUMPY_LURKER_GORGE.get(), 1.2F, pitch()); }
        else if (action == COIL) { halt(); playSound(UCDM.JUMPY_LURKER_GROWL.get(), 0.7F, pitch() * 1.1F); }
        else if (action == BITE) { aimBite(getTarget()); playSound(UCDM.JUMPY_LURKER_OPEN.get(), 0.7F, pitch()); }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (spitCooldown > 0) spitCooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        turnTick();
        int action = action();
        if (action == NONE) { flies = false; return; }
        actionTicks++;
        LivingEntity target = getTarget();
        switch (action) {
            case BITE -> {
                if (target != null && actionTicks <= BITE_LOCK) { if (wall == 0) face(target.position().subtract(position()), 14); aimBite(target); }
                if (actionTicks == BITE_HIT) snap(server);
                if (actionTicks < BITE_TICKS) return;
                strikeCooldown = 3; passTurn();
                hop = target == null || !target.isAlive() || !onGround() || wall > 0 ? null : wayBack(target);
                act(hop == null ? NONE : BACK);
            }
            case SPIT -> { spitTick(target); if (actionTicks >= SPIT_TICKS) { spitCooldown = SPIT_COOLDOWN + random.nextInt(SPIT_LUCK); act(NONE); } }
            case COIL -> {
                if (target == null || !target.isAlive()) { act(NONE); return; }
                if (wall == 0) face(target.position().subtract(position()), 14);
                if (actionTicks >= COIL_TICKS) leapAt(target);
            }
            case LEAP -> {
                if (isInWater() || horizontalCollision && actionTicks > 1 || actionTicks > flight() + 60) { flies = false; leapt(); act(NONE); }   // into a wall: it grabs hold of it
                else if (onGround() && actionTicks > 1) { flies = false; setDeltaMovement(Vec3.ZERO); act(LAND); }
                else if (actionTicks > 2 && actionTicks < flight() - 3) strike(server);   // whoever is in its way
            }
            case LAND -> { if (actionTicks == LAND_HIT) strike(server); if (actionTicks >= LAND_TICKS) { leapt(); act(NONE); } }
            default -> {
                if (actionTicks == BACK_JUMP && hop != null) {
                    throwItself(new Vec3(hop.x, GRAVITY * (BACK_FLIGHT - 1) / 2 - SINK / BACK_FLIGHT, hop.z)); hop = null;
                    playSound(UCDM.JUMPY_LURKER_BOING.get(), 0.5F, pitch() * 1.25F);
                } else if (flies && actionTicks > BACK_JUMP + 1 && (onGround() || isInWater() || horizontalCollision)) { flies = false; setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0); }
                if (actionTicks >= BACK_TICKS && !flies || actionTicks > 60) { leapCooldown = Math.min(leapCooldown, LEAP_AGAIN); act(NONE); }
            }
        }
    }

    // --- the bite ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut: 7 damage and venom to what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.JUMPY_LURKER_BITE.get(), 1, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) sink(server, victim);
    }
    private void sink(ServerLevel server, LivingEntity victim) {
        victim.invulnerableTime = 0;
        if (!doHurtTarget(victim)) return;
        Vec3 at = onWorld(point("boca")); server.sendParticles(VENOM, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0);
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.4, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 0.9, 0.2)), e);
            return false;
        });
    }
    /** Every bite leaves its venom behind. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // --- the leap ---
    /** Leaps right to where that is now, however far it moves in the meantime. */
    public void leapAt(LivingEntity target) {
        int flight = way(target); if (flight == 0) flight = flight(landing(target));   // something got in the way as it coiled: it runs into it
        Vec3 to = landing(target).subtract(position());
        struck.clear(); aimed = target.position(); entityData.set(FLIGHT, flight); wallSide = null; entityData.set(CLIMBING, false); wallTicks = 0;
        act(LEAP); lockedYaw = yaw(target.position().subtract(position()));
        throwItself(speed(to, flight));
        playSound(UCDM.JUMPY_LURKER_BOING.get(), 1.2F, pitch() * (0.95F + random.nextFloat() * 0.1F));
    }
    private void throwItself(Vec3 speed) { setDeltaMovement(speed); hasImpulse = true; flies = true; setOnGround(false); horizontalCollision = false; }
    /** The leap is over: its turn, too. */
    private void leapt() { leapCooldown = LEAP_COOLDOWN + random.nextInt(LEAP_LUCK); passTurn(); }
    /** Just short of it, so that its jaws shut on it as it lands. */
    private Vec3 landing(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double flat = Math.max(0.01, to.horizontalDistance()), k = Math.max(0, flat - 0.95 * size() - target.getBbWidth() / 2) / flat;
        return position().add(to.x * k, to.y, to.z * k);
    }
    /** The farther, the longer it is in the air, and the higher it goes. */
    private int flight(Vec3 at) { return (int) Math.round(10 + 0.6 * at.subtract(position()).horizontalDistance() + Math.max(0, at.y - getY()) * 1.5); }
    /** The speed it takes off with to be there in so many ticks: a hair lower, so that it touches the ground on that tick and not on the next. */
    private static Vec3 speed(Vec3 to, int flight) { return new Vec3(to.x / flight, (to.y - SINK) / flight + GRAVITY * (flight - 1) / 2, to.z / flight); }
    /** How many ticks it takes to leap at that without running into anything: lower under a ceiling, higher over a wall. 0 if there is no way. */
    private int way(LivingEntity target) {
        Vec3 at = landing(target); int flight = flight(at);
        for (int more : new int[]{0, 4, 8, -3, -5}) if (clear(at.subtract(position()), flight + more)) return flight + more;
        return 0;
    }
    private boolean clear(Vec3 to, int flight) {
        Vec3 v = speed(to, flight); AABB box = getBoundingBox().deflate(0.05); double up = 0;
        for (int t = 1; t <= flight - 2; t++) { up += v.y - GRAVITY * (t - 1); if (!level().noBlockCollision(this, box.move(v.x * t, up + 0.05, v.z * t))) return false; }
        return true;
    }
    /** Away from the wall it hangs from, and not up. */
    private boolean leaves(Vec3 to) { return wallSide != null && to.x * wallSide.getStepX() + to.z * wallSide.getStepZ() < -2 && to.y < 1.5; }
    /** The claws and the jaws, on all that is in front of it: as much as a bite, once each. */
    private void strike(ServerLevel server) {
        List<LivingEntity> victims = within(server, 0.75, point("boca"), point("mao_e"), point("mao_d"), new Vec3(0, 0.8, 0.9)); boolean lands = action() == LAND; victims.removeIf(e -> !lands && e.distanceToSqr(aimed) < 1 || !struck.add(e));
        if (!victims.isEmpty() || lands) playSound(UCDM.JUMPY_LURKER_BITE.get(), 1.1F, pitch() * 0.95F);
        for (LivingEntity victim : victims) sink(server, victim);
    }
    /** How fast it hops away from that, straight back or a bit aside: null with nowhere safe to land. */
    @Nullable private Vec3 wayBack(LivingEntity target) {
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1); if (away.lengthSqr() < 1e-4) return null;
        away = away.normalize().scale(BACK_FAR * size());
        for (int turn : new int[]{0, 35, -35, 65, -65}) { Vec3 to = away.yRot(turn * Mth.DEG_TO_RAD); if (safe(to)) return to.scale(1.0 / BACK_FLIGHT); }
        return null;
    }
    private boolean safe(Vec3 to) {
        AABB box = getBoundingBox().deflate(0.05);
        for (int i = 1; i <= 4; i++) if (!level().noCollision(this, box.move(to.x * i / 4, i == 4 ? 0.1 : 0.45, to.z * i / 4))) return false;
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(to)).mutable();
        for (int down = 0; down < 4; down++, pos.move(Direction.DOWN)) {
            BlockState state = level().getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.is(net.minecraft.tags.BlockTags.FIRE)) return false;
            if (!state.getCollisionShape(level(), pos).isEmpty()) return true;
        }
        return false;
    }

    // --- the spit ---
    private void spitTick(@Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) return;
        if (actionTicks < SPIT_WINDUP) { if (wall == 0) face(target.position().subtract(position()), 14); Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()); entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z)); }
        if (actionTicks == SPIT_WINDUP) spit(target);
    }
    /** Between its lips, as its head turns to spit at that. */
    private Vec3 lips(Vec3 at) {
        Vec3 from = wall > 0.5F ? onWorld(PATHS.at("climb", "pescoco", tickCount)) : onWorld(PATHS.at("spit", "cabeca", SPIT_WINDUP));
        return from.add(at.subtract(from).normalize().scale((wall > 0.5F ? 0.7 : 0.32) * size()));
    }
    void spit(LivingEntity target) {
        PoisonSpitEntity spit = new PoisonSpitEntity(level(), this);
        Vec3 middle = target.position().add(0, target.getBbHeight() * 0.5, 0), mouth = lips(middle), aim = middle.subtract(mouth);
        spit.setPos(mouth);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        // Lead the drop of the glob: at 1.4 blocks per tick with 0.02 gravity it falls about 0.005 x distance².
        spit.shoot(aim.x, aim.y + 0.0051 * flat * flat, aim.z, 1.4F, 2);
        level().addFreshEntity(spit);
        playSound(UCDM.JUMPY_LURKER_SPIT.get(), 1.2F, pitch());
        if (level() instanceof ServerLevel server) { Vec3 way = aim.normalize(); for (int i = 0; i < 4; i++) server.sendParticles(VENOM, mouth.x + way.x * i * 0.25, mouth.y + way.y * i * 0.25, mouth.z + way.z * i * 0.25, 3, 0.04 + 0.03 * i, 0.04 + 0.03 * i, 0.04 + 0.03 * i, 0); }
    }

    // --- on a wall ---
    /** Where a point of its model (to its right, up, ahead) is as it climbs, from its feet: turned nose up, its own feet on the wall. */
    private Vec3 climbed(Vec3 at) {
        if (wall == 0) return at;
        float turn = wall * Mth.HALF_PI, sin = Mth.sin(turn), cos = Mth.cos(turn);
        return new Vec3(at.x, at.y * cos + at.z * sin + WALL_UP * wall, at.z * cos - at.y * sin + WALL_AHEAD * wall);
    }
    private Vec3 onWorld(Vec3 at) { Vec3 to = climbed(at).scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size()), ahead = BodyPart.offset(yBodyRot, 0, 0, 1), right = BodyPart.offset(yBodyRot, 1, 0, 0);
        double up = to.y - WALL_UP * wall, front = to.dot(ahead) - WALL_AHEAD * wall;
        float turn = wall * Mth.HALF_PI, sin = Mth.sin(turn), cos = Mth.cos(turn);
        return new Vec3(to.dot(right), up * cos - front * sin, up * sin + front * cos);
    }
    /** Where a point of the world would be if it stood on the ground as it does on the wall; and the way back. Its mouth is aimed in the first, and is drawn in the second. */
    public Vec3 upright(Vec3 at) { if (wall == 0) return at; Vec3 to = local(at).scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    public Vec3 onWall(Vec3 at) {
        if (wall == 0) return at;
        Vec3 to = at.subtract(position()).scale(1 / size());
        return onWorld(new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1))));
    }
    /** The wall it is against, the one it faces the most, if it goes on above it: it just steps over a low edge. */
    @Nullable private Direction wallAhead(double near) {
        Direction best = null; double most = -0.2; Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1); AABB body = getBoundingBox().deflate(0.05 * size(), 0, 0.05 * size()).setMinY(getY() + Math.min(1.05, getBbHeight() * 0.8));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double faces = ahead.x * side.getStepX() + ahead.z * side.getStepZ();
            if (faces > most && !level().noCollision(this, body.expandTowards(side.getStepX() * near, 0, side.getStepZ() * near))) { most = faces; best = side; }
        }
        return best;
    }
    /** Running at a wall, with its prey (or where it is going) beyond it or on top of it. */
    private boolean rears() {
        if (!isAlive() || !onGround() || action() != NONE) return false;
        BlockPos goal = getNavigation().getTargetPos(); Vec3 to = getTarget() != null ? getTarget().position() : goal == null || getNavigation().isDone() ? null : Vec3.atBottomCenterOf(goal);
        Direction side = to == null ? null : wallAhead(1.1);
        if (side == null) return false;
        Vec3 off = to.subtract(position()), v = position().subtract(xo, yo, zo);
        return off.x * side.getStepX() + off.z * side.getStepZ() > 1.9 && (horizontalCollision || v.x * side.getStepX() + v.z * side.getStepZ() > 0.1);
    }
    /** Holding on to the wall, still, to spit or to leap from it. */
    private boolean clings() { return (action() == SPIT || action() == COIL) && wall > 0 && wallSide != null && !onGround(); }
    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !flies && !clings()) { super.travel(input); return; }
        fallDistance = 0;
        if (flies) { move(MoverType.SELF, getDeltaMovement()); setDeltaMovement(getDeltaMovement().subtract(0, GRAVITY, 0)); } else setDeltaMovement(Vec3.ZERO);
        calculateEntityAnimation(false);
    }
    private void wallTick() {
        wallO = wall; boolean off = action() > COIL;
        if (!level().isClientSide) {   // brushing a wall for a tick, or losing it for one, does not count
            if (!off && (horizontalCollision || clings())) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true); else if (freeTicks >= 6 || off) entityData.set(CLIMBING, false);
            entityData.set(REARS, rears());
        }
        Direction side = !isAlive() || off ? null : isClimbing() && !onGround() ? wallAhead(0.3) : entityData.get(REARS) ? wallAhead(1.4) : null;
        if (side != null) { wallSide = side; slips = 0; }
        else if (wall > 0 && isAlive() && !off && slips++ < 6 && wallAhead(0.6) == wallSide) side = wallSide;   // between running into it and climbing it
        wall = Mth.approach(wall, side != null ? 1 : 0, side != null || off ? 0.2F : 0.12F);
        if (wall == 0 || off) wallSide = null;
    }
    public float wall(float partial) { return Mth.lerp(partial, wallO, wall); }

    // --- every tick ---
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (wallSide != null) { yBodyRot = Mth.approachDegrees(yBodyRot, wallSide.toYRot(), 18); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 75); }
                else if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), action() == LEAP ? 30 : 20); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() > BITE || locked()) { yBodyRot = action() == LEAP ? Mth.approachDegrees(yBodyRot, lockedYaw, 36) : lockedYaw; setYRot(yBodyRot); }
                else if (isAggressive()) yBodyRot = getYRot();
                else super.clientTick();
            }
        };
    }
    @Override public void tick() {
        super.tick();
        wallTick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); else flies = false; } else clientTick();
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = climbed(point(PART_AT[i]));
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z);
        }
    }
    /** How far into the animation of the leap it is, in seconds: its flight lasts as long as it must. */
    public static float leapTime(int action, float ticks, int flight) { return action == COIL ? Math.min(ticks, COIL_TICKS) / 20 : action == LEAP ? 0.5F + Mth.clamp(ticks / flight, 0, 1) : ticks < 0 ? 1.5F + ticks / flight : 1.5F + Math.min(ticks, 10) / 20; }
    /** Where that point of its model is now: to its right, up and ahead of its feet (or, on a wall, of where they would be). */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim.x).lerp(PATHS.at("bite_up", name, t), aim.y); }
        if (action == BACK) return PATHS.at("back", name, t);
        if (action >= COIL) return PATHS.at("leap", name, leapTime(action, t, flight()) * 20);
        if (action == SPIT && wall < 0.5F) return PATHS.at("spit", name, t);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(wall > 0.5F ? "climb" : swims() ? "swim" : moved > 0.04 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.WATER) > 0.6 * size(); }

    // --- client: what the renderer needs ---
    /** How its mouth points at what it spits on, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, landed = -100;
    private int shown, jump, jumpStarted = -100, blink = 40;
    private boolean falling;
    private float stride, strideO, pace, paceO, gait, gaitO, grip, gripO, swim, swimO, air, airO, far, farO, high, highO, leap, leapO;
    /** How far along its step it is, on the ground and on a wall. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float grip(float partial) { return Mth.lerp(partial, gripO, grip); }
    /** 0 still, 1 moving; 0 walking, 1 running in hops; 0 on its feet, 1 swimming, 1 falling, 1 leaping or hopping away. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float leap(float partial) { return Mth.lerp(partial, leapO, leap); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= STILL - 4 : blink < 3 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
    /** What it is doing with its head, or did last; and with all of its body, and since when. */
    public int shown() { return shown; }
    public int jump() { return jump; }
    public int jumpStarted() { return jumpStarted; }
    public static int length(int action) { return LENGTHS[action]; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (jumps(shown)) { jump = shown; jumpStarted = tickCount; }
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void handleEntityEvent(byte id) { if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; gripO = grip; swimO = swim; airO = air; farO = far; highO = high; leapO = leap;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.25F); high = Mth.approach(high, bite.y, 0.25F); }
        boolean aims = action == SPIT && isAlive() && t < SPIT_WINDUP + 5;
        Vector3f aim = entityData.get(AIM); ray.tick(aims, aims && aim.lengthSquared() > 0 ? position().add(aim.x, aim.y, aim.z) : null);
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 25 + random.nextInt(80);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean leaps = jumps(action), water = swims(), up = !onGround() && !water && !leaps && wall == 0 && !isDeadOrDying();
        leap = Mth.approach(leap, leaps ? 1 : 0, leaps ? 0.34F : 0.25F);
        swim = Mth.approach(swim, water ? 1 : 0, 0.12F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.18F : 0.34F);
        if (up && climbed < -0.3F) falling = true; else if (onGround()) { if (falling) { landed = tickCount; dust(1); } falling = false; } else if (water || wall > 0 || leaps) falling = false;
        if (action == LEAP && t == LAG) dust(0.8F);
        if (action == LAND && t == LAND_HIT || action == BACK && t == BACK_JUMP + BACK_FLIGHT + 2 && isAlive()) dust(1);
        pace = Mth.approach(pace, leaps ? 0 : onGround() ? Math.min(1, moved / 0.04F) : pace > 0.05F ? pace - 0.04F : 0, 0.2F);
        gait = Mth.approach(gait, moved > 0.17F ? 1 : 0, 0.14F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        if (!leaps) stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (Mth.floor(stride) != Mth.floor(strideO) && gait > 0.5F && onGround() && isAlive() && !isSilent())   // down from one hop, and up into the next
            level().playLocalSound(getX(), getY(), getZ(), UCDM.JUMPY_LURKER_STEP.get(), SoundSource.HOSTILE, 0.6F, pitch() * (0.8F + random.nextFloat() * 0.2F), false);
        grip += Mth.clamp(climbed, -1, 1) / PATHS.stride("climb");
        if (action == SPIT && isAlive() && t > 4 && t < SPIT_WINDUP + 6) drip(1);   // the venom runs over its lips
        else if (isAggressive() && isAlive() && random.nextInt(16) == 0) drip(1);
    }
    private void drip(int drops) {
        Vec3 at = ray.lips != null ? ray.lips : onWorld(point("boca")), side = BodyPart.offset(yBodyRot, 0.1 * size(), 0, 0);
        for (int i = 0; i < drops; i++) { double s = random.nextDouble() * 2 - 1; level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.ITEM_SLIME : VENOM, at.x + side.x * s, at.y - 0.08 * size(), at.z + side.z * s, 0, -0.06, 0); }
    }
    private void dust(float level) {
        if (!isSilent()) level().playLocalSound(getX(), getY(), getZ(), UCDM.JUMPY_LURKER_FALL.get(), SoundSource.HOSTILE, 0.8F * level, pitch(), false);
        BlockState under = getBlockStateOn(); if (under.isAir()) return;
        for (int i = 0; i < 14 * level; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.5 + random.nextDouble() * 0.4) * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.12, 0.1, Math.sin(a) * 0.12); }
    }

    /** One last leap, twisting in the air: it falls on its back, kicks, and curls up as spiders do. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && deathTime == FALLS) {
            level().playLocalSound(getX(), getY(), getZ(), UCDM.JUMPY_LURKER_FALL.get(), SoundSource.HOSTILE, 1.2F, 0.85F * pitch(), false);
            for (int i = 0; i < 12; i++) level().addParticle(i % 3 == 0 ? VENOM : ParticleTypes.POOF, getX() + random.nextGaussian() * 0.45, getY() + 0.1, getZ() + random.nextGaussian() * 0.45, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<JumpyLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(GrimLurkerEntity.BIOMES));
    }

    /** Just out of the egg (see {@link Hatchling}) its voice is a small one. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.JUMPY_LURKER_GROWL.get(); }
    @Override public void playAmbientSound() { if (action() != NONE) return; playSound(UCDM.JUMPY_LURKER_GROWL.get(), 1, getVoicePitch()); level().broadcastEntityEvent(this, CALL_EVENT); }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.JUMPY_LURKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.JUMPY_LURKER_DEATH.get(); }
    /** Running, it is heard at each hop instead: see {@link #clientTick}. */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { if (getDeltaMovement().horizontalDistanceSqr() < 0.03 * size() * size()) playSound(UCDM.JUMPY_LURKER_STEP.get(), 0.25F, pitch() * (0.95F + random.nextFloat() * 0.2F)); }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    /** Its neck and its abdomen reach past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1.6 * size(), 1.2 * size(), 1.6 * size()); }
}
