package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.NightmareBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Kakareko, the Demon of Enigmatic Nightmares. The same class serves three roles: the real boss, its clones
 * (die to any damage, vanish with their owner) and the dream version met after sleeping, which only becomes
 * the real boss when caught with a Nightmare Catcher.
 *
 * Everything it does follows its animations (Recursos/kakareko/animacoes.py): a blow lands on the tick the claws or the jaws
 * get there, the laser leaves the eye where the model has it, and the gait advances with the ground it covers.
 */
public class KakarekoEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.KAKAREKO, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.KAKAREKO_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CLONE = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DREAM = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.BOOLEAN);
    /** The melee blow under way: 0 none, else one of the blows below, negative when mirrored. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(KakarekoEntity.class, EntityDataSerializers.INT);
    static final int CLAW = 1, BITE = 2, SLAM = 3;
    /** Closer than this (blocks, from its centre) it stops walking and just fights. */
    private static final double ARMS_LENGTH = 2.8;
    /** By blow: the tick it lands and the ticks its animation takes. */
    private static final int[] BLOW_HIT = {0, 7, 7, 16}, BLOW_TICKS = {0, 17, 16, 30};
    static final int LASER = 1, TORNADO = 2, CLONING = 3, FALSE_WALL = 4, NIGHTMARE = 5;
    static final int LASER_START = 20, LASER_END = 100, CLONE_LIFETIME = 600, NIGHTMARE_DURATION = 600;
    /** Cloning: the tick it splits and the ticks the whole gesture takes, of which the copies are born at the split. */
    static final int SPLIT = 20, CLONING_TICKS = 35, UNFOLD_TICKS = CLONING_TICKS - SPLIT;
    /** False Wall, in cast ticks: the claws tear the passage open, it leaps in, is gone, leaps out the other side, and recovers. */
    static final int WALL_OPEN = 14, WALL_GO = 22, WALL_IN = 40, WALL_OUT = 48, WALL_THROUGH = 66, WALL_END = 76;
    private static final double WALL_DEPTH = 2.6;
    static final int DREAM_DURATION = 900, DREAM_APPROACH = 160;
    /** How much bigger than one block per 16 texels it is drawn (Recursos/kakareko/exportar_modelo.py measures the model with it). */
    public static final float SCALE = 1.6F;
    private static final DustParticleOptions RED_DUST = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 2.5F), RED_MOTE = new DustParticleOptions(new Vector3f(0.75F, 0.03F, 0.03F), 0.9F);

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[6];
    private int castTicks, globalCooldown = 60, attackTicks, blows, blockedTicks, lastHurtSound = -100;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    // Clone
    private UUID cloneOwner;
    private int cloneLife;
    // False Wall
    private final Map<BlockPos, BlockState> portalBlocks = new LinkedHashMap<>();
    private Vec3 wallStart, wallEntry, wallExit, wallEnd;
    private boolean wallWasNoGravity;
    // Enigmatic Nightmare session (this boss took a target into the nightmare dimension)
    private UUID nightmareTarget;
    private int nightmareTicks;
    private ResourceKey<Level> returnLevel;
    private Vec3 returnPos;
    // Dream (first nightmare after sleeping)
    private UUID dreamer;
    private int dreamTicks, dreamApproach;

    public KakarekoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 450; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }

    // --- The body: the upright half is the entity's own box, the head and the hindquarters are parts of their own ---
    private static final ModelPaths PATHS = new ModelPaths("kakareko");
    private static final String[] PARTS = {"cabeca", "garupa"};
    private final BodyPart[] parts = {new BodyPart(this, 1.7F, 1.3F), new BodyPart(this, 2F, 3.2F)};
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    private void placeParts() {
        for (int i = 0; i < parts.length; i++) { Vec3 at = modelPoint(PARTS[i], 0); parts[i].place(at.x, at.y, at.z); }
    }
    /** Where a point of the model is, in blocks to its right, up and ahead of its feet. */
    private Vec3 modelPoint(String point, float partial) {
        if (isDeadOrDying()) return PATHS.at("morte", point, BossDeath.ticks(this) + partial);
        float acting = acting(partial);
        Vec3 calm = PATHS.at("parada", point, tickCount + partial);
        return acting <= 0 || lastAnimation == null ? calm : calm.lerp(PATHS.at(lastAnimation, point, lastAnimationTicks(partial)), acting);
    }

    // --- What it is doing, on both sides, for the renderer, the eye and the hitboxes ---
    private int castStarted = -200, attackStarted = -200, laughStarted = -200, lastAnimationStarted;
    private String lastAnimation;
    private float acting, actingO, moving, movingO, galloping, gallopingO, stride, strideO, gallop, gallopO;
    /** 0..1: how much of it a blow or skill moves, how much it is on the move, and how much of that is a gallop. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float moving(float partial) { return smooth(Mth.lerp(partial, movingO, moving)); }
    public float galloping(float partial) { return smooth(Mth.lerp(partial, gallopingO, galloping)); }
    /** How many strides it has taken at a walk and at a gallop, counted by the ground covered: the hooves never slide. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float gallop(float partial) { return Mth.lerp(partial, gallopO, gallop); }
    public float laughTicks(float partial) { return tickCount - laughStarted + partial; }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** The animation of the blow or skill under way (null: none). */
    public String animation() {
        int attack = entityData.get(ATTACK), cast = tickCount - castStarted;
        if (attack != 0) return switch (Math.abs(attack)) { case CLAW -> attack > 0 ? "garra" : "garra_m"; case BITE -> "mordida"; default -> "esmagar"; };
        return switch (entityData.get(CAST)) {
            case LASER -> "olhar_laser"; case TORNADO -> "tempestade"; case CLONING -> "clones"; case NIGHTMARE -> "pesadelo";
            case FALSE_WALL -> cast < WALL_GO ? "rasgar" : cast >= WALL_OUT ? "emergir" : null;   // in between it just runs
            default -> isClone() && tickCount < UNFOLD_TICKS ? "desdobrar" : null;
        };
    }
    private int animationStarted() {
        return entityData.get(ATTACK) != 0 ? attackStarted : entityData.get(CAST) == 0 ? 0 : castStarted + (entityData.get(CAST) == FALSE_WALL && tickCount - castStarted >= WALL_OUT ? WALL_OUT : 0);
    }
    /** The same, but remembering the one that has just ended, which fades out from its last frame. */
    public String lastAnimation() { return lastAnimation; }
    public float lastAnimationTicks(float partial) { return tickCount - lastAnimationStarted + partial; }
    /** Blows from the waist up and the leap out of the wall are added to the gait; the rest take over the whole body. */
    public boolean overGait() { return lastAnimation != null && switch (lastAnimation) { case "garra", "garra_m", "mordida", "emergir" -> true; default -> false; }; }
    /** How much of the head's pitch the head itself takes: all of it while the laser is out. */
    public float headAim(float partial) { return lastAnimation == null ? 1 : Mth.lerp(acting(partial), 1, "olhar_laser".equals(lastAnimation) ? 1 : 0.4F); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && entityData.get(CAST) != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && entityData.get(ATTACK) != 0) attackStarted = tickCount;
    }
    private void updateMotion() {
        actingO = acting; movingO = moving; gallopingO = galloping; strideO = stride; gallopO = gallop;
        String animation = animation();
        if (animation != null) { lastAnimation = animation; lastAnimationStarted = animationStarted(); }
        acting = Mth.approach(acting, animation != null ? 1 : 0, animation != null ? 0.34F : 0.2F);
        if ("desdobrar".equals(animation)) acting = actingO = 1;   // a copy is born in the very pose of the original
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 1.5) moved = 0;   // a teleport, not a step
        moving = Mth.approach(moving, moved > 0.02 ? 1 : 0, 0.15F);
        galloping = Mth.approach(galloping, moved > 0.2 ? 1 : 0, 0.12F);
        stride += (float) (moved / PATHS.stride(isDream() ? "espreitar" : "andar"));
        gallop += (float) (moved / PATHS.stride("galope"));
        if (level().isClientSide && isAlive() && onGround() && !isInvisible()) hooves();
    }
    /** Each hoof is heard as it comes down (the phases of `andar` and `galope`). */
    private static final float[] GALLOP_HOOVES = {0, 0.11F, 0.39F, 0.51F};
    private void hooves() {
        boolean fast = galloping > 0.5F;
        for (int i = 0; i < 4; i++) {
            float phase = fast ? GALLOP_HOOVES[i] : i / 4F;
            if (Mth.floor((fast ? gallop : stride) - phase) == Mth.floor((fast ? gallopO : strideO) - phase)) continue;
            level().playLocalSound(getX(), getY(), getZ(), fast ? SoundEvents.HORSE_GALLOP : SoundEvents.HORSE_STEP, getSoundSource(), isDream() ? 0.4F : fast ? 1.1F : 0.8F, 0.5F + random.nextFloat() * 0.08F, false);
        }
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // see hooves()
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 950).add(Attributes.ATTACK_DAMAGE, 75)
                .add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.47).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(CLONE, false); builder.define(DREAM, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !rooted() && dreamApproach == 0) {
            // it fights at arm's length instead of trampling over its target
            @Override public void tick() {
                super.tick();
                LivingEntity target = getTarget();
                if (target == null || target.position().subtract(position()).horizontalDistance() > ARMS_LENGTH + target.getBbWidth() / 2 || !withinReach(target) || !clearAttackPath(target)) return;
                getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setZza(0);
                if (entityData.get(ATTACK) == 0) turnTo(target, 18);
            }
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && entityData.get(ATTACK) == 0 && withinReach(target) && clearAttackPath(target); }
        });
    }

    public boolean isClone() { return entityData.get(CLONE); }
    public boolean isDream() { return entityData.get(DREAM); }
    public boolean isChanneling() { return entityData.get(CAST) != 0; }
    /** Neither walks nor is pushed around: a skill, or the slam, which it does with all four legs. */
    private boolean rooted() { return isChanneling() || entityData.get(ATTACK) == SLAM; }
    public boolean isFiringLaser() { return entityData.get(CAST) == LASER && castTicks >= LASER_START; }
    /** Skills are five times stronger inside the nightmare dimension. */
    public float power() { return level().dimension() == NightmareRealm.LEVEL ? 5 : 1; }

    void makeClone(KakarekoEntity owner) {
        entityData.set(CLONE, true); cloneOwner = owner.getUUID(); cloneLife = CLONE_LIFETIME; xpReward = 0;
        Arrays.fill(cooldowns, 0); cooldowns[CLONING] = Integer.MAX_VALUE; cooldowns[NIGHTMARE] = Integer.MAX_VALUE; globalCooldown = 20 + random.nextInt(40);
    }
    void makeDream(ServerPlayer player) {
        entityData.set(DREAM, true); dreamer = player.getUUID(); dreamTicks = DREAM_DURATION; dreamApproach = DREAM_APPROACH; xpReward = 0;
        cooldowns[NIGHTMARE] = Integer.MAX_VALUE; setTarget(player);
    }

    /** World position of the red eye: where the animation has it, with the head turned to {@link #headAim aim} about its base. */
    public Vec3 eyeEmitter(float partial) {
        Vec3 neck = modelPoint("nuca", partial), eye = modelPoint("olho", partial).subtract(neck);
        float pitch = -Mth.clamp(Mth.lerp(partial, xRotO, getXRot()), -30, 30) * headAim(partial) * Mth.DEG_TO_RAD, sin = Mth.sin(pitch), cos = Mth.cos(pitch);
        Vec3 at = neck.add(eye.x, eye.y * cos + eye.z * sin, eye.z * cos - eye.y * sin);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    @Override public boolean isPushable() { return !rooted() && super.isPushable(); }
    /** Starts a blow; it lands on the tick its animation gets there, on whoever is still within reach. */
    @Override public boolean doHurtTarget(Entity target) {
        if (dreamApproach > 0 || rooted() || entityData.get(ATTACK) != 0 || isClone() && tickCount < UNFOLD_TICKS
                || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        // left claw, right claw, and then the jaws or the whole weight of it
        attack(switch (blows++ % 4) { case 0 -> CLAW; case 1 -> -CLAW; case 2 -> BITE; default -> SLAM; });
        return true;
    }
    void attack(int blow) { attackTicks = 0; entityData.set(ATTACK, blow); }
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int attack = entityData.get(ATTACK), blow = Math.abs(attack), t = ++attackTicks;
        if (target != null && t < BLOW_HIT[blow]) turnTo(target, 18);
        if (t == BLOW_HIT[blow] - 3) playSound(blow == BITE ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, blow == SLAM ? 0.4F : 0.6F);
        if (t == BLOW_HIT[blow]) {
            if (blow == SLAM) slam(server);
            else if (target != null && target.isAlive() && withinReach(target) && clearAttackPath(target) && BossTargeting.validVictim(this, target)) strike(target);
        }
        if (t >= BLOW_TICKS[blow]) entityData.set(ATTACK, 0);
    }
    private boolean strike(LivingEntity victim) { return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE)); }
    /** It reared up and comes down on the ground ahead: everyone there is struck and thrown up. */
    private void slam(ServerLevel server) {
        Vec3 ground = position().add(BodyPart.offset(yBodyRot, 0, 0, 2.6));
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(ground.add(0, 1.5, 0), 7, 4, 7), entity -> BossTargeting.validVictim(this, entity)))
            if (victim.distanceToSqr(ground) <= 3.5 * 3.5 + victim.getBbWidth() * victim.getBbWidth() && clearAttackPath(victim) && strike(victim)) { victim.push(0, 0.5, 0); victim.hurtMarked = true; }
        BlockState floor = server.getBlockState(BlockPos.containing(ground.x, getY() - 0.2, ground.z));
        if (!floor.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), ground.x, getY() + 0.1, ground.z, 90, 1.6, 0.1, 1.6, 0.25);
        server.sendParticles(RED_DUST, ground.x, getY() + 0.3, ground.z, 24, 1.8, 0.2, 1.8, 0);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) laughStarted = tickCount; else super.handleEntityEvent(event);
    }
    @Override public void playAmbientSound() { super.playAmbientSound(); if (getAmbientSound() != null) laugh(); }
    private void laugh() { level().broadcastEntityEvent(this, (byte) 4); }

    @Override public void tick() {
        if (rooted()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, wallStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        updateMotion(); placeParts();
        if (level().isClientSide) return;
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        if (isClone() && tickClone(server)) return;
        if (isDream() && tickDream(server)) return;
        if (nightmareTarget != null && tickNightmare(server)) return;
        if (!isClone()) { bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth()); }
        if (tickCount % 20 == 0) { heal(Config.KAKAREKO.regeneration()); if (!isDream() && nightmareTarget == null) BossTargeting.acquire(this, server); }
        if (!isDream() && nightmareTarget == null) BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0 && cooldowns[i] != Integer.MAX_VALUE) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { entityData.set(ATTACK, 0); endCast(); return; }
        if (dreamApproach > 0) { approachDreamer(target); return; }
        if (!isNoAi() && target != null && !isChanneling()) recoverObstacle(server, target);
        if (isChanneling()) { tickCast(server, target); return; }
        if (entityData.get(ATTACK) != 0) { tickAttack(server, target); return; }
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (target != null && BossTargeting.validVictim(this, target)) chooseAbility(target);
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        boolean realBoss = !isClone(), canTravel = realBoss && !isDream() && level().dimension() != NightmareRealm.LEVEL;
        if ((distance > 20 || !super.hasLineOfSight(target)) && ready(FALSE_WALL) && random.nextFloat() < 0.6) begin(FALSE_WALL, 160);
        else if (canTravel && target instanceof Player && distance <= 32 && ready(NIGHTMARE) && random.nextFloat() < 0.1) begin(NIGHTMARE, 900);   // only players are dragged into the nightmare
        else if (realBoss && distance <= 40 && ready(CLONING) && random.nextFloat() < 0.2) begin(CLONING, 700);
        else if (distance <= 40 && ready(TORNADO) && random.nextFloat() < 0.3) begin(TORNADO, 200);
        else if (distance <= 64 && ready(LASER) && random.nextFloat() < 0.4) begin(LASER, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = entityData.get(CAST);
        if (ability == FALSE_WALL && wallStart != null) { tickWall(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        if (castTicks % 4 == 0 && ability != LASER) server.sendParticles(RED_MOTE, getX(), getY() + getBbHeight() * 0.6, getZ(), 5, 1.1, 1, 1.1, 0);
        switch (ability) {
            case LASER -> {
                if (castTicks == 1) playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.7F);
                if (castTicks < LASER_START) { Vec3 eye = eyeEmitter(1); server.sendParticles(RED_MOTE, eye.x, eye.y, eye.z, 2, 0.35, 0.35, 0.35, 0); }   // it gathers in the eye
                if (castTicks == LASER_START) EnergyBeams.startSound(this, 0.6F);
                if (castTicks >= LASER_START && castTicks <= LASER_END) eyeLaser(server, target);
                if (castTicks >= LASER_END + 10) endCast();
            }
            case TORNADO -> {
                // each claw drags its tornado out of the ground, right and then left, before throwing it
                if (castTicks > 6 && castTicks < 40 && castTicks % 20 > 6) {
                    Vec3 claw = position().add(BodyPart.offset(yBodyRot, castTicks < 20 ? 1.6 : -1.6, 0.2, 1.4));
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, claw.x, claw.y, claw.z, 3, 0.3, 0.1, 0.3, 0.04); server.sendParticles(ParticleTypes.SQUID_INK, claw.x, claw.y, claw.z, 2, 0.3, 0.3, 0.3, 0.03);
                }
                if (castTicks == 20 || castTicks == 40) terrorStorm(server, target);
                if (castTicks >= 55) endCast();
            }
            case CLONING -> {
                if (castTicks == SPLIT) clone(server);
                if (castTicks >= CLONING_TICKS) endCast();
            }
            case FALSE_WALL -> { if (castTicks >= WALL_OPEN && !startWall(server, target)) endCast(); }
            case NIGHTMARE -> {
                if (castTicks % 2 == 0) server.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY() + 1, target.getZ(), 8, 0.6, 1, 0.6, 0.02);
                if (castTicks == 30) { endCast(); if (target instanceof Player) startNightmare(server, target); }
            }
            default -> endCast();
        }
    }
    private void endCast() {
        if (entityData.get(CAST) == LASER && castTicks >= LASER_START && castTicks < LASER_END) EnergyBeams.stopSound(this);
        finishWall(); entityData.set(CAST, 0); globalCooldown = 25;
    }
    private void turnTo(LivingEntity target, float most) {
        float yaw = Mth.approachDegrees(yBodyRot, (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90, most);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.getEyePosition().subtract(eyeEmitter(1));
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(Mth.clamp(pitch, -30, 30));
    }

    // --- Eye laser ---
    void eyeLaser(ServerLevel server, LivingEntity target) {
        Vec3 origin = eyeEmitter(1), end = SolarBeamGeometry.visualEnd(server, origin, target.getEyePosition());
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1),
                entity -> BossTargeting.validVictim(this, entity) || entity instanceof MonochromaticEntity)) {
            var body = victim.getBoundingBox().inflate(0.35);
            if (body.contains(origin) || body.clip(origin, end).isPresent()) EnergyBeams.hit(this, victim, Config.KAKAREKO.skill("eye_laser") * power(), 0);
        }
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new NightmareBeamPayload(getId(), target.getId(), origin, end));
    }

    // --- Terror Storm ---
    void terrorStorm(ServerLevel server, LivingEntity target) {
        var tornado = UCDM.TERROR_TORNADO.get().create(server); if (tornado == null) return;
        Vec3 aim = target.position().subtract(position()).multiply(1, 0, 1);
        if (aim.lengthSqr() < 0.01) aim = getLookAngle().multiply(1, 0, 1);
        // Deliberately imprecise: each tornado veers up to ±18 degrees from the target.
        double spread = Math.toRadians((random.nextDouble() * 2 - 1) * 18), cos = Math.cos(spread), sin = Math.sin(spread);
        aim = aim.normalize(); Vec3 heading = new Vec3(aim.x * cos - aim.z * sin, 0, aim.x * sin + aim.z * cos);
        tornado.setup(this, heading, Config.KAKAREKO.skill("terror_storm") * power());
        tornado.setPos(position().add(heading.scale(getBbWidth() / 2 + 3)));
        server.addFreshEntity(tornado);
        playSound(SoundEvents.ELYTRA_FLYING, 2.5F, 0.5F);
    }

    // --- Evil Cloning ---
    void clone(ServerLevel server) {
        int count = 4 + random.nextInt(4);
        List<Vec3> slots = new ArrayList<>();
        double phase = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i <= count; i++) {
            double angle = phase + i * Math.PI * 2 / (count + 1);
            Vec3 slot = BossMovement.nearbyLanding(server, this, position().add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6));
            if (slot != null) slots.add(slot);
        }
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        LivingEntity target = getTarget();
        for (int i = 0; i < slots.size(); i++) {
            Vec3 slot = slots.get(i);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, slot.x, slot.y + 2, slot.z, 30, 1, 1.5, 1, 0.02);
            server.sendParticles(ParticleTypes.SQUID_INK, slot.x, slot.y + 2, slot.z, 20, 1, 1.5, 1, 0.05);
            // One slot is kept for the original, so it hides among its copies.
            if (i == 0) { teleportTo(slot.x, slot.y, slot.z); continue; }
            var copy = UCDM.KAKAREKO.get().create(server); if (copy == null) continue;
            copy.makeClone(this); copy.moveTo(slot.x, slot.y, slot.z, getYRot(), 0); copy.setYHeadRot(getYRot()); copy.setYBodyRot(getYRot());
            copy.setHealth(getHealth()); if (target != null) copy.setTarget(target);
            server.addFreshEntity(copy);
        }
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.5F);
    }
    private boolean tickClone(ServerLevel server) {
        if (--cloneLife <= 0) { vanish(server); return true; }
        if (tickCount % 20 == 0) {
            Entity owner = cloneOwner == null ? null : server.getEntity(cloneOwner);
            if (!(owner instanceof KakarekoEntity boss) || !boss.isAlive()) { vanish(server); return true; }
            if (getTarget() == null && boss.getTarget() != null) setTarget(boss.getTarget());
        }
        return false;
    }
    private void vanish(ServerLevel server) {
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 40, 1, getBbHeight() / 3, 1, 0.03);
        server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 25, 1, getBbHeight() / 3, 1, 0.05);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.5F, 0.7F);
        endCast(); discard();
    }

    // --- False Wall ---
    boolean startWall(ServerLevel server, LivingEntity target) {
        Vec3 forward = target.position().subtract(position()).multiply(1, 0, 1);
        forward = forward.lengthSqr() < 0.01 ? getLookAngle().multiply(1, 0, 1).normalize() : forward.normalize();
        Vec3 look = target.getLookAngle().multiply(1, 0, 1); look = look.lengthSqr() < 0.01 ? forward : look.normalize();
        List<Vec3> sides = new ArrayList<>(List.of(look, look.scale(-1), new Vec3(-look.z, 0, look.x), new Vec3(look.z, 0, -look.x)));
        Collections.shuffle(sides, new java.util.Random(random.nextLong()));
        Vec3 exit = null;
        for (Vec3 side : sides) { exit = BossMovement.nearbyLanding(server, this, target.position().add(side.scale(7))); if (exit != null) break; }
        if (exit == null) return false;
        Vec3 toTarget = target.position().subtract(exit).multiply(1, 0, 1);
        toTarget = toTarget.lengthSqr() < 0.01 ? forward : toTarget.normalize();
        wallStart = position(); wallEntry = position().add(forward.scale(getBbWidth() / 2 + 2.5));
        wallExit = exit.subtract(toTarget.scale(WALL_DEPTH)); wallEnd = exit.add(toTarget.scale(2.8));   // the hindquarters clear the wall too
        portal(server, wallEntry, forward); portal(server, exit, toTarget);
        wallWasNoGravity = isNoGravity(); noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2.5F, 0.5F);
        return true;
    }
    /** Vertical ellipse, 7 wide and 10 tall, snapped to the closest cardinal plane: coal rim, redstone core. */
    private void portal(ServerLevel server, Vec3 center, Vec3 normal) {
        boolean spansZ = Math.abs(normal.x) > Math.abs(normal.z);
        BlockPos base = BlockPos.containing(center);
        for (int across = -3; across <= 3; across++) for (int up = 0; up <= 9; up++) {
            if (!insideEllipse(across, up)) continue;
            boolean rim = !insideEllipse(across - 1, up) || !insideEllipse(across + 1, up) || !insideEllipse(across, up - 1) || !insideEllipse(across, up + 1);
            BlockPos pos = spansZ ? base.offset(0, up, across) : base.offset(across, up, 0);
            if (!server.hasChunkAt(pos)) continue;
            BlockState original = server.getBlockState(pos);
            if (original.is(Blocks.BEDROCK) || original.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            portalBlocks.putIfAbsent(pos.immutable(), original);
            server.setBlock(pos, (rim ? Blocks.COAL_BLOCK : Blocks.REDSTONE_BLOCK).defaultBlockState(), 2);
        }
    }
    private static boolean insideEllipse(int across, int up) {
        double x = across / 3.5, y = (up - 4.5) / 5.0; return x * x + y * y <= 1;
    }
    private void tickWall(ServerLevel server) {
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        int t = castTicks;
        Vec3 in = wallEntry.subtract(wallStart).normalize(), out = wallEnd.subtract(wallExit).normalize();
        if (t > WALL_GO && t <= WALL_IN) { moveAlong(wallStart, wallEntry.add(in.scale(WALL_DEPTH - 1)), (t - WALL_GO) / (double) (WALL_IN - WALL_GO)); setInvisible(t >= WALL_IN - 1); }
        else if (t > WALL_IN && t <= WALL_OUT) { moveAlong(wallExit, wallEnd, 0); setInvisible(true); }
        else if (t > WALL_OUT && t <= WALL_THROUGH) { moveAlong(wallExit, wallEnd, (t - WALL_OUT) / (double) (WALL_THROUGH - WALL_OUT)); setInvisible(false); }
        for (Vec3 portal : new Vec3[]{wallEntry, wallExit.add(out.scale(WALL_DEPTH))}) server.sendParticles(RED_DUST, portal.x, portal.y + 4.5, portal.z, 8, 1, 2.5, 1, 0);
        if (t == WALL_IN) playSound(SoundEvents.ENDERMAN_TELEPORT, 2.5F, 0.4F);
        if (t == WALL_OUT + 12) playSound(UCDM.KAKAREKO_HURT.get(), 3, 0.7F);   // the scream as it comes out
        if (t >= WALL_END) endCast();
    }
    private void moveAlong(Vec3 from, Vec3 to, double fraction) {
        Vec3 point = from.lerp(to, Math.min(1, fraction)); setPos(point);
        Vec3 direction = to.subtract(from);
        if (direction.horizontalDistanceSqr() > 0.01) { float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90; setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); }
    }
    private void finishWall() {
        if (wallStart != null) {
            if (castTicks > WALL_IN && wallEnd != null) setPos(wallEnd);
            noPhysics = false; setNoGravity(wallWasNoGravity); setInvisible(false); setDeltaMovement(Vec3.ZERO);
            wallStart = null; wallEntry = null; wallExit = null; wallEnd = null;
        }
        restorePortals();
    }
    private void restorePortals() {
        if (portalBlocks.isEmpty() || !(level() instanceof ServerLevel server)) return;
        portalBlocks.forEach((pos, original) -> {
            if (!server.hasChunkAt(pos)) return;
            BlockState current = server.getBlockState(pos);
            if (current.is(Blocks.COAL_BLOCK) || current.is(Blocks.REDSTONE_BLOCK)) server.setBlock(pos, original, 3);
        });
        portalBlocks.clear();
    }

    // --- Enigmatic Nightmare ---
    void startNightmare(ServerLevel server, LivingEntity target) {
        if (!(target instanceof Player)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL); if (nightmare == null) return;
        BlockPos center = NightmareRealm.buildArena(nightmare, getUUID());
        NightmareRealm.rememberReturn(target, getUUID());
        Entity moved = NightmareRealm.send(target, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, -9)), 0);
        if (moved == null) return;
        nightmareTarget = moved.getUUID(); nightmareTicks = NIGHTMARE_DURATION;
        returnLevel = server.dimension(); returnPos = position();
        playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.8F);
        NightmareRealm.send(this, nightmare, Vec3.atBottomCenterOf(center.offset(0, 0, 9)), 180);
    }
    /** @return true when this tick was consumed by the session ending. */
    private boolean tickNightmare(ServerLevel server) {
        if (server.dimension() != NightmareRealm.LEVEL) { releaseNightmareTarget(); return false; }   // never made it in
        Entity target = server.getEntity(nightmareTarget);
        if (target instanceof LivingEntity living && living.isAlive()) setTarget(living);
        if (--nightmareTicks > 0 && target != null && target.isAlive()) return false;
        // Time is up, or the target died or left: both go back, or Kakareko returns alone and early.
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        endCast(); nightmareTarget = null;
        ServerLevel home = returnLevel == null ? null : server.getServer().getLevel(returnLevel);
        if (home == null) home = server.getServer().overworld();
        Vec3 back = returnPos == null ? Vec3.atBottomCenterOf(home.getSharedSpawnPos()) : returnPos;
        returnLevel = null; returnPos = null;
        NightmareRealm.send(this, home, back, getYRot());
        return true;
    }
    private void releaseNightmareTarget() {
        if (nightmareTarget == null || !(level() instanceof ServerLevel server)) return;
        ServerLevel nightmare = server.getServer().getLevel(NightmareRealm.LEVEL);
        Entity target = nightmare == null ? null : nightmare.getEntity(nightmareTarget);
        if (target != null && target.isAlive()) NightmareRealm.returnFromNightmare(target);
        nightmareTarget = null;
    }

    // --- Dream (first nightmare) ---
    private boolean tickDream(ServerLevel server) {
        Entity player = dreamer == null ? null : server.getEntity(dreamer);
        if (!(player instanceof ServerPlayer dreaming) || !dreaming.isAlive()) { discard(); return true; }
        if (--dreamTicks <= 0) {
            NightmareRealm.returnFromNightmare(dreaming);
            dreaming.displayClientMessage(Component.translatable("message.ucdm.kakareko.woke_up"), true);
            discard(); return true;
        }
        setTarget(dreaming);
        if (dreamApproach > 0 && --dreamApproach == 0) { playSound(UCDM.KAKAREKO_LAUGH.get(), 4, 0.9F); laugh(); }
        return false;
    }
    /** Slow, silent advance during the opening seconds of the first nightmare, giving time to use the catcher. */
    private void approachDreamer(LivingEntity target) {
        if (target == null) return;
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % 10 == 0 && distanceTo(target) > 5) getNavigation().moveTo(target, 0.35);
        else if (distanceTo(target) <= 5) getNavigation().stop();
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!isDream() || !stack.is(UCDM.NIGHTMARE_CATCHER.get()) || !player.getUUID().equals(dreamer)) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer dreaming && level() instanceof ServerLevel) {
            stack.consume(1, player);
            NightmareRealm.bringIntoReality(dreaming, this);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // --- Obstacles: break blocks to reach the target ---
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (obstacleCheck == server.getGameTime()) return;
        obstacleCheck = server.getGameTime();
        if (withinReach(target) && clearAttackPath(target)) { blockedTicks = 0; return; }
        double distance = distanceTo(target); if (Double.isNaN(progress) || distance <= progress - 1) { progress = distance; blockedTicks = 0; }
        Vec3 direction = target.position().subtract(position()).normalize(); var box = getBoundingBox().expandTowards(direction.scale(0.6));
        if (server.noCollision(this, box.deflate(0.00001)) && !(withinReach(target) && !clearAttackPath(target))) return;
        if (++blockedTicks < 60 || server.getGameTime() < nextBreak) return; nextBreak = server.getGameTime() + 10;
        box = getBoundingBox().expandTowards(direction.scale(1.25)); int broken = 0;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 8) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0 && server.getBlockEntity(pos) == null
                    && !state.getCollisionShape(server, pos).isEmpty() && server.destroyBlock(pos, false, this)) broken++;
        }
    }

    // --- Damage, death and passives ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (Config.KAKAREKO.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof KakarekoEntity || source.getDirectEntity() instanceof TerrorTornadoEntity)) return false;
        if (isClone() && !level().isClientSide && !isInvulnerableTo(source) && !source.is(DamageTypes.GENERIC_KILL)) {
            vanish((ServerLevel) level()); return true;   // clones break at the first hit
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    /** Nightmare Fuel: killing a target restores half of the maximum health; kills by clones feed the original. */
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel server) || !(event.getSource().getEntity() instanceof KakarekoEntity killer)) return;
        if (!Config.KAKAREKO.passive("nightmare_fuel") || event.getEntity() instanceof KakarekoEntity) return;
        KakarekoEntity fed = killer;
        if (killer.isClone() && killer.cloneOwner != null && server.getEntity(killer.cloneOwner) instanceof KakarekoEntity owner) fed = owner;
        if (!fed.isAlive() || fed.isClone()) return;
        fed.heal(fed.getMaxHealth() * 0.5F);
        server.sendParticles(RED_DUST, fed.getX(), fed.getY() + fed.getBbHeight() / 2, fed.getZ(), 40, 1, 1.5, 1, 0);
        fed.playSound(UCDM.KAKAREKO_LAUGH.get(), 3, 1.1F); fed.laugh();
    }
    /** Killed inside the nightmare: the loot goes straight into the player's inventory, so it is not left behind there. */
    public static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof KakarekoEntity kakareko) || !(kakareko.level() instanceof ServerLevel server) || server.dimension() != NightmareRealm.LEVEL) return;
        ServerPlayer receiver = event.getSource().getEntity() instanceof ServerPlayer killer ? killer
                : kakareko.nightmareTarget != null && server.getEntity(kakareko.nightmareTarget) instanceof ServerPlayer target ? target : null;
        if (receiver == null) return;
        for (var drop : event.getDrops()) NightmareRealm.deliver(receiver, drop.getItem().copy());
        event.setCanceled(true);
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.KAKAREKO.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.KAKAREKO.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getAmbientSound() { return isClone() ? null : UCDM.KAKAREKO_LAUGH.get(); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.KAKAREKO_HURT.get(); }
    /** The slowed ghast cry lasts ~3 s, so it is limited to once every 1.5 s instead of on every hit. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 30) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), 1);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldDropExperience() { return !isClone() && !isDream() && super.shouldDropExperience(); }
    @Override protected boolean shouldDropLoot() { return !isClone() && !isDream() && super.shouldDropLoot(); }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); if (!isClone()) net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "kakareko"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear();
        if (reason.shouldDestroy()) { finishWall(); releaseNightmareTarget(); }
        bossBar.removeAllPlayers(); super.remove(reason);
    }

    // --- Persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (!isClone() && !isDream()) tag.putBoolean("UcdmTrueForm", true);   // only the real one counts for the advancement
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        if (isClone()) { tag.putBoolean("Clone", true); tag.putInt("CloneLife", cloneLife); if (cloneOwner != null) tag.putUUID("CloneOwner", cloneOwner); }
        if (isDream() && dreamer != null) { tag.putUUID("Dreamer", dreamer); tag.putInt("DreamTicks", dreamTicks); tag.putInt("DreamApproach", dreamApproach); }
        if (nightmareTarget != null) {
            tag.putUUID("NightmareTarget", nightmareTarget); tag.putInt("NightmareTicks", nightmareTicks);
            if (returnLevel != null) tag.putString("ReturnLevel", returnLevel.location().toString());
            if (returnPos != null) { tag.putDouble("ReturnX", returnPos.x); tag.putDouble("ReturnY", returnPos.y); tag.putDouble("ReturnZ", returnPos.z); }
        }
        if (wallStart != null) {
            tag.put("WallPath", vectors(wallStart, wallEntry, wallExit, wallEnd)); tag.putBoolean("WallGravity", wallWasNoGravity);
        }
        ListTag portals = new ListTag();
        portalBlocks.forEach((pos, state) -> { CompoundTag entry = new CompoundTag(); entry.putLong("Pos", pos.asLong()); entry.put("State", NbtUtils.writeBlockState(state)); portals.add(entry); });
        tag.put("PortalBlocks", portals);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); castTicks = tag.getInt("CastTicks");
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= NIGHTMARE) entityData.set(CAST, ability);
        if (tag.getBoolean("Clone")) { entityData.set(CLONE, true); cloneLife = tag.getInt("CloneLife"); cloneOwner = tag.hasUUID("CloneOwner") ? tag.getUUID("CloneOwner") : null; xpReward = 0; }
        if (tag.hasUUID("Dreamer")) { entityData.set(DREAM, true); dreamer = tag.getUUID("Dreamer"); dreamTicks = tag.getInt("DreamTicks"); dreamApproach = tag.getInt("DreamApproach"); xpReward = 0; }
        if (tag.hasUUID("NightmareTarget")) {
            nightmareTarget = tag.getUUID("NightmareTarget"); nightmareTicks = tag.getInt("NightmareTicks");
            if (tag.contains("ReturnLevel")) returnLevel = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("ReturnLevel")));
            if (tag.contains("ReturnX")) returnPos = new Vec3(tag.getDouble("ReturnX"), tag.getDouble("ReturnY"), tag.getDouble("ReturnZ"));
        }
        if (tag.contains("WallPath")) {
            ListTag path = tag.getList("WallPath", Tag.TAG_LIST);
            wallStart = vector(path.getList(0)); wallEntry = vector(path.getList(1)); wallExit = vector(path.getList(2)); wallEnd = vector(path.getList(3));
            wallWasNoGravity = tag.getBoolean("WallGravity"); noPhysics = true; setNoGravity(true);
        }
        portalBlocks.clear();
        var blocks = level().holderLookup(Registries.BLOCK);
        for (Tag entry : tag.getList("PortalBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) entry;
            portalBlocks.put(BlockPos.of(compound.getLong("Pos")), NbtUtils.readBlockState(blocks, compound.getCompound("State")));
        }
    }
    private ListTag vectors(Vec3... points) {
        ListTag list = new ListTag();
        for (Vec3 point : points) list.add(newDoubleList(point.x, point.y, point.z));
        return list;
    }
    private static Vec3 vector(ListTag list) { return new Vec3(list.getDouble(0), list.getDouble(1), list.getDouble(2)); }
}
