package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Mogger: a little smiling imp of ice of the frozen biomes, with two wings on its back and a tail of ice for legs. It circles
 * its prey in the air and pelts it with snowballs that hurt and freeze (3 damage); one throw in five, it gathers ice above its
 * head for a second, the block growing between its raised hands, and hurls it (8 damage, freezing too). It backs off and up
 * from whoever gets close. Fragile (8 health), it is immune to freezing and slowness; dead, it freezes solid, falls and shatters.
 * Those of a den sleep in it by day, hugging their tails, and hunt around it by night; whoever harms the den or one of
 * them wakes them all.
 */
public class MoggerEntity extends Monster {
    public static final TagKey<Biome> BIOMES = IceLurkerEntity.BIOMES;
    public static final float SNOWBALL_DAMAGE = 3, ICE_DAMAGE = 8;
    public static final int NONE = 0, SNOW_R = 1, SNOW_L = 2, ICE = 3;
    /** Ticks: when the snowball leaves the hand, when the block of ice is whole, and when it flies. */
    public static final int SNOW_RELEASE = 8, ICE_READY = 20, ICE_RELEASE = 25;
    private static final int SNOW_TICKS = 18, ICE_TICKS = 38, SHATTER_TICKS = 12, FALL_AT_MOST = 50, STIFFEN = 12, LANDED_FOR = 4;
    public static final double CIRCLE = 8, TOO_CLOSE = 5, REACH = 16, HUNT = 24, GIVE_UP = 40;
    private static final double SNOW_SPEED = 1.5, SNOW_GRAVITY = 0.03, ICE_SPEED = 1, ICE_GRAVITY = 0.05, FULL_SPEED = 0.38;
    private static final String[] CLIPS = {null, "snow_r", "snow_l", "ice"};
    private static final ModelPaths PATHS = new ModelPaths("mogger");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MoggerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(MoggerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHATTERED = SynchedEntityData.defineId(MoggerEntity.class, EntityDataSerializers.BOOLEAN);

    private int actionTicks, shatterTicks, landed, sleepless;
    private boolean lookedForDen;
    @Nullable private BlockPos den, bed;

    public MoggerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 6;
        moveControl = new Wings();
        setNoGravity(true);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(ASLEEP, false).define(SHATTERED, false); }
    public int action() { return entityData.get(ACTION); }
    public boolean isAsleep() { return entityData.get(ASLEEP); }
    public boolean isShattered() { return entityData.get(SHATTERED); }

    @Override protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false); navigation.setCanFloat(true); navigation.setCanPassDoors(true);
        return navigation;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new CircleGoal());
        goalSelector.addGoal(2, new SleepGoal());
        goalSelector.addGoal(5, new RoamGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MoggerEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new HuntGoal<>(Player.class, 0, null));
        targetSelector.addGoal(3, new HuntGoal<>(AbstractVillager.class, 0, null));
        targetSelector.addGoal(4, new HuntGoal<>(Animal.class, 10, MonsterUpdate::isPrey));
    }

    // --- flight ---
    /** Steers its own velocity, so that it swings round in curves; it faces where it goes, or its prey while it throws. */
    class Wings extends MoveControl {
        Wings() { super(MoggerEntity.this); }
        @Override public void tick() {
            Vec3 speed = getDeltaMovement(), want = Vec3.ZERO;
            if (operation == Operation.MOVE_TO) {
                operation = Operation.WAIT;
                Vec3 way = new Vec3(wantedX, wantedY, wantedZ).subtract(position());
                double far = way.length();
                if (far > 0.05) want = way.scale(Math.min(FULL_SPEED * speedModifier * getAttributeValue(Attributes.FLYING_SPEED) / 0.45, far * 0.5) / far);
            }
            setDeltaMovement(speed.add(want.subtract(speed).scale(0.16)));
            LivingEntity prey = getTarget();
            if (action() != NONE && prey != null) turnTo(prey.getX() - getX(), prey.getZ() - getZ(), 24);
            else if (want.horizontalDistanceSqr() > 0.0016) turnTo(want.x, want.z, 14);
        }
        private void turnTo(double x, double z, float most) {
            if (x * x + z * z < 1e-4) return;
            setYRot(rotlerp(getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90, most));
            yBodyRot = getYRot();
        }
    }
    @Override public void travel(Vec3 input) {
        if (!isNoGravity() || !isControlledByLocalInstance()) { super.travel(input); return; }
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.98));
        calculateEntityAnimation(true);
    }
    private boolean clear(Vec3 to) {
        return level().clip(new ClipContext(getEyePosition(), to.add(0, getEyeHeight(), 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS
                && level().noCollision(this, getDimensions(getPose()).makeBoundingBox(to).deflate(0.05));
    }

    /** Circles its prey a little above it, now one way, now the other, and throws; whoever gets close makes it back off and climb. */
    class CircleGoal extends Goal {
        private double side = 1, wobble;
        private int ticks, blocked, sinceTurn, pathIn, throwIn = 20;
        CircleGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { side = random.nextBoolean() ? 1 : -1; wobble = random.nextDouble() * 6; blocked = 0; throwIn = Math.max(throwIn, 15); getNavigation().stop(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity prey = getTarget();
            if (prey == null) return;   // every other tick comes without asking whether it goes on
            ticks++; sinceTurn++;
            getLookControl().setLookAt(prey, 30, 40);
            boolean sees = getSensing().hasLineOfSight(prey);
            double far = distanceTo(prey);
            if (throwIn > 0) throwIn--;
            boolean throwing = action() != NONE;
            if (action() == ICE) { getNavigation().stop(); return; }   // the ice takes both hands and all its strength: it hovers in place
            if (!throwing && throwIn == 0 && sees && far <= REACH) {
                begin(random.nextInt(5) == 0 ? ICE : random.nextBoolean() ? SNOW_R : SNOW_L);
                throwIn = 25 + random.nextInt(16);
                return;
            }
            Vec3 from = position().subtract(prey.position());
            boolean close = far < TOO_CLOSE;
            double angle = Math.atan2(from.z, from.x) + side * (close ? 0.35 : 0.6), radius = close ? CIRCLE + 2 : CIRCLE + 1.4 * Math.sin(ticks * 0.043 + wobble);
            double up = prey.getBbHeight() * 0.5 + (close ? 4 : 2 + 1.3 * Math.sin(ticks * 0.061 + wobble));
            Vec3 to = prey.position().add(Math.cos(angle) * radius, up, Math.sin(angle) * radius);
            if (sees && clear(to)) blocked = Math.max(0, blocked - 2); else blocked++;
            if ((horizontalCollision || blocked > 6) && sinceTurn > 30) { side = -side; sinceTurn = 0; }
            if (blocked < 20) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(to.x, to.y, to.z, (close ? 1 : far > REACH ? 0.95 : 0.9) * (throwing ? 0.75 : 1));
            } else if (--pathIn <= 0) {   // something is in the way: the long way round
                pathIn = 15;
                getNavigation().moveTo(prey.getX(), prey.getY() + up, prey.getZ(), 0.85);
                if (sees && blocked > 60) blocked = 0;
            }
        }
    }
    /** Hunts by night; those of a den, near it, while those without one hunt whenever they are about. */
    class HuntGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        HuntGoal(Class<T> prey, int every, @Nullable Predicate<LivingEntity> which) { super(MoggerEntity.this, prey, every, true, false, which); }
        @Override public boolean canUse() { return !isAsleep() && !bedtime() && super.canUse(); }
    }
    class RoamGoal extends WaterAvoidingRandomFlyingGoal {
        RoamGoal() { super(MoggerEntity.this, 0.5); setInterval(50); }
        @Override public boolean canUse() { return !isAsleep() && super.canUse(); }
        @Nullable @Override protected Vec3 getPosition() {
            if (den == null) return super.getPosition();
            boolean inside = den.closerToCenterThan(position(), MoggerDenFeature.RADIUS + 2);
            if (!inside && den.closerToCenterThan(position(), HUNT)) return super.getPosition();
            double angle = random.nextDouble() * Mth.TWO_PI, away = MoggerDenFeature.RADIUS + 4 + random.nextInt(8);   // out of the den, or back near it
            int x = Mth.floor(den.getX() + Math.cos(angle) * away), z = Mth.floor(den.getZ() + Math.sin(angle) * away);
            return level().isLoaded(new BlockPos(x, den.getY(), z)) ? new Vec3(x + 0.5, level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 2, z + 0.5) : null;
        }
    }

    // --- throwing ---
    /** Starts a throw; its hands let go of it some ticks later. */
    void begin(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    /** Where a point of its model is while it does what it does, in the world. */
    private Vec3 onWorld(String clip, String point, int tick) {
        Vec3 p = PATHS.at(clip, point, tick);
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        return position().add(-Mth.cos(yaw) * p.x - Mth.sin(yaw) * p.z, p.y, -Mth.sin(yaw) * p.x + Mth.cos(yaw) * p.z);
    }
    private Vec3 heldIce() { return onWorld("ice", "bloco", Math.min(actionTicks, ICE_RELEASE)); }
    private void act(ServerLevel server) {
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity prey = getTarget();
        if (action == ICE) {
            if (actionTicks < ICE_READY && actionTicks % 5 == 0) playSound(SoundEvents.GLASS_PLACE, 0.7F, 0.5F + actionTicks * 0.05F);
            if (actionTicks == ICE_READY) { playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.7F); Vec3 at = heldIce(); server.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.06); }
            if (actionTicks < ICE_RELEASE && prey == null) { crumble(server); entityData.set(ACTION, NONE); return; }
            if (actionTicks == ICE_RELEASE && prey != null) throwAt(prey, true);
        } else if (actionTicks == SNOW_RELEASE && prey != null) throwAt(prey, false);
        if (actionTicks >= (action == ICE ? ICE_TICKS : SNOW_TICKS)) entityData.set(ACTION, NONE);
    }
    /** The ice it was gathering falls apart. */
    private void crumble(ServerLevel server) {
        if (action() != ICE || actionTicks < 5 || actionTicks >= ICE_RELEASE) return;
        Vec3 at = heldIce();
        double size = 0.4 * actionTicks / ICE_READY;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at.x, at.y, at.z, 10 + actionTicks, size, size, size, 0.1);
        playSound(SoundEvents.GLASS_BREAK, 1, 0.8F);
    }
    public ThrowableItemProjectile throwAt(LivingEntity target, boolean ice) {
        ThrowableItemProjectile shot = ice ? new IceChunk(level(), this) : new FrostSnowball(level(), this);
        boolean right = action() != SNOW_L;
        Vec3 hand = ice ? onWorld("ice", "bloco", ICE_RELEASE).subtract(0, 0.45, 0) : onWorld(CLIPS[right ? SNOW_R : SNOW_L], right ? "bola_d" : "bola_e", SNOW_RELEASE);
        if (level().clip(new ClipContext(getEyePosition(), hand, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) hand = getEyePosition();
        shot.setPos(hand);
        Vec3 aim = aim(target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(hand.add(0, shot.getBbHeight() * 0.5, 0)), ice ? ICE_SPEED : SNOW_SPEED, ice ? ICE_GRAVITY : SNOW_GRAVITY);
        shot.shoot(aim.x, aim.y, aim.z, (float) aim.length(), 1.5F);
        level().addFreshEntity(shot);
        playSound(SoundEvents.SNOWBALL_THROW, ice ? 1.3F : 1, (ice ? 0.35F : 0.5F) + random.nextFloat() * 0.2F);
        return shot;
    }
    /**
     * The velocity that takes a thrown thing over {@code way}, allowing for how it falls and slows down (1% each tick): the flattest
     * throw that {@code speed} is enough for, or else the one that needs the least.
     */
    static Vec3 aim(Vec3 way, double speed, double gravity) {
        Vec3 best = way.normalize().scale(speed);
        double least = Double.MAX_VALUE;
        for (double ticks = Math.max(1, way.length() / speed); ticks < 80; ticks += 0.25) {
            double reach = (1 - Math.pow(0.99, ticks)) / 0.01, fall = gravity * (ticks - reach) / 0.01;
            Vec3 v = new Vec3(way.x / reach, (way.y + fall) / reach, way.z / reach);
            if (v.length() < least) { least = v.length(); best = v; }
            if (least <= speed) break;
        }
        return best;
    }

    // --- its den ---
    /** Makes that den its home, with that bed. */
    public void settle(BlockPos den, BlockPos bed) { this.den = den.immutable(); this.bed = bed.immutable(); lookedForDen = true; }
    @Nullable public BlockPos bed() { return bed; }
    private boolean bedtime() { return bed != null && level().isDay() && sleepless == 0; }
    /** Flies home by day and sleeps in its bed until the night, or until something wakes it. */
    class SleepGoal extends Goal {
        private int trying;
        SleepGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return bedtime() && getTarget() == null && action() == NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { trying = 0; }
        @Override public void stop() { getNavigation().stop(); entityData.set(ASLEEP, false); }
        @Override public void tick() {
            if (bed == null) return;
            Vec3 at = Vec3.upFromBottomCenterOf(bed, 0.07);
            double far = position().distanceTo(at);
            if (isAsleep()) {
                if (far > 1.5) { entityData.set(ASLEEP, false); trying = 0; } else setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5).add(0, onGround() ? 0 : -0.03, 0));
                return;
            }
            if (far < 0.35 || far < 0.9 && onGround()) { entityData.set(ASLEEP, true); getNavigation().stop(); return; }
            if (++trying > 900) { sleepless = 1200; return; }   // no way in: it stays out for a minute
            if (far < 2.2) { getNavigation().stop(); getMoveControl().setWantedPosition(at.x, at.y, at.z, 0.35); }
            else if (getNavigation().isDone() || trying % 40 == 0) getNavigation().moveTo(at.x, at.y + 0.5, at.z, 0.7);
        }
    }
    /** Wakes, and so do the others of its den; with an attacker, they go after it. */
    void rouse(@Nullable LivingEntity attacker) {
        for (MoggerEntity mate : level().getEntitiesOfClass(MoggerEntity.class, getBoundingBox().inflate(HUNT), m -> m == this || m.den != null && m.den.equals(den))) {
            if (mate.isAsleep()) { mate.entityData.set(ASLEEP, false); mate.playSound(SoundEvents.SNOW_GOLEM_HURT, 1, 1.9F); }
            mate.sleepless = Math.max(mate.sleepless, 200);
            if (attacker != null && !(attacker instanceof MoggerEntity) && mate.getTarget() == null && mate.canAttack(attacker)) mate.setTarget(attacker);
        }
    }
    private static void denHarmed(Level level, BlockPos pos, @Nullable LivingEntity by) {
        if (!(level instanceof ServerLevel)) return;
        for (MoggerEntity mogger : level.getEntitiesOfClass(MoggerEntity.class, new AABB(pos).inflate(HUNT), m -> m.den != null && m.isAlive()))
            if (MoggerDenFeature.holds(mogger.den, pos)) { mogger.rouse(by); return; }
    }
    static void onBreak(BlockEvent.BreakEvent event) { if (event.getLevel() instanceof Level level) denHarmed(level, event.getPos(), event.getPlayer()); }
    static void onExplosion(ExplosionEvent.Detonate event) {
        List<BlockPos> blocks = event.getAffectedBlocks();
        for (int i = 0; i < blocks.size(); i += 7) denHarmed(event.getLevel(), blocks.get(i), event.getExplosion().getIndirectSourceEntity());
    }
    /** Those of the dens built before 0.73.0 did not know where they lived: the lump of blue ice on the floor tells them. */
    private void lookForDen() {
        lookedForDen = true;
        if (den != null || !isPersistenceRequired()) return;
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), 5, 4, 5))
            if (level().getBlockState(pos).is(Blocks.BLUE_ICE) && level().getBlockState(pos.below()).is(Blocks.PACKED_ICE) && level().getBlockState(pos.above()).isAir()) {
                for (int i = 0; i < 4; i++) {
                    BlockPos spot = pos.relative(net.minecraft.core.Direction.from2DDataValue(getId() + i));
                    if (level().getBlockState(spot).isAir() && level().getBlockState(spot.below()).is(Blocks.PACKED_ICE)) { settle(pos, spot); return; }
                }
            }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (den != null && bed != null) { tag.putLong("Den", den.asLong()); tag.putLong("Bed", bed.asLong()); }
        tag.putBoolean("Asleep", isAsleep()); tag.putBoolean("LookedForDen", lookedForDen);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Den")) settle(BlockPos.of(tag.getLong("Den")), BlockPos.of(tag.getLong("Bed")));
        entityData.set(ASLEEP, tag.getBoolean("Asleep")); lookedForDen = tag.getBoolean("LookedForDen");
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!lookedForDen) lookForDen();
        if (sleepless > 0) sleepless--;
        if (isAsleep() && !bedtime()) entityData.set(ASLEEP, false);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator()))) setTarget(null);
        act((ServerLevel) level());
    }

    @Override public boolean canFreeze() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FREEZING)) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) rouse(source.getEntity() instanceof LivingEntity attacker ? attacker : null);
        return hurt;
    }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }

    // --- its death: it freezes solid, falls and shatters where it lands ---
    @Override public void die(DamageSource source) {
        boolean was = dead;
        super.die(source);
        if (!was && dead && level() instanceof ServerLevel server) { crumble(server); entityData.set(ACTION, NONE); entityData.set(ASLEEP, false); setNoGravity(false); playSound(SoundEvents.PLAYER_HURT_FREEZE, 1, 1.4F); }
    }
    @Override protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel server)) return;
        if (deathTime == STIFFEN || deathTime == STIFFEN + 6) playSound(SoundEvents.GLASS_HIT, 1, 0.7F);
        if (onGround() || isInWater()) landed++;   // on screen it arrives a few ticks later: only then does it break
        if (!isShattered() && deathTime >= STIFFEN + 8 && (landed >= LANDED_FOR || deathTime >= FALL_AT_MOST)) {
            entityData.set(SHATTERED, true);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), getX(), getY(0.5), getZ(), 45, 0.25, 0.4, 0.25, 0.15);
            server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(0.5), getZ(), 20, 0.3, 0.4, 0.3, 0.08);
            playSound(SoundEvents.GLASS_BREAK, 1.2F, 1.2F);
        }
        if (isShattered() && ++shatterTicks >= SHATTER_TICKS && !isRemoved()) {
            server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.3, getZ(), 6, 0.3, 0.2, 0.3, 0.02);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Frozen biomes, at night (and in its dens). */
    public static boolean canSpawn(EntityType<MoggerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos));
    }
    @Override protected SoundEvent getAmbientSound() { return isAsleep() ? null : SoundEvents.SNOW_GOLEM_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNOW_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SNOW_GOLEM_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.5F; }
    /** The block of ice above its head, and its wings, count too. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(0.8, 1, 0.8); }

    // --- on screen ---
    /** When what it does began, by its own clock; and when it shattered. */
    public float actionStarted, shatteredAt = -1;
    /** What it held has already left its hands. */
    public boolean thrown;
    private int shown;
    private float fly, flyO, glide, glideO, sleep, sleepO, bank, bankO, swing, swingO, turnO;
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (ACTION.equals(key) && action() != NONE) { shown = action(); actionStarted = tickCount; thrown = false; }
        if (SHATTERED.equals(key) && isShattered()) shatteredAt = deathTime;
    }
    /** The clip of what it does, or null; {@code shownAction} is the last one, still fading. */
    @Nullable public String shown() { return CLIPS[shown]; }
    public int shownAction() { return shown; }
    public float flying(float partial) { return Mth.lerp(partial, flyO, fly); }
    public float gliding(float partial) { return Mth.lerp(partial, glideO, glide); }
    public float sleeping(float partial) { return Mth.lerp(partial, sleepO, sleep); }
    /** How it leans into a turn (degrees), and how far its tail is left behind. */
    public float bank(float partial) { return Mth.lerp(partial, bankO, bank); }
    public float swing(float partial) { return Mth.lerp(partial, swingO, swing); }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo;
        float speed = (float) Math.sqrt(dx * dx + dz * dz), yaw = yBodyRot * Mth.DEG_TO_RAD;
        float ahead = (float) (-Mth.sin(yaw) * dx + Mth.cos(yaw) * dz), aside = (float) (-Mth.cos(yaw) * dx - Mth.sin(yaw) * dz), turn = Mth.wrapDegrees(yBodyRot - yBodyRotO);
        flyO = fly; glideO = glide; sleepO = sleep; bankO = bank; swingO = swing;
        fly += (Mth.clamp(ahead / 0.2F, 0, 1) - fly) * 0.18F;
        glide += ((dy < -0.05 && speed > 0.06 ? 1 : 0) - glide) * 0.12F;
        sleep += ((isAsleep() ? 1 : 0) - sleep) * 0.15F;
        bank += (Mth.clamp(turn * 3.2F * Math.min(1, speed * 6) + aside * 60, -32, 32) - bank) * 0.2F;
        swing += (Mth.clamp(turn * 4 - aside * 110, -48, 48) - swing) * 0.13F;
        if (!isAlive()) return;
        if (action() == ICE && tickCount - actionStarted < ICE_READY) {   // the cold comes from all around
            Vec3 at = onWorld("ice", "bloco", (int) (tickCount - actionStarted));
            for (int i = 0; i < 2; i++) {
                Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize().scale(1.3);
                level().addParticle(i == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.ITEM_SNOWBALL, at.x + off.x, at.y + off.y, at.z + off.z, -off.x * 0.1, -off.y * 0.1, -off.z * 0.1);
            }
        }
        if (isAsleep()) return;
        // crumbs of ice fall from its tail
        if (random.nextInt(4) == 0) level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(random.nextBoolean() ? Items.PACKED_ICE : Items.ICE)),
                getX() - dx * 2 + random.nextGaussian() * 0.12, getY() + 0.15 + random.nextDouble() * 0.25, getZ() - dz * 2 + random.nextGaussian() * 0.12, random.nextGaussian() * 0.015, 0.02, random.nextGaussian() * 0.015);
        if (random.nextInt(9) == 0) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.6), getY() + random.nextDouble() * 0.6, getRandomZ(0.6), 0, -0.04, 0);
    }

    /** The Mogger's snowball: 3 damage, and the victim freezes. */
    public static class FrostSnowball extends ThrowableItemProjectile {
        public FrostSnowball(EntityType<? extends FrostSnowball> type, Level level) { super(type, level); }
        FrostSnowball(Level level, LivingEntity owner) { super(MonsterUpdate7.FROST_SNOWBALL.get(), owner, level); }
        @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) { super.recreateFromPacket(packet); if (getOwner() instanceof MoggerEntity mogger) mogger.thrown = true; }
        @Override protected Item getDefaultItem() { return Items.SNOWBALL; }
        @Override protected double getDefaultGravity() { return SNOW_GRAVITY; }
        @Override protected boolean canHitEntity(Entity target) { return !(target instanceof MoggerEntity) && super.canHitEntity(target); }
        @Override protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (result.getEntity() instanceof LivingEntity victim && victim.hurt(damageSources().thrown(this, getOwner()), SNOWBALL_DAMAGE)) Breath.freeze(victim, 60);
        }
        @Override protected void onHit(HitResult result) {
            super.onHit(result);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SNOWBALL)), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.08);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.SNOW_BREAK, getSoundSource(), 0.7F, 1.3F);
                discard();
            }
        }
    }

    /** The block of ice: 8 damage and freezing, shattering where it lands. */
    public static class IceChunk extends ThrowableItemProjectile {
        public IceChunk(EntityType<? extends IceChunk> type, Level level) { super(type, level); }
        IceChunk(Level level, LivingEntity owner) { super(MonsterUpdate7.ICE_CHUNK.get(), owner, level); }
        @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) { super.recreateFromPacket(packet); if (getOwner() instanceof MoggerEntity mogger) mogger.thrown = true; }
        @Override protected Item getDefaultItem() { return Items.ICE; }
        @Override protected double getDefaultGravity() { return ICE_GRAVITY; }
        @Override protected boolean canHitEntity(Entity target) { return !(target instanceof MoggerEntity) && super.canHitEntity(target); }
        @Override protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (result.getEntity() instanceof LivingEntity victim && victim.hurt(damageSources().thrown(this, getOwner()), ICE_DAMAGE)) Breath.freeze(victim, 140);
        }
        @Override public void tick() {
            super.tick();
            if (level().isClientSide) level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        }
        @Override protected void onHit(HitResult result) {
            super.onHit(result);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), getX(), getY(), getZ(), 40, 0.5, 0.5, 0.5, 0.2);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, getSoundSource(), 1.2F, 0.7F);
                discard();
            }
        }
    }
}
