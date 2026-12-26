package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sukito: a walking cup of orange juice from cold lands and plains. It hunts players and keeps 7 to 12 blocks away from them, making
 * ice cubes leap out of its own juice and hurling them (5 damage, slowing and chilling), aimed a little ahead of whoever runs; whoever
 * gets close is punched, one arm and then the other (7 damage). It never freezes. Its juice sloshes, and goes down with its health;
 * dead, its lid pops off and it falls, pouring out what was left.
 */
public class SukitoEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sukito_biomes"));
    public static final int NONE = 0, THROW = 1, PUNCH_R = 2, PUNCH_L = 3;
    /** Ticks: the lid opens, the ice leaps out, the hand catches it, the ice flies; and when a punch lands. */
    public static final int LID_OPENS = 3, ICE_LEAPS = 4, ICE_CAUGHT = 10, RELEASE = 16, PUNCH_HITS = 6;
    private static final int THROW_TICKS = 27, PUNCH_TICKS = 12, PUNCH_EVERY = 20;
    /** Ticks after its death: it hits the ground, its juice is all out, its body is gone, and its puddle too. */
    public static final int FALLEN = 14, DRAINED = 26, BODY_GONE = 46, GONE = 58;
    public static final double NEAREST = 7, FARTHEST = 12, BRAWL = 5, REACH = 20;
    static final double ICE_SPEED = 1.3, ICE_GRAVITY = 0.04;
    private static final String[] CLIPS = {null, "throw", "punch_r", "punch_l"};
    private static final ModelPaths PATHS = new ModelPaths("sukito");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SukitoEntity.class, EntityDataSerializers.INT);
    private int actionTicks;
    private boolean left;
    @Nullable private Vec3 preyAt;
    private Vec3 preySpeed = Vec3.ZERO;

    public SukitoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 10; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE); }
    public int action() { return entityData.get(ACTION); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override public boolean canFreeze() { return false; }
    @Override public boolean isFreezing() { return false; }

    /** Keeps its distance, strolling sideways and throwing ice; with someone on top of it, it stands and punches until they are off it for a second. */
    class FightGoal extends Goal {
        private boolean brawl;
        private int off, beyond, pathIn, sideFor, throwIn = 20, punchIn;
        private float side = 1;
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { brawl = false; off = beyond = pathIn = 0; preyAt = null; preySpeed = Vec3.ZERO; setAggressive(true); }
        @Override public void stop() { getNavigation().stop(); getMoveControl().strafe(0, 0); setAggressive(false); }
        @Override public void tick() {
            LivingEntity prey = getTarget();
            if (prey == null) return;   // every other tick comes without asking whether it goes on
            preySpeed = preyAt == null ? Vec3.ZERO : preySpeed.lerp(prey.position().subtract(preyAt), 0.35);
            preyAt = prey.position();
            getLookControl().setLookAt(prey, 30, 30);
            if (throwIn > 0) throwIn--;
            if (punchIn > 0) punchIn--;
            pathIn--;
            boolean sees = getSensing().hasLineOfSight(prey), within = isWithinMeleeAttackRange(prey);
            double far = distanceTo(prey);
            if (action() == THROW) { getNavigation().stop(); face(prey); return; }
            if (far < BRAWL && sees) { brawl = true; off = 0; }
            else if (brawl && (far > NEAREST ? ++off : 0) > 20) brawl = false;
            beyond = brawl && !within ? beyond + 1 : 0;
            boolean mayThrow = action() == NONE && throwIn == 0 && sees && far <= REACH;
            if (mayThrow && (!brawl || beyond > 40 && far > 2.5)) {   // also at whoever is close but out of its arms' reach
                begin(THROW); throwIn = THROW_TICKS + 40 + random.nextInt(30);
                return;
            }
            if (brawl || !sees || far > FARTHEST) {
                if (pathIn <= 0) { pathIn = brawl ? 4 + random.nextInt(4) : 10; getNavigation().moveTo(prey, 1); }
                if (brawl && within) {
                    face(prey);
                    if (punchIn == 0 && sees && action() == NONE) { begin(left ? PUNCH_L : PUNCH_R); left = !left; punchIn = PUNCH_EVERY; }
                }
                return;
            }
            getNavigation().stop(); face(prey);
            if (--sideFor <= 0 || horizontalCollision && sideFor < 25) { side = -side; sideFor = 35 + random.nextInt(35); }
            getMoveControl().strafe(far < NEAREST ? -0.9F : far > FARTHEST - 1 ? 0.3F : 0, side * (far < NEAREST ? 0.25F : 0.45F));
        }
    }
    private void face(LivingEntity prey) {
        float to = (float) (Mth.atan2(prey.getZ() - getZ(), prey.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), to, 25)); yBodyRot = getYRot();
    }

    /** Starts a throw or a punch, which comes some ticks later. */
    void begin(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    /** Where a point of its model is at that tick of an animation, in the world. */
    private Vec3 onWorld(String clip, String point, float tick) {
        Vec3 p = PATHS.at(clip, point, tick);
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        return position().add(-Mth.cos(yaw) * p.x - Mth.sin(yaw) * p.z, p.y, -Mth.sin(yaw) * p.x + Mth.cos(yaw) * p.z);
    }
    private static final ItemParticleOption JUICE = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.ORANGE_CONCRETE_POWDER));
    private static void splash(ServerLevel server, Vec3 at, int drops, double wide) { server.sendParticles(JUICE, at.x, at.y, at.z, drops, wide, 0.05, wide, 0.12); }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        int action = action();
        if (action == NONE) return;
        ServerLevel server = (ServerLevel) level();
        LivingEntity prey = getTarget();
        actionTicks++;
        if (action == THROW) {
            if (actionTicks == LID_OPENS) playSound(SoundEvents.CHICKEN_EGG, 0.9F, 1.5F);
            if (actionTicks == ICE_LEAPS) { playSound(SoundEvents.PLAYER_SPLASH, 0.35F, 1.7F); splash(server, onWorld("throw", "boca", ICE_LEAPS), 12, 0.15); }
            if (actionTicks == ICE_CAUGHT) playSound(SoundEvents.GLASS_HIT, 0.8F, 1.6F);
            if (actionTicks == ICE_CAUGHT + 2) playSound(SoundEvents.GLASS_PLACE, 0.6F, 1.7F);
            if (actionTicks <= RELEASE && prey == null) {   // nobody left to throw it at
                if (actionTicks > ICE_LEAPS) IceCubeEntity.shatter(server, onWorld("throw", "gelo", actionTicks), this);
                entityData.set(ACTION, NONE);
                return;
            }
            if (actionTicks == RELEASE) throwIce(prey);
        } else if (actionTicks == PUNCH_HITS) {
            if (prey != null && prey.isAlive() && getAttackBoundingBox().inflate(0.5, 0.3, 0.5).intersects(prey.getBoundingBox()) && doHurtTarget(prey)) {
                playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 1.1F); playSound(SoundEvents.GLASS_HIT, 0.7F, 0.9F);
            } else playSound(SoundEvents.PLAYER_ATTACK_WEAK, 0.7F, 1);
        }
        if (actionTicks >= (action == THROW ? THROW_TICKS : PUNCH_TICKS)) entityData.set(ACTION, NONE);
    }
    /** Throws the ice cube from its hand: it allows for the fall, and for part of the way the target will have run meanwhile. */
    public void throwIce(LivingEntity target) {
        IceCubeEntity ice = new IceCubeEntity(level(), this);
        Vec3 hand = onWorld("throw", "gelo", RELEASE), half = new Vec3(0, ice.getBbHeight() * 0.5, 0);
        if (level().clip(new ClipContext(getEyePosition(), hand, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) hand = getEyePosition();
        Vec3 way = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(hand), lead = new Vec3(preySpeed.x, 0, preySpeed.z).scale(0.6 * way.length() / ICE_SPEED);
        if (lead.length() > 2.5) lead = lead.normalize().scale(2.5);
        Vec3 aim = MoggerEntity.aim(way.add(lead), ICE_SPEED, ICE_GRAVITY);
        ice.setPos(hand.subtract(half));
        ice.shoot(aim.x, aim.y, aim.z, (float) aim.length(), 1);
        level().addFreshEntity(ice);
        playSound(SoundEvents.SNOWBALL_THROW, 1, 0.6F);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && level() instanceof ServerLevel server && isAlive()) splash(server, position().add(0, 1.85, 0), 7, 0.2);   // some leaps out from under the lid
        return hurt;
    }
    // --- its death: the lid pops off, it falls forward and pours out what was left ---
    @Override public void die(DamageSource source) {
        boolean was = dead;
        super.die(source);
        if (was || !dead || !(level() instanceof ServerLevel server)) return;
        if (action() == THROW && actionTicks > ICE_LEAPS && actionTicks < RELEASE) IceCubeEntity.shatter(server, onWorld("throw", "gelo", actionTicks), this);
        entityData.set(ACTION, NONE);
        splash(server, position().add(0, 1.9, 0), 20, 0.2);
    }
    @Override protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel server)) return;
        if (deathTime == 8) playSound(SoundEvents.BUCKET_EMPTY, 1, 1.1F);
        if (deathTime >= 8 && deathTime < DRAINED) splash(server, onWorld("death", "boca", deathTime), 5, 0.12);
        if (deathTime == FALLEN) { playSound(SoundEvents.GLASS_FALL, 1.2F, 0.8F); playSound(SoundEvents.PLAYER_SPLASH, 0.5F, 1.2F); splash(server, onWorld("death", "boca", FALLEN).add(0, 0.1, 0), 24, 0.35); }
        if (deathTime == 18) playSound(SoundEvents.GLASS_PLACE, 0.7F, 1.6F);   // the lid lands
        if (deathTime == BODY_GONE) for (double along = 0; along < 1.8; along += 0.3) {
            Vec3 at = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(along)).add(0, 0.35, 0);
            server.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 4, 0.25, 0.15, 0.25, 0.02);
        }
        if (deathTime >= GONE && !isRemoved()) remove(Entity.RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<SukitoEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.getBiome(pos).is(BIOMES));
    }
    /** It drinks from its own straw. */
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.GENERIC_DRINK; }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GLASS_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CHICKEN_EGG; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.2F; }
    /** Its straw, the lid it opens and, fallen, all of it. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(isDeadOrDying() ? 2 : 0.6, 1, isDeadOrDying() ? 2 : 0.6); }

    // --- on screen ---
    /** When what it does began, by its own clock. */
    public float actionStarted;
    /** The ice cube has already left its hand. */
    public boolean thrown;
    private int shown, blinkIn = 40, blink;
    private boolean poured;
    private float stride, strideO, walk, walkO, juice = -1, juiceO, sloshX, sloshXO, sloshZ, sloshZO, speedX, speedZ, wasAhead, wasAside;
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide && ACTION.equals(key) && action() != NONE) { shown = action(); actionStarted = tickCount; thrown = false; poured = false; }
    }
    /** The clip of what it did last, still fading, or null. */
    @Nullable public String shown() { return CLIPS[shown]; }
    /** How many times both feet have stepped (it goes back when it backs off), and how much it is walking. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float walking(float partial) { return Mth.lerp(partial, walkO, walk); }
    /** How full it is, from 0 to 1, and how the surface of its juice is turned: towards its left, and ahead. */
    public float juice(float partial) { return juice < 0 ? fullness() : Mth.lerp(partial, juiceO, juice); }
    public float sloshAside(float partial) { return Mth.lerp(partial, sloshXO, sloshX); }
    public float sloshAhead(float partial) { return Mth.lerp(partial, sloshZO, sloshZ); }
    /** How closed its eyes are, from 0 to 1. */
    public float blink(float partial) { return blink <= 0 ? 0 : Mth.clamp(1.6F - Math.abs(blink - partial - 2) * 0.8F, 0, 1); }
    private float fullness() { return Mth.clamp(getHealth() / getMaxHealth(), 0, 1); }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        if (juice < 0) juice = fullness();
        juiceO = juice; strideO = stride; walkO = walk; sloshXO = sloshX; sloshZO = sloshZ;
        if (isDeadOrDying()) { if (deathTime > 8) juice = Math.max(0, juice - 1F / (DRAINED - 8)); }
        else juice += (fullness() - juice) * 0.2F;
        double dx = getX() - xo, dz = getZ() - zo;
        float yaw = yBodyRot * Mth.DEG_TO_RAD, ahead = (float) (-Mth.sin(yaw) * dx + Mth.cos(yaw) * dz), aside = (float) (Mth.cos(yaw) * dx + Mth.sin(yaw) * dz), speed = (float) Math.sqrt(dx * dx + dz * dz);
        stride += (ahead < -0.02F ? -speed : speed) / 1.6F;
        walk += ((onGround() || isInWater() ? Math.min(1, speed / 0.11F) : 0.2F) - walk) * 0.3F;
        // the juice piles up behind when it starts, and ahead when it stops: a spring
        float kick = action() == THROW && !poured && tickCount - actionStarted >= ICE_LEAPS ? 0.22F : 0;
        if (kick > 0) poured = true;
        if (hurtTime == 9) { kick += 0.2F; speedZ += (random.nextFloat() - 0.5F) * 0.3F; }
        speedX = (speedX + (aside - wasAside) * 1.6F - sloshX * 0.22F + kick) * 0.88F;
        speedZ = (speedZ + (ahead - wasAhead) * 1.6F - sloshZ * 0.22F) * 0.88F;
        sloshX = Mth.clamp(sloshX + speedX, -0.55F, 0.55F); sloshZ = Mth.clamp(sloshZ + speedZ, -0.55F, 0.55F);
        wasAhead = ahead; wasAside = aside;
        if (blink > 0) blink--; else if (--blinkIn <= 0) { blink = 4; blinkIn = 50 + random.nextInt(90); }
    }
}
