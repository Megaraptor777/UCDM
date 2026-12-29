package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Speedon: a raptor of the plains and meadows that only comes out while it rains, and leaves with the storm. It hunts animals, villagers and
 * players at a run, and never stops to fight: half a second before it bites, its lines light up from the tail to the head, and it goes straight
 * for where its prey will be; its mouth closes as it passes, and then it curves around and comes back. A bite that lands sends a bolt out of it
 * into its victim, which hurts and slows them. No lightning harms it. It runs on water as fast as on land, on top of it (see {@link #ride}).
 * The animations are its model's own (Recursos/speedon).
 */
public class SpeedonEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "speedon_biomes"));
    public static final float BOLT_DAMAGE = 5;
    public static final int SHOCK_TICKS = 40;

    public static final int NONE = 0, BITE = 1;
    /** From {@link #LOCK} on it no longer aims; its mouth closes on {@link #SNAP}; how long the whole bite takes, and at least how long until the next. */
    static final int LOCK = 3, SNAP = 10, BITE_TICKS = 18, REST_TICKS = 14;
    /** How far ahead of its middle its mouth closes, and how far to the side of its prey its body goes by. */
    static final double MOUTH = 2.0, ASIDE = 1.05;
    static final int DEATH_TICKS = 36, LEAVE_TICKS = 60, BOLT_TICKS = 7;
    private static final double HUNT = 1.2;
    private static final ModelPaths PATHS = new ModelPaths("speedon");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SpeedonEntity.class, EntityDataSerializers.INT);
    /** Whom its bolt is on its way to; 0 for no one. */
    private static final EntityDataAccessor<Integer> STRUCK = SynchedEntityData.defineId(SpeedonEntity.class, EntityDataSerializers.INT);

    private final BodyPart head = new BodyPart(this, 0.9F, 0.75F), neck = new BodyPart(this, 0.75F, 0.95F), tail = new BodyPart(this, 0.8F, 0.75F), tip = new BodyPart(this, 0.6F, 0.6F);
    private final BodyPart[] parts = {head, neck, tail, tip};
    private int actionTicks, rest, struckTicks, leaving;
    private boolean cameWithRain;
    private LivingEntity prey;
    /** Where its prey should be as the mouth closes. */
    private Vec3 aimed = Vec3.ZERO;
    private Vec3 skid = Vec3.ZERO;

    public SpeedonEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 15;
        moveControl = new RunnerControl(this);
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.WATER_BORDER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.57).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(STRUCK, 0); }
    public int action() { return entityData.get(ACTION); }
    private void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putBoolean("CameWithRain", cameWithRain); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); cameWithRain = tag.getBoolean("CameWithRain"); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(3, new LeaveGoal());
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- Running on water: on top of the surface, as on ground, whatever its speed ---
    @Override public boolean canStandOnFluid(FluidState fluid) { return !isDeadOrDying() && fluid.is(FluidTags.WATER); }
    @Override public boolean isPushedByFluid(net.neoforged.neoforge.fluids.FluidType type) { return isDeadOrDying() && super.isPushedByFluid(type); }
    @Override protected PathNavigation createNavigation(Level level) { return new WaterRunnerNavigation(this, level); }
    static class WaterRunnerNavigation extends GroundPathNavigation {
        WaterRunnerNavigation(SpeedonEntity mob, Level level) { super(mob, level); }
        @Override protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new WalkNodeEvaluator(); nodeEvaluator.setCanPassDoors(true); nodeEvaluator.setCanFloat(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
        @Override protected boolean hasValidPathType(PathType type) { return type == PathType.WATER || type == PathType.WATER_BORDER || super.hasValidPathType(type); }
        /** At its speed, going from block to block makes it swerve: it heads for the farthest one that it can reach in a straight line, and one it is about to run past counts as reached. */
        @Override protected void followThePath() {
            SpeedonEntity beast = (SpeedonEntity) mob; int next = path.getNextNodeIndex(), last = path.getNodeCount() - 1;
            for (int i = Math.min(next + 10, last); i > next; i--) if (beast.straight(path.getEntityPosAtNode(mob, i))) { path.setNextNodeIndex(i); break; }
            Vec3 to = path.getNextEntityPos(mob);
            if (Math.abs(to.y - mob.getY()) < 1 && Math.hypot(to.x - mob.getX(), to.z - mob.getZ()) < 0.5 + beast.went * 0.8) { path.advance(); return; }
            super.followThePath();
        }
        @Override public boolean isStableDestination(BlockPos pos) { return level.getFluidState(pos).is(FluidTags.WATER) || super.isStableDestination(pos); }
    }
    /** It turns in a curve, and slows down for a sharp one, in place of spinning on the spot at full speed. */
    static class RunnerControl extends MoveControl {
        RunnerControl(SpeedonEntity beast) { super(beast); }
        @Override public void tick() {
            boolean goes = operation == Operation.MOVE_TO; float off = goes ? Mth.degreesDifferenceAbs(mob.getYRot(), ((SpeedonEntity) mob).bearing(new Vec3(wantedX, wantedY, wantedZ))) : 0;
            super.tick();
            if (goes && off > 25) mob.setSpeed(mob.getSpeed() * Mth.clamp(1 - (off - 25) / 110, 0.4F, 1));
        }
        @Override protected float rotlerp(float from, float to, float most) { return super.rotlerp(from, to, Math.min(most, 24)); }
    }
    /** How high the water under its feet, or over them, reaches; NaN if there is none there. */
    public double surface() {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(getX(), Mth.floor(getY() + 0.3), getZ());
        if (!level().getFluidState(pos).is(FluidTags.WATER)) pos.move(0, -1, 0);
        FluidState fluid = level().getFluidState(pos);
        if (!fluid.is(FluidTags.WATER)) return Double.NaN;
        for (int i = 0; i < 6 && level().getFluidState(pos.above()).is(FluidTags.WATER); i++) { pos.move(0, 1, 0); fluid = level().getFluidState(pos); }
        return pos.getY() + fluid.getHeight(level(), pos);
    }
    /** Whether the water carries it now. */
    public boolean rides() { double up = surface() - getY(); return !isDeadOrDying() && up > -0.25; }
    /** On water it moves with the grip of the ground, its feet kept on the surface: the water neither slows it nor makes it bob. */
    private boolean ride() {
        if (!rides() || getDeltaMovement().y > 0.3) return false;
        Vec3 motion = getDeltaMovement(); setDeltaMovement(motion.x, Mth.clamp(surface() + 0.02 - getY(), -0.2, 0.35), motion.z); setOnGround(true); resetFallDistance(); return true;
    }
    @Override public void travel(Vec3 input) {
        boolean rides = isControlledByLocalInstance() && ride();
        super.travel(input);
        if (rides) { setDeltaMovement(getDeltaMovement().multiply(1, 0, 1)); setOnGround(true); }
    }

    // --- The bite in passing ---
    private boolean attackable(LivingEntity victim) {
        return victim != this && victim.isAlive() && (victim == prey || !(victim instanceof SpeedonEntity)) && !SagekiRules.allied(this, victim)
                && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    private boolean clear(LivingEntity victim) {
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(position().add(0, 1.3, 0), victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    void startBite(LivingEntity target) { prey = target; aimed = target.position(); act(BITE); playSound(UCDM.SPEEDON_CHARGE.get(), 1.2F, 0.95F + random.nextFloat() * 0.1F); }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (rest > 0) rest--;
        if (struckTicks > 0 && --struckTicks == 0) entityData.set(STRUCK, 0);
        if (level().isRaining()) cameWithRain = true;
        if (action() == NONE) return;
        int t = ++actionTicks;
        if (t == SNAP) snap((ServerLevel) level());
        if (t >= BITE_TICKS) { prey = null; act(NONE); rest = REST_TICKS; }
    }
    /** Where its mouth is, at the end of a neck that turns with its head. */
    public Vec3 mouth(float bodyYaw, float headYaw) { return position().add(BodyPart.offset(bodyYaw, 0, 1.35, 0.75)).add(BodyPart.offset(headYaw, 0, 0, MOUTH - 0.75)); }
    /** The mouth closes: its prey, or else the nearest one there, is bitten. */
    private void snap(ServerLevel server) {
        playSound(UCDM.SPEEDON_BITE.get(), 1.1F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 mouth = mouth(yBodyRot, Mth.approachDegrees(yBodyRot, bearing(aimed), 75));   // its neck reaches to the side it aimed at
        server.getEntitiesOfClass(LivingEntity.class, new AABB(mouth.x - 0.65, getY() - 0.4, mouth.z - 0.65, mouth.x + 0.65, getY() + 2.3, mouth.z + 0.65), victim -> attackable(victim) && clear(victim))
                .stream().min(Comparator.comparingDouble(victim -> victim == prey ? -1 : victim.getBoundingBox().getCenter().distanceToSqr(mouth))).ifPresent(this::doHurtTarget);
    }
    /** Every bite that lands sends a bolt out of it into the victim. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) strike(victim);
        return hit;
    }
    void strike(LivingEntity victim) {
        if (!(level() instanceof ServerLevel server)) return;
        entityData.set(STRUCK, victim.getId()); struckTicks = BOLT_TICKS;
        playSound(UCDM.SPEEDON_BOLT.get(), 1, 0.95F + random.nextFloat() * 0.15F);
        victim.invulnerableTime = 0;
        if (PrimordialEnergy.hurt(victim, damageSources().lightningBolt(), BOLT_DAMAGE, Release.THUNDER)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHOCK_TICKS, 1), this);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.5), victim.getZ(), 24, 0.35, 0.5, 0.35, 0.25);
    }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypes.LIGHTNING_BOLT) && super.hurt(source, amount); }
    @Override public void thunderHit(ServerLevel level, LightningBolt bolt) { }
    /** As it goes by, it brushes past them. */
    @Override public boolean isPushable() { return action() != BITE && super.isPushable(); }
    @Override protected void doPush(Entity entity) { if (action() != BITE) super.doPush(entity); }

    private float bearing(Vec3 to) { return (float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    /** Runs the way it faces, turning at most that much towards {@code heading}; {@code pace} in blocks a tick. */
    private void drive(float heading, float turn, double pace) {
        getNavigation().stop();
        float yaw = Mth.approachDegrees(getYRot(), heading, turn); setYRot(yaw); yBodyRot = yaw;
        if (pace < 0.02) return;
        Vec3 ahead = position().add(BodyPart.offset(yaw, 0, 0, 4)); double speed = getAttributeValue(Attributes.MOVEMENT_SPEED);
        getMoveControl().setWantedPosition(ahead.x, getY(), ahead.z, Math.min(HUNT, Math.sqrt(pace * 0.454 / 0.98) / speed));   // the pace a speed settles at, on ground
    }
    /** Whether it can run that far that way: no wall higher than its step, no drop deeper than three blocks, no lava. */
    boolean open(float yaw, double far) { return !Double.isNaN(way(yaw, far)); }
    /** The same, straight to there and with room for its shoulders. */
    private boolean straight(Vec3 to) {
        float yaw = bearing(to); double far = Math.hypot(to.x - getX(), to.z - getZ()), y = way(yaw, far);
        if (Double.isNaN(y) || Math.abs(y - to.y) > 1.1) return false;
        for (int side = -1; side <= 1; side += 2) { Vec3 at = BodyPart.offset(yaw, side * 0.5, 0, 0); if (Double.isNaN(way(position().add(at), yaw, far))) return false; }
        return true;
    }
    private double way(float yaw, double far) { return way(position(), yaw, far); }
    /** How high the ground is at the end of the way, or NaN if something is in it. */
    private double way(Vec3 from, float yaw, double far) {
        int y = Mth.floor(getY() + 0.1); BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 1; d <= far; d++) {
            Vec3 at = from.add(BodyPart.offset(yaw, 0, 0, d));
            if (!passes(pos.set(at.x, y, at.z)) && !passes(pos.set(at.x, ++y, at.z)) || !passes(pos.set(at.x, y + 1, at.z))) return Double.NaN;
            int drop = 0;
            while (passes(pos.set(at.x, y - 1, at.z)) && !level().getFluidState(pos).is(FluidTags.WATER)) { y--; if (++drop > 3 || !level().getFluidState(pos).isEmpty()) return Double.NaN; }
        }
        return y;
    }
    private boolean passes(BlockPos pos) { BlockState state = level().getBlockState(pos); return state.getCollisionShape(level(), pos).isEmpty() && !state.is(BlockTags.FIRE) && !state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.POWDER_SNOW); }
    private double ran() { return Math.hypot(getX() - xo, getZ() - zo); }   // only after its movement: see went
    /** How far it moved in its last tick: what its goals go by, as they think before it moves. */
    private double went;

    /** Goes after its prey and bites it as it goes by, over and over, without stopping. Where there is no room to pass, it bites where it stands. */
    class HuntGoal extends Goal {
        private int repath, away, side = 1;
        private float heading;
        private double left;
        private Vec3 seen;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || action() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = away = 0; seen = null; setAggressive(true); playSound(UCDM.SPEEDON_CALL.get(), 1.3F, 0.9F + random.nextFloat() * 0.15F); }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = action() == NONE || prey == null ? getTarget() : prey;
            if (target != null) getLookControl().setLookAt(target, 40, 40);
            Vec3 moves = target == null || seen == null ? Vec3.ZERO : target.position().subtract(seen); seen = target == null ? null : target.position();
            if (moves.horizontalDistanceSqr() > 1) moves = Vec3.ZERO;
            if (action() == BITE) { bite(target, moves); return; }
            if (target == null || !target.isAlive()) return;
            double far = Math.hypot(target.getX() - getX(), target.getZ() - getZ()); float to = bearing(target.position()), off = Mth.degreesDifferenceAbs(getYRot(), to);
            if (rest == 0 && Math.abs(target.getY() - getY()) < 2.5 && off < 35 && far <= MOUTH + Math.max(0.35, went) * (SNAP - 1) && clear(target)) { startBite(target); aim(target, moves); drive(heading, 25, open(heading, 2) ? left / SNAP : 0); return; }
            if (away > 0) {   // having passed, it goes on for a little and then curves around, wide
                away--; boolean turns = far > 4.5 || away < 12; float way = turns ? Mth.approachDegrees(getYRot(), to, 13) : getYRot();
                if (off < 20 && turns) { away = 0; repath = 0; }
                if (open(way, 3)) { drive(way, 13, 0.9); return; }
                for (int s : new int[]{side, -side}) if (open(getYRot() + s * 40, 3)) { side = s; drive(getYRot() + s * 40, 30, 0.6); return; }
                away = 0;
            }
            if (far < 3.4 && rest == 0 && clear(target)) { drive(to, 25, 0); return; }   // it turns on them
            if (Math.abs(target.getY() - getY()) < 1.5 && open(to, far - 1) && clear(target)) { drive(to, 20, off > 45 ? 0.45 : 1.01); repath = 0; return; }   // nothing in between: straight at them
            if (--repath > 0) return;
            repath = 3 + random.nextInt(3); getNavigation().moveTo(target, HUNT);
        }
        /** It goes for where its prey will be as the mouth closes, a little to one side, so that it passes them. */
        private void aim(LivingEntity target, Vec3 moves) {
            Vec3 there = target.position().add(new Vec3(moves.x, 0, moves.z).scale(SNAP - actionTicks)); aimed = there; double far = Math.hypot(there.x - getX(), there.z - getZ()); float to = bearing(there);
            float aside = (float) Math.toDegrees(Math.asin(Math.min(0.7, ASIDE / Math.max(far, 1.5))));
            if (far > 3.2) { if (!open(to + side * aside, far + 2)) side = -side; to += side * aside; }
            heading = to; left = Math.max(0, far * Math.cos(aside * Mth.DEG_TO_RAD) - MOUTH + 0.2);
        }
        private void bite(LivingEntity target, Vec3 moves) {
            if (actionTicks < LOCK && target != null && target.isAlive()) aim(target, moves); else left = Math.max(0, left - went);
            if (actionTicks < SNAP) { drive(heading, 25, open(heading, 2) ? left / (SNAP - actionTicks) : 0); return; }
            if (actionTicks == SNAP) { away = 34; for (int s : new int[]{side, -side}) if (open(heading, 3) || open(heading + s * 45, 4)) { side = s; break; } if (left > 0.6 || target != null && distanceToSqr(target) < 9 && Mth.degreesDifferenceAbs(heading, bearing(target.position())) < 25) heading += side * 40; }
            if (open(getYRot(), 3)) drive(heading, 12, 0.95); else if (!open(heading, 3)) { away = 0; drive(getYRot(), 0, 0); } else drive(heading, 40, 0.5);
        }
    }

    /** The rain is over: it runs off and is gone in a flash. One that never saw rain, or that someone named, stays. */
    class LeaveGoal extends Goal {
        private float way;
        LeaveGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return cameWithRain && !level().isRaining() && getTarget() == null && !isPersistenceRequired() && !requiresCustomPersistence() && !isPassenger() && !isLeashed(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { leaving = 0; Player near = level().getNearestPlayer(SpeedonEntity.this, 32); way = near == null ? random.nextFloat() * 360 : bearing(near.position()) + 180; playSound(UCDM.SPEEDON_CALL.get(), 1.2F, 1); }
        @Override public void tick() {
            if (!open(way, 4)) for (int turn = 30; turn <= 180; turn += 30) { if (open(way + turn, 4)) { way += turn; break; } if (open(way - turn, 4)) { way -= turn; break; } }
            boolean free = open(way, 2); drive(way, 16, free ? 0.95 : 0);
            if (++leaving >= LEAVE_TICKS) vanish();
        }
    }
    private void vanish() {
        ServerLevel server = (ServerLevel) level(); playSound(UCDM.SPEEDON_VANISH.get(), 1.4F, 1);
        server.sendParticles(ParticleTypes.FLASH, getX(), getY(0.6), getZ(), 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 50, 0.5, 0.7, 0.5, 0.6); discard();
    }

    // --- Its body: what the renderer needs, and where its head and tail are ---
    private int actionStarted = -100, struckAt = -100;
    private float pace, paceO, gait, gaitO, stride, strideO, plumes = 0, plumesO, spring, lean, leanO, hunt, huntO, lastYaw;
    private float feet;
    /** 0 still, 1 moving; and then 0 at a walk, 1 at a run. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How many loops of its gait its legs have done. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 lowered, 1 bristled, a little more as they spring up. */
    public float plumes(float partial) { return Mth.lerp(partial, plumesO, plumes); }
    public float hunt(float partial) { return Mth.lerp(partial, huntO, hunt); }
    /** How far it leans into the curve, in degrees, to its left. */
    public float lean(float partial) { return Mth.lerp(partial, leanO, lean); }
    /** Ticks since its last bite began. */
    public float biteFor(float partial) { return tickCount + partial - actionStarted; }
    /** Whom its bolt is hitting, or null, and for how many ticks. */
    public Entity struck() { int id = entityData.get(STRUCK); return id == 0 ? null : level().getEntity(id); }
    public float struckFor(float partial) { return tickCount + partial - struckAt; }
    /** How brightly each stretch of its body shines, from the tail (0) to the head (3): before a bite they light up one after the other. */
    public float lit(int stretch, float partial) {
        if (isDeadOrDying()) { float t = deathTime + partial; return t > 22 + 2 * stretch ? 0 : (((int) t * 7 + stretch * 3) % 5 < 2 ? 0.15F : 0.8F) * (1 - t / 34); }
        float calm = 0.3F + 0.3F * hunt(partial), t = biteFor(partial);
        if (t < 0 || t > BITE_TICKS + 6) return calm;
        return t < SNAP ? Mth.lerp(Mth.clamp((t - stretch * 2.2F) / 2, 0, 1), calm * 0.5F, 1) : Mth.lerp(Mth.clamp((t - SNAP - 3) / 10, 0, 1), 1, calm);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key) && action() == BITE) actionStarted = tickCount;
        if (STRUCK.equals(key) && entityData.get(STRUCK) != 0) struckAt = tickCount;
    }
    @Override public void tick() {
        super.tick();
        went = ran(); if (went > 4) went = 0;
        motion();
        String now = isDeadOrDying() ? "death" : pace > 0.5F ? gait > 0.5F ? "run" : "walk" : "idle"; float at = isDeadOrDying() ? deathTime : pace > 0.5F ? stride * 20 : tickCount;
        float turn = Mth.wrapDegrees(getYHeadRot() - yBodyRot) * (isDeadOrDying() ? 0 : 1); place(head, now, "cabeca", at, Mth.clamp(turn, -75, 75)); place(neck, now, "pescoco", at, Mth.clamp(turn, -75, 75) * 0.4F); place(tail, now, "cauda", at, 0); place(tip, now, "ponta", at, 0);
    }
    /** {@code turned}: the parts ahead of its chest swing with its neck. */
    private void place(BodyPart part, String animation, String name, float tick, float turned) {
        Vec3 at = PATHS.at(animation, name, tick); double front = at.z;
        if (turned != 0) { Vec3 swung = BodyPart.offset(turned, at.x, 0, front - 0.6); at = new Vec3(-swung.x, at.y, swung.z + 0.6); }
        part.place(at.x, at.y - part.getBbHeight() / 2, at.z);
    }
    private void motion() {
        paceO = pace; gaitO = gait; strideO = stride; plumesO = plumes; leanO = lean; huntO = hunt;
        double flat = ran(); if (flat > 4) flat = 0;
        boolean up = isAggressive() || hurtTime > 0 || action() != NONE || leaving > 0; hunt = Mth.approach(hunt, up ? 1 : 0, 0.1F);
        spring = (spring + ((up ? 1 : 0) - plumes) * 0.3F) * 0.62F; plumes = Mth.clamp(plumes + spring, 0, 1.15F);
        pace = Mth.approach(pace, Math.min(1, (float) flat / 0.05F), 0.2F); gait = Mth.approach(gait, Mth.clamp(((float) flat - 0.16F) / 0.14F, 0, 1), 0.2F);
        stride += (float) flat / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        float turned = Mth.wrapDegrees(yBodyRot - lastYaw); lastYaw = yBodyRot; lean = Mth.lerp(0.3F, lean, Mth.clamp(-turned * 1.7F, -22, 22) * gait);
        if (!level().isClientSide || isDeadOrDying()) return;
        boolean wet = rides(); Vec3 back = BodyPart.offset(yBodyRot, 0, 0, -1);
        if (Mth.floor(stride * 2) != Mth.floor(strideO * 2) && pace > 0.5F && (onGround() || wet)) {   // a foot comes down
            float loud = 0.25F + 0.45F * gait;
            if (wet) {
                level().playLocalSound(getX(), getY(), getZ(), UCDM.SPEEDON_WATER_STEP.get(), SoundSource.HOSTILE, loud, 0.9F + random.nextFloat() * 0.25F, false);
                double side = Mth.floor(stride * 2) % 2 == 0 ? 0.33 : -0.33; Vec3 foot = position().add(BodyPart.offset(yBodyRot, side, 0.05, 0.4));
                for (int i = 0; i < 10 + 14 * gait; i++) level().addParticle(ParticleTypes.SPLASH, foot.x + random.nextGaussian() * 0.15, foot.y, foot.z + random.nextGaussian() * 0.15, back.x * 0.2, 0.25 + 0.2 * random.nextFloat(), back.z * 0.2);
            } else {
                level().playLocalSound(getX(), getY(), getZ(), UCDM.SPEEDON_STEP.get(), SoundSource.HOSTILE, loud, 0.9F + random.nextFloat() * 0.2F, false); BlockState ground = getBlockStateOn();
                if (gait > 0.5F && !ground.isAir()) for (int i = 0; i < 5; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), back.x * 0.1, 0.12, back.z * 0.1);
            }
        }
        if (wet && gait > 0.5F) for (int side = -1; side <= 1; side += 2) {   // its wake opens behind it, on the surface
            Vec3 at = position().add(BodyPart.offset(yBodyRot, side * (0.3 + 0.35 * random.nextFloat()), 0.05, -0.3 - random.nextFloat() * flat)); level().addParticle(ParticleTypes.FISHING, at.x, at.y, at.z, back.x * 0.06, 0.02, back.z * 0.06);
        }
        if (random.nextFloat() < 0.06F + 0.5F * gait) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getY() + 0.3 + random.nextDouble() * 1.3, getRandomZ(0.5), back.x * 0.1, 0, back.z * 0.1);
    }

    // --- Its death: it stumbles, falls on its chest and skids ---
    @Override public void die(DamageSource source) { skid = getDeltaMovement().multiply(1, 0, 1); if (skid.length() > 0.9) skid = skid.normalize().scale(0.9); super.die(source); }
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) {
            if (deathTime < 16 && onGround() && !getBlockStateOn().isAir()) for (int i = 0; i < 4; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getRandomX(0.6), getY() + 0.1, getRandomZ(0.6), 0, 0.12, 0);
            if (deathTime < 24 && random.nextInt(3) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0.05, 0);
            if (deathTime == 8) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.HOSTILE, 1, 1.1F, false);
            return;
        }
        if (deathTime < 18) { skid = skid.scale(0.86); setDeltaMovement(skid.x, getDeltaMovement().y, skid.z); }
        if (deathTime < DEATH_TICKS || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    /** Plains and meadows, only while it rains or storms. */
    public static boolean canSpawn(EntityType<SpeedonEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        return level.getLevel().isRaining() && level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES);
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.SPEEDON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.SPEEDON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.SPEEDON_DEATH.get(); }
    /** Its feet are heard as its legs move (see motion). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override protected void playSwimSound(float volume) { }
    @Override public int getAmbientSoundInterval() { return 160; }
}
