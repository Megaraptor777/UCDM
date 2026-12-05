package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.ChromaticBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class MonochromaticEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.MONOCHROMATIC, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.MONOCHROMATIC_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHIELD = SynchedEntityData.defineId(MonochromaticEntity.class, EntityDataSerializers.BOOLEAN);
    static final int CHROMATIC = 1, SOLAR_BURST = 2, LIGHT_SPEED = 3, TELEPORT = 4, THERMAL_SHIELD = 5, STAR_METEOR = 6, GLARE = 7;
    public final AnimationState flyAnimation = new AnimationState(), attackAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    private final BossPursuitActivity pursuit = new BossPursuitActivity();
    private final ArrayDeque<BlockPos> destruction = new ArrayDeque<>();
    private final int[] cooldowns = new int[8];
    private int castTicks, globalCooldown = 60, shieldTicks, glareTicks, sunlightTicks, meleeCooldown, meleeAnimationTicks, blockedTicks;
    private long obstacleCheck = Long.MIN_VALUE, nextBreak;
    private double progressDistance = Double.NaN;

    public MonochromaticEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setNoGravity(true); setPersistenceRequired(); xpReward = 4000;
        Config.initialize(this);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 13000).add(Attributes.ATTACK_DAMAGE, 1100)
                .add(Attributes.ARMOR, 80).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(SHIELD, false); }
    @Override protected void registerGoals() { }
    public boolean isCastingBeam() { return entityData.get(CAST) == CHROMATIC; }
    public boolean isShielded() { return entityData.get(SHIELD); }
    public Vec3 armEmitter(boolean right, float partialTick) { return MonochromaticArmGeometry.worldPosition(this, right, partialTick); }
    @Override public void tick() {
        flyAnimation.animateWhen(isAlive(), tickCount); setNoGravity(true); super.tick();
        if (level().isClientSide) {
            yBodyRot = getYRot();
            if (isCastingBeam()) attackAnimation.stop();
            else if (entityData.get(CAST) != 0) attackAnimation.startIfStopped(tickCount);
            else if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuit.clear(); return; }
        ServerLevel server = (ServerLevel) level(); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        sunlightTicks = underSun() ? sunlightTicks + 1 : 0;
        if (tickCount % 20 == 0) heal(Config.MONOCHROMATIC.passive("solar_regeneration") && underSun() ? 300 : Config.MONOCHROMATIC.regeneration());
        if (shieldTicks > 0 && --shieldTicks == 0) entityData.set(SHIELD, false);
        if (glareTicks > 0) { if (tickCount % 5 == 0) blindLookingCreatures(server); glareTicks--; }
        setGlowingTag(shieldTicks > 0 || glareTicks > 0);
        LightAreaEffects.breakBatch(server, this, destruction, 1024);
        if (meleeCooldown > 0) meleeCooldown--;
        if (globalCooldown > 0) globalCooldown--;
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        BossTargeting.validateCurrent(this); if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        LivingEntity target = getTarget(); pursuit.update(this, target);
        if (target != null && !isNoAi()) recoverObstacle(server, target);
        if (entityData.get(CAST) != 0) { tickCast(server, target); return; }
        if (target == null || isNoAi() || !BossTargeting.validVictim(this, target)) return;
        faceTarget(target); flyToward(server, target, 0.5);
        if (meleeCooldown == 0 && withinReach(target)) { doHurtTarget(target); meleeCooldown = 20; }
        if (tickCount % 10 == 0 && globalCooldown == 0) chooseAbility(target);
    }
    public boolean underSun() {
        BlockPos top = BlockPos.containing(getX(), getBoundingBox().maxY + 1, getZ());
        return level().dimensionType().hasSkyLight() && level().isDay() && level().canSeeSky(top) && !level().isRaining();
    }
    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(3).intersects(target.getBoundingBox()) && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2);
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        level().broadcastEntityEvent(this, (byte) 4);
        boolean hit = super.doHurtTarget(victim); if (hit) MonochromaticSupremacy.flee(victim, this); return hit;
    }
    @Override public void handleEntityEvent(byte event) {
        if (event == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; } else super.handleEntityEvent(event);
    }
    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if ((distance > 40 || !super.hasLineOfSight(target)) && ready(TELEPORT) && random.nextFloat() < 0.35) begin(TELEPORT, 180);
        else if ((distance > 20 || target.isFallFlying()) && ready(LIGHT_SPEED) && random.nextFloat() < 0.7) begin(LIGHT_SPEED, 160);
        else if (underSun() && sunlightTicks >= 60 && ready(THERMAL_SHIELD) && random.nextFloat() < 0.2) begin(THERMAL_SHIELD, 400);
        else if (distance <= 20 && ready(SOLAR_BURST) && random.nextFloat() < 0.3) begin(SOLAR_BURST, 300);
        else if (distance <= 128 && ready(STAR_METEOR) && random.nextFloat() < 0.15) begin(STAR_METEOR, 800);
        else if (distance <= 60 && ready(GLARE) && random.nextFloat() < 0.2) begin(GLARE, 300);
        else if (distance <= 128 && ready(CHROMATIC) && random.nextFloat() < 0.5) begin(CHROMATIC, 180);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) { entityData.set(CAST, ability); castTicks = 0; cooldowns[ability] = cooldown; setDeltaMovement(Vec3.ZERO); }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        switch (entityData.get(CAST)) {
            case CHROMATIC -> {
                if (castTicks == 20) EnergyBeams.startSound(this, 0.8F);
                if (castTicks >= 20 && castTicks <= 100) chromaticRay(server, target);
            }
            case SOLAR_BURST -> { if (castTicks == 40) solarExplosion(server); }
            case LIGHT_SPEED -> {
                if (castTicks >= 10) {
                    flyToward(server, target, Math.min(12, Math.max(8, target.getDeltaMovement().length() + 3)));
                    lightTrail(server);
                    if (meleeCooldown == 0 && withinReach(target)) { doHurtTarget(target); meleeCooldown = 20; }
                }
            }
            case TELEPORT -> {
                LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), Math.min(1, castTicks / 10.0));
                if (castTicks == 10) temporalTeleport(server, target);
            }
            case THERMAL_SHIELD -> { if (castTicks == 20 && underSun()) activateShield(100); }
            case STAR_METEOR -> { if (castTicks == 80) starMeteor(server, target); }
            case GLARE -> { if (castTicks == 20) { glareTicks = 100; setGlowingTag(true); blindLookingCreatures(server); } }
        }
        int duration = switch (entityData.get(CAST)) {
            case CHROMATIC -> 110; case SOLAR_BURST -> 50; case LIGHT_SPEED -> 90; case TELEPORT -> 20; case STAR_METEOR -> 90; default -> 35;
        };
        if (castTicks >= duration) endCast();
    }
    private void endCast() {
        if (entityData.get(CAST) == CHROMATIC && castTicks >= 20 && castTicks < 100) EnergyBeams.stopSound(this);
        entityData.set(CAST, 0); globalCooldown = 20;
    }
    void activateShield(int ticks) { shieldTicks = ticks; entityData.set(SHIELD, true); setGlowingTag(true); }
    @Override public int getTeamColor() { return isShielded() ? 0xFF3018 : 0xFFFFEE; }

    private void faceTarget(LivingEntity target) { faceDirection(target.position().subtract(position())); setXRot(0); }
    private void faceDirection(Vec3 direction) {
        if (direction.horizontalDistanceSqr() < 0.000001) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }
    void flyToward(ServerLevel server, LivingEntity target, double speed) {
        recoverObstacle(server, target);
        if (withinReach(target)) return;
        Vec3 lead = speed > 1 ? target.getDeltaMovement().multiply(1, 0, 1).scale(8) : Vec3.ZERO;
        Vec3 difference = target.position().add(lead).add(0, 1.2, 0).subtract(position());
        if (difference.lengthSqr() < 0.01) return;
        if (flightStep(server, difference.normalize().scale(Math.min(speed, difference.length())))) return;
        Vec3 flat = difference.multiply(1, 0, 1);
        if (flat.lengthSqr() > 1 && flightStep(server, flat.normalize().scale(Math.min(speed, flat.length())))) return;
        if (getY() < target.getY() + 24 && flightStep(server, new Vec3(0, Math.min(speed, 1.5), 0))) return;
        Vec3 side = new Vec3(-difference.z, 0, difference.x).normalize().scale(Math.min(speed, 1.5));
        if (!flightStep(server, side)) flightStep(server, side.scale(-1));
    }
    private boolean flightStep(ServerLevel server, Vec3 motion) {
        if (getY() + motion.y < server.getMinBuildHeight() || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()
                || !server.noCollision(this, getBoundingBox().expandTowards(motion).deflate(0.00001))) return false;
        Vec3 start = position(); move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        faceDirection(position().subtract(start)); return position().distanceToSqr(start) > 0.000001;
    }
    private void recoverObstacle(ServerLevel server, LivingEntity target) {
        if (server.getGameTime() == obstacleCheck) return; obstacleCheck = server.getGameTime();
        if (!BossTargeting.validVictim(this, target) || withinReach(target)) return;
        Vec3 delta = target.position().add(0, 1.2, 0).subtract(position());
        if (Double.isNaN(progressDistance) || delta.length() <= progressDistance - 1) { blockedTicks = 0; progressDistance = delta.length(); }
        Vec3 motion = delta.normalize().scale(0.6);
        if (server.noCollision(this, getBoundingBox().expandTowards(motion).deflate(0.00001))) return;
        if (++blockedTicks < 60 || server.getGameTime() < nextBreak) return;
        nextBreak = server.getGameTime() + 10;
        AABB box = getBoundingBox().expandTowards(delta.normalize().scale(1.25)); int broken = 0;
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (broken >= 8) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            var state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0
                    && server.getBlockEntity(pos) == null && !state.getCollisionShape(server, pos).isEmpty() && server.destroyBlock(pos, false, this)) broken++;
        }
    }
    private void lightTrail(ServerLevel server) {
        Vec3 point = getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 18, 2, 2, 2, 0.08);
        server.sendParticles(LightAreaEffects.BLUE, point.x, point.y, point.z, 10, 2, 1, 2, 0.04);
        server.sendParticles(LightAreaEffects.GOLD, point.x, point.y, point.z, 10, 2, 1, 2, 0.04);
    }

    void chromaticRay(ServerLevel server, LivingEntity target) {
        faceTarget(target);
        Vec3 left = armEmitter(false, 1), right = armEmitter(true, 1);
        var hitVictims = new HashSet<LivingEntity>();
        Vec3 leftEnd = traceBeam(server, left, target.getEyePosition(), hitVictims);
        Vec3 rightEnd = traceBeam(server, right, target.getEyePosition(), hitVictims);
        for (LivingEntity victim : hitVictims) if (EnergyBeams.hit(this, victim, Config.MONOCHROMATIC.skill("chromatic_beam"), 0)) MonochromaticSupremacy.flee(victim, this);
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 192,
                new ChromaticBeamPayload(getId(), target.getId(), left, right, leftEnd, rightEnd));
    }
    private Vec3 traceBeam(ServerLevel server, Vec3 origin, Vec3 target, HashSet<LivingEntity> victims) {
        Vec3 difference = target.subtract(origin), direction = difference.normalize(), end = origin;
        double length = Math.min(128, difference.length()); int broken = 0;
        for (int i = 0; i <= Math.ceil(length * 2); i++) {
            Vec3 point = origin.add(direction.scale(Math.min(length, i * 0.5))); BlockPos pos = BlockPos.containing(point);
            if (!server.hasChunkAt(pos)) break; end = point;
            var state = server.getBlockState(pos);
            if (!state.getCollisionShape(server, pos).isEmpty()) {
                if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || broken >= 32) break;
                server.destroyBlock(pos, false, this); broken++;
            }
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(2), this::canAffect)) {
            AABB body = victim.getBoundingBox().inflate(1.25);
            if (body.contains(origin) || body.clip(origin, end).isPresent()) victims.add(victim);
        }
        return end;
    }
    boolean canAffect(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof MonochromaticEntity)
                && (entity instanceof Mob || entity instanceof Player) && (!(entity instanceof Player p) || !p.isCreative() && !p.isSpectator());
    }
    void damageVictim(LivingEntity victim, float damage, int fire) {
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().mobAttack(this), damage)) { if (fire > 0) victim.igniteForSeconds(fire); MonochromaticSupremacy.flee(victim, this); }
    }
    void solarExplosion(ServerLevel server) {
        Vec3 center = getBoundingBox().getCenter();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(20), this::canAffect))
            if (victim.position().distanceToSqr(center) <= 400) damageVictim(victim, Config.MONOCHROMATIC.skill("solar_explosion"), 10);
        LightAreaEffects.queueSphere(BlockPos.containing(center), 20, destruction);
        LightAreaEffects.goldenSphere(server, center, 20); playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F);
    }
    boolean temporalTeleport(ServerLevel server, LivingEntity target) {
        Vec3 look = target.getLookAngle().multiply(1, 0, 1).normalize(); if (look.lengthSqr() < 0.01) look = new Vec3(0, 0, 1);
        int side = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i < 8; i++) {
            double angle = Math.atan2(look.z, look.x) + (i == 0 ? 0 : i * Math.PI / 4);
            Vec3 point = target.position().add(Math.cos(angle) * 8 * side, 3, Math.sin(angle) * 8 * side);
            if (!server.hasChunkAt(BlockPos.containing(point)) || point.y + getBbHeight() >= server.getMaxBuildHeight()
                    || !server.getWorldBorder().isWithinBounds(BlockPos.containing(point))
                    || !server.noCollision(this, getBoundingBox().move(point.subtract(position())))) continue;
            LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), 1); teleportTo(point.x, point.y, point.z);
            setDeltaMovement(Vec3.ZERO); hurtMarked = true; faceTarget(target);
            LightAreaEffects.whiteHole(server, getBoundingBox().getCenter(), 0.5); playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.7F); return true;
        }
        return false;
    }
    private void starMeteor(ServerLevel server, LivingEntity target) {
        var meteor = UCDM.STAR_METEOR.get().create(server); if (meteor == null) return;
        meteor.setOwner(this); meteor.setPos(target.getX(), Math.min(server.getMaxBuildHeight() - 16, target.getY() + 64), target.getZ());
        meteor.setDeltaMovement(0, -1, 0); server.addFreshEntity(meteor);
        LightAreaEffects.goldenSphere(server, getBoundingBox().getCenter(), 8);
    }
    void blindLookingCreatures(ServerLevel server) {
        Vec3 brightPoint = getEyePosition();
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(60), this::canAffect)) {
            if (distanceToSqr(victim) > 3600) continue;
            Vec3 toward = brightPoint.subtract(victim.getEyePosition()).normalize();
            if (victim.getLookAngle().normalize().dot(toward) > 0.94 && victim.hasLineOfSight(this)) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
        }
        lightTrail(server);
    }
    public void absorbBeam(float amount) { if (Config.MONOCHROMATIC.passive("beam_absorption") && isAlive() && amount > 0) heal(amount); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (Config.MONOCHROMATIC.passive("immunities") && (source.getEntity() instanceof MonochromaticEntity || source.getDirectEntity() instanceof StellarMeteorEntity)) return false;
        if (Config.MONOCHROMATIC.passive("beam_absorption") && EnergyBeams.isBeam(source)) { if (!level().isClientSide) absorbBeam(amount); return false; }
        if (isShielded() || Config.MONOCHROMATIC.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS))
                || Config.MONOCHROMATIC.passive("supremacy") && source.getEntity() instanceof Mob) return false;
        boolean hit = super.hurt(source, amount); if (hit) BossTargeting.revealAggressor(this, source); return hit;
    }
    @Override public boolean hasLineOfSight(Entity entity) { return BossTargeting.canSee(this, entity); }
    @Override public boolean fireImmune() { return Config.MONOCHROMATIC.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.MONOCHROMATIC.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.MONOCHROMATIC.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 0.5F); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "monochromatic"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuit.clear(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("ShieldTicks", shieldTicks); tag.putInt("GlareTicks", glareTicks); tag.putInt("SunlightTicks", sunlightTicks);
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        tag.putLongArray("Destruction", destruction.stream().mapToLong(BlockPos::asLong).toArray());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); int[] saved = tag.getIntArray("AbilityCooldowns"); System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown"); shieldTicks = tag.getInt("ShieldTicks"); glareTicks = tag.getInt("GlareTicks"); sunlightTicks = tag.getInt("SunlightTicks");
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= 7) entityData.set(CAST, ability); castTicks = tag.getInt("CastTicks");
        entityData.set(SHIELD, shieldTicks > 0); setGlowingTag(shieldTicks > 0 || glareTicks > 0); setNoGravity(true);
        destruction.clear(); for (long position : tag.getLongArray("Destruction")) destruction.add(BlockPos.of(position));
    }
}
