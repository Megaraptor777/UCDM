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
import net.minecraft.world.entity.AnimationState;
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

public class PenasydEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.PENASYD, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.PENASYD_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(PenasydEntity.class, EntityDataSerializers.INT);
    public static final int SANDSTORM = 1, SPEARS = 2, GOLD_BEAM = 3, SAND_WORM = 4, GREED_WEB = 5, GREED = 6;
    private static final TagKey<Biome> DESERTS = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "deserts"));
    public final AnimationState idleAnimation = new AnimationState(), attackAnimation = new AnimationState();
    /** Client: restarted whenever a skill begins, so each skill animation (PenasydSkillAnimation) plays from its start. */
    public final AnimationState skillAnimation = new AnimationState();
    private int shownCast;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final int[] cooldowns = new int[7];
    private final ArrayList<UUID> spears = new ArrayList<>();
    private int castTicks, globalCooldown = 60, meleeAnimationTicks, blockedTicks;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progress = Double.NaN;
    private Vec3 burrowStart, burrowEnd;
    private boolean burrowWasNoGravity;
    private Vec3 ritualSurface;
    private int ritualEmergenceTicks;

    public void beginRitualEmergence(ServerPlayer player) {
        ritualSurface = position(); ritualEmergenceTicks = 40;
        setNoGravity(true); noPhysics = true; setDeltaMovement(Vec3.ZERO);
        setPos(ritualSurface.add(0, -getBbHeight() - 1, 0));
        getPersistentData().putUUID("UcdmRevealedAggressor", player.getUUID()); setTarget(player);
    }

    public PenasydEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 500; Config.initialize(this); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ATTACK_DAMAGE, 80)
                .add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE).add(Attributes.STEP_HEIGHT, 2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) { return isTimeToAttack() && withinReach(target) && clearAttackPath(target); }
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
    /** The skill being cast (0 when none), synced to the client for its animation. */
    public int cast() { return entityData.get(CAST); }
    public Vec3 armEmitter(int arm, float partial) { return PenasydArmGeometry.worldPosition(this, arm, partial); }
    @Override public boolean isPushable() { return !isChanneling() && super.isPushable(); }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        return victim.hurt(damageSources().mobAttack(this), scaledDamage((float) getAttributeValue(Attributes.ATTACK_DAMAGE)));
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; } else super.handleEntityEvent(event);
    }
    @Override public void tick() {
        if (isChanneling()) {
            getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            setDeltaMovement(0, burrowStart != null ? 0 : getDeltaMovement().y, 0);
        }
        super.tick();
        if (level().isClientSide) {
            idleAnimation.animateWhen(!walkAnimation.isMoving() || isChanneling(), tickCount);
            if (cast() != shownCast) { shownCast = cast(); if (shownCast != 0) skillAnimation.start(tickCount); else skillAnimation.stop(); }
            if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuit.clear(); finishBurrow(); return; }
        ServerLevel server = (ServerLevel) level();
        if (ritualEmergenceTicks > 0 && ritualSurface != null) {
            getNavigation().stop(); setDeltaMovement(Vec3.ZERO);
            double depth = (getBbHeight() + 1) * --ritualEmergenceTicks / 40.0;
            setPos(ritualSurface.add(0, -depth, 0)); hurtMarked = true;
            server.sendParticles(LightAreaEffects.GOLD, ritualSurface.x, ritualSurface.y + 0.25, ritualSurface.z, 15, 1.5, 0.2, 1.5, 0.03);
            if (ritualEmergenceTicks == 0) { setPos(ritualSurface); ritualSurface = null; noPhysics = false; setNoGravity(false); globalCooldown = 40; }
            return;
        }
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) { heal(Config.PENASYD.regeneration()); BossTargeting.acquire(this, server); }
        BossTargeting.validateCurrent(this);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (BossTargeting.afraid(this)) { endCast(); return; }
        if (!isNoAi() && target != null) recoverObstacle(server, target);
        if (isChanneling()) { tickCast(server, target); return; }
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
        entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown;
        getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); setDeltaMovement(0, getDeltaMovement().y, 0);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        if (entityData.get(CAST) == SAND_WORM && burrowStart != null) { tickBurrow(); return; }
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
            case SANDSTORM -> { if (castTicks == 20) sandstorm(server, target); }
            case SPEARS -> {
                if (castTicks == 10) manifestSpears(server);
                if (castTicks >= 25 && (castTicks - 25) % 8 == 0) releaseSpear(server, target, (castTicks - 25) / 8);
            }
            case GOLD_BEAM -> {
                if (castTicks == 20) EnergyBeams.startSound(this, 1.15F);
                if (castTicks >= 20 && castTicks <= 100) goldenBeam(server, target);
            }
            case SAND_WORM -> { if (castTicks == 10) startBurrow(server, target); }
            case GREED_WEB -> { if (castTicks == 20) greedWeb(server); }
        }
        int duration = entityData.get(CAST) == GOLD_BEAM ? 110 : entityData.get(CAST) == SPEARS ? 25 + Math.max(0, spears.size() - 1) * 8 + 12 : 40;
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
    void releaseSpear(ServerLevel server, LivingEntity target, int index) {
        if (index >= spears.size()) return;
        var entity = server.getEntity(spears.get(index));
        if (entity instanceof GoldSpearEntity spear && spear.isStaged()) {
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
    private void tickBurrow() {
        double depth = getBbHeight() + 1;
        if (castTicks <= 25) setPos(burrowStart.add(0, -depth * (castTicks - 10) / 15.0, 0));
        else setPos(burrowEnd.add(0, -depth * (40 - Math.min(40, castTicks)) / 15.0, 0));
        setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        if (level() instanceof ServerLevel server) server.sendParticles(LightAreaEffects.GOLD, getX(), Math.max(burrowStart.y, getY()) + 0.5, getZ(), 10, 1, 0.2, 1, 0.03);
        if (castTicks >= 40) { setPos(burrowEnd); endCast(); }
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
        globalCooldown = tag.getInt("GlobalCooldown"); int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= 6) entityData.set(CAST, ability); castTicks = tag.getInt("CastTicks");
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
