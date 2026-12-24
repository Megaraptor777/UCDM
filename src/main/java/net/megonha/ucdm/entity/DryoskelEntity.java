package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Dryoskel, the Demon of the Deadly Jungle (Pentagon Demon, just below Vankyu). A walking dead forest of bark, roots
 * and moss: it drinks the life out of every plant and animal around it, poisons everything it touches, sidesteps
 * every projectile and four in ten blows, terrifies weak monsters, grows vines to grab, drag and lash its prey or to
 * swing up to it, sprays venom from its palms and calls monsters of every kind to fight for it.
 */
public class DryoskelEntity extends Monster {
    public final AnimationState deathAnimation = new AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.DRYOSKEL, deathAnimation); }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WARDEN_DEATH; }

    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DODGE = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OVERCHARGED = SynchedEntityData.defineId(DryoskelEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int ABSORB = 1, VINES = 2, SUMMON = 3, JET = 4, SWING = 5, ABILITY_COUNT = 6;
    public static final int DODGE_LEFT = 1, DODGE_RIGHT = 2, DODGE_BACK = 3, DODGE_FORWARD = 4, DODGE_JUMP = 5;
    static final int ABSORB_RADIUS = 15, ABSORB_START = 10, ABSORB_END = 50, ABSORB_CAST = 60, OVERCHARGE_PLANTS = 30, OVERCHARGE_TICKS = 300;
    static final int JET_START = 15, JET_END = 65, JET_CAST = 72, SWING_TICKS = 30, DODGE_TICKS = 12, DODGE_JUMP_TICKS = 30;
    static final double JET_RANGE = 24, MELEE_DODGE_CHANCE = 0.4;
    static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.35F, 0.9F, 0.15F), 1.6F),
            SAP = new DustParticleOptions(new Vector3f(0.25F, 0.55F, 0.12F), 1.2F);
    private static final ResourceLocation OVERCHARGE_SPEED = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "dryoskel_overcharge");

    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState(),
            castAnimation = new AnimationState(), dodgeAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_12);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[ABILITY_COUNT];
    private int castTicks, globalCooldown = 40, meleeAnimationTicks, lastHurtSound = -100, overchargeTicks, dodgeTicks, dodgeCooldown, shownCast, shownDodge;
    private long nextBreak;
    private int idleTicks, chaseTicks;
    static final double SENSE_RANGE = 32;
    private List<BlockPos> absorbQueue = new ArrayList<>();
    private int absorbed;
    private Vec3 swingStart, swingEnd, swingAnchor;
    private Vec3 dodgeVelocity;

    public DryoskelEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 650; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1250).add(Attributes.ATTACK_DAMAGE, 90)
                .add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, 0.43).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(DODGE, 0); builder.define(OVERCHARGED, false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> cast() == 0 && dodgeKind() == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
        });
    }

    public int cast() { return entityData.get(CAST); }
    public boolean isCasting() { return cast() != 0; }
    public int dodgeKind() { return entityData.get(DODGE); }
    /** After Massive Absorption with enough plants: double skill damage and 50% more speed for 15 s. */
    public boolean isOvercharged() { return entityData.get(OVERCHARGED); }
    float skill(String name) { return Config.DRYOSKEL.skill(name) * (isOvercharged() ? 2 : 1); }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    /** Leaves, logs and other plants never stop its claws: only stone, earth and the like do. */
    private boolean clearAttackPath(LivingEntity target) {
        BlockHitResult hit = level().clip(new ClipContext(position().add(0, 2, 0), target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || isPlant(level().getBlockState(hit.getBlockPos()));
    }
    /** Poisonous Touch: everything Dryoskel hurts is also poisoned. */
    public boolean harm(LivingEntity victim, float damage) {
        boolean hit = victim.hurt(damageSources().mobAttack(this), damage);
        if (hit && Config.DRYOSKEL.passive("poison_touch")) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this);
        return hit;
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        playSound(SoundEvents.ZOGLIN_ATTACK, 2, 0.5F);
        chaseTicks = 0;
        return harm(victim, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 22; } else super.handleEntityEvent(event);
    }

    // --- Positions in the world ---
    Vec3 local(double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), side = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(side.scale(right)).add(0, up, 0).add(ahead.scale(forward));
    }
    Vec3 palm(boolean right) { return local(right ? -1.1 : 1.1, 2.3, 1.2); }
    Vec3 heart() { return local(0, 3.2, 0.4); }

    // --- Ritual emergence (0.36.0) ---
    public static final int EMERGE_TICKS = 50;
    private Vec3 emergeSurface;
    private int emergeTicks;
    /** Called by the Poisoned Sapling ritual: it starts buried under the altar and tears its way up out of the soil. */
    public void beginEmergence(ServerPlayer player) {
        emergeSurface = position(); emergeTicks = EMERGE_TICKS;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(emergeSurface.add(0, -getBbHeight() - 1, 0));
        getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID()); setTarget(player);
    }
    public boolean isEmerging() { return emergeTicks > 0; }
    private void tickEmergence(ServerLevel server) {
        getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
        double depth = (getBbHeight() + 1) * --emergeTicks / (double) EMERGE_TICKS;
        setPos(emergeSurface.add(0, -depth, 0)); hurtMarked = true;
        Vec3 s = emergeSurface;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), s.x, s.y + 0.2, s.z, 14, 1.4, 0.2, 1.4, 0.15);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), s.x, s.y + 0.2, s.z, 6, 1.2, 0.2, 1.2, 0.1);
        server.sendParticles(VENOM, s.x, s.y + 0.4, s.z, 6, 1.5, 0.3, 1.5, 0);
        if (emergeTicks % 10 == 0) { playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.WARDEN_DIG, 2, 0.6F); }
        if (emergeTicks == 0) { setPos(emergeSurface); emergeSurface = null; noPhysics = false; setNoGravity(false); globalCooldown = 40; }
    }

    // --- Main loop ---
    @Override public void tick() {
        if (isCasting() || dodgeTicks > 0) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
        if (isCasting() && swingStart == null) setDeltaMovement(0, getDeltaMovement().y, 0);
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (emergeTicks > 0 && emergeSurface != null) { tickEmergence(server); return; }
        if (tickCount % 20 == 0) heal(Config.DRYOSKEL.regeneration());
        if (overchargeTicks > 0 && --overchargeTicks == 0) setOvercharged(false);
        if (dodgeCooldown > 0) dodgeCooldown--;
        tickDodge();
        if (Config.DRYOSKEL.passive("supernatural_sense")) senseProjectiles(server);
        if (Config.DRYOSKEL.passive("monstrous_supremacy") && tickCount % 10 == 0) DryoskelRules.terrify(this, server);
        if (Config.DRYOSKEL.passive("plant_absorption") && tickCount % 40 == 0) graze(server);
        if (tickCount % 20 == 0) hunt(server);
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (isCasting()) { tickCast(server, target); return; }
        if (target == null) { if (!isNoAi() && dodgeTicks == 0) prowl(); return; }
        idleTicks = 0; chaseTicks++;
        if (isNoAi() || dodgeTicks > 0) return;
        breakthrough(server, target);
        if (globalCooldown > 0 || tickCount % 10 != 0) return;
        if (BossTargeting.validVictim(this, target)) chooseAbility(server, target);
    }
    private void clientTick() {
        idleAnimation.animateWhen(!walkAnimation.isMoving() && !isCasting(), tickCount);
        if (cast() != shownCast) { shownCast = cast(); if (shownCast != 0) castAnimation.start(tickCount); else castAnimation.stop(); }
        if (dodgeKind() != shownDodge) { shownDodge = dodgeKind(); if (shownDodge != 0) dodgeAnimation.start(tickCount); }
        if (--meleeAnimationTicks <= 0) attackAnimation.stop();
        // Spores drifting off the moss, sap dripping, and a green glow pulsing from the heart.
        if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, getRandomX(0.8), getY() + 1 + random.nextDouble() * 3, getRandomZ(0.8), 0, 0, 0);
        if (random.nextInt(5) == 0) level().addParticle(SAP, getRandomX(0.7), getY() + 0.5 + random.nextDouble() * 3, getRandomZ(0.7), 0, -0.05, 0);
        if (isOvercharged() && random.nextInt(2) == 0) level().addParticle(VENOM, getRandomX(1.2), getY() + random.nextDouble() * getBbHeight(), getRandomZ(1.2), 0, 0.05, 0);
    }

    // --- Finding prey ---
    /**
     * Picks prey like the other bosses, but prefers what it can actually catch: weak monsters flee from it (Monstrous
     * Supremacy), so they only count when nothing else is around, and a weakling chased for 10 s without a hit is dropped
     * for anything better. Players come first.
     */
    private void hunt(ServerLevel server) {
        if (isNoAi()) return;
        if (BossTargeting.afraid(this)) { setTarget(null); return; }
        BossTargeting.validateCurrent(this);
        if (BossTargeting.switchToVisiblePlayer(this, server)) return;
        LivingEntity current = getTarget();
        boolean stale = current != null && DryoskelRules.weakling(current) && chaseTicks > 200 && !BossTargeting.isAggressor(this, current);
        if (current != null && !DryoskelRules.weakling(current) || current != null && !stale && chaseTicks < 200) return;
        LivingEntity best = null; double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BossTargeting.TRACKING_RANGE), e -> BossTargeting.canTrack(this, e))) {
            if (candidate == current && stale) continue;
            double score = distanceTo(candidate) + (DryoskelRules.weakling(candidate) ? 48 : 0) - (candidate instanceof net.minecraft.world.entity.player.Player ? 8 : 0);
            if (score < bestScore) { bestScore = score; best = candidate; }
        }
        if (best != null && best != current) { setTarget(best); chaseTicks = 0; }
    }
    /** With nothing to hunt it does not stand still: it roams the woods nearby, sniffing for prey. */
    private void prowl() {
        chaseTicks = 0;
        if (++idleTicks < 100 || !getNavigation().isDone() || tickCount % 20 != 0) return;
        double angle = random.nextDouble() * Math.PI * 2, distance = 8 + random.nextDouble() * 12;
        Vec3 goal = position().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        if (level() instanceof ServerLevel server) {
            Vec3 landing = BossMovement.nearbyLanding(server, this, goal);
            if (landing != null) goal = landing;
        }
        if (BossTargeting.nearPlayers(this, goal)) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.6);
    }

    // --- Ability selection ---
    private void chooseAbility(ServerLevel server, LivingEntity target) {
        double distance = distanceTo(target);
        boolean visible = hasLineOfSight(target);
        boolean above = target.getY() - getY() > 4 && Math.hypot(target.getX() - getX(), target.getZ() - getZ()) < 24;
        if (above && ready(SWING) && (getNavigation().isDone() || !getNavigation().isInProgress() || random.nextFloat() < 0.5F) && startSwing(server, target)) return;
        if (getHealth() < getMaxHealth() * 0.7F && ready(ABSORB) && random.nextFloat() < 0.4) begin(ABSORB, 600);
        else if (distance <= JET_RANGE - 4 && visible && ready(JET) && random.nextFloat() < 0.35) begin(JET, 240);
        else if (distance <= 18 && ready(VINES) && random.nextFloat() < 0.4) begin(VINES, 200);
        else if (ready(SUMMON) && DryoskelRules.minionCount(this, server) < 4 && random.nextFloat() < 0.15) begin(SUMMON, 900);
        else if (ready(ABSORB) && random.nextFloat() < 0.08) begin(ABSORB, 600);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0);
        if (ability == SUMMON || ability == ABSORB) playSound(SoundEvents.WARDEN_ROAR, 3, 0.55F);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = cast();
        if (ability == SWING) { tickSwing(server); return; }
        if (ability == ABSORB) { tickAbsorb(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (ability) {
            case VINES -> {
                if (castTicks < 12) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), getX(), getY() + 0.1, getZ(), 6, 1.5, 0.1, 1.5, 0.1);
                if (castTicks == 12) wildVines(server, target);
                if (castTicks >= 26) endCast();
            }
            case SUMMON -> {
                if (castTicks < 25 && castTicks % 3 == 0) server.sendParticles(VENOM, getX(), getY() + 3, getZ(), 10, 2, 1.5, 2, 0);
                if (castTicks == 25) DryoskelRules.summon(this, server, target);
                if (castTicks >= 44) endCast();
            }
            case JET -> {
                if (castTicks < JET_START) { gather(server, palm(true)); gather(server, palm(false)); }
                if (castTicks == JET_START) playSound(SoundEvents.WITCH_DRINK, 3, 0.5F);
                if (castTicks >= JET_START && castTicks <= JET_END) jets(server, target);
                if (castTicks >= JET_CAST) endCast();
            }
            default -> endCast();
        }
    }
    void endCast() { finishSwing(); entityData.set(CAST, 0); globalCooldown = 20; absorbQueue.clear(); }
    private void faceTarget(LivingEntity target) {
        Vec3 direction = target.position().subtract(position());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    List<LivingEntity> victimsAround(ServerLevel server, LivingEntity target, double radius, int max) {
        List<LivingEntity> list = new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && BossTargeting.validVictim(this, e) && e.distanceToSqr(this) <= 24 * 24));
        list.sort(Comparator.comparingDouble(a -> a.distanceToSqr(target)));
        list.add(0, target);
        return list.size() > max ? list.subList(0, max) : list;
    }
    private void gather(ServerLevel server, Vec3 at) {
        for (int i = 0; i < 2; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = at.add(dir.scale(1.5)), v = dir.scale(-0.22);
            server.sendParticles(VENOM, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1);
        }
    }

    // --- Plants ---
    /** Any living plant: grass, flowers, crops, saplings, bushes (berries too), cacti, cane, bamboo, vines, leaves, logs, moss. */
    public static boolean isPlant(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS) || block instanceof BushBlock || block instanceof CactusBlock || block instanceof SugarCaneBlock
                || block instanceof BambooStalkBlock || block instanceof VineBlock || block instanceof GrowingPlantBlock
                || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.MUSHROOM_STEM)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.LILY_PAD) || state.is(Blocks.BAMBOO_SAPLING)
                || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.BIG_DRIPLEAF) || state.is(Blocks.BIG_DRIPLEAF_STEM);
    }
    /** Drains one plant block: soil plants leave bare dirt, water plants leave water, everything else leaves nothing. */
    static boolean drain(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        if (!isPlant(state) || server.getBlockEntity(pos) != null) return false;
        BlockState after = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) ? Blocks.DIRT.defaultBlockState()
                : !state.getFluidState().isEmpty() || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        server.setBlock(pos, after, 3);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
        server.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        return true;
    }
    /** Vegetal Absorption (passive): every 2 s one nearby plant withers and nearby animals weaken, all of it healing Dryoskel. */
    private void graze(ServerLevel server) {
        BlockPos center = blockPosition();
        for (int attempt = 0; attempt < 40; attempt++) {
            BlockPos pos = center.offset(random.nextInt(13) - 6, random.nextInt(7) - 3, random.nextInt(13) - 6);
            if (drain(server, pos)) { heal(4); sapStream(server, Vec3.atCenterOf(pos)); break; }
        }
        for (Animal animal : server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(6), a -> a.isAlive() && !DryoskelRules.serves(a, this))) {
            if (animal.hurt(damageSources().indirectMagic(this, this), 1)) { heal(2); sapStream(server, animal.position().add(0, animal.getBbHeight() / 2, 0)); }
        }
    }
    /** A thin stream of green motes from a drained plant or animal into the heart. */
    private void sapStream(ServerLevel server, Vec3 from) {
        Vec3 to = heart(), step = to.subtract(from);
        for (int i = 0; i <= 6; i++) {
            Vec3 p = from.add(step.scale(i / 6.0));
            server.sendParticles(VENOM, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    // --- Massive Absorption ---
    private void tickAbsorb(ServerLevel server) {
        if (castTicks == ABSORB_START) {
            absorbQueue = plantsAround(server, blockPosition(), ABSORB_RADIUS); absorbed = 0;
        }
        if (castTicks > ABSORB_START && castTicks <= ABSORB_END && !absorbQueue.isEmpty()) {
            // The withering spreads outward from Dryoskel like a wave over the 2 s.
            int share = (int) Math.ceil(absorbQueue.size() / (double) (ABSORB_END - castTicks + 1));
            for (int i = 0; i < share && !absorbQueue.isEmpty(); i++) {
                BlockPos pos = absorbQueue.remove(0);
                if (drain(server, pos)) { absorbed++; heal(Config.DRYOSKEL.skill("absorption_heal")); if (absorbed % 6 == 0) sapStream(server, Vec3.atCenterOf(pos)); }
            }
            for (Animal animal : server.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(ABSORB_RADIUS), a -> a.isAlive() && !DryoskelRules.serves(a, this)))
                if (castTicks % 10 == 0 && animal.hurt(damageSources().indirectMagic(this, this), 4)) heal(8);
        }
        if (castTicks % 4 == 0) server.sendParticles(VENOM, getX(), getY() + 3, getZ(), 12, 2.5, 2, 2.5, 0.02);
        if (castTicks == ABSORB_END + 1) {
            if (absorbed >= OVERCHARGE_PLANTS) {   // enough of the jungle drunk: overcharge
                setOvercharged(true); overchargeTicks = OVERCHARGE_TICKS;
                playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.6F);
                server.sendParticles(VENOM, getX(), getY() + 3, getZ(), 80, 2, 2.5, 2, 0.2);
            }
        }
        if (castTicks >= ABSORB_CAST) endCast();
    }
    /** Every plant block within the radius, nearest first. */
    static List<BlockPos> plantsAround(ServerLevel server, BlockPos center, int radius) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (pos.distSqr(center) > radius * radius || !server.hasChunkAt(pos)) continue;
            if (isPlant(server.getBlockState(pos))) found.add(pos.immutable());
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        return found;
    }
    public int absorbedPlants() { return absorbed; }
    void setOvercharged(boolean on) {
        entityData.set(OVERCHARGED, on);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(OVERCHARGE_SPEED);
        if (on) speed.addTransientModifier(new AttributeModifier(OVERCHARGE_SPEED, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else overchargeTicks = 0;
    }

    // --- Wild Vine ---
    /** Up to four vines burst from the ground around Dryoskel: each grabs and squeezes, drags, or lashes a victim. */
    void wildVines(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 4);
        int count = Math.min(4, Math.max(victims.size(), 2 + random.nextInt(3)));
        for (int i = 0; i < count; i++) {
            LivingEntity victim = victims.get(i % victims.size());
            var vine = UCDM.DRYOSKEL_VINE.get().create(server); if (vine == null) continue;
            double angle = Math.toRadians(yBodyRot) + (i - (count - 1) / 2.0) * 0.9;
            Vec3 root = position().add(-Math.sin(angle) * 2.2, 0.05, Math.cos(angle) * 2.2);
            int mode = i == 0 ? DryoskelVineEntity.GRAB : random.nextInt(3);
            vine.setup(this, victim, mode, skill("wild_vine"), skill("vine_squeeze"));
            vine.moveTo(root.x, root.y, root.z);
            server.addFreshEntity(vine);
        }
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F); playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.6F);
    }

    // --- Poison Jet ---
    void jets(ServerLevel server, LivingEntity target) {
        var victims = victimsAround(server, target, 10, 2);
        for (int hand = 0; hand < 2; hand++) {
            LivingEntity victim = victims.get(Math.min(hand, victims.size() - 1));
            Vec3 from = palm(hand == 0), aim = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
            BlockHitResult block = server.clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean clear = block.getType() == HitResult.Type.MISS && from.distanceToSqr(aim) <= JET_RANGE * JET_RANGE;
            Vec3 end = clear ? aim : block.getLocation();
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128, new ElectroniteArcPayload(getId(), ElectroniteArcPayload.POISON_JET,
                    hand == 0 ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, clear ? victim.getId() : -1, from, end, 3));
            if (clear) { victim.invulnerableTime = 0; harm(victim, skill("poison_jet")); }   // ignores i-frames: every tick lands
            if (castTicks % 2 == 0) server.sendParticles(VENOM, end.x, end.y, end.z, 5, 0.3, 0.3, 0.3, 0.1);
        }
    }

    // --- Vine swing: climbing up to prey out of reach, like a spider on a thread ---
    boolean startSwing(ServerLevel server, LivingEntity target) {
        Vec3 landing = BossMovement.nearbyLanding(server, this, target.position());
        if (landing == null || landing.y - getY() < 3) return false;
        // Anchor: a solid block over the landing (a ceiling, a tree, a wall top), or the edge it lands on.
        Vec3 up = landing.add(0, 1, 0);
        BlockHitResult ceiling = server.clip(new ClipContext(up, up.add(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        swingAnchor = ceiling.getType() == HitResult.Type.BLOCK ? ceiling.getLocation() : landing.add(0, 6, 0);
        swingStart = position(); swingEnd = landing;
        begin(SWING, 100);
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.CAVE_VINES_PLACE, 3, 0.5F);
        return true;
    }
    private void tickSwing(ServerLevel server) {
        if (swingStart == null) { endCast(); return; }
        double t = Math.min(1, castTicks / (double) SWING_TICKS), eased = t * t * (3 - 2 * t);
        Vec3 flat = swingStart.lerp(swingEnd, eased);
        double y = Mth.lerp(eased, swingStart.y, swingEnd.y) + Math.sin(Math.PI * t) * 3;   // the arc of the swing
        setPos(flat.x, y, flat.z); setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        Vec3 dir = swingEnd.subtract(swingStart);
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        if (castTicks % 2 == 0) PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 128,
                new ElectroniteArcPayload(getId(), ElectroniteArcPayload.VINE_ROPE, ElectroniteArcPayload.RIGHT_HAND, -1, palm(true), swingAnchor, 3));
        if (castTicks >= SWING_TICKS) { finishSwing(); entityData.set(CAST, 0); globalCooldown = 10; }
    }
    private void finishSwing() {
        if (swingStart == null) return;
        if (castTicks >= SWING_TICKS / 2 && swingEnd != null) setPos(swingEnd);
        swingStart = null; swingEnd = null; swingAnchor = null;
        noPhysics = false; setNoGravity(false); fallDistance = 0;
    }
    public boolean isSwinging() { return swingStart != null; }

    // --- Supernatural Sense ---
    /** Projectiles heading for it are seen coming: it dodges before they arrive (impacts are also always refused). */
    private void senseProjectiles(ServerLevel server) {
        if (dodgeTicks > 0 || isSwinging()) return;
        AABB body = getBoundingBox().inflate(0.6);
        for (Projectile projectile : server.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(10), p -> p.isAlive() && p.getOwner() != this
                && !(p.getOwner() instanceof LivingEntity owner && DryoskelRules.serves(owner, this)))) {   // its minions' shots are not threats
            Vec3 velocity = projectile.getDeltaMovement();
            if (velocity.lengthSqr() < 0.04) continue;
            Vec3 from = projectile.position(), to = from.add(velocity.scale(8));
            if (body.contains(from) || body.clip(from, to).isPresent()) { dodgeFrom(velocity); return; }
        }
    }
    /** A dodge away from a threat moving with {@code incoming} velocity (or from a blow when null). */
    public void dodgeFrom(Vec3 incoming) {
        if (level().isClientSide || dodgeCooldown > 0 || isSwinging() || !isAlive()) return;
        Vec3 forward = Vec3.directionFromRotation(0, yBodyRot), left = Vec3.directionFromRotation(0, yBodyRot - 90);
        List<Integer> options = new ArrayList<>(List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_BACK, DODGE_FORWARD, DODGE_JUMP));
        if (incoming != null) {   // sidestep across a projectile's path rather than along it
            Vec3 flat = incoming.multiply(1, 0, 1);
            if (flat.lengthSqr() > 0.01 && Math.abs(flat.normalize().dot(forward)) > 0.7) options = List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_LEFT, DODGE_RIGHT, DODGE_JUMP);
            else options = List.of(DODGE_BACK, DODGE_FORWARD, DODGE_JUMP);
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            int kind = options.get(random.nextInt(options.size()));
            Vec3 direction = switch (kind) {
                case DODGE_LEFT -> left; case DODGE_RIGHT -> left.scale(-1); case DODGE_BACK -> forward.scale(-1);
                case DODGE_FORWARD -> forward; default -> Vec3.ZERO;
            };
            if (kind != DODGE_JUMP && !level().noCollision(this, getBoundingBox().move(direction.scale(2.6)).deflate(0.01))) continue;
            startDodge(kind, direction);
            return;
        }
        startDodge(DODGE_JUMP, Vec3.ZERO);
    }
    private void startDodge(int kind, Vec3 direction) {
        entityData.set(DODGE, kind);
        dodgeTicks = kind == DODGE_JUMP ? DODGE_JUMP_TICKS : DODGE_TICKS; dodgeCooldown = dodgeTicks + 4;
        dodgeVelocity = direction.scale(0.32);
        if (kind == DODGE_JUMP) setNoGravity(true);
        playSound(SoundEvents.AZALEA_LEAVES_BREAK, 2, 0.5F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1, getZ(), 20, 1, 1, 1, 0.05);
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        int total = dodgeKind() == DODGE_JUMP ? DODGE_JUMP_TICKS : DODGE_TICKS, elapsed = total - dodgeTicks;
        if (dodgeKind() == DODGE_JUMP) {
            // A slow-motion leap: rises and falls over 1.5 s (about 2.5 blocks), drifting gently.
            double vy = 0.33 * (1 - 2.0 * elapsed / total);
            setDeltaMovement(getDeltaMovement().x * 0.8, vy, getDeltaMovement().z * 0.8);
        } else {
            double fade = 1 - elapsed / (double) total;
            setDeltaMovement(dodgeVelocity.x * (0.6 + fade), getDeltaMovement().y, dodgeVelocity.z * (0.6 + fade));
        }
        hurtMarked = true;
        if (--dodgeTicks == 0) { if (dodgeKind() == DODGE_JUMP) setNoGravity(false); entityData.set(DODGE, 0); fallDistance = 0; }
    }
    public boolean isDodging() { return dodgeTicks > 0; }

    // --- Breaking through to the target ---
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1);
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        AABB ahead = getBoundingBox().expandTowards(direction.scale(1.2));
        if (server.noCollision(this, ahead.deflate(0.00001)) && (clearAttackPath(target) || getNavigation().isInProgress())) return;
        nextBreak = server.getGameTime() + 15;
        AABB cut = getBoundingBox().expandTowards(direction.scale(2)).inflate(0.3, 0, 0.3);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 40) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) { level().broadcastEntityEvent(this, (byte) 4); server.sendParticles(SAP, getX(), getY() + 2, getZ(), 20, 1, 1, 1, 0.1); }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (emergeTicks > 0 && !source.is(DamageTypes.GENERIC_KILL)) return false;   // untouchable while it climbs out
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity(), direct = source.getDirectEntity();
        // Its own skills, vines and the monsters it controls never hurt it.
        if (attacker == this || direct instanceof DryoskelVineEntity || attacker instanceof LivingEntity living && DryoskelRules.serves(living, this)) return false;
        if (Config.DRYOSKEL.passive("immunities") && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypes.SWEET_BERRY_BUSH))) return false;
        if (!level().isClientSide && Config.DRYOSKEL.passive("supernatural_sense")) {
            if (direct instanceof Projectile projectile) { dodgeFrom(projectile.getDeltaMovement()); return false; }   // every projectile
            if (attacker instanceof LivingEntity && direct == attacker && !source.is(DamageTypeTags.IS_PROJECTILE) && random.nextDouble() < MELEE_DODGE_CHANCE && !isSwinging()) {
                dodgeFrom(null); return false;   // four blows in ten never land
            }
        }
        boolean hit = super.hurt(source, damage); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    /** Supernatural Sense: within 32 blocks it feels its prey through leaves, trees and walls; further away it needs to see it. */
    @Override public boolean hasLineOfSight(Entity target) {
        return target.level() == level() && distanceToSqr(target) <= SENSE_RANGE * SENSE_RANGE || BossTargeting.canSee(this, target);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.DRYOSKEL.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.DRYOSKEL.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    /** A zoglin's grunt and a warden's cry, both played very slow and deep. */
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ZOGLIN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WARDEN_HURT; }
    @Override public float getVoicePitch() { return 0.42F + random.nextFloat() * 0.06F; }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 2.4F; }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount - lastHurtSound < 20) return;
        lastHurtSound = tickCount; playSound(getHurtSound(source), getSoundVolume(), getVoicePitch());
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "dryoskel"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) {
        pursuit.clear(); if (reason.shouldDestroy()) finishSwing(); if (dodgeKind() == DODGE_JUMP) setNoGravity(false);
        bossBar.removeAllPlayers(); super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown); tag.putInt("Overcharge", overchargeTicks);
        if (emergeSurface != null) {
            tag.putInt("EmergeTicks", emergeTicks);
            tag.putDouble("EmergeX", emergeSurface.x); tag.putDouble("EmergeY", emergeSurface.y); tag.putDouble("EmergeZ", emergeSurface.z);
        }
        if (swingEnd != null) { tag.putDouble("SwingX", swingEnd.x); tag.putDouble("SwingY", swingEnd.y); tag.putDouble("SwingZ", swingEnd.z); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        if (tag.getInt("Overcharge") > 0) { setOvercharged(true); overchargeTicks = tag.getInt("Overcharge"); }
        emergeTicks = tag.getInt("EmergeTicks");
        if (emergeTicks > 0) { emergeSurface = new Vec3(tag.getDouble("EmergeX"), tag.getDouble("EmergeY"), tag.getDouble("EmergeZ")); setNoGravity(true); noPhysics = true; }
        if (tag.contains("SwingX")) { setPos(tag.getDouble("SwingX"), tag.getDouble("SwingY"), tag.getDouble("SwingZ")); setNoGravity(false); noPhysics = false; }
    }
}
