package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import java.util.Comparator;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.structure.WorksBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Bogaras: a big six-legged amphibian of rivers and coasts. It lumbers on land and swims faster, breathes under water, and stores
 * up to three electric charges, each lighting a third of its spots. Its bite hurts when the jaws close. It spends one to bite, or when it
 * brushes against its prey: the spots light up from the tail to the head for {@link #WARNING} ticks and then it discharges on whom it bit
 * or still touches, with nothing in between; in water, on everything within the ring that shows its reach. The shock hurts and
 * paralyses, though nobody can be paralysed by any Bogaras again for ten seconds after it wears off, and a shield stops all of it. Lightning fills it up and
 * electric coils feed it. It hunts sea creatures as well as land animals, villagers and players. The animations are its model's own
 * (Recursos/bogaras).
 */
public class BogarasEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bogaras_biomes"));
    public static final int MAX_CHARGES = 3, RECHARGE = 160, SHOCK_COOLDOWN = 30;
    static final float SHOCK_DAMAGE = 3;
    /** Share of its land speed it swims with (7 blocks a second after its prey, for 4 on land), and the water depth below which it wades instead of swimming. */
    static final float SWIM_SPEED = 0.4925F;
    static final double SWIM_DEPTH = 1.7;
    private static final EntityDataAccessor<Integer> CHARGES = SynchedEntityData.defineId(BogarasEntity.class, EntityDataSerializers.INT);
    /** Never 21, 35 or 63: the client handles those before the entity does (63 is cast to a Sniffer and crashes). */
    private static final byte SHOCK_EVENT = 66, ROAR_EVENT = 70;
    /** The spots warn for this long before it discharges, and how far a discharge reaches: around its body, and in water. */
    public static final int WARNING = 16;
    static final double TOUCH = 0.9;
    public static final double WATER_REACH = 3;
    static final int PARALYSIS = 20, PARALYSIS_REST = 200;
    /** What a shield loses when it stops a shock. */
    static final int SHIELD_WEAR = 4;
    /** Until when that victim cannot be paralysed by any Bogaras again. */
    static final String STEADY = "UcdmBogarasSteady";
    /** How near a coil feeds it, and how many times faster than on its own it then recharges. */
    static final int COIL_REACH = 3, COIL_FEED = 5;

    public static final int NONE = 0, BITE_RIGHT = 1, BITE_LEFT = 2;
    static final String[] CLIPS = {null, "bite_r", "bite_l"};
    /** The jaws close on this tick of a bite; from {@link #COMMIT} on it no longer turns: that is the moment to dodge. */
    static final int BITE_TICKS = 20, SNAP = 12, COMMIT = 5, BITE_REST = 20;
    /** When the jaws close, and the discharge comes, in the animations: in the game both wait longer (see {@link #biteClip} and {@link #shockClip}). */
    private static final int CLIP_SNAP = 8, CLIP_COILED = 5, CLIP_DISCHARGE = 8;
    /** The tick of its animation a bite is at: the neck coils back, ever slower, stays like that a moment, and darts out as fast as ever. */
    public static float biteClip(float t) {
        float coiled = SNAP - (CLIP_SNAP - CLIP_COILED); if (t >= coiled) return t - SNAP + CLIP_SNAP;
        float left = 1 - Math.max(0, t) / coiled; return CLIP_COILED * (1 - left * left);
    }
    /** The same for a shock: it takes its time to gather. */
    public static float shockClip(float t) { return t < WARNING ? t * CLIP_DISCHARGE / WARNING : t - WARNING + CLIP_DISCHARGE; }
    private static final ModelPaths PATHS = new ModelPaths("bogaras");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(BogarasEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(BogarasEntity.class, EntityDataSerializers.BOOLEAN);

    private int recharge = RECHARGE, shockCooldown, warning, actionTicks, biteRest, climbTicks, ashore;
    private LivingEntity bitten;
    private BlockPos coil;

    public BogarasEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 25;
        moveControl = new CloseIn.Shore(this, 85, 10, SWIM_SPEED) {
            @Override public void tick() {
                LivingEntity target = getTarget();
                if (ashore == 0 || target == null || action() != NONE || isInWater() || target.isInWater() || gap(target) <= reach() * 0.8) { super.tick(); return; }
                operation = Operation.WAIT;   // just out of the water: straight on, since from the brink the pathfinder would turn it back in
                setYRot(rotlerp(getYRot(), (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90, turn()));
                setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
        };
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.255).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CHARGES, MAX_CHARGES).define(ACTION, NONE).define(CLIMBING, false); }
    @Override protected PathNavigation createNavigation(Level level) { return new CloseIn.ShoreNavigation(this, level); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.95));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, BogarasEntity::seaPrey));
    }
    /** Fish, squids, dolphins, turtles and axolotls. */
    public static boolean seaPrey(LivingEntity entity) {
        return entity instanceof net.minecraft.world.entity.animal.WaterAnimal || entity instanceof net.minecraft.world.entity.animal.Turtle
                || entity instanceof net.minecraft.world.entity.animal.axolotl.Axolotl;
    }
    /** It roars when it picks a new prey (at most every ten seconds). */
    @Override public void setTarget(LivingEntity target) {
        if (target != null && target != getTarget() && !level().isClientSide && tickCount - lastRoar > 200) {
            lastRoar = tickCount;
            level().broadcastEntityEvent(this, ROAR_EVENT);
            playSound(UCDM.BOGARAS_ROAR.get(), 2.0F, 0.95F + random.nextFloat() * 0.1F);
        }
        super.setTarget(target);
    }
    private int lastRoar = -1000;

    public int charges() { return entityData.get(CHARGES); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(UCDM.PARALYSIS) && super.canBeAffected(effect);
    }

    /** Deep enough water to swim in; in shallower water it wades (and walks out onto the banks). */
    public boolean swimming() { return isInWater() && getFluidHeight(FluidTags.WATER) > SWIM_DEPTH; }
    /** In the water or just out of it, still over the water (climbing a bank). */
    boolean atWater() {
        return isInWater() || level().getFluidState(blockPosition()).is(FluidTags.WATER) || level().getFluidState(blockPosition().below()).is(FluidTags.WATER);
    }

    /**
     * Swims with its whole body, as fast as its move control allows, and walks normally on land and in shallow water.
     * It never pokes out of the water while swimming (it would look like it flies over the surface): once its back
     * reaches the surface it stops rising. Bumping into a bank lifts it out, so it climbs onto land easily.
     */
    @Override public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && swimming()) {
            moveRelative(getSpeed(), input);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            Vec3 motion = getDeltaMovement().scale(0.9);
            if (horizontalCollision) { motion = new Vec3(motion.x, 0.4, motion.z); climbTicks = 6; }
            else if (getFluidHeight(FluidTags.WATER) < getBbHeight() * 0.85) motion = new Vec3(motion.x, Math.min(motion.y, 0) - 0.02, motion.z);
            setDeltaMovement(motion);
        } else {
            super.travel(input);
            // Against a bank, in the water or just out of it: it heaves itself up and out (out of the water it cannot
            // step up, since it is not on the ground, and vanilla only lifts mobs whose whole jump is clear).
            if (isControlledByLocalInstance() && horizontalCollision && atWater()) {
                setDeltaMovement(getDeltaMovement().x, Math.max(getDeltaMovement().y, 0.3), getDeltaMovement().z);
                climbTicks = 6;
            }
        }
    }

    /**
     * Out of deep water the pathfinder rarely finds a way up a bank for such a big body, so when its prey is on land
     * and the path cannot reach it, it heads straight for it; bumping into the bank then heaves it out (see travel).
     */
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (biteRest > 0) biteRest--;
        if (action() != NONE) act((ServerLevel) level());
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || !atWater() || onGround() && !isInWater() || target.isInWater() || Paralysis.paralyzed(this)) return;
        var path = getNavigation().getPath();
        Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (path != null && path.canReach() || to.lengthSqr() > 16 * 16 || to.lengthSqr() < 1e-4) return;
        to = to.normalize();
        setYRot((float) (Mth.atan2(to.z, to.x) * 180 / Math.PI) - 90); yBodyRot = getYRot();
        setDeltaMovement(getDeltaMovement().add(to.scale(0.06)));
    }

    // --- The bite ---
    public int action() { return entityData.get(ACTION); }
    /** How far ahead of its feet the jaws close. */
    static double reach() { return PATHS.at("bite_r", "boca", CLIP_SNAP).z; }
    private double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= reach() && up < 3.6 && up + target.getBbHeight() > -1; }
    void startBite(LivingEntity target) {
        entityData.set(ACTION, random.nextBoolean() ? BITE_RIGHT : BITE_LEFT); actionTicks = 0; face(target.position(), 60);
        playSound(UCDM.BOGARAS_GROWL.get(), 0.9F, 1.3F + random.nextFloat() * 0.15F);
    }
    private void act(ServerLevel server) {
        int t = ++actionTicks; LivingEntity target = getTarget();
        if (!isInWater()) { getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); if ((t < COMMIT || t > SNAP + 1) && onGround()) setDeltaMovement(0, getDeltaMovement().y, 0); }   // it bites standing...
        else if (target != null && gap(target) < reach() * 0.8) { getNavigation().stop(); setSpeed(0); setZza(0); setDeltaMovement(getDeltaMovement().multiply(0.7, 0.9, 0.7)); }   // ...and swimming it brakes, not to overshoot its prey
        if (target != null && t < COMMIT) face(target.position(), 25);
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        if (t == COMMIT && target != null && onGround()) {   // a short step, no further than its jaws need
            double lunge = Mth.clamp((gap(target) - reach() * 0.85) * 0.45, 0, 0.4);
            if (lunge > 0.02 && JumpArc.safeAt(this, position().add(ahead), 1)) { setDeltaMovement(ahead.x * lunge, getDeltaMovement().y, ahead.z * lunge); hasImpulse = true; }
        }
        if (t == SNAP) snap(server, ahead);
        if (t >= BITE_TICKS) { entityData.set(ACTION, NONE); biteRest = BITE_REST; }
    }
    private void face(Vec3 at, float most) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
    }
    private boolean attackable(LivingEntity victim) {
        return victim != this && victim.isAlive() && (victim == getTarget() || !(victim instanceof BogarasEntity)) && !SagekiRules.allied(this, victim)
                && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    /** The jaws close: its prey, or else the nearest in front of them, is bitten. */
    private void snap(ServerLevel server, Vec3 ahead) {
        playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.1F, 0.75F);
        Vec3 right = Vec3.directionFromRotation(0, yBodyRot + 90); double reach = reach() + 0.5;
        server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return attackable(victim) && along + half > 0.4 && along - half < reach && side - half < 1 && to.y < 3.8 && to.y + victim.getBbHeight() > -1.4 && clear(victim);
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(victim -> { if (doHurtTarget(victim)) bitten = victim; });
    }

    // --- The shock ---
    private boolean charged() { return charges() > 0 && shockCooldown <= 0 && warning == 0; }
    /** Whether it is about to discharge. */
    boolean warning() { return warning > 0; }
    /** The spots light up from the tail to the head; after {@link #WARNING} ticks it discharges, whether anyone is left to shock or not. */
    void warn() {
        warning = WARNING; level().broadcastEntityEvent(this, SHOCK_EVENT);
        playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, 1.7F);
    }
    /** Nothing solid between its body and them. */
    boolean clear(LivingEntity victim) {
        Vec3 from = position().add(0, getBbHeight() * 0.55, 0);
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    /** Whether a discharge in water gets to them: they are in it too, inside the ring. */
    boolean conducts(LivingEntity victim) { return victim.isInWater() && gap(victim) <= getBbWidth() / 2 + WATER_REACH && getBoundingBox().inflate(WATER_REACH + 1).intersects(victim.getBoundingBox()) && clear(victim); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (climbTicks > 0) { climbTicks--; ashore = 20; } else if (ashore > 0) ashore--;
        if (entityData.get(CLIMBING) != climbTicks > 0) entityData.set(CLIMBING, climbTicks > 0);
        if (charges() < MAX_CHARGES) {
            feed();
            if ((recharge -= coil == null ? 1 : COIL_FEED) <= 0) { entityData.set(CHARGES, charges() + 1); recharge = RECHARGE; }
        } else coil = null;
        if (shockCooldown > 0) shockCooldown--;
        LivingEntity target = getTarget();
        if (warning > 0 && --warning == 0) {
            LivingEntity first = bitten != null && bitten.isAlive() ? bitten : target;
            shock(first != null && (first == bitten || touches(first)) ? first : null);
        }
        bitten = null;
        // Contact: brushing against its prey is enough.
        if (charged() && isAlive() && target != null && target.isAlive() && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox()) && clear(target)) warn();
    }
    private boolean touches(LivingEntity victim) { return victim.isAlive() && getBoundingBox().inflate(TOUCH).intersects(victim.getBoundingBox()) && clear(victim); }
    /** Looks for a live coil nearby; its current jumps over to it. */
    private void feed() {
        if (tickCount % 10 == 0) {
            coil = null; double best = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getBoundingBox().getMinPosition().subtract(COIL_REACH, COIL_REACH, COIL_REACH)), BlockPos.containing(getBoundingBox().getMaxPosition().add(COIL_REACH, COIL_REACH, COIL_REACH)))) {
                double d = pos.distToCenterSqr(position());
                if (d < best && level().getBlockState(pos).is(WorksBlocks.ELECTRIC_COIL.get())) { best = d; coil = pos.immutable(); }
            }
        }
        if (coil == null || tickCount % 8 != 0 || !(level() instanceof ServerLevel server)) return;
        Vec3 from = coil.getCenter(), to = position().add(0, getBbHeight() * 0.55, 0);
        arc(server, this, from, to, 6); server.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 4, 0.4, 0.4, 0.4, 0.1);
        level().playSound(null, coil, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.HOSTILE, 0.5F, 1.9F);
    }
    private void arc(ServerLevel server, LivingEntity to, Vec3 from, Vec3 end, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 64, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.LIGHTNING_BLUE, ElectroniteArcPayload.NONE, to.getId(), from, end, ticks));
    }

    /** One charge, on that victim (if any) and, in water, on everything inside the ring. */
    public void shock(@Nullable LivingEntity victim) {
        if (!(level() instanceof ServerLevel server) || charges() <= 0) return;
        entityData.set(CHARGES, charges() - 1);
        shockCooldown = SHOCK_COOLDOWN;
        java.util.Set<LivingEntity> victims = new java.util.LinkedHashSet<>();
        if (victim != null) victims.add(victim);
        if (isInWater()) victims.addAll(server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WATER_REACH + 1), near -> attackable(near) && !(near instanceof BogarasEntity) && conducts(near)));
        Vec3 from = position().add(0, getBbHeight() * 0.55, 0);
        for (LivingEntity target : victims) {
            if (!Jets.shielded(target, from, SHIELD_WEAR)) {
                target.invulnerableTime = 0;   // the bite that came with it does not swallow it
                PrimordialEnergy.hurt(target, damageSources().mobAttack(this), SHOCK_DAMAGE, Release.THUNDER);
                paralyse(target);
            }
            arc(server, target, from, target.position().add(0, target.getBbHeight() * 0.5, 0), 8);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.5), target.getZ(), 16, target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.15);
        }
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 30, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.2);
        level().playSound(null, blockPosition(), UCDM.ELECTRONITE_ZAP.get(), SoundSource.HOSTILE, 1.4F, 1.3F);
    }
    private static void paralyse(LivingEntity victim) {
        long now = victim.level().getGameTime();
        if (now < victim.getPersistentData().getLong(STEADY)) return;
        victim.getPersistentData().putLong(STEADY, now + PARALYSIS + PARALYSIS_REST); Paralysis.apply(victim, PARALYSIS);
    }

    // --- Lightning ---
    @Override public boolean isInvulnerableTo(DamageSource source) { return source.is(DamageTypeTags.IS_LIGHTNING) || super.isInvulnerableTo(source); }
    /** It drinks the bolt: full of charge at once, unhurt and not on fire. */
    @Override public void thunderHit(ServerLevel server, LightningBolt bolt) {
        entityData.set(CHARGES, MAX_CHARGES); recharge = RECHARGE; shockCooldown = 0;
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 60, getBbWidth() * 0.5, getBbHeight() * 0.4, getBbWidth() * 0.5, 0.3);
        playSound(UCDM.ELECTRONITE_ZAP.get(), 1.4F, 0.8F);
    }

    /** It goes after its prey and bites whoever is within reach of its long neck. */
    class HuntGoal extends Goal {
        private int repath;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || action() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = 0; setAggressive(true); }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE && !isInWater()) return;
            if (action() == NONE && biteRest == 0 && withinReach(target) && clear(target)) {
                if (charged()) warn();   // its spots light up first, and it bites when it will discharge on the very tick the jaws close, into whoever they caught
                if (warning <= SNAP) { startBite(target); return; }
                getNavigation().stop(); repath = 0; face(target.position(), 25); if (!isInWater()) { setSpeed(0); setZza(0); }
                return;
            }
            if (CloseIn.straight(BogarasEntity.this, target)) {   // on land, straight at it, and never past it: it turns to face it and waits there to bite again
                getNavigation().stop(); repath = 0;
                if (gap(target) > reach() * 0.8) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2); else face(target.position(), 25);
                return;
            }
            if (ashore > 0 && !isInWater() && !target.isInWater()) { getNavigation().stop(); repath = 0; return; }   // the move control takes it on
            if (--repath > 0) return;
            repath = 4 + random.nextInt(4);
            if (gap(target) > reach() * 0.8 || !withinReach(target) || !clear(target)) getNavigation().moveTo(target, 1.2); else getNavigation().stop();
        }
    }

    // --- Client: what the renderer needs ---
    public int actionStarted = -100, roarStarted = -100, shockStarted = -100;
    private int shown;
    private float swim, swimO, climb, climbO, stride, strideO, pace, paceO, gait, gaitO, pitch, pitchO;
    private final float[] lit = {1, 1, 1}, litO = {1, 1, 1};
    /** 0 on land, 1 swimming. */
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How steeply it swims up, in degrees. */
    public float pitch(float partial) { return Mth.lerp(partial, pitchO, pitch); }
    public String shown() { return CLIPS[shown]; }
    /** Ticks since its spots began to warn. */
    public float shocking(float partial) { return tickCount + partial - shockStarted; }
    /** How bright the spots of that charge are (0 tail, 1 back, 2 chest and nape): lit if it holds it; and the warning, that runs over them to the head. */
    public float lit(int charge, float partial) {
        float t = shocking(partial), wave = t < 0 || t > WARNING + 6 ? 0 : t < WARNING ? Mth.clamp(t / WARNING * 3.4F - charge, 0, 1) * 0.8F : t < WARNING + 2 ? 1.25F : 1.25F * (1 - (t - WARNING - 2) / 4);
        return Math.max(wave, Mth.lerp(partial, litO[charge], lit[charge]) * 0.8F);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == SHOCK_EVENT) shockStarted = tickCount; else if (id == ROAR_EVENT) roarStarted = tickCount; else super.handleEntityEvent(id);
    }
    private void clientTick() {
        swimO = swim; climbO = climb; strideO = stride; paceO = pace; gaitO = gait; pitchO = pitch;
        for (int i = 0; i < 3; i++) { litO[i] = lit[i]; lit[i] = Mth.approach(lit[i], charges() > i ? 1 : 0, 0.12F); }
        boolean swims = swimming(), climbs = entityData.get(CLIMBING);
        swim = Mth.approach(swim, swims ? 1 : 0, 0.1F); climb = Mth.approach(climb, climbs ? 1 : 0, 0.16F);
        double flat = Math.hypot(getX() - xo, getZ() - zo), rise = getY() - yo; float moved = (float) (swims ? Math.hypot(flat, rise) : flat);
        if (moved > 3 || !swims && !onGround() && !isInWater()) moved = 0;
        pitch = Mth.lerp(0.18F, pitch, swims && moved > 0.03F ? Mth.clamp((float) (Mth.atan2(rise, flat) * Mth.RAD_TO_DEG), -40, 40) : 0);
        pace = Mth.approach(pace, Math.min(1, moved / (swims ? 0.12F : 0.05F)), 0.14F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.135F : 0.16F) ? 1 : 0, 0.14F);
        float before = stride;
        stride += swims ? Math.max(moved / PATHS.stride("swim"), 0.02F) : moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (!swims && onGround() && pace > 0.5F && (int) (before * 2) != (int) (stride * 2)) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.FROG_STEP, SoundSource.HOSTILE, 0.6F + 0.3F * gait, 0.55F, false);
    }
    /** The steps are heard when its feet come down (see clientTick). */
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }

    /** At home in the water, so a spawner may make one there. */
    @Override public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) { return level.isUnobstructed(this); }
    public static boolean canSpawn(EntityType<BogarasEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        if (random.nextInt(RARITY) != 0) return false;   // a whole river is room for it, and hardly any other monster wants it
        boolean water = false;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) if (level.getFluidState(near).is(FluidTags.WATER)) { water = true; break; }
        return water && level.getBiome(pos).is(BIOMES) && Monster.isDarkEnoughToSpawn(level, pos, random) && !crowded(level, pos);
    }
    /** One in this many tries succeeds, and never with {@link #NEIGHBOURS} other within {@link #TERRITORY} blocks: it lives alone. */
    static final int RARITY = 6, NEIGHBOURS = 1, TERRITORY = 64;
    static boolean crowded(ServerLevelAccessor level, BlockPos pos) {
        return level.getEntitiesOfClass(BogarasEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(TERRITORY), BogarasEntity::isAlive).size() >= NEIGHBOURS;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Charges", charges()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); if (tag.contains("Charges")) entityData.set(CHARGES, Math.min(MAX_CHARGES, tag.getInt("Charges")));
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.BOGARAS_GROWL.get(); }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.BOGARAS_GROWL.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.BOGARAS_ROAR.get(); }
    /** Hurt: the growl, cut short and a little higher. */
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 1.2F + random.nextFloat() * 0.15F); }
    @Override protected float getSoundVolume() { return 1.3F; }
}
