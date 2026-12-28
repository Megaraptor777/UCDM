package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Flighter: a winged hunter of plains and caves, of the same family as the Chupacabra, with the animations of its own model
 * (Recursos/flighter). It circles its prey from above; to strike it stops in the air, opens its mouth, throws its wings back and dives in a
 * straight line that no longer follows anyone: who steps aside is missed. It sinks its fangs and climbs away. A fifth of the damage it
 * deals heals it. Its wings leave fragments that brew levitation and slow falling.
 * <p>
 * Flying tires it out. Worn out and with nothing to hunt, it looks for a dark cave ceiling nearby and sleeps hanging from it by its feet,
 * upside down and wrapped in its wings, until it is rested; hurting it, or walking right under it, wakes it up.
 * <p>
 * It also walks, as bats do, on its feet and the wrists of its wings: now and then when idle, whenever it is worn out and has no ceiling
 * to sleep under (or prey to fight), and to fight under a ceiling too low to dive from. On the ground it bites, or rears up and claps its
 * wings shut on whatever is in front of it. Walking rests it, and rested it takes off again, sooner if its prey flees out of reach.
 */
public class FlighterEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "flighter_biomes"));
    public static final float LIFESTEAL = 0.2F;
    /** Ticks of flight before it is tired (a dive costs three times as much). */
    public static final int STAMINA = 3600;
    /** Ticks. The dive: it stops and opens its mouth, for how long; how long before the end its line is locked; the most it dives; how long it pulls up. */
    public static final int AIM_TICKS = 14, AIM_LOCK = 4, SWOOP_TICKS = 30, PULL_TICKS = 12;
    public static final double DIVE_SPEED = 1.1;
    /** Ticks. The bite on foot: the fangs sink, it is over. The wing slam: the wings shut, it is over. */
    public static final int BITE_HIT = 9, BITE_TICKS = 24, SLAM_HIT = 12, SLAM_TICKS = 26;
    /** Ticks: how long it crouches before it leaps into the air, and how long it lies dead on the ground. */
    public static final int LEAP = 8, DEAD_TICKS = 42;
    static final int ROOST_SEARCH = 12, MIN_WALK = 160;
    /** Free blocks above its prey for it to fight from the air; with fewer, it fights on foot. */
    static final int HEADROOM = 5;
    public static final byte BITE = 74, WING_SLAM = 75, CALL_EVENT = 76, SNAP_EVENT = 77;
    /** The wing slam: how far in front it reaches and how hard it hits, against the bite's full damage. */
    public static final double SLAM_REACH = 2.6;
    public static final float SLAM_DAMAGE = 0.75F;
    /** Blocks. In the air its model is drawn that far under its feet, so that its trunk is in its hitbox, and it pitches about the second; asleep, its feet hold on to the top of a hitbox that tall. */
    public static final float AIR_DROP = 0.55F, AXIS = 0.69F, HANGS = 2.4F, ROOST_DROP = 3.27F - HANGS;
    /** Where the fangs sink when it bites on foot, from its feet: the lowest and the highest, up and ahead. */
    private static final double[] LOW = {0.53, 1.75}, HIGH = {1.51, 1.93};
    private static final EntityDimensions HANGING = EntityDimensions.scalable(1.2F, HANGS).withEyeHeight(0.4F);
    private static final ModelPaths PATHS = new ModelPaths("flighter");
    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SWOOPING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROOSTING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WALKING = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.BOOLEAN);
    /** How steep it dives, in degrees, nose down; and how high it bites on foot, 0 to 1. */
    private static final EntityDataAccessor<Float> DIVE_PITCH = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BITE_HEIGHT = SynchedEntityData.defineId(FlighterEntity.class, EntityDataSerializers.FLOAT);

    private static final String[] PART_AT = {"cabeca", "pescoco", "barriga", "cauda"};
    private final BodyPart[] parts = {new BodyPart(this, 0.85F, 0.8F), new BodyPart(this, 0.65F, 0.7F), new BodyPart(this, 0.85F, 0.8F), new BodyPart(this, 0.65F, 0.5F)};

    private final MoveControl flyControl, walkControl;
    private int walkTicks, strikeCooldown, roostMisses, leap;
    private int swoopCooldown = 40, stamina, sleepTicks, roostSearchCooldown;
    /** It landed because its prey is under a low ceiling. */
    private boolean underRoof;
    @Nullable private BlockPos ceiling;
    private float orbitAngle, orbitSide = 1;
    /** Set to dive at the next chance instead of waiting for the random moment. */
    boolean swoopNow;
    private byte strikeKind;
    private int strikeTimer = -1;
    /** Whose blood is still rising to its mouth, and for how many ticks. */
    @Nullable private LivingEntity drained;
    private int drainTicks;
    /** The tick of its death at which it hit the ground; -1 while it falls. */
    private int hitAt = -1;

    public FlighterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
        flyControl = new FlyControl(); walkControl = new MoveControl(this);
        moveControl = flyControl;
        setNoGravity(true);
        orbitAngle = random.nextFloat() * Mth.TWO_PI;
        stamina = random.nextInt(STAMINA);   // some come out already tired
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.FLYING_SPEED, 0.6).add(Attributes.FOLLOW_RANGE, 40);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIMING, false).define(SWOOPING, false).define(ROOSTING, false).define(WALKING, false).define(DIVE_PITCH, 0F).define(BITE_HEIGHT, 0F);
    }
    /** Still in the air, its mouth open, about to dive; and diving. */
    public boolean aiming() { return entityData.get(AIMING); }
    public boolean swooping() { return entityData.get(SWOOPING); }
    public boolean roosting() { return entityData.get(ROOSTING); }
    public boolean tired() { return stamina <= 0; }
    public boolean walking() { return entityData.get(WALKING); }
    public int stamina() { return stamina; }
    public void setStamina(int stamina) { this.stamina = Mth.clamp(stamina, 0, STAMINA); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) { return roosting() ? HANGING : super.getDefaultDimensions(pose); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new SwoopGoal());
        goalSelector.addGoal(1, new GroundFightGoal());
        goalSelector.addGoal(2, new CircleGoal());
        goalSelector.addGoal(3, new RoostGoal());
        goalSelector.addGoal(5, new WanderGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5) {
            @Override public boolean canUse() { return walking() && super.canUse(); }
            @Override public boolean canContinueToUse() { return walking() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(7, new RandomLookAroundGoal(this) { @Override public boolean canUse() { return walking() && super.canUse(); } });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, false, false, MonsterUpdate::isPrey));
    }

    // --- flight: no gravity, no fall damage, moves straight where it wants ---
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) { super.travel(input); return; }
        if (isDeadOrDying()) { super.travel(Vec3.ZERO); return; }   // it drops like a stone
        if (walking()) {   // on foot it walks like anyone, and it comes down slowly, on its wings
            Vec3 v = getDeltaMovement();
            if (!onGround() && v.y < -0.34) setDeltaMovement(v.x, -0.34, v.z);
            super.travel(input); return;
        }
        if (roosting() || leap > 0) { setDeltaMovement(Vec3.ZERO); return; }   // hanging from the rock, or crouching to leap
        if (isInWater()) { moveRelative(0.02F, input); move(MoverType.SELF, getDeltaMovement()); setDeltaMovement(getDeltaMovement().scale(0.8)); return; }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(swooping() ? 0.96 : 0.9));
    }
    @Override public boolean onClimbable() { return false; }
    @Override public boolean isPushable() { return !roosting() && !swooping() && super.isPushable(); }

    /** Accelerates towards the wanted point and turns, banking, to where it flies; brushing a wall, it goes over it. */
    class FlyControl extends MoveControl {
        FlyControl() { super(FlighterEntity.this); }
        @Override public void tick() {
            if (operation != Operation.MOVE_TO) return;
            Vec3 to = new Vec3(wantedX - getX(), wantedY - getY(), wantedZ - getZ());
            double distance = to.length();
            if (distance < 0.6) { operation = Operation.WAIT; setDeltaMovement(getDeltaMovement().scale(0.5)); return; }
            double speed = getAttributeValue(Attributes.FLYING_SPEED) * speedModifier * 0.09;
            setDeltaMovement(getDeltaMovement().add(to.scale(speed / distance)).add(0, horizontalCollision && !verticalCollision ? 0.05 : 0, 0));
            Vec3 v = getDeltaMovement();
            if (v.horizontalDistanceSqr() > 1.0E-3) face(v, 11);
        }
    }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    private void face(Vec3 to, float most) { setYRot(Mth.approachDegrees(getYRot(), yaw(to), most)); yBodyRot = getYRot(); }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (swoopCooldown > 0) swoopCooldown--;
        if (roostSearchCooldown > 0) roostSearchCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        if (leap > 0 && --leap == 0) { setDeltaMovement(getDeltaMovement().x, 0.62, getDeltaMovement().z); moveControl.setWantedPosition(getX(), getY() + 4, getZ(), 1); playSound(UCDM.FLIGHTER_DIVE.get(), 0.9F, pitch() * 1.1F); }
        if (walking()) { walkTicks++; stamina = Math.min(STAMINA, stamina + 1); if (strikeTimer < 0 && wantsToFly()) takeOff(); return; }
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
        int room = Mth.ceil(3.6 * size());   // from its claws to the tips of its ears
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
    /** Where it hangs under {@code ceiling}: its feet, at the top of its hitbox, against the rock; by a wall, as far off it as its body needs, or it would push at the wall and never arrive. */
    Vec3 hangingSpot(BlockPos ceiling) {
        Vec3 middle = new Vec3(ceiling.getX() + 0.5, ceiling.getY() - HANGS * size(), ceiling.getZ() + 0.5);
        double half = getType().getWidth() * 0.5 * size() + 0.01, off = half - 0.5;
        if (off <= 0) return middle;
        AABB body = new AABB(middle, middle.add(0, HANGS * size() - 0.05, 0)).inflate(half - 0.005, 0, half - 0.005);
        for (int moved = 0; moved <= 2; moved++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (Math.abs(x) + Math.abs(z) == moved && level().noCollision(this, body.move(x * off, 0, z * off))) return middle.add(x * off, 0, z * off);
        return middle;
    }
    /** Grips the rock under {@code ceiling}, lets its body swing down and falls asleep. */
    public void roostAt(BlockPos ceiling) {
        this.ceiling = ceiling.immutable();
        Vec3 spot = hangingSpot(ceiling);
        entityData.set(ROOSTING, true);
        setPos(spot.x, spot.y, spot.z);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop(); getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 0);
        setTarget(null);
        sleepTicks = 1200 + random.nextInt(2400);   // one to three minutes
        playSound(UCDM.FLIGHTER_STEP.get(), 1, pitch() * 0.8F);
    }
    /** Lets go of the ceiling and drops into flight. */
    public void wakeUp() {
        if (!roosting()) return;
        entityData.set(ROOSTING, false);
        ceiling = null;
        roostSearchCooldown = 200;
        setPos(getX(), getY() + (HANGS - getType().getHeight()) * 0.5 * size(), getZ());   // about its middle
        setDeltaMovement(0, -0.25, 0);
        call(1.3F);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) wakeUp();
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
    /** In flight: worn out with nowhere to sleep (or with prey to fight), with its prey under a low ceiling, or now and then when idle, over firm ground. */
    boolean wantsToLand() {
        if (roosting() || aiming() || swooping() || leap > 0 || isInWater()) return false;
        LivingEntity target = getTarget();
        boolean low = target != null && tickCount % 10 == 0 && cramped(target);
        if (!(low || (tired() ? target != null || roostMisses >= 3 : target == null && random.nextInt(900) == 0)) || !groundBelow()) return false;
        underRoof = low;
        return true;
    }
    /** On foot: water, or rested after a while, and then idle by chance or with its prey out of reach on foot, or out in the open again. */
    boolean wantsToFly() {
        if (isInWater()) return true;
        if (walkTicks < (underRoof ? 40 : MIN_WALK) || stamina < STAMINA / 3) return false;
        LivingEntity target = getTarget();
        if (target == null) return random.nextInt(400) == 0;
        if (tickCount % 10 != 0 || cramped(target)) return false;
        return underRoof || distanceTo(target) > 14 || target.getY() > getY() + 2.5 || getNavigation().isDone() && distanceTo(target) > 3.5;
    }
    /** Whether there is a ceiling so low over that prey, or over itself, that it cannot dive. */
    boolean cramped(LivingEntity prey) { return roof(prey.position()) < HEADROOM || roof(position()) < 2.5; }
    /** Free blocks above that point, up to {@link #HEADROOM}. */
    private double roof(Vec3 at) {
        Vec3 from = at.add(0, 0.5, 0);
        HitResult hit = level().clip(new ClipContext(from, from.add(0, HEADROOM, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? HEADROOM : hit.getLocation().y - at.y;
    }
    /** Solid ground a few blocks under it. */
    private boolean groundBelow() {
        HitResult hit = level().clip(new ClipContext(position().add(0, 0.2, 0), position().subtract(0, 10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getType() == HitResult.Type.BLOCK && level().getFluidState(BlockPos.containing(hit.getLocation()).below()).isEmpty()
                && level().getFluidState(BlockPos.containing(hit.getLocation())).isEmpty();
    }
    /** Comes down on its wings, to go on foot. */
    public void land() {
        if (walking() || roosting()) return;
        entityData.set(WALKING, true); entityData.set(SWOOPING, false); entityData.set(AIMING, false);
        setNoGravity(false); moveControl = walkControl; walkTicks = 0; roostMisses = 0; leap = 0;
        getNavigation().stop();
    }
    /** Crouches on its wrists, and leaps into the air. */
    public void takeOff() {
        if (!walking()) return;
        entityData.set(WALKING, false);
        setNoGravity(true); moveControl = flyControl; underRoof = false; strikeTimer = -1;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO); moveControl.setWantedPosition(getX(), getY() + 4, getZ(), 1);
        leap = isInWater() ? 1 : LEAP;
    }
    /** Starts a ground attack: the bite or the wing slam, seen by everyone around. */
    public void strike(byte kind) {
        strikeKind = kind; strikeTimer = 0;
        aimBite();
        level().broadcastEntityEvent(this, kind);
        playSound(UCDM.FLIGHTER_OPEN.get(), 1, pitch() * (kind == BITE ? 1.05F : 0.95F));
    }
    /** Ticks into its attack on foot; -1 when there is none. */
    int strikeTick() { return strikeTimer; }
    private boolean spared(LivingEntity e) { return e == this || e instanceof FlighterEntity && e != getTarget() || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    private void aimBite() {
        LivingEntity target = getTarget();
        if (target != null) entityData.set(BITE_HEIGHT, (float) Mth.clamp((target.getBoundingBox().getCenter().y - getY() - LOW[0] * size()) / ((HIGH[0] - LOW[0]) * size()), 0, 1));
    }
    /** Where its fangs sink, biting on foot. */
    private Vec3 fangs() {
        float high = entityData.get(BITE_HEIGHT);
        return position().add(BodyPart.offset(yBodyRot, 0, Mth.lerp(high, LOW[0], HIGH[0]) * size(), Mth.lerp(high, LOW[1], HIGH[1]) * size()));
    }
    /** The fangs sink into whoever is nearest to them: its prey, if they reach it. */
    boolean sink() {
        Vec3 at = fangs(); double reach = 0.85 * Math.max(0.6, size()); LivingEntity best = null;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach), e -> e.isAlive() && !spared(e) && e.getBoundingBox().distanceToSqr(at) <= reach * reach && !Breath.walled(this, position().add(0, 0.8 * size(), 0), e)))
            if (best == null || e == getTarget() || best != getTarget() && distanceToSqr(e) < distanceToSqr(best)) best = e;
        playSound(UCDM.FLIGHTER_BITE.get(), 1.1F, pitch());
        return best != null && doHurtTarget(best);
    }
    /** The wing slam lands on everything in front of it within reach, never on another Flighter. */
    public int slam() {
        Vec3 front = position().add(Vec3.directionFromRotation(0, getYRot()).scale((getBbWidth() / 2 + 0.7) * size()));
        double near = (SLAM_REACH / 2 + 0.4) * Math.max(0.5, size());
        int hits = 0;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(front, front).inflate(near, 1.3 * size(), near).move(0, 0.8 * size(), 0),
                e -> e != this && e.isAlive() && !(e instanceof FlighterEntity) && !e.isSpectator() && !(e instanceof Player p && p.isCreative()))) {
            if (victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * SLAM_DAMAGE)) {
                victim.knockback(0.8, getX() - victim.getX(), getZ() - victim.getZ());
                hits++;
            }
        }
        playSound(UCDM.FLIGHTER_SLAM.get(), 1.4F, pitch());
        if (level() instanceof ServerLevel server) {   // the gust of the wings shutting
            server.sendParticles(ParticleTypes.POOF, front.x, getY() + 0.7 * size(), front.z, 8, 0.4, 0.3, 0.4, 0.08);
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, getY() + 0.9 * size(), front.z, 1, 0, 0, 0, 0);
        }
        return hits;
    }

    /** On foot with prey: stays on it, biting as it goes, or claps its wings when it has more than one foe close, is too close to bite, or by chance. */
    class GroundFightGoal extends Goal {
        GroundFightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return walking() && (strikeTimer >= 0 || getTarget() != null && getTarget().isAlive()); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { setAggressive(true); }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); strikeTimer = -1; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target != null && !target.isAlive()) target = null;
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            double far = target == null ? 0 : target.position().subtract(position()).horizontalDistance() - target.getBbWidth() / 2;
            if (strikeTimer >= 0) {
                boolean slams = strikeKind == WING_SLAM; int hit = slams ? SLAM_HIT : BITE_HIT;
                if (target != null && strikeTimer < hit - 2) {
                    aimBite(); face(target.position().subtract(position()), 14);
                    if (far > (slams ? 1.4 : 1.8) * size()) close(target, 0.75); else halt();
                } else halt();
                if (++strikeTimer == hit) { if (slams) slam(); else sink(); }
                if (strikeTimer >= (slams ? SLAM_TICKS : BITE_TICKS)) { strikeTimer = -1; strikeCooldown = 6; }
                return;
            }
            if (target == null) return;
            if (far > 1.5 * size()) close(target, 1.15); else { halt(); face(target.position().subtract(position()), 14); }
            double up = target.getY() - getY();
            if (strikeCooldown > 0 || !onGround() || far > 2.4 * size() || up > 2.4 * size() || up < -1.6 * size() || Mth.degreesDifferenceAbs(yBodyRot, yaw(target.position().subtract(position()))) > 50 || !getSensing().hasLineOfSight(target)) return;
            int around = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(SLAM_REACH), m -> m != FlighterEntity.this && m.getTarget() == FlighterEntity.this).size();
            strike(far < 1.9 * size() && (around > 1 || far < 0.6 * size() || random.nextInt(3) == 0) ? WING_SLAM : BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(FlighterEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed);
            else getNavigation().setSpeedModifier(speed);
        }
        private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    }

    // --- the blood ---
    /** The life it drinks, a fifth of what it dealt; the blood rises to its mouth for a moment. */
    void drink(LivingEntity victim, float damage) {
        heal(damage * LIFESTEAL);
        if (!MonsterUpdate.hasBlood(victim)) return;
        drained = victim; drainTicks = 10;
        blood(12);
    }
    private void blood(int drops) {
        if (!(level() instanceof ServerLevel server) || drained == null) return;
        Vec3 from = drained.position().add(0, drained.getBbHeight() * 0.6, 0), to = onWorld(point("boca"));
        for (int i = 0; i < drops; i++) {
            Vec3 p = from.lerp(to, (i + random.nextDouble()) / drops);
            server.sendParticles(new DustParticleOptions(new Vector3f(0.7F, 0.03F, 0.06F), 0.9F), p.x, p.y, p.z, 1, 0.06, 0.06, 0.06, 0);
        }
    }

    // --- circling and diving ---
    /** A point near {@code at} that is not inside a block, with the ceiling taken into account in caves. */
    private Vec3 clearAbove(Vec3 at, double height) { return toward(at, at.add(0, height, 0), getBbHeight() + 0.4); }
    /** That point, or the last one before a wall on the way to it, that far from it. */
    private Vec3 toward(Vec3 from, Vec3 to, double margin) {
        HitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.MISS) return to;
        Vec3 way = hit.getLocation().subtract(from); double free = way.length();
        return free <= margin ? from : from.add(way.scale((free - margin) / free));
    }

    /** Circles high over its prey, inside whatever walls there are, waiting for the moment to dive. */
    class CircleGoal extends Goal {
        CircleGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && !swooping() && !walking(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            if (horizontalCollision && tickCount % 8 == 0) orbitSide = -orbitSide;   // the other way round
            orbitAngle += 0.06F * orbitSide;
            Vec3 center = clearAbove(target.position().add(0, target.getBbHeight() * 0.9, 0), 6), point = toward(center, center.add(Math.cos(orbitAngle) * 7, 0, Math.sin(orbitAngle) * 7), 1.6);
            getMoveControl().setWantedPosition(point.x, Math.max(point.y, target.getY() + 1.5), point.z, 1.2);
            getLookControl().setLookAt(target, 30, 30);
        }
    }

    /** It stops in the air and opens its mouth; then dives in the straight line it has locked, bites what is on it, and climbs away. */
    class SwoopGoal extends Goal {
        private int time, phase, shut;
        @Nullable private LivingEntity prey;
        private double left;
        private Vec3 way = Vec3.ZERO;
        SwoopGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && !walking() && !roosting() && leap == 0 && swoopCooldown <= 0 && getY() > target.getY() + 1.5 && distanceTo(target) < 24
                    && hasLineOfSight(target) && (swoopNow || random.nextInt(20) == 0);
        }
        @Override public boolean canContinueToUse() { return phase < 3 && !walking() && !roosting(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            time = 0; phase = 0; prey = null; swoopNow = false; way = Vec3.ZERO;
            lock();
            entityData.set(AIMING, true);
            playSound(UCDM.FLIGHTER_OPEN.get(), 1.8F, pitch());
        }
        @Override public void stop() {
            entityData.set(AIMING, false); entityData.set(SWOOPING, false);
            swoopCooldown = 50 + random.nextInt(50);
        }
        /** The line it will dive along: straight at the middle of its prey, where it is now. */
        private void lock() {
            LivingEntity target = getTarget();
            if (target == null) return;
            Vec3 to = target.getBoundingBox().getCenter().add(0, 0.15, 0).subtract(axis());
            if (to.lengthSqr() < 1.0E-4) return;
            way = to.normalize(); left = to.length();
            entityData.set(DIVE_PITCH, (float) (Math.asin(-way.y) * Mth.RAD_TO_DEG));
        }
        @Override public void tick() {
            LivingEntity target = getTarget();
            // The prey can die (or be dropped) between the goal's checks: the dive then simply ends and it pulls up.
            if (phase < 2 && (target == null || !target.isAlive())) pull();
            time++;
            if (phase == 0) {
                setDeltaMovement(getDeltaMovement().scale(0.72));
                if (time <= AIM_TICKS - AIM_LOCK) { face(target.position().subtract(position()), 25); getLookControl().setLookAt(target, 60, 60); lock(); }
                if (time < AIM_TICKS) return;
                if (way == Vec3.ZERO) { phase = 3; return; }
                phase = 1; time = 0;
                entityData.set(AIMING, false); entityData.set(SWOOPING, true);
                playSound(UCDM.FLIGHTER_DIVE.get(), 1.6F, pitch());
            }
            if (phase == 1) {
                setYRot(yaw(way)); yBodyRot = getYRot(); yHeadRot = getYRot();
                setDeltaMovement(way.scale(DIVE_SPEED)); left -= DIVE_SPEED;
                if (prey == null && (prey = caught(target)) != null) { level().broadcastEntityEvent(FlighterEntity.this, SNAP_EVENT); shut = time + 2; }   // its jaws take a moment to shut (and it is seen a moment late)
                if (prey != null) { if (time >= shut) { playSound(UCDM.FLIGHTER_BITE.get(), 1.4F, pitch()); if (prey.isAlive()) doHurtTarget(prey); pull(); } }
                else if (left < -1.2 || time >= SWOOP_TICKS || time > 2 && (horizontalCollision || verticalCollision)) pull();
            } else if (phase == 2) {   // past it, up it goes
                float up = Math.min(1, time / 5F);
                setDeltaMovement(way.x * DIVE_SPEED * (1 - 0.5 * up), Mth.lerp(up, way.y * 0.4, 0.62), way.z * DIVE_SPEED * (1 - 0.5 * up));
                if (time >= PULL_TICKS || verticalCollision && !onGround()) phase = 3;
            }
        }
        private void pull() { phase = 2; time = 0; entityData.set(AIMING, false); entityData.set(SWOOPING, false); }
        /** Whoever its open jaws run into in this tick: its prey, or a player that got in the way. */
        @Nullable private LivingEntity caught(@Nullable LivingEntity target) {
            Vec3 from = axis(), to = from.add(way.scale(2 * size())); double wide = 0.45 * Math.max(0.6, size());
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(wide + 0.3), e -> e.isAlive() && (e == target || e instanceof Player && !spared(e))))
                if (e.getBoundingBox().inflate(wide).clip(from, to).isPresent() || e.getBoundingBox().inflate(wide).contains(from)) return e;
            return null;
        }
    }
    /** The middle of its trunk in the air: it pitches and rolls about it. */
    private Vec3 axis() { return position().add(0, AXIS * size(), 0); }

    /** Idle: drifts from one point in the air to another, a few blocks over the ground; now and then it goes far and fast, and glides. */
    class WanderGoal extends Goal {
        WanderGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() == null && !roosting() && !walking() && leap == 0 && !getMoveControl().hasWanted() && random.nextInt(10) == 0; }
        @Override public boolean canContinueToUse() { return false; }
        @Override public void start() {
            boolean far = random.nextInt(2) == 0; int reach = far ? 22 : 10;
            Vec3 point = position().add(random.nextInt(2 * reach + 1) - reach, 0, random.nextInt(2 * reach + 1) - reach);
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(point.x), Mth.floor(point.z));
            double y = Math.min(getY() + random.nextInt(7) - 3, ground + 3 + random.nextInt(5));
            if (y < level().getMinBuildHeight() + 2) y = getY();
            Vec3 at = toward(axis(), new Vec3(point.x, Math.max(getY() - 3, Math.min(y, getY() + 3)), point.z), 1.8);
            getMoveControl().setWantedPosition(at.x, at.y, at.z, far ? 1.25 : 0.6);
        }
    }

    // --- where its body is ---
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (level().isClientSide) { if (!walking() || isAggressive()) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 20); else super.clientTick(); }   // in the air and in a fight, just as the server turned it
                else if (!walking() || isAggressive()) { yBodyRot = getYRot(); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 75); }
                else super.clientTick();
            }
        };
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (drainTicks > 0 && isAlive()) { if (drained == null || !drained.isAlive() || distanceTo(drained) > 6) drainTicks = 0; else if (--drainTicks % 2 == 0) { blood(3); if (drainTicks == 6 || drainTicks == 2) playSound(UCDM.FLIGHTER_DRINK.get(), 0.6F, pitch()); } }
        } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }
    private Vec3 onWorld(Vec3 at) { Vec3 to = at.scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** Where that point of its model is now, as it is drawn: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return hitAt >= 0 ? PATHS.at("dead", name, deathTime - hitAt) : PATHS.at("dying", name, tickCount).subtract(0, AIR_DROP, 0);
        if (roosting()) return PATHS.at("sleep", name, tickCount).subtract(0, ROOST_DROP, 0);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        if (walking()) {
            int struck = level().isClientSide ? shownStrike == WING_SLAM ? tickCount - strikeStarted : -1 : strikeKind == WING_SLAM ? strikeTimer : -1;
            if (struck >= 0 && struck < SLAM_TICKS) return PATHS.at("slam", name, struck);
            return PATHS.at(moved > 0.03 ? "run" : moved > 0.0025 ? "walk" : "stand", name, tickCount);
        }
        if (aiming()) return PATHS.at("aim", name, 14).subtract(0, AIR_DROP, 0);
        if (!swooping()) return PATHS.at(moved > 0.3 ? "fly" : "hover", name, tickCount).subtract(0, AIR_DROP, 0);
        Vec3 at = PATHS.at("dive", name, tickCount).subtract(0, AIR_DROP + AXIS, 0);
        float down = divePitch() * Mth.DEG_TO_RAD, sin = Mth.sin(down), cos = Mth.cos(down);
        return new Vec3(at.x, AXIS + at.y * cos - at.z * sin, at.z * cos + at.y * sin);
    }
    public float divePitch() { return entityData.get(DIVE_PITCH); }

    // --- client: what the renderer needs ---
    public int landedAt = -100, leftAt = -100, strikeStarted = -100, snapAt = -100, callStarted = -100, hurtStarted = -100, aimedAt = -100;
    public byte shownStrike;
    private boolean grounded;
    private int blink = 40, twitch = 60;
    private float foot, footO, roost, roostO, aim, aimO, dive, diveO, fast, fastO, glide, glideO, bank, bankO, climb, climbO, pace, paceO, gait, gaitO, stride, strideO, beat, beatO, ear, earO, high, highO;
    private boolean earSide;
    /** 0 in the air, 1 on its feet; hanging; about to dive; diving; 0 hovering, 1 in fast flight; beating its wings, or gliding. */
    public float foot(float partial) { return Mth.lerp(partial, footO, foot); }
    public float roost(float partial) { return Mth.lerp(partial, roostO, roost); }
    public float aim(float partial) { return Mth.lerp(partial, aimO, aim); }
    public float dive(float partial) { return Mth.lerp(partial, diveO, dive); }
    public float fast(float partial) { return Mth.lerp(partial, fastO, fast); }
    public float glide(float partial) { return Mth.lerp(partial, glideO, glide); }
    /** How much it leans into a turn, in degrees, to its right; and how much it points up. */
    public float bank(float partial) { return Mth.lerp(partial, bankO, bank); }
    public float climb(float partial) { return Mth.lerp(partial, climbO, climb); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How far along its step, and along the beat of its wings, it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float beat(float partial) { return Mth.lerp(partial, beatO, beat); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** How much an ear is turned back, listening: the left one if positive, the right one if negative. */
    public float ear(float partial) { return Mth.lerp(partial, earO, ear) * (earSide ? 1 : -1); }
    /** The ticks since it hit the ground, dead; negative while it falls. */
    public float lying(float partial) { return hitAt < 0 ? -1 : deathTime - hitAt + partial; }
    public boolean blinks() { return isDeadOrDying() ? lying(0) > 26 : roost > 0.6F || blink < 3 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ROOSTING.equals(key)) refreshDimensions();
        if (!level().isClientSide || tickCount < 3) return;
        if (WALKING.equals(key) && !walking()) leftAt = tickCount;
        if (AIMING.equals(key) && aiming()) aimedAt = tickCount;
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == BITE || id == WING_SLAM) { shownStrike = id; strikeStarted = tickCount; }
        else if (id == CALL_EVENT) callStarted = tickCount;
        else if (id == SNAP_EVENT) snapAt = tickCount;
        else super.handleEntityEvent(id);
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }

    private void clientTick() {
        footO = foot; roostO = roost; aimO = aim; diveO = dive; fastO = fast; glideO = glide; bankO = bank; climbO = climb; paceO = pace; gaitO = gait; strideO = stride; beatO = beat; earO = ear; highO = high;
        if (isDeadOrDying()) return;
        Vec3 v = new Vec3(getX() - xo, getY() - yo, getZ() - zo).scale(1 / size());
        double level = v.horizontalDistance();
        if (level > 3) { v = Vec3.ZERO; level = 0; }
        boolean walks = walking(), hangs = roosting(), first = tickCount < 3;
        if (!walks) grounded = false; else if (onGround() && !grounded) { grounded = true; if (!first) { landedAt = tickCount; dust(); } }
        foot = first ? walks ? 1 : 0 : Mth.approach(foot, walks && grounded ? 1 : 0, 0.25F);
        roost = first ? hangs ? 1 : 0 : Mth.approach(roost, hangs ? 1 : 0, 0.065F);
        aim = Mth.approach(aim, aiming() ? 1 : 0, 0.2F); dive = Mth.approach(dive, swooping() ? 1 : 0, swooping() ? 0.34F : 0.14F);
        boolean air = foot == 0 && !hangs;
        fast = Mth.approach(fast, air && !aiming() ? Mth.clamp((float) (level - 0.4) / 0.2F, 0, 1) : 0, 0.07F);
        glide = Mth.approach(glide, v.y < 0.03 && (tickCount + getId() * 7) / 34 % 3 != 0 ? 1 : 0, 0.1F);
        float turn = Mth.wrapDegrees(yBodyRot - yBodyRotO);
        bank += (air && dive < 0.5F ? Mth.clamp(turn * 5, -38, 38) : 0) * 0.14F - bank * 0.14F;
        climb += ((float) (air && dive < 0.5F ? Mth.clamp(Math.atan2(v.y, Math.max(level, 0.12)) * Mth.RAD_TO_DEG, -35, 40) : 0) - climb) * 0.15F;
        float before = beat;
        beat += (0.058F + (v.y > 0.05 ? 0.03F : 0) + 0.012F * fast) * (size() < 0.6F ? 1.6F : 1);
        if (foot < 0.5F && roost < 0.4F && !hangs && aim < 0.5F && dive < 0.5F && fast * glide < 0.5F && Mth.floor(before - 0.05F) != Mth.floor(beat - 0.05F) && !isSilent())   // as the wings come down
            level().playLocalSound(getX(), getY(), getZ(), UCDM.FLIGHTER_FLAP.get(), getSoundSource(), 0.55F, pitch() * (0.92F + random.nextFloat() * 0.16F), false);
        float moved = walks ? (float) level : 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.05F), 0.15F); gait = Mth.approach(gait, moved > 0.17F ? 1 : 0, 0.12F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(v) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        high = Mth.approach(high, entityData.get(BITE_HEIGHT), 0.2F);
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 40 + random.nextInt(90);
        if (--twitch < 0) { twitch = 30 + random.nextInt(90); earSide = random.nextBoolean(); }
        ear = Mth.approach(ear, twitch > 5 && twitch < 11 || twitch < 3 ? 1 : 0, 0.34F);
        if (swooping()) for (String wrist : new String[]{"mao_e", "mao_d"}) { Vec3 at = onWorld(point(wrist)); level().addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, 0, 0); }   // what its wings leave behind
        if (roost == 1 && tickCount % 40 == 0) { Vec3 at = onWorld(point("cabeca")); level().addParticle(UCDM.SLEEP_Z.get(), at.x + (random.nextDouble() - 0.5) * 0.5, at.y + 0.2, at.z + (random.nextDouble() - 0.5) * 0.5, 0, 0.01, 0); }
    }
    private void dust() {
        level().playLocalSound(getX(), getY(), getZ(), UCDM.FLIGHTER_FALL.get(), getSoundSource(), isDeadOrDying() ? 1.3F : 0.7F, pitch() * (isDeadOrDying() ? 0.85F : 1.1F), false);
        BlockState under = getBlockStateOn(); if (under.isAir()) return;
        for (int i = 0; i < 16; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.6 + random.nextDouble() * 0.8) * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.1, 0.08, Math.sin(a) * 0.1); }
    }

    // --- its death: it plummets, hits the ground, and only then lies still ---
    @Override public void die(DamageSource source) {
        super.die(source);
        if (level().isClientSide) return;
        entityData.set(ROOSTING, false); entityData.set(AIMING, false); entityData.set(SWOOPING, false);
        leap = 0; setNoGravity(false);
    }
    @Override protected void tickDeath() {
        deathTime++;
        if (hitAt < 0 && (onGround() && deathTime > 1 || isInWater() || isInLava() || deathTime > 100)) { hitAt = deathTime; if (level().isClientSide) dust(); }
        if (hitAt < 0 || deathTime - hitAt < DEAD_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** Plains at night, or any cave dark enough. */
    public static boolean canSpawn(EntityType<FlighterEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        boolean cave = pos.getY() < level.getSeaLevel() - 10 && !level.canSeeSky(pos);
        return cave || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES);
    }

    /** Just out of the egg (see {@link Hatchling}) its voice is higher. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    private void call(float volume) { playSound(UCDM.FLIGHTER_GROWL.get(), volume, pitch() * (0.95F + random.nextFloat() * 0.1F)); level().broadcastEntityEvent(this, CALL_EVENT); }
    /** A hoarse growl; asleep, now and then, it snores. */
    @Override public void playAmbientSound() {
        if (roosting()) { if (random.nextInt(2) == 0) playSound(UCDM.FLIGHTER_SNORE.get(), 0.5F, pitch()); }
        else if (!aiming() && !swooping() && strikeTimer < 0) call(1);
    }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected SoundEvent getAmbientSound() { return UCDM.FLIGHTER_GROWL.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.FLIGHTER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.FLIGHTER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.FLIGHTER_STEP.get(), 0.3F, pitch() * (0.95F + random.nextFloat() * 0.1F)); }
    @Override public float getVoicePitch() { return pitch() * (0.95F + random.nextFloat() * 0.1F); }
}
