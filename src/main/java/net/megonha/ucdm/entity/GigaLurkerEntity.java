package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.joml.Vector3f;

/**
 * Giga Lurker: ten and a half blocks tall and seventeen long, with the animations of its own model (Recursos/giga_lurker). It roars when
 * it finds its prey, and every smaller, weaker monster around drops what it was doing and runs. Its head rises, waits an instant and
 * comes down (30 damage and Poison III, the instant the jaws shut, to all that is between them); a small beast or monster caught in them
 * is lifted, tossed up and swallowed whole, which heals it. Its hands rend whoever is under its chest (15 each), its feet trample
 * whoever they land on, and from afar its throat swells and it spits a ball of venom that bursts and leaves a pool. It walks up three
 * blocks at a step and through the leaves. Its head, neck and abdomen can be hit too, and poison does nothing to it.
 */
public class GigaLurkerEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "giga_lurker_biomes"));
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 14, BITE_HIT = 18, BITE_TICKS = 34;
    /** Ticks. With something in its jaws: it tosses it up, snaps it out of the air, and it has gone down. */
    public static final int TOSS = 21, SNAP = 32, SWALLOW_TICKS = 60;
    /** Ticks. The hands: one rends, the other starts, it rends, it is over. */
    public static final int CLAW_HIT = 12, CLAW_NEXT = 15, CLAW_TICKS = 41;
    /** Ticks. The spit: the throat swells, the ball flies, it is over; and how long until the next one, and up to how much longer. */
    public static final int SPIT_WINDUP = 24, SPIT_TICKS = 40, SPIT_COOLDOWN = 100, SPIT_LUCK = 60;
    /** Ticks. The roar: from when, and until when, it is heard; it is over; and how long until it roars at other prey. */
    public static final int ROAR_FROM = 13, ROAR_TO = 46, ROAR_TICKS = 56, ROAR_COOLDOWN = 600;
    /** Ticks: its belly hits the ground, then its head, its eyes shut, and it is gone. */
    public static final int FALLS = 34, HEAD_FALLS = 47, EYES_SHUT = 58, DEATH_TICKS = 100;
    public static final float CLAW_DAMAGE = 15, SPIT_DAMAGE = 15, TRAMPLE_DAMAGE = 8;
    /** How far its roar reaches, and for how long who hears it runs; and from how near the sight of it is enough. */
    public static final double ROAR_RANGE = 32, FEAR_RANGE = 20;
    public static final int FEAR = 200;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 5.65, BITE_FAR = 8.49, BITE_LOW = 0.95, BITE_HIGH = 8.01, BITE_UP = 7.47, JAWS = 2, TOSSED = 3.4;
    /** What it is doing: CLAW starts with its right hand, CLAW + 1 with the left. */
    public static final int NONE = 0, BITE = 1, SWALLOW = 2, CLAW = 3, SPIT = 5, ROAR = 6;
    private static final int[] LENGTHS = {0, BITE_TICKS, SWALLOW_TICKS, CLAW_TICKS, CLAW_TICKS, SPIT_TICKS, ROAR_TICKS};
    private static final byte CALL_EVENT = 74;
    private static final String SWALLOWED = "UcdmSwallowed";
    private static final ModelPaths PATHS = new ModelPaths("giga_lurker");
    /** Its six feet, and at which moment of a stride (0 to 1) each of them comes down. */
    private static final String[] FEET = {"f_d", "m_e", "t_d", "f_e", "m_d", "t_e"};
    private static final float[] LANDS = {0, 0.95F, 0.9F, 0.5F, 0.45F, 0.4F};
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as the bite begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(GigaLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** Where it spits, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(GigaLurkerEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(GigaLurkerEntity.class, EntityDataSerializers.INT);

    private static final String[] PART_AT = {"cabeca", "pescoco", "colo", "abdomen1", "abdomen2"};
    private final BodyPart[] parts = {new BodyPart(this, 2.7F, 2.6F), new BodyPart(this, 1.9F, 3.2F), new BodyPart(this, 2.6F, 3.2F), new BodyPart(this, 4.4F, 3.6F), new BodyPart(this, 3.4F, 3)};

    private int actionTicks, spitCooldown = 60, strikeCooldown, roarCooldown;
    private boolean otherHand;
    private float lockedYaw;
    /** The prey it has already found: it does not roar at it again. */
    @Nullable private LivingEntity found;

    public GigaLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 60;
        setPathfindingMalus(PathType.LEAVES, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 30)
                .add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.STEP_HEIGHT, 3).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_KNOCKBACK, 1.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(AIM, new Vector3f()).define(ACTION, NONE);
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    private static boolean claws(int action) { return action == CLAW || action == CLAW + 1; }
    /** Which hand rends first, and which one second. */
    public static String hand(int action, boolean second) { return action == CLAW != second ? "_d" : "_e"; }
    private boolean spared(LivingEntity e) { return e == this || hasPassenger(e) || e instanceof GigaLurkerEntity && e != getTarget() || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }
    /** Three blocks at a step; its young, fewer. */
    @Override public float maxUpStep() { return Math.max(1, super.maxUpStep() * size()); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the fight ---
    /** Roars at new prey; then walks straight up to it and stays on it, striking as it goes, or spits from farther away. */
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
            int action = action();
            if (action == SPIT || action == ROAR || action == SWALLOW || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, flat = to.horizontalDistance() / size, far = flat - wide, distance = distanceTo(target);
            boolean sees = getSensing().hasLineOfSight(target), free = action == NONE, firm = onGround() || isInWater();
            if (free && firm && found != target) {
                found = target;
                if (roarCooldown == 0 && sees && far > 4) { act(ROAR); return; }
            }
            if (free && firm && spitCooldown == 0 && sees && far >= 9.5 && distance <= 34 && random.nextInt(4) == 0 && off(to) < 45) { act(SPIT); return; }
            if (flat < 2.8 && Math.abs(at.y) < 6) backOff();   // right under it, where neither its jaws nor its hands reach
            else if (far > (free ? 6.4 : 8)) close(target, free ? 1 : 0.6); else { halt(); face(to, 9); }
            if (!free || !firm || strikeCooldown > 0 || !sees) return;
            double ahead = at.z - wide, aside = Math.abs(at.x) - wide;
            if (ahead < 4.6 && at.z > 1 && at.y > -1.5 && at.y < 4.6 && aside < 2) { act(otherHand ? CLAW + 1 : CLAW); otherHand = !otherHand; }
            else if (ahead < BITE_FAR + 0.9 && at.z > 3.4 && at.y > -2 && at.y < BITE_HIGH + 1.6 && aside < 1.5) act(BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(GigaLurkerEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
            else getNavigation().setSpeedModifier(speed);
        }
        /** Backwards, without turning: its feet come down on whoever is under them. */
        private void backOff() {
            halt();
            if (!onGround()) return;
            Vec3 back = BodyPart.offset(yBodyRot, 0, 0, -0.17 * size()); setDeltaMovement(back.x, getDeltaMovement().y, back.z);
        }
    }
    /** The leaves that grew there are no wall to it; those somebody placed are. */
    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override protected PathFinder createPathFinder(int nodes) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                        BlockState state = context.getBlockState(new BlockPos(x, y, z));
                        return KillerKazuoEntity.undergrowth(state) ? PathType.LEAVES : state.is(BlockTags.LEAVES) ? PathType.BLOCKED : super.getPathType(context, x, y, z);
                    }
                };
                return new PathFinder(nodeEvaluator, nodes);
            }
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
        return action == SWALLOW || action == BITE && t > BITE_LOCK && t <= BITE_HIT + 3 || claws(action) && (t > CLAW_HIT - 3 && t <= CLAW_HIT + 1 || t > CLAW_NEXT + CLAW_HIT - 3 && t <= CLAW_NEXT + CLAW_HIT + 2);
    }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action == SPIT) { halt(); playSound(UCDM.GIGA_LURKER_GORGE.get(), 3, pitch()); }
        else if (action == BITE) { aimBite(getTarget()); playSound(UCDM.GIGA_LURKER_OPEN.get(), 2.4F, pitch()); }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (spitCooldown > 0) spitCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        if (roarCooldown > 0) roarCooldown--;
        if (getTarget() == null) found = null;
        int action = action();
        if (action != SWALLOW && isVehicle()) ejectPassengers();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        Vec3 to = target == null ? null : target.position().subtract(position());
        switch (action) {
            case BITE -> {
                if (to != null && actionTicks <= BITE_LOCK) { face(to, 10); aimBite(target); }
                if (actionTicks == BITE_HIT && snap(server)) return;
            }
            case SWALLOW -> swallowTick(server);
            case SPIT -> {
                if (target != null && target.isAlive()) {   // it spits where it last saw it: nowhere, if it never did
                    if (actionTicks < SPIT_WINDUP) { face(to, 9); Vec3 at = middle(target).subtract(position()); entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z)); }
                    if (actionTicks == SPIT_WINDUP) spit(target);
                }
            }
            case ROAR -> {
                if (to != null && actionTicks < ROAR_FROM) face(to, 9);
                if (actionTicks == ROAR_FROM) playSound(UCDM.GIGA_LURKER_ROAR.get(), 5, pitch());
                if (actionTicks >= ROAR_FROM && actionTicks < ROAR_TO && (actionTicks - ROAR_FROM) % 8 == 0) Terror.spread(server, this, ROAR_RANGE * size(), FEAR, mob -> fears(mob, this));
            }
            default -> {
                if (to != null && !locked() && actionTicks < CLAW_NEXT + CLAW_HIT) face(to, 10);
                if (actionTicks == CLAW_HIT || actionTicks == CLAW_NEXT + CLAW_HIT) rend(server, hand(action, actionTicks > CLAW_NEXT));
            }
        }
        if (actionTicks < LENGTHS[action]) return;
        if (action == SPIT) spitCooldown = SPIT_COOLDOWN + random.nextInt(SPIT_LUCK); else if (action == ROAR) roarCooldown = ROAR_COOLDOWN; else strikeCooldown = 4;
        entityData.set(ACTION, NONE);
    }
    private static Vec3 middle(LivingEntity target) { return target.position().add(0, target.getBbHeight() * 0.5, 0); }

    // --- the bite, and what it swallows ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut on all that is between them; whether one of them is small enough to be swallowed, and stays there. */
    private boolean snap(ServerLevel server) {
        playSound(UCDM.GIGA_LURKER_BITE.get(), 2.6F, pitch());
        Vec3 jaws = point("boca"), at = onWorld(jaws); LivingEntity meal = null;
        for (LivingEntity victim : within(server, JAWS, jaws, point("goela"))) {
            if (swallows(victim) && (meal == null || victim == getTarget())) { if (meal != null) bite(server, meal, at); meal = victim; } else bite(server, victim, at);
        }
        if (meal == null || !meal.startRiding(this, true)) { if (meal != null) bite(server, meal, at); return false; }
        act(SWALLOW);
        return true;
    }
    private void bite(ServerLevel server, LivingEntity victim, Vec3 at) {
        victim.invulnerableTime = 0;
        if (doHurtTarget(victim)) server.sendParticles(VenomPoolEntity.VENOM, at.x, at.y, at.z, 24, 0.6, 0.5, 0.6, 0);
    }
    /** A beast or a monster that fits in its mouth, as long as nobody owns it. */
    public boolean swallows(LivingEntity victim) {
        return victim instanceof Mob mob && (mob instanceof Animal || mob instanceof Enemy) && !(mob instanceof GigaLurkerEntity) && !WallBreaking.boss(mob) && mob.getMaxHealth() <= 60 * size()
                && mob.getBbWidth() <= 1.5 * size() && mob.getBbHeight() <= 2.4 * size() && !mob.isPassenger() && !mob.isVehicle() && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }
    private void swallowTick(ServerLevel server) {
        LivingEntity meal = getFirstPassenger() instanceof LivingEntity living ? living : null;
        if (actionTicks == TOSS) playSound(UCDM.GIGA_LURKER_OPEN.get(), 2, pitch() * 1.1F);
        if (actionTicks == SNAP) {
            playSound(UCDM.GIGA_LURKER_BITE.get(), 2.6F, pitch());
            if (meal != null) {
                float worth = Math.min(60, 10 + meal.getHealth()); meal.stopRiding(); meal.invulnerableTime = 0;
                meal.getPersistentData().putBoolean(SWALLOWED, true);
                meal.hurt(damageSources().mobAttack(this), Float.MAX_VALUE);
                if (meal.isAlive()) meal.getPersistentData().remove(SWALLOWED); else { meal.discard(); heal(worth); }
            }
        }
        if (actionTicks == SNAP + 8) { playSound(UCDM.GIGA_LURKER_GULP.get(), 2.6F, pitch()); Vec3 at = onWorld(point("pescoco")); server.sendParticles(ParticleTypes.HEART, at.x, at.y, at.z, 5, 0.9, 0.9, 0.9, 0); }
    }
    /** Nothing is left of what it swallows. */
    public static void drops(LivingDropsEvent event) { if (event.getEntity().getPersistentData().getBoolean(SWALLOWED)) event.setCanceled(true); }
    /** What it has in its mouth: between its jaws, and then in the air above them. */
    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        float t = action() == SWALLOW ? ticks() + (level().isClientSide ? 1 : 0) : 0; Vec3 at;   // (what is drawn is a tick behind where it is)
        if (t <= TOSS) at = action() == SWALLOW ? swallowing("boca", t) : point("boca");
        else { float u = Math.min(1, (t - TOSS) / (SNAP - TOSS)); at = PATHS.at("swallow", "boca", TOSS).lerp(PATHS.at("swallow", "boca", SNAP), u).add(0, 4 * TOSSED * u * (1 - u), 0); }
        Vec3 there = onWorld(at); move.accept(passenger, there.x, there.y - passenger.getBbHeight() / 2, there.z);
    }
    @Override protected boolean canAddPassenger(Entity passenger) { return !isVehicle(); }
    @Override public boolean shouldRiderSit() { return false; }
    @Nullable @Override public LivingEntity getControllingPassenger() { return null; }
    /** Every bite leaves its venom behind. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 2), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }

    // --- the hands and the feet ---
    /** That hand comes down on who is under its chest. */
    private void rend(ServerLevel server, String hand) {
        playSound(UCDM.GIGA_LURKER_CLAW.get(), 2, pitch() * (hand.equals("_d") ? 1 : 1.1F));
        for (LivingEntity victim : within(server, 2, point("mao" + hand), PATHS.at("claw" + hand, "mao" + hand, CLAW_HIT + 2), new Vec3(0, 1.4, 3), new Vec3(0, 1.4, 1.6))) {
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
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 4, 2)), e);
            return false;
        });
    }
    /** How far along its stride it is, and how fast, as its feet have carried it: on both sides, the client's to draw it and the server's to trample. */
    private void walkTick() {
        strideO = stride; paceO = pace; gaitO = gait;
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size();
        if (moved > 3 / size() || isDeadOrDying()) moved = 0;
        pace = Mth.approach(pace, onGround() ? Math.min(1, moved / 0.05F) : pace > 0.05F ? pace - 0.04F : 0, 0.12F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.19F : 0.23F) ? 1 : 0, 0.09F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (pace < 0.3F || !onGround() || isInWater()) return;
        for (int i = 0; i < FEET.length; i++) if (Mth.floor(strideO - LANDS[i]) != Mth.floor(stride - LANDS[i])) footDown(i);
    }
    /** That foot lands: it tramples who is under it; its sound, the dust and the tremor. */
    private void footDown(int foot) {
        Vec3 at = onWorld(PATHS.at(gait > 0.5F ? "run" : "walk", "pe_" + FEET[foot], LANDS[foot] * 20)); at = new Vec3(at.x, getY(), at.z);
        if (level() instanceof ServerLevel server) {
            double near = 1.1 * size();
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(near + 0.4, 1.2, near + 0.4), e -> e.isAlive() && !spared(e))) {
                double dx = victim.getX() - at.x, dz = victim.getZ() - at.z, reach = near + victim.getBbWidth() / 2;
                if (dx * dx + dz * dz <= reach * reach) victim.hurt(damageSources().mobAttack(this), TRAMPLE_DAMAGE);
            }
            return;
        }
        boolean lead = foot % 3 == 0;   // of the three that land together, the first shakes the ground
        level().playLocalSound(at.x, at.y, at.z, UCDM.GIGA_LURKER_STEP.get(), SoundSource.HOSTILE, (lead ? 1.6F : 0.7F) * Math.min(1, size() * 1.2F), pitch() * (0.9F + random.nextFloat() * 0.2F), false);
        dust(at, (int) (9 * size()) + 1, 0.8 * size());
        if (lead && size() > 0.6F) tremor.accept(at, 0.22F * size());
    }
    private void dust(Vec3 at, int bits, double wide) {
        BlockState ground = level().getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z)); if (ground.isAir()) return;
        for (int i = 0; i < bits; i++) { double a = random.nextDouble() * Mth.TWO_PI, x = Math.cos(a) * wide, z = Math.sin(a) * wide; level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + x, at.y + 0.1, at.z + z, x * 0.15, 0.1, z * 0.15); }
    }
    /** As it goes, it tears through the leaves up to the top of its head, and through the undergrowth at its feet. */
    private void clearWay(ServerLevel server) {
        if (tickCount % 2 != 0 || getX() == xo && getZ() == zo && !horizontalCollision && action() == NONE || !EventHooks.canEntityGrief(server, this)) return;
        AABB body = getBoundingBox().inflate(1.1 * size(), 0, 1.1 * size()); List<BlockPos> torn = new ArrayList<>(); boolean leaves = false;
        AABB whole = body; for (BodyPart part : parts) whole = whole.minmax(part.getBoundingBox().inflate(1.5 * size()));
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(whole.minX, whole.minY + 0.01, whole.minZ), BlockPos.containing(whole.maxX, whole.maxY, whole.maxZ))) {
            BlockState state = server.getBlockState(pos); if (state.isAir()) continue;
            boolean leaf = KillerKazuoEntity.undergrowth(state);
            if (!leaf && !(pos.getY() < getY() + 2 && state.is(BlockTags.SWORD_EFFICIENT) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.CROPS) && state.getDestroySpeed(server, pos) == 0)) continue;
            Vec3 middle = Vec3.atCenterOf(pos); boolean way = body.contains(middle);
            for (int i = 0; i < parts.length && !way; i++) way = parts[i].getBoundingBox().inflate((i == 0 ? 1.5 : 1) * size()).contains(middle);   // its head, with its horns, and its neck
            if (!way) continue;
            torn.add(pos.immutable()); leaves |= leaf;
            if (torn.size() >= 120) break;
        }
        for (BlockPos pos : torn) server.destroyBlock(pos, false, this);
        if (leaves) playSound(SoundEvents.AZALEA_LEAVES_BREAK, 2, 0.5F);
    }

    // --- the spit ---
    void spit(LivingEntity target) {
        Vec3 from = onWorld(PATHS.at("spit", "cabeca", SPIT_WINDUP)), aim = middle(target), mouth = from.add(aim.subtract(from).normalize().scale(1.6 * size()));
        VenomBallEntity ball = new VenomBallEntity(level(), this); ball.setPos(mouth.x, mouth.y - ball.getBbHeight() / 2, mouth.z); ball.lob(aim.subtract(mouth));
        level().addFreshEntity(ball);
        playSound(UCDM.GIGA_LURKER_SPIT.get(), 3, pitch());
        if (level() instanceof ServerLevel server) { Vec3 way = aim.subtract(mouth).normalize(); for (int i = 0; i < 6; i++) server.sendParticles(VenomPoolEntity.VENOM, mouth.x + way.x * i * 0.6, mouth.y + way.y * i * 0.6, mouth.z + way.z * i * 0.6, 8, 0.2 + 0.09 * i, 0.2 + 0.09 * i, 0.2 + 0.09 * i, 0); }
    }

    // --- fear: smaller, weaker monsters run from it ---
    /** Whether {@code mob} is a monster small and weak enough to fear a Giga Lurker (never a boss, nor another Giga Lurker). */
    public static boolean fears(PathfinderMob mob, LivingEntity giga) { return feeble(mob) && mob.getMaxHealth() < giga.getMaxHealth() && mob.getBbWidth() * mob.getBbHeight() < giga.getBbWidth() * giga.getBbHeight(); }
    /** The same, of a full-grown one: who runs from the sound of its horn. */
    public static boolean feeble(PathfinderMob mob) {
        var giga = MonsterUpdate4.GIGA_LURKER.get().getDimensions();
        return mob instanceof Enemy && !(mob instanceof GigaLurkerEntity) && !WallBreaking.boss(mob) && mob.getMaxHealth() < 300 && mob.getBbWidth() * mob.getBbHeight() < giga.width() * giga.height();
    }
    /** The fear of the sight of it, as a goal every monster gets when it enters the world (once). */
    static class FleeGoal extends AvoidEntityGoal<GigaLurkerEntity> {
        FleeGoal(PathfinderMob mob) { super(mob, GigaLurkerEntity.class, (float) FEAR_RANGE, 1.1, 1.4, giga -> fears(mob, giga)); }
    }
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob mob) || !(mob instanceof Enemy) || mob instanceof GigaLurkerEntity
                || BossCategory.of(mob) != null) return;
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof FleeGoal)) mob.goalSelector.addGoal(1, new FleeGoal(mob));
    }

    /** It heard its own horn: it comes after whoever played it, however far away it is. */
    public void hear(LivingEntity player) { setTarget(player); found = null; roarCooldown = 0; }

    // --- every tick ---
    private Vec3 onWorld(Vec3 at) { return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z).scale(size())); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 14); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() == SPIT || action() == ROAR || locked()) { yBodyRot = lockedYaw; setYRot(lockedYaw); }
                else if (isAggressive()) yBodyRot = getYRot();
                else super.clientTick();
            }
        };
    }
    @Override public void tick() {
        super.tick();
        walkTick();
        if (level() instanceof ServerLevel server) { if (isAlive()) { actionTick(server); clearWay(server); } } else clientTick();
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = point(PART_AT[i]); if (i < 2 && size() < 1) at = at.subtract(0, 0.22 * (1 - size()) / (1 - Hatchling.SIZE) * (at.y - 4), 0);   // a hatchling's neck is short
            parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z);
        }
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) return bitten("bite", name, t);
        if (action == SWALLOW) return swallowing(name, t);
        if (claws(action)) return t < CLAW_NEXT + 2 ? PATHS.at("claw" + hand(action, false), name, t) : PATHS.at("claw" + hand(action, true), name, t - CLAW_NEXT);
        if (action == SPIT) return PATHS.at("spit", name, t);
        if (action == ROAR) return PATHS.at("roar", name, t);
        return swims() ? PATHS.at("swim", name, tickCount) : pace > 0.5F ? PATHS.at(gait > 0.5F ? "run" : "walk", name, stride * 20) : PATHS.at("idle", name, tickCount);
    }
    private Vec3 swallowing(String name, float t) { return t < 10 ? bitten("swallow", name, t) : PATHS.at("swallow", name, t); }
    private Vec3 bitten(String doing, String name, float t) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at(doing + "_near", name, t).lerp(PATHS.at(doing + "_far", name, t), aim.x).lerp(PATHS.at(doing + "_up", name, t), aim.y); }
    /** How much of the bite, as its jaws shut, is still there as it lifts what it caught: 1 to 0. */
    public static float fading(float t) { float u = Mth.clamp(t / 10, 0, 1); return 1 - u * u * (3 - 2 * u); }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.WATER) > 0.5 * getBbHeight(); }

    // --- client: what the renderer needs ---
    /** Called where the ground shakes, and how hard (set by the renderer). */
    public static BiConsumer<Vec3, Float> tremor = (at, force) -> { };
    /** How its mouth points at what it spits on, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, landed = -100;
    private int shown, blink = 60;
    private boolean flying;
    private float stride, strideO, pace, paceO, gait, gaitO, swim, swimO, air, airO, far, farO, high, highO;
    /** How far along its stride it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 on its feet, 1 swimming, 1 falling. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= EYES_SHUT : blink < 4 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
    /** What it is doing, or was doing last. */
    public int shown() { return shown; }
    public static int length(int action) { return LENGTHS[action]; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
    }
    @Override public void handleEntityEvent(byte id) { if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 14) hurtStarted = tickCount; }
    private void clientTick() {
        swimO = swim; airO = air; farO = far; highO = high;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.15F); high = Mth.approach(high, bite.y, 0.15F); }
        boolean aims = action == SPIT && isAlive() && t < SPIT_WINDUP + 8;
        Vector3f aim = entityData.get(AIM); ray.tick(aims, aims && aim.lengthSquared() > 0 ? position().add(aim.x, aim.y, aim.z) : null);
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 9 : 50 + random.nextInt(110);
        float climbed = (float) (getY() - yo) / size();
        boolean water = swims(), up = !onGround() && !water && !isDeadOrDying();
        swim = Mth.approach(swim, water ? 1 : 0, 0.07F);
        air = Mth.approach(air, up && climbed < -0.2F ? 1 : up && air > 0 ? air : 0, up ? 0.1F : 0.3F);
        if (up && climbed < -0.5F) flying = true; else if (onGround()) { if (flying) { landed = tickCount; crash(position(), 1); } flying = false; } else if (water) flying = false;
        if (!isAlive()) return;
        if (action == ROAR && t >= ROAR_FROM && t < ROAR_TO) {
            if ((t - ROAR_FROM) % 7 == 0 && size() > 0.6F) tremor.accept(onWorld(point("boca")), 0.75F);
            if (t % 2 == 0) drip(2);
        }
        if (action == SPIT && t > 6 && t < SPIT_WINDUP + 10) drip(t > SPIT_WINDUP ? 2 : 4);   // the venom runs over its lips
        else if (isAggressive() && random.nextInt(8) == 0) drip(1);
    }
    private void drip(int drops) {
        Vec3 at = ray.lips != null ? ray.lips : onWorld(point("boca")), side = BodyPart.offset(yBodyRot, 0.5 * size(), 0, 0);
        for (int i = 0; i < drops; i++) { double s = random.nextDouble() * 2 - 1; level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.ITEM_SLIME : VenomPoolEntity.VENOM, at.x + side.x * s, at.y - 0.3 * size(), at.z + side.z * s, 0, -0.08, 0); }
    }
    private void crash(Vec3 at, float force) {
        level().playLocalSound(at.x, at.y, at.z, UCDM.GIGA_LURKER_FALL.get(), SoundSource.HOSTILE, 2.5F * force * Math.min(1, size() * 1.2F), pitch(), false);
        dust(new Vec3(at.x, getY(), at.z), (int) (50 * size() * force), 2.6 * size());
        for (int i = 0; i < 24 * size() * force; i++) level().addParticle(ParticleTypes.POOF, at.x + random.nextGaussian() * 2 * size(), getY() + 0.2, at.z + random.nextGaussian() * 2 * size(), random.nextGaussian() * 0.08, 0.04, random.nextGaussian() * 0.08);
        if (size() > 0.6F) tremor.accept(at, 0.8F * force);
    }

    /** It staggers, its belly hits the ground and then its head, its legs curl up as a spider's do, and the venom runs out of its abdomen. */
    @Override protected void tickDeath() {
        deathTime++;
        if (deathTime == 1 && !level().isClientSide) ejectPassengers();
        if (level() instanceof ServerLevel server) {
            if (deathTime == HEAD_FALLS && size() > 0.6F) { Vec3 at = onWorld(point("abdomen1")); VenomPoolEntity.spill(server, new Vec3(at.x, getY() + 0.5, at.z), this); }
        } else {
            if (deathTime == FALLS) crash(position(), 1); else if (deathTime == HEAD_FALLS) crash(onWorld(point("cabeca")), 0.6F);
            if (deathTime > FALLS && deathTime < DEATH_TICKS - 8) { Vec3 at = onWorld(point(random.nextInt(3) == 0 ? "abdomen2" : "abdomen1")); double wide = 1.5 * size(); for (int i = 0; i < 3; i++) level().addParticle(i == 0 ? ParticleTypes.ITEM_SLIME : VenomPoolEntity.VENOM, at.x + random.nextGaussian() * wide, getY() + 0.3 + random.nextDouble() * size(), at.z + random.nextGaussian() * wide, 0, -0.05, 0); }
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** Plains and meadows at night, under the open sky. */
    public static boolean canSpawn(EntityType<GigaLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    /** Just out of the egg (see {@link Hatchling}) its voice is not so deep yet. */
    private float pitch() { return size() < 0.6F ? 1.5F : 1; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.GIGA_LURKER_IDLE.get(); }
    @Override public void playAmbientSound() { if (action() == NONE) { playSound(getAmbientSound(), 2.2F, getVoicePitch()); level().broadcastEntityEvent(this, CALL_EVENT); } }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.GIGA_LURKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.GIGA_LURKER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // see footDown()
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    @Override protected float getSoundVolume() { return 2.5F; }
    /** Its neck and its abdomen reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(7 * size()); }
}
