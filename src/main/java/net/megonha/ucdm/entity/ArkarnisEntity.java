package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Arkarnis: a huge night stalker of plains and meadows, with the animations of its own model (Recursos/arkarnis). From afar it creeps
 * up on its prey, low and translucent (never invisible), only its eyes lit, and stands as still as a shadow while a player looks at it.
 * Close enough, it rears up and roars, and every animal around runs. It bites (wither and weakness), claws at whoever is right against
 * it, sweeps whoever is behind it with its tail, and dashes in a straight line through everyone in the way: into a wall, it stuns
 * itself; off a cliff, never. Its head, neck, trunk and tail can be hit; its horns and spines cannot. Immune to poison and wither.
 */
public class ArkarnisEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "arkarnis_biomes"));
    static final double STALK_SPEED = 0.48, CHARGE_SPEED = 1.15, FLEE_RANGE = 14;
    /** It hides beyond the one, and shows itself within the other, in blocks. */
    public static final double HIDES = 9, REVEALS = 7;
    /** Of the damage of its bite: each claw, and its tail. */
    public static final float CLAW = 0.5F, TAIL = 0.6F;
    /** Ticks. A bite: it stops aiming, the jaws shut, it is over. */
    public static final int BITE_LOCK = 5, BITE_HIT = 8, BITE_TICKS = 17;
    /** Ticks. The claws: the right one, the left one, it is over. */
    public static final int CLAW_RIGHT = 6, CLAW_LEFT = 12, CLAW_TICKS = 20;
    /** Ticks. The tail sweeps from the one to the other, and it is over; and how long until the next one. */
    public static final int TAIL_FROM = 9, TAIL_TO = 14, TAIL_TICKS = 23, TAIL_COOLDOWN = 60;
    /** Ticks. Its roar as it shows itself: when it is heard, and how long it takes. */
    public static final int ROAR_AT = 9, ROAR_TICKS = 36;
    /** Ticks. Its dash: it crouches, no longer aims, is off, for so long at the most; it brakes, or is stunned; and how long until the next one. */
    public static final int CROUCH_LOCK = 12, CROUCH_TICKS = 16, DASH_TICKS = 13, BRAKE_TICKS = 12, STUN_TICKS = 40, DASH_COOLDOWN = 140;
    /** From how near and from how far it dashes, in blocks; and how fast, in blocks a tick. */
    public static final double DASH_NEAR = 8, DASH_FAR = 20, DASH_SPEED = 1.6;
    /** Ticks it stays in plain sight after its roar, a dash or a wound; how long it puts up with being stared at before it may dash; and how long until it moves again once nobody looks. */
    static final int REVEALED = 120, PATIENCE = 100, UNSEEN = 8;
    /** Ticks: its chest hits the ground, it falls on its side, its eyes shut, and it is gone. */
    public static final int CHEST = 23, FALLS = 36, SHUT = 40, DEATH_TICKS = 58;
    /** How much it turns as it hunts, in degrees a tick. */
    private static final float TURN = 16;
    /** Where its jaws shut, from its feet: ahead, the nearest, the farthest and up; and how low and how high; and how near a thing must be to be bitten. */
    static final double BITE_NEAR = 1.7, BITE_FAR = 2.65, BITE_UP = 1.25, BITE_LOW = 1.4, BITE_HIGH = 5.37, JAWS = 1.05;
    /** How far ahead of its feet its snout goes as it dashes, and how high. */
    static final double SNOUT = 3.35, LOW = 1.9;
    /** What it is doing. */
    public static final int NONE = 0, BITE = 1, CLAWS = 2, ROAR = 3, TAIL_R = 4, TAIL_L = 5, CROUCH = 6, DASH = 7, BRAKE = 8, STUN = 9;
    private static final int[] LENGTHS = {0, BITE_TICKS, CLAW_TICKS, ROAR_TICKS, TAIL_TICKS, TAIL_TICKS, CROUCH_TICKS, 0, BRAKE_TICKS, STUN_TICKS};
    private static final String[] CLIPS = {null, null, "claws", "roar", "tail_r", "tail_l", "crouch", "dash", "brake", "stun"};
    private static final ModelPaths PATHS = new ModelPaths("arkarnis");
    private static final EntityDataAccessor<Boolean> STALKING = SynchedEntityData.defineId(ArkarnisEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(ArkarnisEntity.class, EntityDataSerializers.BOOLEAN);
    /** How far and how high it bites, 0 to 1. Before the action: the client must have it as it begins. */
    private static final EntityDataAccessor<Vector3f> BITE_AIM = SynchedEntityData.defineId(ArkarnisEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ArkarnisEntity.class, EntityDataSerializers.INT);

    private static final String[] PART_AT = {"cabeca", "boca", "pescoco", "peito", "cauda2", "cauda3", "cauda4"};
    private final BodyPart[] parts = {new BodyPart(this, 1, 0.9F), new BodyPart(this, 0.8F, 0.7F), new BodyPart(this, 0.9F, 1.1F), new BodyPart(this, 1.3F, 1.3F),
            new BodyPart(this, 0.8F, 0.8F), new BodyPart(this, 0.8F, 0.6F), new BodyPart(this, 0.7F, 0.5F)};

    private int actionTicks, dashCooldown = 60, tailCooldown, strikeCooldown, revealed, stared, unseen = UNSEEN, run;
    private float lockedYaw;
    private Vec3 from = Vec3.ZERO;
    /** Whom this dash, or this sweep of its tail, has already hit. */
    private final Set<LivingEntity> struck = new HashSet<>();

    public ArkarnisEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); xpReward = 20;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.43).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.ATTACK_KNOCKBACK, 0.8);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(STALKING, false).define(FROZEN, false).define(BITE_AIM, new Vector3f()).define(ACTION, NONE);
    }
    public boolean stalking() { return entityData.get(STALKING); }
    /** Whether it stands still because somebody is looking at it. */
    public boolean frozen() { return entityData.get(FROZEN); }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** Whether all of its body is at it; it bites and claws as it walks. */
    public static boolean whole(int action) { return action >= ROAR; }
    public static int length(int action) { return LENGTHS[action]; }
    public static String clip(int action) { return CLIPS[action]; }
    private static boolean spared(LivingEntity e) { return e instanceof ArkarnisEntity || e instanceof Player p && (p.isCreative() || p.isSpectator()); }
    /** How big it is: just out of the egg, a good deal smaller. */
    private float size() { return getScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    // --- the hunt ---
    class HuntGoal extends Goal {
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return action() != NONE || getTarget() != null && getTarget().isAlive() && !spared(getTarget()); }
        @Override public void start() { setAggressive(getTarget() != null); }
        @Override public void stop() { show(); getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) { show(); halt(); return; }
            setAggressive(true);
            if (whole(action()) || locked()) { halt(); return; }
            Vec3 to = target.position().subtract(position()), at = local(target.getBoundingBox().getCenter());
            double size = size(), wide = target.getBbWidth() / 2 / size, far = to.horizontalDistance() / size - wide, distance = distanceTo(target);
            boolean sees = getSensing().hasLineOfSight(target), free = action() == NONE, firm = onGround() || isInWater();
            if (free && firm && !stalking() && tailCooldown <= 0) for (LivingEntity behind : new LivingEntity[]{target, getLastHurtByMob()}) if (behind != null && behind.isAlive() && !spared(behind) && behind(behind)) { act(local(behind.position()).x < 0 ? TAIL_R : TAIL_L); return; }
            if (stalking() && free && onGround() && distance <= REVEALS && (sees || distance < 4)) { act(ROAR); return; }
            if (!stalking() && free && distance > HIDES && revealed <= 0) entityData.set(STALKING, true);
            boolean seen = stalking() && watched(); stared = seen ? stared + 1 : 0;
            if (free && sees && onGround() && dashCooldown <= 0 && distance >= DASH_NEAR && distance <= DASH_FAR && (!seen || stared > PATIENCE) && off(to) < 30 && Math.abs(to.y) < 3 && random.nextInt(25) == 0) { act(CROUCH); return; }
            if (stalking()) {
                unseen = seen ? 0 : unseen + 1; boolean still = unseen < UNSEEN;
                if (still != frozen()) entityData.set(FROZEN, still);
                if (still) { halt(); return; }
                getLookControl().setLookAt(target, 10, 20); close(target, STALK_SPEED); return;
            }
            getLookControl().setLookAt(target, 30, 30);
            if (far > (free ? 1.9 : 2.3)) close(target, free ? CHARGE_SPEED : 0.75); else { halt(); face(to, 14); }
            if (!free || strikeCooldown > 0 || !sees || !firm) return;
            boolean claws = at.z - wide < 2.1 && at.z > 0.4 && at.y < 3.4 && at.y > -0.4 && Math.abs(at.x) - wide < 1.1;
            boolean bites = at.z - wide < (at.y < 0.6 ? 2.4 : BITE_FAR + 0.6) && at.z > 0.7 && at.y > -0.8 && at.y < BITE_HIGH + 0.8 && Math.abs(at.x) - wide < 0.8;
            if (claws && (!bites || random.nextInt(5) < 2)) act(CLAWS); else if (bites) act(BITE);
        }
        private void close(LivingEntity target, double speed) {
            if (CloseIn.straight(ArkarnisEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed); return; }
            if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, speed); else getNavigation().setSpeedModifier(speed);
        }
    }
    /** Whether a player looks right at it, and nothing stands in between. */
    public boolean watched() {
        Vec3 middle = position().add(0, getBbHeight() * 0.45, 0);
        for (Player player : level().players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            Vec3 to = middle.subtract(player.getEyePosition()); double far = to.length();
            if (far < 64 && to.dot(player.getViewVector(1)) > far * 0.93 && player.hasLineOfSight(this)) return true;
        }
        return false;
    }
    /** Out of the shadows. */
    private void show() { if (stalking()) entityData.set(STALKING, false); if (frozen()) entityData.set(FROZEN, false); stared = 0; unseen = UNSEEN; }
    /** Whether its tail reaches it, and its head does not. */
    private boolean behind(LivingEntity e) { Vec3 at = local(e.position()); double wide = e.getBbWidth() / 2 / size(); return at.z < -0.9 && at.z + wide > -3.5 && Math.abs(at.x) - wide < 2.2 && at.y < 1.8 && at.y > -1.2; }

    private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    /** How many degrees it is from facing that way; and turns its whole body so, at most so many. */
    private float off(Vec3 to) { return Mth.degreesDifferenceAbs(yBodyRot, yaw(to)); }
    private void face(Vec3 to, float most) { yBodyRot = Mth.approachDegrees(yBodyRot, yaw(to), most); setYRot(yBodyRot); lockedYaw = yBodyRot; }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    /** Its bite, or its claws, are on their way: it no longer turns after its prey. */
    private boolean locked() { return action() == BITE && ticks() > BITE_LOCK && ticks() <= BITE_HIT + 2 || action() == CLAWS && ticks() > CLAW_RIGHT - 3 && ticks() <= CLAW_LEFT + 1; }

    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0;
        if (action != NONE) show();
        switch (action) {
            case BITE -> { aimBite(getTarget()); playSound(UCDM.ARKARNIS_OPEN.get(), 1, pitch()); }
            case ROAR -> { halt(); revealed = REVEALED; }
            case TAIL_R, TAIL_L -> { halt(); struck.clear(); }
            case CROUCH -> { halt(); revealed = REVEALED; dashCooldown = DASH_COOLDOWN; run = DASH_TICKS; playSound(UCDM.ARKARNIS_CHARGE.get(), 2, pitch()); }
            case DASH -> { struck.clear(); from = position(); playSound(UCDM.ARKARNIS_DASH.get(), 2.5F, pitch()); }
            case STUN -> { halt(); playSound(UCDM.ARKARNIS_CRASH.get(), 2, pitch()); }
            default -> { }
        }
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (dashCooldown > 0) dashCooldown--;
        if (tailCooldown > 0) tailCooldown--;
        if (strikeCooldown > 0) strikeCooldown--;
        if (revealed > 0) revealed--;
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        Vec3 to = target == null || !target.isAlive() ? null : target.position().subtract(position());
        switch (action) {
            case BITE -> {
                if (to != null && actionTicks <= BITE_LOCK) { face(to, 14); aimBite(target); }
                if (actionTicks == BITE_HIT) snap(server);
                if (actionTicks >= BITE_TICKS) { strikeCooldown = 4; act(NONE); }
            }
            case CLAWS -> {
                if (to != null && actionTicks <= CLAW_RIGHT - 3) face(to, 14);
                if (actionTicks == CLAW_RIGHT || actionTicks == CLAW_LEFT) {
                    playSound(UCDM.ARKARNIS_CLAW.get(), 1.1F, pitch());
                    for (LivingEntity victim : within(server, 0.85, point(actionTicks == CLAW_RIGHT ? "mao_d" : "mao_e"), new Vec3(0, 1.2, 1.5))) {
                        Vec3 moved = victim.getDeltaMovement(); boolean first = actionTicks == CLAW_RIGHT;
                        if (strike(victim, CLAW) && first) { victim.setDeltaMovement(moved); victim.hurtMarked = true; }   // the first one leaves them there for the second
                    }
                }
                if (actionTicks >= CLAW_TICKS) { strikeCooldown = 4; act(NONE); }
            }
            case ROAR -> {
                if (to != null && actionTicks < 8) face(to, 12);
                if (actionTicks == ROAR_AT) { playSound(UCDM.ARKARNIS_ROAR.get(), 3, pitch()); scareAnimals(); }
                if (actionTicks >= ROAR_TICKS) act(NONE);
            }
            case TAIL_R, TAIL_L -> {
                if (actionTicks == TAIL_FROM) playSound(UCDM.ARKARNIS_TAIL.get(), 1.4F, pitch());
                if (actionTicks >= TAIL_FROM && actionTicks <= TAIL_TO) sweep(server, action == TAIL_R ? 1 : -1);
                if (actionTicks >= TAIL_TICKS) { tailCooldown = TAIL_COOLDOWN; act(NONE); }
            }
            case CROUCH -> {
                if (to != null && actionTicks <= CROUCH_LOCK) { face(to, 12); run = Mth.clamp(Mth.ceil((to.horizontalDistance() + 3) / DASH_SPEED), 4, DASH_TICKS); }
                if (actionTicks >= CROUCH_TICKS) act(DASH);
            }
            case DASH -> dashTick(server);
            default -> { if (actionTicks >= LENGTHS[action]) act(NONE); }
        }
    }
    /** Seen plainly, its face sends every animal nearby running. */
    private void scareAnimals() {
        for (Animal animal : level().getEntitiesOfClass(Animal.class, getBoundingBox().inflate(FLEE_RANGE), a -> a.isAlive() && MonsterUpdate.isPrey(a) && a.hasLineOfSight(this))) {
            Vec3 away = DefaultRandomPos.getPosAway(animal, 16, 7, position());
            if (away != null) animal.getNavigation().moveTo(away.x, away.y, away.z, 1.7);
        }
    }

    // --- its blows ---
    /** The bite and the dash: its damage, wither and weakness. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 1), this);
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1), this);
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6), target.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        }
        return hit;
    }
    /** What it does with its claws and its tail: that much of its bite's damage. */
    private boolean strike(LivingEntity victim, float part) {
        victim.invulnerableTime = 0; setLastHurtMob(victim);
        return victim.hurt(damageSources().mobAttack(this), part * (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.WITHER) && super.canBeAffected(effect); }
    /** A wound gives it away. */
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && source.getEntity() != null) { revealed = Math.max(revealed, REVEALED); show(); }
        return hit;
    }

    private void aimBite(@Nullable LivingEntity target) {
        if (target == null) { entityData.set(BITE_AIM, new Vector3f(0.5F, 0, 0)); return; }
        Vec3 at = local(target.getBoundingBox().getCenter());
        double high = Mth.clamp((at.y - BITE_LOW) / (BITE_HIGH - BITE_LOW), 0, 1), far = high > 0.95 ? 0 : ((at.z - high * BITE_UP) / (1 - high) - BITE_NEAR) / (BITE_FAR - BITE_NEAR);
        entityData.set(BITE_AIM, new Vector3f((float) Mth.clamp(far, 0, at.y < 0.6 ? 0.25 : 1), (float) high, 0));
    }
    /** The jaws shut on what is between them. */
    private void snap(ServerLevel server) {
        playSound(UCDM.ARKARNIS_BITE.get(), 1.3F, pitch());
        for (LivingEntity victim : within(server, JAWS, point("boca"), point("goela"))) { victim.invulnerableTime = 0; doHurtTarget(victim); }
    }
    private void sweep(ServerLevel server, int way) {
        List<LivingEntity> victims = within(server, 0.75, point("cauda2"), point("cauda3"), point("cauda4")); victims.removeIf(e -> local(e.position()).z > 0.3 || !struck.add(e));
        for (LivingEntity victim : victims) if (strike(victim, TAIL)) shove(victim, BodyPart.offset(yBodyRot, 0.8 * way, 0, -0.6), 0.8, 0.35);
        if (!victims.isEmpty()) playSound(UCDM.ARKARNIS_CRASH.get(), 1, 1.3F * pitch());
    }
    private static void shove(LivingEntity victim, Vec3 way, double far, double up) {
        double k = 1 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (k <= 0) return;
        victim.setDeltaMovement(way.x * far * k, up * k, way.z * far * k); victim.hasImpulse = true; victim.hurtMarked = true; victim.setOnGround(false);
    }

    // --- the dash ---
    /** In a straight line, through everyone; a wall stuns it, and it stops short of a cliff. */
    private void dashTick(ServerLevel server) {
        Vec3 ahead = BodyPart.offset(yBodyRot, 0, 0, 1); double size = size(), speed = DASH_SPEED * Math.sqrt(size);
        double gone = position().subtract(from).dot(ahead);
        for (LivingEntity victim : inTheWay(server, gone)) if (struck.add(victim)) {
            Vec3 aside = BodyPart.offset(yBodyRot, local(victim.position()).x < 0 ? -0.45 : 0.45, 0, 1); victim.invulnerableTime = 0;
            if (PrimordialEnergy.as(Release.SOUND, () -> doHurtTarget(victim))) shove(victim, aside, 1.2, 0.4);
            playSound(UCDM.ARKARNIS_CRASH.get(), 1.2F, 1.15F * pitch());
        }
        double room = room(ahead, speed);
        if (room < 0.1 || actionTicks > 1 && horizontalCollision && gone < speed * 0.4) { setDeltaMovement(ahead.scale(-0.25).add(0, 0.12, 0)); hasImpulse = true; act(STUN); return; }
        if (actionTicks > run || !firm(ahead, speed)) { setDeltaMovement(getDeltaMovement().multiply(0.1, 1, 0.1)); act(BRAKE); return; }
        from = position(); speed = Math.min(speed, room);
        setDeltaMovement(ahead.x * speed, Math.min(getDeltaMovement().y, 0.1), ahead.z * speed); hasImpulse = true;
    }
    /** How far it can still go before its snout is against a wall, up to that much. */
    private double room(Vec3 ahead, double speed) {
        Vec3 chest = onWorld(new Vec3(0, LOW, 0)); double snout = SNOUT * size();
        HitResult hit = level().clip(new ClipContext(chest, chest.add(ahead.scale(snout + speed)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(chest) - snout : speed;
    }
    /** Whoever stands from its tail root to its snout, as wide as it is, counting what it has just run across. */
    private List<LivingEntity> inTheWay(ServerLevel server, double gone) {
        double size = size(), back = Math.max(0, gone) / size;
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate((SNOUT + 1) * size), e -> {
            if (!e.isAlive() || spared(e)) return false;
            Vec3 at = local(e.position()); double wide = e.getBbWidth() / 2 / size;
            return Math.abs(at.x) - wide < 1.2 && at.z + wide > -back && at.z - wide < SNOUT && at.y < 3 && at.y + e.getBbHeight() / size > -0.3 && !Breath.walled(this, onWorld(new Vec3(0, LOW, 0)), e);
        });
    }
    /** Ground, no more than three blocks below, all the way to where it is about to be. */
    private boolean firm(Vec3 ahead, double speed) {
        for (double far = 0.8; far <= speed + 1.3 * size(); far += 0.7) {
            BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(ahead.scale(far)).add(0, 1.1, 0)).mutable(); boolean ground = false;
            for (int down = 0; down < 5 && !ground; down++, pos.move(Direction.DOWN)) {
                BlockState state = level().getBlockState(pos);
                if (!state.getFluidState().isEmpty()) break;
                ground = !state.getCollisionShape(level(), pos).isEmpty();
            }
            if (!ground) return false;
        }
        return true;
    }

    // --- where things are ---
    private Vec3 onWorld(Vec3 at) { Vec3 to = at.scale(size()); return position().add(BodyPart.offset(yBodyRot, to.x, to.y, to.z)); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    /** What is that near to any of those points of its model, and not behind a wall. */
    private List<LivingEntity> within(ServerLevel server, double reach, Vec3... points) {
        double near = Math.max(0.5, reach * size()); AABB around = null; Vec3[] at = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) { at[i] = onWorld(points[i]); around = around == null ? new AABB(at[i], at[i]) : around.minmax(new AABB(at[i], at[i])); }
        return server.getEntitiesOfClass(LivingEntity.class, around.inflate(near), e -> {
            if (!e.isAlive() || spared(e)) return false;
            for (Vec3 point : at) if (e.getBoundingBox().distanceToSqr(point) <= near * near) return !Breath.walled(this, onWorld(new Vec3(0, 2.8, 0.1)), e);
            return false;
        });
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f aim = entityData.get(BITE_AIM); return PATHS.at("bite_near", name, t).lerp(PATHS.at("bite_far", name, t), aim.x).lerp(PATHS.at("bite_up", name, t), aim.y); }
        if (action != NONE) return PATHS.at(CLIPS[action], name, t);
        if (stalking()) return PATHS.at("stalk", name, tickCount);
        double moved = getDeltaMovement().horizontalDistanceSqr();
        return PATHS.at(moved > 0.1 ? "run" : moved > 0.0025 ? "walk" : "idle", name, tickCount);
    }

    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (isDeadOrDying()) return;   // it falls as it was
                if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), TURN + 2); else super.clientTick(); }   // on the hunt, just as the server turned it
                else if (whole(action()) || locked()) { yBodyRot = lockedYaw; setYRot(yBodyRot); }
                else if (isAggressive()) { yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), stalking() ? 5 : TURN); setYRot(yBodyRot); }
                else super.clientTick();
            }
        };
    }

    // --- every tick ---
    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }

    // --- client: what the renderer needs ---
    public int actionStarted = -100, hurtStarted = -100, landed = -100;
    private int shown, body, bodyStarted = -100, blink = 40;
    private boolean falling;
    /** 0 solid to 1 fully stalking, eased so it fades rather than blinks. */
    public float stealth, stealthO;
    private float stride, strideO, pace, paceO, gait, gaitO, air, airO, far, farO, high, highO, whole, wholeO, low, lowO, cracks, cracksO;
    /** How far along its step it is. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 1 falling; 1 with all of its body at something; 1 as low as it stalks. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float whole(float partial) { return Mth.lerp(partial, wholeO, whole); }
    public float low(float partial) { return Mth.lerp(partial, lowO, low); }
    /** How far, and how high, it is biting: 0 to 1. */
    public float far(float partial) { return Mth.lerp(partial, farO, far); }
    public float high(float partial) { return Mth.lerp(partial, highO, high); }
    /** How hidden it is, and how lit the cracks of its neck and its ribs are: 0 to 1. */
    public float stealth(float partial) { return Mth.lerp(partial, stealthO, stealth); }
    public float cracks(float partial) { return Mth.lerp(partial, cracksO, cracks); }
    /** Whether it has its eyes shut; never as it stalks. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= SHUT : blink < 3 && !stalking() || tickCount - hurtStarted < 5 && tickCount >= hurtStarted; }
    /** What it is doing with its head and arms, or did last; and with all of its body, and since when. */
    public int shown() { return shown; }
    public int body() { return body; }
    public int bodyStarted() { return bodyStarted; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide || action() == NONE) return;
        shown = action(); actionStarted = tickCount;
        if (whole(shown)) { body = shown; bodyStarted = tickCount; }
        if (shown == BITE) { Vector3f aim = entityData.get(BITE_AIM); far = farO = aim.x; high = highO = aim.y; }
        if (shown == DASH && tickCount > 2) { Vec3 at = onWorld(new Vec3(0, LOW, 0.6)); level().addParticle(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 0, 0, 0); dust(1.2F); }
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 8) hurtStarted = tickCount; }
    private void clientTick() {
        strideO = stride; paceO = pace; gaitO = gait; airO = air; farO = far; highO = high; wholeO = whole; lowO = low; stealthO = stealth; cracksO = cracks;
        int action = action(), t = ticks();
        if (action == BITE) { Vector3f bite = entityData.get(BITE_AIM); far = Mth.approach(far, bite.x, 0.25F); high = Mth.approach(high, bite.y, 0.25F); }
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 7 : 50 + random.nextInt(110);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size(), climbed = (float) (getY() - yo) / size();
        if (moved > 3 / size()) moved = 0;
        boolean all = whole(action), hidden = stalking() && isAlive(), up = !onGround() && !isInWater() && !all && !isDeadOrDying();
        whole = Mth.approach(whole, all ? 1 : 0, 0.25F);
        low = all ? 0 : Mth.approach(low, hidden ? 1 : 0, hidden ? 0.07F : 0.15F);   // its roar, and its dash, begin from down there
        stealth = Mth.approach(stealth, hidden ? 1 : 0, hidden ? 0.05F : 0.14F);
        cracks = Mth.approach(cracks, !isAlive() ? 0 : action == DASH ? 1 : action == CROUCH ? Mth.clamp(t / 13F, 0, 1) : 0, action == CROUCH || action == DASH ? 0.2F : 0.07F);
        air = Mth.approach(air, up && climbed < -0.12F ? 1 : up && air > 0 ? air : 0, up ? 0.18F : 0.34F);
        if (up && climbed < -0.3F) falling = true; else if (onGround()) { if (falling) { landed = tickCount; dust(1); level().playLocalSound(getX(), getY(), getZ(), UCDM.ARKARNIS_FALL.get(), SoundSource.HOSTILE, 1.2F, pitch(), false); } falling = false; } else if (isInWater() || all) falling = false;
        if (isAlive()) effects(action, t);
        pace = Mth.approach(pace, all ? 0 : onGround() ? Math.min(1, moved / 0.04F) : pace > 0.05F ? pace - 0.04F : 0, 0.15F);
        gait = Mth.approach(gait, moved > 0.3F ? 1 : 0, 0.1F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        if (!all) stride += (back ? -moved : moved) / Mth.lerp(low, Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run")), PATHS.stride("stalk"));
    }
    private void effects(int action, int t) {
        if (stalking() && random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.8), getY() + random.nextDouble() * 2 * size(), getRandomZ(0.8), 0, 0.01, 0);   // a faint wisp of shadow trails the stalker
        if (action == CROUCH && (t == 4 || t == 11)) dust(0.4F);
        if (action == DASH) for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.CLOUD, getRandomX(0.7), getY() + random.nextDouble() * 2 * size(), getRandomZ(0.7), 0, 0.02, 0);
        if (action == BRAKE && t < 6) dust(0.3F);
        if ((action == TAIL_R || action == TAIL_L) && t == 11) dust(0.3F);
        if (action == STUN && t == 1) { Vec3 at = onWorld(new Vec3(0, LOW, SNOUT)); for (int i = 0; i < 14; i++) level().addParticle(ParticleTypes.POOF, at.x, at.y, at.z, random.nextGaussian() * 0.1, random.nextGaussian() * 0.1, random.nextGaussian() * 0.1); }
        if (action == STUN && t > 5 && t < 36) {   // stars, round its head
            double a = t * 0.6; Vec3 at = onWorld(point("cabeca").add(Math.cos(a) * 0.8, 0.9, Math.sin(a) * 0.8)); level().addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0);
        }
    }
    private void dust(float level) {
        BlockState under = getBlockStateOn(); if (under.isAir() || !under.getFluidState().isEmpty()) return;
        for (int i = 0; i < 22 * level; i++) { double a = random.nextDouble() * Math.PI * 2, r = (0.7 + random.nextDouble() * 0.6) * size(); level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), getX() + Math.cos(a) * r, getY() + 0.1, getZ() + Math.sin(a) * r, Math.cos(a) * 0.15, 0.12, Math.sin(a) * 0.15); }
    }

    /** One last hoarse roar, its knees give way, it falls on its side, and the red goes out. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == CHEST || deathTime == FALLS)) {
            level().playLocalSound(getX(), getY(), getZ(), UCDM.ARKARNIS_FALL.get(), SoundSource.HOSTILE, 1.6F, (deathTime == CHEST ? 1.05F : 0.9F) * pitch(), false);
            for (int i = 0; i < 16; i++) level().addParticle(ParticleTypes.POOF, getX() + random.nextGaussian() * size(), getY() + 0.1, getZ() + random.nextGaussian() * size(), random.nextGaussian() * 0.05, 0.03, random.nextGaussian() * 0.05);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    public static boolean canSpawn(EntityType<ArkarnisEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    /** Just out of the egg (see {@link Hatchling}) its voice is a small one. */
    private float pitch() { return size() < 0.6F ? 1.45F : 1; }
    @Override protected SoundEvent getAmbientSound() { return stalking() || action() != NONE ? null : UCDM.ARKARNIS_IDLE.get(); }
    @Override public int getAmbientSoundInterval() { return 200; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.ARKARNIS_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.ARKARNIS_DEATH.get(); }
    /** Heavy steps; as it stalks, none at all. */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { if (!stalking()) playSound(UCDM.ARKARNIS_STEP.get(), 0.6F, pitch() * (0.92F + random.nextFloat() * 0.16F)); }
    @Override protected float nextStep() { return moveDist + 1.5F * size(); }
    @Override protected float getSoundVolume() { return 1.3F; }
    @Override public float getVoicePitch() { return pitch() * (0.94F + random.nextFloat() * 0.12F); }
    /** Its head and its tail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(3.5 * size(), 2 * size(), 3.5 * size()); }
}
