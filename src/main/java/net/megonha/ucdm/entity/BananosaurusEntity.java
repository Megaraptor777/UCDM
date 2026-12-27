package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Bananossauro: a massive Mesozoic beast of beaches and coasts, yellow as a ripe banana. It hunts animals and fish, and players only if they
 * provoke it; then it roars, and the animals around run away. Its bite hurts when the jaws close, and its tail, that it swings right round
 * when it is surrounded or someone is behind it, hits each of them as it passes. It is lazy: most of the time it lies by the sea, facing it,
 * yawns, and sleeps at night. Its regeneration (the bananas of its sail glow with it) is so strong it is almost impossible to bring down,
 * unless it is set on fire, which stops it healing and overripens it. Bananas thrown to it make it forgive. Immune to every potion effect;
 * swims as fast as it walks, with only its sail and snout out. The animations are its model's own (Recursos/bananosaurus).
 */
public class BananosaurusEntity extends PathfinderMob {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bananosaurus_biomes"));
    /** Health per tick: five a second. */
    public static final float REGEN = 0.25F;
    public static final int SCORCH_TICKS = 100, SWEEP_COOLDOWN = 140;
    static final float SWEEP_DAMAGE = 14;

    public static final int NONE = 0, BITE_RIGHT = 1, BITE_LEFT = 2, SNAP = 3, SWEEP = 4, ROAR = 5, EAT = 6, LIE = 7, REST = 8, YAWN = 9, DOZE = 10, SLEEP = 11, WAKE = 12, RISE = 13;
    static final String[] CLIPS = {null, "bite_r", "bite_l", "snap", "sweep", "roar", "eat", "lie", "rest", "yawn", "doze", "sleep", "wake", "rise"};
    /** How long each lasts; 0: until told otherwise. */
    static final int[] LASTS = {0, 20, 20, 20, 32, 44, 38, 48, 0, 60, 40, 0, 24, 28};
    /** The jaws close on this tick of a bite; from {@link #COMMIT} on it no longer turns. */
    static final int CLOSE = 10, COMMIT = 7, BITE_REST = 3, GRAB = 14, ROAR_AT = 13, DEATH = 60;
    /** How many bananas it takes to be forgiven, how far it smells them, and how long after a blow it will not hear of them. */
    public static final int BRIBE = 3, SMELL = 12, OFFENDED = 60;
    static final double SCARE = 16;
    /** In shallower water it wades; swimming, its feet are this deep: its back is under, its sail and snout are out. */
    static final double SWIM_DEPTH = 2.2, FLOAT_DEPTH = 3.75;
    private static final ModelPaths PATHS = new ModelPaths("bananosaurus");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(BananosaurusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SCORCHED = SynchedEntityData.defineId(BananosaurusEntity.class, EntityDataSerializers.BOOLEAN);

    private final BodyPart[] parts = {new BodyPart(this, 1.4F, 1.4F), new BodyPart(this, 1, 0.9F), new BodyPart(this, 1.6F, 1.6F), new BodyPart(this, 2.2F, 2.4F), new BodyPart(this, 1.7F, 1.6F), new BodyPart(this, 1.4F, 1.3F), new BodyPart(this, 1, 1)};
    private static final String[] PART_AT = {"cabeca", "boca", "pescoco", "vela", "rabo2", "rabo3", "ponta"};

    private int scorched, sweepCooldown = 40, lastRoar = -1000, actionTicks, biteRest, ashore, offended, bananas, missed;
    private boolean roarDue;
    private UUID briber;
    private final Set<LivingEntity> swept = new HashSet<>();

    public BananosaurusEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 30;
        moveControl = new CloseIn.Shore(this, 85, 10, 1.0F) {
            @Override public void tick() {
                LivingEntity target = getTarget();
                if (swimming() && operation == Operation.MOVE_TO) {   // it keeps to its own depth (see travel): only the way counts
                    operation = Operation.WAIT;
                    double x = wantedX - getX(), z = wantedZ - getZ();
                    if (x * x + z * z < 0.25) { setSpeed(0); return; }
                    float yaw = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90;
                    setYRot(rotlerp(getYRot(), yaw, 8)); yBodyRot = getYRot(); yHeadRot = getYRot();
                    setSpeed((float) (speedModifier * getAttributeValue(Attributes.MOVEMENT_SPEED)) * Mth.clamp(1 - (Mth.degreesDifferenceAbs(getYRot(), yaw) - 20) / 90, 0.2F, 1));
                    return;
                }
                if (ashore == 0 || target == null || action() != NONE || isInWater() || target.isInWater() || gap(target) <= reach() * 0.8) { super.tick(); return; }
                operation = Operation.WAIT;   // just out of the water: straight on, since from the brink the pathfinder would turn it back in
                setYRot(rotlerp(getYRot(), yawTo(target.position()), turn()));
                setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
        };
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 150).add(Attributes.ATTACK_DAMAGE, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(SCORCHED, false); }
    @Override protected PathNavigation createNavigation(Level level) {
        return new CloseIn.ShoreNavigation(this, level) {
            /** Swimming, it passes over the points of its way, whatever their depth. */
            @Override protected void followThePath() {
                super.followThePath();
                if (path == null || path.isDone() || !swimming()) return;
                BlockPos next = path.getNextNodePos(); double x = next.getX() + 0.5 - getX(), z = next.getZ() + 0.5 - getZ();
                if (x * x + z * z < 6.25) path.advance();
            }
        };
    }

    public int action() { return entityData.get(ACTION); }
    void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    /** Lying down, asleep or on its way to or from it. */
    public boolean resting() { int a = action(); return a >= LIE && a <= WAKE; }
    public boolean asleep() { return action() == SLEEP; }
    /** On fire now, or not long ago: no healing. */
    public boolean scorched() { return level().isClientSide ? entityData.get(SCORCHED) : scorched > 0 || isOnFire(); }
    public boolean healing() { return isAlive() && !scorched() && getHealth() < getMaxHealth(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new BananaGoal());
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(3, new RestGoal());
        goalSelector.addGoal(4, new DipGoal());
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7, 240));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Lazy: it only goes hunting now and then.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Animal.class, 200, true, false, MonsterUpdate::isPrey) {
            @Override public boolean canUse() { return !resting() && super.canUse(); }
        });
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractFish.class, 40, true, false, null) {
            @Override public boolean canUse() { return swimming() && super.canUse(); }
        });
    }

    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean isPushedByFluid() { return false; }

    @Override public void setTarget(@Nullable LivingEntity target) {
        if (target != null && target != getTarget() && !level().isClientSide) {
            if (resting()) act(RISE);
            if (target instanceof Player && tickCount - lastRoar > 200) roarDue = true;   // provoked
        }
        super.setTarget(target);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            if (resting()) act(RISE);
            if (source.is(DamageTypeTags.IS_FIRE)) scorched = SCORCH_TICKS;
            if (source.getEntity() instanceof Player) { offended = OFFENDED; bananas = 0; }
        }
        return hit;
    }

    // --- Its body: where its points are, for the parts, the jaws and the tail ---
    /** Where that point of its model is now: right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int a = action();
        if (a != NONE && a != SNAP) return PATHS.at(CLIPS[a], name, actionFor(0));
        Vec3 at = swimming() ? PATHS.at(pace > 0.5F ? "swim" : "float", name, pace > 0.5F ? stride * PATHS_SWIM : tickCount) : PATHS.at("idle", name, tickCount);
        return a == SNAP ? at.add(PATHS.at("snap", name, actionFor(0))).subtract(PATHS.at("snap", name, 0)) : at;
    }
    private static final int PATHS_SWIM = 28;
    private Vec3 onWorld(String name) { Vec3 at = point(name); return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    /** How far ahead of its feet the jaws close. */
    static double reach() { return PATHS.at("bite_r", "boca", CLOSE).z; }
    private double gap(net.minecraft.world.entity.Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    private float yawTo(Vec3 at) { return (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    private boolean face(Vec3 at, float most) {
        float yaw = yawTo(at); setYRot(Mth.approachDegrees(getYRot(), yaw, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
        return Mth.degreesDifferenceAbs(getYRot(), yaw) < 4;
    }
    /** Nothing solid between its body and them. */
    private boolean clear(LivingEntity victim) {
        Vec3 from = position().add(0, getBbHeight() * 0.7, 0);
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    /** What it fights: its prey, players, and whoever is after it. */
    private boolean enemy(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof Player player && (player.isCreative() || player.isSpectator()))
                && (e == getTarget() || e instanceof Player && getTarget() instanceof Player || e instanceof Mob mob && mob.getTarget() == this);
    }

    // --- Swimming ---
    /** Deep enough water to swim in; in shallower water it wades. */
    public boolean swimming() { return isInWater() && getFluidHeight(FluidTags.WATER) > SWIM_DEPTH; }
    private boolean atWater() { return isInWater() || level().getFluidState(blockPosition()).is(FluidTags.WATER) || level().getFluidState(blockPosition().below()).is(FluidTags.WATER); }
    /** How far above its feet the surface is. */
    private double depth() {
        BlockPos.MutableBlockPos pos = blockPosition().mutable(); int i = 0;
        while (i < 40 && level().getFluidState(pos).is(FluidTags.WATER)) { pos.move(0, 1, 0); i++; }
        return pos.getY() - 0.11 - getY();
    }
    /** Swims as fast as it walks, low in the water, diving no deeper than its jaws need to reach its prey. Bumping into a bank lifts it out. */
    @Override public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) { super.travel(input); return; }
        if (swimming()) {
            double depth = depth(), want = isDeadOrDying() ? SWIM_DEPTH : FLOAT_DEPTH; LivingEntity target = getTarget();
            if (target != null && target.isInWater() && gap(target) < 14) want = Math.max(want, getY() + depth - (target.getY(0.5) - PATHS.at("snap", "boca", CLOSE).y));
            double rise = Mth.clamp((depth - want) * 0.15, -0.16, 0.16);
            if (horizontalCollision && isAlive()) { rise = 0.42; ashore = 20; }
            setDeltaMovement(getDeltaMovement().x, rise, getDeltaMovement().z);
            MonsterUpdate3.landSpeedSwim(this, new Vec3(input.x, 0, input.z));
        } else {
            super.travel(input);
            // Against a bank, in the water or just out of it: it heaves itself up and out
            if (isAlive() && horizontalCollision && atWater()) { setDeltaMovement(getDeltaMovement().x, Math.max(getDeltaMovement().y, 0.32), getDeltaMovement().z); ashore = 20; }
        }
    }

    // --- What it does ---
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (biteRest > 0) biteRest--;
        if (action() != NONE) { act((ServerLevel) level()); return; }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || !atWater() || onGround() && !isInWater() || target.isInWater()) return;
        // out of deep water the pathfinder rarely finds a way up a bank: it heads straight for its prey, and bumping into the bank lifts it out
        var path = getNavigation().getPath(); Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (path != null && path.canReach() || to.lengthSqr() > 16 * 16 || to.lengthSqr() < 1e-4) return;
        setYRot(yawTo(target.position())); yBodyRot = getYRot(); setDeltaMovement(getDeltaMovement().add(to.normalize().scale(0.06)));
    }
    private void act(ServerLevel server) {
        int a = action(), t = ++actionTicks; LivingEntity target = getTarget();
        if (a != SNAP || !isInWater() || target != null && gap(target) < reach() * 0.8) { getNavigation().stop(); setSpeed(0); setXxa(0); setDeltaMovement(getDeltaMovement().multiply(isInWater() ? 0.6 : 0, 1, isInWater() ? 0.6 : 0)); }
        switch (a) {
            case BITE_RIGHT, BITE_LEFT, SNAP -> {
                if (target != null && t < COMMIT) face(target.position(), 20);
                Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
                if (t < COMMIT && target != null && onGround()) {   // drawing back, it steps away from who is under its neck
                    double near = reach() - 1.2 - gap(target);
                    if (near > 0.1 && JumpArc.safeAt(this, position().subtract(ahead.scale(getBbWidth() / 2 + 0.6)), 1)) setDeltaMovement(ahead.x * -Math.min(near, 0.24), getDeltaMovement().y, ahead.z * -Math.min(near, 0.24));
                }
                if (t == CLOSE) snap(server, ahead, a == SNAP);
            }
            case SWEEP -> sweep(server, t);
            case ROAR -> {
                if (target != null && t < ROAR_AT) face(target.position(), 8);
                if (t == ROAR_AT) { playSound(UCDM.BANANOSAURUS_ROAR.get(), 3, 0.95F + random.nextFloat() * 0.1F); lastRoar = tickCount; }
                if (t >= ROAR_AT && t < ROAR_AT + 18 && t % 6 == 1) scare(server);
            }
            case EAT -> { if (t == GRAB) grab(server); if (t == GRAB + 8 || t == GRAB + 14) playSound(SoundEvents.CAMEL_EAT, 1.4F, 0.6F); }
            case YAWN -> { if (t == 10) playSound(UCDM.BANANOSAURUS_YAWN.get(), 1.4F, 0.95F + random.nextFloat() * 0.1F); }
            case SLEEP -> { if (t % 100 == 8) playSound(UCDM.BANANOSAURUS_SNORE.get(), 0.9F, 0.95F + random.nextFloat() * 0.1F); }
            case LIE -> { if (t == 30) playSound(UCDM.BANANOSAURUS_STEP.get(), 1.2F, 0.7F); }
            default -> { }
        }
        if (LASTS[a] == 0 || t < LASTS[a] || action() != a) return;
        if (a <= SNAP) biteRest = BITE_REST;
        act(a == LIE || a == YAWN || a == WAKE ? REST : a == DOZE ? SLEEP : NONE);
    }

    private boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= reach() && up < 5 && up + target.getBbHeight() > -1; }
    void startBite(LivingEntity target) {
        boolean high = swimming() || target.getY(0.5) - getY() > 2.4;   // the low bite would pass under it
        act(high ? SNAP : random.nextBoolean() ? BITE_RIGHT : BITE_LEFT); face(target.position(), 40);
        playSound(UCDM.BANANOSAURUS_GROWL.get(), 1.2F, 1.15F + random.nextFloat() * 0.1F);
    }
    /** The jaws close: its prey, or else the nearest in front of them, is bitten. */
    private void snap(ServerLevel server, Vec3 ahead, boolean high) {
        playSound(UCDM.BANANOSAURUS_BITE.get(), 1.4F, 0.95F + random.nextFloat() * 0.1F);
        Vec3 right = Vec3.directionFromRotation(0, yBodyRot + 90); double reach = reach() + 0.5, low = high ? 1 : -1.3, top = high ? 6 : 3;
        server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 2, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return enemy(victim) && along + half > 1.4 && along - half < reach && side - half < 1.1 && to.y < top && to.y + victim.getBbHeight() > low && clear(victim);
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(this::doHurtTarget);
    }

    /** Whether two of its enemies are within reach of its tail, or one is behind it. */
    boolean surrounded() {
        int near = 0;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5, 1, 5), this::enemy)) {
            if (gap(e) > 5.4 || !clear(e)) continue;
            if (++near > 1 || Mth.degreesDifferenceAbs(yawTo(e.position()), yBodyRot) > 110) return true;
        }
        return false;
    }
    /** Where the tail points on that tick of the sweep, in degrees clockwise from ahead. */
    private static double tailAt(int t) { Vec3 tip = PATHS.at("sweep", "ponta", t); return Mth.atan2(tip.x, tip.z) * Mth.RAD_TO_DEG; }
    static final int SWEEP_FROM = 9, SWEEP_TO = 23;
    /** It spins right round: each enemy is hit when the tail passes over them, and thrown the way it goes. */
    private void sweep(ServerLevel server, int t) {
        if (t == 1) { swept.clear(); playSound(UCDM.BANANOSAURUS_GROWL.get(), 1.6F, 0.85F); }
        if (t == SWEEP_FROM) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
        if (t == SWEEP_FROM + 7) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.4F);
        if (t < SWEEP_FROM || t > SWEEP_TO) return;
        double from = tailAt(t - 1), turned = Mth.positiveModulo(tailAt(t) - from, 360); if (turned > 180) turned = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5, 1, 5), this::enemy)) {
            double at = Mth.positiveModulo(yawTo(victim.position()) - yBodyRot - from, 360), up = victim.getY() - getY();
            if (at > turned + 4 || gap(victim) > 5.7 || up > (swimming() ? 4 : 2.2) || up + victim.getBbHeight() < 0 || !clear(victim) || !swept.add(victim)) continue;
            if (!victim.hurt(damageSources().mobAttack(this), SWEEP_DAMAGE)) continue;
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize(), along = new Vec3(-away.z, 0, away.x);   // clockwise, seen from above
            victim.push(away.x * 1.1 + along.x * 0.9, 0.5, away.z * 1.1 + along.z * 0.9); victim.hurtMarked = true;
        }
        boolean wet = isInWater();
        for (String name : new String[]{"ponta", "rabo3"}) {
            Vec3 at = onWorld(name); BlockPos ground = BlockPos.containing(at.x, getY() - 0.3, at.z); var state = level().getBlockState(ground);
            if (wet) server.sendParticles(ParticleTypes.SPLASH, at.x, getY() + Math.min(depth(), 4), at.z, 18, 0.6, 0.1, 0.6, 0.2);
            else if (!state.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, getY() + 0.2, at.z, 12, 0.5, 0.2, 0.5, 0.15);
        }
        if (t % 2 == 1) { Vec3 at = onWorld("ponta"); server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0); }
    }

    /** Every animal around takes to its heels. */
    private void scare(ServerLevel server) {
        for (Animal animal : server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(SCARE, 6, SCARE), MonsterUpdate::isPrey)) {
            if (animal == getTarget() || animal.isPassenger() || animal.isVehicle() || animal.isLeashed() || animal instanceof TamableAnimal tame && tame.isInSittingPose()) continue;
            if (!animal.getNavigation().isDone() && animal.getNavigation().getTargetPos() != null && distanceToSqr(Vec3.atCenterOf(animal.getNavigation().getTargetPos())) > distanceToSqr(animal) + 40) continue;   // already on the run
            for (int i = 0; i < 6; i++) {
                Vec3 away = DefaultRandomPos.getPosAway(animal, 16, 6, position()); if (away == null || away.distanceTo(position()) < distanceTo(animal) + 4) continue;
                Path path = animal.getNavigation().createPath(away.x, away.y, away.z, 0);
                if (path != null && path.canReach()) { animal.getNavigation().moveTo(path, 1.5); break; }
            }
        }
    }

    /** The jaws close on the bananas in front of them: whoever threw them is nearer to being forgiven. */
    private void grab(ServerLevel server) {
        Vec3 mouth = onWorld("boca");
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, new AABB(mouth, mouth).inflate(1.6, 1.4, 1.6), item -> item.getItem().is(MonsterUpdate3.BANANA.get()))) {
            ItemStack stack = item.getItem(); int eaten = Math.min(BRIBE, stack.getCount());
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), mouth.x, mouth.y + 0.2, mouth.z, 16, 0.3, 0.2, 0.3, 0.06);
            playSound(SoundEvents.CAMEL_EAT, 1.6F, 0.6F);
            if (item.getOwner() instanceof Player giver) {
                if (!giver.getUUID().equals(briber)) { briber = giver.getUUID(); bananas = 0; }
                if ((bananas += eaten) >= BRIBE && getTarget() == giver) forgive(server);
            }
            stack.shrink(eaten); if (stack.isEmpty()) item.discard(); else item.setItem(stack.copy());
            missed = 0;
            return;
        }
        missed++;
    }
    private void forgive(ServerLevel server) {
        targetSelector.getAvailableGoals().forEach(WrappedGoal::stop);   // one that is still at it would bring the grudge back at once
        bananas = 0; roarDue = false; setTarget(null); setLastHurtByMob(null); setLastHurtByPlayer(null);
        Vec3 head = onWorld("cabeca"); server.sendParticles(ParticleTypes.HEART, head.x, head.y + 1, head.z, 8, 0.8, 0.5, 0.8, 0);
        playSound(UCDM.BANANOSAURUS_YAWN.get(), 1, 1.25F);
    }

    /** It goes after its prey, bites whoever is within reach of its long neck, and sweeps them away when they are round it. */
    class HuntGoal extends Goal {
        private int repath;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean busy() { int a = action(); return a >= BITE_RIGHT && a <= ROAR || a == RISE; }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || busy(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = 0; }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { setAggressive(false); return; }
            setAggressive(true); getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE && !(action() == SNAP && isInWater())) return;
            if (action() == NONE) {
                if (roarDue) { roarDue = false; if (swimming()) { lastRoar = tickCount; playSound(UCDM.BANANOSAURUS_ROAR.get(), 2.5F, 1); } else { act(ROAR); return; } }
                if (sweepCooldown <= 0 && surrounded()) { sweepCooldown = SWEEP_COOLDOWN; act(SWEEP); return; }
                if (biteRest == 0 && withinReach(target) && clear(target)) { startBite(target); return; }
            }
            if (swimming() && target.isInWater() && clear(target) || CloseIn.straight(BananosaurusEntity.this, target)) {   // straight at it, and never past it
                getNavigation().stop(); repath = 0;
                if (gap(target) > reach() * 0.8) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2); else face(target.position(), 12);
                return;
            }
            if (ashore > 0 && !isInWater() && !target.isInWater()) { getNavigation().stop(); repath = 0; return; }   // the move control takes it on
            if (--repath > 0) return;
            repath = 4 + random.nextInt(4);
            if (gap(target) > reach() * 0.8 || !withinReach(target) || !clear(target)) getNavigation().moveTo(target, 1.2); else getNavigation().stop();
        }
    }

    /** Bananas on the ground nearby: whatever it was doing (unless it has just been hurt), it goes and eats them. */
    class BananaGoal extends Goal {
        private ItemEntity banana, spurned;
        private int patience, look;
        BananaGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            if (--look > 0 || offended > 0 || swimming() || action() == SLEEP || action() == DOZE) return false;
            look = 5;
            banana = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(SMELL, 3, SMELL), item -> item != spurned && item.isAlive() && item.getItem().is(MonsterUpdate3.BANANA.get()) && !item.isInWater() && getSensing().hasLineOfSight(item))
                    .stream().min(Comparator.comparingDouble(BananosaurusEntity.this::distanceToSqr)).orElse(null);
            return banana != null;
        }
        @Override public boolean canContinueToUse() { return action() == EAT || banana != null && banana.isAlive() && offended == 0 && patience > 0 && !swimming(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { patience = 200; missed = 0; }
        @Override public void stop() { banana = null; look = 20; getNavigation().stop(); }
        @Override public void tick() {
            patience--;
            if (action() != NONE || banana == null || !banana.isAlive()) return;   // eaten, or picked up by someone else
            if (missed > 1) { spurned = banana; banana = null; return; }   // its jaws cannot get at that one
            double reach = PATHS.at("eat", "boca", GRAB).z, gap = Math.hypot(banana.getX() - getX(), banana.getZ() - getZ());
            getLookControl().setLookAt(banana, 20, 40);
            if (gap > reach + 0.8) { getMoveControl().setWantedPosition(banana.getX(), banana.getY(), banana.getZ(), 1); return; }
            boolean faced = face(banana.position(), 10);
            if (gap < reach - 0.8) {   // too near for its long neck: it backs off
                Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
                if (JumpArc.safeAt(BananosaurusEntity.this, position().subtract(ahead.scale(getBbWidth() / 2 + 0.6)), 1)) setDeltaMovement(ahead.x * -0.14, getDeltaMovement().y, ahead.z * -0.14);
                else getMoveControl().setWantedPosition(getX() + ahead.z * 4, getY(), getZ() - ahead.x * 4, 1);
            } else if (faced) act(EAT);
        }
    }

    // --- Its rest by the sea ---
    /** Open water, no mere pool: nearly all of a square of seventeen blocks, at one height and two deep. */
    private boolean open(int x, int y, int z) {
        int wet = 0;
        for (int dx = -8; dx <= 8; dx += 4) for (int dz = -8; dz <= 8; dz += 4) {
            BlockPos pos = new BlockPos(x + dx, y, z + dz);
            if (level().isLoaded(pos) && level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1 == y && level().getFluidState(pos).is(FluidTags.WATER) && level().getFluidState(pos.below()).is(FluidTags.WATER)) wet++;
        }
        return wet >= 21;
    }
    /** The nearest sea within forty blocks: a point of it and the brink on this side; null if there is none. */
    @Nullable Vec3[] sea() {
        double turn = random.nextDouble() * Mth.TWO_PI;
        for (int r = 8; r <= 40; r += 4) for (int i = 0; i < 16; i++) {
            double a = turn + i * Mth.TWO_PI / 16, dx = Math.cos(a), dz = Math.sin(a); int x = Mth.floor(getX() + dx * r), z = Mth.floor(getZ() + dz * r);
            if (!level().isLoaded(new BlockPos(x, getBlockY(), z))) continue;
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (Math.abs(y - getY()) > 10 || !level().getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER) || !open(x, y, z)) continue;
            double back = r;   // from there back to the beach
            while (back > 0 && level().getFluidState(BlockPos.containing(getX() + dx * back, y, getZ() + dz * back)).is(FluidTags.WATER)) back--;
            return new Vec3[]{new Vec3(x + 0.5, y, z + 0.5), new Vec3(getX() + dx * back, y, getZ() + dz * back)};
        }
        return null;
    }
    /** It walks to the edge of the sea, turns to it, lies down for a good while, yawns, and sleeps through the night. */
    class RestGoal extends Goal {
        private int time, patience, yawn;
        private boolean down, over, sleepy;
        private Vec3 view, spot;
        RestGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return getTarget() == null && action() == NONE && onGround() && !isInWater() && !scorched() && random.nextInt(level().isNight() ? 60 : 200) == 0; }
        @Override public boolean canContinueToUse() { return getTarget() == null && !over && !isInWater() && action() != RISE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            time = 600 + random.nextInt(1800); patience = 500; yawn = 100 + random.nextInt(200); down = over = sleepy = false;
            Vec3[] sea = sea(); view = sea == null ? null : sea[0]; spot = null;
            if (sea == null) return;
            Vec3 inland = position().subtract(sea[1]).multiply(1, 0, 1);
            if (inland.length() > 7) spot = sea[1].add(inland.normalize().scale(5));   // its snout nearly over the water
        }
        @Override public void tick() {
            if (!down) {
                if (spot != null && --patience > 0 && Math.hypot(spot.x - getX(), spot.z - getZ()) > 2.5) {
                    if (getNavigation().isDone() && patience % 20 == 0) {
                        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(spot.x), Mth.floor(spot.z));
                        if (!getNavigation().moveTo(spot.x, y, spot.z, 0.7)) patience -= 100;
                    }
                    return;
                }
                getNavigation().stop();
                if (view != null && !face(view, 3) || !onGround()) return;
                down = true; act(LIE); return;
            }
            boolean night = level().isNight();
            if (action() == SLEEP) { if (!night) { act(WAKE); time = Math.max(time, 400); sleepy = false; } return; }
            if (action() != REST) return;
            if (night) { act(sleepy ? DOZE : YAWN); sleepy = true; }
            else if (--time <= 0) { over = true; act(RISE); }
            else if (--yawn <= 0) { yawn = 300 + random.nextInt(500); act(YAWN); }
        }
        @Override public void stop() { getNavigation().stop(); if (resting()) act(RISE); }
    }

    /** Now and then it goes for a swim, and a fish. */
    class DipGoal extends Goal {
        private int time, leg;
        private Vec3 home, sea;
        DipGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (getTarget() != null || action() != NONE || level().isNight() || random.nextInt(swimming() ? 60 : 900) != 0) return false;
            Vec3[] found = sea(); if (found == null) return false;
            sea = found[0]; home = isInWater() ? found[1] : position(); return true;
        }
        @Override public boolean canContinueToUse() { return time > -400 && action() == NONE && getTarget() == null && !(time <= 0 && onGround() && !isInWater()); }
        @Override public void start() { time = 700 + random.nextInt(700); leg = 0; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            time -= 2;
            if ((leg -= 2) > 0 && !getNavigation().isDone()) return;
            leg = 120; Vec3 to = home;
            if (time > 0) { double a = random.nextDouble() * Mth.TWO_PI, r = swimming() ? 4 + random.nextInt(8) : 0; to = sea.add(Math.cos(a) * r, 0, Math.sin(a) * r); }
            getNavigation().moveTo(to.x, to.y, to.z, time > 0 ? 0.75 : 0.9);
        }
    }

    // --- Every tick, on both sides ---
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) serverTick((ServerLevel) level());
        motion();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2, at.z); }
    }
    private void serverTick(ServerLevel server) {
        if (sweepCooldown > 0) sweepCooldown--;
        if (offended > 0) offended--;
        if (ashore > 0) ashore--;
        if (isOnFire()) scorched = SCORCH_TICKS; else if (scorched > 0) scorched--;
        if (entityData.get(SCORCHED) != scorched()) entityData.set(SCORCHED, scorched());
        if (!isAlive() || getHealth() >= getMaxHealth()) return;
        Vec3 sail = onWorld("vela");
        if (healing()) {
            heal(REGEN);
            if (tickCount % 15 == 0) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, sail.x, sail.y, sail.z, 3, 0.9, 0.8, 0.9, 0);
        } else if (tickCount % 8 == 0) server.sendParticles(ParticleTypes.SMOKE, sail.x, sail.y, sail.z, 4, 0.9, 0.8, 0.9, 0.01);   // the fire chokes its healing off
    }

    private int shown, actionStarted, before, beforeStarted;
    private float mix = 1, mixO = 1, swim, swimO, stride, strideO, pace, paceO, gait, gaitO, pitch, pitchO, open, openO, shut, shutO, ripe, ripeO;
    /** 0 on land, 1 swimming. */
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How steeply it swims up, in degrees. */
    public float pitch(float partial) { return Mth.lerp(partial, pitchO, pitch); }
    /** How far its sail is spread for a fight, folded for a rest, and how overripe the fire has left it. */
    public float open(float partial) { return Mth.lerp(partial, openO, open); }
    public float shut(float partial) { return Mth.lerp(partial, shutO, shut); }
    public float ripe(float partial) { return Mth.lerp(partial, ripeO, ripe); }
    /** What it is doing and what it was doing, and how much of the first shows already. */
    public int shown() { return shown; }
    public int before() { return before; }
    public float mix(float partial) { return Mth.lerp(partial, mixO, mix); }
    public float actionFor(float partial) { return tickCount + partial - actionStarted; }
    public float beforeFor(float partial) { return tickCount + partial - beforeStarted; }
    public static String clip(int action) { return CLIPS[action]; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key)) return;
        before = shown; beforeStarted = actionStarted; shown = action(); actionStarted = tickCount; mix = mixO = 0;
    }
    private void motion() {
        swimO = swim; strideO = stride; paceO = pace; gaitO = gait; pitchO = pitch; openO = open; shutO = shut; ripeO = ripe; mixO = mix;
        boolean swims = swimming(); double flat = Math.hypot(getX() - xo, getZ() - zo), rise = getY() - yo; float moved = (float) (flat + (swims ? 0 : Mth.degreesDifferenceAbs(yBodyRot, yBodyRotO) * 0.012F));
        if (moved > 3 || !swims && !onGround() && !isInWater()) moved = 0;
        mix = Math.min(1, mix + 0.2F); swim = Mth.approach(swim, swims ? 1 : 0, 0.08F);
        open = Mth.approach(open, isAggressive() || shown >= BITE_RIGHT && shown <= ROAR ? 1 : 0, 0.08F); shut = Mth.approach(shut, resting() ? 1 : 0, 0.04F); ripe = Mth.approach(ripe, scorched() ? 1 : 0, 0.025F);
        pitch = Mth.lerp(0.15F, pitch, swims && flat > 0.03 ? Mth.clamp((float) (Mth.atan2(rise, flat) * Mth.RAD_TO_DEG), -35, 35) : 0);
        pace = Mth.approach(pace, Math.min(1, moved / (swims ? 0.1F : 0.05F)), 0.14F); gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.22F : 0.26F) ? 1 : 0, 0.12F);
        float last = stride; stride += swims ? Math.max(moved * 0.65F / PATHS.stride("swim"), 0.02F) : moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (!level().isClientSide || isDeadOrDying()) return;
        boolean step = (int) (last * 2) != (int) (stride * 2);
        if (!swims && onGround() && pace > 0.5F && step) level().playLocalSound(getX(), getY(), getZ(), UCDM.BANANOSAURUS_STEP.get(), SoundSource.NEUTRAL, 0.6F + 0.4F * gait, 0.95F + random.nextFloat() * 0.1F, false);
        if (!swims || pace < 0.5F) return;
        if (step) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.DOLPHIN_SWIM, SoundSource.NEUTRAL, 0.8F, 0.6F, false);
        double top = depth(); if (top > 5) { if (tickCount % 3 == 0) { Vec3 at = onWorld("rabo3"); level().addParticle(ParticleTypes.BUBBLE, at.x, at.y, at.z, 0, 0.05, 0); } return; }
        for (String name : new String[]{"vela", "pescoco"}) {   // the sail and the neck part the surface
            Vec3 at = onWorld(name); level().addParticle(ParticleTypes.SPLASH, at.x + random.nextGaussian() * 0.5, getY() + top + 0.1, at.z + random.nextGaussian() * 0.5, 0, 0.05, 0);
        }
    }

    // --- Its death ---
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) { if (deathTime == 23) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.NEUTRAL, 1.6F, 0.5F, false); return; }
        if (deathTime < DEATH || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<BananosaurusEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        var ground = level.getBlockState(pos.below());
        return (ground.is(BlockTags.SAND) || ground.is(BlockTags.DIRT) || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL))
                && (MobSpawnType.isSpawner(reason) || level.getBiome(pos).is(BIOMES));
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Nullable @Override protected SoundEvent getAmbientSound() { return action() == NONE ? UCDM.BANANOSAURUS_GROWL.get() : null; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.BANANOSAURUS_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.BANANOSAURUS_DEATH.get(); }
    @Override protected float getSoundVolume() { return 1.6F; }
    /** The steps are heard when its feet come down, and its strokes with its tail (see motion). */
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }
    @Override protected void playSwimSound(float volume) { }
}
