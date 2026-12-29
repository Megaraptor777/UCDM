package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Boongalong: a pink, sail-backed salamander of the Nether's crimson forests and wastes, always in pairs or threes, with the animations
 * of its own model (Recursos/boongalong). It bites the instant its jaws shut, lowers its fangs and charges, throwing up who it catches,
 * and spits a stream of fire from inside its mouth, once its sail has lit up from its back to its tips; the stream turns slower than who
 * runs round it. A pack comes at its prey from all sides, and only one of them spits at a time. In lava it hunts with nothing but its
 * sail out, and leaps at who stands on the shore. Its head, neck, trunk and tail can be hit; its sail cannot.
 */
public class BoongalongEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "boongalong_biomes"));
    public static final float FLAME_DAMAGE = 3;
    public static final int FLAME_TICKS = 30, FLAME_COOLDOWN = 100;
    public static final double FLAME_RANGE = 5.5;
    /** How fast its fire flies, in blocks a tick, and how fast it turns after its prey, in degrees a tick. */
    public static final double FLAME_SPEED = 0.6, FLAME_TURN = 1.7;
    /** Ticks. The stream: its sail lights up, the fire comes out for {@link #FLAME_TICKS}, it is over. */
    public static final int SPIT_WINDUP = 16, SPIT_TICKS = 54;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 6, BITE_HIT = 9, BITE_TICKS = 18;
    /** Ticks. The charge: it paws the ground, runs for so long at the most, throws its head up; and how long until the next one. */
    public static final int BRACE_TICKS = 16, CHARGE_TICKS = 32, TOSS_TICKS = 16, CHARGE_COOLDOWN = 120, CHARGE_LUCK = 80;
    /** From how near and from how far it charges, in blocks; how fast, in blocks a tick; how much it turns, in degrees; and how high it throws. */
    public static final double CHARGE_NEAR = 4.5, CHARGE_FAR = 12, CHARGE_SPEED = 0.44, CHARGE_TURN = 2.5, TOSS_UP = 0.62;
    /** Ticks. The leap out of the lava: it coils, it lands; and how long until the next one. */
    public static final int COIL_TICKS = 8, LAND_TICKS = 10, LEAP_COOLDOWN = 80;
    /** How near and how far it leaps, in blocks. */
    public static final double LEAP_NEAR = 2.5, LEAP_FAR = 9;
    /** Whoever watches it sees where it was that many ticks ago: the animation of the leap waits for it. */
    public static final int LAG = 2;
    /** Ticks: its belly hits the ground, its eyes shut, and it is gone. */
    public static final int FALLS = 16, SHUT = 26, DEATH_TICKS = 48;
    /** How deep it floats in lava: half of its trunk out; and lying in wait, only its sail. */
    static final double AFLOAT = 0.85, SUNK = 1.5;
    static final double GRAVITY = 0.08;
    private static final double SINK = 0.02, PACK = 20;
    /** Of a pack, they come at their prey from that far, each from its own side; and who comes this near is bitten anyway. */
    private static final double RING = 3.6, TOO_NEAR = 2.2;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 1.55, BITE_FAR = 1.7, BITE_LOW = 0.44, BITE_HIGH = 1.73, BITE_UP = 1.46, JAWS = 0.7;
    /** What it is doing. */
    public static final int NONE = 0, BITE = 1, SPIT = 2, BRACE = 3, CHARGE = 4, TOSS = 5, COIL = 6, LEAP = 7, LAND = 8;
    private static final int[] LENGTHS = {0, BITE_TICKS, SPIT_TICKS, BRACE_TICKS, 0, TOSS_TICKS, COIL_TICKS, 0, LAND_TICKS};
    private static final byte CALL_EVENT = 74;
    private static final ModelPaths PATHS = new ModelPaths("boongalong");
    /** How far and how high it bites, 0 to 1. Before the action, as the next two: the client must have them as it begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.VECTOR3);
    /** Where it spits, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.VECTOR3);
    /** How many ticks this leap takes. */
    private static final EntityDataAccessor<Integer> FLIGHT = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.INT);
    /** Whether it lies in wait in the lava, only its sail out. */
    private static final EntityDataAccessor<Boolean> LURKS = SynchedEntityData.defineId(BoongalongEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca", "pescoco", "cauda1", "cauda2"};
    private final BodyPart[] parts = {new BodyPart(this, 0.75F, 0.65F), new BodyPart(this, 0.8F, 0.75F), new BodyPart(this, 0.7F, 0.65F), new BodyPart(this, 0.6F, 0.5F)};

    private int actionTicks, flameCooldown = 40, chargeCooldown = 40, leapCooldown, strikeCooldown, flankTicks;
    private float lockedYaw, flank;
    /** Thrown through the air by its leap: nothing slows it down until it touches something. */
    private boolean flies;
    private boolean alert;
    /** Where its prey was as it leapt: who is there is hit as it lands, not before. */
    private Vec3 aimed = Vec3.ZERO;
    /** Whom this charge, or this leap, has already hit. */
    private final Set<LivingEntity> struck = new HashSet<>();
    /** Which way it blows its fire; and, on both sides, where it was blown on each tick, newest first: the fire flies on that way. */
    private Vec3 stream = Vec3.ZERO;
    public final ArrayDeque<Vec3> sent = new ArrayDeque<>();

    public BoongalongEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        setPathfindingMalus(PathType.LAVA, 0); setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(AIM, new Vector3f()).define(FLIGHT, 14).define(ACTION, NONE).define(LURKS, false);
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** How many ticks its leap takes. */
    public int flight() { return entityData.get(FLIGHT); }
    public boolean lurks() { return entityData.get(LURKS); }
    /** Whether all of its body is at it, and not only its head and its sail. */
    public static boolean whole(int action) { return action == BRACE || action >= COIL; }
    /** Whether fire is coming out of its mouth. */
    public boolean spitting() { return action() == SPIT && ticks() >= SPIT_WINDUP && ticks() < SPIT_WINDUP + FLAME_TICKS; }
    @Override public boolean isPushable() { return !flies && super.isPushable(); }
    private boolean spared(LivingEntity e) { return e == this || e instanceof BoongalongEntity || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this) { @Override public boolean canUse() { return isInWater() && super.canUse(); } });   // in lava it swims
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, BoongalongEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the fight ---
    /** On land it comes at its prey from its own side, charges, spits and bites; from the lava, it leaps. */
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
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE, firm = onGround() && !isInLava(), another = anotherSpits(target);
            if (free && lurks()) {
                if (sees && to.horizontalDistance() >= LEAP_NEAR * size && to.horizontalDistance() <= LEAP_FAR && off(to) < 70 && way(target) > 0) { act(COIL); return; }
                close(target, 0.8); return;   // unhurried, not to be noticed
            }
            if (free && sees && firm && !another && flameCooldown <= 0 && distance <= FLAME_RANGE && distance >= 1.5 && off(to) < 60 && random.nextInt(4) == 0) { act(SPIT); return; }
            if (free && sees && firm && !another && chargeCooldown <= 0 && distance >= CHARGE_NEAR && distance <= CHARGE_FAR && off(to) < 40 && random.nextInt(5) == 0
                    && Math.abs(to.y) < 1.2 && !friendAhead(to) && CloseIn.straight(BoongalongEntity.this, target)) { act(BRACE); return; }
            boolean reaches = at.z - wide < BITE_FAR + 0.35 && at.z > 0.3 && at.y > -0.8 && at.y < BITE_HIGH + 0.8 && Math.abs(at.x) - wide < 0.6;
            if (free && firm && far > TOO_NEAR && distance < 8 && surround(target, another)) return;
            if (far > (free ? 1.25 : 1.6)) close(target, free ? 1.2 : 0.7); else { halt(); face(to, 16); }
            if (free && strikeCooldown <= 0 && sees && reaches && (onGround() || isInLava() || isInWater())) act(BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(BoongalongEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
            else getNavigation().setSpeedModifier(speed);
        }
        /** Round its prey to its own side of it, or, while another one spits, waiting there. False: it may go straight at it. */
        private boolean surround(LivingEntity target, boolean waits) {
            Vec3 off = position().subtract(target.position()); float now = (float) (Mth.atan2(off.z, off.x) * Mth.RAD_TO_DEG);
            if (--flankTicks <= 0) { flankTicks = 10; flank = side(target, now); }
            float turn = Mth.wrapDegrees(flank - now); double size = size(), far = off.horizontalDistance() / size;
            if (!waits && Math.abs(turn) < 35) return false;
            if (waits && Math.abs(turn) < 12 && Math.abs(far - RING) < 0.6) { halt(); face(off.scale(-1), 12); return true; }
            double angle = (now + Mth.clamp(turn, -40, 40)) * Mth.DEG_TO_RAD, r = (far > RING + 1.5 ? far - 1.5 : RING) * size;
            if (getNavigation().isDone() || tickCount % 5 == 0) getNavigation().moveTo(target.getX() + Math.cos(angle) * r, target.getY(), target.getZ() + Math.sin(angle) * r, 1.2);
            return !getNavigation().isDone();   // with no way round, straight at it
        }
        /** Its own side of its prey, in degrees: the first of the pack stays where it is, and the others share out the rest of the circle as they come. */
        private float side(LivingEntity target, float now) {
            List<BoongalongEntity> pack = pack(target); if (pack.isEmpty()) return now;
            pack.add(BoongalongEntity.this); pack.sort(Comparator.comparingInt(BoongalongEntity::getId));
            BoongalongEntity first = pack.removeFirst(); if (first == BoongalongEntity.this) return now;
            float from = angle(first, target); pack.sort(Comparator.comparingDouble(e -> Mth.positiveModulo(angle(e, target) - from, 360F)));
            return from + (pack.indexOf(BoongalongEntity.this) + 1) * 360F / (pack.size() + 1);
        }
    }
    private static float angle(BoongalongEntity beast, LivingEntity target) { return (float) (Mth.atan2(beast.getZ() - target.getZ(), beast.getX() - target.getX()) * Mth.RAD_TO_DEG); }
    /** The others after the same prey. */
    private List<BoongalongEntity> pack(LivingEntity target) { return new ArrayList<>(level().getEntitiesOfClass(BoongalongEntity.class, getBoundingBox().inflate(PACK), e -> e != this && e.isAlive() && e.getTarget() == target)); }
    private boolean anotherSpits(LivingEntity target) { for (BoongalongEntity other : pack(target)) if (other.action() == SPIT) return true; return false; }
    /** Whether one of its own is in the way of its charge. */
    private boolean friendAhead(Vec3 to) {
        AABB way = getBoundingBox().expandTowards(to.x, 0, to.z); Vec3 dir = to.multiply(1, 0, 1).normalize();
        for (BoongalongEntity other : level().getEntitiesOfClass(BoongalongEntity.class, way, e -> e != this && e.isAlive())) {
            Vec3 off = other.position().subtract(position()); double along = off.dot(dir);
            if (along > 0 && off.subtract(dir.scale(along)).horizontalDistance() < 1.3) return true;
        }
        return false;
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
        switch (action) {
            case BITE -> { aimBite(getTarget()); playSound(UCDM.BOONGALONG_OPEN.get(), 0.8F, pitch()); }
            case SPIT -> { halt(); sent.clear(); stream = Vec3.ZERO; playSound(UCDM.BOONGALONG_KINDLE.get(), 1.6F, pitch()); }
            case BRACE -> { halt(); playSound(UCDM.BOONGALONG_BRACE.get(), 1.2F, pitch()); }
            case CHARGE, LEAP -> struck.clear();
            case COIL -> halt();
            default -> { }
        }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (flameCooldown > 0) flameCooldown--;
        if (chargeCooldown > 0) chargeCooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        LivingEntity target = getTarget();
        if (target == null) alert = false;
        else if (!alert) { alert = true; if (action() == NONE) { level().broadcastEntityEvent(this, CALL_EVENT); playSound(UCDM.BOONGALONG_ROAR.get(), 1.3F, pitch()); } }
        int action = action();
        entityData.set(LURKS, isInLava() && target != null && target.isAlive() && !target.isInLava() && (action == NONE && leapCooldown == 0 || action == COIL) && target.position().subtract(position()).horizontalDistance() > 1.6 * size());
        if (action == NONE) { flies = false; return; }
        actionTicks++;
        switch (action) {
            case BITE -> {
                if (target != null && actionTicks <= BITE_LOCK) { face(target.position().subtract(position()), 14); aimBite(target); }
                if (actionTicks == BITE_HIT) snap(server);
                if (actionTicks >= BITE_TICKS) { strikeCooldown = 3; act(NONE); }
            }
            case SPIT -> { blow(server, target); if (actionTicks >= SPIT_TICKS) { flameCooldown = FLAME_COOLDOWN + random.nextInt(40); act(NONE); } }
            case BRACE -> {
                if (target != null && target.isAlive()) face(target.position().subtract(position()), 10);
                if (actionTicks >= BRACE_TICKS) { act(CHARGE); playSound(UCDM.BOONGALONG_ROAR.get(), 1, pitch() * 1.12F); }
            }
            case CHARGE -> chargeTick(server, target);
            case TOSS -> { if (actionTicks >= TOSS_TICKS) act(NONE); }
            case COIL -> {
                if (target == null || !target.isAlive()) { act(NONE); return; }
                face(target.position().subtract(position()), 14);
                if (actionTicks >= COIL_TICKS) leapAt(target);
            }
            case LEAP -> {
                if (actionTicks > 5 && (isInLava() || isInWater()) || horizontalCollision && actionTicks > 1 || actionTicks > flight() + 60) { flies = false; act(NONE); }
                else if (onGround() && actionTicks > 1) { flies = false; setDeltaMovement(Vec3.ZERO); act(LAND); catches(server); }
                else if (actionTicks > 4 && actionTicks < flight() - 3) catches(server);   // whoever is in its way
            }
            default -> { if (actionTicks >= LAND_TICKS) act(NONE); }
        }
    }

    // --- the bite ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut on what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.BOONGALONG_BITE.get(), 1, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) hit(victim);
    }
    private boolean hit(LivingEntity victim) { victim.invulnerableTime = 0; return doHurtTarget(victim); }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.4, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 0.95, 0.3)), e);
            return false;
        });
    }

    // --- the charge ---
    /** Head down, fangs ahead, hardly turning: who it catches flies, and who steps aside sees it run past. */
    private void chargeTick(ServerLevel server, @Nullable LivingEntity target) {
        if (target != null && target.isAlive()) { Vec3 to = target.position().subtract(position()); if (off(to) < 80) face(to, (float) CHARGE_TURN); }
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        List<LivingEntity> victims = within(server, 0.75, point("boca"), new Vec3(0, 0.7, 1.1)); victims.removeIf(struck::contains);
        if (!victims.isEmpty()) {
            playSound(UCDM.BOONGALONG_TOSS.get(), 1.3F, pitch());
            for (LivingEntity victim : victims) { struck.add(victim); if (hit(victim)) toss(victim, ahead); }
            endCharge(TOSS); return;
        }
        if (actionTicks >= CHARGE_TICKS || horizontalCollision && actionTicks > 2 || !onGround() && getDeltaMovement().y < -0.35 || !safe(ahead)) { endCharge(NONE); return; }
        setDeltaMovement(ahead.x * CHARGE_SPEED * Math.sqrt(size()), getDeltaMovement().y, ahead.z * CHARGE_SPEED * Math.sqrt(size())); hasImpulse = true;
        if (actionTicks % 5 == 1) playSound(UCDM.BOONGALONG_GALLOP.get(), 0.7F, pitch() * (0.9F + random.nextFloat() * 0.2F));
    }
    private void endCharge(int next) { chargeCooldown = CHARGE_COOLDOWN + random.nextInt(CHARGE_LUCK); setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2)); act(next); }
    private void toss(LivingEntity victim, Vec3 ahead) {
        double k = 1 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (k <= 0) return;
        victim.setDeltaMovement(ahead.x * 0.32 * k, TOSS_UP * k, ahead.z * 0.32 * k); victim.hasImpulse = true; victim.hurtMarked = true; victim.setOnGround(false);
    }
    /** Ground, or lava, no more than three blocks below where it is about to be. */
    private boolean safe(Vec3 ahead) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(ahead.scale(1.2)).add(0, 1.1, 0)).mutable();
        for (int down = 0; down < 5; down++, pos.move(Direction.DOWN)) {
            BlockState state = level().getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA) || !state.getCollisionShape(level(), pos).isEmpty()) return true;
            if (!state.getFluidState().isEmpty()) return false;
        }
        return false;
    }

    // --- the leap out of the lava ---
    /** Leaps right to where that is now, however far it moves in the meantime. */
    public void leapAt(LivingEntity target) {
        int flight = way(target); if (flight == 0) flight = flight(landing(target));   // something got in the way as it coiled: it runs into it
        Vec3 to = landing(target).subtract(position());
        aimed = target.position(); entityData.set(FLIGHT, flight); leapCooldown = LEAP_COOLDOWN;
        act(LEAP); lockedYaw = yaw(target.position().subtract(position()));
        setDeltaMovement(speed(to, flight)); hasImpulse = true; flies = true; setOnGround(false); horizontalCollision = false;
        playSound(UCDM.BOONGALONG_LEAP.get(), 1.4F, pitch());
        if (level() instanceof ServerLevel server) {
            double top = getY() + getFluidHeight(FluidTags.LAVA);
            server.sendParticles(ParticleTypes.LAVA, getX(), top + 0.1, getZ(), 16, 0.6 * size(), 0.1, 0.6 * size(), 0); server.sendParticles(ParticleTypes.FLAME, getX(), top + 0.2, getZ(), 14, 0.5 * size(), 0.1, 0.5 * size(), 0.06);
        }
    }
    /** Just short of it, so that its jaws shut on it as it lands. */
    private Vec3 landing(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double flat = Math.max(0.01, to.horizontalDistance()), k = Math.max(0, flat - 1.35 * size() - target.getBbWidth() / 2) / flat;
        return position().add(to.x * k, to.y, to.z * k);
    }
    /** The farther, the longer it is in the air, and the higher it goes. */
    private int flight(Vec3 at) { return (int) Math.round(11 + 0.6 * at.subtract(position()).horizontalDistance() + Math.max(0, at.y - getY()) * 1.6); }
    /** The speed it takes off with to be there in so many ticks: a hair lower, so that it touches the ground on that tick and not on the next. */
    private static Vec3 speed(Vec3 to, int flight) { return new Vec3(to.x / flight, (to.y - SINK) / flight + GRAVITY * (flight - 1) / 2, to.z / flight); }
    /** How many ticks it takes to leap at that without running into anything: higher over the shore, lower under a ceiling. 0 if there is no way. */
    private int way(LivingEntity target) {
        if (!target.onGround() && target.getY() > getY() + 4) return 0;
        Vec3 at = landing(target); int flight = flight(at);
        for (int more : new int[]{0, 4, 8, -3, -5}) if (clear(at.subtract(position()), flight + more)) return flight + more;
        return 0;
    }
    private boolean clear(Vec3 to, int flight) {
        Vec3 v = speed(to, flight); AABB box = getBoundingBox().deflate(0.05); double up = 0;
        for (int t = 1; t <= flight - 2; t++) { up += v.y - GRAVITY * (t - 1); if (!level().noBlockCollision(this, box.move(v.x * t, up + 0.05, v.z * t))) return false; }
        return true;
    }
    /** The jaws, on all that is in front of it: as much as a bite, once each. */
    private void catches(ServerLevel server) {
        boolean lands = action() == LAND;
        List<LivingEntity> victims = within(server, 0.75, point("boca"), point("goela"), new Vec3(0, 0.8, 1.3)); victims.removeIf(e -> !lands && e.distanceToSqr(aimed) < 1 || !struck.add(e));
        if (!victims.isEmpty() || lands) playSound(UCDM.BOONGALONG_BITE.get(), 1.2F, pitch() * 0.94F);
        for (LivingEntity victim : victims) hit(victim);
    }

    // --- the stream of fire ---
    public static double flameRadius(double along) { return 0.17 + 0.1 * along; }
    private double range() { return FLAME_RANGE * Math.max(0.4, size()); }
    /** Its mouth, in the world. */
    public Vec3 mouth() { return onWorld(point("boca")); }
    /** Until the fire comes out it aims at its prey; from then on it only turns slowly after it. */
    private void blow(ServerLevel server, @Nullable LivingEntity target) {
        Vec3 mouth = mouth(), way = stream;
        Vec3 want = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.45, 0).subtract(mouth).normalize() : way.lengthSqr() > 0 ? way : BodyPart.offset(yBodyRot, 0, -0.2, 1).normalize();
        if (actionTicks <= SPIT_WINDUP - 2 || way.lengthSqr() == 0) { way = want; face(want, 10); }
        else {
            double off = Math.acos(Mth.clamp(way.dot(want), -1, 1));
            if (off > 1e-3) way = way.lerp(want, Math.min(1, FLAME_TURN * Mth.DEG_TO_RAD / off)).normalize();
            face(way, 3);
        }
        stream = way;
        Vec3 at = mouth.add(way.scale(range())).subtract(position()); entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z));
        if (actionTicks <= SPIT_WINDUP || actionTicks > SPIT_WINDUP + FLAME_TICKS) return;
        if (actionTicks == SPIT_WINDUP + 1) playSound(UCDM.BOONGALONG_SPIT.get(), 1.5F, pitch());
        if (actionTicks % 10 == 1) playSound(UCDM.BOONGALONG_FLAME.get(), 1.3F, pitch());
        send(reach(mouth, way));
        if (actionTicks % 2 == 0) burn(server, mouth);
    }
    /** How far the fire flies that way: until a block stops it. */
    private Vec3 reach(Vec3 mouth, Vec3 way) {
        HitResult hit = level().clip(new ClipContext(mouth, mouth.add(way.scale(range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return way.scale(hit.getType() == HitResult.Type.MISS ? range() : Math.max(0.3, hit.getLocation().distanceTo(mouth)));
    }
    private void send(Vec3 way) { sent.addFirst(way); while (sent.size() > FLAME_RANGE / FLAME_SPEED + 2) sent.removeLast(); }
    /** One puff: 3 damage and fire to everything in its stream, whatever its invulnerability frames, but nothing through a shield or Fire Resistance; and now and then the ground it reaches catches fire. */
    private void burn(ServerLevel server, Vec3 mouth) {
        List<Vec3> ways = List.copyOf(sent); double far = Math.min(range(), ways.size() * FLAME_SPEED);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(FLAME_RANGE + 1.5), e -> e.isAlive() && !spared(e))) {
            AABB body = victim.getBoundingBox();
            for (double along = 0; along <= far; along += 0.25) {
                Vec3 way = ways.get(Math.min(ways.size() - 1, (int) (along / FLAME_SPEED)));
                if (along > way.length() + 0.25) break;
                double wide = flameRadius(along);
                if (body.distanceToSqr(mouth.add(way.normalize().scale(along))) > wide * wide) continue;
                if (Breath.walled(this, mouth, victim)) break;
                if (Jets.fireStopped(victim, mouth)) break;
                victim.invulnerableTime = 0;
                PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), FLAME_DAMAGE, Release.FIRE);
                victim.igniteForSeconds(5);
                break;
            }
        }
        if (random.nextInt(3) != 0 || !server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        Vec3 way = ways.getFirst(), at = mouth.add(way.normalize().scale(Math.min(far, way.length()) * (0.5 + random.nextDouble() * 0.5)));
        for (int down = 0; down < 4; down++) {
            BlockPos pos = BlockPos.containing(at).below(down);
            if (server.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP) && !Jets.shelters(server, pos, mouth)) { server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos)); break; }
        }
    }

    // --- where things are ---
    private Vec3 onWorld(Vec3 at) { Vec3 to = at.scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    /** How far into the animation of the leap it is, in seconds: its flight lasts as long as it must. */
    public static float leapTime(int action, float ticks, int flight) { return action == COIL ? Math.min(ticks, COIL_TICKS) / 20 : action == LEAP ? 0.4F + 0.9F * Mth.clamp(ticks / flight, 0, 1) : ticks < 0 ? 1.3F + 0.9F * ticks / flight : 1.3F + Math.min(ticks, 10) / 20; }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim.x).lerp(PATHS.at("bite_up", name, t), aim.y); }
        if (action == SPIT) return PATHS.at("spit", name, t);
        if (action == BRACE) return PATHS.at("brace", name, t);
        if (action == CHARGE) return PATHS.at("ram", name, t);
        if (action == TOSS) return PATHS.at("toss", name, t);
        if (action >= COIL) return PATHS.at("leap", name, leapTime(action, t, flight()) * 20);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(lurks() ? "lurk" : swims() ? "swim" : moved > 0.025 ? "run" : moved > 0.0016 ? "walk" : "idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && Math.max(getFluidHeight(FluidTags.LAVA), getFluidHeight(FluidTags.WATER)) > 0.45 * size(); }

    // --- moving ---
    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !flies && !isInLava()) { super.travel(input); return; }
        fallDistance = 0;
        if (flies) { move(MoverType.SELF, getDeltaMovement()); setDeltaMovement(getDeltaMovement().subtract(0, GRAVITY, 0)); calculateEntityAnimation(false); return; }
        Breath.lavaSwim(this, input, 1.6F);
        Vec3 v = getDeltaMovement(); double deep = (lurks() ? SUNK : AFLOAT) * size();
        boolean out = horizontalCollision && input.horizontalDistanceSqr() > 0;   // over the edge
        setDeltaMovement(v.x, out ? 0.25 : Mth.lerp(0.35, v.y, Mth.clamp((getFluidHeight(FluidTags.LAVA) - deep) * 0.3, -0.15, 0.15)), v.z);
        calculateEntityAnimation(false);
    }
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (isDeadOrDying()) return;   // it falls as it was
                if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), action() == LEAP ? 30 : 20); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() > BITE || locked()) { yBodyRot = action() == LEAP ? Mth.approachDegrees(yBodyRot, lockedYaw, 36) : lockedYaw; setYRot(yBodyRot); }
                else if (isAggressive()) yBodyRot = getYRot();
                else super.clientTick();
            }
        };
    }
    @Override public boolean fireImmune() { return true; }

    // --- every tick ---
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); else flies = false; } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }

    // --- client: what the renderer needs ---
    /** How its mouth points at what it burns, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, landed = -100;
    private int shown, body, bodyStarted = -100, blink = 40, sinceFire = 100;
    private boolean falling;
    private float stride, strideO, pace, paceO, gait, gaitO, swim, swimO, lurk, lurkO, air, airO, far, farO, high, highO, whole, wholeO, ram, ramO;
    /** How far along its step it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 on its feet, 1 swimming, 1 lying in wait, 1 falling, 1 leaping or about to charge, 1 charging. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float lurk(float partial) { return Mth.lerp(partial, lurkO, lurk); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float whole(float partial) { return Mth.lerp(partial, wholeO, whole); }
    public float ram(float partial) { return Mth.lerp(partial, ramO, ram); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    public float sinceFire(float partial) { return sinceFire + partial; }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= SHUT : blink < 3 || tickCount - hurtStarted < 5 && tickCount >= hurtStarted; }
    /** What it is doing with its head, or did last; and with all of its body, and since when. */
    public int shown() { return shown; }
    public int body() { return body; }
    public int bodyStarted() { return bodyStarted; }
    public static int length(int action) { return LENGTHS[action]; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (whole(shown)) { body = shown; bodyStarted = tickCount; }
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void handleEntityEvent(byte id) { if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; swimO = swim; lurkO = lurk; airO = air; farO = far; highO = high; wholeO = whole; ramO = ram;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.25F); high = Mth.approach(high, bite.y, 0.25F); }
        fireTick(action, t);
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 40 + random.nextInt(90);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean all = whole(action), liquid = swims(), up = !onGround() && !liquid && !all && !isDeadOrDying();
        whole = Mth.approach(whole, all ? 1 : 0, all ? 0.34F : 0.25F);
        ram = Mth.approach(ram, action == CHARGE ? 1 : 0, 0.34F);
        swim = Mth.approach(swim, liquid ? 1 : 0, 0.12F); lurk = Mth.approach(lurk, lurks() ? 1 : 0, 0.08F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.18F : 0.34F);
        if (up && climbed < -0.3F) falling = true; else if (onGround()) { if (falling) { landed = tickCount; dust(1); } falling = false; } else if (liquid || all) falling = false;
        if (action == LAND && t == LAG && isAlive()) dust(1.2F);
        if (action == BRACE && isAlive() && (t == 5 || t == 10) || action == CHARGE && isAlive() && t % 4 == 0) dust(0.35F);
        pace = Mth.approach(pace, all ? 0 : onGround() ? Math.min(1, moved / 0.04F) : pace > 0.05F ? pace - 0.04F : 0, 0.2F);
        gait = Mth.approach(gait, moved > 0.15F ? 1 : 0, 0.14F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        if (!all) stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (!isAlive()) return;
        if (isInLava()) {
            double top = getY() + getFluidHeight(FluidTags.LAVA) + 0.05; Vec3 wake = BodyPart.offset(yBodyRot, (random.nextDouble() - 0.5) * 0.7 * size(), 0, (random.nextDouble() * 1.8 - 0.9) * size());
            if (random.nextInt(lurks() ? 9 : 4) == 0) level().addParticle(ParticleTypes.LAVA, getX() + wake.x, top, getZ() + wake.z, 0, 0, 0);
            if (moved > 0.03F && random.nextInt(2) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getX() + wake.x, top, getZ() + wake.z, 0, 0.02, 0);
        } else if (random.nextInt(14) == 0) { Vec3 tip = onWorld(point("cauda2")); level().addParticle(ParticleTypes.SMALL_FLAME, tip.x, tip.y + 0.35 * size(), tip.z, 0, 0.02, 0); }
    }
    /** Sparks along its sail as it lights up, embers between its teeth, and where the fire goes. */
    private void fireTick(int action, int t) {
        boolean mine = action == SPIT && isAlive(), aims = mine && t > SPIT_WINDUP - 8 && t < SPIT_WINDUP + FLAME_TICKS + 2;
        Vector3f aim = entityData.get(AIM); Vec3 at = position().add(aim.x, aim.y, aim.z);
        ray.tick(aims, aims && aim.lengthSquared() > 0 ? at : null);
        sinceFire++;
        if (spitting() && isAlive() && aim.lengthSquared() > 0) {
            Vec3 mouth = ray.throat != null ? ray.throat : mouth(); sinceFire = 0; send(reach(mouth, at.subtract(mouth).normalize()));
            Vec3 end = mouth.add(sent.getFirst());
            level().addParticle(random.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.FLAME, end.x + random.nextGaussian() * 0.35, end.y + 0.15, end.z + random.nextGaussian() * 0.35, random.nextGaussian() * 0.03, 0.04 + random.nextDouble() * 0.04, random.nextGaussian() * 0.03);
        } else if (sinceFire > FLAME_RANGE / FLAME_SPEED) sent.clear();
        if (mine && t < SPIT_WINDUP) {
            Vec3 up = onWorld(point("vela")), along = BodyPart.offset(yBodyRot, 0, 0, (random.nextDouble() * 1.8 - 0.9) * size());
            level().addParticle(t % 2 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, up.x + along.x, up.y + (t / (double) SPIT_WINDUP - 0.6) * 0.9 * size(), up.z + along.z, 0, 0.03, 0);
            if (t > 6) { Vec3 lips = mouth(); level().addParticle(ParticleTypes.SMOKE, lips.x, lips.y, lips.z, 0, 0.02, 0); }
        }
    }
    private void dust(float level) {
        if (level >= 1 && !isSilent()) level().playLocalSound(getX(), getY(), getZ(), UCDM.BOONGALONG_FALL.get(), SoundSource.HOSTILE, 0.8F * level, pitch(), false);
        BlockState under = getBlockStateOn(); if (under.isAir() || !under.getFluidState().isEmpty()) return;
        for (int i = 0; i < 14 * level; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.5 + random.nextDouble() * 0.4) * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.12, 0.1, Math.sin(a) * 0.12); }
    }

    /** Its legs slide out from under it, its belly hits the ground, and the last light goes out of its sail. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && deathTime == FALLS) {
            level().playLocalSound(getX(), getY(), getZ(), UCDM.BOONGALONG_FALL.get(), SoundSource.HOSTILE, 1.2F, 0.8F * pitch(), false);
            for (int i = 0; i < 12; i++) level().addParticle(ParticleTypes.POOF, getX() + random.nextGaussian() * 0.6, getY() + 0.1, getZ() + random.nextGaussian() * 0.6, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
        }
        if (level().isClientSide && deathTime > 14 && deathTime < 42 && deathTime % 3 == 0) {
            Vec3 at = onWorld(point("vela")), along = BodyPart.offset(yBodyRot, 0, 0, (random.nextDouble() * 1.6 - 0.8) * size());
            level().addParticle(ParticleTypes.SMOKE, at.x + along.x, at.y, at.z + along.z, 0, 0.03, 0);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** Crimson forests and nether wastes. */
    public static boolean canSpawn(EntityType<BoongalongEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
    }
    /** Just out of the egg (see {@link Hatchling}) its voice is a small one. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    @Override protected SoundEvent getAmbientSound() { return action() == NONE ? UCDM.BOONGALONG_IDLE.get() : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.BOONGALONG_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.BOONGALONG_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.BOONGALONG_STEP.get(), 0.4F, pitch() * (0.9F + random.nextFloat() * 0.2F)); }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    @Override public int getAmbientSoundInterval() { return 160; }
    /** Its neck, its tail and its sail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.2 * size(), 1.5 * size(), 2.2 * size()); }
}
