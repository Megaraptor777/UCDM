package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Grim Lurker: a huge, eight-limbed stalker of plains and meadows at night, with the animations of its own model (Recursos/grim_lurker).
 * Until its prey looks at it, it creeps up low, slow and silent; seen, or hurt, it charges. It rears its head back and bites (14 damage
 * and Poison II, the instant the jaws shut, on what is between them), and right under its chest it rends with one hand and then with the
 * other (7 each). From 5 to 20 blocks away its throat swells for 0.8 s and it spits venom out of its mouth, from the ground or hanging
 * from a wall. It climbs with its belly against the stone. Its head, neck and abdomen can be hit too, and poison does nothing to it.
 */
public class GrimLurkerEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "grim_lurker_biomes"));
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 8, BITE_HIT = 11, BITE_TICKS = 22;
    /** Ticks. The claws: one hand rends, the other starts, it rends, it is over. */
    public static final int CLAW_HIT = 9, CLAW_NEXT = 12, CLAW_TICKS = 32;
    /** Ticks. The spit: the throat swells, the venom flies, it is over; and how long until the next one, and up to how much longer. */
    public static final int SPIT_WINDUP = 16, SPIT_TICKS = 28, SPIT_COOLDOWN = 80, SPIT_LUCK = 40;
    /** Ticks: its belly and its head hit the ground, its legs have curled up, and it is gone. */
    public static final int FALLS = 12, HEAD_FALLS = 24, DEATH_TICKS = 52;
    public static final float CLAW_DAMAGE = 7;
    /** It creeps up on what is farther than this; nearer than the second it charges, seen or not. Blocks. */
    public static final double STALK_FROM = 9, POUNCE = 5.5;
    /** How long its prey must have it in its eyes, in ticks, how near its middle, in degrees, and from how far. */
    public static final int NOTICE = 6;
    static final double SIGHT = 35, SEEN_FROM = 40;
    /** Where its jaws shut, from its centre: the nearest and the farthest along the ground, how high, and how high and how far ahead at the most. */
    static final double BITE_NEAR = 2.36, BITE_FAR = 3.35, BITE_LOW = 0.8, BITE_HIGH = 3.43, BITE_UP = 2.79, JAWS = 1;
    /** What it is doing: CLAW starts with its right hand, CLAW + 1 with the left. */
    public static final int NONE = 0, BITE = 1, CLAW = 2, SPIT = 4;
    /** On a wall it is drawn that far towards it, and up. */
    public static final double WALL_AHEAD = 1.2, WALL_UP = 2.3;
    private static final int[] LENGTHS = {0, BITE_TICKS, CLAW_TICKS, CLAW_TICKS, SPIT_TICKS};
    private static final byte CALL_EVENT = 74;
    private static final ParticleOptions VENOM = PoisonSpitEntity.VENOM;
    private static final ModelPaths PATHS = new ModelPaths("grim_lurker");
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as the bite begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.VECTOR3);
    /** Where it spits, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    /** It is about to run into a wall that it means to climb: it rears up before its head touches it. */
    private static final EntityDataAccessor<Boolean> REARS = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STALKING = SynchedEntityData.defineId(GrimLurkerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] PART_AT = {"cabeca", "pescoco", "colo", "abdomen1", "abdomen2"};
    private final BodyPart[] parts = {new BodyPart(this, 1, 0.95F), new BodyPart(this, 0.85F, 1.1F), new BodyPart(this, 1.25F, 1.2F), new BodyPart(this, 1.35F, 1.25F), new BodyPart(this, 1.25F, 1.15F)};

    private int actionTicks, spitCooldown = 40, strikeCooldown, seen, wallTicks, freeTicks;
    private boolean otherHand;
    private float lockedYaw;
    /** Whom it has already shown itself to: it does not creep up on them again. */
    @Nullable private LivingEntity knows;
    /** 0 on the ground, 1 with its belly against a wall; and which way that wall is. */
    private float wall, wallO;
    @Nullable private Direction wallSide;
    private int slips;

    public GrimLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 30;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BITE_AIM, new Vector3f()).define(AIM, new Vector3f()).define(ACTION, NONE).define(CLIMBING, false).define(REARS, false).define(STALKING, false);
    }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    private static boolean claws(int action) { return action == CLAW || action == CLAW + 1; }
    /** Which hand rends first, and which one second. */
    public static String hand(int action, boolean second) { return action == CLAW != second ? "_d" : "_e"; }
    public boolean stalking() { return entityData.get(STALKING); }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return horizontalCollision || isClimbing(); }
    private boolean spared(LivingEntity e) { return e == this || e instanceof GrimLurkerEntity && e != getTarget() || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the fight ---
    /** Creeps up on prey that has not seen it; then runs straight up to it and stays on it, striking as it goes, or spits from farther away. */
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
            if (action() == SPIT || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide;
            if (stalking()) { close(target, distanceTo(target) > 18 ? 0.62 : 0.4); return; }
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE;
            boolean firm = onGround() || isInWater();   // stopping to strike as it hangs from the edge of a wall, it would fall all the way down
            double distance = distanceTo(target);
            if (free && (firm && wall == 0 || wall == 1) && spitCooldown == 0 && sees && distance >= 5 && distance <= 20 && random.nextInt(4) == 0 && (wall == 1 || off(to) < 45)) { act(SPIT); return; }
            if (far > (free ? 1.5 : 2.3) || overhead(target)) close(target, free ? 1 : 0.6); else { halt(); if (wall == 0) face(to, 14); }
            if (!free || !firm || strikeCooldown > 0 || !sees) return;
            double ahead = at.z - wide, aside = Math.abs(at.x) - wide;
            if (ahead < 1.4 && at.z > -0.2 && at.y > -1 && at.y < 2.6 && aside < 1.1) { act(otherHand ? CLAW + 1 : CLAW); otherHand = !otherHand; }
            else if (ahead < BITE_FAR + 0.5 && at.z > 0.6 && at.y > -1 && at.y < BITE_HIGH + 1 && aside < 0.8) act(BITE);
        }
        /** On top of what it is at the foot of, out of its reach: up it goes. */
        private boolean overhead(LivingEntity target) { return target.getY() - getY() > (BITE_HIGH + 0.6) * size() && target.position().subtract(position()).horizontalDistance() < 6 * size(); }
        private void close(LivingEntity target, double speed) {
            if (overhead(target) || CloseIn.straight(GrimLurkerEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
            else getNavigation().setSpeedModifier(speed);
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
    private boolean locked() {
        int action = action(), t = ticks();
        return action == BITE && t > BITE_LOCK && t <= BITE_HIT + 2 || claws(action) && (t > CLAW_HIT - 3 && t <= CLAW_HIT + 1 || t > CLAW_NEXT + CLAW_HIT - 3 && t <= CLAW_NEXT + CLAW_HIT + 2);
    }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action != NONE) reveal(false);
        if (action == SPIT) { halt(); playSound(UCDM.GRIM_LURKER_GORGE.get(), 1.8F, pitch()); }
        else if (action == BITE) { aimBite(getTarget()); playSound(UCDM.GRIM_LURKER_OPEN.get(), 1.3F, pitch()); }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (spitCooldown > 0) spitCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        stalkTick();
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
        } else spitTick(target);
        if (actionTicks < LENGTHS[action]) return;
        if (action == SPIT) spitCooldown = SPIT_COOLDOWN + random.nextInt(SPIT_LUCK); else strikeCooldown = 2;
        entityData.set(ACTION, NONE);
    }

    // --- creeping up ---
    /** Whether that prey is looking at it, and could see it. */
    private boolean watched(LivingEntity prey) {
        Vec3 eyes = prey.getEyePosition(), look = prey.getViewVector(1);
        if (distanceTo(prey) > SEEN_FROM) return false;
        for (Vec3 at : new Vec3[]{onWorld(point("cabeca")), getBoundingBox().getCenter()}) if (at.subtract(eyes).normalize().dot(look) > Math.cos(SIGHT * Mth.DEG_TO_RAD)) return prey.hasLineOfSight(this);
        return false;
    }
    private void stalkTick() {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) { if (stalking()) entityData.set(STALKING, false); knows = null; seen = 0; return; }
        if (!stalking()) {
            if (knows != target) { if (distanceTo(target) > STALK_FROM && !watched(target)) { knows = null; seen = 0; entityData.set(STALKING, true); } else { knows = target; reveal(true); } }
            return;
        }
        seen = watched(target) ? seen + 1 : 0;
        if (seen >= NOTICE || distanceTo(target) < POUNCE || wall > 0) reveal(true);
    }
    /** It stops hiding: it charges, with a growl. */
    private void reveal(boolean growls) {
        if (getTarget() != null) knows = getTarget();
        if (!stalking()) return;
        entityData.set(STALKING, false); seen = 0;
        if (growls) call(1.6F);
    }
    private void call(float volume) { playSound(UCDM.GRIM_LURKER_AMBIENT.get(), volume, pitch() * (0.95F + random.nextFloat() * 0.1F)); level().broadcastEntityEvent(this, CALL_EVENT); }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) reveal(false);
        return hurt;
    }

    // --- the bite and the claws ---
    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, 1), (float) high, 0));
    }
    /** The jaws shut: 14 damage and venom to what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.GRIM_LURKER_BITE.get(), 1.4F, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) {
            victim.invulnerableTime = 0;
            if (!doHurtTarget(victim)) continue;
            Vec3 at = onWorld(point("boca")); server.sendParticles(VENOM, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0);
        }
    }
    /** That hand comes down. */
    private void rend(ServerLevel server, String hand) {
        playSound(UCDM.GRIM_LURKER_CLAW.get(), 1.4F, pitch() * (hand.equals("_d") ? 1 : 1.1F));
        for (LivingEntity victim : within(server, 1.1, point("mao" + hand), PATHS.at("claw" + hand, "mao" + hand, CLAW_HIT + 2), new Vec3(0, 1, 1))) {
            victim.invulnerableTime = 0;
            victim.hurt(damageSources().mobAttack(this), CLAW_DAMAGE);
        }
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private java.util.List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.5, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 1.5, 0.4)), e);
            return false;
        });
    }
    /** Every bite leaves its venom behind. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }
    /** It drops off walls and ledges unharmed: no fall damage. */
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!(state.getBlock() instanceof WebBlock)) super.makeStuckInBlock(state, motion); }

    // --- the spit ---
    private void spitTick(@Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) return;   // it spits where it last saw it: nowhere, if it never did
        if (actionTicks < SPIT_WINDUP) { if (wall == 0) face(target.position().subtract(position()), 12); Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()); entityData.set(AIM, new Vector3f((float) at.x, (float) at.y, (float) at.z)); }
        if (actionTicks == SPIT_WINDUP) spit(target);
    }
    /** Between its lips, as its head turns to spit at that. */
    private Vec3 lips(Vec3 at) {
        Vec3 from = wall > 0.5F ? onWorld(PATHS.at("climb", "pescoco", tickCount)) : onWorld(PATHS.at("spit", "cabeca", SPIT_WINDUP));
        return from.add(at.subtract(from).normalize().scale((wall > 0.5F ? 1.3 : 0.6) * size()));
    }
    void spit(LivingEntity target) {
        PoisonSpitEntity spit = new PoisonSpitEntity(level(), this);
        Vec3 middle = target.position().add(0, target.getBbHeight() * 0.5, 0), mouth = lips(middle), aim = middle.subtract(mouth);
        spit.setPos(mouth);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        // Lead the drop of the glob: at 1.4 blocks per tick with 0.02 gravity it falls about 0.005 x distance².
        spit.shoot(aim.x, aim.y + 0.0051 * flat * flat, aim.z, 1.4F, 1);
        level().addFreshEntity(spit);
        playSound(UCDM.GRIM_LURKER_SPIT.get(), 1.8F, pitch());
        if (level() instanceof ServerLevel server) { Vec3 way = aim.normalize(); for (int i = 0; i < 4; i++) server.sendParticles(VENOM, mouth.x + way.x * i * 0.35, mouth.y + way.y * i * 0.35, mouth.z + way.z * i * 0.35, 5, 0.06 + 0.05 * i, 0.06 + 0.05 * i, 0.06 + 0.05 * i, 0); }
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
    /** Holding on to the wall, still, to spit from it. */
    private boolean clings() { return action() == SPIT && wall > 0 && wallSide != null && !onGround(); }
    @Override public void travel(Vec3 input) {
        if (!isEffectiveAi() || !clings()) { super.travel(input); return; }
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; calculateEntityAnimation(false);
    }
    private void wallTick() {
        wallO = wall;
        if (!level().isClientSide) {   // brushing a wall for a tick, or losing it for one, does not count
            if (horizontalCollision || clings()) { wallTicks++; freeTicks = 0; } else { freeTicks++; wallTicks = 0; }
            if (wallTicks >= 3) entityData.set(CLIMBING, true); else if (freeTicks >= 6) entityData.set(CLIMBING, false);
            entityData.set(REARS, rears());
        }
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
                else if (action() == SPIT || locked()) { yBodyRot = lockedYaw; setYRot(lockedYaw); }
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
        if (action == SPIT && wall < 0.5F) return PATHS.at("spit", name, t);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(wall > 0.5F ? "climb" : swims() ? "swim" : stalking() ? "stalk" : moved > 0.04 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.WATER) > 0.6 * size(); }

    // --- client: what the renderer needs ---
    /** How its mouth points at what it spits on, as drawn. */
    public final RayAim ray = new RayAim();
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, landed = -100;
    private int shown, blink = 40;
    private boolean flying;
    private float stride, strideO, pace, paceO, gait, gaitO, crouch, crouchO, grip, gripO, swim, swimO, air, airO, far, farO, high, highO;
    /** How far along its step it is, on the ground and on a wall. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float grip(float partial) { return Mth.lerp(partial, gripO, grip); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 upright, 1 creeping; 0 on its feet, 1 swimming, 1 falling. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float crouch(float partial) { return Mth.lerp(partial, crouchO, crouch); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= HEAD_FALLS + 6 : !stalking() && blink < 3 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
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
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; crouchO = crouch; gripO = grip; swimO = swim; airO = air; farO = far; highO = high;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.2F); high = Mth.approach(high, bite.y, 0.2F); }
        boolean aims = action == SPIT && isAlive() && t < SPIT_WINDUP + 6;
        Vector3f aim = entityData.get(AIM); ray.tick(aims, aims && aim.lengthSquared() > 0 ? position().add(aim.x, aim.y, aim.z) : null);
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 35 + random.nextInt(90);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean water = swims(), up = !onGround() && !water && wall == 0 && !isDeadOrDying();
        swim = Mth.approach(swim, water ? 1 : 0, 0.1F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.14F : 0.34F);
        if (up && climbed < -0.3F) flying = true; else if (onGround()) { if (flying) { landed = tickCount; dust(); } flying = false; } else if (water || wall > 0) flying = false;
        crouch = Mth.approach(crouch, stalking() ? 1 : 0, stalking() ? 0.07F : 0.16F);
        pace = Mth.approach(pace, onGround() ? Math.min(1, moved / 0.05F) : pace > 0.05F ? pace - 0.04F : 0, 0.15F);
        gait = Mth.approach(gait, moved > 0.2F ? 1 : 0, 0.12F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(crouch, Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run")), PATHS.stride("stalk"));
        grip += Mth.clamp(climbed, -1, 1) / PATHS.stride("climb");
        if (action == SPIT && isAlive() && t > 4 && t < SPIT_WINDUP + 8) drip(t > SPIT_WINDUP ? 1 : 2);   // the venom runs over its lips
        else if (isAggressive() && isAlive() && random.nextInt(12) == 0) drip(1);
    }
    private void drip(int drops) {
        Vec3 at = ray.lips != null ? ray.lips : onWorld(point("boca")), side = BodyPart.offset(yBodyRot, 0.18 * size(), 0, 0);
        for (int i = 0; i < drops; i++) { double s = random.nextDouble() * 2 - 1; level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.ITEM_SLIME : VENOM, at.x + side.x * s, at.y - 0.1 * size(), at.z + side.z * s, 0, -0.06, 0); }
    }
    private void dust() {
        level().playLocalSound(getX(), getY(), getZ(), UCDM.GRIM_LURKER_FALL.get(), SoundSource.HOSTILE, 0.9F, pitch(), false);
        BlockState under = getBlockStateOn(); if (under.isAir()) return;
        for (int i = 0; i < 16; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.9 + random.nextDouble() * 0.6) * size(); level().addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.12, 0.1, Math.sin(a) * 0.12); }
    }

    /** Its legs give way, its belly hits the ground and then its head, and it curls up as spiders do. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == FALLS || deathTime == HEAD_FALLS)) {
            Vec3 at = deathTime == FALLS ? position() : onWorld(point("cabeca"));
            level().playLocalSound(at.x, at.y, at.z, UCDM.GRIM_LURKER_FALL.get(), SoundSource.HOSTILE, deathTime == FALLS ? 1.5F : 0.9F, (deathTime == FALLS ? 0.85F : 1.25F) * pitch(), false);
            for (int i = 0; i < 14; i++) level().addParticle(i % 3 == 0 ? VENOM : ParticleTypes.POOF, at.x + random.nextGaussian() * 0.6, getY() + 0.1, at.z + random.nextGaussian() * 0.6, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<GrimLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    /** Just out of the egg (see {@link Hatchling}) it squeaks. */
    private float pitch() { return size() < 0.6F ? 1.5F : 1; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.GRIM_LURKER_AMBIENT.get(); }
    /** Creeping up, not a sound. The growl is already pitched down in the file. */
    @Override public void playAmbientSound() { if (!stalking() && action() == NONE) call(1.2F); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.GRIM_LURKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.GRIM_LURKER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { if (!stalking()) playSound(UCDM.GRIM_LURKER_STEP.get(), 0.4F, pitch() * (0.9F + random.nextFloat() * 0.2F)); }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    @Override protected float getSoundVolume() { return 1.4F; }
    /** Its neck and its abdomen reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3 * size(), 2.5 * size(), 3 * size()); }
}
