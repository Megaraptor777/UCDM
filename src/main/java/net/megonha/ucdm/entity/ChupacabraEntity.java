package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Chupacabra: a blood-drinking hunter that lives in caves and roams plains and forests at night. It creeps up on prey that is
 * not looking, low and without a sound, and breaks into a run once it is seen. Its bite hurts when the jaws close, on whoever is
 * in front of them; from up to seven blocks away it crouches and pounces, only when nothing is in the way: it bites in the air
 * whoever it reaches, and if it misses it skids and stands open for a second. Half of the damage comes back to it as health, from
 * whoever has blood; over an animal it has killed it stops to drink. By day it looks for shade. The animations are its model's
 * own (Recursos/chupacabra).
 */
public class ChupacabraEntity extends Monster {
    public static final TagKey<Biome> SURFACE_BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "chupacabra_surface"));
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.02F, 0.04F), 1.0F);

    public static final int NONE = 0, BITE_RIGHT = 1, BITE_LEFT = 2, CROUCH = 3, LEAP = 4, AIR_BITE = 5, LAND = 6, SKID = 7, DRINK = 8;
    static final String[] CLIPS = {null, "bite_r", "bite_l", "crouch", "leap", "air_bite", "land", "skid", "drink"};
    /** How long each lasts; a leap and the bite in the air, at most. */
    static final int[] LENGTH = {0, 14, 14, 10, 40, 40, 10, 22, 40};
    /** The jaws close on this tick of a bite. From the one before {@link #COMMIT} on it no longer turns: that is the moment to dodge. */
    static final int SNAP = 7, COMMIT = 4, BITE_REST = 6, FLOW_TICKS = 12;
    static final double LEAP_MIN = 3, LEAP_MAX = 7.5, STALK_RANGE = 20;
    private static final ModelPaths PATHS = new ModelPaths("chupacabra");
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ChupacabraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STALKING = SynchedEntityData.defineId(ChupacabraEntity.class, EntityDataSerializers.BOOLEAN);

    private int actionTicks, cooldown, leapCooldown = 20, watched, flowTicks;
    private long wary;
    private LivingEntity prey;
    private Vec3 source, carcass;

    public ChupacabraEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 10; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE).define(STALKING, false); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(2, new ShelterGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55) {
            /** By day it does not leave the shade. */
            @Override protected Vec3 getPosition() { Vec3 to = super.getPosition(); return to != null && shunsDay() && level().canSeeSky(BlockPos.containing(to)) ? null : to; }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::huntable));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, 10, true, false, this::huntable));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, victim -> MonsterUpdate.isPrey(victim) && huntable(victim)));
    }

    // --- Day and shade ---
    /** Sageki's court fears nothing, and those his Amalgam fires have no time for it. */
    private boolean courtier() { return SagekiRules.master(this) != null; }
    boolean shunsDay() { return level().isDay() && !courtier(); }
    boolean inSun() { return shunsDay() && level().canSeeSky(blockPosition()); }
    /** By day it goes after nobody out in the open, unless they come within six blocks; whoever hurts it is another matter. */
    private boolean huntable(LivingEntity victim) { return !shunsDay() || !inSun() && (!level().canSeeSky(victim.blockPosition()) || distanceToSqr(victim) < 36); }
    /** The nearest spot under a roof or the trees, or better still in a cave, that it can walk to. */
    Vec3 shade() {
        BlockPos best = null; double score = Double.MAX_VALUE; BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 60; i++) {
            double reach = 4 + 20.0 * i / 60, a = random.nextDouble() * Mth.TWO_PI;
            pos.set(getX() + Math.cos(a) * reach, getY() + random.nextInt(9) - 4, getZ() + Math.sin(a) * reach);
            for (int down = 0; down < 5 && level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty(); down++) pos.move(0, -1, 0);
            if (level().canSeeSky(pos) || WalkNodeEvaluator.getPathTypeStatic(this, pos.immutable()) != PathType.WALKABLE || !level().noCollision(this, getType().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos)))) continue;
            double s = reach + level().getBrightness(LightLayer.SKY, pos) * 1.5;
            if (s < score) { score = s; best = pos.immutable(); }
        }
        return best == null ? null : Vec3.atBottomCenterOf(best);
    }

    // --- What it is doing ---
    public int action() { return entityData.get(ACTION); }
    public boolean stalking() { return entityData.get(STALKING); }
    void begin(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    private void finish() {
        if (biting(action())) cooldown = BITE_REST;
        begin(NONE);
        if (carcass != null && isAlive() && onGround() && carcass.distanceToSqr(position()) < 12) { flowTicks = 0; source = carcass; face(carcass, 180); begin(DRINK); getNavigation().stop(); }
        carcass = null;
    }
    static boolean biting(int action) { return action == BITE_RIGHT || action == BITE_LEFT; }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (!(level() instanceof ServerLevel server)) return;
        if (stalking() && (getTarget() == null || action() != NONE)) entityData.set(STALKING, false);
        boolean shot = getPersistentData().getBoolean(SagekiRules.MORTAR);
        if (isNoGravity()) { if (action() != NONE) begin(NONE); return; }   // Sageki is fusing it, or holding it in the air
        if (shot && action() == NONE && !onGround()) begin(LEAP);
        if (action() != NONE) act(server, shot);
        if (flowTicks > 0) { flowTicks--; flow(server); }
    }
    private void act(ServerLevel server, boolean shot) {
        int action = action(), t = ++actionTicks; LivingEntity target = getTarget();
        if (Paralysis.paralyzed(this) && action != LEAP && action != AIR_BITE) { carcass = null; begin(NONE); return; }
        switch (action) {
            case BITE_RIGHT, BITE_LEFT -> {
                stand(t < COMMIT || t > SNAP + 1);
                if (target != null && t < COMMIT) face(target.position(), 30);
                Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
                double lunge = target == null ? 0.2 : Mth.clamp((gap(target) - reach() * 0.85) * 0.45, 0, 0.34);   // no further than its jaws need
                if (t == COMMIT && lunge > 0.02 && onGround() && JumpArc.safeAt(this, position().add(ahead), 1)) { setDeltaMovement(ahead.x * lunge, getDeltaMovement().y, ahead.z * lunge); hasImpulse = true; }
                if (t == SNAP) snap(server, ahead);
            }
            case CROUCH -> {
                stand(true);
                if (target != null) face(target.position(), 30);
                if (t < LENGTH[CROUCH]) return;
                Vec3 jump = target == null || !target.isAlive() ? null : leapAt(target);   // the prey has moved while it crouched
                if (jump == null) { leapCooldown = 20; begin(NONE); return; }
                begin(LEAP); getNavigation().stop(); setSpeed(0); setZza(0); setOnGround(false); setDeltaMovement(jump); hasImpulse = true; hurtMarked = true;
                playSound(SoundEvents.ZOGLIN_ANGRY, 1.2F, 0.9F);
                return;
            }
            case LEAP -> {
                if (!shot && t > 1) {
                    LivingEntity caught = caught(server);
                    if (caught != null) {   // it holds on to whoever it reaches
                        begin(AIR_BITE); setDeltaMovement(getDeltaMovement().multiply(0.15, 0.5, 0.15)); hurtMarked = true; clamp(server, caught); return;
                    }
                }
                if (t > 1 && (onGround() || isInWater())) { begin(shot || isInWater() ? LAND : SKID); if (action() == SKID) skid(server); return; }
            }
            case AIR_BITE -> { if (t >= 6 && (onGround() || isInWater())) { stand(true); begin(LAND); return; } }
            case SKID -> { getNavigation().stop(); setSpeed(0); setZza(0); if (t < 9 && t % 2 == 0) dust(server, 3); }
            case DRINK -> {
                stand(true);
                if (t >= 6 && t <= 32) { flow(server); if (t % 8 == 0) playSound(SoundEvents.HONEY_DRINK, 0.9F, 0.55F + random.nextFloat() * 0.1F); }
            }
            default -> stand(true);
        }
        if (t >= LENGTH[action] && action() == action) finish();
    }
    /** It stays where it is, still falling if it is in the air. */
    private void stand(boolean still) { getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); if (still && onGround()) setDeltaMovement(0, getDeltaMovement().y, 0); }
    private void face(Vec3 at, float most) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
    }

    // --- The bite ---
    /** Where its mouth is on this tick of what it is doing. */
    Vec3 mouth() {
        String clip = CLIPS[action()]; Vec3 p = PATHS.at(clip == null ? "idle" : clip, "boca", clip == null ? 0 : actionTicks), ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90);
        return position().add(right.scale(p.x)).add(0, p.y, 0).add(ahead.scale(p.z));
    }
    /** How far ahead of its feet the jaws close. */
    static double reach() { return PATHS.at("bite_r", "boca", SNAP).z; }
    private double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= reach() && up < 2.2 && up + target.getBbHeight() > -0.4; }
    void startBite(LivingEntity target) {
        begin(random.nextBoolean() ? BITE_RIGHT : BITE_LEFT); face(target.position(), 60); playSound(SoundEvents.ZOGLIN_ATTACK, 0.8F, 0.75F + random.nextFloat() * 0.15F);
    }
    private boolean bitable(LivingEntity victim) {
        return victim != this && victim.isAlive() && (victim == getTarget() || victim.getType() != getType()) && !SagekiRules.allied(this, victim) && !(victim instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
    /** The jaws close: its prey, or else the nearest in front of them, is bitten. */
    private void snap(ServerLevel server, Vec3 ahead) {
        playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.8F, 1.2F);
        Vec3 right = Vec3.directionFromRotation(0, yBodyRot + 90); double reach = reach() + 0.45;
        server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return bitable(victim) && along + half > 0.3 && along - half < reach && side - half < 0.6 && to.y < 2.4 && to.y + victim.getBbHeight() > -0.6;
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(victim -> clamp(server, victim));
    }
    /** Whoever its open jaws and claws have reached in the air. */
    private LivingEntity caught(ServerLevel server) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot); AABB jaws = getBoundingBox().deflate(0.1, 0, 0.1).move(ahead.x * 0.5, 0.1, ahead.z * 0.5).inflate(0.25, 0, 0.25);
        return server.getEntitiesOfClass(LivingEntity.class, jaws, this::bitable).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).orElse(null);
    }
    private void clamp(ServerLevel server, LivingEntity victim) {
        if (doHurtTarget(victim) && !MonsterUpdate.hasBlood(victim)) server.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
    }

    // --- Blood ---
    /** Called after a bite lands: half of the damage dealt comes back as health, if there is blood in its victim, and runs into its mouth. */
    public void drink(LivingEntity victim, float damage) {
        if (!MonsterUpdate.hasBlood(victim)) return;
        heal(damage * 0.5F);
        source = victim.position().add(0, victim.getBbHeight() * 0.6, 0); flowTicks = FLOW_TICKS;
        if (level() instanceof ServerLevel server) server.sendParticles(BLOOD, source.x, source.y, source.z, 8, 0.25, 0.25, 0.25, 0);
    }
    /** Three trickles on their way from the wound to its mouth, sagging a little. */
    private void flow(ServerLevel server) {
        Vec3 mouth = mouth();
        for (int i = 0; i < 3; i++) {
            double u = (tickCount * 0.13 + i / 3.0) % 1; Vec3 at = source.lerp(mouth, u);
            server.sendParticles(BLOOD, at.x, at.y - Math.sin(u * Math.PI) * 0.12, at.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }
    /** An animal it has killed is drunk dry, two seconds in which it minds nothing else. Sageki's court does not dawdle. */
    @Override public boolean killedEntity(ServerLevel server, LivingEntity victim) {
        if (victim instanceof Animal && MonsterUpdate.hasBlood(victim) && !courtier()) carcass = victim.position().add(0, 0.25, 0);
        return super.killedEntity(server, victim);
    }

    // --- The pounce ---
    /** The push that takes it to its prey with nothing in the way, as flat as it can; null if there is none. */
    Vec3 leapAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double flat = to.horizontalDistance();
        if (flat < 1.5 || flat > LEAP_MAX + 2 || to.y > 2.5 || to.y < -5 || !hasLineOfSight(target) || !JumpArc.safeAt(this, target.position(), 3)) return null;
        Vec3 way = to.multiply(1, 0, 1).scale(1 / flat);
        for (double up = 0.36; up < 0.8; up += 0.1) { Vec3 jump = JumpArc.find(this, way, flat, to.y, up, 1.5, state -> false); if (jump != null) return jump; }
        return null;
    }
    boolean startPounce(LivingEntity target) {
        if (leapAt(target) == null) return false;
        begin(CROUCH); leapCooldown = 70 + random.nextInt(50); getNavigation().stop(); return true;
    }
    /** It has missed: it slides on with what was left of its jump. */
    private void skid(ServerLevel server) { playSound(SoundEvents.GRAVEL_STEP, 1.2F, 0.6F); playSound(SoundEvents.WOLF_WHINE, 0.7F, 0.6F); dust(server, 8); }
    private void dust(ServerLevel server, int count) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), count, 0.6, 0.05, 0.6, 0.1);
    }

    // --- Stalking ---
    /** Whether they have it in front of their eyes, and nothing in between. */
    boolean seenBy(LivingEntity target) {
        if (target.isSleeping() || distanceToSqr(target) > 30 * 30) return false;
        Vec3 to = getEyePosition().subtract(target.getEyePosition()).normalize();
        return Vec3.directionFromRotation(target.getXRot() * 0.5F, target.getYHeadRot()).dot(to) > 0.5 && target.hasLineOfSight(this);
    }
    /** Whether it still creeps up on its prey: until it is looked at for a moment, or hurt; and again if nobody has looked for ten seconds. */
    private boolean unnoticed(LivingEntity target) {
        long now = level().getGameTime();
        if (target != prey) { prey = target; watched = 0; wary = getLastHurtByMob() == target ? now + 200 : 0; }
        watched = seenBy(target) ? watched + 1 : 0;
        if (watched >= 4 || getLastHurtByMob() == target && tickCount - getLastHurtByMobTimestamp() < 20) {
            if (wary < now && stalking()) playSound(SoundEvents.ZOGLIN_ANGRY, 1.2F, 0.7F);
            wary = now + 200;
        }
        return wary < now;
    }

    /** It creeps or runs up to its prey and chooses between a bite and a pounce. */
    class HuntGoal extends Goal {
        private int repath;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() || action() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = 0; setAggressive(true); }
        @Override public void stop() { setAggressive(false); entityData.set(STALKING, false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            boolean hidden = unnoticed(target);
            if (action() == DRINK) return;
            getLookControl().setLookAt(target, 30, 30);
            if (action() != NONE || Paralysis.paralyzed(ChupacabraEntity.this)) return;
            double distance = distanceTo(target); boolean near = withinReach(target), creeps = hidden && !near && distance < STALK_RANGE && hasLineOfSight(target);
            if (stalking() != creeps) { entityData.set(STALKING, creeps); repath = 0; }
            if (near && cooldown == 0 && hasLineOfSight(target)) { startBite(target); return; }
            if (onGround() && !near && leapCooldown == 0 && distance >= LEAP_MIN && distance <= LEAP_MAX && (creeps || random.nextInt(6) == 0)) { if (startPounce(target)) return; leapCooldown = 10; }
            if (--repath <= 0) { repath = 4 + random.nextInt(4); if (gap(target) > reach() * 0.85) getNavigation().moveTo(target, creeps ? 0.6 : 1); else getNavigation().stop(); }
        }
    }
    /** Caught out in the open by daylight, it runs for the shade. */
    class ShelterGoal extends Goal {
        private Vec3 to; private int rest;
        ShelterGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!inSun() || rest-- > 0) return false;
            rest = 10; to = shade(); return to != null;
        }
        @Override public boolean canContinueToUse() { return shunsDay() && !getNavigation().isDone(); }
        @Override public void start() { getNavigation().moveTo(to.x, to.y, to.z, 0.95); }
        @Override public void stop() { getNavigation().stop(); }
    }

    /** Caves everywhere (deep and out of the sky), or the surface of plains and forests on dark nights. */
    public static boolean canSpawn(EntityType<ChupacabraEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        boolean cave = pos.getY() < level.getSeaLevel() - 8 && !level.canSeeSky(pos);
        return cave || level.getBiome(pos).is(SURFACE_BIOMES);
    }

    // --- Client: what the renderer needs ---
    public int actionStarted = -100;
    private int shown, faded; private float turn = 1, turnO = 1, fadedTicks;
    private float stride, strideO, gait, gaitO, pace, paceO, low, lowO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 walking, 1 running. */
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    /** How far down it has got to stalk. */
    public float low(float partial) { return Mth.lerp(partial, lowO, low); }
    /** What it does now and what it did before, and how far it has gone from one to the other. */
    public String shown() { return CLIPS[shown]; }
    public String faded() { return CLIPS[faded]; }
    public float fadedTicks() { return fadedTicks + tickCount - actionStarted; }
    public float turned(float partial) { return Mth.lerp(partial, turnO, turn); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == shown) return;
        faded = shown; fadedTicks = tickCount - actionStarted; shown = action(); actionStarted = tickCount; turn = turnO = 0;
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        strideO = stride; gaitO = gait; paceO = pace; turnO = turn; lowO = low;
        turn = Mth.approach(turn, 1, shown == NONE ? 0.25F : 0.5F); low = Mth.approach(low, stalking() ? 1 : 0, 0.14F);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo); boolean stepping = shown == NONE && (onGround() || isInWater());
        if (moved > 3 || !stepping) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.04F), 0.2F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.17F : 0.21F) ? 1 : 0, 0.17F);
        float before = stride;
        stride += moved / Mth.lerp(low, Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run")), PATHS.stride("stalk"));
        if (pace > 0.5F && low < 0.5F && (int) (before * 2) != (int) (stride * 2)) level().playLocalSound(getX(), getY(), getZ(), SoundEvents.WOLF_STEP, SoundSource.HOSTILE, 0.35F + 0.25F * gait, 0.8F, false);
    }
    /** The steps are heard when its paws come down (see tick), and not at all while it stalks. */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return super.causeFallDamage(distance - 4, multiplier, source); }
    /** A zoglin's grunt and a ravager's cry, both played deep (see getVoicePitch). */
    @Override protected SoundEvent getAmbientSound() { return stalking() ? null : SoundEvents.ZOGLIN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.FOX_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.65F; }
    @Override public int getAmbientSoundInterval() { return 240; }
}
