package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Terrashark: an amphibious land shark of beaches, coasts and plains, that walks on four legs and swims just as fast as it walks. It
 * cannot drown and currents do not move it. Its bite hurts when the jaws close. From a few blocks away it lunges: on land it crouches
 * with its mouth open and leaps; in water it coils and darts; whoever its jaws reach is bitten as they snap shut. Near the surface it
 * comes at its prey with only the fin showing. The smell of blood (prey below half health) sends it into a frenzy that makes it faster.
 * The animations are its model's own (Recursos/terrashark).
 */
public class TerrasharkEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrashark_biomes"));
    public static final int LUNGE_COOLDOWN = 80;
    /** Never 21, 35 or 63: the client handles those before the entity does. */
    private static final byte ROAR_EVENT = 78;
    private static final ResourceLocation FRENZY = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "terrashark_frenzy");

    public static final int NONE = 0, BITE_RIGHT = 1, BITE_LEFT = 2, CROUCH = 3, LEAP = 4, LAND = 5, BITE_SWIM = 6, COIL = 7, SURGE = 8, SURGE_BITE = 9;
    static final String[] CLIPS = {null, "bite_r", "bite_l", "crouch", "leap", "land", "bite_swim", "coil", "surge", "surge_bite"};
    /** The jaws close on this tick of a bite, and of the end of a lunge; from {@link #COMMIT} on a bite no longer turns. */
    static final int SNAP = 7, LUNGE_SNAP = 2, COMMIT = 4;
    /** A bite and its rest make one second; the warning of a lunge on land and in water; how long it may dart; how long it takes to recover. */
    static final int BITE_TICKS = 14, BITE_REST = 6, CROUCH_TICKS = 10, COIL_TICKS = 8, SURGE_TICKS = 10, LAND_TICKS = 11, SURGE_BITE_TICKS = 10;
    static final double SURGE_SPEED = 0.75;
    /** In shallower water it wades; how deep its feet are when only its fin shows. */
    static final double SWIM_DEPTH = 1.7, FIN_DEPTH = 2.35;
    static final int DEATH_LAND = 32, DEATH_WATER = 60;
    private static final ModelPaths PATHS = new ModelPaths("terrashark");
    private static final Vec3 MIDDLE = new Vec3(0, 1.35, 0);
    private static final EntityDataAccessor<Boolean> FRENZIED = SynchedEntityData.defineId(TerrasharkEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(TerrasharkEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(TerrasharkEntity.class, EntityDataSerializers.INT);

    private final BodyPart head = new BodyPart(this, 1.6F, 1.2F), rump = new BodyPart(this, 1.2F, 1.2F), tail = new BodyPart(this, 1, 1), fan = new BodyPart(this, 0.9F, 1.5F);
    private final BodyPart[] parts = {head, rump, tail, fan};
    private static final String[] PART_AT = {"cabeca", "rabo", "cauda", "leque"};

    private int lungeCooldown = 40, actionTicks, biteRest, climbTicks, ashore, lastRoar = -1000;
    /** Where the surface above it is, while it stalks with its fin out; NaN when it does not. */
    private double stalking = Double.NaN;
    private Vec3 dart = Vec3.ZERO;
    private boolean comesStraight(LivingEntity target) { return !Double.isNaN(stalking) && swimming() && target != null && target.isAlive(); }

    public TerrasharkEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        moveControl = new CloseIn.Shore(this, 85, 10, 1.0F) {
            @Override public void tick() {
                LivingEntity target = getTarget();
                if (action() == NONE && comesStraight(target)) {   // its fin keeps it at one height, and the path's points are at others: straight at its prey
                    setYRot(rotlerp(getYRot(), yawTo(target.position()), 10)); yBodyRot = getYRot(); setSpeed((float) (getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.2));
                    operation = Operation.WAIT; return;
                }
                if (ashore == 0 || target == null || action() != NONE || isInWater() || target.isInWater() || gap(target) <= reach() * 0.8) { super.tick(); return; }
                operation = Operation.WAIT;   // just out of the water: straight on, since from the brink the pathfinder would turn it back in
                setYRot(rotlerp(getYRot(), yawTo(target.position()), turn()));
                setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
        };
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(FRENZIED, false).define(CLIMBING, false).define(ACTION, NONE); }
    @Override protected PathNavigation createNavigation(Level level) { return new CloseIn.ShoreNavigation(this, level); }
    public boolean frenzied() { return entityData.get(FRENZIED); }
    public int action() { return entityData.get(ACTION); }
    private void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, BogarasEntity::seaPrey));
    }

    // --- Moving ---
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) { return false; }
    /** Deep enough water to swim in; in shallower water it wades. */
    public boolean swimming() { return isInWater() && getFluidHeight(FluidTags.WATER) > SWIM_DEPTH; }
    /** In the water or just out of it, still over the water (climbing a bank). */
    private boolean atWater() { return isInWater() || level().getFluidState(blockPosition()).is(FluidTags.WATER) || level().getFluidState(blockPosition().below()).is(FluidTags.WATER); }

    /** Swims as fast as it walks, never higher than with its fin out; stalking, exactly that high. Bumping into a bank lifts it out. */
    @Override public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) { super.travel(input); return; }
        if (!swimming()) {
            super.travel(input);
            if (horizontalCollision && atWater() && isAlive() && !isNoAi()) { setDeltaMovement(getDeltaMovement().x, Math.max(getDeltaMovement().y, 0.3), getDeltaMovement().z); climbTicks = 6; }
            return;
        }
        boolean stalks = !Double.isNaN(stalking) && action() == NONE;
        MonsterUpdate3.landSpeedSwim(this, stalks ? new Vec3(input.x, 0, input.z) : input);
        Vec3 v = getDeltaMovement(); double deep = getFluidHeight(FluidTags.WATER);
        if (isDeadOrDying()) setDeltaMovement(v.x * 0.9, Mth.clamp((deep - 2.1) * 0.08, -0.03, 0.06), v.z * 0.9);   // its body floats up
        else if (horizontalCollision && action() == NONE) { setDeltaMovement(v.x, 0.4, v.z); climbTicks = 6; }
        else if (stalks) setDeltaMovement(v.x, Mth.clamp((stalking - FIN_DEPTH - getY()) * 0.2, -0.2, 0.2), v.z);
        else if (deep < 2.15) setDeltaMovement(v.x, Math.min(v.y, 0) - 0.02, v.z);
    }
    /** The height of the water's surface over it, up to ten blocks up; NaN if there is none. */
    private double surface() {
        BlockPos.MutableBlockPos pos = blockPosition().mutable();
        for (int i = 0; i <= 10; i++, pos.move(0, 1, 0)) {
            if (level().getFluidState(pos).is(FluidTags.WATER)) continue;
            return i == 0 || !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty() ? Double.NaN : pos.getY() - 0.11;
        }
        return Double.NaN;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (lungeCooldown > 0) lungeCooldown--;
        if (biteRest > 0) biteRest--;
        if (action() != NONE) act((ServerLevel) level());
        LivingEntity target = getTarget(); boolean hunts = target != null && target.isAlive();
        // The smell of blood: prey below half health makes it faster.
        boolean frenzy = hunts && target.getHealth() < target.getMaxHealth() * 0.5F && distanceTo(target) < 16;
        if (frenzy != frenzied()) {
            entityData.set(FRENZIED, frenzy);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(FRENZY);
                if (frenzy) speed.addTransientModifier(new AttributeModifier(FRENZY, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (frenzy && tickCount - lastRoar > 200) {   // it roars as the frenzy begins, not each time its prey slips away for a moment
                lastRoar = tickCount; level().broadcastEntityEvent(this, ROAR_EVENT); playSound(UCDM.TERRASHARK_ROAR.get(), 1.8F, 0.95F + random.nextFloat() * 0.1F);
            }
        }
        if (tickCount % 5 == 0) {   // near the surface it comes with only the fin showing, until it is close
            double top = hunts && swimming() && gap(target) > 3 && clear(target) ? surface() : Double.NaN;
            stalking = !Double.isNaN(top) && top - getY() < 8 && target.getY() + target.getBbHeight() > top - 1.5 ? top : Double.NaN;
        }
        if (!hunts || action() != NONE || !atWater() || onGround() && !isInWater() || target.isInWater() || Paralysis.paralyzed(this)) return;
        // out of deep water the pathfinder rarely finds a way up a bank: it heads straight for its prey, and bumping into the bank lifts it out
        var path = getNavigation().getPath(); Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (path != null && path.canReach() || to.lengthSqr() > 16 * 16 || to.lengthSqr() < 1e-4) return;
        setYRot(yawTo(target.position())); yBodyRot = getYRot(); setDeltaMovement(getDeltaMovement().add(to.normalize().scale(0.06)));
    }

    // --- The bite and the lunge ---
    /** How far ahead of its feet the jaws close. */
    static double reach() { return PATHS.at("bite_r", "boca", SNAP).z; }
    private float yawTo(Vec3 at) { return (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    private void face(Vec3 at, float most) { setYRot(Mth.approachDegrees(getYRot(), yawTo(at), most)); yBodyRot = getYRot(); yHeadRot = getYRot(); }
    double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    private boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= reach() && up < 2.8 && up + target.getBbHeight() > -0.8; }
    /** Nothing solid between its body and them. */
    private boolean clear(LivingEntity victim) {
        Vec3 from = position().add(0, getBbHeight() * 0.7, 0);
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    private boolean attackable(LivingEntity victim) {
        return victim != this && victim.isAlive() && (victim == getTarget() || !(victim instanceof TerrasharkEntity)) && !SagekiRules.allied(this, victim)
                && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    void startBite(LivingEntity target) {
        act(swimming() ? BITE_SWIM : random.nextBoolean() ? BITE_RIGHT : BITE_LEFT); face(target.position(), 60);
        playSound(UCDM.TERRASHARK_GROWL.get(), 0.9F, 1.15F + random.nextFloat() * 0.1F);
    }
    /** The leap that would bring its jaws to them, or null when it does not fit or would end in lava, fire or deep water. */
    private Vec3 leapTo(LivingEntity target) {
        Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()); double flat = Math.max(1.5, to.length() - reach() * 0.75), rise = Math.max(0, target.getY() - getY()); Vec3 way = to.normalize();
        if (!JumpArc.safeAt(this, position().add(way.x * flat, rise, way.z * flat), 3)) return null;
        for (double up = 0.42; up < 0.65; up += 0.08) { Vec3 jump = JumpArc.find(this, way, flat, rise, up, 1.3, state -> false); if (jump != null) return jump; }
        return null;
    }
    boolean startLunge(LivingEntity target) {
        boolean swims = swimming();
        if (swims ? !target.isInWater() : !onGround() || leapTo(target) == null) return false;
        act(swims ? COIL : CROUCH); lungeCooldown = LUNGE_COOLDOWN; getNavigation().stop();
        playSound(UCDM.TERRASHARK_GROWL.get(), 1.3F, 0.8F);
        return true;
    }
    private void act(ServerLevel server) {
        int action = action(), t = ++actionTicks; LivingEntity target = getTarget(); boolean hunts = target != null && target.isAlive();
        switch (action) {
            case BITE_RIGHT, BITE_LEFT, BITE_SWIM -> {
                if (action != BITE_SWIM) stand(t < COMMIT || t > SNAP + 1);
                else if (hunts && gap(target) < reach() * 0.8) { getNavigation().stop(); setSpeed(0); setZza(0); setDeltaMovement(getDeltaMovement().multiply(0.7, 0.9, 0.7)); }   // it brakes, not to overshoot its prey
                if (hunts && t < COMMIT) face(target.position(), 25);
                Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
                if (t == COMMIT && hunts && onGround()) {   // a short step, no further than its jaws need
                    double step = Mth.clamp((gap(target) - reach() * 0.85) * 0.45, 0, 0.4);
                    if (step > 0.02 && JumpArc.safeAt(this, position().add(ahead), 1)) { setDeltaMovement(ahead.x * step, getDeltaMovement().y, ahead.z * step); hasImpulse = true; }
                }
                if (t == SNAP) snap(server);
                if (t >= BITE_TICKS) { act(NONE); biteRest = BITE_REST; }
            }
            case CROUCH -> {
                stand(true); if (hunts) face(target.position(), 20);
                if (t < CROUCH_TICKS) return;
                Vec3 jump = hunts && onGround() ? leapTo(target) : null;
                if (jump == null) { act(NONE); return; }
                face(target.position(), 40); act(LEAP); setOnGround(false); setDeltaMovement(jump); hasImpulse = true; hurtMarked = true;
                playSound(UCDM.TERRASHARK_GROWL.get(), 1.4F, 1); burst(server, false);
            }
            case LEAP -> {
                getNavigation().stop(); setSpeed(0); setZza(0);
                if (swimming()) act(SURGE_BITE);
                else if (caught(target)) { act(LAND); setDeltaMovement(getDeltaMovement().multiply(0.35, 1, 0.35)); }
                else if (onGround() && t > 2 || t > 40) act(LAND);
            }
            case LAND, SURGE_BITE -> {
                if (action == LAND) stand(onGround()); else { getNavigation().stop(); setSpeed(0); setZza(0); setDeltaMovement(getDeltaMovement().multiply(0.6, 0.8, 0.6)); }
                if (t == LUNGE_SNAP) snap(server);
                if (t >= (action == LAND ? LAND_TICKS : SURGE_BITE_TICKS)) { act(NONE); biteRest = BITE_REST; }
            }
            case COIL -> {
                getNavigation().stop(); setSpeed(0); setZza(0); setDeltaMovement(getDeltaMovement().scale(0.6)); if (hunts) face(target.position(), 25);
                if (t < COIL_TICKS) return;
                if (!hunts || !target.isInWater() || !swimming()) { act(NONE); return; }
                dart = target.getBoundingBox().getCenter().subtract(position().add(0, 1.4, 0)).normalize(); act(SURGE);
                playSound(SoundEvents.DOLPHIN_SPLASH, 1.2F, 0.5F); burst(server, true);
            }
            case SURGE -> {   // a straight line: whoever steps aside is missed
                getNavigation().stop(); setSpeed(0); setZza(0); setDeltaMovement(dart.scale(SURGE_SPEED));
                if (caught(target) || horizontalCollision || t >= SURGE_TICKS || !swimming()) act(SURGE_BITE);
            }
            default -> { }
        }
    }
    private void stand(boolean still) { if (isInWater() && !onGround()) return; getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); if (still && onGround()) setDeltaMovement(0, getDeltaMovement().y, 0); }
    private boolean caught(LivingEntity target) { return target != null && target.isAlive() && (mouth().intersects(target.getBoundingBox()) || getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())); }
    private AABB mouth() { return AABB.ofSize(position().add(onWorld("boca")), 1.7, 1.7, 1.7); }
    /** The jaws close: its prey, or else the nearest in front of them, is bitten. */
    private void snap(ServerLevel server) {
        playSound(UCDM.TERRASHARK_BITE.get(), 1.3F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90); double reach = reach() + 0.4;
        server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return attackable(victim) && along + half > 0.4 && along - half < reach && side - half < 0.9 && to.y < 3 && to.y + victim.getBbHeight() > -1 && clear(victim);
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(this::doHurtTarget);
    }
    /** What it kicks up as it leaps or darts. */
    private void burst(ServerLevel server, boolean water) {
        if (water) { server.sendParticles(ParticleTypes.BUBBLE, getX(), getY(0.6), getZ(), 40, 0.8, 0.5, 0.8, 0.15); return; }
        var ground = getBlockStateOn();
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 30, 0.8, 0.1, 0.8, 0.1);
    }

    /** It goes after its prey, bites whoever is within reach and lunges from a few blocks away. */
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
            if (action() != NONE) return;
            if (biteRest == 0 && withinReach(target) && clear(target)) { startBite(target); return; }
            double far = distanceTo(target);
            if (lungeCooldown == 0 && far > 4 && far < 9 && random.nextInt(12) == 0 && hasLineOfSight(target) && startLunge(target)) return;
            if (comesStraight(target)) { getNavigation().stop(); repath = 0; return; }   // so does it with its fin out
            if (CloseIn.straight(TerrasharkEntity.this, target)) {   // on land, straight at it, and never past it: it turns to face it and waits there to bite again
                getNavigation().stop(); repath = 0;
                if (gap(target) > reach() * 0.6) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2); else face(target.position(), 25);
                return;
            }
            if (ashore > 0 && !isInWater() && !target.isInWater()) { getNavigation().stop(); repath = 0; return; }   // the move control takes it on
            if (--repath > 0) return;
            repath = 4 + random.nextInt(4);
            if (gap(target) > reach() * 0.8 || !withinReach(target) || !clear(target)) getNavigation().moveTo(target, 1.2); else getNavigation().stop();
        }
    }

    // --- Its body: what the renderer needs, and where its head and tail are ---
    public int roarStarted = -100;
    private int actionStarted = -100, shown;
    private boolean drowned;
    private float swim, swimO, climb, climbO, stride, strideO, pace, paceO, gait, gaitO, pitch, pitchO, turn, turnO, frenzy, frenzyO, acts, actsO;
    /** 0 on land, 1 swimming. */
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How steeply it swims up, in degrees. */
    public float pitch(float partial) { return Mth.lerp(partial, pitchO, pitch); }
    /** How hard it is turning, in degrees a tick: it leans into it as it swims. */
    public float turn(float partial) { return Mth.lerp(partial, turnO, turn); }
    public float frenzy(float partial) { return Mth.lerp(partial, frenzyO, frenzy); }
    /** How much of the bite or lunge shows. */
    public float acts(float partial) { return Mth.lerp(partial, actsO, acts); }
    public String shown() { return CLIPS[shown]; }
    /** Whether that one moves the whole body, legs and all. */
    public boolean wholeBody() { return shown >= BITE_RIGHT && shown <= LAND; }
    public float shownFor(float partial) { return tickCount + partial - actionStarted; }
    /** Whether it died swimming: it floats belly up instead of falling on its side. */
    public boolean drowned() { return drowned; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (!wholeBody()) acts = actsO = 1;   // these start from wherever the body is
    }
    @Override public void handleEntityEvent(byte id) { if (id == ROAR_EVENT) roarStarted = tickCount; else super.handleEntityEvent(id); }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (climbTicks > 0) { climbTicks--; ashore = 20; } else if (ashore > 0) ashore--;
            if (entityData.get(CLIMBING) != climbTicks > 0) entityData.set(CLIMBING, climbTicks > 0);
        }
        motion();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2, at.z); }
    }
    private void motion() {
        swimO = swim; climbO = climb; strideO = stride; paceO = pace; gaitO = gait; pitchO = pitch; turnO = turn; frenzyO = frenzy; actsO = acts;
        boolean swims = swimming(); double flat = Math.hypot(getX() - xo, getZ() - zo), rise = getY() - yo; float moved = (float) (swims ? Math.hypot(flat, rise) : flat);
        if (moved > 3 || !swims && !onGround() && !isInWater()) moved = 0;
        swim = Mth.approach(swim, swims ? 1 : 0, 0.1F); climb = Mth.approach(climb, entityData.get(CLIMBING) ? 1 : 0, 0.16F); frenzy = Mth.approach(frenzy, frenzied() ? 1 : 0, 0.12F);
        acts = Mth.approach(acts, action() == NONE ? 0 : 1, 0.3F);
        pitch = Mth.lerp(0.18F, pitch, swims && moved > 0.03F ? Mth.clamp((float) (Mth.atan2(rise, flat) * Mth.RAD_TO_DEG), -45, 45) : 0);
        turn = Mth.lerp(0.2F, turn, Mth.clamp(Mth.wrapDegrees(yBodyRot - yBodyRotO), -8, 8));
        pace = Mth.approach(pace, Math.min(1, moved / (swims ? 0.1F : 0.05F)), 0.14F); gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.2F : 0.24F) ? 1 : 0, 0.14F);
        float before = stride; stride += swims ? Math.max(moved / PATHS.stride("swim"), 0.02F) : moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (!level().isClientSide || isDeadOrDying()) return;
        boolean step = (int) (before * 2) != (int) (stride * 2);
        if (!swims && onGround() && pace > 0.5F && step) level().playLocalSound(getX(), getY(), getZ(), UCDM.TERRASHARK_STEP.get(), SoundSource.HOSTILE, 0.5F + 0.4F * gait, 0.95F + random.nextFloat() * 0.1F, false);
        if (swims && pace > 0.6F && step) level().playLocalSound(getX(), getY(), getZ(), UCDM.TERRASHARK_SWIM.get(), SoundSource.HOSTILE, 0.5F, 0.95F + random.nextFloat() * 0.1F, false);
        if (frenzied() && random.nextInt(3) == 0) level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.CRIMSON_SPORE, getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, 0.02, 0);
        double top = swims && moved > 0.06F ? surface() : Double.NaN;
        if (top - getY() < 2.7) for (int i = 0; i < 3; i++) {   // the fin cuts the surface
            Vec3 at = position().add(BodyPart.offset(yBodyRot, (random.nextFloat() - 0.5) * 0.5, 0, -0.2 - random.nextFloat() * 0.5));
            level().addParticle(ParticleTypes.SPLASH, at.x, top + 0.1, at.z, 0, 0.05, 0);
        }
    }
    /** Where that point of its model is now: right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at(drowned ? "death_swim" : "death", name, deathTime);
        String clip = action() == NONE ? null : shown();
        if (clip != null && wholeBody()) return PATHS.at(clip, name, shownFor(0));
        if (!swimming()) return PATHS.at("idle", name, tickCount);
        Vec3 at = PATHS.at(pace > 0.5F ? "swim" : "float", name, pace > 0.5F ? stride * 20 : tickCount);
        if (clip != null) at = at.add(PATHS.at(clip, name, shownFor(0))).subtract(PATHS.at("bite_swim", name, 0));
        return MIDDLE.add(at.subtract(MIDDLE).xRot(pitch * Mth.DEG_TO_RAD));   // it swims up or down with its whole body
    }
    private Vec3 onWorld(String name) { Vec3 at = point(name); return BodyPart.offset(yBodyRot, at.x, at.y, at.z); }

    // --- Its death ---
    @Override protected void tickDeath() {
        if (deathTime++ == 0) drowned = swimming();
        if (level().isClientSide) { if (!drowned && deathTime == 12) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.HOSTILE, 1.2F, 0.6F, false); return; }
        if (deathTime < (drowned ? DEATH_WATER : DEATH_LAND) || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<TerrasharkEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.getBiome(pos).is(BIOMES) && level.getFluidState(pos).isEmpty());
    }
    /** At home in the water, so a spawner may make one there; by itself it only appears on land. */
    @Override public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) { return level.isUnobstructed(this); }

    @Override protected SoundEvent getAmbientSound() { return UCDM.TERRASHARK_GROWL.get(); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.TERRASHARK_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.TERRASHARK_DEATH.get(); }
    /** The steps are heard when its feet come down, and its strokes with its tail (see motion). */
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }
    @Override protected void playSwimSound(float volume) { }
}
