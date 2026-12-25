package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the two great apes, the Killer Kazuo and the Berinkong, share. They go on their knuckles and rear up to roar and to
 * strike. Each blow (right, left, or both fists from overhead) lands when the fists come down and on whoever is in front of
 * them, so it can be dodged; it stuns, but nobody can be stunned again for four seconds after coming to. From afar they leap
 * on their prey, only when nothing is in the way, and crush whoever is under them; on the way they hop to the sides, never
 * into a hole or lava. The animations are their models' own (Recursos/macacos).
 */
public abstract class ApeEntity extends Monster {
    public static final int NONE = 0, RIGHT = 1, LEFT = 2, SLAM = 3, ROAR = 4, LEAP = 5, LAND = 6, BOUND_RIGHT = 7, BOUND_LEFT = 8;
    static final String[] CLIPS = {null, "attack_r", "attack_l", "attack_slam", "roar", "leap", "land", "bound_r", "bound_l"};
    /** How long each lasts (a leap, at most) and when its fists come down. */
    static final int[] LENGTH = {0, 19, 19, 27, 52, 60, 14, 12, 12}, HIT = {0, 9, 9, 13, 0, 0, 0, 0, 0};
    public static final int STUN_TICKS = 30, STUN_REST = 80, ROAR_EVERY = 600;
    static final int LEAP_OFF = 4, BOUND_OFF = 2;
    static final double LEAP_MIN = 5, LEAP_MAX = 12;
    static final float SLAM_FORCE = 1.35F, LANDING_FORCE = 0.75F;
    private static final String STEADY = "UcdmApeSteadyUntil";
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ApeEntity.class, EntityDataSerializers.INT);

    private int actionTicks, cooldown, leapCooldown = 40, boundCooldown = 20, lastBlow;
    private long nextRoar;
    private LivingEntity lastTarget;
    private Vec3 launch = Vec3.ZERO;

    protected ApeEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE); }

    abstract ModelPaths paths();
    /** How big it is drawn next to its model. */
    public abstract float drawnScale();
    /** Leaves, bamboo and the like it tears through on its way. */
    boolean tears(BlockState state) { return false; }
    /** What the stun does besides holding its victim still. */
    void daze(LivingEntity victim) { }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- What it is doing ---
    public int action() { return entityData.get(ACTION); }
    int actionTicks() { return actionTicks; }
    void begin(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    private void finish() { begin(NONE); }
    static boolean blow(int action) { return action >= RIGHT && action <= SLAM; }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (boundCooldown > 0) boundCooldown--;
        if (level() instanceof ServerLevel server && action() != NONE) act(server);
    }
    private void act(ServerLevel server) {
        int action = action(), t = ++actionTicks; LivingEntity target = getTarget();
        if (Paralysis.paralyzed(this) && action != LAND) { finish(); return; }
        switch (action) {
            case RIGHT, LEFT, SLAM -> {
                stand();
                if (target != null && t <= HIT[action] - 4) face(target.position());   // from here on it is committed: this is the moment to dodge
                if (t == HIT[action] - 2) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
                if (t == HIT[action]) strike(server, action);
            }
            case ROAR -> {
                stand();
                if (target != null) face(target.position());
                if (t == 9) playSound(roarSound(), 2.4F, 0.75F);
                if (t >= 13 && t <= 35 && t % 4 == 1) playSound(SoundEvents.RAVAGER_STEP, 1.6F, 0.55F + random.nextFloat() * 0.1F);   // fists on its chest
                if (t == 44) thud(server, position(), 1.6, 20);
            }
            case LEAP -> {
                if (t < LEAP_OFF) { stand(); if (target != null) face(target.position()); }
                else if (t == LEAP_OFF) {
                    Vec3 jump = target == null ? null : leapAt(target);   // the prey has moved while it crouched
                    if (jump == null) { leapCooldown = 20; finish(); return; }
                    spring(jump); playSound(roarSound(), 1.6F, 1.2F);
                } else if (onGround() || isInWater()) crash(server);
            }
            case BOUND_RIGHT, BOUND_LEFT -> {
                if (t < BOUND_OFF) stand();
                else if (t == BOUND_OFF) { spring(launch); playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.9F); }
                else if (onGround() && t > 6) stand();
            }
            default -> stand();
        }
        if (t >= LENGTH[action] && action() == action) { if (blow(action)) cooldown = 1; finish(); }
    }
    /** It stays where it is, still falling if it is in the air. */
    private void stand() { getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); if (onGround()) setDeltaMovement(0, getDeltaMovement().y, 0); }
    private void spring(Vec3 jump) { getNavigation().stop(); setSpeed(0); setZza(0); setOnGround(false); setDeltaMovement(jump); hasImpulse = true; hurtMarked = true; }
    private void face(Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, 30)); yBodyRot = getYRot(); yHeadRot = getYRot();
    }

    // --- The blows ---
    /** The model's point on that tick of what it is doing, in the world. */
    Vec3 at(String clip, String point, float tick) {
        Vec3 p = paths().at(clip, point, tick), ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(right.scale(p.x)).add(0, p.y, 0).add(ahead.scale(p.z));
    }
    /** How far ahead of its feet the fists come down. */
    double fists() { return paths().at("attack_r", "mao_d", HIT[RIGHT]).z; }
    private double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    boolean withinReach(LivingEntity target) {
        double up = target.getY() - getY();
        return gap(target) <= fists() && up < getBbHeight() && up + target.getBbHeight() > -1.5;
    }
    void startBlow(LivingEntity target) {
        int kind;
        do kind = 1 + random.nextInt(3); while (kind == lastBlow);
        startBlow(target, kind);
    }
    void startBlow(LivingEntity target, int kind) {
        lastBlow = kind; begin(kind); getNavigation().stop(); face(target.position());
        playSound(SoundEvents.RAVAGER_ATTACK, 1.2F, 0.8F + random.nextFloat() * 0.2F);
    }
    /** The fists come down: everyone in front of them is hit, but not other apes. */
    private void strike(ServerLevel server, int kind) {
        double reach = fists() + 1.1, wide = kind == SLAM ? 2.2 : 1.7;
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        for (LivingEntity victim : near(server, reach + 1)) {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            if (along + half < 0.5 || along - half > reach || side - half > wide || to.y > getBbHeight() || to.y + victim.getBbHeight() < -1.5) continue;
            hit(victim, kind == SLAM ? SLAM_FORCE : 1);
        }
        for (String fist : kind == SLAM ? new String[]{"mao_d", "mao_e"} : new String[]{kind == RIGHT ? "mao_d" : "mao_e"}) thud(server, at(CLIPS[kind], fist, HIT[kind]), 0.7, kind == SLAM ? 26 : 18);
        playSound(SoundEvents.MACE_SMASH_GROUND, 1.2F, kind == SLAM ? 0.6F : 0.8F);
    }
    private List<LivingEntity> near(ServerLevel server, double range) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 1.5, range), e -> e != this && !(e instanceof ApeEntity) && e.isAlive() && !(e instanceof Player player && (player.isCreative() || player.isSpectator())));
    }
    private boolean hit(LivingEntity victim, float force) {
        var damage = getAttribute(Attributes.ATTACK_DAMAGE); double base = damage.getBaseValue();
        damage.setBaseValue(base * force);
        try { return doHurtTarget(victim); } finally { damage.setBaseValue(base); }
    }
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim && victim.isAlive() && level() instanceof ServerLevel server) stun(server, victim);
        return hit;
    }
    /** Holds its victim still for a second and a half; once it comes to, no ape can stun it again for four seconds. */
    private void stun(ServerLevel server, LivingEntity victim) {
        long now = server.getGameTime();
        server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.8), victim.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
        if (victim.getPersistentData().getLong(STEADY) > now) return;
        victim.getPersistentData().putLong(STEADY, now + STUN_TICKS + STUN_REST);
        Paralysis.apply(victim, STUN_TICKS); daze(victim);
        for (int i = 0; i < 8; i++) {   // stars circling the stunned head
            double a = i * Math.PI / 4;
            server.sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX() + Math.cos(a) * 0.5, victim.getY() + victim.getBbHeight() + 0.2, victim.getZ() + Math.sin(a) * 0.5, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.RAVAGER_STUNNED, 1.2F, 0.7F);
    }
    private void thud(ServerLevel server, Vec3 at, double wide, int count) {
        BlockPos pos = BlockPos.containing(at.x, at.y, at.z); BlockState ground = server.getBlockState(pos);
        for (int i = 0; i < 3 && ground.isAir(); i++) ground = server.getBlockState(pos = pos.below());
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, pos.getY() + 1.1, at.z, count, wide, 0.1, wide, 0.15);
    }

    // --- Leaping and hopping ---
    /** The push that lands it on its prey with nothing in the way, trying higher and higher arcs; null if there is none. */
    Vec3 leapAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double flat = to.horizontalDistance();
        if (flat < 1.5 || flat > LEAP_MAX + 4 || to.y > 5 || to.y < -10 || !hasLineOfSight(target) || !safeAt(target.position(), 3)) return null;
        Vec3 way = to.multiply(1, 0, 1).scale(1 / flat);
        for (double up = 0.62; up < 1.15; up += 0.13) { Vec3 jump = arc(way, flat, to.y, up, 1.7); if (jump != null) return jump; }
        return null;
    }
    /** A jump of that upward speed that covers {@code flat} blocks and comes down {@code rise} above here, if its body fits all the way. */
    private Vec3 arc(Vec3 way, double flat, double rise, double up, double fastest) {
        double y = 0, vy = up; int ticks = 0;
        while (ticks < 50) { y += vy; ticks++; vy = (vy - getGravity()) * 0.98; if (vy < 0 && y <= rise) break; }
        double top = 0, v = up; for (double h = 0; v > 0; v = (v - getGravity()) * 0.98) top = h += v;
        double speed = flat * 0.09 / (1 - Math.pow(0.91, ticks));
        if (top < rise + 0.3 || speed > fastest) return null;
        AABB box = getBoundingBox().deflate(0.15, 0, 0.15).move(0, 0.1, 0); double x = 0, vx = speed; y = 0; vy = up;
        for (int i = 1; i <= ticks - 2; i++) {
            x += vx; y += vy; vx *= 0.91; vy = (vy - getGravity()) * 0.98;
            if (i % 2 == 0 && blocked(box.move(way.x * x, y, way.z * x))) return null;
        }
        return new Vec3(way.x * speed, up, way.z * speed);
    }
    private boolean blocked(AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level().getBlockState(pos);
            if (!state.isAir() && !tears(state) && state.getCollisionShape(level(), pos).toAabbs().stream().anyMatch(part -> part.move(pos).intersects(box))) return true;
        }
        return false;
    }
    /** Solid ground at most {@code drop} blocks under that spot, and neither lava, fire nor deep water on it. */
    private boolean safeAt(Vec3 at, int drop) {
        BlockPos pos = BlockPos.containing(at.x, at.y + 0.2, at.z);
        for (int i = 0; i <= drop; i++, pos = pos.below()) {
            var fluid = level().getFluidState(pos);
            if (fluid.is(FluidTags.LAVA) || fluid.is(FluidTags.WATER) && level().getFluidState(pos.below()).is(FluidTags.WATER)) return false;
            PathType type = WalkNodeEvaluator.getPathTypeStatic(this, pos);
            if (type == PathType.DAMAGE_FIRE || type == PathType.DAMAGE_OTHER || type == PathType.LAVA) return false;
            if (!level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty()) return !level().getFluidState(pos.below()).is(FluidTags.LAVA);
        }
        return false;
    }
    boolean startLeap(LivingEntity target) {
        if (leapAt(target) == null) return false;
        begin(LEAP); leapCooldown = 70 + random.nextInt(50); face(target.position()); getNavigation().stop(); return true;
    }
    /** It comes down fists first: whoever is under it is hurt and thrown aside. */
    private void crash(ServerLevel server) {
        begin(LAND); setDeltaMovement(0, getDeltaMovement().y, 0);
        thud(server, at("land", "mao_d", 1), 0.8, 24); thud(server, at("land", "mao_e", 1), 0.8, 24);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.7F);
        for (LivingEntity victim : near(server, 1.3)) {
            if (victim.getY() > getY() + 2.5 || !hit(victim, LANDING_FORCE)) continue;
            Vec3 out = victim.position().subtract(position()).multiply(1, 0, 1); out = out.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : out.normalize();
            double loose = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (loose > 0) { victim.setDeltaMovement(out.x * 0.9 * loose, 0.38 * loose, out.z * 0.9 * loose); victim.hurtMarked = true; }
        }
    }
    /** Hops to one side as it closes in, wherever there is ground to land on and nothing in the way. */
    boolean startBound(LivingEntity target) {
        Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1).normalize(); int first = random.nextBoolean() ? 1 : -1;
        for (int side : new int[]{first, -first}) {   // 1: its right
            Vec3 way = new Vec3(-toward.z * side, 0, toward.x * side).add(toward.scale(0.35)).normalize(), end = position().add(way.scale(3.4)); double half = getBbWidth() * 0.4;
            boolean safe = safeAt(end, 1);
            for (int i = 0; i < 4 && safe; i++) safe = safeAt(end.add(i % 2 == 0 ? half : -half, 0, i < 2 ? half : -half), 1);
            Vec3 jump = safe ? arc(way, 3.4, 0, 0.36, 1.2) : null;
            if (jump == null) continue;
            face(target.position()); launch = jump; begin(side > 0 ? BOUND_RIGHT : BOUND_LEFT); boundCooldown = 30 + random.nextInt(30); return true;
        }
        boundCooldown = 10; return false;
    }

    // --- Roaring ---
    abstract SoundEvent roarSound();
    /** Rears up and beats its chest before a new victim: not one at arm's length, and not again for half a minute. */
    void notice(LivingEntity target) {
        if (target == lastTarget) return;
        lastTarget = target;
        if (level().getGameTime() < nextRoar || !onGround() || gap(target) < fists() + 2 || !hasLineOfSight(target)) return;
        nextRoar = level().getGameTime() + ROAR_EVERY; begin(ROAR); getNavigation().stop();
    }

    /** It runs its prey down, roaring first, and chooses between a blow, a leap and a hop to the side. */
    class HuntGoal extends Goal {
        private int repath;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || action() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = 0; setAggressive(true); }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE || Paralysis.paralyzed(ApeEntity.this)) return;
            notice(target);
            if (action() != NONE) return;
            boolean near = withinReach(target);
            if (near && cooldown == 0 && hasLineOfSight(target)) { startBlow(target); return; }
            if (onGround() && !near) {
                double distance = distanceTo(target);
                if (leapCooldown == 0 && distance >= LEAP_MIN && distance <= LEAP_MAX && random.nextInt(8) == 0) { if (startLeap(target)) return; leapCooldown = 15; }
                if (boundCooldown == 0 && distance > 6 && random.nextInt(12) == 0 && startBound(target)) return;
            }
            if (--repath <= 0) { repath = 5 + random.nextInt(5); if (gap(target) > fists() * 0.6) getNavigation().moveTo(target, 1.3); else getNavigation().stop(); }
        }
    }

    // --- Client: what the renderer needs ---
    public int actionStarted = -100;
    private int shown, faded; private float turn = 1, turnO = 1, fadedTicks;
    private float stride, strideO, gait, gaitO, pace, paceO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** What it does now and what it did before, and how far it has gone from one to the other. */
    public String shown() { return CLIPS[shown]; }
    public String faded() { return CLIPS[faded]; }
    public float fadedTicks() { return fadedTicks + tickCount - actionStarted; }
    public float turned(float partial) { return Mth.lerp(partial, turnO, turn); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == shown) return;
        faded = shown; fadedTicks = tickCount - actionStarted; shown = action(); actionStarted = tickCount; turn = turnO = 0;
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        strideO = stride; gaitO = gait; paceO = pace; turnO = turn;
        turn = Mth.approach(turn, 1, shown == NONE ? 0.2F : 0.34F);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo); boolean stepping = shown == NONE && (onGround() || isInWater());
        if (moved > 3 || !stepping) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.2F : 0.25F) ? 1 : 0, 0.15F);
        float before = stride;
        stride += moved / Mth.lerp(gait, paths().stride("walk"), paths().stride("run"));
        if (pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.5F, 1.1F, false);
    }
    /** The steps are heard when its fists and feet come down (see tick). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return super.causeFallDamage(distance - 6, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.POLAR_BEAR_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.POLAR_BEAR_DEATH; }
}
