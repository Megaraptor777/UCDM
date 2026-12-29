package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.List;
import java.util.function.BiConsumer;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Shogalla: a giant, armless, spine-backed reptile of the deserts, out at night. It hunts animals, villagers, players and every
 * monster that is not one of its kind (bosses excepted), aggressively and chaotically. It rears its head with its jaws wide open and
 * throws its whole body forward: the bite hurts when the jaws shut, where they shut. Its spines light up from the tail to the head,
 * and then it breathes a stream of flame out of its open mouth, that sweeps slowly after its prey (3 damage every 2 ticks, through
 * invulnerability frames). It digs in its feet and spits volleys of up to three fireballs that explode (20 damage within 3 blocks).
 * In fits of rage it throws its head back, roars until the ground trembles, and turns on whatever is nearest. Heavy as it is, it
 * charges head first through weak walls (see {@link WallBreaking}) and wades with its feet on the bottom. Its head, neck and tail can
 * be hit too. The one that lives in a crater field sleeps there until someone comes close, or hits it. Immune to fire.
 */
public class ShogallaEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "shogalla_biomes"));
    public static final float FIREBALL_DAMAGE = 20, FLAME_DAMAGE = 3;
    /** How far a fireball's blast reaches from where it bursts. */
    public static final double FIREBALL_RADIUS = 3;
    /** The flame, from its mouth: how far it reaches, how fast it flies, in blocks a tick, and how fast it sweeps, in degrees a tick. */
    public static final double FLAME_RANGE = 18, FLAME_SPEED = 1.5, FLAME_TURN = 0.35;
    public static final double FIREBALL_RANGE = 40, RAGE_RANGE = 24, WAKE_RANGE = 14;
    /** Ticks. The bite: it stops aiming, the jaws shut, it is over. The flame: it comes out for so long, and it is over. */
    public static final int BITE_LOCK = 13, BITE_HIT = 18, BITE_TICKS = 36, FLAME_WINDUP = 20, FLAME_TICKS = 40, FLAME_LENGTH = 72;
    /** Ticks. A volley: rearing back, then one snap of the head per fireball (up to three), then settling back. The roar: it is heard, it turns on the nearest, it is over. */
    public static final int SPIT_WINDUP = 14, SPIT_GAP = 10, SPIT_RECOVER = 12, MAX_FIREBALLS = 3, ROAR_HEARD = 12, ROAR_TURN = 38, ROAR_TICKS = 52;
    /** Ticks: waking up, lying down, and dying (its chest, and then its chin, hit the ground). */
    public static final int WAKE_TICKS = 48, LIE_TICKS = 60, FALLS = 26, CHIN_FALLS = 31, DEATH_TICKS = 66;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, and the highest. */
    static final double BITE_NEAR = 5.5, BITE_FAR = 9.8, BITE_LOW = 1.5, BITE_HIGH = 10, JAWS = 2.2, BITE_DIG = 3;
    /** What it is doing. A volley of n fireballs is SPIT + n - 1. */
    public static final int NONE = 0, BITE = 1, FLAME = 2, SPIT = 3, ROAR = 6, SLEEP = 7, WAKE = 8, LIE = 9;
    private static final String[] CLIPS = {null, null, "flame", "spit1", "spit2", "spit3", "roar", "sleep", "wake", "lie"};
    private static final int[] LENGTHS = {0, BITE_TICKS, FLAME_LENGTH, SPIT_WINDUP + SPIT_GAP + SPIT_RECOVER, SPIT_WINDUP + 2 * SPIT_GAP + SPIT_RECOVER, SPIT_WINDUP + 3 * SPIT_GAP + SPIT_RECOVER, ROAR_TICKS, 0, WAKE_TICKS, LIE_TICKS};
    private static final byte RAM_EVENT = 72;
    /** How long a resident has to be left alone to go back to sleep. */
    private static final int CALM = 800;
    private static final ModelPaths PATHS = new ModelPaths("shogalla");
    /** How far and how high it bites, 0 to 1. Apart from where its fire goes, and before the action: the client must have it as the bite begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(ShogallaEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ShogallaEntity.class, EntityDataSerializers.INT);
    /** Biting: how far (0 to 1) and how high (0 to 1) its jaws are going to shut. Breathing fire: the point it blows it at, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(ShogallaEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(ShogallaEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca", "pescoco", "colo", "peito", "cauda1", "cauda2", "cauda3", "cauda4", "cauda5"};
    private final BodyPart[] parts = {new BodyPart(this, 2.7F, 2.5F), new BodyPart(this, 2.4F, 2.4F), new BodyPart(this, 2.8F, 2.8F), new BodyPart(this, 3.6F, 3.8F),
            new BodyPart(this, 2.9F, 2.9F), new BodyPart(this, 2.6F, 2.6F), new BodyPart(this, 2.2F, 2.2F), new BodyPart(this, 1.9F, 1.8F), new BodyPart(this, 1.7F, 1.5F)};

    private int actionTicks, fireCooldown = 40, rageCooldown = 200, biteCooldown, calm;
    private float lockedYaw;
    /** The one that lives in a crater field. */
    private boolean resident;
    /** Which way it blows its fire; and, on both sides, where it was blown on each tick, newest first: the fire flies on that way. */
    private Vec3 stream = Vec3.ZERO;
    public final ArrayDeque<Vec3> sent = new ArrayDeque<>();

    public ShogallaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 40;
        setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        setPathfindingMalus(PathType.WATER, 1); setPathfindingMalus(PathType.WATER_BORDER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 35).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.STEP_HEIGHT, 2).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(BITE_AIM, new Vector3f()).define(ACTION, NONE).define(AIM, new Vector3f()).define(CHARGING, false); }
    public int action() { return entityData.get(ACTION); }
    public boolean spitting() { return action() >= SPIT && action() < SPIT + MAX_FIREBALLS; }
    public boolean asleep() { return action() == SLEEP; }
    /** Asleep, on its way there or on its way back: it hunts no one. */
    public boolean resting() { return action() >= SLEEP; }
    /** Whether fire is coming out of its mouth. */
    public boolean breathing() { return action() == FLAME && ticks() >= FLAME_WINDUP && ticks() < FLAME_WINDUP + FLAME_TICKS; }
    public boolean charging() { return entityData.get(CHARGING); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putBoolean("Resident", resident); tag.putBoolean("Sleeping", asleep() || action() == LIE); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        resident = tag.getBoolean("Resident") || tag.getBoolean("Sleeping");
        if (tag.getBoolean("Sleeping")) { lockedYaw = yBodyRot = yHeadRot = getYRot(); entityData.set(ACTION, SLEEP); }
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new SurfaceGoal());
        goalSelector.addGoal(1, new FightGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ShogallaEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::rival));
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }
    /** Another monster, of another kind, that is not a boss. */
    public boolean rival(LivingEntity entity) {
        return entity instanceof Enemy && !(entity instanceof ShogallaEntity) && !KingLurkerRules.boss(entity) && entity.isAlive();
    }
    /** Anything it may burn: everything alive but other Shogallas (and players in creative or spectator mode). */
    boolean spared(LivingEntity entity) { return entity == this || entity instanceof ShogallaEntity || entity instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** Whether it would hunt it. */
    private boolean quarry(LivingEntity e) { return e.isAlive() && !spared(e) && (e instanceof Player || e instanceof AbstractVillager || rival(e) || MonsterUpdate.isPrey(e)); }

    // --- the fight ---
    /** Walks up to its prey, faces it and bites; from farther away, or if it cannot reach it, fire. While it does something, it does nothing else. */
    class FightGoal extends Goal {
        private boolean backing;
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return action() != NONE || getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { if (action() == NONE) setAggressive(true); }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target != null && !resting()) getLookControl().setLookAt(target, 30, 40);
            if (action() != NONE || target == null || WallBreaking.charging(ShogallaEntity.this)) { getNavigation().stop(); return; }
            if (rageCooldown == 0) { rage(); return; }
            Vec3 to = target.position().subtract(position());
            double far = to.horizontalDistance() - target.getBbWidth() / 2, up = target.getY() + target.getBbHeight() / 2 - getY();
            boolean sees = getSensing().hasLineOfSight(target), bites = far < BITE_FAR + 0.8 && up > -BITE_DIG - 0.5 && up < BITE_HIGH + 1.5;
            boolean hole = bites && up < 0.3 && far < 6;   // down in a hole by its feet (its own craters, most of all): it cannot see them, but its jaws go in
            backing = bites && far < (backing ? 5 : 3.4);
            if (fireCooldown == 0 && sees && (far > 6 || !bites) && distanceTo(target) <= FIREBALL_RANGE && random.nextInt(6) == 0 && face(to, 6) < 40) {
                if (far > 6 && target.getBoundingBox().getCenter().distanceTo(mouth()) < FLAME_RANGE - 2 && random.nextInt(5) < 3) act(FLAME); else startSpit();
                return;
            }
            if (far > BITE_FAR - 0.5 || !sees && !hole || !bites && far > 5) { if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, 1.15); return; }
            getNavigation().stop();
            boolean under = far < 1.2, faces = !under && face(to, 6) < 20;
            if (backing) backAway();   // it backs away from what is under its chin, and off the hole they are in
            if (faces && bites && biteCooldown == 0) act(BITE);
        }
    }
    /** A slow step back, facing the same way: over the broken ground of its craters too, but never off a cliff. */
    private void backAway() {
        Vec3 way = BodyPart.offset(yBodyRot, 0, 0, -1), behind = position().add(way.scale(getBbWidth() / 2)).add(0, 1, 0);
        if (!onGround() || level().clip(new ClipContext(behind, behind.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getType() == HitResult.Type.MISS) return;
        setDeltaMovement(way.x * 0.15, getDeltaMovement().y, way.z * 0.15);
    }
    /** Turns its whole body that way, at most so many degrees; and how many are left. */
    private float face(Vec3 to, float most) {
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
        yBodyRot = Mth.approachDegrees(yBodyRot, yaw, most); setYRot(yBodyRot); lockedYaw = yBodyRot;
        return Math.abs(Mth.degreesDifference(yBodyRot, yaw));
    }
    public void act(int action) {
        getNavigation().stop();
        lockedYaw = yBodyRot; actionTicks = 0;
        entityData.set(ACTION, action);
        switch (action) {
            case BITE -> { aimBite(getTarget()); playSound(UCDM.SHOGALLA_OPEN.get(), 2.5F, 1); }
            case FLAME -> { sent.clear(); stream = Vec3.ZERO; playSound(UCDM.SHOGALLA_KINDLE.get(), 3, 1); }
            case ROAR -> playSound(UCDM.SHOGALLA_INHALE.get(), 2, 0.7F);
            case WAKE -> playSound(UCDM.SHOGALLA_OPEN.get(), 2.5F, 0.8F);
            case SPIT, SPIT + 1, SPIT + 2 -> playSound(UCDM.SHOGALLA_INHALE.get(), 2.5F, 1);
            default -> { }
        }
    }
    private void actionTick(ServerLevel server) {
        if (fireCooldown > 0) fireCooldown--;
        if (rageCooldown > 0) rageCooldown--;
        if (biteCooldown > 0) biteCooldown--;
        int action = action();
        if (action == NONE) { drowse(server); return; }
        actionTicks++;
        LivingEntity target = getTarget();
        Vec3 to = target == null ? null : target.position().subtract(position());
        if (action == SLEEP) {
            if ((tickCount + getId()) % 10 == 0 && someoneNear(server, WAKE_RANGE)) act(WAKE);
            return;
        }
        if (action == BITE) {
            if (to != null && actionTicks <= BITE_LOCK) { face(to, 6); aimBite(target); }
            if (actionTicks == BITE_HIT) snap(server);
        } else if (action == FLAME) blow(server, target);
        else if (action == ROAR) {
            if (actionTicks == ROAR_HEARD) {
                playSound(UCDM.SHOGALLA_ROAR.get(), 5, 1);
                PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 56, new PyrotitanShakePayload(position(), 40, 0.55F, 26));
            }
            if (actionTicks >= ROAR_HEARD && actionTicks < ROAR_TURN && actionTicks % 4 == 0) quake(server);
            if (actionTicks == ROAR_TURN) turnOnTheNearest();
            if (actionTicks > ROAR_TURN && to != null) face(to, 5);
        } else if (action < ROAR) {
            if (to != null) face(to, 3);
            int since = actionTicks - SPIT_WINDUP - 1;
            if (since >= 0 && since % SPIT_GAP == 0 && since / SPIT_GAP <= action - SPIT) spit(target, since / SPIT_GAP);
        }
        if (actionTicks < LENGTHS[action]) return;
        if (action == BITE) biteCooldown = 8;
        if (action == FLAME) fireCooldown = 60 + random.nextInt(40);
        entityData.set(ACTION, action == LIE ? SLEEP : NONE);
    }
    /** Where a point of its model is, as its body stands. */
    private Vec3 onWorld(Vec3 at) { return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    /** Between its teeth, at the front of its mouth, in the world. */
    public Vec3 mouth() { return onWorld(point("boca")); }

    // --- the bite ---
    Vector3f biteAim() { return entityData.get(BITE_AIM); }
    private void aimBite(LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        // (what is lower than its feet it bites as low as it goes: see snap)
        double high = Mth.clamp((target.getY() + Math.min(target.getBbHeight() / 2, 3) - getY() - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1);
        double far = target.position().subtract(position()).horizontalDistance(), reach = high > 0.95 ? 0 : ((far - high * 8.8) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(reach, 0, 1), (float) high, 0));
    }
    /** The jaws shut: 35 damage and fire to what is between them. */
    private void snap(ServerLevel server) {
        Vec3 mouth = mouth(), ahead = BodyPart.offset(yBodyRot, 0, 0, 1);
        Vector3f aim = entityData.get(BITE_AIM);
        Vec3 chin = mouth.subtract(ahead.scale(2.4 * (1 - aim.x) * (1 - aim.y)));   // bending right down, all of its head comes down on what is by its feet
        playSound(UCDM.SHOGALLA_BITE.get(), 2.5F, 1);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, chin).inflate(JAWS).expandTowards(0, aim.y < 0.05F ? -BITE_DIG : 0, 0), e -> e.isAlive() && !spared(e))) {
            double dig = aim.y < 0.05F ? Mth.clamp(getY() + 0.6 - victim.getBoundingBox().getCenter().y, 0, BITE_DIG) : 0;   // its snout goes into the hole they hide in
            AABB body = victim.getBoundingBox().move(0, dig, 0);
            if (Math.min(body.distanceToSqr(mouth), Math.min(body.distanceToSqr(chin), body.distanceToSqr(mouth.lerp(chin, 0.5)))) > JAWS * JAWS) continue;
            if (behindAWall(mouth, victim) && behindAWall(onWorld(PATHS.at("idle", "peito", 0)), victim) && (dig == 0 || behindAWall(new Vec3(victim.getX(), Math.max(mouth.y, getY() + 0.5), victim.getZ()), victim))) continue;
            victim.invulnerableTime = 0;
            doHurtTarget(victim);
        }
        dust(server, new Vec3(mouth.x, getY(), mouth.z), aim.y < 0.15F ? 14 : 0, 1);
    }
    private boolean behindAWall(Vec3 from, Entity victim) {
        return level().clip(new ClipContext(from, victim.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
    }
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) target.igniteForSeconds(4);
        return hit;
    }

    // --- the flame ---
    public static double flameRadius(double along) { return 0.45 + 0.12 * along; }
    /** Its fire: until it comes out it aims at its prey; from then on it only sweeps slowly after it. */
    private void blow(ServerLevel server, LivingEntity target) {
        Vec3 mouth = mouth();
        Vec3 want = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(mouth).normalize() : stream.lengthSqr() > 0 ? stream : BodyPart.offset(yBodyRot, 0, -0.5, 1).normalize();
        boolean out = actionTicks > FLAME_WINDUP;
        if (actionTicks <= FLAME_WINDUP - 3 || stream.lengthSqr() == 0) { stream = want; face(want, 5); }
        else {
            double off = Math.acos(Mth.clamp(stream.dot(want), -1, 1));
            if (off > 1e-3) stream = stream.lerp(want, Math.min(1, FLAME_TURN * Mth.DEG_TO_RAD / off)).normalize();
            face(stream, 2);
        }
        Vec3 at = mouth.add(stream.scale(FLAME_RANGE)).subtract(position());
        entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z));
        if (!out || actionTicks > FLAME_WINDUP + FLAME_TICKS) return;
        if (actionTicks == FLAME_WINDUP + 1) playSound(UCDM.SHOGALLA_SPIT.get(), 3, 0.8F);
        if (actionTicks % 10 == 1) playSound(UCDM.SHOGALLA_FLAME.get(), 3, 1);
        send(reach(mouth, stream));
        if (actionTicks % 2 == 0) burn(server, mouth);
    }
    /** How far the fire flies that way: until a block stops it. */
    private Vec3 reach(Vec3 mouth, Vec3 way) {
        HitResult hit = level().clip(new ClipContext(mouth, mouth.add(way.scale(FLAME_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? way.scale(FLAME_RANGE) : way.scale(Math.max(0.5, hit.getLocation().distanceTo(mouth)));
    }
    private void send(Vec3 way) {
        sent.addFirst(way);
        while (sent.size() > FLAME_RANGE / FLAME_SPEED + 2) sent.removeLast();
    }
    /** One puff: 3 damage, and fire, to everything in the stream, whatever its invulnerability frames, but nothing through a shield or Fire Resistance; how many were hit. */
    int burn(ServerLevel server, Vec3 mouth) {
        List<Vec3> ways = List.copyOf(sent);
        double far = Math.min(FLAME_RANGE, ways.size() * FLAME_SPEED);
        int hit = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(FLAME_RANGE + 3), e -> e.isAlive() && !spared(e))) {
            AABB body = victim.getBoundingBox();
            for (double along = 0.5; along <= far; along += 0.5) {
                Vec3 way = ways.get(Math.min(ways.size() - 1, (int) (along / FLAME_SPEED)));
                if (along > way.length() + 0.5) break;
                double wide = flameRadius(along);
                if (body.distanceToSqr(mouth.add(way.normalize().scale(along))) > wide * wide) continue;
                if (Jets.fireStopped(victim, mouth)) break;
                victim.invulnerableTime = 0;
                if (PrimordialEnergy.hurt(victim, damageSources().mobAttack(this), FLAME_DAMAGE, Release.FIRE)) hit++;
                victim.igniteForSeconds(5);
                break;
            }
        }
        if (random.nextInt(3) == 0 && server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {   // where it lands, the ground catches fire
            Vec3 way = ways.getLast(), at = mouth.add(way.scale(1 - 0.3 / way.length())).add(random.nextGaussian(), 0.5, random.nextGaussian());
            for (int down = 0; down < 4; down++) {
                BlockPos pos = BlockPos.containing(at).below(down);
                if (server.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP) && !Jets.shelters(server, pos, mouth)) { server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos)); break; }
            }
        }
        return hit;
    }

    // --- the fireballs ---
    /** Starts a volley of one to three fireballs. */
    public void startSpit() { startSpit(1 + random.nextInt(MAX_FIREBALLS)); }
    public void startSpit(int count) {
        count = Mth.clamp(count, 1, MAX_FIREBALLS);
        fireCooldown = LENGTHS[SPIT + count - 1] + 30 + random.nextInt(30);
        act(SPIT + count - 1);
    }
    /** A fireball out of its mouth, at the target (or ahead). */
    public ShogallaFireballEntity spit(LivingEntity target) { return spit(target, 0); }
    /** The {@code shot}-th fireball of a volley: the first goes straight at the target, the others land around it. */
    public ShogallaFireballEntity spit(LivingEntity target, int shot) {
        Vec3 mouth = mouth();
        Vec3 at = target == null ? null : target.position().add(0, target.getBbHeight() * 0.5, 0);
        if (at != null && shot > 0) at = at.add(Vec3.directionFromRotation(0, yHeadRot + (shot == 1 ? 90 : -90)).scale(2.5));
        Vec3 aim = (at != null ? at.subtract(mouth) : Vec3.directionFromRotation(10, yHeadRot)).normalize();
        ShogallaFireballEntity ball = new ShogallaFireballEntity(MonsterUpdate8.SHOGALLA_FIREBALL.get(), this, aim.scale(1.4), level());
        ball.setPos(mouth.x, mouth.y - 0.5, mouth.z);
        level().addFreshEntity(ball);
        playSound(UCDM.SHOGALLA_SPIT.get(), 3, 1);
        return ball;
    }

    // --- the rage ---
    /** In a fit of rage it stops, throws its head back and roars; and then it turns on the nearest thing it may attack. */
    public void rage() { rageCooldown = 220 + random.nextInt(160); act(ROAR); }
    private void turnOnTheNearest() {
        LivingEntity nearest = null;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RAGE_RANGE), e -> quarry(e) && hasLineOfSight(e)))
            if (nearest == null || distanceToSqr(e) < distanceToSqr(nearest)) nearest = e;
        if (nearest != null) setTarget(nearest);
    }
    /** The ground jumps around its feet. */
    private void quake(ServerLevel server) {
        for (int i = 0; i < 6; i++) {
            double a = random.nextDouble() * Mth.TWO_PI, r = 3 + random.nextDouble() * 4;
            dust(server, position().add(Math.cos(a) * r, 0, Math.sin(a) * r), 5, 0.4);
        }
    }
    /** Bits of the ground there, thrown up. */
    private void dust(ServerLevel server, Vec3 at, int count, double wide) {
        double y = UlliemurusEntity.floor(server, at.x, at.y, at.z);
        if (count == 0 || Double.isNaN(y)) return;
        BlockState ground = server.getBlockState(BlockPos.containing(at.x, y - 0.1, at.z));
        if (ground.getRenderShape() != RenderShape.INVISIBLE) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, y + 0.1, at.z, count, wide, 0.1, wide, 0.15);
    }

    // --- sleep ---
    /** Someone it would hunt, that near. */
    private boolean someoneNear(ServerLevel server, double near) { return !server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(near), e -> quarry(e) && distanceToSqr(e) < near * near).isEmpty(); }
    /** The one of the crater, left alone for a good while, lies down again. */
    private void drowse(ServerLevel server) {
        calm = resident && getTarget() == null && onGround() && !isInWater() && !charging() && tickCount - getLastHurtByMobTimestamp() > 200 ? calm + 1 : 0;
        if (calm < CALM) return;
        calm = CALM - 100;
        if (!someoneNear(server, WAKE_RANGE + 6)) { calm = 0; act(LIE); }
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive() && (asleep() || action() == LIE)) act(WAKE);
        return hurt;
    }
    /** Asleep, it is no taller than it looks. */
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return asleep() ? EntityDimensions.scalable(standing.width(), 5.1F).withEyeHeight(3) : standing;
    }

    /** {@link WallBreaking} has just had it break through a wall. */
    void rammed() { if (action() == NONE && !WallBreaking.charging(this)) level().broadcastEntityEvent(this, RAM_EVENT); }

    // --- in water: its feet stay on the bottom, unless it is deep enough to cover its head ---
    private boolean overItsHead() { return getFluidHeight(FluidTags.WATER) > getEyeHeight() - 1; }
    @Override protected boolean isAffectedByFluids() { return isInLava() || overItsHead(); }
    @Override public boolean isPushedByFluid() { return false; }
    class SurfaceGoal extends Goal {
        SurfaceGoal() { setFlags(EnumSet.of(Flag.JUMP)); }
        @Override public boolean canUse() { return !asleep() && (isInLava() || overItsHead()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { if (random.nextFloat() < 0.8F) getJumpControl().jump(); }
    }

    // --- every tick ---
    /** Doing something, its body stays where it aimed. */
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (level().isClientSide || action() == NONE) { super.clientTick(); return; }
                yBodyRot = lockedYaw; setYRot(lockedYaw); yHeadRot = resting() ? lockedYaw : Mth.rotateIfNecessary(yHeadRot, lockedYaw, 60);
            }
        };
    }
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (isAlive()) actionTick(server);
            entityData.set(CHARGING, isAlive() && WallBreaking.charging(this));
            targetSelector.setControlFlag(Goal.Flag.TARGET, !resting());
            if (resting() && getTarget() != null) setTarget(null);
        } else clientTick();
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = point(PART_AT[i]);
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2, at.z);
        }
    }
    /** Where that point of its model is now: right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action();
        if (action == BITE) {
            Vector3f aim = entityData.get(BITE_AIM);
            return PATHS.at("bite_near", name, ticks()).lerp(PATHS.at("bite_far", name, ticks()), aim.x).lerp(PATHS.at("bite_up", name, ticks()), aim.y);
        }
        if (action != NONE) return PATHS.at(CLIPS[action], name, ticks());
        return PATHS.at(charging() ? "charge" : getDeltaMovement().horizontalDistanceSqr() > 0.0025 ? "walk" : "idle", name, tickCount);
    }

    // --- client: what the renderer needs ---
    /** Called where one of its feet comes down, for the tremor (set by the renderer); and with how hard. */
    public static BiConsumer<Vec3, Float> tremor = (at, force) -> { };
    /** How its mouth points at what it burns, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, ramStarted = -100, hurtStarted = -100;
    /** Ticks since it last blew fire. */
    private int since = 100;
    private int shown;
    private float stride, strideO, pace, paceO, gait, gaitO, reach, reachO, high, highO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 walking, 1 charging. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float reach(float partial) { return Mth.lerp(partial, reachO, reach); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** What it is doing, or was doing last. */
    public int shown() { return shown; }
    public static String clip(int action) { return CLIPS[action]; }
    public static int length(int action) { return LENGTHS[action]; }
    /** Ticks since the fire last left its mouth: 0 while it does. */
    public float sinceFire(float partial) { return since + partial; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key)) return;
        refreshDimensions();
        if (level().isClientSide && action() != NONE) {
            shown = action(); actionStarted = tickCount;
            if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); reach = reachO = aim.x; high = highO = aim.y; }
        }
    }
    @Override public void handleEntityEvent(byte id) { if (id == RAM_EVENT) ramStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; reachO = reach; highO = high;
        Vector3f aim = entityData.get(AIM);
        if (action() == BITE) { Vector3f bite = entityData.get(BITE_AIM); reach = Mth.approach(reach, bite.x, 0.15F); high = Mth.approach(high, bite.y, 0.15F); }
        boolean aims = action() == FLAME && ticks() > FLAME_WINDUP - 8 && ticks() < FLAME_WINDUP + FLAME_TICKS + 3 && isAlive();
        ray.tick(aims, aims ? position().add(aim.x, aim.y, aim.z) : null);
        since++;
        if (breathing() && isAlive()) {
            Vec3 mouth = ray.throat != null ? ray.throat : mouth();
            since = 0; send(reach(mouth, position().add(aim.x, aim.y, aim.z).subtract(mouth).normalize()));
            Vec3 end = mouth.add(sent.getLast());
            for (int i = 0; i < 2; i++) level().addParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, end.x + random.nextGaussian(), end.y + 0.3, end.z + random.nextGaussian(), random.nextGaussian() * 0.06, 0.08 + random.nextDouble() * 0.08, random.nextGaussian() * 0.06);
        } else if (since > FLAME_RANGE / FLAME_SPEED) sent.clear();
        smoke();
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo);
        if (moved > 3 || !onGround() && !isInWater()) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.06F), 0.1F);
        gait = Mth.approach(gait, charging() ? 1 : 0, 0.12F);
        float before = stride;
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("charge"));
        if (pace < 0.4F || isDeadOrDying()) return;
        for (int side = 0; side < 2; side++) if (Mth.floor(before - side * 0.5F) != Mth.floor(stride - side * 0.5F)) footDown(side == 0 ? 2.4 : -2.4, 3);
    }
    /** Smoke out of its nostrils as it breathes out. */
    private void smoke() {
        int breath = (tickCount + getId() * 7) % (asleep() ? 120 : 60);
        if (breath > 9 || isDeadOrDying() || action() != NONE && action() != SLEEP) return;
        Vec3 mouth = point("boca"), throat = point("goela"), way = mouth.subtract(throat).normalize();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 across = new Vec3(way.z, 0, -way.x).normalize().scale(0.42 * side), at = onWorld(mouth.add(way.scale(0.15)).add(across).add(0, 0.95, 0)), out = BodyPart.offset(yBodyRot, way.x, way.y, way.z);
            level().addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, out.x * 0.07, 0.015, out.z * 0.07);
        }
    }
    /** A foot lands: its sound, and the dust it raises, or the splash; near it the ground trembles. */
    private void footDown(double side, double ahead) {
        Vec3 at = position().add(BodyPart.offset(yBodyRot, side, 0, ahead));
        boolean wet = isInWater();
        level().playLocalSound(at.x, at.y, at.z, wet ? SoundEvents.GENERIC_SPLASH : UCDM.SHOGALLA_STEP.get(), SoundSource.HOSTILE, wet ? 0.8F : 2, wet ? 0.45F : 1, false);
        raise(at, 18, wet);
        tremor.accept(at, charging() ? 0.24F : 0.16F);
    }
    private void raise(Vec3 at, int count, boolean wet) {
        double y = wet ? getY() + getFluidHeight(FluidTags.WATER) : at.y + 0.1;
        BlockState ground = level().getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z));
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Mth.TWO_PI, x = Math.cos(a) * 1.3, z = Math.sin(a) * 1.3;
            if (wet) level().addParticle(ParticleTypes.SPLASH, at.x + x, y, at.z + z, x * 0.1, 0.2, z * 0.1);
            else if (ground.getRenderShape() != RenderShape.INVISIBLE) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + x, y, at.z + z, x * 0.15, 0.1, z * 0.15);
            if (!wet && i % 4 == 0) level().addParticle(ParticleTypes.POOF, at.x + x, y, at.z + z, x * 0.05, 0.02, z * 0.05);
        }
    }
    /** It takes its time to fall, forward: its chest hits the ground, and then its chin. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == FALLS || deathTime == CHIN_FALLS)) {
            boolean chest = deathTime == FALLS;
            for (String name : chest ? new String[]{"peito", "colo"} : new String[]{"cabeca"}) { Vec3 at = onWorld(point(name)); raise(new Vec3(at.x, getY(), at.z), 30, isInWater()); }
            level().playLocalSound(getX(), getY(), getZ(), UCDM.SHOGALLA_FALL.get(), SoundSource.HOSTILE, chest ? 4 : 2, chest ? 1 : 1.3F, false);
            tremor.accept(position(), chest ? 0.6F : 0.3F);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }
    @Override public boolean fireImmune() { return true; }

    /** Deserts, at night, on the surface. */
    public static boolean canSpawn(EntityType<ShogallaEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && level.canSeeSky(pos);
    }
    @Override protected SoundEvent getAmbientSound() { return asleep() ? UCDM.SHOGALLA_SNORE.get() : action() == NONE ? UCDM.SHOGALLA_IDLE.get() : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SHOGALLA_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SHOGALLA_DEATH.get(); }
    /** The steps are heard when its feet come down (see footDown). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override protected float getSoundVolume() { return asleep() ? 1.2F : 3; }
    @Override public int getAmbientSoundInterval() { return asleep() ? 90 : 200; }
    @Override public boolean removeWhenFarAway(double distance) { return distance > 128 * 128; }
    /** The neck and the tail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(9, 4, 9); }
}
