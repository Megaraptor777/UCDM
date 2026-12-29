package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Ice Lurker: a frost-blue Lurker of the frozen biomes, out at night in packs of up to eight, with the animations of its own model
 * (Recursos/ice_lurker). Its neck coils back and darts out, and the bite hurts and freezes when the jaws shut, where they shut (15
 * damage); whoever is right under its chest it rends with one hand and then with the other (7 each). Before it breathes its throat and
 * its crests light up for 0.8 seconds; then, for 2, a stream of ice comes out of its mouth and turns only slowly after its prey (3
 * damage every 2 ticks, through invulnerability frames; half to whoever wears a piece of leather). Walls, shields and Cold Blood stop it, it
 * never harms another Ice Lurker, and no more than two of them breathe on the same prey at once. It climbs with its belly against the
 * wall, and breathes hanging from it. Its head, neck and abdomen can be hit too. It neither slips on ice nor sinks in powder snow, and
 * is immune to poison, slowness and freezing; fire hurts it half as much again, and catching fire cuts its breath short.
 */
public class IceLurkerEntity extends ElementalLurkerEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "frozen_biomes"));
    public static final float BREATH_DAMAGE = 3, CLAW_DAMAGE = 7, FIRE_WEAKNESS = 1.5F;
    /** Its breath: how fast it flies, in blocks a tick, and how fast it turns after its prey, in degrees a tick. */
    public static final double FROST_SPEED = 0.9, FROST_TURN = 1.3;
    /** How many of a pack breathe on the same prey at once. */
    public static final int BREATHERS = 2;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 8, BITE_HIT = 11, BITE_TICKS = 22;
    /** Ticks. The claws: one hand rends, the other starts, it rends, it is over. */
    public static final int CLAW_HIT = 9, CLAW_NEXT = 12, CLAW_TICKS = 32;
    /** Ticks. The breath: the throat lights up, the ice comes out for {@link #BREATH_TICKS}, it is over. */
    public static final int BREATH_WINDUP = 16, BREATH_LENGTH = 66;
    /** Ticks: its belly and its head hit the ground, its legs have curled up and the frost starts to cover it, and it shatters. */
    public static final int FALLS = 13, HEAD_FALLS = 25, FREEZES = 34, DEATH_TICKS = 64;
    /** Ticks: how long one breath in and out takes when it does nothing else, as in its {@code idle}. */
    private static final int BREATHES = 80;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 2.41, BITE_FAR = 3.41, BITE_LOW = 0.93, BITE_HIGH = 3.58, BITE_UP = 2.86, JAWS = 1;
    /** What it is doing: CLAW starts with its right hand, CLAW + 1 with the left. */
    public static final int NONE = 0, BITE = 1, CLAW = 2, BREATH = 4;
    /** On a wall it is drawn that far towards it, and up. */
    public static final double WALL_AHEAD = 1.2, WALL_UP = 2.3;
    private static final int[] LENGTHS = {0, BITE_TICKS, CLAW_TICKS, CLAW_TICKS, BREATH_LENGTH};
    private static final byte CALL_EVENT = 74;
    private static final ModelPaths PATHS = new ModelPaths("ice_lurker");
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as the bite begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(IceLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** Where it breathes, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(IceLurkerEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(IceLurkerEntity.class, EntityDataSerializers.INT);
    /** It is about to run into a wall that it means to climb: it rears up before its head touches it. */
    private static final EntityDataAccessor<Boolean> REARS = SynchedEntityData.defineId(IceLurkerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca", "pescoco", "colo", "abdomen1", "abdomen2", "abdomen3"};
    private final BodyPart[] parts = {new BodyPart(this, 0.95F, 0.85F), new BodyPart(this, 0.75F, 1.1F), new BodyPart(this, 1.2F, 1.2F), new BodyPart(this, 1.15F, 1), new BodyPart(this, 1.35F, 1.25F), new BodyPart(this, 1.15F, 1)};

    private int actionTicks, breathCooldown = 40, strikeCooldown;
    private boolean otherHand;
    private float lockedYaw;
    /** Which way it blows; and, on both sides, where it was blown on each tick, newest first: the ice flies on that way. */
    private Vec3 stream = Vec3.ZERO;
    public final ArrayDeque<Vec3> sent = new ArrayDeque<>();
    /** 0 on the ground, 1 with its belly against a wall; and which way that wall is. */
    private float wall, wallO;
    @Nullable private Direction wallSide;
    private int slips;

    public IceLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.POWDER_SNOW, 0); setPathfindingMalus(PathType.DANGER_POWDER_SNOW, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.MOVEMENT_SPEED, 0.43)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(AIM, new Vector3f()).define(ACTION, NONE).define(REARS, false);
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    private static boolean claws(int action) { return action == CLAW || action == CLAW + 1; }
    /** Which hand rends first, and which one second. */
    public static String hand(int action, boolean second) { return action == CLAW != second ? "_d" : "_e"; }
    /** Whether the ice is coming out of its mouth. */
    public boolean breathing() { return action() == BREATH && ticks() >= BREATH_WINDUP && ticks() < BREATH_WINDUP + BREATH_TICKS; }
    private boolean spared(LivingEntity e) { return e == this || kin(e) || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    // --- the fight ---
    @Override protected void fightGoals() { goalSelector.addGoal(2, new FightGoal()); }
    /** Runs straight up to its prey and stays on it, striking as it goes; from a little farther away, if it can see it and it is its turn, it breathes. */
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
            if (action() == BREATH || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide;
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE;
            boolean firm = onGround() || isInWater();   // stopping to strike as it hangs from the edge of a wall, it would fall all the way down
            if (free && (firm && wall == 0 && far > 1.6 && off(to) < 45 || wall == 1) && breathCooldown == 0 && !isOnFire() && sees && distanceTo(target) <= BREATH_RANGE * size && random.nextInt(4) == 0 && itsTurn(target)) { act(BREATH); return; }
            if (far > (free ? 1.9 : 2.5) || overhead(target) || !firm) {   // (stopping as it comes over the edge of a wall, it would slip back down)
                double speed = free ? 1 : 0.6;
                if (overhead(target) || !firm || CloseIn.straight(IceLurkerEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
                else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
                else getNavigation().setSpeedModifier(speed);
            } else { halt(); if (wall == 0) face(to, 14); }
            if (!free || !firm || strikeCooldown > 0 || !sees) return;
            double ahead = at.z - wide, aside = Math.abs(at.x) - wide;
            if (ahead < 1.5 && at.z > -0.2 && at.y > -1 && at.y < 2.6 && aside < 1.1) { act(otherHand ? CLAW + 1 : CLAW); otherHand = !otherHand; }
            else if (ahead < BITE_FAR + 0.5 && at.z > 0.6 && at.y > -1 && at.y < BITE_HIGH + 1 && aside < 0.8) act(BITE);
        }
        /** On top of what it is at the foot of, out of its reach: up it goes. */
        private boolean overhead(LivingEntity target) { return target.getY() - getY() > (BITE_HIGH + 0.6) * size() && target.position().subtract(position()).horizontalDistance() < 6 * size(); }
    }
    /** Whether fewer than {@link #BREATHERS} others are breathing on that prey. */
    private boolean itsTurn(LivingEntity target) {
        return level().getEntitiesOfClass(IceLurkerEntity.class, target.getBoundingBox().inflate(32), o -> o != this && o.action() == BREATH && o.getTarget() == target).size() < BREATHERS;
    }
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
    /** Its blow is on its way: it no longer turns after its prey. */
    private boolean locked() {
        int action = action(), t = ticks();
        return action == BITE && t > BITE_LOCK && t <= BITE_HIT + 2 || claws(action) && (t > CLAW_HIT - 3 && t <= CLAW_HIT + 1 || t > CLAW_NEXT + CLAW_HIT - 3 && t <= CLAW_NEXT + CLAW_HIT + 2);
    }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action == BREATH) { halt(); sent.clear(); stream = Vec3.ZERO; playSound(UCDM.ICE_LURKER_INHALE.get(), 2, pitch()); }
        else if (action == BITE) { aimBite(getTarget()); playSound(UCDM.ICE_LURKER_OPEN.get(), 1.3F, pitch()); }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (breathCooldown > 0) breathCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        if (action == BITE) {
            if (target != null && actionTicks <= BITE_LOCK) { if (wall == 0) face(target.position().subtract(position()), 12); aimBite(target); }
            if (actionTicks == BITE_HIT) snap(server);
        } else if (claws(action)) {
            if (target != null && !locked() && actionTicks < CLAW_NEXT + CLAW_HIT && wall == 0) face(target.position().subtract(position()), 14);
            if (actionTicks == CLAW_HIT || actionTicks == CLAW_NEXT + CLAW_HIT) rend(server, hand(action, actionTicks > CLAW_NEXT));
        } else if (isOnFire()) { choke(server); return; }
        else blow(server, target);
        if (actionTicks < LENGTHS[action]) return;
        if (action == BREATH) rest(); else strikeCooldown = 2;
        entityData.set(ACTION, NONE);
    }
    private void rest() { breathCooldown = BREATH_COOLDOWN + random.nextInt(40); }
    /** It caught fire: the breath dies in its throat, in a puff of steam. */
    private void choke(ServerLevel server) {
        Vec3 at = lips(stream.lengthSqr() > 0 ? stream : BodyPart.offset(yBodyRot, 0, 0, 1));
        server.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.04);
        playSound(SoundEvents.FIRE_EXTINGUISH, 1.2F, 0.7F * pitch());
        rest(); entityData.set(ACTION, NONE);
    }

    // --- the bite and the claws ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut: 15 damage and frost to what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.ICE_LURKER_BITE.get(), 1.4F, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) {
            victim.invulnerableTime = 0;
            if (!doHurtTarget(victim)) continue;
            Vec3 at = onWorld(point("boca")); server.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.04);
        }
    }
    /** That hand comes down. */
    private void rend(ServerLevel server, String hand) {
        playSound(UCDM.ICE_LURKER_CLAW.get(), 1.4F, pitch() * (hand.equals("_d") ? 1 : 1.1F));
        for (LivingEntity victim : within(server, 1.1, point("mao" + hand), PATHS.at("claw" + hand, "mao" + hand, CLAW_HIT + 2), new Vec3(0, 1, 1.1))) {
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobAttack(this), CLAW_DAMAGE);
        }
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.5, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 1.5, 0.4)), e);
            return false;
        });
    }
    /** Every bite freezes. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) Breath.freeze(victim, 80);
        return hit;
    }

    // --- the breath ---
    public static double frostRadius(double along) { return 0.24 + 0.11 * along; }
    /** Whoever wears a piece of leather: the cold only half hurts them. */
    public static boolean warm(LivingEntity victim) { return !victim.canFreeze(); }
    /** Freezing, and by its fault: the victim knows who did it. */
    private DamageSource chill() { return new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FREEZE), this); }
    /** Between its lips, as its head turns to blow that way. */
    private Vec3 lips(Vec3 way) {
        boolean hangs = wall > 0.5F;
        return onWorld(hangs ? PATHS.at("climb", "pescoco", tickCount) : PATHS.at("breath", "cabeca", ticks())).add(way.normalize().scale((hangs ? 1.3 : 0.5) * size()));
    }
    /** Until the ice comes out it aims at its prey; from then on it only turns slowly after it. */
    private void blow(ServerLevel server, @Nullable LivingEntity target) {
        Vec3 way = stream, from = lips(way.lengthSqr() > 0 ? way : BodyPart.offset(yBodyRot, 0, 0, 1));
        Vec3 want = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.45, 0).subtract(from).normalize() : way.lengthSqr() > 0 ? way : BodyPart.offset(yBodyRot, 0, -0.4, 1).normalize();
        boolean aims = actionTicks <= BREATH_WINDUP - 2 || way.lengthSqr() == 0;
        if (aims) way = want;
        else {
            double off = Math.acos(Mth.clamp(way.dot(want), -1, 1));
            if (off > 1e-3) way = way.lerp(want, Math.min(1, FROST_TURN * Mth.DEG_TO_RAD / off)).normalize();
        }
        if (wall == 0) face(way, aims ? 10 : 3);
        stream = way;
        Vec3 mouth = lips(way), at = mouth.add(way.scale(BREATH_RANGE)).subtract(position());
        entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z));
        if (actionTicks <= BREATH_WINDUP || actionTicks > BREATH_WINDUP + BREATH_TICKS) return;
        if (actionTicks == BREATH_WINDUP + 1) playSound(UCDM.ICE_LURKER_BREATH.get(), 1.8F, pitch());
        if (actionTicks % 8 == 1) playSound(UCDM.ICE_LURKER_FROST.get(), 1.5F, pitch() * (0.95F + random.nextFloat() * 0.1F));
        send(reach(mouth, way));
        if (actionTicks % 2 == 0) chill(server, mouth);
    }
    /** How far the ice flies that way: until a block stops it. */
    private Vec3 reach(Vec3 mouth, Vec3 way) {
        HitResult hit = level().clip(new ClipContext(mouth, mouth.add(way.scale(BREATH_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return way.scale(hit.getType() == HitResult.Type.MISS ? BREATH_RANGE : Math.max(0.3, hit.getLocation().distanceTo(mouth)));
    }
    private void send(Vec3 way) {
        sent.addFirst(way);
        while (sent.size() > BREATH_RANGE / FROST_SPEED + 2) sent.removeLast();
    }
    /** One puff: 3 damage, half to whoever is warm, and frost, to everything in the stream, whatever its invulnerability frames, but nothing through a shield or Cold Blood. */
    private void chill(ServerLevel server, Vec3 mouth) {
        List<Vec3> ways = List.copyOf(sent);
        double far = Math.min(BREATH_RANGE, ways.size() * FROST_SPEED);
        DamageSource chill = chill();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(BREATH_RANGE + 1.5), e -> e.isAlive() && !spared(e))) {
            AABB body = victim.getBoundingBox();
            for (double along = 0.25; along <= far; along += 0.25) {
                Vec3 way = ways.get(Math.min(ways.size() - 1, (int) (along / FROST_SPEED)));
                if (along > way.length() + 0.25) break;
                double wide = frostRadius(along);
                if (body.distanceToSqr(mouth.add(way.normalize().scale(along))) > wide * wide) continue;
                if (Breath.walled(this, mouth, victim)) break;
                if (Jets.iceStopped(victim, mouth)) break;
                victim.invulnerableTime = 0;
                PrimordialEnergy.hurt(victim, chill, BREATH_DAMAGE * (warm(victim) ? 0.5F : 1), Release.ICE);
                Breath.freeze(victim, 40);
                break;
            }
        }
    }

    // --- the cold, and fire ---
    @Override public boolean canFreeze() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect); }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypeTags.IS_FREEZING) && super.hurt(source, source.is(DamageTypeTags.IS_FIRE) ? amount * FIRE_WEAKNESS : amount); }
    /** Its hoofs bite into the ice: what is slippery is not to it. */
    @Override public BlockPos getBlockPosBelowThatAffectsMyMovement() {
        BlockPos under = super.getBlockPosBelowThatAffectsMyMovement();
        return level().getBlockState(under).getFriction(level(), under, this) > 0.6F ? blockPosition() : under;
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
        Direction best = null; double most = -0.2; Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1); AABB body = getBoundingBox().deflate(0.05 * size(), 0, 0.05 * size()).setMinY(getY() + Math.min(1.6, getBbHeight() * 0.6));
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
        Direction side = to == null ? null : wallAhead(2);
        if (side == null) return false;
        Vec3 off = to.subtract(position()), v = position().subtract(xo, yo, zo);
        return off.x * side.getStepX() + off.z * side.getStepZ() > 3.4 && (horizontalCollision || v.x * side.getStepX() + v.z * side.getStepZ() > 0.12);
    }
    /** Holding on to the wall, still, to breathe from it. */
    @Override protected boolean clings() { return action() == BREATH && wall > 0 && wallSide != null && !onGround(); }
    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !clings()) { super.travel(input); return; }
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; calculateEntityAnimation(false);
    }
    private void wallTick() {
        wallO = wall;
        if (!level().isClientSide) entityData.set(REARS, rears());
        Direction side = !isAlive() ? null : isClimbing() && !onGround() ? wallAhead(0.3) : entityData.get(REARS) ? wallAhead(2.4) : null;
        if (side != null) { wallSide = side; slips = 0; }
        else if (wall > 0 && isAlive() && slips++ < 6 && wallAhead(0.6) == wallSide) side = wallSide;   // between running into it and climbing it
        wall = Mth.approach(wall, side != null ? 1 : 0, side != null ? 0.2F : 0.12F);
        if (wall == 0) wallSide = null;
    }
    public float wall(float partial) { return Mth.lerp(partial, wallO, wall); }

    // --- every tick ---
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (wallSide != null) { yBodyRot = Mth.approachDegrees(yBodyRot, wallSide.toYRot(), 18); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 75); }
                else if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 20); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() == BREATH || locked()) { yBodyRot = lockedYaw; setYRot(lockedYaw); }
                else if (isAggressive()) yBodyRot = getYRot();
                else super.clientTick();
            }
        };
    }
    @Override public void tick() {
        super.tick();
        wallTick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); } else clientTick();
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = climbed(point(PART_AT[i]));
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z);
        }
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet (or, on a wall, of where they would be). */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim.x).lerp(PATHS.at("bite_up", name, t), aim.y); }
        if (claws(action)) return t < CLAW_NEXT + 2 ? PATHS.at("claw" + hand(action, false), name, t) : PATHS.at("claw" + hand(action, true), name, t - CLAW_NEXT);
        if (action == BREATH && wall < 0.5F) return PATHS.at("breath", name, t);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(wall > 0.5F ? "climb" : swims() ? "swim" : moved > 0.04 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.WATER) > 0.6 * size(); }

    // --- client: what the renderer needs ---
    /** How its mouth points at what it breathes on, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, landed = -100;
    /** When its breath was cut short, and ticks since it last blew. */
    private int cut = -100, since = 100;
    private int shown, blink = 40;
    private boolean flying;
    private float stride, strideO, pace, paceO, gait, gaitO, grip, gripO, swim, swimO, air, airO, far, farO, high, highO;
    /** How far along its step it is, on the ground and on a wall. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float grip(float partial) { return Mth.lerp(partial, gripO, grip); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 on its feet, 1 swimming, 1 falling. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= FREEZES + 4 : blink < 3 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
    /** What it is doing, or was doing last; and, from 1 to 0, how much of it is left if it was cut short. */
    public int shown() { return shown; }
    public static int length(int action) { return LENGTHS[action]; }
    public float kept(float partial) { return cut < actionStarted ? 1 : Mth.clamp(1 - (tickCount - cut + partial) / 5, 0, 1); }
    public float sinceBreath(float partial) { return since + partial; }
    /** Where the ice comes out of. */
    public Vec3 mouth() { return ray.throat != null ? ray.throat : lips(BodyPart.offset(yBodyRot, 0, 0, 1)); }
    /** How much of it the frost has covered as it dies: 0 to 1. */
    public float frosted(float partial) { return isDeadOrDying() ? Mth.clamp((deathTime + partial - FREEZES) / 22, 0, 1) : 0; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide) return;
        if (action() == NONE) { if (shown == BREATH && tickCount - actionStarted < BREATH_LENGTH - 3) cut = tickCount; return; }
        shown = action(); actionStarted = tickCount;
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void handleEntityEvent(byte id) { if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; gripO = grip; swimO = swim; airO = air; farO = far; highO = high;
        if (action() == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.2F); high = Mth.approach(high, bite.y, 0.2F); }
        frostTick();
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 35 + random.nextInt(90);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean water = swims(), up = !onGround() && !water && wall == 0 && !isDeadOrDying();
        swim = Mth.approach(swim, water ? 1 : 0, 0.1F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.14F : 0.34F);
        if (up && climbed < -0.3F) flying = true; else if (onGround()) { if (flying) { landed = tickCount; thud(getX(), getZ(), 0.9F); } flying = false; } else if (water || wall > 0) flying = false;
        pace = Mth.approach(pace, onGround() ? Math.min(1, moved / 0.05F) : pace > 0.05F ? pace - 0.04F : 0, 0.15F);
        gait = Mth.approach(gait, moved > 0.2F ? 1 : 0, 0.12F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        grip += Mth.clamp(climbed, -1, 1) / PATHS.stride("climb");
        if (!isDeadOrDying() && random.nextInt(6) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.8), getY() + getBbHeight() * random.nextDouble(), getRandomZ(0.8), 0, -0.02, 0);
    }
    /** Its breath: frost gathers in its mouth before it, and where it goes; and, left in peace, the mist it breathes out. */
    private void frostTick() {
        boolean mine = action() == BREATH && isAlive(); int t = ticks();
        boolean aims = mine && t > BREATH_WINDUP - 7 && t < BREATH_WINDUP + BREATH_TICKS + 3;
        Vector3f aim = entityData.get(AIM); Vec3 at = position().add(aim.x, aim.y, aim.z);
        ray.tick(aims, aims && aim.lengthSquared() > 0 ? at : null);
        since++;
        if (breathing() && isAlive()) {
            Vec3 mouth = mouth(), way = at.subtract(mouth).normalize();
            since = 0; send(reach(mouth, way));
            Vec3 end = mouth.add(sent.getLast());
            for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, way.x * 0.5 + random.nextGaussian() * 0.06, way.y * 0.5 + random.nextGaussian() * 0.06, way.z * 0.5 + random.nextGaussian() * 0.06);
            level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, end.x + random.nextGaussian() * 0.5, end.y + 0.2, end.z + random.nextGaussian() * 0.5, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
        } else if (since > BREATH_RANGE / FROST_SPEED) sent.clear();
        if (!isAlive()) return;
        if (mine && t > 3 && t < BREATH_WINDUP) {   // it draws the cold in
            Vec3 mouth = mouth(), from = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(0.9 * size());
            level().addParticle(ParticleTypes.SNOWFLAKE, mouth.x + from.x, mouth.y + from.y, mouth.z + from.z, -from.x * 0.12, -from.y * 0.12, -from.z * 0.12);
        } else if (!mine) { int breath = tickCount % (isAggressive() ? BREATHES / 2 : BREATHES); if (breath > 28 && breath < 37 && breath % 2 == 0) nostrils(); }
    }
    private void nostrils() {
        Vec3 nose = point("nariz"), way = point("boca").subtract(point("goela")).normalize();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = onWorld(nose.add(0.1 * side, 0, 0)), out = onWorld(nose.add(way)).subtract(onWorld(nose)).scale(1 / size());
            level().addParticle(size() < 0.7F ? ParticleTypes.SNOWFLAKE : ParticleTypes.POOF, at.x, at.y, at.z, out.x * 0.05 + random.nextGaussian() * 0.006, out.y * 0.05 + 0.006, out.z * 0.05 + random.nextGaussian() * 0.006);
        }
    }
    private void thud(double x, double z, float volume) {
        level().playLocalSound(x, getY(), z, UCDM.ICE_LURKER_FALL.get(), SoundSource.HOSTILE, volume, pitch(), false);
        BlockState under = getBlockStateOn(); ParticleOptions dust = under.isAir() ? ParticleTypes.POOF : new BlockParticleOption(ParticleTypes.BLOCK, under);
        for (int i = 0; i < 16; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.6 + random.nextDouble() * 0.7) * size(); level().addParticle(dust, x + Math.cos(a) * r, getY() + 0.1, z + Math.sin(a) * r, Math.cos(a) * 0.12, 0.1, Math.sin(a) * 0.12); }
    }

    /** Its legs give way, its belly hits the ground and then its head; it curls up, shivers, freezes over and shatters. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) {
            if (deathTime == FALLS) thud(getX(), getZ(), 1.5F);
            if (deathTime == HEAD_FALLS) { Vec3 head = onWorld(point("cabeca")); thud(head.x, head.z, 0.9F); }
            if (deathTime == FREEZES) level().playLocalSound(getX(), getY(), getZ(), UCDM.ICE_LURKER_FREEZE.get(), SoundSource.HOSTILE, 1.4F, pitch(), false);
            if (deathTime > FREEZES) for (String name : PART_AT) if (random.nextInt(4) == 0) { Vec3 at = onWorld(point(name)); level().addParticle(ParticleTypes.SNOWFLAKE, at.x + random.nextGaussian() * 0.4 * size(), at.y + 0.5 * size(), at.z + random.nextGaussian() * 0.4 * size(), 0, 0.01, 0); }
            return;
        }
        if (deathTime < DEATH_TICKS || isRemoved()) return;
        ServerLevel server = (ServerLevel) level(); float size = size();
        for (String name : PART_AT) {
            Vec3 at = onWorld(point(name));
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at.x, at.y, at.z, 22, 0.35 * size, 0.3 * size, 0.35 * size, 0.05);
            server.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 6, 0.4 * size, 0.3 * size, 0.4 * size, 0.03);
        }
        playSound(UCDM.ICE_LURKER_SHATTER.get(), 1.5F, pitch());
        remove(RemovalReason.KILLED);
    }

    /** Frozen biomes, at night, on the surface. */
    public static boolean canSpawn(EntityType<IceLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos));
    }

    /** Just out of the egg (see {@link Hatchling}) its voice is higher. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    /** It calls the pack, its head to the sky. */
    @Override public void playAmbientSound() {
        if (action() != NONE) return;
        playSound(UCDM.ICE_LURKER_IDLE.get(), 1.3F, getVoicePitch());
        level().broadcastEntityEvent(this, CALL_EVENT);
    }
    @Override protected SoundEvent getAmbientSound() { return UCDM.ICE_LURKER_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.ICE_LURKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.ICE_LURKER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.ICE_LURKER_STEP.get(), 0.4F, pitch() * (0.9F + random.nextFloat() * 0.2F)); }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    /** Its neck and its abdomen reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3 * size(), 2.5 * size(), 3 * size()); }
}
