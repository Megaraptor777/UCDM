package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Shogalla: a giant, spine-backed reptile of the deserts, out at night. It hunts animals, villagers, players and every
 * monster that is not one of its kind (bosses excepted), aggressively and chaotically: it spits volleys of up to three
 * fireballs that explode (20 damage within 3 blocks),
 * breathes streams of flame (3 damage every 2 ticks, through invulnerability frames) and, in fits of rage, throws its
 * head back and roars and turns on whatever is nearest. Immune to fire. Drops Shogalla scales, magma blocks, obsidian
 * and cooked meat.
 */
public class ShogallaEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "shogalla_biomes"));
    public static final float FIREBALL_DAMAGE = 20, FLAME_DAMAGE = 3;
    /** How far a fireball's blast reaches from where it bursts. */
    public static final double FIREBALL_RADIUS = 3;
    // The flame pours down from a mouth some 11 blocks up: 18 blocks of it reach about 13 blocks out along the ground.
    public static final double FLAME_RANGE = 18, FIREBALL_RANGE = 40, RAGE_RANGE = 24;
    // A volley: rearing back, then one snap of the jaws per fireball (up to three), then settling back.
    public static final int FLAME_TICKS = 40, SPIT_WINDUP = 8, SPIT_GAP = 7, SPIT_RECOVER = 6, MAX_FIREBALLS = 3, ROAR_TICKS = 30;
    // The volley's events, one per number of fireballs (71: one, 76: two, 77: three).
    private static final byte[] SPIT_EVENTS = {71, 76, 77};
    private static final byte ROAR_EVENT = 72;
    private static final EntityDataAccessor<Boolean> BREATHING = SynchedEntityData.defineId(ShogallaEntity.class, EntityDataSerializers.BOOLEAN);
    private int fireCooldown = 40, rageCooldown = 200, spitTicks, spitCount, roarTicks;

    public ShogallaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 40;
        setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 35).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.STEP_HEIGHT, 2).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(BREATHING, false); }
    public boolean breathing() { return entityData.get(BREATHING); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FlameGoal());
        goalSelector.addGoal(2, new FireballGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, ShogallaEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::rival));
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }
    /** Another monster, of another kind, that is not a boss. */
    public boolean rival(LivingEntity entity) {
        return entity instanceof Enemy && !(entity instanceof ShogallaEntity) && !KingLurkerRules.boss(entity) && entity.isAlive();
    }
    /** Anything it may burn: everything alive but other Shogallas (and players in creative or spectator mode). */
    boolean spared(LivingEntity entity) { return entity instanceof ShogallaEntity || entity instanceof Player p && (p.isCreative() || p.isSpectator()); }

    /** The tip of its snout, from its feet. */
    public Vec3 mouth() {
        float s = MonsterUpdate8.SHOGALLA_SCALE / 16;
        return position().add(Vec3.directionFromRotation(0, yHeadRot).scale(30 * s)).add(0, 56 * s, 0);
    }

    // --- the flame ---
    class FlameGoal extends Goal {
        private int ticks;
        FlameGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && fireCooldown <= 0 && spitTicks == 0 && distanceTo(target) <= FLAME_RANGE + getBbWidth() / 2 && hasLineOfSight(target) && random.nextInt(3) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks < FLAME_TICKS && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; entityData.set(BREATHING, true); getNavigation().stop(); playSound(SoundEvents.BLAZE_SHOOT, 2, 0.5F); }
        @Override public void stop() { entityData.set(BREATHING, false); fireCooldown = 60 + random.nextInt(40); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (++ticks % 2 == 0) breathe(target);
            if (ticks % 10 == 0) playSound(SoundEvents.FIRECHARGE_USE, 1.5F, 0.6F);
        }
    }
    /** One puff of the stream of flame toward the target (or ahead). */
    public int breathe(LivingEntity target) {
        Vec3 mouth = mouth();
        Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(mouth) : Vec3.directionFromRotation(20, yHeadRot);
        return Breath.puff(this, mouth, aim, FLAME_RANGE, FLAME_DAMAGE, Breath.Kind.FIRE, this::spared, true);
    }

    // --- the fireball ---
    class FireballGoal extends Goal {
        FireballGoal() { setFlags(EnumSet.of(Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && fireCooldown <= 0 && spitTicks == 0 && !breathing() && distanceTo(target) <= FIREBALL_RANGE && hasLineOfSight(target) && random.nextInt(4) == 0;
        }
        @Override public void start() { startSpit(); }
        @Override public boolean canContinueToUse() { return false; }
    }
    /** Starts a volley of one to three fireballs. */
    public void startSpit() { startSpit(1 + random.nextInt(MAX_FIREBALLS)); }
    public void startSpit(int count) {
        spitCount = Mth.clamp(count, 1, MAX_FIREBALLS); spitTicks = spitLength(spitCount); fireCooldown = 50 + 15 * spitCount + random.nextInt(30);
        level().broadcastEntityEvent(this, SPIT_EVENTS[spitCount - 1]);
        playSound(SoundEvents.GHAST_WARN, 1.5F, 0.5F);
    }
    static int spitLength(int count) { return SPIT_WINDUP + count * SPIT_GAP + SPIT_RECOVER; }
    /** A fireball out of its mouth, at the target (or ahead). */
    public ShogallaFireballEntity spit(LivingEntity target) { return spit(target, 0); }
    /** The {@code shot}-th fireball of a volley: the first goes straight at the target, the others land around it. */
    public ShogallaFireballEntity spit(LivingEntity target, int shot) {
        Vec3 mouth = mouth();
        Vec3 at = target == null ? null : target.position().add(0, target.getBbHeight() * 0.5, 0);
        if (at != null && shot > 0) at = at.add(Vec3.directionFromRotation(0, yHeadRot + (shot == 1 ? 90 : -90)).scale(2.5));
        Vec3 aim = (at != null ? at.subtract(mouth) : Vec3.directionFromRotation(10, yHeadRot)).normalize();
        ShogallaFireballEntity ball = new ShogallaFireballEntity(MonsterUpdate8.SHOGALLA_FIREBALL.get(), this, aim.scale(1.4), level());
        ball.setPos(mouth.x, mouth.y - 0.5, mouth.z);
        level().addFreshEntity(ball);
        playSound(SoundEvents.GHAST_SHOOT, 2, 0.5F);
        return ball;
    }

    // --- the rage ---
    /** In a fit of rage it roars, and turns on the nearest thing it may attack. */
    public void rage() {
        roarTicks = ROAR_TICKS; rageCooldown = 220 + random.nextInt(160);
        level().broadcastEntityEvent(this, ROAR_EVENT);
        playSound(SoundEvents.RAVAGER_ROAR, 3, 0.45F);
        LivingEntity nearest = null;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RAGE_RANGE),
                e -> e != this && e.isAlive() && !spared(e) && (e instanceof Player || e instanceof AbstractVillager || rival(e) || MonsterUpdate.isPrey(e)) && hasLineOfSight(e)))
            if (nearest == null || distanceToSqr(e) < distanceToSqr(nearest)) nearest = e;
        if (nearest != null) setTarget(nearest);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (fireCooldown > 0) fireCooldown--;
        if (rageCooldown > 0) rageCooldown--;
        if (roarTicks > 0) roarTicks--;
        if (spitTicks > 0) {   // a fireball at each snap of the jaws, three ticks in
            int elapsed = spitLength(spitCount) - --spitTicks - SPIT_WINDUP - 3;
            if (elapsed >= 0 && elapsed % SPIT_GAP == 0 && elapsed / SPIT_GAP < spitCount) spit(getTarget(), elapsed / SPIT_GAP);
        }
        if (getTarget() != null && rageCooldown == 0 && !breathing() && spitTicks == 0) rage();
    }
    @Override public void handleEntityEvent(byte id) {
        int volley = java.util.Arrays.binarySearch(SPIT_EVENTS, id);
        if (volley >= 0) { spitCount = volley + 1; spitTicks = spitLength(spitCount); }
        else if (id == ROAR_EVENT) roarTicks = ROAR_TICKS;
        else super.handleEntityEvent(id);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (spitTicks > 0) spitTicks--;
            if (roarTicks > 0) roarTicks--;
            if (random.nextInt(6) == 0) {   // smoke curling out of its nostrils
                Vec3 m = mouth();
                level().addParticle(breathing() ? ParticleTypes.FLAME : ParticleTypes.SMOKE, m.x, m.y + 0.6, m.z, 0, 0.04, 0);
            }
        }
    }
    /** For the model: how far through the fireball and the roar it is (0 to 1; 0 when not doing it). */
    /** For the model: how far it is reared back during a volley (0 to 1), and each fireball's snap of the jaws (0 to 1 and back). */
    public float spitBack(float partial) {
        if (spitTicks <= 0) return 0;
        float e = spitLength(spitCount) - spitTicks + partial, shots = SPIT_WINDUP + spitCount * SPIT_GAP;
        return e < SPIT_WINDUP ? e / SPIT_WINDUP : e < shots ? 0.7F : Math.max(0, 0.7F * (1 - (e - shots) / SPIT_RECOVER));
    }
    public float spitSnap(float partial) {
        if (spitTicks <= 0) return 0;
        float e = spitLength(spitCount) - spitTicks + partial - SPIT_WINDUP;
        if (e < 0 || e >= spitCount * SPIT_GAP) return 0;
        return Mth.sin(e % SPIT_GAP / SPIT_GAP * Mth.PI);
    }
    public float roar(float partial) { return roarTicks <= 0 ? 0 : Mth.clamp((ROAR_TICKS - roarTicks + partial) / ROAR_TICKS, 0, 1); }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) { target.igniteForSeconds(4); playSound(SoundEvents.RAVAGER_ATTACK, 1.5F, 0.6F); }
        return hit;
    }
    @Override public boolean fireImmune() { return true; }

    /** Deserts, at night, on the surface. */
    public static boolean canSpawn(EntityType<ShogallaEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && level.canSeeSky(pos);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.45F); }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.5F; }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override public boolean removeWhenFarAway(double distance) { return distance > 128 * 128; }
    /** Its jaws stick out far ahead of its body: it bites that far. */
    @Override protected net.minecraft.world.phys.AABB getAttackBoundingBox() { return super.getAttackBoundingBox().inflate(3, 0, 3); }
}
