package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Turcrab: an armoured animal of the swamps and beaches, half turtle and half crab. It is neutral, but hurting one brings every
 * Turcrab around down on the attacker. It walks slowly and swims much faster, and breathes underwater. In a fight it circles its foe
 * sideways: a pincer draws back wide open and only hurts as it snaps shut, half a second later; that pinch may snatch the item from a
 * player's hand, which its right claw then keeps (hitting harder if it is a weapon or tool, whose attack damage it takes) until it dies.
 * From a free claw it shoots a jet of water that hits for 1 every 2 ticks, through the invulnerability that follows a hit, but turns
 * after its target slowly. The young flee instead of fighting. Kelp tempts it and makes two breed. The animations are its model's own
 * (Recursos/turcrab).
 */
public class TurcrabEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "turcrab_biomes"));
    public static final double JET_MIN = 2.5, JET_RANGE = 12, GIVE_UP = 24;
    /** The water leaves its claw from {@link #JET_WINDUP} to {@link #JET_TICKS}; the claw is down again by {@link #JET_END}. */
    public static final int JET_TICKS = 32, JET_WINDUP = 6, JET_COOLDOWN = 70;
    public static final float JET_DAMAGE = 1, STEAL_CHANCE = 0.3F;
    /** How far the jet turns after its target, in degrees a tick: someone who runs across it stays ahead of it. */
    public static final float JET_TURN = 0.6F;

    public static final int NONE = 0, PINCH_RIGHT = 1, PINCH_LEFT = 2, GRAB = 3, JET_RIGHT = 4, JET_LEFT = 5;
    /** The pincer shuts on {@link #SNAP}, having stopped aiming on {@link #LOCK}. */
    static final int LOCK = 7, SNAP = 10, PINCH_TICKS = 19, GRAB_TICKS = 28, JET_END = 40, DEATH_TICKS = 34;
    /** How far ahead of its middle a pincer reaches as it shuts, and to each side of it. */
    static final double REACH = 2.45, WIDE = 0.6;
    /** How deep the water has to be for it to swim, and how fast it does, in blocks a tick. */
    static final double SWIM_DEPTH = 0.9, SWIM_SPEED = 0.32;
    private static final ModelPaths PATHS = new ModelPaths("turcrab");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(TurcrabEntity.class, EntityDataSerializers.INT);

    private final BodyPart head = new BodyPart(this, 0.5F, 0.55F), right = new BodyPart(this, 0.5F, 0.45F), left = new BodyPart(this, 0.5F, 0.45F), tail = new BodyPart(this, 0.5F, 0.45F);
    private final BodyPart[] parts = {head, right, left, tail};
    private int jetCooldown = 40, actionTicks, rest;
    private LivingEntity prey;
    /** Where it swims to, in blocks a tick. */
    private Vec3 wish = Vec3.ZERO;

    public TurcrabEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        xpReward = 8;
        moveControl = new CrabControl(this);
        setPathfindingMalus(PathType.WATER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(NeoForgeMod.SWIM_SPEED, 3.0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE); }
    public int action() { return entityData.get(ACTION); }
    private void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    public boolean jets() { return action() >= JET_RIGHT; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new FleeGoal());
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(3, new BreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 1.0, stack -> stack.is(Items.KELP), false));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheColonyGoal());
    }

    /** Hurt, it turns on the attacker, and so does every Turcrab within 16 blocks: a young one only calls the others. */
    class DefendTheColonyGoal extends TargetGoal {
        private int lastHurt = Integer.MIN_VALUE;
        DefendTheColonyGoal() { super(TurcrabEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            if (!isBaby()) setTarget(attacker);
            for (TurcrabEntity member : level().getEntitiesOfClass(TurcrabEntity.class, getBoundingBox().inflate(16), c -> c != TurcrabEntity.this && !c.isBaby() && c.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }
    /** Hurt, a young one runs away from its attacker. */
    class FleeGoal extends Goal {
        private int until;
        FleeGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return isBaby() && getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 100; }
        @Override public boolean canContinueToUse() { return isBaby() && tickCount < until; }
        @Override public void start() { until = tickCount + 100; getNavigation().stop(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity attacker = getLastHurtByMob();
            if (attacker == null) return;
            if (tickCount - getLastHurtByMobTimestamp() < 20) until = tickCount + 100;
            if (!getNavigation().isDone()) return;
            Vec3 to = DefaultRandomPos.getPosAway(TurcrabEntity.this, 14, 6, attacker.position());
            if (to != null) getNavigation().moveTo(to.x, to.y, to.z, 1.8);
        }
    }

    // --- walking, sidling and swimming ---
    @Override public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override protected PathNavigation createNavigation(Level level) { return new CloseIn.ShoreNavigation(this, level); }
    /** In shallower water it wades. */
    public boolean swimming() { return isInWater() && getFluidHeight(FluidTags.WATER) > SWIM_DEPTH * getAgeScale(); }
    /** On land it walks where it faces, or sideways when told to; in the water it swims straight there, up and down too. */
    static class CrabControl extends MoveControl {
        private float ahead, aside; private boolean sidles;
        CrabControl(TurcrabEntity crab) { super(crab); }
        /** For this tick, at the pace of a walk: how much ahead and how much to its right, up to 1. */
        void sidle(float ahead, float aside) { this.ahead = ahead; this.aside = aside; sidles = true; operation = Operation.WAIT; }
        @Override public void tick() {
            TurcrabEntity crab = (TurcrabEntity) mob; crab.wish = Vec3.ZERO; crab.setXxa(0);
            if (sidles) {
                sidles = false; float speed = 1.2F * (float) crab.getAttributeValue(Attributes.MOVEMENT_SPEED);
                if (crab.swimming()) { crab.wish = BodyPart.offset(crab.getYRot(), aside, 0, ahead).scale(SWIM_SPEED * 0.6); return; }
                crab.setSpeed(speed); crab.setZza(ahead * speed); crab.setXxa(-aside * speed); return;
            }
            if (operation != Operation.MOVE_TO || !crab.swimming()) { super.tick(); return; }
            operation = Operation.WAIT; Vec3 way = new Vec3(wantedX, wantedY, wantedZ).subtract(crab.position()); double far = way.length();
            crab.setZza(0);
            if (far < 0.1) return;
            if (way.horizontalDistanceSqr() > 0.04) crab.setYRot(Mth.approachDegrees(crab.getYRot(), crab.bearing(new Vec3(wantedX, wantedY, wantedZ)), 14));
            crab.wish = way.scale(Math.min(1.25, speedModifier) * SWIM_SPEED / Math.max(far, 0.6));
        }
    }
    @Override public void travel(Vec3 input) {
        if (!isControlledByLocalInstance() || !swimming()) {
            super.travel(input);
            if (horizontalCollision && isInWater() && zza > 0 && tickCount - swam < 20) setDeltaMovement(getDeltaMovement().x, 0.45, getDeltaMovement().z);   // it hops onto a bank a block above the water
            return;
        }
        swam = tickCount;
        Vec3 to = wish.lengthSqr() < 1e-6 ? new Vec3(0, -0.03, 0) : wish;   // left alone, it settles on the bottom
        if (horizontalCollision && wish.horizontalDistanceSqr() > 1e-4) to = new Vec3(to.x, 0.32, to.z);   // over a ledge, or out onto the bank
        else if (to.y > 0 && getFluidHeight(FluidTags.WATER) < 1.15 * getAgeScale()) to = new Vec3(to.x, 0, to.z);   // its back stays at the surface
        setDeltaMovement(getDeltaMovement().lerp(to, 0.18));
        move(MoverType.SELF, getDeltaMovement()); calculateEntityAnimation(false);
    }
    /** In a fight its body faces its foe, whichever way it goes. */
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (isDeadOrDying()) return;
                if (action() == NONE && !isAggressive()) { super.clientTick(); return; }
                yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 18); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 60);
            }
        };
    }
    private float bearing(Vec3 to) { return (float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    private void face(LivingEntity target, float most) { setYRot(Mth.approachDegrees(getYRot(), bearing(target.position()), most)); }
    /** Whether it can take a couple of steps that way: no wall, no drop, nothing that burns. */
    private boolean open(float yaw) {
        if (swimming()) return true;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(); int y = Mth.floor(getY() + 0.1);
        for (double d = 0.9; d < 2; d += 0.9) {
            Vec3 at = position().add(BodyPart.offset(yaw, 0, 0, d));
            if (!passes(pos.set(at.x, y, at.z)) && !passes(pos.set(at.x, ++y, at.z)) || !passes(pos.set(at.x, y + 1, at.z))) return false;
            if (passes(pos.set(at.x, y - 1, at.z)) && level().getFluidState(pos).isEmpty()) { y--; if (passes(pos.set(at.x, y - 1, at.z)) && !level().getFluidState(pos).is(FluidTags.WATER)) return false; }
        }
        return true;
    }
    private boolean passes(BlockPos pos) { BlockState state = level().getBlockState(pos); return state.getCollisionShape(level(), pos).isEmpty() && !state.is(BlockTags.FIRE) && !level().getFluidState(pos).is(FluidTags.LAVA); }

    // --- the fight ---
    /** Walks up to its foe and circles it sideways, facing it; goes in to pinch, and now and then shoots its jet from where it is. */
    class FightGoal extends Goal {
        private int side = 1, turn, repath;
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return !isBaby() && (action() != NONE || getTarget() != null && getTarget().isAlive()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { setAggressive(true); repath = 0; side = random.nextBoolean() ? 1 : -1; }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = action() == NONE || prey == null ? getTarget() : prey;
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE) { during(target); return; }
            if (target == null || !target.isAlive()) return;
            double far = Math.hypot(target.getX() - getX(), target.getZ() - getZ()), gap = far - target.getBbWidth() / 2; float off = Mth.degreesDifferenceAbs(getYRot(), bearing(target.position())); boolean sees = hasLineOfSight(target), level = Math.abs(target.getY() - getY()) < 1.6;
            if (sees && jetCooldown <= 0 && distanceTo(target) >= JET_MIN && distanceTo(target) <= JET_RANGE) { getNavigation().stop(); face(target, 12); if (off < 20) startJet(target); return; }
            if (sees && level && gap < 5) {
                getNavigation().stop(); face(target, 12);
                if (rest == 0 && gap <= REACH - 0.3 && off < 30) { startPinch(target); return; }
                if (--turn <= 0) { turn = 30 + random.nextInt(40); side = random.nextBoolean() ? 1 : -1; }
                if (!open(getYRot() + side * 90)) { side = -side; if (!open(getYRot() + side * 90)) { control().sidle(rest == 0 && open(getYRot()) ? 1 : 0, 0); return; } }
                float ahead = rest == 0 ? 0.7F : gap < 1.7 ? -0.5F : gap > 2.8 ? 0.5F : 0; if (ahead != 0 && !open(getYRot() + (ahead < 0 ? 180 : 0))) ahead = 0;
                control().sidle(ahead, side * (rest == 0 ? 0.7F : 1)); return;
            }
            if (swimming() && sees && target.isInWater()) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY() + target.getBbHeight() * 0.3, target.getZ(), 1.2); return; }
            if (--repath > 0) return;
            repath = 6 + random.nextInt(4); getNavigation().moveTo(target, 1.2);
        }
        private void during(LivingEntity target) {
            getNavigation().stop();
            if (target == null || jets()) return;   // its jet turns on its own (see aimJet)
            if (actionTicks < LOCK) face(target, 14);
            if (actionTicks >= LOCK && actionTicks < SNAP && Math.hypot(target.getX() - getX(), target.getZ() - getZ()) > 1.6 && open(getYRot())) control().sidle(1, 0);
            if (swimming() && actionTicks < SNAP) wishUp(target);
        }
        /** In the water it stays at the height of whom it pinches. */
        private void wishUp(LivingEntity target) { setDeltaMovement(getDeltaMovement().add(0, Mth.clamp(target.getY() - getY(), -1, 1) * 0.03, 0)); }
        private CrabControl control() { return (CrabControl) getMoveControl(); }
    }
    /** Once in a while it goes for what a player holds, with its right claw; with that one full, it pinches with the left. */
    void startPinch(LivingEntity target) {
        boolean grabs = target instanceof Player player && random.nextFloat() < STEAL_CHANCE && takes(player);
        startPinch(target, grabs ? GRAB : !stolen().isEmpty() || random.nextBoolean() ? PINCH_LEFT : PINCH_RIGHT);
    }
    void startPinch(LivingEntity target, int which) { prey = target; act(which); playSound(UCDM.TURCRAB_OPEN.get(), 0.9F, 0.95F + random.nextFloat() * 0.1F); }
    /** From a free claw. */
    void startJet(LivingEntity target) { prey = target; act(!stolen().isEmpty() || random.nextBoolean() ? JET_LEFT : JET_RIGHT); setXRot(jetPitch(target)); playSound(UCDM.TURCRAB_JET_CHARGE.get(), 1, 1); }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (jetCooldown > 0) jetCooldown--;
        if (rest > 0) rest--;
        LivingEntity target = getTarget();
        if (target != null && (isBaby() || !target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
        if (action() == NONE) return;
        int t = ++actionTicks;
        if (jets()) {
            if (prey != null && prey.isAlive() && t <= JET_TICKS) aimJet(prey);
            if (t >= JET_WINDUP && t <= JET_TICKS && t % 2 == 0) spray();
            if (t >= JET_END) { act(NONE); prey = null; jetCooldown = JET_COOLDOWN + random.nextInt(40); rest = 6; }
            return;
        }
        if (t == SNAP) snap();
        if (t >= (action() == GRAB ? GRAB_TICKS : PINCH_TICKS)) { act(NONE); prey = null; rest = 8 + random.nextInt(9); }
    }
    /** The pincer shuts: only now, and only if they are still there, does it hurt. */
    private void snap() {
        playSound(UCDM.TURCRAB_SNAP.get(), 1, 0.95F + random.nextFloat() * 0.1F);
        if (prey == null || !prey.isAlive() || !within(prey) || !hasLineOfSight(prey) || prey instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        if (doHurtTarget(prey) && action() == GRAB && prey instanceof Player player) steal(player);
    }
    /** Whether the pincer reaches them: they are ahead of it, not to its side. */
    boolean within(LivingEntity victim) {
        Vec3 way = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, ahead = way.dot(BodyPart.offset(getYRot(), 0, 0, 1)), aside = Math.abs(way.dot(BodyPart.offset(getYRot(), 1, 0, 0)));
        return ahead + half > 0.4 && ahead - half < REACH && aside < WIDE + half && victim.getY() < getY() + 1.7 && victim.getY() + victim.getBbHeight() > getY() - 0.5;
    }
    @Override public boolean isPushable() { return action() == NONE && super.isPushable(); }

    // --- stealing ---
    private boolean takes(Player player) { return !player.getMainHandItem().isEmpty() && stolen().isEmpty() && !player.isCreative(); }
    /** Takes the item in the player's main hand into its right claw (if it holds nothing yet); it drops it on death. */
    public boolean steal(Player player) {
        if (!takes(player)) return false;
        setItemSlot(EquipmentSlot.MAINHAND, player.getMainHandItem().copyAndClear());
        setDropChance(EquipmentSlot.MAINHAND, 2.0F);   // always dropped, and undamaged
        setPersistenceRequired();
        playSound(UCDM.TURCRAB_STEAL.get(), 1.1F, 1);
        return true;
    }
    public ItemStack stolen() { return getMainHandItem(); }

    // --- the water jet ---
    /** The way the jet goes: where its body and its claw point. */
    public Vec3 jetWay() { return Vec3.directionFromRotation(getXRot(), getYRot()); }
    /** Between the pincers it shoots from. */
    public Vec3 jetClaw() { return position().add(claw(action() == JET_LEFT ? "jet_e" : "jet_d", action() == JET_LEFT ? "pinca_e" : "pinca_d")); }
    private Vec3 claw(String animation, String point) { Vec3 at = PATHS.at(animation, point, 12); return BodyPart.offset(getYRot(), at.x, at.y, at.z).scale(getAgeScale()); }
    private float jetPitch(LivingEntity target) { Vec3 way = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position().add(0, 0.8, 0)); return Mth.clamp((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -55, 40); }
    /** Its body and its claw turn after the target, slowly: while the water is still coming, a little faster. */
    private void aimJet(LivingEntity target) {
        float turn = actionTicks < JET_WINDUP ? 6 : JET_TURN; Vec3 from = jetClaw(), at = position(); float to = bearing(target.position().subtract(from).add(at));   // so that the water, not its middle, points at them
        setYRot(Mth.approachDegrees(getYRot(), to, turn)); setXRot(Mth.approachDegrees(getXRot(), jetPitch(target), turn)); setYHeadRot(getYRot());
    }
    /** Where the water ends: at a wall, or at the first creature in its way; other Turcrabs let it by. */
    public Vec3 jetEnd(Vec3 from) { Vec3 end = stream(from); LivingEntity hit = inTheWay(from, end); return hit == null ? end : from.add(jetWay().scale(Math.max(0.3, hit.getBoundingBox().getCenter().subtract(from).dot(jetWay())))); }
    private Vec3 stream(Vec3 from) { return level().clip(new ClipContext(from, from.add(jetWay().scale(JET_RANGE + 1)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation(); }
    private LivingEntity inTheWay(Vec3 from, Vec3 end) {
        LivingEntity first = null; double near = Double.MAX_VALUE; Vec3 start = from.subtract(jetWay().scale(0.8));   // and right in front of its claw
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(0.5), e -> e != this && e.isAlive() && !(e instanceof TurcrabEntity) && !e.isSpectator())) {
            AABB box = e.getBoundingBox().inflate(0.15); double d = box.contains(start) ? 0 : box.clip(start, end).map(start::distanceToSqr).orElse(Double.MAX_VALUE);
            if (d < near) { near = d; first = e; }
        }
        return first;
    }
    /** One pulse of the jet: 1 damage to its target if the water reaches it, whatever hit it just took. */
    boolean spray() {
        if (!(level() instanceof ServerLevel)) return false;
        if (sprays++ % 4 == 0) playSound(UCDM.TURCRAB_JET.get(), 0.7F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 from = jetClaw(); LivingEntity hit = inTheWay(from, stream(from));
        if (hit == null) return false;
        if (hit.isOnFire()) hit.clearFire();
        if (hit != prey) return false;   // who stands in between only shields it
        if (Jets.stopped(hit, from)) return false;
        hit.invulnerableTime = 0;   // the jet goes through the moment of invulnerability after a hit
        boolean hurt = PrimordialEnergy.hurt(hit, damageSources().mobAttack(this), JET_DAMAGE, Release.WATER);
        Vec3 way = jetWay(); hit.push(way.x * 0.04, 0, way.z * 0.04);
        return hurt;
    }
    private int sprays, swam = -100;

    // --- its body: what the renderer needs, and where its head, claws and tail are ---
    private int actionStarted = -100;
    private float pace, paceO, aside, asideO, stride, strideO, swim, swimO, paddle, paddleO, climb, climbO, carry, carryO;
    /** 0 still, 1 moving; how much of that is sideways, negative to its left; and how many loops of its gait its legs have done. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float aside(float partial) { return Mth.lerp(partial, asideO, aside); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 on its feet, 1 swimming; how many strokes it has made; and how steeply it goes up, in degrees. */
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float paddle(float partial) { return Mth.lerp(partial, paddleO, paddle); }
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb); }
    /** How far its right claw is up with what it stole. */
    public float carry(float partial) { return Mth.lerp(partial, carryO, carry); }
    public float actionFor(float partial) { return tickCount + partial - actionStarted; }
    /** Whether water is leaving its claw. */
    public boolean spraying(float partial) { float t = actionFor(partial); return jets() && t >= JET_WINDUP && t <= JET_TICKS; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key) && action() != NONE) actionStarted = tickCount;
    }
    @Override public void tick() {
        super.tick();
        motion();
        boolean dies = isDeadOrDying(); int now = action();
        String body = dies ? "death" : swim > 0.5F ? "swim" : pace < 0.5F ? "idle" : Math.abs(aside) < 0.5F ? "walk" : aside > 0 ? "side_d" : "side_e"; float at = dies ? deathTime : swim > 0.5F ? paddle * 20 : pace < 0.5F ? tickCount : stride * 20, t = actionFor(0);
        place(head, body, "cabeca", at); place(tail, body, "cauda", at);
        boolean strikes = !dies && now != NONE; String blow = now == PINCH_RIGHT ? "pinch_d" : now == PINCH_LEFT ? "pinch_e" : now == GRAB ? "grab" : now == JET_RIGHT ? "jet_d" : "jet_e", other = body.equals("idle") || dies ? body : "idle";
        place(right, strikes ? blow : !dies && carry > 0.5F ? "hold" : other, "pinca_d", strikes ? t : at); place(left, strikes ? blow : other, "pinca_e", strikes ? t : at);
        if (level().isClientSide && !dies && spraying(0)) splash();
    }
    private void place(BodyPart part, String animation, String point, float tick) { Vec3 at = PATHS.at(animation, point, tick); part.place(at.x, at.y - part.getBbHeight() / getAgeScale() / 2, at.z - (point.startsWith("pinca") ? 0.25 : 0)); }
    private void motion() {
        paceO = pace; asideO = aside; strideO = stride; swimO = swim; paddleO = paddle; climbO = climb; carryO = carry;
        Vec3 moved = position().subtract(xo, yo, zo); if (moved.lengthSqr() > 4) moved = Vec3.ZERO;
        double ahead = moved.dot(BodyPart.offset(yBodyRot, 0, 0, 1)) / getAgeScale(), beside = moved.dot(BodyPart.offset(yBodyRot, 1, 0, 0)) / getAgeScale(), flat = Math.hypot(ahead, beside); boolean swims = swimming();
        swim = Mth.approach(swim, swims ? 1 : 0, 0.12F); pace = Mth.approach(pace, swims || !onGround() && !isInWater() ? 0 : Math.min(1, (float) flat / 0.04F), 0.2F);
        if (flat > 0.01) aside = Mth.lerp(0.3F, aside, (float) (beside / (Math.abs(ahead) + Math.abs(beside))));
        stride += (float) flat / Mth.lerp(Math.abs(aside), PATHS.stride("walk"), PATHS.stride("side_d")) * (ahead < -Math.abs(beside) ? -1 : 1);
        double rise = getY() - yo, quick = Math.hypot(flat * getAgeScale(), rise); paddle += 0.035F + 0.065F * (float) Math.min(1, quick / SWIM_SPEED); climb = Mth.lerp(0.18F, climb, swims && quick > 0.04 ? Mth.clamp((float) (Mth.atan2(rise, flat) * Mth.RAD_TO_DEG), -40, 40) : 0);
        boolean holds = !stolen().isEmpty() && (action() != GRAB || actionFor(0) > 14); carry = Mth.approach(carry, holds ? 1 : 0, 0.08F);
        if (!level().isClientSide || isDeadOrDying()) return;
        if (Mth.floor(stride * 2) != Mth.floor(strideO * 2) && pace > 0.5F && onGround())   // a pair of feet comes down
            level().playLocalSound(getX(), getY(), getZ(), UCDM.TURCRAB_STEP.get(), SoundSource.NEUTRAL, 0.45F, (isBaby() ? 1.5F : 0.95F) + random.nextFloat() * 0.15F, false);
        if (swims && Mth.floor(paddle) != Mth.floor(paddleO) && quick > 0.08) level().playLocalSound(getX(), getY(), getZ(), UCDM.TURCRAB_SWIM.get(), SoundSource.NEUTRAL, 0.5F, 0.9F + random.nextFloat() * 0.2F, false);
        if (swims && quick > 0.12) { Vec3 at = position().add(BodyPart.offset(yBodyRot, random.nextGaussian() * 0.4, 0.4 + random.nextFloat() * 0.5, -1.1)); if (level().getFluidState(BlockPos.containing(at)).is(FluidTags.WATER)) level().addParticle(ParticleTypes.BUBBLE, at.x, at.y, at.z, 0, 0.05, 0); }
        if (action() != NONE && action() < JET_RIGHT && (int) actionFor(0) == SNAP) {   // the snap of the pincer
            Vec3 at = position().add(BodyPart.offset(yBodyRot, action() == PINCH_LEFT ? -0.13 : 0.13, 0.55, 2));
            for (int i = 0; i < 6; i++) level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.CRIT, at.x, at.y, at.z, random.nextGaussian() * 0.2, random.nextGaussian() * 0.2, random.nextGaussian() * 0.2);
        }
    }
    /** Drops along the jet and a splash at its end: the water itself is drawn by its renderer. */
    private void splash() {
        Vec3 from = jetClaw(), end = jetEnd(from), way = end.subtract(from); boolean wet = isUnderWater();
        for (int i = 0; i < 5; i++) { Vec3 at = from.add(way.scale(random.nextDouble())); level().addParticle(wet ? ParticleTypes.BUBBLE : ParticleTypes.FALLING_WATER, at.x + random.nextGaussian() * 0.08, at.y + random.nextGaussian() * 0.08, at.z + random.nextGaussian() * 0.08, 0, 0, 0); }
        for (int i = 0; i < 9; i++) level().addParticle(wet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, end.x + random.nextGaussian() * 0.15, end.y + random.nextGaussian() * 0.15, end.z + random.nextGaussian() * 0.15, random.nextGaussian() * 0.15, 0.15, random.nextGaussian() * 0.15);
    }

    // --- its death: its legs give way and it drops on its belly ---
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) {
            if (deathTime == 9) {
                level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_SMALL_FALL, SoundSource.NEUTRAL, 1, 0.7F, false);
                if (onGround() && !getBlockStateOn().isAir()) for (int i = 0; i < 16; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getRandomX(0.8), getY() + 0.1, getRandomZ(0.8), random.nextGaussian() * 0.1, 0.12, random.nextGaussian() * 0.1);
            }
            return;
        }
        if (deathTime < DEATH_TICKS || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.KELP); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate11.TURCRAB.get().create(level); }

    /** Swamps and beaches, on sand, mud, clay or grass. */
    public static boolean canSpawn(EntityType<TurcrabEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.SAND) || below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(Blocks.MUD) || below.is(Blocks.CLAY) || below.is(Blocks.GRAVEL);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("UcdmJetCooldown", jetCooldown); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); jetCooldown = tag.getInt("UcdmJetCooldown"); }

    @Override protected SoundEvent getAmbientSound() { return UCDM.TURCRAB_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.TURCRAB_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.TURCRAB_DEATH.get(); }
    /** Its feet and its strokes are heard as its legs move (see motion). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }
    @Override protected void playSwimSound(float volume) { }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.0F : 0.95F); }
}
