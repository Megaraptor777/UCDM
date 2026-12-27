package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Fire Lurker: a two-headed Lurker of the Nether's crimson forests and wastes. Its heads live each a life of its own: one keeps
 * watch while the other looks at you, and now and then they snap at each other. In a fight they take turns: one rears back with its
 * jaws open and its whole neck darts out, and the bite hurts when the jaws shut, where they shut, and sets alight; whoever is right
 * under its chest gets its claws instead. Before a head breathes fire its throat lights up for 0.8 seconds; then, for 2, a stream of
 * flame comes out of its mouth and turns only slowly after its prey (5 damage every 2 ticks, through invulnerability frames; half
 * with Fire Resistance). Walls stop it, and it never harms another Fire Lurker. It climbs walls with its belly against them. Its
 * heads, necks and abdomen can be hit too. Immune to fire and poison, it swims in lava faster than it walks, its necks held out of it.
 */
public class FireLurkerEntity extends ElementalLurkerEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "fire_lurker_biomes"));
    public static final float BREATH_DAMAGE = 5;
    /** The fire of each head: how fast it flies, in blocks a tick, and how fast it turns after its prey, in degrees a tick. */
    public static final double FLAME_SPEED = 0.9, FLAME_TURN = 1.3;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. The claws, the same. */
    public static final int BITE_LOCK = 8, BITE_HIT = 11, BITE_TICKS = 22, CLAW_LOCK = 6, CLAW_HIT = 9, CLAW_TICKS = 20;
    /** Ticks. The breath: the throat lights up, the fire comes out for {@link #BREATH_TICKS}, it is over. */
    public static final int BREATH_WINDUP = 16, BREATH_LENGTH = 66;
    /** Ticks: its belly, the first head and the second hit the ground, and it is gone. */
    public static final int FALLS = 12, FIRST_FALLS = 27, SECOND_FALLS = 50, DEATH_TICKS = 72;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 2.13, BITE_FAR = 3.11, BITE_LOW = 0.75, BITE_HIGH = 3.15, BITE_UP = 2.66, JAWS = 1;
    /** What it is doing. BITE + 1 is the second head's; the breath of the heads in {@code mask} is BREATH + mask - 1. */
    public static final int NONE = 0, BITE = 1, CLAW = 3, BREATH = 4;
    /** On a wall it is drawn that far towards it, and up. */
    public static final double WALL_AHEAD = 1.2, WALL_UP = 2.3;
    /** How deep it floats in lava. */
    private static final double AFLOAT = 1.4;
    private static final byte SNAP_EVENT = 73;
    private static final int[] LENGTHS = {0, BITE_TICKS, BITE_TICKS, CLAW_TICKS, BREATH_LENGTH, BREATH_LENGTH, BREATH_LENGTH};
    /** The sides, as its model has them: the first head is the one on its left. */
    private static final String[] SIDE = {"_e", "_d"};
    private static final ModelPaths PATHS = new ModelPaths("fire_lurker");
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as the bite begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(FireLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** Where each head breathes, from its feet. */
    private static final List<EntityDataAccessor<Vector3f>> AIM = List.of(SynchedEntityData.defineId(FireLurkerEntity.class, EntityDataSerializers.VECTOR3), SynchedEntityData.defineId(FireLurkerEntity.class, EntityDataSerializers.VECTOR3));
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(FireLurkerEntity.class, EntityDataSerializers.INT);

    /** It is about to run into a wall that it means to climb: it rears up before its heads touch it. */
    private static final EntityDataAccessor<Boolean> REARS = SynchedEntityData.defineId(FireLurkerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca_e", "cabeca_d", "pescoco_e", "pescoco_d", "colo", "abdomen1", "abdomen2"};
    private final BodyPart[] parts = {new BodyPart(this, 0.95F, 0.95F), new BodyPart(this, 0.95F, 0.95F), new BodyPart(this, 0.8F, 1), new BodyPart(this, 0.8F, 1), new BodyPart(this, 1.2F, 1.2F), new BodyPart(this, 1.2F, 1.05F), new BodyPart(this, 1, 0.95F)};

    private int actionTicks, fireCooldown = 40, strikeCooldown, nextHead;
    private float lockedYaw;
    /** Which way each head blows its fire; and, on both sides, where it was blown on each tick, newest first: the fire flies on that way. */
    private final Vec3[] stream = {Vec3.ZERO, Vec3.ZERO};
    public final List<ArrayDeque<Vec3>> sent = List.of(new ArrayDeque<>(), new ArrayDeque<>());
    /** 0 on the ground, 1 with its belly against a wall; and which way that wall is. */
    private float wall, wallO;
    @Nullable private Direction wallSide;
    private int slips;

    public FireLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.LAVA, 0); setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(ACTION, NONE).define(REARS, false);
        for (var aim : AIM) builder.define(aim, new Vector3f());
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    private static boolean bites(int action) { return action == BITE || action == BITE + 1; }
    /** Whether that head has a part in a breath, from the light in its throat to its end. */
    private static boolean kindles(int action, int head) { return action >= BREATH && (action - BREATH + 1 & 1 << head) != 0; }
    @Override public boolean breathing(int head) { return kindles(action(), head) && ticks() >= BREATH_WINDUP && ticks() < BREATH_WINDUP + BREATH_TICKS; }
    @Override public void breathe(int mask) { act(mask == 0 ? NONE : BREATH + mask - 1); }
    @Override protected Breath.Kind kind() { return Breath.Kind.FIRE; }
    @Override protected float breathDamage() { return BREATH_DAMAGE; }
    @Override protected int heads() { return 2; }
    @Override protected Vec3 mouth(int head) { return climbed(point("boca" + SIDE[head])); }
    private boolean spared(LivingEntity e) { return e == this || kin(e) || e instanceof Player p && (p.isCreative() || p.isSpectator()); }

    // --- the fight ---
    @Override protected void fightGoals() { goalSelector.addGoal(2, new FightGoal()); }
    /** Runs straight up to its prey and stays on it, striking as it goes; from a little farther away, if it can see it, fire. */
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
            if (action() >= BREATH || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double far = to.horizontalDistance() - target.getBbWidth() / 2;
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE;
            boolean firm = onGround() || isInLava() || isInWater();   // stopping to strike as it hangs from the edge of a wall, it would fall all the way down
            if (free && firm && fireCooldown == 0 && sees && wall == 0 && far > 1.6 && distanceTo(target) <= BREATH_RANGE && random.nextInt(4) == 0 && off(to) < 45) { act(BREATH + random.nextInt(3)); return; }
            boolean overhead = to.y > 4.6 && to.horizontalDistance() < 6;   // on top of what it is at the foot of: up it goes
            if (far > (free ? 1.4 : 2.2) || overhead) {
                if (overhead || CloseIn.straight(FireLurkerEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), free ? 1 : 0.6); }
                else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, 1);
            } else { halt(); if (wall == 0) face(to, 14); }
            if (!free || !firm || strikeCooldown > 0 || !sees) return;
            double ahead = at.z - target.getBbWidth() / 2, aside = Math.abs(at.x) - target.getBbWidth() / 2;
            if (ahead < 1.1 && at.z > -0.2 && at.y > -1 && at.y < 2.6 && aside < 1) act(CLAW);
            else if (ahead < BITE_FAR + 0.5 && at.z > 0.6 && at.y > -1 && at.y < BITE_HIGH + 1 && aside < 0.8) act(BITE + nextHead);
        }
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
    private boolean locked() { int action = action(), t = ticks(); return bites(action) && t > BITE_LOCK && t <= BITE_HIT + 2 || action == CLAW && t > CLAW_LOCK && t <= CLAW_HIT + 2; }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action >= BREATH) {
            halt();
            for (int head = 0; head < 2; head++) { sent.get(head).clear(); stream[head] = Vec3.ZERO; }
            playSound(UCDM.FIRE_LURKER_KINDLE.get(), 2, action == BREATH + 2 ? 0.85F : 1);
        } else if (bites(action)) { nextHead = 1 - (action - BITE); aimBite(getTarget()); playSound(UCDM.FIRE_LURKER_OPEN.get(), 1.3F, action == BITE ? 1 : 1.12F); }
        else if (action == CLAW) playSound(UCDM.FIRE_LURKER_OPEN.get(), 1.3F, 0.85F);
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (fireCooldown > 0) fireCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        int action = action();
        if (action == NONE) {   // left in peace, its heads get on each other's nerves
            if (getTarget() == null && onGround() && random.nextInt(500) == 0) { level().broadcastEntityEvent(this, SNAP_EVENT); playSound(UCDM.FIRE_LURKER_SNAP.get(), 1, 1); }
            return;
        }
        actionTicks++;
        LivingEntity target = getTarget();
        if (bites(action)) {
            if (target != null && actionTicks <= BITE_LOCK) { if (wall == 0) face(target.position().subtract(position()), 12); aimBite(target); }
            if (actionTicks == BITE_HIT) snap(server, action - BITE);
        } else if (action == CLAW) {
            if (target != null && actionTicks <= CLAW_LOCK && wall == 0) face(target.position().subtract(position()), 14);
            if (actionTicks == CLAW_HIT) rend(server);
        } else blow(server, target);
        if (actionTicks < LENGTHS[action]) return;
        if (action >= BREATH) fireCooldown = BREATH_COOLDOWN + random.nextInt(40); else strikeCooldown = 2;
        entityData.set(ACTION, NONE);
    }

    // --- the bite and the claws ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut: 16 damage and fire to what is between them. */
    private void snap(ServerLevel server, int head) {
        playSound(UCDM.FIRE_LURKER_BITE.get(), 1.4F, head == 0 ? 1 : 1.1F);
        strike(server, JAWS, point("boca" + SIDE[head]), point("goela" + SIDE[head]));
    }
    /** The claws come down: the same, to what is right under its chest. */
    private void rend(ServerLevel server) {
        playSound(UCDM.FIRE_LURKER_CLAW.get(), 1.4F, 1);
        strike(server, 1.1, point("mao_e"), point("mao_d"), new Vec3(0, 1, 0.9));
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private void strike(ServerLevel server, double near, Vec3... points) {
        AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> e.isAlive() && !spared(e))) {
            boolean caught = false;
            for (Vec3 point : at) caught |= victim.getBoundingBox().distanceToSqr(point) <= near * near;
            if (!caught || Breath.walled(this, onWorld(new Vec3(0, 1.6, 0.4)), victim)) continue;
            victim.invulnerableTime = 0;
            doHurtTarget(victim);
        }
    }
    /** Every bite sets the victim alight. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) target.igniteForSeconds(6);
        return hit;
    }

    // --- the breath ---
    public static double flameRadius(double along) { return 0.24 + 0.11 * along; }
    /** Until the fire comes out its heads aim at its prey; from then on each only turns slowly after it. */
    private void blow(ServerLevel server, @Nullable LivingEntity target) {
        for (int head = 0; head < 2; head++) {
            if (!kindles(action(), head)) continue;
            Vec3 mouth = worldMouth(head), way = stream[head];
            Vec3 want = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.45, 0).subtract(mouth).normalize() : way.lengthSqr() > 0 ? way : BodyPart.offset(yBodyRot, 0, -0.4, 1).normalize();
            if (actionTicks <= BREATH_WINDUP - 2 || way.lengthSqr() == 0) { way = want; face(want, 10); }
            else {
                double off = Math.acos(Mth.clamp(way.dot(want), -1, 1));
                if (off > 1e-3) way = way.lerp(want, Math.min(1, FLAME_TURN * Mth.DEG_TO_RAD / off)).normalize();
                face(way, 3);
            }
            stream[head] = way;
            Vec3 at = mouth.add(way.scale(BREATH_RANGE)).subtract(position());
            entityData.set(AIM.get(head), new Vector3f((float) at.x, (float) at.y, (float) at.z));
            if (actionTicks <= BREATH_WINDUP || actionTicks > BREATH_WINDUP + BREATH_TICKS) continue;
            if (actionTicks == BREATH_WINDUP + 1) playSound(UCDM.FIRE_LURKER_SPIT.get(), 1.8F, head == 0 ? 1 : 1.1F);
            if (actionTicks % 10 == 1) playSound(UCDM.FIRE_LURKER_FLAME.get(), 1.6F, head == 0 ? 1 : 1.15F);
            send(head, reach(mouth, way));
            if (actionTicks % 2 == 0) burn(server, head, mouth);
        }
    }
    /** How far the fire flies that way: until a block stops it. */
    private Vec3 reach(Vec3 mouth, Vec3 way) {
        HitResult hit = level().clip(new ClipContext(mouth, mouth.add(way.scale(BREATH_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return way.scale(hit.getType() == HitResult.Type.MISS ? BREATH_RANGE : Math.max(0.3, hit.getLocation().distanceTo(mouth)));
    }
    private void send(int head, Vec3 way) {
        ArrayDeque<Vec3> ways = sent.get(head);
        ways.addFirst(way);
        while (ways.size() > BREATH_RANGE / FLAME_SPEED + 2) ways.removeLast();
    }
    /** One puff of one head: 5 damage, half with Fire Resistance, and fire, to everything in its stream, whatever its invulnerability frames; how many were hit. */
    private int burn(ServerLevel server, int head, Vec3 mouth) {
        List<Vec3> ways = List.copyOf(sent.get(head));
        double far = Math.min(BREATH_RANGE, ways.size() * FLAME_SPEED);
        int hit = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(BREATH_RANGE + 1.5), e -> e.isAlive() && !spared(e))) {
            AABB body = victim.getBoundingBox();
            for (double along = 0.25; along <= far; along += 0.25) {
                Vec3 way = ways.get(Math.min(ways.size() - 1, (int) (along / FLAME_SPEED)));
                if (along > way.length() + 0.25) break;
                double wide = flameRadius(along);
                if (body.distanceToSqr(mouth.add(way.normalize().scale(along))) > wide * wide) continue;
                if (Breath.walled(this, mouth, victim)) break;
                victim.invulnerableTime = 0;
                if (victim.hurt(damageSources().mobAttack(this), breathDamage() * (victim.hasEffect(MobEffects.FIRE_RESISTANCE) ? 0.5F : 1))) hit++;
                victim.igniteForSeconds(5);
                break;
            }
        }
        return hit;
    }

    // --- on a wall ---
    /** Where a point of its model (to its right, up, ahead) is as it climbs, from its feet: turned nose up, its own feet on the wall. */
    private Vec3 climbed(Vec3 at) {
        if (wall == 0) return at;
        float turn = wall * Mth.HALF_PI, sin = Mth.sin(turn), cos = Mth.cos(turn);
        return new Vec3(at.x, at.y * cos + at.z * sin + WALL_UP * wall, at.z * cos - at.y * sin + WALL_AHEAD * wall);
    }
    private Vec3 onWorld(Vec3 at) { Vec3 to = climbed(at); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()), ahead = BodyPart.offset(yBodyRot, 0, 0, 1), right = BodyPart.offset(yBodyRot, 1, 0, 0);
        double up = to.y - WALL_UP * wall, front = to.dot(ahead) - WALL_AHEAD * wall;
        float turn = wall * Mth.HALF_PI, sin = Mth.sin(turn), cos = Mth.cos(turn);
        return new Vec3(to.dot(right), up * cos - front * sin, up * sin + front * cos);
    }
    /** The wall it is against, the one it faces the most, if it goes on above it: it just steps over a low edge. */
    @Nullable private Direction wallAhead(double near) {
        Direction best = null; double most = -0.2; Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1); AABB body = getBoundingBox().deflate(0.05, 0, 0.05).setMinY(getY() + 1.6);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double faces = ahead.x * side.getStepX() + ahead.z * side.getStepZ();
            if (faces > most && !level().noCollision(this, body.expandTowards(side.getStepX() * near, 0, side.getStepZ() * near))) { most = faces; best = side; }
        }
        return best;
    }
    /** Running at a wall, with its prey (or where it is going) beyond it or on top of it. */
    private boolean rears() {
        if (!isAlive() || !onGround() || action() != NONE || isInLava()) return false;
        BlockPos goal = getNavigation().getTargetPos(); Vec3 to = getTarget() != null ? getTarget().position() : goal == null || getNavigation().isDone() ? null : Vec3.atBottomCenterOf(goal);
        Direction side = to == null ? null : wallAhead(2);
        if (side == null) return false;
        Vec3 off = to.subtract(position()), v = position().subtract(xo, yo, zo);
        return off.x * side.getStepX() + off.z * side.getStepZ() > 3.4 && (horizontalCollision || v.x * side.getStepX() + v.z * side.getStepZ() > 0.15);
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

    // --- in lava: half of it under, its necks out ---
    @Override public double getFluidJumpThreshold() { return isInLava() ? AFLOAT : super.getFluidJumpThreshold(); }
    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !isInLava()) { super.travel(input); return; }
        Breath.lavaSwim(this, input, 1.4F);
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x, horizontalCollision && input.horizontalDistanceSqr() > 0 ? 0.25 : Mth.lerp(0.35, v.y, Mth.clamp((getFluidHeight(FluidTags.LAVA) - AFLOAT) * 0.3, -0.15, 0.15)), v.z);
    }

    // --- every tick ---
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (wallSide != null) { yBodyRot = Mth.approachDegrees(yBodyRot, wallSide.toYRot(), 18); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 75); }
                else if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 20); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() >= BREATH || locked()) { yBodyRot = lockedYaw; setYRot(lockedYaw); }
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
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2, at.z);
        }
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet (or, on a wall, of where they would be). */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action();
        if (bites(action) && !(name.length() > 2 && name.endsWith(SIDE[2 - action]))) {
            Vector3f aim = entityData.get(BITE_AIM); String side = SIDE[action - BITE];
            return PATHS.at("bite_near" + side, name, ticks()).lerp(PATHS.at("bite_far" + side, name, ticks()), aim.x).lerp(PATHS.at("bite_up" + side, name, ticks()), aim.y);
        }
        if (action == CLAW) return PATHS.at("claw", name, ticks());
        for (int head = 0; head < 2; head++) if (kindles(action, head) && name.endsWith(SIDE[head])) return PATHS.at("breath" + SIDE[head], name, ticks());
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(wall > 0.5F ? "climb" : swims() ? "swim" : moved > 0.04 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.LAVA) > 0.5; }

    // --- client: what the renderer needs ---
    /** How each mouth points at what it burns, as drawn. */
    public final RayAim[] ray = {new RayAim(), new RayAim()};
    public int actionStarted = -100, hurtStarted = -100, snapStarted = -100;
    /** Ticks since each last blew fire. */
    private final int[] since = {100, 100};
    /** Where each head looks when it is its own master, and how long its eyes are still open. */
    private final float[] look = new float[4], lookO = new float[4], idle = new float[4];
    private final int[] glance = new int[2], blink = {40, 75};
    private int shown;
    private float stride, strideO, pace, paceO, gait, gaitO, grip, gripO, swim, swimO, far, farO, high, highO;
    /** How far along its step it is, on the ground and on a wall. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float grip(float partial) { return Mth.lerp(partial, gripO, grip); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 on its feet, 1 swimming. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    public float lookYaw(int head, float partial) { return Mth.lerp(partial, lookO[head], look[head]); }
    public float lookPitch(int head, float partial) { return Mth.lerp(partial, lookO[head + 2], look[head + 2]); }
    /** Whether that head has its eyes shut. */
    public boolean blinks(int head) { return isDeadOrDying() ? deathTime >= (head == 0 ? FIRST_FALLS : SECOND_FALLS) - 2 : blink[head] < 3 || tickCount - hurtStarted < 5 && tickCount >= hurtStarted; }
    /** What it is doing, or was doing last. */
    public int shown() { return shown; }
    public static int length(int action) { return LENGTHS[action]; }
    public static boolean kindled(int action, int head) { return kindles(action, head); }
    public float sinceFire(int head, float partial) { return since[head] + partial; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (bites(shown)) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void handleEntityEvent(byte id) { if (id == SNAP_EVENT) snapStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; gripO = grip; swimO = swim; farO = far; highO = high;
        if (bites(action())) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.2F); high = Mth.approach(high, bite.y, 0.2F); }
        for (int head = 0; head < 2; head++) { fireTick(head); headTick(head); }
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo), climbed = (float) (getY() - yo);
        if (moved > 3) moved = 0;
        boolean lava = swims();
        swim = Mth.approach(swim, lava ? 1 : 0, 0.1F);
        pace = Mth.approach(pace, onGround() ? Math.min(1, moved / 0.05F) : pace > 0.05F ? pace - 0.04F : 0, 0.15F);
        gait = Mth.approach(gait, moved > 0.2F ? 1 : 0, 0.12F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        grip += Mth.clamp(climbed, -1, 1) / PATHS.stride("climb");
        if (isDeadOrDying()) return;
        if (lava && random.nextInt(4) == 0) level().addParticle(ParticleTypes.LAVA, getRandomX(0.7), getY() + getFluidHeight(FluidTags.LAVA), getRandomZ(0.7), 0, 0, 0);
        if (random.nextInt(9) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.6), getY() + 0.9 + random.nextDouble(), getRandomZ(0.6), 0, 0.03, 0);
    }
    /** The fire of that head: sparks in its throat before it, and where it goes. */
    private void fireTick(int head) {
        boolean mine = kindles(action(), head) && isAlive(); int t = ticks();
        boolean aims = mine && t > BREATH_WINDUP - 7 && t < BREATH_WINDUP + BREATH_TICKS + 3;
        Vector3f aim = entityData.get(AIM.get(head)); Vec3 at = position().add(aim.x, aim.y, aim.z);
        ray[head].tick(aims, aims ? at : null);
        since[head]++;
        if (breathing(head) && isAlive()) {
            Vec3 mouth = ray[head].throat != null ? ray[head].throat : worldMouth(head);
            since[head] = 0; send(head, reach(mouth, at.subtract(mouth).normalize()));
            Vec3 end = mouth.add(sent.get(head).getLast());
            level().addParticle(random.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.FLAME, end.x + random.nextGaussian() * 0.5, end.y + 0.2, end.z + random.nextGaussian() * 0.5, random.nextGaussian() * 0.04, 0.05 + random.nextDouble() * 0.05, random.nextGaussian() * 0.04);
        } else if (since[head] > BREATH_RANGE / FLAME_SPEED) sent.get(head).clear();
        if (mine && t > 4 && t < BREATH_WINDUP) nostrils(head, t % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE);
        else if (!mine && isAlive() && (tickCount + getId() * 7 + head * 31) % 64 < 7) nostrils(head, ParticleTypes.SMOKE);   // it breathes out
    }
    private void nostrils(int head, net.minecraft.core.particles.ParticleOptions what) {
        Vec3 mouth = point("boca" + SIDE[head]), throat = point("goela" + SIDE[head]), way = mouth.subtract(throat).normalize(), across = new Vec3(way.z, 0, -way.x).normalize().scale(0.2);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = onWorld(mouth.add(way.scale(0.06)).add(across.scale(side)).add(0, 0.27, 0)), out = onWorld(mouth.add(way)).subtract(onWorld(mouth));
            level().addParticle(what, at.x, at.y, at.z, out.x * 0.04, 0.012, out.z * 0.04);
        }
    }
    /** One head at a time follows what it looks at, and the other keeps watch around; in a fight, both are on their prey. */
    private void headTick(int head) {
        if (--blink[head] < 0) blink[head] = random.nextInt(6) == 0 ? 7 : 35 + random.nextInt(90);
        boolean minds = isAggressive() || action() != NONE || (tickCount + getId() * 37) / 130 % 2 == head;
        if (--glance[head] <= 0) {   // somewhere else to look, mostly to its own side
            glance[head] = 25 + random.nextInt(50);
            idle[head] = (head == 0 ? -1 : 1) * (random.nextInt(4) == 0 ? -12 : 12 + random.nextInt(50)); idle[head + 2] = random.nextInt(34) - 18;
        }
        float yaw = minds ? Mth.clamp(Mth.wrapDegrees(yHeadRot - yBodyRot), head == 0 ? -65 : -28, head == 0 ? 28 : 65) : idle[head], pitch = minds ? Mth.clamp(getXRot(), -45, 45) : idle[head + 2], quick = minds ? 0.3F : 0.16F;
        for (int k = head; k < 4; k += 2) { lookO[k] = look[k]; look[k] += ((k == head ? yaw : pitch) - look[k]) * quick; }
    }

    /** Its legs give way and its belly hits the ground; one head goes out, then the other. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == FALLS || deathTime == FIRST_FALLS || deathTime == SECOND_FALLS)) {
            Vec3 at = deathTime == FALLS ? position() : onWorld(point(deathTime == FIRST_FALLS ? "cabeca_e" : "cabeca_d"));
            level().playLocalSound(at.x, at.y, at.z, UCDM.FIRE_LURKER_FALL.get(), SoundSource.HOSTILE, deathTime == FALLS ? 1.6F : 1, deathTime == FALLS ? 0.85F : 1.25F, false);
            for (int i = 0; i < 14; i++) level().addParticle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF, at.x + random.nextGaussian() * 0.6, getY() + 0.1, at.z + random.nextGaussian() * 0.6, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
        }
        if (deathTime == SECOND_FALLS - 12 && !level().isClientSide) playSound(UCDM.FIRE_LURKER_LAST.get(), 1.5F, 1);
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }
    @Override public boolean fireImmune() { return true; }

    /** Crimson forests and nether wastes. */
    public static boolean canSpawn(EntityType<FireLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
    }
    @Override protected SoundEvent getAmbientSound() { return action() == NONE ? UCDM.FIRE_LURKER_IDLE.get() : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.FIRE_LURKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.FIRE_LURKER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.FIRE_LURKER_STEP.get(), 0.5F, 0.9F + random.nextFloat() * 0.2F); }
    /** Its two throats never sound alike. */
    @Override public float getVoicePitch() { return (random.nextBoolean() ? 0.94F : 1.08F) + (random.nextFloat() - 0.5F) * 0.06F; }
    @Override public int getAmbientSoundInterval() { return 160; }
    /** Its necks and its abdomen reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3, 2.5, 3); }
}
