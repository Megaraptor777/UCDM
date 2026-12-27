package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Megahorn, King Lurker's soldier: a hulking violet rhinoceros beetle that walks on two legs and, its wing cases open, flies. It fights
 * with both fists, a hammer blow and the blade on its forearm, and each hurts when it lands. Its fists fly off as missiles and grow back;
 * it blows a cloud of poison from the spike at the foot of its horn; now and then it digs its feet in and throws twenty punches in two
 * seconds. Struck three times in three seconds it crosses its blades: whoever strikes them from the front meanwhile gets half the blow
 * back, unless with an axe. It dodges one attack in five, where there is room to. It punches its way through anything but bedrock.
 * <p>
 * Four or five threatened Gigahorns can also fuse into one for half a minute (see GigahornEntity): such a Megahorn breaks no blocks, and
 * splits back into the swarm when its time runs out.
 */
public class MegahornEntity extends Monster {
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.BOOLEAN), SENTRY = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.BOOLEAN);
    /** What it does; which way it dodges; which fists are missing (1: the right one, 2: the left one). */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.INT), DODGE = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.INT),
            MISSING = SynchedEntityData.defineId(MegahornEntity.class, EntityDataSerializers.INT);
    public static final int NONE = 0, MISSILE_RIGHT = 1, MISSILE_LEFT = 2, MISSILE_BOTH = 3, POISON = 4, PUNCH_RIGHT = 5, PUNCH_LEFT = 6, HAMMER = 7, SLASH = 8, BARRAGE = 9, PARRY = 10, PARRY_OPEN = 11, RIPOSTE = 12, STAGGER = 13,
            TAKEOFF = 14, LAND = 15, SALUTE = 16, FUSE = 17, SPLIT = 18;
    static final String[] CLIPS = {null, "missile_r", "missile_l", "missile_both", "poison", "punch_r", "punch_l", "hammer", "slash", "barrage", "parry", "parry_open", "riposte", "stagger", "takeoff", "land", "salute", "fuse", "split"};
    static final int[] LASTS = {0, 18, 18, 18, 28, 15, 15, 24, 19, 60, 20, 10, 13, 40, 12, 14, 32, 28, 1000};
    public static final int DODGE_LEFT = 1, DODGE_RIGHT = 2, DODGE_UP = 3, DODGE_TICKS = 10;
    /** On which tick of each the blow lands (or the fist leaves, or the poison comes out). */
    static final int MISSILE_FIRE = 9, POISON_FIRE = 12, PUNCH_HIT = 6, HAMMER_HIT = 12, SLASH_HIT = 8, RIPOSTE_HIT = 6;
    static final int MISSILE_REST = 70, POISON_REST = 160, CLOUD_TICKS = 60, FIST_BACK = 50, BLOW_EVERY = 20;
    /** The barrage: a punch every other tick, twenty in all, the last of which hurls whoever it hits. */
    static final int BARRAGE_FROM = 12, BARRAGE_LAST = 50, BARRAGE_REST = 240;
    static final float BARRAGE_DAMAGE = 6;
    /** The guard: that many blows within that long make it cross its blades; how much of the parried blow goes back; how long the weapon is numbed. */
    static final int PARRY_BLOWS = 3, PARRY_WINDOW = 60, PARRY_UP = 3, PARRY_REST = 120, PARRY_NUMB = 30;
    static final float PARRY_RETURN = 0.5F, PARRY_MOST = 25;
    static final double REACH = 2, FLIGHT_SPEED = 0.55, CLOUD_RADIUS = 4, DODGE_CHANCE = 0.2;
    static final int DEATH = 52, SPLITTING = 20;
    static final DustParticleOptions TOXIC = new DustParticleOptions(new Vector3f(0.55F, 0.95F, 0.2F), 1.8F), VIOLET = new DustParticleOptions(new Vector3f(0.42F, 0.2F, 0.62F), 1.6F);
    static final ColorParticleOption CLOUD_EFFECT = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF87A363);
    private static final ModelPaths PATHS = new ModelPaths("megahorn");

    private final BodyPart[] parts = {new BodyPart(this, 0.8F, 0.6F), new BodyPart(this, 0.45F, 0.95F), new BodyPart(this, 1.3F, 0.9F), new BodyPart(this, 0.6F, 0.6F), new BodyPart(this, 0.6F, 0.6F)};
    private static final String[] PART_AT = {"cabeca", "espinho", "peito", "punho_d", "punho_e"};

    int dodgeTicks, dodgeCooldown, missileCooldown = 40, poisonCooldown = 60, barrageCooldown = 100, parryCooldown;
    private int actionTicks, blowRest, modeTicks, stuckTicks, cloudTicks, airborne, descending;
    private boolean leftNext, saluting;
    private final int[] fistBack = new int[2];
    private final List<Integer> blows = new ArrayList<>();
    private UUID opponent;
    /** Fused from Gigahorns: ticks left before it splits apart (0: a true Megahorn), and how many it splits into. */
    private int fusionTicks, fusedCount;
    private Vec3 dodgeVelocity = Vec3.ZERO, cloudCenter, cloudWay = Vec3.ZERO;

    public MegahornEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level); xpReward = 40; modeTicks = 120 + random.nextInt(120);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240).add(Attributes.ATTACK_DAMAGE, 50).add(Attributes.ARMOR, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, BossTargeting.TRACKING_RANGE)
                .add(Attributes.FLYING_SPEED, FLIGHT_SPEED).add(Attributes.STEP_HEIGHT, 1.5).add(Attributes.ENTITY_INTERACTION_RANGE, REACH);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(FLYING, false).define(SENTRY, false).define(ACTION, NONE).define(DODGE, 0).define(MISSING, 0);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> !isFlying() && action() == NONE && dodgeKind() == 0 && !guarding) {
            @Override protected void checkAndPerformAttack(LivingEntity target) { if (blowRest == 0 && withinReach(target)) strike(target); }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    public boolean isFlying() { return entityData.get(FLYING); }
    public boolean onSentry() { return entityData.get(SENTRY); }
    public int action() { return entityData.get(ACTION); }
    public int dodgeKind() { return entityData.get(DODGE); }
    public boolean isDodging() { return dodgeTicks > 0; }
    /** Whether that fist (0: the right one, 1: the left one) is on its arm. */
    public boolean hasFist(int side) { return (entityData.get(MISSING) & 1 << side) == 0; }
    boolean bothFists() { return entityData.get(MISSING) == 0; }
    void act(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    boolean withinReach(LivingEntity target) { return getBoundingBox().inflate(REACH).intersects(target.getBoundingBox()); }
    /** Whether this creature may be hit by its skills: never its own side (its master King Lurker and his other servants). */
    boolean foe(LivingEntity victim) { return BossTargeting.validVictim(this, victim) && !DryoskelRules.allied(this, victim); }

    // --- Positions in the world ---
    /** Where that point of its model is now: right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int a = action();
        if (a != NONE && !(isFlying() && a < BARRAGE)) return PATHS.at(CLIPS[a], name, level().isClientSide ? actionFor(0) : actionTicks);
        if (isFlying()) return PATHS.at(airPace > 0.5F ? "fly" : "hover", name, tickCount);
        return PATHS.at(isAggressive() ? "ready" : "idle", name, tickCount);
    }
    Vec3 onWorld(String name) { Vec3 at = point(name); return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    /** Where it is on that tick of that animation. */
    private Vec3 onWorld(String clip, String name, int tick) { Vec3 at = PATHS.at(clip, name, tick); return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z)); }
    private void placeParts() {
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, i == 1 ? at.y - 0.1 : at.y - parts[i].getBbHeight() / 2, at.z); }
    }
    private double gap(LivingEntity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - (other.getBbWidth() + getBbWidth()) / 2; }
    private float yawTo(Vec3 at) { return (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90; }
    private void face(float yaw, float step) { setYRot(Mth.approachDegrees(getYRot(), yaw, step)); setYBodyRot(getYRot()); setYHeadRot(getYRot()); }
    /** Nothing solid between its chest and them. */
    private boolean clear(LivingEntity victim) {
        Vec3 from = position().add(0, getBbHeight() * 0.7, 0);
        for (double up : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return true;
        return false;
    }
    /** Every foe that far from its body at most and that far from straight ahead at most, the nearest first. */
    private List<LivingEntity> ahead(double reach, double angle) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach + 0.5, 1.2, reach + 0.5), v -> v != this && v.isAlive() && foe(v) && gap(v) <= reach
                && (gap(v) < 0 || Mth.degreesDifferenceAbs(yawTo(v.position()), yBodyRot) <= angle) && clear(v)).stream().sorted(Comparator.comparingDouble(this::gap)).toList();
    }
    /** Its prey if it is among them, or else the nearest. */
    @Nullable private LivingEntity pick(List<LivingEntity> victims) { LivingEntity target = getTarget(); return victims.isEmpty() ? null : target != null && victims.contains(target) ? target : victims.getFirst(); }

    // --- Main loop ---
    @Override public void tick() {
        if (action() != NONE || dodgeTicks > 0) getNavigation().stop();
        super.tick();
        motion(); placeParts();
        if (level().isClientSide) { clientTick(); return; }
        if (!isAlive()) return;
        ServerLevel server = (ServerLevel) level();
        if (fusionTicks > 0) {
            if (--fusionTicks == 0) { GigahornEntity.split(server, this, fusedCount); discard(); return; }
            if (fusionTicks <= SPLITTING && action() != SPLIT) act(SPLIT);
        }
        if (dodgeCooldown > 0) dodgeCooldown--;
        if (missileCooldown > 0) missileCooldown--;
        if (poisonCooldown > 0) poisonCooldown--;
        if (barrageCooldown > 0) barrageCooldown--;
        if (parryCooldown > 0) parryCooldown--;
        if (blowRest > 0) blowRest--;
        for (int side = 0; side < 2; side++) if (fistBack[side] > 0 && --fistBack[side] == 0) { entityData.set(MISSING, entityData.get(MISSING) & ~(1 << side)); playSound(SoundEvents.TURTLE_EGG_CRACK, 1.2F, 0.6F); }
        tickDodge();
        tickCloud(server);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !foe(target))) { setTarget(null); target = null; }
        setAggressive(target != null);
        boolean posted = tickGuard(server, target);
        entityData.set(SENTRY, posted && !incoming && target == null && !isFlying());
        if (!isFlying() && !isNoAi() && !isInWater()) {
            if (!onGround()) airborne++;
            else { if (airborne > 14 && action() == NONE) touchDown(server); airborne = 0; }
        }
        if (action() != NONE) { during(server, target); return; }
        if (posted) {   // from its post it only throws its fists
            if (!incoming && target != null && !isNoAi() && missileCooldown == 0 && bothFists() && tickCount % 10 == 0 && distanceTo(target) <= 32 && hasLineOfSight(target) && random.nextFloat() < 0.4F) begin(random.nextBoolean() ? MISSILE_RIGHT : MISSILE_LEFT);
            return;
        }
        tickMode(target);
        if (action() != NONE) return;
        if (isFlying()) fly(target);
        if (target == null || isNoAi() || dodgeTicks > 0 || action() != NONE) return;
        if (!isFused()) breakthrough(server, target);
        if (tickCount % 10 != 0) return;
        double distance = distanceTo(target);
        if (poisonCooldown == 0 && distance <= CLOUD_RADIUS + 1 && random.nextFloat() < 0.5F) begin(POISON);
        else if (missileCooldown == 0 && bothFists() && distance >= 4 && distance <= 32 && hasLineOfSight(target) && random.nextFloat() < 0.4F)
            begin(random.nextFloat() < 0.4F ? MISSILE_BOTH : random.nextBoolean() ? MISSILE_RIGHT : MISSILE_LEFT);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();   // straight through the gap it is opening, not round the wall
        if (through > 0 && target != null && !isFlying() && action() == NONE && dodgeTicks == 0 && !withinReach(target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), getY(), target.getZ(), 1); }
    }

    // --- Its blows ---
    void begin(int skill) {
        act(skill);
        if (skill == POISON) poisonCooldown = POISON_REST; else if (skill <= MISSILE_BOTH) missileCooldown = MISSILE_REST; else blowRest = Math.max(BLOW_EVERY, LASTS[skill] + 2);
        if (!isFlying()) { getNavigation().stop(); setDeltaMovement(0, getDeltaMovement().y, 0); }
    }
    /** Chooses a blow for whoever is within its reach. */
    void strike(LivingEntity target) {
        boolean both = bothFists(); int crowd = ahead(REACH + 0.6, 90).size(); float luck = random.nextFloat();
        if (both && barrageCooldown == 0 && onGround() && !isFlying() && luck < 0.5F && mayBarrage(target)) begin(BARRAGE);
        else if (both && luck < (crowd > 1 ? 0.4F : 0.2F)) begin(HAMMER);
        else if (luck > (crowd > 1 ? 0.5F : 0.72F) || !hasFist(0) && !hasFist(1)) begin(SLASH);
        else { leftNext = hasFist(0) && (!hasFist(1) || !leftNext); begin(leftNext ? PUNCH_RIGHT : PUNCH_LEFT); }
    }
    /** One Megahorn at a time batters the same prey. */
    boolean mayBarrage(LivingEntity target) {
        return level().getEntitiesOfClass(MegahornEntity.class, target.getBoundingBox().inflate(24), other -> other != this && other.action() == BARRAGE && other.getTarget() == target).isEmpty();
    }
    private void during(ServerLevel server, LivingEntity target) {
        int a = action(), t = ++actionTicks; boolean air = isFlying();
        if (air) setDeltaMovement(getDeltaMovement().scale(0.6)); else if (dodgeTicks == 0) setDeltaMovement(0, getDeltaMovement().y, 0);
        if (air && tickCount % 20 == 0) buzz();
        switch (a) {
            case MISSILE_RIGHT, MISSILE_LEFT, MISSILE_BOTH -> {
                if (target != null) face(yawTo(target.position()), 40);
                for (int side = 0; side < 2; side++) if (t > 3 && t < MISSILE_FIRE && t % 2 == 0 && a != (side == 0 ? MISSILE_LEFT : MISSILE_RIGHT)) smoke(server, side, 1);
                if (t == MISSILE_FIRE && target != null) { if (a != MISSILE_LEFT) fire(server, true, target); if (a != MISSILE_RIGHT) fire(server, false, target); }
            }
            case POISON -> {
                if (target != null && t < POISON_FIRE) face(yawTo(target.position()), 20);
                if (t == 3) playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 1.6F, 0.45F);
                if (t == POISON_FIRE) poisonCloud(server);
                if (t >= POISON_FIRE && t <= POISON_FIRE + 9) blow(server);
            }
            case PUNCH_RIGHT, PUNCH_LEFT -> {
                swing(target, t, PUNCH_HIT);
                if (t == PUNCH_HIT - 1) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.1F, 0.6F);
                if (t == PUNCH_HIT) { LivingEntity victim = pick(ahead(REACH + 0.4, 45)); if (victim != null && hit(victim, 0.35, 0.1)) punched(server, a == PUNCH_RIGHT ? "punho_d" : "punho_e", victim, 1); }
            }
            case HAMMER -> {
                swing(target, t, HAMMER_HIT);
                if (t == HAMMER_HIT - 2) playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.45F);
                if (t == HAMMER_HIT) {
                    for (LivingEntity victim : ahead(REACH + 0.4, 70)) hit(victim, 0.2, 0.45);
                    Vec3 at = onWorld("hammer", "punho_d", HAMMER_HIT).add(onWorld("hammer", "punho_e", HAMMER_HIT)).scale(0.5); ground(server, new Vec3(at.x, getY(), at.z), 40, 0.7);
                    playSound(UCDM.MEGAHORN_PUNCH.get(), 1.8F, 0.7F); if (!air) playSound(SoundEvents.MACE_SMASH_GROUND, 1.2F, 0.8F);
                }
            }
            case SLASH, RIPOSTE -> {
                int when = a == SLASH ? SLASH_HIT : RIPOSTE_HIT; swing(target, t, when);
                if (t == when - 1) playSound(UCDM.MEGAHORN_SLASH.get(), 1.4F, a == SLASH ? 0.9F : 1.1F);
                if (t >= when - 1 && t <= when + 1) { Vec3 at = onWorld(CLIPS[a], "lamina_d", t); server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0); }
                if (t == when) for (LivingEntity victim : ahead(REACH + 0.4, a == SLASH ? 85 : 75)) hit(victim, 0.3, 0.1);
            }
            case BARRAGE -> barrage(server, target, t);
            case PARRY -> {
                if (t == 2) playSound(UCDM.MEGAHORN_CLANG.get(), 1.2F, 1.25F);
                if (t > 1 && server.getEntity(opponent) instanceof LivingEntity foe) face(yawTo(foe.position()), 5);
                if (t % 5 == 0) { Vec3 at = onWorld("lamina_d").add(onWorld("lamina_e")).scale(0.5); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.3, 0.3, 0.3, 0.02); }
            }
            case STAGGER -> { if (t == 12) { ground(server, position(), 14, 0.5); playSound(UCDM.MEGAHORN_STEP.get(), 1.4F, 0.7F); } if (t > 10 && t % 8 == 0) server.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2.2, getZ(), 4, 0.4, 0.2, 0.4, 0.05); }
            case TAKEOFF -> {
                if (t == 6) { ground(server, position(), 40, 0.9); playSound(UCDM.MEGAHORN_TAKEOFF.get(), 1.8F, 1); setFlying(true); setDeltaMovement(getDeltaMovement().x, 0.75, getDeltaMovement().z); }
                else if (t > 6) setDeltaMovement(getDeltaMovement().x, 0.42 * (LASTS[TAKEOFF] - t) / 6.0 + 0.08, getDeltaMovement().z);
            }
            case FUSE -> {   // the pieces lock into place, one after another
                if (t % 3 == 1 && t < 22) { playSound(UCDM.MEGAHORN_CRACK.get(), 1.2F, 0.7F + t * 0.02F); server.sendParticles(VIOLET, getX(), getY() + 0.5 + t * 0.09, getZ(), 14, 0.7, 0.4, 0.7, 0); }
                if (t == 21) { playSound(UCDM.MEGAHORN_AMBIENT.get(), 1.8F, 0.9F); server.sendParticles(VIOLET, getX(), getY() + 1.6, getZ(), 50, 1, 1.2, 1, 0); }
            }
            case SPLIT -> {
                if (t % 4 == 1) playSound(UCDM.MEGAHORN_CRACK.get(), 1.3F, 0.7F + t * 0.03F);
                server.sendParticles(VIOLET, getX(), getY() + 1.6, getZ(), 2 + t / 2, 0.5, 0.8, 0.5, 0);
            }
            case SALUTE -> { if (t == 8) playSound(UCDM.MEGAHORN_CLANG.get(), 1, 0.7F); }
            default -> { }
        }
        if (action() != a || t < LASTS[a]) return;
        if (a == BARRAGE) barrageCooldown = BARRAGE_REST;
        if (a == PARRY) { parryCooldown = PARRY_REST; act(PARRY_OPEN); return; }   // nobody struck it: it lowers its arms and is open for half a second
        if (a == LAND && saluting) { saluting = false; act(SALUTE); return; }
        act(NONE);
    }
    /** Turning to its prey until just before the blow lands, and a step into it. */
    private void swing(LivingEntity target, int t, int when) {
        if (target == null) return;
        if (t < when - 1) face(yawTo(target.position()), 18);
        double far = gap(target) - 0.9;
        if (t >= when - 4 && t <= when && far > 0) { Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(Math.min(0.32, far * 0.5)); setDeltaMovement(way.x, isFlying() ? Mth.clamp(target.getY(0.4) - getY(0.4), -0.3, 0.3) : getDeltaMovement().y, way.z); }
    }
    /** A full blow, that shoves them that much away and that much up. */
    private boolean hit(LivingEntity victim, double push, double up) {
        if (!victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) return false;
        Vec3 way = victim.position().subtract(position()).multiply(1, 0, 1).normalize(); victim.push(way.x * push, up, way.z * push); victim.hurtMarked = true;
        return true;
    }
    /** For whatever makes a mob strike at once, without a blow of its own. */
    @Override public boolean doHurtTarget(Entity target) { return target instanceof LivingEntity victim && foe(victim) && hit(victim, 0.2, 0); }
    private void punched(ServerLevel server, String fist, LivingEntity victim, float volume) {
        Vec3 at = onWorld(fist); at = new Vec3(at.x, Mth.clamp(at.y, victim.getY(), victim.getY(0.9)), at.z);
        server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, volume >= 1 ? 8 : 4, 0.2, 0.2, 0.2, 0.25); if (volume >= 1) server.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.03);
        playSound(UCDM.MEGAHORN_PUNCH.get(), 1.5F * volume, 0.9F + random.nextFloat() * 0.2F);
    }
    private void ground(ServerLevel server, Vec3 at, int count, double wide) {
        BlockState state = server.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
        if (!state.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + 0.1, at.z, count, wide, 0.1, wide, 0.15);
        server.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.15, at.z, count / 5, wide * 0.7, 0.05, wide * 0.7, 0.05);
    }
    private void smoke(ServerLevel server, int side, int count) { Vec3 at = onWorld(side == 0 ? "punho_d" : "punho_e"); server.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, count, 0.1, 0.1, 0.1, 0.02); server.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, count, 0.08, 0.08, 0.08, 0.01); }

    /** Its feet dug in and both fists smoking for half a second; then a punch every other tick, whatever they have just suffered, as it pushes slowly on. It hardly turns: step aside. */
    private void barrage(ServerLevel server, LivingEntity target, int t) {
        if (target != null) face(yawTo(target.position()), t < BARRAGE_FROM ? 8 : t < BARRAGE_LAST ? 1.6F : 0);
        if (t == 1) { playSound(SoundEvents.BLAZE_BURN, 1.6F, 0.6F); playSound(UCDM.MEGAHORN_AMBIENT.get(), 1.4F, 1.2F); }
        if (t < BARRAGE_FROM) { smoke(server, 0, 1); smoke(server, 1, 1); return; }
        if (t > BARRAGE_LAST) return;
        Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(0.075); setDeltaMovement(way.x, getDeltaMovement().y, way.z);
        if (t % 2 != 0) return;
        boolean last = t == BARRAGE_LAST, right = last || (t - BARRAGE_FROM) / 2 % 2 == 1; String fist = right ? "punho_d" : "punho_e";
        playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1.2F, last ? 0.5F : 0.7F + random.nextFloat() * 0.3F);
        LivingEntity victim = pick(ahead(REACH + 0.2, 30)); if (victim == null) return;
        Vec3 was = victim.getDeltaMovement(); boolean marked = victim.hurtMarked;
        victim.invulnerableTime = 0;
        if (!victim.hurt(damageSources().mobAttack(this), BARRAGE_DAMAGE)) return;
        punched(server, fist, victim, last ? 1.2F : 0.7F);
        if (last) { Vec3 away = Vec3.directionFromRotation(0, getYRot()); victim.setDeltaMovement(away.x * 1.7, 0.6, away.z * 1.7); victim.hurtMarked = true; playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.8F, 0.6F); }
        else { victim.setDeltaMovement(was); victim.hurtMarked = marked; }   // battered, not thrown: whoever wants out walks out
    }

    // --- Its fists as missiles ---
    /** Fist Missile: the fist detaches on a jet of flame and flies at the prey, bursting on contact. A new one grows on the stump. */
    MegahornMissileEntity fire(ServerLevel server, boolean right, LivingEntity target) {
        int side = right ? 0 : 1; Vec3 from = onWorld(right ? "missile_r" : "missile_l", right ? "punho_d" : "punho_e", MISSILE_FIRE), aim = target.position().add(0, target.getBbHeight() * 0.5, 0);
        MegahornMissileEntity missile = new MegahornMissileEntity(UCDM.MEGAHORN_MISSILE.get(), server);
        missile.setOwner(this); missile.setRight(right);
        missile.moveTo(from.x, from.y, from.z, getYRot(), 0);
        missile.launch(aim.subtract(from), target);
        server.addFreshEntity(missile);
        entityData.set(MISSING, entityData.get(MISSING) | 1 << side); fistBack[side] = FIST_BACK;
        playSound(UCDM.MEGAHORN_MISSILE_LAUNCH.get(), 1.8F, 0.9F + random.nextFloat() * 0.2F);
        server.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 12, 0.1, 0.1, 0.1, 0.06);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 6, 0.1, 0.1, 0.1, 0.02);
        return missile;
    }

    // --- Its poison ---
    /** Poison Cloud: blown out of the spike at the foot of its horn, it rolls ahead as it spreads, and lingers for 3 s poisoning every foe within 4 blocks of its middle. */
    void poisonCloud(ServerLevel server) {
        cloudCenter = onWorld("poison", "espinho", POISON_FIRE); cloudWay = Vec3.directionFromRotation(0, yBodyRot).scale(0.26).add(0, -(cloudCenter.y - getY() - 1.2) / 10, 0); cloudTicks = CLOUD_TICKS;
        playSound(UCDM.MEGAHORN_SPRAY.get(), 1.8F, 1);
    }
    /** The jet of it, for as long as it blows. */
    private void blow(ServerLevel server) {
        Vec3 tip = onWorld("espinho"), ahead = Vec3.directionFromRotation(0, yBodyRot);
        for (int i = 0; i < 7; i++) {
            Vec3 v = ahead.scale(0.3 + random.nextDouble() * 0.35).add(random.nextGaussian() * 0.07, -0.1 + random.nextGaussian() * 0.06, random.nextGaussian() * 0.07);
            server.sendParticles(TOXIC, tip.x, tip.y, tip.z, 0, v.x, v.y, v.z, 1);
        }
    }
    double cloudRadius() { return Math.min(CLOUD_RADIUS, 0.6 + (CLOUD_TICKS - cloudTicks) * 0.25); }
    @Nullable Vec3 cloudCenter() { return cloudTicks > 0 ? cloudCenter : null; }
    public boolean cloudActive() { return cloudTicks > 0; }
    private void tickCloud(ServerLevel server) {
        if (cloudTicks <= 0 || cloudCenter == null) return;
        int age = CLOUD_TICKS - --cloudTicks; double wide = cloudRadius();
        if (age <= 10) { Vec3 next = cloudCenter.add(cloudWay); if (server.clip(new ClipContext(cloudCenter, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) cloudCenter = next; }
        if (cloudTicks % 2 == 0) for (int i = 0; i < 3 + wide * 2; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * wide;
            server.sendParticles(i % 3 == 0 ? CLOUD_EFFECT : TOXIC, cloudCenter.x + Math.cos(a) * r, cloudCenter.y - 0.8 + random.nextDouble() * 1.6, cloudCenter.z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0);
        }
        if (cloudTicks % 5 == 0) for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(cloudCenter, cloudCenter).inflate(wide),
                e -> e != this && e.isAlive() && foe(e) && e.distanceToSqr(cloudCenter) <= wide * wide + e.getBbHeight())) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this);
        if (cloudTicks == 0) cloudCenter = null;
    }

    // --- Its guard ---
    /** Struck again and again, it crosses its blades: on its feet, facing whoever strikes it, with both fists and nothing else in hand. */
    private void struck(LivingEntity attacker) {
        blows.add(tickCount); blows.removeIf(when -> tickCount - when > PARRY_WINDOW);
        if (blows.size() < PARRY_BLOWS || parryCooldown > 0 || action() != NONE || dodgeTicks > 0 || isFlying() || !onGround() || isNoAi() || guarding || !bothFists() || !facing(attacker, 75)) return;
        guardAgainst(attacker);
    }
    void guardAgainst(LivingEntity attacker) { blows.clear(); opponent = attacker.getUUID(); act(PARRY); getNavigation().stop(); }
    private boolean facing(Entity other, double angle) { return Mth.degreesDifferenceAbs(yawTo(other.position()), yBodyRot) <= angle; }
    /** The blow stops on its blades: half of it goes back, the weapon that dealt it is numbed and the blade answers. */
    private void parry(ServerLevel server, LivingEntity attacker, float damage) {
        Vec3 at = onWorld("lamina_d").add(onWorld("lamina_e")).scale(0.5), away = attacker.position().subtract(position()).multiply(1, 0, 1).normalize();
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.6); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.3, 0.2, 0.5);
        playSound(UCDM.MEGAHORN_CLANG.get(), 2, 0.95F + random.nextFloat() * 0.1F);
        attacker.hurt(damageSources().thorns(this), Math.min(PARRY_MOST, damage * PARRY_RETURN));
        attacker.setDeltaMovement(attacker.getDeltaMovement().add(away.x * 0.75, 0.25, away.z * 0.75)); attacker.hurtMarked = true;
        if (attacker instanceof Player player) MegahornRules.numb(player, PARRY_NUMB);
        parryCooldown = PARRY_REST; begin(RIPOSTE);
    }

    // --- Walking and flying ---
    /**
     * It takes to the air every so often, and always when its prey is out of reach on foot (high above, or stuck behind
     * a path it cannot find); it lands again after a while.
     */
    private void tickMode(LivingEntity target) {
        if (isNoAi() || dodgeTicks > 0) return;
        boolean unreachable = target != null && (target.getY() - getY() > 3 || !onGround() && !isFlying() && fallDistance > 3);
        if (!isFlying() && target != null && getNavigation().isDone() && !withinReach(target)) stuckTicks++; else stuckTicks = 0;
        if (--modeTicks <= 0 || !isFlying() && (unreachable || stuckTicks > 40)) {
            if (isFlying() && !unreachable) land(); else if (!isFlying()) takeOff();
            modeTicks = isFlying() ? 160 + random.nextInt(160) : 140 + random.nextInt(140);
            stuckTicks = 0;
        }
        if (unreachable) descending = 0;
    }
    /** From the ground it crouches first; falling, it just opens its wings. */
    void takeOff() { if (onGround()) act(TAKEOFF); else setFlying(true); }
    /** Down from the air, feet first. */
    void land() { if (isFlying()) descending = 80; }
    private void touchDown(ServerLevel server) {
        ground(server, position(), 34, 0.8); playSound(UCDM.MEGAHORN_LAND.get(), 1.8F, 1); descending = 0; airborne = 0;
        act(LAND);
    }
    void setFlying(boolean flying) {
        if (flying == isFlying()) return;
        entityData.set(FLYING, flying); setNoGravity(flying); fallDistance = 0; descending = 0; airborne = 0;
        if (flying) { buzz(); getNavigation().stop(); }
    }
    private void buzz() { playSound(UCDM.MEGAHORN_BUZZ.get(), 1.2F, 0.95F + random.nextFloat() * 0.1F); }
    /** Flight: straight at its prey, faster than it walks, hovering a little above it and striking when close. */
    private void fly(LivingEntity target) {
        if (tickCount % 20 == 0) buzz();
        if (descending > 0 && dodgeTicks == 0) {
            if (onGround() || isInWater()) { setFlying(false); if (!isInWater()) touchDown((ServerLevel) level()); return; }
            if (--descending > 0) {
                Vec3 toward = target == null ? Vec3.ZERO : target.position().subtract(position()).multiply(1, 0, 1); toward = toward.length() < 1.5 ? Vec3.ZERO : toward.normalize().scale(0.3);
                if (target != null) face(yawTo(target.position()), 15);
                setDeltaMovement(getDeltaMovement().scale(0.75).add(toward.x * 0.25, -0.13, toward.z * 0.25)); return;
            }
        }
        Vec3 goal = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : position().add(0, Math.sin(tickCount * 0.05) * 0.3, 0);
        if (target != null && !withinReach(target)) goal = goal.add(0, 0.6, 0);
        Vec3 toward = goal.subtract(position().add(0, getBbHeight() * 0.5, 0));
        double speed = target == null ? 0.08 : FLIGHT_SPEED;
        Vec3 wanted = toward.lengthSqr() > 0.25 ? toward.normalize().scale(Math.min(speed, toward.length() * 0.4)) : Vec3.ZERO;
        if (target != null && gap(target) < 0.5) wanted = new Vec3(0, wanted.y, 0);
        if (dodgeTicks == 0) setDeltaMovement(getDeltaMovement().scale(0.7).add(wanted.scale(0.3)));
        if (target == null) return;
        face(yawTo(target.position()), 20);
        if (withinReach(target) && blowRest == 0 && dodgeTicks == 0) strike(target);
    }

    // --- Guarding the king ---
    /** How far from him their posts are, and how close to him a foe has to come for them to leave their posts. */
    static final double POST = 9.5, ALARM = 17;
    private UUID king;
    private int post, posts, incomingTicks, kingless;
    private boolean incoming, guarding;
    /** Flies in with the others and stands guard around him, {@code post} of {@code posts}. */
    void guard(KingLurkerEntity king, int post, int posts) { this.king = king.getUUID(); this.post = post; this.posts = posts; incoming = guarding = true; setFlying(true); setDeltaMovement(Vec3.ZERO); }
    boolean arriving() { return incoming; }
    /** Whether it is keeping to its post (or flying to it), so nothing but a foe near the king may draw it away. */
    public boolean onGuard() { return guarding; }
    @Nullable UUID king() { return king; }
    /** Returns whether it keeps to its post this tick; it fights as usual once a foe is near the king or has struck it. */
    private boolean tickGuard(ServerLevel server, LivingEntity target) {
        guarding = false;
        if (king == null || isNoAi()) return false;
        if (!(server.getEntity(king) instanceof KingLurkerEntity lord)) {   // he may only not have come back with the world yet
            if (++kingless < 100) return guarding = target == null;
            king = null; incoming = false; noPhysics = false; return false;
        }
        kingless = 0;
        if (!lord.isAlive()) { king = null; incoming = false; noPhysics = false; return false; }
        double angle = Math.PI * 2 * post / Math.max(1, posts);
        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle)), at = lord.position().add(out.scale(POST));
        if (incoming) {
            guarding = true; noPhysics = true;
            Vec3 way = at.add(0, 0.4, 0).subtract(position()); double far = way.length(), flat = way.horizontalDistance();
            if (flat > 9) way = way.add(0, 5.5, 0);   // it keeps its height until it is over him, and only then comes down
            if (tickCount % 20 == 0) playSound(UCDM.MEGAHORN_BUZZ.get(), 2, 0.95F);
            setDeltaMovement(getDeltaMovement().scale(0.6).add(way.normalize().scale(Math.min(0.75, 0.12 + far * 0.1) * 0.4)));
            face(yawTo(position().add(way)), 25);
            if (far < 1.2 || ++incomingTicks > 100) { incoming = false; noPhysics = false; setPos(BossMovement.beside(server, this, position())); setFlying(false); setDeltaMovement(Vec3.ZERO); saluting = true; touchDown(server); }
            return true;
        }
        if (target != null && (target.distanceToSqr(lord) < ALARM * ALARM || getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 100) || distanceToSqr(lord) > 48 * 48) return false;
        guarding = true;
        if (isFlying() && onGround()) { setFlying(false); touchDown(server); }
        Vec3 way = at.subtract(position()); double far = way.horizontalDistance();
        if (action() != NONE) return true;
        if (far > 2) {
            if (isFlying()) { setDeltaMovement(getDeltaMovement().scale(0.7).add(way.normalize().scale(FLIGHT_SPEED * 0.3))); face(yawTo(at), 20); }
            else { if (tickCount % 10 == 0 && !getNavigation().moveTo(at.x, at.y, at.z, far > 7 ? 1 : 0.5) || Math.abs(way.y) > 4) takeOff(); }   // the last steps at a walk
        } else {
            getNavigation().stop(); face(target != null ? yawTo(target.position()) : yawTo(position().add(out)), 12);
            if (isFlying()) setDeltaMovement(0, -0.3, 0);
        }
        return true;
    }

    // --- Its dodge ---
    /** To one side or straight up, wherever there is room, on a beat of its wings; returns whether it did. */
    boolean dodge() {
        int a = action();
        if (level().isClientSide || dodgeCooldown > 0 || dodgeTicks > 0 || !isAlive() || a != NONE && !(a >= PUNCH_RIGHT && a <= SLASH)) return false;
        Vec3 left = Vec3.directionFromRotation(0, yBodyRot - 90);
        List<Integer> options = new ArrayList<>(List.of(DODGE_LEFT, DODGE_RIGHT, DODGE_UP));
        java.util.Collections.shuffle(options, new java.util.Random(random.nextLong()));
        for (int kind : options) {
            Vec3 direction = kind == DODGE_LEFT ? left : kind == DODGE_RIGHT ? left.scale(-1) : new Vec3(0, 1, 0);
            if (!level().noCollision(this, getBoundingBox().expandTowards(direction.scale(2)).deflate(0.01))) continue;
            if (a != NONE) act(NONE);   // it gives up the blow it was dealing
            entityData.set(DODGE, kind); dodgeTicks = DODGE_TICKS; dodgeCooldown = DODGE_TICKS + 4;
            dodgeVelocity = kind == DODGE_UP ? new Vec3(0, 0.75, 0) : direction.scale(0.6);
            if (kind == DODGE_UP) setNoGravity(true);
            playSound(UCDM.MEGAHORN_BUZZ.get(), 1.4F, 1.3F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.6, getZ(), 8, 0.4, 0.3, 0.4, 0.05);
            return true;
        }
        return false;
    }
    private void tickDodge() {
        if (dodgeTicks <= 0) return;
        double fade = dodgeTicks / (double) DODGE_TICKS;
        if (dodgeKind() == DODGE_UP) setDeltaMovement(getDeltaMovement().x * 0.6, dodgeVelocity.y * fade, getDeltaMovement().z * 0.6);
        else setDeltaMovement(dodgeVelocity.x * (0.4 + fade), getDeltaMovement().y, dodgeVelocity.z * (0.4 + fade));
        hurtMarked = true;
        if (--dodgeTicks == 0) { if (dodgeKind() == DODGE_UP && !isFlying()) setNoGravity(false); entityData.set(DODGE, 0); fallDistance = 0; }
    }

    // --- Breaking through to the target ---
    /** A quick punch with one fist, then with the other, without breaking its stride (or its flight): what stands in the way gives as the fist goes through it. */
    static final byte CLEAR_EVENT = 91;
    static final int CLEAR_AT = 4, CLEAR_EVERY = 7, THROUGH = 14;
    private int clearing, through;
    private boolean clearLeft;
    private long nextBreak;
    private void breakthrough(ServerLevel server, LivingEntity target) {
        if (through > 0) through--;
        if (clearing > 0) { if (--clearing == 0) clear(server, target); return; }
        if (withinReach(target) || server.getGameTime() < nextBreak) return;
        Vec3 direction = wayThrough(target); if (direction == null) return;
        if (server.noCollision(this, getBoundingBox().expandTowards(direction.scale(2)).deflate(0.00001))) return;   // nothing in the way yet
        nextBreak = server.getGameTime() + CLEAR_EVERY; clearing = CLEAR_AT;
        level().broadcastEntityEvent(this, (byte) (CLEAR_EVENT + (clearLeft ? 1 : 0))); clearLeft = !clearLeft; playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.55F);
    }
    /** On foot it cuts a level tunnel toward its prey; in flight it bores straight at it, up or down. */
    @Nullable private Vec3 wayThrough(LivingEntity target) {
        Vec3 direction = target.position().add(0, target.getBbHeight() / 2, 0).subtract(position().add(0, getBbHeight() / 2, 0));
        if (!isFlying()) direction = direction.multiply(1, 0, 1);
        return direction.lengthSqr() < 0.01 ? null : direction.normalize();
    }
    private void clear(ServerLevel server, LivingEntity target) {
        Vec3 direction = wayThrough(target); if (direction == null) return;
        AABB cut = getBoundingBox().expandTowards(direction.scale(1.8)).inflate(0.25, 0, 0.25);
        int floor = (int) Math.ceil(Math.min(getY(), target.getY()) - 0.00001) - (isFlying() && target.getY() < getY() ? 1 : 0), broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY, cut.maxZ))) {
            if (broken >= 48) break;
            if (pos.getY() < floor || !server.hasChunkAt(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (ElectroniteEntity.breakable(server, pos, state) && server.getBlockEntity(pos) == null && server.destroyBlock(pos, true, this)) broken++;
        }
        if (broken > 0) { through = THROUGH; playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.1F, 0.6F); playSound(UCDM.MEGAHORN_PUNCH.get(), 1, 0.8F); }
    }

    // --- Damage, passives and sounds ---
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        Entity attacker = source.getEntity();
        if (attacker == this || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)) return false;   // its own missiles' blasts too
        if (!(level() instanceof ServerLevel server) || !isAlive()) return super.hurt(source, damage);
        LivingEntity striker = attacker instanceof LivingEntity living && source.getDirectEntity() == attacker && !source.is(DamageTypes.THORNS) && !source.is(DamageTypeTags.IS_EXPLOSION) ? living : null;
        if (striker != null && action() == PARRY && actionTicks >= PARRY_UP && facing(striker, 70)) {
            if (!striker.getMainHandItem().canDisableShield(new ItemStack(Items.SHIELD), this, striker)) { parry(server, striker, damage); return false; }
            parryCooldown = PARRY_REST; act(STAGGER);   // an axe breaks its guard
            playSound(SoundEvents.SHIELD_BREAK, 1.8F, 0.7F); Vec3 at = onWorld("parry", "lamina_d", 5); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.4);
        } else if (attacker != null && random.nextDouble() < DODGE_CHANCE && dodge()) return false;   // one attack in five misses, if it has where to go
        boolean hit = super.hurt(source, damage);
        if (hit && striker != null && isAlive()) struck(striker);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { if (!isFlying()) super.checkFallDamage(y, onGround, state, pos); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motion) { if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion); }
    /** A spider's hiss and a ravager's grunt, twisted together into something that is neither. */
    @Override protected SoundEvent getAmbientSound() { return UCDM.MEGAHORN_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.MEGAHORN_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.MEGAHORN_DEATH.get(); }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override protected float getSoundVolume() { return 1.4F; }
    /** Its steps are heard when its feet come down (see motion). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && isDeadOrDying()) { setFlying(false); setNoGravity(false); noPhysics = false; cloudTicks = 0; }
    }
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide) { if (deathTime == 24) level().playLocalSound(getX(), getY(), getZ(), UCDM.MEGAHORN_LAND.get(), SoundSource.HOSTILE, 1.4F, 0.7F, false); return; }
        if (deathTime == 24) ground((ServerLevel) level(), position().add(Vec3.directionFromRotation(0, yBodyRot).scale(-1)), 30, 0.8);
        if (deathTime < DEATH || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED);
    }

    /** Becomes a Megahorn fused from {@code count} Gigahorns, for {@code ticks}. */
    public void fuseFrom(int count, int ticks) { fusedCount = count; fusionTicks = ticks; }
    /** Its body comes together out of theirs. */
    void assemble() { act(FUSE); }
    public boolean isFused() { return fusionTicks > 0; }
    public int fusionTicks() { return fusionTicks; }
    public int fusedCount() { return fusedCount; }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putBoolean("Flying", isFlying());
        if (isFused()) { tag.putInt("UcdmFusionTicks", fusionTicks); tag.putInt("UcdmFusedCount", fusedCount); }
        if (king != null) { tag.putUUID("UcdmKing", king); tag.putInt("UcdmPost", post); tag.putInt("UcdmPosts", posts); tag.putBoolean("UcdmIncoming", incoming); }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); setNoGravity(false); setFlying(tag.getBoolean("Flying"));
        fusionTicks = tag.getInt("UcdmFusionTicks"); fusedCount = tag.getInt("UcdmFusedCount");
        if (tag.hasUUID("UcdmKing")) { king = tag.getUUID("UcdmKing"); post = tag.getInt("UcdmPost"); posts = tag.getInt("UcdmPosts"); incoming = guarding = tag.getBoolean("UcdmIncoming"); }
    }

    // --- How it moves, for its model ---
    private int shown, before, actionStarted, beforeStarted, dodgeShown, dodgeStarted = -100, hurtShown = -100, clearStarted = -100;
    private boolean clearedLeft;
    private float mix = 1, mixO = 1, air, airO, airPace, airPaceO, pace, paceO, gait, gaitO, stride, strideO, watch, watchO, alert, alertO, shell, shellO;
    private final float[] fist = {1, 1}, fistO = {1, 1};
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float airPace(float partial) { return Mth.lerp(partial, airPaceO, airPace); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    /** How many times it has gone through its steps: they follow the ground it covers. */
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float watch(float partial) { return Mth.lerp(partial, watchO, watch); }
    public float alert(float partial) { return Mth.lerp(partial, alertO, alert); }
    /** How open its wing cases are. */
    public float shell(float partial) { return Mth.lerp(partial, shellO, shell); }
    public float fist(int side, float partial) { return Mth.lerp(partial, fistO[side], fist[side]); }
    /** What it is doing and what it was doing, and how much of the first shows already. */
    public int shown() { return shown; }
    public int before() { return before; }
    public float mix(float partial) { return Mth.lerp(partial, mixO, mix); }
    public float actionFor(float partial) { return tickCount + partial - actionStarted; }
    public float beforeFor(float partial) { return tickCount + partial - beforeStarted; }
    public int dodgeShown() { return dodgeShown; }
    public float dodgeFor(float partial) { return tickCount + partial - dodgeStarted; }
    public float hurtFor(float partial) { return tickCount + partial - hurtShown; }
    public float clearFor(float partial) { return tickCount + partial - clearStarted; }
    public boolean clearedLeft() { return clearedLeft; }
    public static String clip(int action) { return CLIPS[action]; }

    @Override public void handleEntityEvent(byte event) {
        if (event == CLEAR_EVENT || event == CLEAR_EVENT + 1) { clearedLeft = event != CLEAR_EVENT; clearStarted = tickCount; } else super.handleEntityEvent(event);
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); if (tickCount - hurtShown > 8) hurtShown = tickCount; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key)) { before = shown; beforeStarted = actionStarted; shown = action(); actionStarted = tickCount; mix = mixO = shown == FUSE ? 1 : 0; }
        if (DODGE.equals(key) && dodgeKind() != 0) { dodgeShown = dodgeKind(); dodgeStarted = tickCount; }
    }
    private void motion() {
        airO = air; airPaceO = airPace; paceO = pace; gaitO = gait; strideO = stride; watchO = watch; alertO = alert; shellO = shell; mixO = mix;
        boolean flies = isFlying(); double flat = Math.hypot(getX() - xo, getZ() - zo); float moved = (float) flat + (flies ? 0 : Mth.degreesDifferenceAbs(yBodyRot, yBodyRotO) * 0.006F);
        if (moved > 3 || !flies && !onGround() && !isInWater()) moved = 0;
        mix = Math.min(1, mix + 0.25F); air = Mth.approach(air, flies ? 1 : 0, 0.2F); airPace = Mth.approach(airPace, flies && flat > 0.16 ? 1 : 0, 0.1F);
        pace = Mth.approach(pace, flies ? 0 : Math.min(1, moved / 0.03F), 0.2F); gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.13F : 0.17F) ? 1 : 0, 0.15F);
        float last = stride; if (!flies) stride += moved / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        watch = Mth.approach(watch, onSentry() ? 1 : 0, 0.1F); alert = Mth.approach(alert, isAggressive() ? 1 : 0, 0.12F);
        boolean open = flies && shown != LAND || dodgeFor(0) < DODGE_TICKS - 2 || shown == TAKEOFF && actionFor(0) >= 4; shell = Mth.approach(shell, open && isAlive() ? 1 : isDeadOrDying() && deathTime > 24 ? 0.28F : 0, open ? 0.34F : 0.2F);
        for (int side = 0; side < 2; side++) { fistO[side] = fist[side]; fist[side] = hasFist(side) ? Math.min(1, fist[side] + 0.14F) : 0; if (fist[side] == 0) fistO[side] = 0; }
        if (!level().isClientSide || isDeadOrDying() || flies || !onGround() || pace < 0.5F || (int) (last * 2) == (int) (stride * 2)) return;
        level().playLocalSound(getX(), getY(), getZ(), UCDM.MEGAHORN_STEP.get(), SoundSource.HOSTILE, 0.5F + 0.4F * gait, 0.95F + random.nextFloat() * 0.1F, false);
    }
    private void clientTick() {
        if (isDeadOrDying()) return;
        for (int side = 0; side < 2; side++) if (!hasFist(side) && tickCount % 2 == 0) {   // the stump goes on smoking until a new fist is there
            Vec3 at = onWorld(side == 0 ? "pulso_d" : "pulso_e"); level().addParticle(tickCount % 6 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0.03, 0);
        }
        if (shown == POISON && actionFor(0) > 2 && actionFor(0) < POISON_FIRE) { Vec3 tip = onWorld("espinho"); level().addParticle(TOXIC, tip.x, tip.y, tip.z, 0, 0.02, 0); }
    }
}
