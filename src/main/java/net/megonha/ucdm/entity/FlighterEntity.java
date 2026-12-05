package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Flighter: a winged hunter of plains and caves, of the same family as the Chupacabra. It flies over its prey in wide
 * circles and dives at it in fast swoops to strike it directly, climbing back up after every pass. A fifth of the
 * damage it deals heals it. Its wings leave fragments that brew levitation and slow falling.
 * <p>
 * Flying tires it out. Worn out and with nothing to hunt, it looks for a dark cave ceiling nearby and sleeps clinging
 * to it, belly to the rock and wings folded, until it is rested; hurting it, or walking right under it, wakes it up.
 * <p>
 * It also walks, on two short legs with its wings folded at its sides: now and then when idle, and whenever it is worn
 * out and has no ceiling to sleep under (or prey to fight). On the ground it bites, lunging with its snout, or
 * unfolds its wings and slams them forward at whatever is in front of it. Walking rests it, and rested it takes off
 * again, sooner if its prey flees out of reach or climbs where it cannot walk.
 */
public class FlighterEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "flighter_biomes"));
    public static final float LIFESTEAL = 0.2F;
    /** Ticks of flight before it is tired (a swoop costs three times as much). */
    public static final int STAMINA = 3600;
    static final int SWOOP_TICKS = 30, ROOST_SEARCH = 12;
    private static final EntityDataAccessor<Boolean> SWOOPING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROOSTING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WALKING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ground attacks: how long each lasts, the tick it lands on, and its entity events (bite, wing slam). */
    public static final int STRIKE_TICKS = 14, STRIKE_HIT = 7, MIN_WALK = 160;
    public static final byte BITE = 74, WING_SLAM = 75;
    /** The wing slam: how far in front it reaches and how hard it hits, against the bite's full damage. */
    public static final double SLAM_REACH = 2.6;
    public static final float SLAM_DAMAGE = 0.75F;
    private final MoveControl flyControl, walkControl;
    private int walkTicks, strikeCooldown, roostMisses;
    /** Client: 0..1 weight of the walking pose, and the ground attack being played (BITE or WING_SLAM) with its ticks left. */
    public float walkBlend, walkBlendO;
    public byte shownStrike;
    public int strikeTicks;
    private int swoopCooldown = 40, stamina, sleepTicks, roostSearchCooldown;
    @Nullable private BlockPos ceiling;
    private float orbitAngle;
    /** Set to dive at the next chance instead of waiting for the random moment. */
    boolean swoopNow;
    /** Client: 0..1 weights of the dive pose (wings swept back) and of hanging asleep from the ceiling. */
    public float diveBlend, diveBlendO, roostBlend, roostBlendO;

    public FlighterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        flyControl = new FlyControl(); walkControl = new MoveControl(this);
        moveControl = flyControl;
        setNoGravity(true);
        orbitAngle = random.nextFloat() * Mth.TWO_PI;
        stamina = random.nextInt(STAMINA);   // some come out already tired
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.FLYING_SPEED, 0.6).add(Attributes.FOLLOW_RANGE, 40);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SWOOPING, false); builder.define(ROOSTING, false); builder.define(WALKING, false);
    }
    public boolean swooping() { return entityData.get(SWOOPING); }
    public boolean roosting() { return entityData.get(ROOSTING); }
    public boolean tired() { return stamina <= 0; }
    public boolean walking() { return entityData.get(WALKING); }
    public int stamina() { return stamina; }
    public void setStamina(int stamina) { this.stamina = Mth.clamp(stamina, 0, STAMINA); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new SwoopGoal());
        goalSelector.addGoal(2, new CircleGoal());
        goalSelector.addGoal(3, new RoostGoal());
        goalSelector.addGoal(1, new GroundFightGoal());
        goalSelector.addGoal(5, new WanderGoal());
        goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override public boolean canUse() { return walking() && super.canUse(); }
            @Override public boolean canContinueToUse() { return walking() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.RandomLookAroundGoal(this) { @Override public boolean canUse() { return walking() && super.canUse(); } });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, false, false, MonsterUpdate::isPrey));
    }

    // --- flight: no gravity, no fall damage, moves straight where it wants ---
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) { }
    @Override public void travel(Vec3 input) {
        if (!isControlledByLocalInstance() || walking()) { super.travel(input); return; }   // on foot: walks like anyone
        if (roosting()) { setDeltaMovement(Vec3.ZERO); return; }   // clinging to the rock
        if (isInWater()) { moveRelative(0.02F, input); move(MoverType.SELF, getDeltaMovement()); setDeltaMovement(getDeltaMovement().scale(0.8)); return; }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(swooping() ? 0.96 : 0.9));
    }
    @Override public boolean onClimbable() { return false; }
    @Override public boolean isPushable() { return !roosting() && super.isPushable(); }

    /** Accelerates towards the wanted point, faster the farther it is, and faces where it flies. */
    class FlyControl extends MoveControl {
        FlyControl() { super(FlighterEntity.this); }
        @Override public void tick() {
            if (operation != Operation.MOVE_TO) return;
            Vec3 to = new Vec3(wantedX - getX(), wantedY - getY(), wantedZ - getZ());
            double distance = to.length();
            if (distance < 0.6) { operation = Operation.WAIT; setDeltaMovement(getDeltaMovement().scale(0.5)); return; }
            double speed = getAttributeValue(Attributes.FLYING_SPEED) * speedModifier * 0.09;
            setDeltaMovement(getDeltaMovement().add(to.scale(speed / distance)));
            Vec3 v = getDeltaMovement();
            setYRot(-(float) Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG); yBodyRot = getYRot();
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            diveBlendO = diveBlend; diveBlend = Mth.approach(diveBlend, swooping() ? 1 : 0, 0.15F);
            roostBlendO = roostBlend; roostBlend = Mth.approach(roostBlend, roosting() ? 1 : 0, 0.08F);
            walkBlendO = walkBlend; walkBlend = Mth.approach(walkBlend, walking() ? 1 : 0, 0.12F);
            if (strikeTicks > 0) strikeTicks--;
            if (swooping()) level().addParticle(ParticleTypes.CLOUD, getRandomX(0.6), getY(0.5), getRandomZ(0.6), 0, 0, 0);
            if (tickCount % 14 == 0 && !swooping() && roostBlend < 0.5F && walkBlend < 0.5F && !isSilent())
                level().playLocalSound(getX(), getY(), getZ(), SoundEvents.PHANTOM_FLAP, getSoundSource(), 0.6F, 0.7F + random.nextFloat() * 0.2F, false);
            if (roosting() && tickCount % 30 == 0)   // asleep: "Z"s drifting down from the head hanging under the rock
                level().addParticle(UCDM.SLEEP_Z.get(), getX() + (random.nextDouble() - 0.5) * 0.6, getY() + 0.1, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0.01, 0);
        }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (swoopCooldown > 0) swoopCooldown--;
        if (roostSearchCooldown > 0) roostSearchCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        if (walking()) { walkTicks++; stamina = Math.min(STAMINA, stamina + 1); if (wantsToFly()) takeOff(); return; }
        if (wantsToLand()) { land(); return; }
        if (!roosting()) { stamina = Math.max(0, stamina - (swooping() ? 3 : 1)); return; }
        stamina = Math.min(STAMINA, stamina + 2);
        if (--sleepTicks <= 0 || ceiling == null || !roostable(ceiling)) { wakeUp(); return; }
        Player near = level().getNearestPlayer(this, 4);   // someone walking right under it, not sneaking
        if (near != null && !near.isShiftKeyDown() && !near.isCreative() && !near.isSpectator()) wakeUp();
    }

    // --- sleeping on cave ceilings ---
    /** A solid rock ceiling in the dark with room to hang under it: no sky, no leaves, little sky light. */
    boolean roostable(BlockPos ceiling) {
        Level level = level();
        BlockState rock = level.getBlockState(ceiling);
        if (!rock.isFaceSturdy(level, ceiling, Direction.DOWN) || rock.is(BlockTags.LEAVES)) return false;
        int room = Mth.ceil(getBbHeight());
        for (int i = 1; i <= room; i++) if (!level.getBlockState(ceiling.below(i)).getCollisionShape(level, ceiling.below(i)).isEmpty()) return false;
        BlockPos under = ceiling.below();
        return !level.canSeeSky(under) && level.getBrightness(LightLayer.SKY, under) <= 7 && level.getFluidState(under).isEmpty();
    }
    /** The nearest dark ceiling around, looking a few blocks up from points close by. */
    @Nullable BlockPos findCeiling() {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) {
            BlockPos column = i == 0 ? blockPosition()   // straight up first
                    : blockPosition().offset(random.nextInt(2 * ROOST_SEARCH + 1) - ROOST_SEARCH, random.nextInt(9) - 4, random.nextInt(2 * ROOST_SEARCH + 1) - ROOST_SEARCH);
            if (!level().getBlockState(column).getCollisionShape(level(), column).isEmpty()) continue;
            for (int up = 1; up <= 10; up++) {
                BlockPos pos = column.above(up);
                if (level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) continue;
                double distance = pos.distSqr(blockPosition());
                if (distance < bestDistance && roostable(pos)) { best = pos; bestDistance = distance; }
                break;
            }
        }
        return best;
    }
    /** Where it hangs under {@code ceiling}: the top of its body against the rock. */
    Vec3 hangingSpot(BlockPos ceiling) { return new Vec3(ceiling.getX() + 0.5, ceiling.getY() - getBbHeight(), ceiling.getZ() + 0.5); }
    /** Clings to the rock under {@code ceiling} and falls asleep. */
    public void roostAt(BlockPos ceiling) {
        this.ceiling = ceiling.immutable();
        Vec3 spot = hangingSpot(ceiling);
        setPos(spot.x, spot.y, spot.z);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop(); getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 0);
        setTarget(null);
        sleepTicks = 1200 + random.nextInt(2400);   // one to three minutes
        entityData.set(ROOSTING, true);
        playSound(SoundEvents.BAT_TAKEOFF, 0.6F, 0.6F);
    }
    /** Lets go of the ceiling and drops into flight. */
    public void wakeUp() {
        if (!roosting()) return;
        entityData.set(ROOSTING, false);
        ceiling = null;
        roostSearchCooldown = 200;
        setDeltaMovement(0, -0.25, 0);
        playSound(SoundEvents.PHANTOM_FLAP, 1, 0.6F);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) wakeUp();
        return hit;
    }
    /** Asleep, it does not notice anything (being hurt wakes it first). */
    @Override public void setTarget(@Nullable LivingEntity target) { super.setTarget(roosting() && !level().isClientSide ? null : target); }

    /** Tired with nothing to hunt: flies up to a dark ceiling close by and settles there. */
    class RoostGoal extends Goal {
        @Nullable private BlockPos goal;
        private int time;
        RoostGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (!tired() || roosting() || walking() || getTarget() != null || roostSearchCooldown > 0) return false;
            goal = findCeiling();
            if (goal == null) { roostSearchCooldown = 100; roostMisses++; }
            return goal != null;
        }
        @Override public boolean canContinueToUse() { return goal != null && !roosting() && getTarget() == null && time > 0 && roostable(goal); }
        @Override public void start() { time = 400; }
        @Override public void tick() {
            time--;
            Vec3 spot = hangingSpot(goal);
            if (position().distanceToSqr(spot) < 0.8 * 0.8) { roostAt(goal); return; }   // the fly control stops 0.6 short
            getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 0.7);
        }
        @Override public void stop() { if (!roosting()) roostSearchCooldown = 100; goal = null; }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stamina", stamina);
        tag.putBoolean("Walking", walking());
        if (roosting() && ceiling != null) { tag.put("Ceiling", NbtUtils.writeBlockPos(ceiling)); tag.putInt("Sleep", sleepTicks); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stamina = tag.getInt("Stamina");
        ceiling = NbtUtils.readBlockPos(tag, "Ceiling").orElse(null);
        sleepTicks = tag.getInt("Sleep");
        entityData.set(ROOSTING, ceiling != null);
        if (tag.getBoolean("Walking") && ceiling == null) { entityData.set(WALKING, true); setNoGravity(false); moveControl = walkControl; }
    }

    // --- on foot ---
    /** In flight: worn out with nowhere to sleep (or with prey to fight), or now and then when idle, over firm ground. */
    boolean wantsToLand() {
        if (roosting() || swooping() || isInWater() || !groundBelow()) return false;
        if (tired()) return getTarget() != null || roostMisses >= 3;   // prey to fight, or no ceiling found after a few looks
        return getTarget() == null && random.nextInt(900) == 0;
    }
    /** On foot: water, or rested after a while, and then idle by chance or with its prey out of reach on foot. */
    boolean wantsToFly() {
        if (isInWater()) return true;
        if (walkTicks < MIN_WALK || stamina < STAMINA / 3) return false;
        LivingEntity target = getTarget();
        if (target == null) return random.nextInt(400) == 0;
        return distanceTo(target) > 14 || target.getY() > getY() + 2.5 || getNavigation().isDone() && distanceTo(target) > 3;
    }
    /** Solid ground a few blocks under it. */
    private boolean groundBelow() {
        HitResult hit = level().clip(new ClipContext(position(), position().subtract(0, 8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getType() == HitResult.Type.BLOCK && level().getFluidState(BlockPos.containing(hit.getLocation()).below()).isEmpty()
                && level().getFluidState(BlockPos.containing(hit.getLocation())).isEmpty();
    }
    /** Folds its wings and drops to the ground, to go on foot. */
    public void land() {
        if (walking() || roosting()) return;
        entityData.set(WALKING, true); entityData.set(SWOOPING, false);
        setNoGravity(false); moveControl = walkControl; walkTicks = 0; roostMisses = 0;
        getNavigation().stop();
        playSound(SoundEvents.PHANTOM_FLAP, 0.8F, 0.5F);
    }
    /** Spreads its wings and leaps into the air. */
    public void takeOff() {
        if (!walking()) return;
        entityData.set(WALKING, false);
        setNoGravity(true); moveControl = flyControl;
        getNavigation().stop();
        setDeltaMovement(getDeltaMovement().add(0, 0.6, 0));
        moveControl.setWantedPosition(getX(), getY() + 4, getZ(), 1);
        playSound(SoundEvents.PHANTOM_FLAP, 1.2F, 0.7F);
    }
    /** Starts a ground attack: the bite or the wing slam, seen by everyone around. */
    public void strike(byte kind) {
        strikeKind = kind; strikeTimer = STRIKE_TICKS; strikeCooldown = 22;
        level().broadcastEntityEvent(this, kind);
        playSound(kind == BITE ? SoundEvents.PHANTOM_BITE : SoundEvents.PHANTOM_SWOOP, 1, kind == BITE ? 0.6F : 1.3F);
    }
    private byte strikeKind;
    private int strikeTimer;
    /** The wing slam lands on everything in front of it within reach, never on another Flighter. */
    public int slam() {
        Vec3 front = position().add(Vec3.directionFromRotation(0, getYRot()).scale(getBbWidth() / 2 + 0.6));
        int hits = 0;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(front, front).inflate(SLAM_REACH / 2 + 0.4, 1.2, SLAM_REACH / 2 + 0.4).move(0, 0.6, 0),
                e -> e != this && e.isAlive() && !(e instanceof FlighterEntity) && !e.isSpectator() && !(e instanceof Player p && p.isCreative()))) {
            if (victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * SLAM_DAMAGE)) {
                victim.knockback(0.8, getX() - victim.getX(), getZ() - victim.getZ());
                hits++;
            }
        }
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, getY(0.5), front.z, 1, 0, 0, 0, 0);
        return hits;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == BITE || id == WING_SLAM) { shownStrike = id; strikeTicks = STRIKE_TICKS; }
        else super.handleEntityEvent(id);
    }
    /** Client: how far into the ground attack it is, 0..1 (0 when not attacking). */
    public float strikeProgress(float partial) { return strikeTicks <= 0 ? 0 : Mth.clamp((STRIKE_TICKS - strikeTicks + partial) / STRIKE_TICKS, 0, 1); }

    /** On foot with prey: runs at it and bites, or slams its wings when it has more than one foe close, or by chance. */
    class GroundFightGoal extends Goal {
        GroundFightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return walking() && getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (strikeTimer > 0) {
                getNavigation().stop();
                setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90, 20)); yBodyRot = getYRot();
                if (--strikeTimer == STRIKE_TICKS - STRIKE_HIT) {
                    if (strikeKind == WING_SLAM) slam();
                    else if (distanceToSqr(target) <= reach(target)) doHurtTarget(target);
                }
                return;
            }
            if (tickCount % 5 == 0) getNavigation().moveTo(target, 1.15);
            if (strikeCooldown <= 0 && distanceToSqr(target) <= reach(target)) {
                int around = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_REACH), e -> e != FlighterEntity.this && e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == FlighterEntity.this).size();
                strike(around > 0 || random.nextInt(3) == 0 ? WING_SLAM : BITE);
            }
        }
        private double reach(LivingEntity target) { double r = getBbWidth() / 2 + target.getBbWidth() / 2 + 1.1; return r * r; }
    }

    /** The life it drinks shows as a red trail from the victim. */
    void drink(LivingEntity victim, float damage) {
        heal(damage * LIFESTEAL);
        if (level() instanceof ServerLevel server) {
            Vec3 from = victim.position().add(0, victim.getBbHeight() * 0.6, 0), to = position().add(0, getBbHeight() * 0.5, 0);
            for (int i = 0; i <= 8; i++) {
                Vec3 p = from.lerp(to, i / 8.0);
                server.sendParticles(new DustParticleOptions(new Vector3f(0.7F, 0.05F, 0.1F), 1), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    /** A point near {@code at} that is not inside a block, with the ceiling taken into account in caves. */
    private Vec3 clearAbove(Vec3 at, double height) {
        Vec3 high = at.add(0, height, 0);
        HitResult hit = level().clip(new ClipContext(at, high, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? high : hit.getLocation().subtract(0, getBbHeight() + 0.3, 0);
    }

    /** Circles high over its prey, waiting for the moment to dive. */
    class CircleGoal extends Goal {
        CircleGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && !swooping() && !walking(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            orbitAngle += 0.06F;
            Vec3 center = target.position();
            Vec3 point = clearAbove(center.add(Math.cos(orbitAngle) * 7, 0, Math.sin(orbitAngle) * 7), 6);
            getMoveControl().setWantedPosition(point.x, Math.max(point.y, center.y + 1.5), point.z, 1.2);
            getLookControl().setLookAt(target, 30, 30);
        }
    }

    /** Dives straight at the prey, strikes it on contact and climbs away. */
    class SwoopGoal extends Goal {
        private int time;
        SwoopGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && !walking() && swoopCooldown <= 0 && getY() > target.getY() + 1.5 && distanceTo(target) < 24
                    && hasLineOfSight(target) && (swoopNow || random.nextInt(20) == 0);
        }
        @Override public boolean canContinueToUse() { return time > 0 && getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            time = SWOOP_TICKS; swoopNow = false;
            entityData.set(SWOOPING, true);
            playSound(SoundEvents.PHANTOM_SWOOP, 1.6F, 0.8F);
        }
        @Override public void stop() {
            entityData.set(SWOOPING, false);
            swoopCooldown = 50 + random.nextInt(50);
            setDeltaMovement(getDeltaMovement().add(0, 0.6, 0));   // pull up
        }
        @Override public void tick() {
            time--;
            // The prey can die (or be dropped) between the goal's checks: the dive then simply ends and it pulls up.
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { time = 0; return; }
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position());
            if (to.lengthSqr() < 1.0E-4) return;
            setDeltaMovement(to.normalize().scale(1.05));
            setYRot(-(float) Mth.atan2(to.x, to.z) * Mth.RAD_TO_DEG); yBodyRot = getYRot();
            getLookControl().setLookAt(target, 60, 60);
            if (getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
                swing(InteractionHand.MAIN_HAND);
                doHurtTarget(target);
                time = 0;
            }
        }
    }

    /** Idle: drifts from one point in the air to another, a few blocks over the ground. */
    class WanderGoal extends Goal {
        WanderGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() == null && !roosting() && !walking() && !getMoveControl().hasWanted() && random.nextInt(10) == 0; }
        @Override public boolean canContinueToUse() { return false; }
        @Override public void start() {
            Vec3 point = position().add(random.nextInt(21) - 10, 0, random.nextInt(21) - 10);
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(point.x), Mth.floor(point.z));
            double y = Math.min(getY() + random.nextInt(7) - 3, ground + 3 + random.nextInt(5));
            if (y < level().getMinBuildHeight() + 2) y = getY();
            Vec3 at = clearAbove(new Vec3(point.x, Math.max(getY() - 3, Math.min(y, getY() + 3)), point.z), 0.01);
            getMoveControl().setWantedPosition(at.x, at.y, at.z, 0.6);
        }
    }

    /** Plains at night, or any cave dark enough. */
    public static boolean canSpawn(EntityType<FlighterEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        boolean cave = pos.getY() < level.getSeaLevel() - 10 && !level.canSeeSky(pos);
        return cave || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES);
    }

    @Override protected SoundEvent getAmbientSound() { return roosting() ? (random.nextInt(4) == 0 ? SoundEvents.BAT_AMBIENT : null) : SoundEvents.BAT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PHANTOM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PHANTOM_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.55F; }
}
