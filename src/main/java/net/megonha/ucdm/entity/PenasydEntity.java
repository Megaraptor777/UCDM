package net.megonha.ucdm.entity;

import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Penasyd, the Demon of the Golden Sand: a four-armed dragon skeleton.
 *
 * Everything it does follows its animations (Recursos/penasyd/animacoes.py): a blow lands on the tick the claws, the jaws or the
 * club get there, beams and spears leave the hands where the model has them, and the gait advances with the ground it covers.
 */
public class PenasydEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.PENASYD, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.PENASYD_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    public static final int SANDSTORM = 1, SPEARS = 2, GOLD_BEAM = 3, SAND_WORM = 4, GREED_WEB = 5, GREED = 6, RISING = 7;
    /** The melee blow under way: 0 none, else one of the blows below, negative when mirrored. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    static final int CLAWS = 1, SCISSORS = 2, BITE = 3, TAIL = 4;
    /** By blow: the tick it lands and the ticks its animation takes. */
    private static final int[] BLOW_HIT = {0, 7, 8, 7, 14}, BLOW_TICKS = {0, 18, 20, 16, 30};
    /** Closer than this (blocks, from its centre) it stops walking and just fights; and how far around it the club sweeps. */
    private static final double ARMS_LENGTH = 2.6, TAIL_REACH = 5;
    /** Golden spears: the tick the first leaves a hand, the ticks between throws, and how long before its throw a hand calls one. */
    static final int FIRST_THROW = 25, THROW_EVERY = 8, CATCH = 6;
    /** Its rising out of the molten gold: the climb, and then the roar. */
    static final int CLIMB_TICKS = 40, ROAR_TICKS = 20;
    /** How much bigger than one block per 16 texels it is drawn (Recursos/penasyd/exportar_modelo.py measures the model with it). */
    public static final float SCALE = 1.1F;
    private static final TagKey<Biome> DESERTS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "deserts"));
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[7];
    private final ArrayList<UUID> spears = new ArrayList<>();
    private int castTicks, globalCooldown = 60, attackTicks, blows, blockedTicks;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    private Vec3 burrowStart, burrowEnd;
    private boolean burrowWasNoGravity;
    private Vec3 ritualSurface;
    private int ritualEmergenceTicks;

    public void beginRitualEmergence(ServerPlayer player) {
        ritualSurface = position(); ritualEmergenceTicks = CLIMB_TICKS; entityData.set(CAST, RISING); castTicks = 0;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(ritualSurface.add(0, -getBbHeight() - 1, 0));
        getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID()); setTarget(player);
    }

    public PenasydEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 500; Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }

    // --- The body: the trunk is the entity's own box; the head, the middle of the tail and the club are parts of their own ---
    private static final ModelPaths PATHS = new ModelPaths("penasyd");
    private static final String[] PARTS = {"cabeca", "cauda", "clava"}, PALMS = {"palma1_e", "palma1_d", "palma2_e", "palma2_d"};
    private final BodyPart[] parts = {new BodyPart(this, 1.5F, 1.3F), new BodyPart(this, 1.1F, 0.8F), new BodyPart(this, 0.9F, 0.8F)};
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
    /** The palm of a hand (0 and 1 the upper left and right, 2 and 3 the lower ones), where the animation has it. */
    public Vec3 armEmitter(int arm, float partial) {
        Vec3 at = modelPoint(PALMS[arm], partial);
        return getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, yBodyRotO, yBodyRot), at.x, at.y, at.z));
    }

    // --- What it is doing, on both sides, for the renderer, the hands and the hitboxes ---
    private int castStarted = -200, attackStarted = -200, lastAnimationStarted;
    private String lastAnimation;
    private float acting, actingO, moving, movingO, running, runningO, stride, strideO, run, runO;
    /** 0..1: how much of it a blow or skill moves, how much it is on the move, and how much of that is a run. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float moving(float partial) { return smooth(Mth.lerp(partial, movingO, moving)); }
    public float running(float partial) { return smooth(Mth.lerp(partial, runningO, running)); }
    /** How many strides it has taken at a walk and at a run, counted by the ground covered: the feet never slide. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float run(float partial) { return Mth.lerp(partial, runO, run); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** The animation of the blow or skill under way (null: none). */
    public String animation() {
        int attack = entityData.get(ATTACK);
        if (attack != 0) return switch (Math.abs(attack)) { case CLAWS -> attack > 0 ? "garra" : "garra_m"; case SCISSORS -> "tesoura"; case BITE -> "mordida"; default -> "rabada"; };
        return switch (entityData.get(CAST)) {
            case SANDSTORM -> "tempestade"; case SPEARS -> "lancas"; case GOLD_BEAM -> "feixe"; case SAND_WORM -> "verme";
            case GREED_WEB -> "teia"; case GREED -> "ganancia"; case RISING -> "emergir"; default -> null;
        };
    }
    /** The same, but remembering the one that has just ended, which fades out from where it was. */
    public String lastAnimation() { return lastAnimation; }
    public float lastAnimationTicks(float partial) { return tickCount - lastAnimationStarted + partial; }
    /** Blows of the arms and the jaws are added to the gait; the rest take over the whole body. */
    public boolean overGait() { return lastAnimation != null && switch (lastAnimation) { case "garra", "garra_m", "tesoura", "mordida" -> true; default -> false; }; }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && entityData.get(CAST) != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && entityData.get(ATTACK) != 0) attackStarted = tickCount;
    }
    private void updateMotion() {
        actingO = acting; movingO = moving; runningO = running; strideO = stride; runO = run;
        String animation = animation();
        if (animation != null) { lastAnimation = animation; lastAnimationStarted = entityData.get(ATTACK) != 0 ? attackStarted : castStarted; }
        acting = Mth.approach(acting, animation != null ? 1 : 0, animation != null ? 0.34F : 0.2F);
        if (entityData.get(CAST) == RISING) acting = actingO = 1;   // it is born in that pose
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 1.5) moved = 0;   // a teleport, not a step
        moving = Mth.approach(moving, moved > 0.02 ? 1 : 0, 0.15F);
        running = Mth.approach(running, moved > 0.2 ? 1 : 0, 0.12F);
        stride += (float) (moved / PATHS.stride("andar"));
        run += (float) (moved / PATHS.stride("correr"));
        if (level().isClientSide && isAlive() && onGround()) footsteps();
    }
    /** Each foot is heard as it comes down: twice a loop, in both gaits. */
    private void footsteps() {
        boolean fast = running > 0.5F;
        if (Mth.floor((fast ? run : stride) * 2) == Mth.floor((fast ? runO : strideO) * 2)) return;
        level().playLocalSound(getX(), getY(), getZ(), SoundEvents.WITHER_SKELETON_STEP, getSoundSource(), fast ? 1.8F : 1.1F, 0.5F + random.nextFloat() * 0.08F, false);
    }
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }   // see footsteps()
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ATTACK_DAMAGE, 80)
                .add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !rooted()) {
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
    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    private boolean clearAttackPath(LivingEntity target) {
        return level().clip(new ClipContext(position().add(0, 1.5, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    public boolean inDesert() { return level().getBiome(blockPosition()).is(DESERTS); }
    public float scaledDamage(float base) { return base * (Config.PENASYD.passive("desert_bonus") && inDesert() ? 1.5F : 1); }
    public boolean isCastingBeam() { return entityData.get(CAST) == GOLD_BEAM; }
    public boolean isChanneling() { return entityData.get(CAST) != 0; }
    /** Neither walks nor is pushed around: a skill, or the sweep of the tail, which it does with its whole body. */
    private boolean rooted() { return isChanneling() || entityData.get(ATTACK) == TAIL; }
    @Override public boolean isPushable() { return !rooted() && super.isPushable(); }
    /** Starts a blow; it lands on the tick its animation gets there, on whoever is still within reach. */
    @Override public boolean doHurtTarget(Entity target) {
        if (rooted() || entityData.get(ATTACK) != 0 || !(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        attack(switch (blows++ % 5) { case 0 -> CLAWS; case 1 -> -CLAWS; case 2 -> SCISSORS; case 3 -> BITE; default -> TAIL; });
        return true;
    }
    void attack(int blow) { attackTicks = 0; entityData.set(ATTACK, blow); }
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int blow = Math.abs(entityData.get(ATTACK)), t = ++attackTicks;
        if (target != null && t < BLOW_HIT[blow]) turnTo(target, blow == TAIL ? 10 : 18);
        if (t == BLOW_HIT[blow] - 3) playSound(blow == BITE ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, blow == TAIL ? 0.4F : 0.6F);
        if (t == BLOW_HIT[blow]) {
            if (blow == TAIL) sweepTail(server);
            else if (target != null && target.isAlive() && withinReach(target) && clearAttackPath(target)) strike(target);
        }
        if (t >= BLOW_TICKS[blow]) entityData.set(ATTACK, 0);
    }
    /** One blow's worth of damage. */
    boolean strike(LivingEntity victim) {
        return BossTargeting.validVictim(this, victim) && victim.hurt(damageSources().mobAttack(this), scaledDamage((float) getAttributeValue(Attributes.ATTACK_DAMAGE)));
    }
    /** The club goes all the way round: everyone about it is struck and thrown outwards. */
    void sweepTail(ServerLevel server) {
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TAIL_REACH, 0, TAIL_REACH), entity -> BossTargeting.validVictim(this, entity))) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            if (away.length() > TAIL_REACH + victim.getBbWidth() / 2 || !clearAttackPath(victim) || !strike(victim)) continue;
            away = away.lengthSqr() < 0.01 ? getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
            victim.push(away.x * 1.1, 0.45, away.z * 1.1); victim.hurtMarked = true;
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            sand(server, position().add(Math.cos(angle) * 4, 0.3, Math.sin(angle) * 4), 2, 0.3);
        }
    }
    /** A puff of whatever it stands on. */
    private void sand(ServerLevel server, Vec3 at, int amount, double spread) {
        var floor = server.getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ())); if (floor.isAir()) floor = Blocks.SAND.defaultBlockState();
        server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, floor), at.x, at.y, at.z, amount, spread, spread, spread, 0.15);
    }
    /** Gold dust in the palms. */
    private void glitter(ServerLevel server, int amount) {
        for (int arm = 0; arm < 4; arm++) { Vec3 at = armEmitter(arm, 1); server.sendParticles(LightAreaEffects.GOLD, at.x, at.y, at.z, amount, 0.15, 0.15, 0.15, 0.01); }
    }
    private void turnTo(LivingEntity target, float step) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90, step);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    @Override public void tick() {
        if (rooted()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, burrowStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        updateMotion(); placeParts();
        if (level().isClientSide) return;
        if (!isAlive()) { pursuit.clear(); finishBurrow(); return; }
        ServerLevel server = (ServerLevel) level();
        if (ritualEmergenceTicks > 0 && ritualSurface != null) {
            getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
            double depth = (getBbHeight() + 1) * --ritualEmergenceTicks / CLIMB_TICKS;
            setPos(ritualSurface.add(0, -depth, 0)); hurtMarked = true;
            server.sendParticles(LightAreaEffects.GOLD, ritualSurface.x, ritualSurface.y + 0.6, ritualSurface.z, 15, 1.5, 0.2, 1.5, 0.03);
            if (ritualEmergenceTicks == 0) {
                setPos(ritualSurface); ritualSurface = null; noPhysics = false; setNoGravity(false); castTicks = 0;
                playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.55F);
            }
            return;
        }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) { heal(Config.PENASYD.regeneration()); BossTargeting.acquire(this, server); }
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { entityData.set(ATTACK, 0); endCast(); return; }
        if (!isNoAi() && target != null) recoverObstacle(server, target);
        if (isChanneling()) { tickCast(server, target); return; }
        if (entityData.get(ATTACK) != 0) { tickAttack(server, target); return; }
        if (isNoAi() || globalCooldown > 0 || tickCount % 10 != 0) return;
        if (Config.PENASYD.passive("gold_absorption") && getHealth() < getMaxHealth() * 0.85 && ready(GREED) && PenasydGold.available(this) && random.nextFloat() < 0.45) begin(GREED, 160);
        else if (target != null && BossTargeting.validVictim(this, target)) chooseAbility(target);
    }
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if ((distance > 18 || !super.hasLineOfSight(target)) && ready(SAND_WORM) && onSand() && random.nextFloat() < 0.65) begin(SAND_WORM, 160);
        else if (distance <= 15 && ready(GREED_WEB) && random.nextFloat() < 0.25) begin(GREED_WEB, 300);
        else if (distance <= 48 && ready(SPEARS) && random.nextFloat() < 0.35) begin(SPEARS, 180);
        else if (distance <= 32 && ready(SANDSTORM) && random.nextFloat() < 0.3) begin(SANDSTORM, 120);
        else if (distance <= 64 && ready(GOLD_BEAM) && random.nextFloat() < 0.4) begin(GOLD_BEAM, 160);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(ATTACK, 0); entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        if (entityData.get(CAST) == SAND_WORM && burrowStart != null) { tickBurrow(target); return; }
        if (entityData.get(CAST) == RISING) { if (castTicks >= ROAR_TICKS) endCast(); return; }
        if (entityData.get(CAST) == GREED) {
            if (castTicks % 10 == 0 && PenasydGold.consumeOne(this)) {
                server.sendParticles(LightAreaEffects.GOLD, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0.03);
                playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1, 0.65F);
            }
            if (castTicks >= 120 || getHealth() >= getMaxHealth()) endCast();
            return;
        }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (entityData.get(CAST)) {
            case SANDSTORM -> {
                if (castTicks >= 6 && castTicks < 20 && castTicks % 2 == 0) for (int arm = 0; arm < 4; arm++) sand(server, armEmitter(arm, 1), 4, 0.25);
                if (castTicks == 20) sandstorm(server, target);
            }
            case SPEARS -> {
                if (castTicks < 10) glitter(server, 2);
                if (castTicks == 10) manifestSpears(server);
                int next = castTicks - FIRST_THROW;
                if (next + CATCH >= 0 && (next + CATCH) % THROW_EVERY == 0) catchSpear(server, (next + CATCH) / THROW_EVERY);
                if (next >= 0 && next % THROW_EVERY == 0) releaseSpear(server, target, next / THROW_EVERY);
            }
            case GOLD_BEAM -> {
                if (castTicks < 20) glitter(server, 1 + castTicks / 5);
                if (castTicks == 20) EnergyBeams.startSound(this, 1.15F);
                if (castTicks >= 20 && castTicks <= 100) goldenBeam(server, target);
            }
            case SAND_WORM -> { if (castTicks == 10) startBurrow(server, target); }
            case GREED_WEB -> {
                if (castTicks >= 6 && castTicks < 18) glitter(server, 2);
                if (castTicks == 20) {   // the four palms strike the ground
                    greedWeb(server); playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7F);
                    for (int arm = 0; arm < 4; arm++) sand(server, armEmitter(arm, 1), 20, 0.5);
                }
            }
        }
        int duration = entityData.get(CAST) == GOLD_BEAM ? 110 : entityData.get(CAST) == SPEARS ? FIRST_THROW + Math.max(0, spears.size() - 1) * THROW_EVERY + 12 : 40;
        if (castTicks >= duration) endCast();
    }
    private void endCast() {
        if (entityData.get(CAST) == GOLD_BEAM && castTicks >= 20 && castTicks < 100) EnergyBeams.stopSound(this);
        finishBurrow(); discardStagedSpears(); entityData.set(CAST, 0); globalCooldown = 25;
    }
    private void discardStagedSpears() {
        if (level() instanceof ServerLevel server) for (UUID id : spears) {
            Entity entity = server.getEntity(id); if (entity instanceof GoldSpearEntity spear && spear.isStaged()) spear.discard();
        }
        spears.clear();
    }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw); setXRot(0);
    }
    void sandstorm(ServerLevel server, LivingEntity target) {
        var wave = UCDM.SAND_WAVE.get().create(server); if (wave == null) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() < 0.01) direction = getLookAngle().multiply(1, 0, 1).normalize();
        wave.setOwner(this); wave.setPos(position().add(direction.scale(getBbWidth() / 2 + 2)));
        wave.setDeltaMovement(direction.scale(1.2)); wave.setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        server.addFreshEntity(wave); playSound(SoundEvents.SAND_BREAK, 3, 0.5F);
    }
    void manifestSpears(ServerLevel server) {
        discardStagedSpears(); int count = 5 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            var spear = UCDM.GOLD_SPEAR.get().create(server); if (spear == null) continue;
            double angle = i * Math.PI * 2 / count;
            spear.setOwner(this); spear.setStaged(true); spear.orbit(this, angle, 3.5 + i % 2 * 0.8);
            server.addFreshEntity(spear); spears.add(spear.getUUID());
        }
    }
    /** The arm that will throw it calls the next spear to its hand. */
    private void catchSpear(ServerLevel server, int index) {
        if (index < spears.size() && server.getEntity(spears.get(index)) instanceof GoldSpearEntity spear && spear.isStaged()) spear.hold(index % 4);
    }
    void releaseSpear(ServerLevel server, LivingEntity target, int index) {
        if (index >= spears.size()) return;
        var entity = server.getEntity(spears.get(index));
        if (entity instanceof GoldSpearEntity spear && spear.isStaged()) {
            Vec3 hand = armEmitter(index % 4, 1); spear.setPos(hand.x, hand.y, hand.z);
            spear.launch(target.getEyePosition().add(target.getDeltaMovement().scale(3)).subtract(spear.position()));
            playSound(SoundEvents.TRIDENT_THROW.value(), 2, 0.6F);
        }
    }
    void goldenBeam(ServerLevel server, LivingEntity target) {
        faceTarget(target); var origins = new ArrayList<Vec3>(); var ends = new ArrayList<Vec3>(); var victims = new HashSet<LivingEntity>();
        for (int arm = 0; arm < 4; arm++) {
            Vec3 origin = armEmitter(arm, 1), end = SolarBeamGeometry.visualEnd(server, origin, target.getEyePosition());
            origins.add(origin); ends.add(end);
            for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1),
                    entity -> BossTargeting.validVictim(this, entity) || entity instanceof MonochromaticEntity)) {
                var body = victim.getBoundingBox().inflate(0.35);
                if (body.contains(origin) || body.clip(origin, end).isPresent()) victims.add(victim);
            }
        }
        for (LivingEntity victim : victims) EnergyBeams.hit(this, victim, scaledDamage(Config.PENASYD.skill("gold_beam")), 0);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new GoldBeamPayload(getId(), target.getId(), origins, ends));
    }
    void greedWeb(ServerLevel server) {
        var web = UCDM.GREED_WEB.get().create(server); if (web == null) return;
        web.setOwner(this); web.setPos(position()); server.addFreshEntity(web); playSound(SoundEvents.BEACON_ACTIVATE, 2, 0.6F);
    }
    private boolean onSand() {
        var below = level().getBlockState(blockPosition().below()); return below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }
    boolean startBurrow(ServerLevel server, LivingEntity target) {
        if (!onSand()) return false;
        Vec3 forward = target.getLookAngle().multiply(1, 0, 1).normalize(); if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        int side = random.nextBoolean() ? 1 : -1;
        for (int attempt = 0; attempt < 2; attempt++) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, target.position().add(forward.scale(6 * side)));
            side *= -1;
            if (landing == null) continue;
            var ground = server.getBlockState(BlockPos.containing(landing).below());
            if (!ground.is(Blocks.SAND) && !ground.is(Blocks.RED_SAND)) continue;
            burrowStart = position(); burrowEnd = landing; burrowWasNoGravity = isNoGravity();
            setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO); return true;
        }
        return false;
    }
    private void tickBurrow(LivingEntity target) {
        double depth = getBbHeight() + 3;   // its raised claws go under too
        if (castTicks <= 25) setPos(burrowStart.add(0, -depth * (castTicks - 10) / 15.0, 0));
        else { if (target != null) faceTarget(target); setPos(burrowEnd.add(0, -depth * (40 - Math.min(40, castTicks)) / 15.0, 0)); }
        if (castTicks == 11 || castTicks == 27) playSound(SoundEvents.SAND_BREAK, 3, 0.45F);
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (level() instanceof ServerLevel server) {
            double surface = castTicks <= 25 ? burrowStart.y : burrowEnd.y;
            server.sendParticles(LightAreaEffects.GOLD, getX(), surface + 0.5, getZ(), 10, 1, 0.2, 1, 0.03);
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), getX(), surface + 0.2, getZ(), 24, 1.1, 0.2, 1.1, 0.3);
        }
        if (castTicks >= 40) { setPos(burrowEnd); endCast(); }
    }
    /** From one hole to the other it is simply gone: no gliding in between. */
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (entityData.get(CAST) == SAND_WORM && Math.hypot(x - getX(), z - getZ()) > 2) moveTo(x, y, z, yaw, pitch);
        super.lerpTo(x, y, z, yaw, pitch, steps);
    }
    /** Half buried, what shows of it is lit by the open air above, not by the dark its body is in. */
    @Override public Vec3 getLightProbePosition(float partial) {
        Vec3 at = super.getLightProbePosition(partial);
        if (entityData.get(CAST) == SAND_WORM || entityData.get(CAST) == RISING)
            for (int i = 0; i < 12 && level().getBlockState(BlockPos.containing(at)).isSolidRender(level(), BlockPos.containing(at)); i++) at = at.add(0, 1, 0);
        return at;
    }
    private void finishBurrow() {
        if (burrowStart == null) return;
        setPos(castTicks >= 25 ? burrowEnd : burrowStart); noPhysics = false; setNoGravity(burrowWasNoGravity); setDeltaMovement(Vec3.ZERO);
        burrowStart = null; burrowEnd = null;
    }
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (isChanneling() && entityData.get(CAST) == GREED || obstacleCheck == server.getGameTime()) return;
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
    @Override public boolean hurt(DamageSource source, float damage) {
        if (ritualEmergenceTicks > 0 && !source.is(DamageTypes.GENERIC_KILL)) return false;
        if (Config.PENASYD.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS) || source.getEntity() instanceof PenasydEntity
                || source.getDirectEntity() instanceof GoldSpearEntity || source.getDirectEntity() instanceof SandWaveEntity || source.getDirectEntity() instanceof GreedWebEntity)) return false;
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.PENASYD.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.PENASYD.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_SKELETON_HURT; }
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 0.5F); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "penasyd"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); finishBurrow(); if (reason.shouldDestroy()) discardStagedSpears(); bossBar.removeAllPlayers(); super.remove(reason);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        if (ritualSurface != null) {
            tag.putInt("RitualEmergenceTicks", ritualEmergenceTicks);
            tag.putDouble("RitualSurfaceX", ritualSurface.x); tag.putDouble("RitualSurfaceY", ritualSurface.y); tag.putDouble("RitualSurfaceZ", ritualSurface.z);
        }
        ListTag saved = new ListTag(); for (UUID id : spears) saved.add(NbtUtils.createUUID(id)); tag.put("Spears", saved);
        if (burrowStart != null) {
            tag.putDouble("BurrowStartX", burrowStart.x); tag.putDouble("BurrowStartY", burrowStart.y); tag.putDouble("BurrowStartZ", burrowStart.z);
            tag.putDouble("BurrowEndX", burrowEnd.x); tag.putDouble("BurrowEndY", burrowEnd.y); tag.putDouble("BurrowEndZ", burrowEnd.z);
            tag.putBoolean("Burrowing", true); tag.putBoolean("BurrowGravity", burrowWasNoGravity);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= RISING) entityData.set(CAST, ability); castTicks = tag.getInt("CastTicks");
        ritualEmergenceTicks = tag.getInt("RitualEmergenceTicks");
        if (ritualEmergenceTicks > 0) {
            ritualSurface = new Vec3(tag.getDouble("RitualSurfaceX"), tag.getDouble("RitualSurfaceY"), tag.getDouble("RitualSurfaceZ"));
            noPhysics = true; setNoGravity(true);
        }
        spears.clear(); ListTag ids = tag.getList("Spears", 11); for (int i = 0; i < ids.size(); i++) spears.add(NbtUtils.loadUUID(ids.get(i)));
        if (tag.getBoolean("Burrowing")) {
            burrowStart = new Vec3(tag.getDouble("BurrowStartX"), tag.getDouble("BurrowStartY"), tag.getDouble("BurrowStartZ"));
            burrowEnd = new Vec3(tag.getDouble("BurrowEndX"), tag.getDouble("BurrowEndY"), tag.getDouble("BurrowEndZ"));
            burrowWasNoGravity = tag.getBoolean("BurrowGravity"); noPhysics = true; setNoGravity(true);
        }
    }
}
