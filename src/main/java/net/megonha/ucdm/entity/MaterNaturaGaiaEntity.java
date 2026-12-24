package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.SolarBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.network.PacketDistributor;

public class MaterNaturaGaiaEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() {
        BossDeath.tick(this, BossDeath.Style.GAIA, deathAnimation);
        // its wings fail: whatever the height, it comes down before it withers
        if (!level().isClientSide && !isRemoved()) { move(MoverType.SELF, new Vec3(0, -Math.min(1.2, BossDeath.ticks(this) * 0.05), 0)); hurtMarked = true; }
    }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.GAIA_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(MaterNaturaGaiaEntity.class, EntityDataSerializers.INT);
    /** Bite or claw (negative: the left paw), and whether it is coming down from the sky. */
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(MaterNaturaGaiaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DESCENT = SynchedEntityData.defineId(MaterNaturaGaiaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHIELD = SynchedEntityData.defineId(MaterNaturaGaiaEntity.class, EntityDataSerializers.BOOLEAN);
    static final int SOLAR = 1, ULTRA = 2, FLORAL = 3, SUPERSONIC = 4, NATURAL_SHIELD = 5, SONG = 6, CAMOUFLAGE = 7;
    public static final float SCALE = 1.4F;
    static final int BITE = 1, CLAW = 2, BITE_HIT = 8, CLAW_HIT = 9;
    /** How far from its centre the jaws reach down to a victim. */
    private static final double REACH = 7.4;
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20);
    private final int[] cooldowns = new int[8];
    private final HashSet<BlockPos> solarFires = new HashSet<>();
    private int castTicks, globalCooldown = 60, shieldTicks, ultraTicks, camouflageTicks, meleeCooldown, attackTicks, choices;
    private int blockedFlightTicks, flightDetourSide = 1;
    private long nextObstacleBreakTick;
    private double lastFlightProgressDistance = Double.NaN;
    private UUID flightTarget;
    private long lastObstacleCheckTick = Long.MIN_VALUE;
    private final BossPursuitActivity pursuitActivity = new BossPursuitActivity();
    private int judgmentDescentTicks;
    private UUID judgmentPlayer;

    public void beginJudgment(ServerPlayer player) {
        judgmentPlayer = player.getUUID(); judgmentDescentTicks = 160;
        getPersistentData().putUUID("UcdmRevealedAggressor", judgmentPlayer);
        setTarget(player);
    }

    public MaterNaturaGaiaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); setNoGravity(true); setPersistenceRequired(); xpReward = 1500;
        Config.initialize(this);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }

    // --- The body: what can be hit is the dragon itself, piece by piece; the tall box around it only keeps it out of walls ---
    private final BodyPart[] parts = {new BodyPart(this, 2.2F, 1.7F), new BodyPart(this, 1.6F, 2F), new BodyPart(this, 2F, 2.2F), new BodyPart(this, 2.6F, 3.2F), new BodyPart(this, 2.6F, 3F),
            new BodyPart(this, 3.4F, 2.3F), new BodyPart(this, 3.2F, 2.3F), new BodyPart(this, 1.8F, 1.6F), new BodyPart(this, 1.5F, 1.3F), new BodyPart(this, 1.8F, 1.6F)};
    @Override public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() { return parts; }
    @Override public boolean isPickable() { return false; }
    private void placeParts() {
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = Vec3.ZERO;
            float still = standing, down = descending * (1 - still), fast = flying * (1 - still) * (1 - down), calm = isDeadOrDying() ? 0 : 1 - acting;
            if (isDeadOrDying()) at = part(at, "morte", i, BossDeath.ticks(this), 1);
            else if (lastAnimation != null) at = part(at, lastAnimation, i, lastAnimationTicks(0), acting);
            at = part(at, "parada", i, tickCount, calm * still);
            at = part(at, "descida", i, tickCount, calm * down);
            at = part(at, "voar", i, tickCount, calm * fast);
            at = part(at, "pairar", i, tickCount, calm * (1 - still - down - fast));
            parts[i].place(at.x, at.y, at.z);
        }
    }
    private static Vec3 part(Vec3 sum, String animation, int part, float tick, float weight) {
        if (weight <= 0) return sum;
        GaiaPaths.Path path = GaiaPaths.of(animation);
        return sum.add(path.at(path.parts()[part], tick).scale(weight));
    }

    // --- What it is doing, on both sides, for the renderer, the jaws and the hitboxes ---
    private int castStarted = -200, attackStarted = -200, lastAnimationStarted;
    private String lastAnimation;
    private boolean overFloor;
    private float acting, actingO, standing, standingO, flying, flyingO, descending, descendingO;
    /** 0..1: how much of it an attack or skill moves, how much it stands on the ground, flies ahead, or comes down from the sky. */
    public float acting(float partial) { return Mth.lerp(partial, actingO, acting); }
    public float standing(float partial) { return smooth(Mth.lerp(partial, standingO, standing)); }
    public float flying(float partial) { return smooth(Mth.lerp(partial, flyingO, flying)); }
    public float descending(float partial) { return smooth(Mth.lerp(partial, descendingO, descending)); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** The animation of the attack or skill under way (null: none), and how many ticks into it it is. */
    public String animation() {
        int attack = entityData.get(ATTACK);
        if (attack != 0) return Math.abs(attack) == BITE ? "ataque_mordida" : attack > 0 ? "ataque_garra" : "ataque_garra_m";
        return switch (entityData.get(CAST)) {
            case SOLAR -> "raio_solar"; case ULTRA -> "ultra"; case FLORAL -> "bomba_floral";
            case SUPERSONIC -> tickCount - castStarted < 20 ? "supersonico" : "disparada";
            case NATURAL_SHIELD -> "escudo_natural"; case SONG -> "cancao"; case CAMOUFLAGE -> "camuflagem";
            default -> null;
        };
    }
    public float animationTicks(float partial) {
        int started = entityData.get(ATTACK) != 0 ? attackStarted : castStarted;
        return tickCount - started + partial - (entityData.get(ATTACK) == 0 && entityData.get(CAST) == SUPERSONIC && tickCount - castStarted >= 20 ? 20 : 0);
    }
    /** The same, but remembering the one that has just ended, which fades out from its last frame. */
    public String lastAnimation() { return lastAnimation; }
    public float lastAnimationTicks(float partial) { return tickCount - lastAnimationStarted + partial; }
    /** What it mostly does while neither attacking nor casting. */
    String stance() { return standing > 0.5F ? "parada" : descending > 0.5F ? "descida" : flying > 0.5F ? "voar" : "pairar"; }

    /** Its bite, for the echo of light Monochromatic calls. */
    void echoBite() { entityData.set(ATTACK, BITE); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CAST.equals(key) && entityData.get(CAST) != 0) castStarted = tickCount;
        if (ATTACK.equals(key) && entityData.get(ATTACK) != 0) attackStarted = tickCount;
    }
    private void updateStance() {
        actingO = acting; standingO = standing; flyingO = flying; descendingO = descending;
        String animation = animation();
        if (animation != null) { lastAnimation = animation; lastAnimationStarted = tickCount - (int) animationTicks(0); }
        acting = Mth.approach(acting, animation != null ? 1 : 0, animation != null ? 0.25F : 0.17F);
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        flying = Mth.approach(flying, moved > 0.12 ? 1 : 0, 0.1F);
        descending = Mth.approach(descending, entityData.get(DESCENT) ? 1 : 0, 0.1F);
        if (tickCount % 5 == 1 || moved > 0.01 || getY() != yo) overFloor = !level().noCollision(this, getBoundingBox().move(0, -0.35, 0));
        // it only sets its paws down where there is a floor and nothing to do
        standing = Mth.approach(standing, overFloor && animation == null && moved < 0.05 && !entityData.get(DESCENT) ? 1 : 0, 0.1F);
        // each downstroke is heard; not under the camouflage
        if (level().isClientSide && isAlive() && !isInvisible() && standing < 0.5F && tickCount % 24 == 6)
            level().playLocalSound(getX(), getY() + 5, getZ(), SoundEvents.ENDER_DRAGON_FLAP, getSoundSource(), 1.6F, 0.55F + random.nextFloat() * 0.1F, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 6000).add(Attributes.ATTACK_DAMAGE, 500)
                .add(Attributes.ARMOR, 50).add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(CAST, 0); builder.define(ATTACK, 0); builder.define(DESCENT, false); builder.define(SHIELD, false);
    }
    @Override protected void registerGoals() { }

    @Override public void tick() {
        setNoGravity(true); super.tick();
        act(); updateStance(); placeParts();
    }
    private void act() {
        if (level().isClientSide) {
            boolean moving = position().distanceToSqr(new Vec3(xo, yo, zo)) > 0.001 || entityData.get(CAST) == SUPERSONIC;
            // Manual server flight has zero vanilla velocity; use the synchronized facing instead of walking body control.
            yBodyRot = getYRot();
            if (moving) setYHeadRot(getYRot());
            return;
        }
        if (!isAlive()) { pursuitActivity.clear(); return; }
        ServerLevel server = (ServerLevel) level();
        setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        bossBar.setName(getDisplayName()); bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) heal(ultraTicks > 0 ? 120 : Config.GAIA.regeneration());
        if (judgmentDescentTicks > 0) {
            var player = judgmentPlayer == null ? null : server.getPlayerByUUID(judgmentPlayer);
            if (player != null && BossTargeting.validVictim(this, player)) {
                setTarget(player); pursuitActivity.update(this, player); faceTarget(player);
                Vec3 descent = player.position().add(0, 8, 0).subtract(position());
                if (descent.lengthSqr() > 1) tryFlightStep(server, descent.normalize().scale(Math.min(0.6, descent.length())));
                server.sendParticles(ParticleTypes.ASH, getX(), getY() + 4, getZ(), 10, 2, 3, 2, 0.02);
                if (descent.lengthSqr() <= 4) judgmentDescentTicks = 1;
            }
            judgmentDescentTicks--; globalCooldown = 40;
            entityData.set(DESCENT, judgmentDescentTicks > 0); return;
        }
        if (ultraTicks > 0) { ultraTicks--; if (ultraTicks % 4 == 0) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2, getZ(), 4, 2, 2, 2, 0); }
        if (isShielded() && tickCount % 3 == 0) ring(server, LEAF_GREEN, 4.5, 3 + Math.sin(tickCount * 0.1) * 2, 8, tickCount * 0.15);
        if (camouflageTicks > 0 && tickCount % 10 == 0) server.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 4, getZ(), 1, 1.5, 1.5, 1.5, 0);
        if (shieldTicks > 0 && --shieldTicks == 0) { entityData.set(SHIELD, false); setGlowingTag(false); }
        if (camouflageTicks > 0 && --camouflageTicks == 0) setInvisible(false);
        if (meleeCooldown > 0) meleeCooldown--;
        if (globalCooldown > 0) globalCooldown--;
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) BossTargeting.acquire(this, server);
        if (tickCount % 100 == 0) {
            if (Config.GAIA.passive("nature_aura")) NatureGrowth.aura(server, blockPosition());
            solarFires.removeIf(pos -> !server.hasChunkAt(pos) || !(server.getBlockState(pos).getBlock() instanceof BaseFireBlock));
        }
        LivingEntity target = getTarget();
        pursuitActivity.update(this, target);
        // Recovery must also run during ranged casts; otherwise casting repeatedly prevents the break timer from advancing.
        if (!isNoAi() && target != null && BossTargeting.validVictim(this, target)) recoverBlockedPursuit(server, target);
        if (entityData.get(ATTACK) != 0) tickAttack(server, target);
        if (entityData.get(CAST) != 0) { tickCast(server, target); return; }
        if (target == null || !BossTargeting.validVictim(this, target) || isNoAi()) return;
        faceTarget(target);
        flyToward(server, target, 0.4);
        // A chance for an ability every half second; the ones that come up during a blow wait for it to end.
        if (tickCount % 10 == 0 && globalCooldown == 0) choices = Math.min(2, choices + 1);
        if (entityData.get(ATTACK) != 0) return;
        for (; choices > 0 && entityData.get(CAST) == 0; choices--) chooseAbility(target);
        if (entityData.get(CAST) == 0 && meleeCooldown == 0 && withinReach(target) && clearAttackPath(server, target)) strike(target);
    }

    private boolean withinReach(LivingEntity target) {
        return getBoundingBox().inflate(REACH - getBbWidth() / 2, 3, REACH - getBbWidth() / 2).intersects(target.getBoundingBox())
                && distanceToSqr(target) <= Math.pow(REACH + target.getBbWidth() / 2, 2);
    }
    /** Starts a bite, or a swipe of the paw on the victim's side; the wound comes when the jaws or the claws get there. */
    void strike(LivingEntity target) {
        boolean bite = entityData.get(CAST) == SUPERSONIC || distanceTo(target) > 5.5F || random.nextFloat() < 0.5F;
        double right = BodyPart.offset(yBodyRot, 1, 0, 0).dot(target.position().subtract(position()));
        entityData.set(ATTACK, bite ? BITE : Math.abs(right) < 0.5 && random.nextBoolean() || right < 0 ? -CLAW : CLAW);
        attackTicks = 0; meleeCooldown = 20;
        playSound(SoundEvents.RAVAGER_AMBIENT, 2.5F, 0.6F);
    }
    private void tickAttack(ServerLevel server, LivingEntity target) {
        int attack = entityData.get(ATTACK);
        boolean bite = attack == BITE;
        if (++attackTicks == (bite ? BITE_HIT : CLAW_HIT)) {
            Vec3 at = bite ? getHeadEmitterPosition(1) : position().add(BodyPart.offset(yBodyRot, attack > 0 ? 1 : -1, 2.5, 4.5));
            server.sendParticles(bite ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, bite ? 20 : 5, 0.8, 0.6, 0.8, bite ? 0.4 : 0);
            server.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y, at.z, 8, 0.8, 0.6, 0.8, 0.05);
            playSound(bite ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 2.5F, 0.6F);
            // the prey may have stepped back while the blow was coming
            if (target != null && target.isAlive() && distanceToSqr(target) <= Math.pow(REACH + 2 + target.getBbWidth() / 2, 2) && clearAttackPath(server, target)) doHurtTarget(target);
        }
        if (attackTicks >= (bite ? 18 : 19)) entityData.set(ATTACK, 0);
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !BossTargeting.validVictim(this, victim)) return false;
        return super.doHurtTarget(target);
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if (getHealth() < getMaxHealth() * 0.55 && ready(ULTRA) && random.nextFloat() < 0.25) begin(ULTRA, 500);
        else if (getHealth() < getMaxHealth() * 0.8 && ready(NATURAL_SHIELD) && random.nextFloat() < 0.2) begin(NATURAL_SHIELD, 400);
        else if ((distance > 24 || target.isFallFlying()) && ready(SUPERSONIC) && random.nextFloat() < 0.65) begin(SUPERSONIC, 180);
        else if (target instanceof ServerPlayer && distance <= 60 && ready(SONG) && random.nextFloat() < 0.15) begin(SONG, 600);
        else if (ready(CAMOUFLAGE) && random.nextFloat() < 0.12) begin(CAMOUFLAGE, 300);
        else if (distance <= 96 && ready(FLORAL) && random.nextFloat() < 0.3) begin(FLORAL, 200);
        else if (distance <= 64 && ready(SOLAR) && random.nextFloat() < 0.45) begin(SOLAR, 160);
    }
    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability); castStarted = tickCount; castTicks = 0; cooldowns[ability] = cooldown; setDeltaMovement(Vec3.ZERO);
    }
    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        if (target == null || !target.isAlive()) { endCast(); return; }
        faceTarget(target);
        castEffects(server, entityData.get(CAST));
        switch (entityData.get(CAST)) {
            case SOLAR -> {
                if (castTicks == 20) EnergyBeams.startSound(this, 1F);
                if (castTicks >= 20 && castTicks <= 100 && castTicks % 2 == 0) solarRay(server, target);
            }
            case ULTRA -> { if (castTicks == 20) ultraTicks = 120; }
            case FLORAL -> { if (castTicks == 25 || castTicks == 35 || castTicks == 45) floralBomb(server, target); }
            case SUPERSONIC -> {
                if (castTicks >= 20) {
                    flyToward(server, target, Math.min(6, Math.max(3.2, target.getDeltaMovement().length() + 1)));
                    server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 3, getZ(), 12, 2, 1, 2, 0.05);
                    if (meleeCooldown == 0 && withinReach(target) && clearAttackPath(server, target)) strike(target);
                }
            }
            case NATURAL_SHIELD -> { if (castTicks == 20) activateShield(100); }
            case SONG -> { if (castTicks == 30 && target instanceof ServerPlayer player) song(server, player); }
            case CAMOUFLAGE -> { if (castTicks == 20) { camouflageTicks = 100; setInvisible(true); } }
        }
        int duration = switch (entityData.get(CAST)) {
            case SOLAR -> 110; case ULTRA -> 140; case FLORAL -> 55; case SUPERSONIC -> 100; default -> 40;
        };
        if (castTicks >= duration) endCast();
    }
    private static final net.minecraft.core.particles.DustParticleOptions SUN = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1F, 0.85F, 0.3F), 2F),
            LEAF_GREEN = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3F, 0.85F, 0.25F), 2F),
            PETAL = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1F, 0.5F, 0.8F), 1.8F);
    private void sphere(ServerLevel server, Vec3 center, float radius, int color, int ticks) {
        PacketDistributor.sendToPlayersNear(server, null, center.x, center.y, center.z, 192, new net.megonha.ucdm.network.EnergySpherePayload(center, radius, color, ticks));
    }
    /** Particles poured inward toward {@code center} from a shell (or blown outward from it). */
    private void stream(ServerLevel server, net.minecraft.core.particles.ParticleOptions particle, Vec3 center, double radius, int count, boolean inward, double speed) {
        for (int i = 0; i < count; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
            Vec3 at = inward ? center.add(dir.scale(radius)) : center.add(dir.scale(0.5)), v = inward ? dir.scale(-speed) : dir.scale(speed);
            server.sendParticles(particle, at.x, at.y, at.z, 0, v.x, v.y, v.z, 1);
        }
    }
    /** A ring of particles circling the body at the given height. */
    private void ring(ServerLevel server, net.minecraft.core.particles.ParticleOptions particle, double radius, double height, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double a = phase + i * Math.PI * 2 / points;
            server.sendParticles(particle, getX() + Math.cos(a) * radius, getY() + height, getZ() + Math.sin(a) * radius, 1, 0.05, 0.05, 0.05, 0);
        }
    }
    /**
     * Each skill gathers and releases nature's power visibly: sunlight funnelling into the jaws before the Solar Ray,
     * a green spiral of life for the Ultra regeneration, petals and pollen swelling in the mouth before each Floral Bomb,
     * a leafy sonic burst for the Supersonic flight, a green dome for the Natural Shield, notes and green waves for the
     * Song and a burst of leaves as it vanishes into Camouflage.
     */
    private void castEffects(ServerLevel server, int ability) {
        Vec3 mouth = getHeadEmitterPosition(1), core = position().add(0, getBbHeight() * 0.45, 0);
        switch (ability) {
            case SOLAR -> {
                if (castTicks < 20) { stream(server, SUN, mouth, 6 - castTicks * 0.25, 8, true, 0.5); stream(server, ParticleTypes.END_ROD, mouth, 5, 2, true, 0.35); }
                if (castTicks == 2) playSound(SoundEvents.BEACON_POWER_SELECT, 4, 1.4F);
                if (castTicks == 19) { server.sendParticles(ParticleTypes.FLASH, mouth.x, mouth.y, mouth.z, 1, 0, 0, 0, 0); sphere(server, mouth, 3, 0xFFE070, 10); }
                if (castTicks > 20 && castTicks <= 100 && castTicks % 3 == 0) server.sendParticles(SUN, mouth.x, mouth.y, mouth.z, 4, 0.4, 0.4, 0.4, 0);
            }
            case ULTRA -> {
                ring(server, LEAF_GREEN, 3.5, 1 + castTicks * 0.08, 10, castTicks * 0.3);
                ring(server, ParticleTypes.HAPPY_VILLAGER, 4.5, 1 + castTicks * 0.06, 4, -castTicks * 0.25);
                if (castTicks == 20) { sphere(server, core, 8, 0x60E060, 16); server.sendParticles(ParticleTypes.HEART, core.x, core.y + 3, core.z, 12, 3, 2, 3, 0); playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 4, 0.7F); }
            }
            case FLORAL -> {
                int local = castTicks % 10;
                if (castTicks >= 15 && castTicks <= 45 && local >= 5) {   // petals and pollen swell in the jaws before each bomb
                    stream(server, PETAL, mouth, 3, 6, true, 0.3);
                    stream(server, ParticleTypes.SPORE_BLOSSOM_AIR, mouth, 2.5, 3, true, 0.15);
                }
                if (castTicks == 25 || castTicks == 35 || castTicks == 45) {
                    server.sendParticles(ParticleTypes.CHERRY_LEAVES, mouth.x, mouth.y, mouth.z, 25, 0.8, 0.8, 0.8, 0.05);
                    playSound(SoundEvents.CHERRY_LEAVES_PLACE, 3, 0.7F);
                }
            }
            case SUPERSONIC -> {
                if (castTicks < 20) stream(server, ParticleTypes.CLOUD, core, 6, 4, true, 0.4);
                if (castTicks == 20) { server.sendParticles(ParticleTypes.SONIC_BOOM, core.x, core.y, core.z, 1, 0, 0, 0, 0); sphere(server, core, 7, 0xB0F0A0, 10); playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 0.7F); }
                if (castTicks > 20) server.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 3, getZ(), 6, 2, 1.5, 2, 0);
            }
            case NATURAL_SHIELD -> {
                if (castTicks < 20) { stream(server, LEAF_GREEN, core, 7, 6, true, 0.4); ring(server, ParticleTypes.COMPOSTER, 5, 2 + castTicks * 0.2, 8, castTicks * 0.4); }
                if (castTicks == 20) { sphere(server, core, 7, 0x58C850, 20); stream(server, ParticleTypes.HAPPY_VILLAGER, core, 0, 40, false, 0.6); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 4, 0.5F); }
            }
            case SONG -> {
                if (castTicks % 2 == 0) ring(server, ParticleTypes.NOTE, 3 + castTicks * 0.15, 4 + Math.sin(castTicks * 0.3), 6, castTicks * 0.2);
                if (castTicks == 30) { sphere(server, core, 20, 0x90FFB0, 24); stream(server, ParticleTypes.NOTE, core, 0, 40, false, 0.8); }
            }
            case CAMOUFLAGE -> {
                if (castTicks < 20) ring(server, ParticleTypes.CHERRY_LEAVES, 3, 1 + castTicks * 0.3, 6, castTicks * 0.5);
                if (castTicks == 20) { stream(server, ParticleTypes.CHERRY_LEAVES, core, 0, 80, false, 0.5); server.sendParticles(ParticleTypes.POOF, core.x, core.y, core.z, 40, 2, 3, 2, 0.05); playSound(SoundEvents.AZALEA_LEAVES_BREAK, 4, 1.2F); }
            }
            default -> { }
        }
    }
    private void endCast() {
        if (entityData.get(CAST) == SOLAR && castTicks >= 20 && castTicks < 100) EnergyBeams.stopSound(this);
        entityData.set(CAST, 0); globalCooldown = 30; choices = 0;
    }
    void activateShield(int ticks) { shieldTicks = ticks; entityData.set(SHIELD, true); setGlowingTag(true); }
    public boolean isShielded() { return entityData.get(SHIELD); }
    public boolean isCastingSolar() { return entityData.get(CAST) == SOLAR; }
    /** Aiming its jaws at someone: the Solar Ray or the Floral Bombs. */
    public boolean isSpitting() { return entityData.get(ATTACK) == 0 && (isCastingSolar() || entityData.get(CAST) == FLORAL); }
    @Override public int getTeamColor() { return isShielded() ? 0xFFE05C : super.getTeamColor(); }

    void flyToward(ServerLevel server, LivingEntity target, double speed) {
        recoverBlockedPursuit(server, target);
        if (ultraTicks > 0 || withinReach(target) && clearAttackPath(server, target)) {
            blockedFlightTicks = 0; lastFlightProgressDistance = Double.NaN; return;
        }
        // Falling velocity must never project the destination into the ground.
        Vec3 lead = speed > 1 ? target.getDeltaMovement().multiply(1, 0, 1).scale(8) : Vec3.ZERO;
        Vec3 destination = target.position().add(lead).add(0, 1.2, 0);
        Vec3 difference = destination.subtract(position());
        if (difference.lengthSqr() < 0.000001) return;
        Vec3 motion = difference.normalize().scale(Math.min(speed, difference.length()));
        if (tryFlightStep(server, motion)) return;

        Vec3 horizontal = difference.multiply(1, 0, 1);
        if (horizontal.lengthSqr() > 1 && tryFlightStep(server, horizontal.normalize().scale(Math.min(speed, horizontal.length())))) {
            return;
        }
        // A flying boss should go over a wall, not excavate the wall or its foundations.
        if (horizontal.lengthSqr() > getBbWidth() * getBbWidth() && getY() < destination.y + 24
                && tryFlightStep(server, new Vec3(0, Math.min(speed, 1.2), 0))) {
            return;
        }

        Vec3 forward = horizontal.lengthSqr() > 0.01 ? horizontal.normalize() : getLookAngle().multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < 0.01) forward = new Vec3(0, 0, 1);
        Vec3 sideways = new Vec3(-forward.z, 0, forward.x).scale(Math.min(speed, 1.2) * flightDetourSide);
        if (!tryFlightStep(server, sideways) && tryFlightStep(server, sideways.scale(-1))) flightDetourSide *= -1;
    }

    private boolean clearAttackPath(ServerLevel server, LivingEntity target) {
        Vec3 strikeOrigin = position().add(0, 2, 0);
        return server.clip(new ClipContext(strikeOrigin, target.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void recoverBlockedPursuit(ServerLevel server, LivingEntity target) {
        long now = server.getGameTime();
        if (now == lastObstacleCheckTick || ultraTicks > 0 || entityData.get(CAST) == ULTRA) return;
        lastObstacleCheckTick = now;
        if (!BossTargeting.validVictim(this, target)) return;
        if (withinReach(target) && clearAttackPath(server, target)) {
            blockedFlightTicks = 0; lastFlightProgressDistance = Double.NaN; return;
        }
        Vec3 difference = target.position().add(0, 1.2, 0).subtract(position());
        double remainingDistance = difference.length();
        if (!target.getUUID().equals(flightTarget) || Double.isNaN(lastFlightProgressDistance)
                || remainingDistance <= lastFlightProgressDistance - 1) {
            blockedFlightTicks = 0; lastFlightProgressDistance = remainingDistance; flightTarget = target.getUUID();
        }
        if (difference.lengthSqr() < 0.000001) difference = target.getEyePosition().subtract(position().add(0, 2, 0));
        if (difference.lengthSqr() < 0.000001) return;
        Vec3 step = difference.normalize().scale(Math.min(0.6, difference.length()));
        boolean collision = !server.noCollision(this, getBoundingBox().expandTowards(step).deflate(0.00001));
        if (!collision && !(withinReach(target) && !clearAttackPath(server, target))) return;
        if (++blockedFlightTicks == 1) flightDetourSide = random.nextBoolean() ? 1 : -1;
        if (blockedFlightTicks >= 60 && now >= nextObstacleBreakTick) {
            nextObstacleBreakTick = now + 10;
            breakNecessaryObstacle(server, target, step);
        }
    }

    private boolean tryFlightStep(ServerLevel server, Vec3 motion) {
        if (motion.lengthSqr() < 0.000001 || getY() + motion.y < server.getMinBuildHeight()
                || getY() + motion.y + getBbHeight() >= server.getMaxBuildHeight()) return false;
        AABB swept = getBoundingBox().expandTowards(motion).deflate(0.00001);
        if (!server.getWorldBorder().isWithinBounds(swept) || !server.noCollision(this, swept)) return false;
        Vec3 start = position();
        move(MoverType.SELF, motion); setDeltaMovement(Vec3.ZERO); hurtMarked = true;
        Vec3 actualMotion = position().subtract(start);
        if (actualMotion.lengthSqr() <= 0.000001) return false;
        faceDirection(actualMotion);
        return true;
    }

    private void breakNecessaryObstacle(ServerLevel server, LivingEntity target, Vec3 motion) {
        int broken = 0;
        // A short probe can reach a close wall even while Gaia is hovering to cast instead of moving.
        Vec3 forward = motion.normalize();
        AABB body = getBoundingBox().expandTowards(forward.scale(1.25)).deflate(0.00001);
        var nextBody = Shapes.create(body);
        var currentBody = Shapes.create(getBoundingBox().deflate(0.00001));
        Vec3 center = getBoundingBox().getCenter();
        int lowestBreakY = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001);
        int targetFloorY = (int) Math.ceil(target.getY() - 0.00001);
        double protectedRadius = target.getBbWidth() / 2.0 + 1;
        var candidates = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            if (pos.getY() < lowestBreakY || !server.hasChunkAt(pos)) continue;
            Vec3 blockCenter = Vec3.atCenterOf(pos);
            if (pos.getY() < targetFloorY && blockCenter.subtract(target.position()).horizontalDistanceSqr() <= protectedRadius * protectedRadius) continue;
            var state = server.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            var collision = state.getCollisionShape(server, pos).move(pos.getX(), pos.getY(), pos.getZ());
            if (!Shapes.joinIsNotEmpty(collision, nextBody, BooleanOp.AND)) continue;
            if (blockCenter.subtract(center).dot(forward) <= 0 && !Shapes.joinIsNotEmpty(collision, currentBody, BooleanOp.AND)) continue;
            candidates.add(pos.immutable());
        }
        Vec3 openingCenter = center.add(forward.scale(getBbWidth() / 2.0 + 0.5));
        candidates.sort(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(openingCenter)));
        for (BlockPos pos : candidates) {
            if (server.destroyBlock(pos, false, this) && ++broken >= 8) break;
        }
    }

    void faceTarget(LivingEntity target) {
        Vec3 horizontal = target.position().subtract(position()).multiply(1, 0, 1);
        faceDirection(horizontal);
        Vec3 look = target.getEyePosition().subtract(isSpitting() ? getHeadEmitterPosition(1) : getEyePosition());
        setXRot(Mth.clamp((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), -60, 60));
    }

    private void faceDirection(Vec3 direction) {
        if (direction.horizontalDistanceSqr() <= 0.000001) return;
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
        setXRot(Mth.clamp((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())), -45, 45));
    }

    /** Its jaws, where the animation under way has them. */
    public Vec3 getHeadEmitterPosition(float partialTick) { return GaiaHeadGeometry.mouthInWorld(this, partialTick); }
    void solarRay(ServerLevel server, LivingEntity target) {
        faceTarget(target);
        Vec3 origin = getHeadEmitterPosition(1), direction = target.getEyePosition().subtract(origin).normalize(), end = origin;
        double range = Math.min(64, origin.distanceTo(target.getEyePosition()));
        for (int i = 0; i <= Math.ceil(range * 2); i++) {
            Vec3 point = origin.add(direction.scale(Math.min(range, i * 0.5)));
            BlockPos pos = BlockPos.containing(point);
            if (!server.hasChunkAt(pos)) break;
            var state = server.getBlockState(pos);
            end = point;
            if (!state.isAir() && state.isSolidRender(server, pos)) {
                float hardness = state.getDestroySpeed(server, pos);
                if (!state.is(Blocks.BEDROCK) && hardness >= 0 && hardness <= 3 && server.getBlockEntity(pos) == null)
                    server.destroyBlock(pos, false, this);
                else { igniteSolar(server, pos.relative(Direction.UP)); break; }
            }
            igniteSolar(server, pos);
        }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1),
                entity -> BossTargeting.validVictim(this, entity) || entity instanceof MonochromaticEntity)) {
            AABB body = victim.getBoundingBox().inflate(0.35);
            if (body.contains(origin) || body.clip(origin, end).isPresent()) {
                if (EnergyBeams.hit(this, victim, Config.GAIA.skill("solar_beam"), 5)) igniteSolar(server, victim.blockPosition());
            }
        }
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160, new SolarBeamPayload(getId(), target.getId(), origin, end));
    }
    private void igniteSolar(ServerLevel server, BlockPos pos) {
        if (server.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(server, pos, Direction.UP)) {
            server.setBlockAndUpdate(pos, BaseFireBlock.getState(server, pos));
            if (solarFires.size() >= 2048) solarFires.clear();
            solarFires.add(pos.immutable());
        }
    }
    private boolean ownFireContact() {
        AABB box = getBoundingBox().inflate(0.1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (solarFires.contains(pos) && level().getBlockState(pos).getBlock() instanceof BaseFireBlock) return true;
        return false;
    }
    private void floralBomb(ServerLevel server, LivingEntity target) {
        FloralBombEntity bomb = UCDM.FLORAL_BOMB.get().create(server);
        if (bomb == null) return;
        faceTarget(target);
        Vec3 origin = getHeadEmitterPosition(1);
        bomb.setOwner(this); bomb.setPos(origin);
        bomb.setDeltaMovement(target.getEyePosition().add(target.getDeltaMovement().scale(4)).subtract(origin).normalize().scale(2.2));
        server.addFreshEntity(bomb);
        playSound(SoundEvents.GHAST_SHOOT, 2, 1.3F);
    }
    void song(ServerLevel server, ServerPlayer target) {
        playSound(UCDM.GAIA_SONG.get(), 4, 0.65F);
        for (var mob : server.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, getBoundingBox().inflate(60),
                mob -> mob != this && mob.isAlive() && distanceToSqr(mob) <= 3600)) {
            mob.getPersistentData().putUUID("UcdmGaiaSongTarget", target.getUUID());
            mob.getPersistentData().putLong("UcdmGaiaSongUntil", server.getGameTime() + 200);
            mob.setTarget(target);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isShielded() || Config.GAIA.passive("immunities") && (source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof MaterNaturaGaiaEntity || source.getDirectEntity() instanceof FloralBombEntity)) return false;
        if (Config.GAIA.passive("immunities") && source.is(DamageTypeTags.IS_FIRE) && ownFireContact()) { clearFire(); return false; }
        boolean hit = super.hurt(source, Config.GAIA.passive("fire_vulnerability") && (isOnFire() || source.is(DamageTypeTags.IS_FIRE)) ? amount * 2 : amount);
        if (hit) BossTargeting.revealAggressor(this, source);
        return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.GAIA.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.GAIA.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override protected void playHurtSound(DamageSource source) { playSound(getHurtSound(source), getSoundVolume(), 0.65F); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "gaia"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuitActivity.clear(); bossBar.removeAllPlayers(); super.remove(reason); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        tag.putInt("ShieldTicks", shieldTicks); tag.putInt("UltraTicks", ultraTicks); tag.putInt("CamouflageTicks", camouflageTicks);
        tag.putInt("Ability", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
        tag.putLongArray("SolarFires", solarFires.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("JudgmentDescentTicks", judgmentDescentTicks);
        if (judgmentPlayer != null) tag.putUUID("JudgmentPlayer", judgmentPlayer);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); int[] saved = tag.getIntArray("AbilityCooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length)); globalCooldown = tag.getInt("GlobalCooldown");
        shieldTicks = tag.getInt("ShieldTicks"); ultraTicks = tag.getInt("UltraTicks"); camouflageTicks = tag.getInt("CamouflageTicks");
        entityData.set(SHIELD, shieldTicks > 0); setGlowingTag(shieldTicks > 0); setInvisible(camouflageTicks > 0);
        int ability = tag.getInt("Ability"); if (ability >= 0 && ability <= 7) entityData.set(CAST, ability);
        castTicks = tag.getInt("CastTicks"); castStarted = tickCount - castTicks; setNoGravity(true);
        solarFires.clear(); for (long pos : tag.getLongArray("SolarFires")) solarFires.add(BlockPos.of(pos));
        judgmentDescentTicks = tag.getInt("JudgmentDescentTicks");
        judgmentPlayer = tag.hasUUID("JudgmentPlayer") ? tag.getUUID("JudgmentPlayer") : null;
    }
}
