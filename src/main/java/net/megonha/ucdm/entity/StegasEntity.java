package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Stegas: a plated dinosaur of the plains and meadows, twelve and a half blocks from snout to tail, out by day in herds with its
 * young, with the animations of its own model (Recursos/stegas). It is neutral: a stranger that comes near is warned (it turns its
 * side, lifts its tail and its plates redden), and attacked if it insists; whoever fed it hay is no stranger. Its whole body whirls
 * and its tail sweeps all that it touches, as it touches it (20 damage); from farther away it lowers its front, raises its tail over
 * its back and cracks it like a whip, and the four spikes fly off its tip (11 damage each, never hurting another Stegas) and grow
 * back. The adults stand between their young and any threat. Arrows and other projectiles glance off it; its head and its tail can
 * be hit too.
 */
public class StegasEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stegas_biomes"));
    /** From its body: within the first it warns a stranger; within the second it has insisted; within the third there is no more warning. */
    public static final double WARN_RANGE = 8, TOO_CLOSE = 5, IN_ITS_FACE = 2;
    public static final double GIVE_UP = 28, SPIKE_RANGE = 22, SWEEP_RANGE = 6.2;
    /** Ticks: how long it warns whoever is too close, and whoever just stays near, before it attacks. */
    public static final int PATIENCE = 25, LONG_PATIENCE = 160;
    public static final float SPIKE_DAMAGE = 11;
    public static final int SPIKES = 4;
    /** Ticks. The whip: the tail cracks and lets the spikes go, it is over, how long until the next one and up to how much longer. */
    public static final int THROW_RELEASE = 22, THROW_TICKS = 40, THROW_COOLDOWN = 34, THROW_LUCK = 30;
    /** Ticks. The sweep: the tail touches from when until when, and it is over. */
    public static final int SWEEP_FROM = 11, SWEEP_TO = 24, SWEEP_TICKS = 32;
    /** Ticks. The spikes: nothing is seen of the new ones until, and they are whole again. */
    public static final int REGROW = 12, REGROWN = 46;
    /** Ticks: its chest hits the ground, then all of it, its eyes shut, and it is gone. */
    public static final int CHEST_FALLS = 19, FALLS = 34, EYES_SHUT = 50, DEATH_TICKS = 90;
    /** How far from its young a threat worries it, and how far from its young it still looks after it. */
    public static final double THREAT_RANGE = 14, CARE_RANGE = 22;
    /** What it is doing: SWEEP turns to its left, SWEEP + 1 to its right. */
    public static final int NONE = 0, WARN = 1, SWEEP = 2, THROW = 4;
    private static final int[] LENGTHS = {0, Integer.MAX_VALUE, SWEEP_TICKS, SWEEP_TICKS, THROW_TICKS};
    private static final byte CALL_EVENT = 74, GRAZE_EVENT = 10;
    private static final ModelPaths PATHS = new ModelPaths("stegas");
    /** Its feet, and at which moment of a stride (0 to 1) each of them comes down, walking and running. */
    private static final String[] FEET = {"t_e", "f_e", "t_d", "f_d"};
    private static final float[] WALK_LANDS = {0, 0.25F, 0.5F, 0.75F}, RUN_LANDS = {0.96F, 0.5F, 0.46F, 0};
    /** What of its tail hurts, from the root to the tip, and how thick it is there. */
    private static final String[] TAIL = {"cauda1", "cauda2", "ponta", "ponta2"};
    private static final double[] THICK = {1, 0.95, 0.95, 1.05};
    private static final String[] SPIKE_AT = {"espeto1_d", "espeto1_e", "espeto2_d", "espeto2_e"};
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(StegasEntity.class, EntityDataSerializers.INT);
    /** How many times its spikes have left its tail: each time it changes they start to grow again. */
    private static final EntityDataAccessor<Integer> VOLLEYS = SynchedEntityData.defineId(StegasEntity.class, EntityDataSerializers.INT);

    private static final String[] PART_AT = {"cabeca", "pescoco", "cauda1", "cauda2", "ponta", "ponta2"};
    private final BodyPart[] parts = {new BodyPart(this, 1.3F, 1.2F), new BodyPart(this, 1.7F, 1.7F), new BodyPart(this, 1.9F, 1.6F), new BodyPart(this, 1.4F, 1.3F), new BodyPart(this, 1.2F, 1.2F), new BodyPart(this, 1.1F, 1.6F)};
    private final Set<UUID> trusted = new HashSet<>();
    private final Set<UUID> struck = new HashSet<>();
    private int actionTicks, throwCooldown = 30, sweepCooldown;
    private float lockedYaw;

    public StegasEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        xpReward = 15;
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 150).add(Attributes.ATTACK_DAMAGE, 20).add(Attributes.ARMOR, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(ACTION, NONE); builder.define(VOLLEYS, 0); }
    public int action() { return entityData.get(ACTION); }
    /** Ticks since it started what it is doing. */
    public int ticks() { return level().isClientSide ? tickCount - actionStarted : actionTicks; }
    /** In the middle of a blow: it neither walks nor turns. */
    private boolean striking() { return action() >= SWEEP; }
    /** Its young are half its size. */
    private float size() { return getScale() * getAgeScale(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FightGoal());
        goalSelector.addGoal(1, new HideGoal());
        goalSelector.addGoal(2, new WarnGoal());
        goalSelector.addGoal(3, new GuardGoal());
        goalSelector.addGoal(4, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(5, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(6, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(7, new EatBlockGoal(this));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheHerdGoal());
    }

    // --- friends and strangers ---
    /** A player who never fed it (not in creative mode), or a monster. */
    public boolean stranger(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof StegasEntity) && (entity instanceof Player player ? !player.isCreative() && !player.isSpectator() && !trusts(player) : entity instanceof Enemy);
    }
    private boolean within(LivingEntity entity, double range) { double reach = range + getBbWidth() / 2; return distanceToSqr(entity) < reach * reach; }
    /** A stranger within 5 blocks of its body. */
    public boolean tooClose(LivingEntity entity) { return !isBaby() && stranger(entity) && within(entity, TOO_CLOSE); }
    public boolean trusts(Player player) { return trusted.contains(player.getUUID()); }

    /** Fed hay, it remembers who fed it and lets them come close from then on (it still breeds as usual). */
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.HAY_BLOCK) && !level().isClientSide) {
            if (trusted.add(player.getUUID()) && level() instanceof ServerLevel server)
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.7), getZ(), 8, getBbWidth() * 0.4, 0.5, getBbWidth() * 0.4, 0);
            if (getTarget() == player) setTarget(null);
        }
        return super.mobInteract(player, hand);
    }

    /** Hurt, it turns on the attacker, and so does the rest of the herd (unless the attacker is a friend who fed them). */
    class DefendTheHerdGoal extends TargetGoal {
        private int lastHurt;
        DefendTheHerdGoal() { super(StegasEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (StegasEntity member : level().getEntitiesOfClass(StegasEntity.class, getBoundingBox().inflate(16), a -> a != StegasEntity.this && !a.isBaby() && a.getTarget() == null))
                member.setTarget(attacker);
            super.start();
        }
    }

    // --- the warning ---
    /** A stranger near: it turns its side to it, lifts its tail and reddens. It attacks if the stranger insists. */
    class WarnGoal extends Goal {
        private LivingEntity stranger; private int warned; private float side;
        WarnGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean minds(LivingEntity e) {
            if (!stranger(e) || !within(e, WARN_RANGE) || !getSensing().hasLineOfSight(e)) return false;
            StegasEntity young = young(); return young == null || flat(post(young, e)) < 6;   // first of all, between it and its young
        }
        @Override public boolean canUse() {
            if (isBaby() || isInLove() || getTarget() != null || action() != NONE || !onGround()) return false;
            stranger = nearest(level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WARN_RANGE), this::minds));
            return stranger != null;
        }
        @Override public boolean canContinueToUse() { return getTarget() == null && action() == WARN && stranger.isAlive() && minds(stranger); }
        @Override public void start() {
            warned = 0; halt(); float to = yaw(stranger.position().subtract(position()));
            side = Mth.degreesDifference(to, yBodyRot) >= 0 ? 90 : -90;
            act(WARN); playSound(UCDM.STEGAS_WARN.get(), 2.2F, getVoicePitch());
        }
        @Override public void stop() { if (action() == WARN) entityData.set(ACTION, NONE); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            halt(); getLookControl().setLookAt(stranger, 30, 30); lockedYaw = Mth.approachDegrees(lockedYaw, yaw(stranger.position().subtract(position())) + side, 7);
            if (++warned % 40 == 0) playSound(UCDM.STEGAS_RATTLE.get(), 1.8F, getVoicePitch());
            if (within(stranger, IN_ITS_FACE) || warned > PATIENCE && within(stranger, TOO_CLOSE) || warned > LONG_PATIENCE && stranger instanceof Player) setTarget(stranger);
        }
    }

    // --- the young ---
    /** The young one of the herd it looks after: the nearest. */
    @Nullable private StegasEntity young() { return nearest(level().getEntitiesOfClass(StegasEntity.class, getBoundingBox().inflate(CARE_RANGE), e -> e != this && e.isBaby() && e.isAlive())); }
    /** What threatens that young one: whoever the herd is fighting, or the nearest stranger. */
    @Nullable private LivingEntity threat(StegasEntity young) {
        LivingEntity threat = nearest(young, level().getEntitiesOfClass(LivingEntity.class, young.getBoundingBox().inflate(THREAT_RANGE), e -> stranger(e) && young.hasLineOfSight(e)));
        for (StegasEntity adult : level().getEntitiesOfClass(StegasEntity.class, young.getBoundingBox().inflate(CARE_RANGE), e -> !e.isBaby()))
            if (adult.getTarget() != null && adult.getTarget().isAlive() && (threat == null || young.distanceToSqr(adult.getTarget()) < young.distanceToSqr(threat))) threat = adult.getTarget();
        return threat;
    }
    /** Its place in front of that young one: the adults stand side by side between it and the threat. */
    private Vec3 post(StegasEntity young, LivingEntity threat) {
        List<StegasEntity> adults = new ArrayList<>(level().getEntitiesOfClass(StegasEntity.class, young.getBoundingBox().inflate(CARE_RANGE), e -> !e.isBaby() && e.isAlive())); adults.sort(Comparator.comparingInt(Entity::getId));
        Vec3 way = threat.position().subtract(young.position()).multiply(1, 0, 1); double far = way.length(); way = far < 0.1 ? BodyPart.offset(young.yBodyRot, 0, 0, 1) : way.scale(1 / far);
        double aside = (adults.indexOf(this) - (adults.size() - 1) / 2.0) * 4.4;
        return young.position().add(way.scale(Math.min(5, Math.max(3.2, far * 0.6)))).add(-way.z * aside, 0, way.x * aside);
    }
    private double flat(Vec3 at) { return at.subtract(position()).horizontalDistance(); }

    /** An adult puts itself between its young and what threatens it, and follows them as they move. */
    class GuardGoal extends Goal {
        private StegasEntity young; private LivingEntity threat;
        GuardGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean look() {
            if (isBaby() || getTarget() != null) return false;
            young = young(); threat = young == null ? null : threat(young); return threat != null;
        }
        @Override public boolean canUse() { return tickCount % 5 == getId() % 5 && look(); }
        @Override public boolean canContinueToUse() { return tickCount % 10 != 0 ? getTarget() == null && threat.isAlive() && young.isAlive() : look(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { getLookControl().setLookAt(threat, 30, 30); stand(young, threat); }
    }
    /** Goes to its place in front of the young one; once there it faces the threat. */
    private void stand(StegasEntity young, LivingEntity threat) {
        Vec3 post = post(young, threat);
        if (flat(post) > 1.6) { if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(post.x, post.y, post.z, 1.35); }
        else { halt(); face(threat.position().subtract(position()), 7); }
    }
    /** A young one runs behind the nearest adult. */
    class HideGoal extends Goal {
        private StegasEntity adult; private LivingEntity threat;
        HideGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        private boolean look() {
            if (!isBaby()) return false;
            threat = threat(StegasEntity.this); if (threat == null) return false;
            adult = nearest(level().getEntitiesOfClass(StegasEntity.class, getBoundingBox().inflate(CARE_RANGE), e -> !e.isBaby() && e.isAlive()));
            return adult != null;
        }
        @Override public boolean canUse() { return tickCount % 5 == getId() % 5 && look(); }
        @Override public boolean canContinueToUse() { return tickCount % 10 != 0 ? threat.isAlive() && adult.isAlive() : look(); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            Vec3 way = adult.position().subtract(threat.position()).multiply(1, 0, 1).normalize(), at = adult.position().add(way.scale(5));
            if (flat(at) > 2) getNavigation().moveTo(at.x, at.y, at.z, 1.5); else getNavigation().stop();
        }
    }
    @Nullable private <T extends LivingEntity> T nearest(List<T> list) { return nearest(this, list); }
    @Nullable private static <T extends LivingEntity> T nearest(LivingEntity to, List<T> list) { return list.stream().min(Comparator.comparingDouble(to::distanceToSqr)).orElse(null); }

    // --- the fight ---
    /** Sweeps with its tail what is within its reach, and throws its spikes at what is not. With young around it does not chase: it stays before them. */
    class FightGoal extends Goal {
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return !isBaby() && (striking() || getTarget() != null && getTarget().isAlive()); }
        @Override public void start() { setAggressive(getTarget() != null); if (action() == WARN) entityData.set(ACTION, NONE); }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (striking() || target == null || !target.isAlive()) { halt(); return; }
            setAggressive(true); getLookControl().setLookAt(target, 30, 30);
            boolean firm = onGround() || isInWater(), sees = getSensing().hasLineOfSight(target);
            if (firm && sweepCooldown == 0 && sweeps(target)) { act(local(target.position()).x > 0 ? SWEEP : SWEEP + 1); halt(); return; }
            boolean near = flat(target.position()) - target.getBbWidth() / 2 < SWEEP_RANGE * size();
            if (firm && sees && throwCooldown == 0 && distanceTo(target) <= SPIKE_RANGE && (!near || random.nextInt(12) == 0)) { act(THROW); halt(); return; }
            StegasEntity young = young();
            if (young != null) { stand(young, target); return; }
            if (near) { halt(); face(target.position().subtract(position()), 7); }
            else if (CloseIn.straight(StegasEntity.this, target)) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2); }
            else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(target, 1.2);
        }
    }
    private void halt() { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0); }
    private static float yaw(Vec3 to) { return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }
    private void face(Vec3 to, float most) { yBodyRot = Mth.approachDegrees(yBodyRot, yaw(to), most); setYRot(yBodyRot); lockedYaw = yBodyRot; }

    /** Starts sweeping, throwing or warning. */
    public void act(int action) {
        lockedYaw = yBodyRot; actionTicks = 0; struck.clear();
        if (action == THROW) playSound(UCDM.STEGAS_BRACE.get(), 2.2F, getVoicePitch());
        entityData.set(ACTION, action);
    }
    private void actionTick(ServerLevel server) {
        if (throwCooldown > 0) throwCooldown--;
        if (sweepCooldown > 0) sweepCooldown--;
        int action = action(); if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        if (action == THROW) {
            if (target != null && target.isAlive() && actionTicks < THROW_RELEASE) lockedYaw = Mth.approachDegrees(lockedYaw, yaw(target.position().subtract(position())), 9);
            if (actionTicks == THROW_RELEASE) fling(target);
        } else if (action >= SWEEP) {
            if (actionTicks == SWEEP_FROM) playSound(UCDM.STEGAS_WHOOSH.get(), 2.2F, getVoicePitch());
            if (actionTicks > SWEEP_FROM && actionTicks <= SWEEP_TO) sweep(server);
        }
        if (actionTicks < LENGTHS[action]) return;
        if (action == THROW) throwCooldown = THROW_COOLDOWN + random.nextInt(THROW_LUCK); else sweepCooldown = 5;
        entityData.set(ACTION, NONE);
    }

    // --- the tail ---
    /** Whether its tail would touch it as it whirls. */
    public boolean sweeps(LivingEntity target) {
        double size = size(); AABB box = target.getBoundingBox();
        return flat(target.position()) - target.getBbWidth() / 2 < SWEEP_RANGE * size && box.minY < getY() + 3 * size && box.maxY > getY() + 0.6 * size;
    }
    private static String sweeping(int action) { return action == SWEEP ? "sweep_e" : "sweep_d"; }
    /** What the tail goes over in this tick, from the root to the tip: whoever it touches is struck, once, and thrown the way it was going. */
    private void sweep(ServerLevel server) {
        String way = sweeping(action()); double size = size(); AABB around = getBoundingBox().inflate(7.5 * size, 1, 7.5 * size);
        List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, around, e -> e.isAlive() && !struck.contains(e.getUUID()) && !spared(e));
        for (int step = 1; step <= 5 && !near.isEmpty(); step++) for (int i = 0; i < TAIL.length; i++) {
            float t = actionTicks - 1 + step / 5F; Vec3 at = onWorld(PATHS.at(way, TAIL[i], t)), going = at.subtract(onWorld(PATHS.at(way, TAIL[i], t - 0.5F))); double reach = THICK[i] * size;
            near.removeIf(victim -> {
                if (victim.getBoundingBox().distanceToSqr(at) > reach * reach || Breath.walled(this, position().add(0, 2 * size, 0), victim)) return false;
                struck.add(victim.getUUID()); strike(server, victim, at, going); return true;
            });
        }
    }
    private void strike(ServerLevel server, LivingEntity victim, Vec3 at, Vec3 going) {
        victim.invulnerableTime = 0;
        if (!doHurtTarget(victim)) return;
        Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize().add(going.multiply(1, 0, 1).normalize().scale(1.4));
        victim.knockback(1.4, -away.x, -away.z); victim.hurtMarked = true;
        playSound(UCDM.STEGAS_SMACK.get(), 1.8F, getVoicePitch());
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0); server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.3);
    }
    /** Its own kind, and the friends who fed it, unless it is fighting them. */
    private boolean spared(LivingEntity e) { return e == this || e != getTarget() && (e instanceof StegasEntity || e instanceof Player p && trusts(p)) || e instanceof Player player && (player.isCreative() || player.isSpectator()); }

    // --- the spikes ---
    /** The four spikes leave its tail, each from its own place, at the target (or ahead), in a slight spread. */
    public List<StegasSpikeEntity> fling(@Nullable LivingEntity target) {
        List<StegasSpikeEntity> spikes = new ArrayList<>(); Vec3 middle = Vec3.ZERO;
        Vec3 to = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : position().add(BodyPart.offset(yBodyRot, 0, 0.5, 14));
        for (int i = 0; i < SPIKES; i++) {
            Vec3 from = onWorld(PATHS.at("throw", SPIKE_AT[i], THROW_RELEASE)); middle = middle.add(from.scale(1.0 / SPIKES));
            StegasSpikeEntity spike = new StegasSpikeEntity(MonsterUpdate8.STEGAS_SPIKE.get(), this, level());
            spike.setPos(from.x, from.y - spike.getBbHeight() / 2, from.z);
            Vec3 way = to.subtract(from); double flight = way.length() / 1.9;
            spike.shoot(way.x, way.y + 0.026 * flight * flight, way.z, 1.9F, 1 + i);
            level().addFreshEntity(spike);
            spikes.add(spike);
        }
        entityData.set(VOLLEYS, entityData.get(VOLLEYS) + 1);
        playSound(UCDM.STEGAS_WHIP.get(), 2.6F, getVoicePitch());
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CRIT, middle.x, middle.y, middle.z, 16, 0.6, 0.4, 0.6, 0.5);
        return spikes;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }
    /** Arrows, tridents and the like glance off its plates. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (!level().isClientSide) playSound(UCDM.STEGAS_GLANCE.get(), 1.2F, 1);
            return false;
        }
        return super.hurt(source, amount);
    }

    // --- every tick ---
    private Vec3 onWorld(Vec3 at) { return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z).scale(size())); }
    /** The other way round: where a point of the world is for its model. */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(position()).scale(1 / size());
        return new Vec3(to.dot(BodyPart.offset(yBodyRot, 1, 0, 0)), to.y, to.dot(BodyPart.offset(yBodyRot, 0, 0, 1)));
    }
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (level().isClientSide) { if (isAggressive() || action() != NONE) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 14); else super.clientTick(); }   // in a fight, just as the server turned it
                else if (action() != NONE) { yBodyRot = lockedYaw; setYRot(lockedYaw); }
                else super.clientTick();
            }
        };
    }
    @Override public void tick() {
        super.tick();
        walkTick();
        if (level() instanceof ServerLevel server) { if (isAlive()) actionTick(server); } else clientTick();
        for (int i = 0; i < parts.length; i++) { Vec3 at = point(PART_AT[i]); parts[i].place(at.x, at.y - parts[i].getBbHeight() / 2 / size(), at.z); }
    }
    /** Where that point of its model is now: to its right, up and ahead of its feet. */
    private Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        int action = action(), t = ticks();
        if (action == THROW) return PATHS.at("throw", name, t);
        if (action >= SWEEP) return PATHS.at(sweeping(action), name, t);
        if (action == WARN) return PATHS.at("warn", name, t);
        return swims() ? PATHS.at("swim", name, tickCount) : pace > 0.5F ? PATHS.at(gait > 0.5F ? "run" : "walk", name, stride * 20) : PATHS.at("idle", name, tickCount);
    }
    private boolean swims() { return !onGround() && getFluidHeight(FluidTags.WATER) > 0.4 * getBbHeight(); }
    /** How far along its stride it is, and how fast, as its feet have carried it. */
    private void walkTick() {
        strideO = stride; paceO = pace; gaitO = gait;
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size();
        if (moved > 3 / size() || isDeadOrDying()) moved = 0;
        pace = Mth.approach(pace, onGround() ? Math.min(1, moved / 0.04F) : pace > 0.05F ? pace - 0.04F : 0, 0.12F);
        gait = Mth.approach(gait, moved > (gait > 0.5F ? 0.11F : 0.14F) ? 1 : 0, 0.09F);
        boolean back = BodyPart.offset(yBodyRot, 0, 0, 1).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / Mth.lerp(gait, PATHS.stride("walk"), PATHS.stride("run"));
        if (!level().isClientSide || pace < 0.3F || !onGround() || isInWater()) return;
        float[] lands = gait > 0.5F ? RUN_LANDS : WALK_LANDS;
        for (int i = 0; i < FEET.length; i++) if (Mth.floor(strideO - lands[i]) != Mth.floor(stride - lands[i])) {
            Vec3 at = onWorld(PATHS.at(gait > 0.5F ? "run" : "walk", "pe_" + FEET[i], lands[i] * 20));
            level().playLocalSound(at.x, getY(), at.z, UCDM.STEGAS_STEP.get(), SoundSource.NEUTRAL, (gait > 0.5F ? 1.1F : 0.6F) * Math.min(1, size() * 1.2F), getVoicePitch(), false);
            dust(at, (int) (5 * size()) + 1, 0.4 * size());
        }
    }
    private void dust(Vec3 at, int bits, double wide) {
        BlockState ground = level().getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z)); if (ground.isAir()) return;
        for (int i = 0; i < bits; i++) { double a = random.nextDouble() * Mth.TWO_PI, x = Math.cos(a) * wide, z = Math.sin(a) * wide; level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + x, getY() + 0.1, at.z + z, x * 0.2, 0.1, z * 0.2); }
    }

    // --- client: what the renderer needs ---
    public int actionStarted = -100, hurtStarted = -100, callStarted = -100, grazeStarted = -100;
    private int shown, lostSpikes = -100, blink = 60;
    private float stride, strideO, pace, paceO, gait, gaitO, swim, swimO, air, airO, red, redO, warn, warnO;
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    /** 0 still, 1 moving; 0 walking, 1 running; 0 on its feet, 1 swimming, 1 falling. */
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    /** How vivid its plates are, and how much it is showing its side: 0 to 1. */
    public float red(float partial) { return Mth.lerp(partial, redO, red); }
    public float warn(float partial) { return Mth.lerp(partial, warnO, warn); }
    /** How much of its spikes there is, 0 to 1. */
    public float spikes(float partial) { float t = tickCount - lostSpikes + partial; return t < 0 ? 1 : Mth.clamp((t - REGROW) / (REGROWN - REGROW), 0, 1); }
    /** Whether it has its eyes shut. */
    public boolean blinks() { return isDeadOrDying() ? deathTime >= EYES_SHUT : blink < 4 || tickCount - hurtStarted < 4 && tickCount >= hurtStarted; }
    /** What it is doing, or was doing last. */
    public int shown() { return shown; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (ACTION.equals(key) && action() != NONE) { shown = action(); actionStarted = tickCount; }
        if (VOLLEYS.equals(key) && tickCount > 0) lostSpikes = tickCount;
    }
    @Override public void handleEntityEvent(byte id) { if (id == GRAZE_EVENT) grazeStarted = tickCount; else if (id == CALL_EVENT) callStarted = tickCount; else super.handleEntityEvent(id); }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 14) hurtStarted = tickCount; }
    private void clientTick() {
        swimO = swim; airO = air; redO = red; warnO = warn;
        if (--blink < 0) blink = random.nextInt(6) == 0 ? 9 : 50 + random.nextInt(110);
        int action = action(); boolean water = swims(), up = !onGround() && !water && !isDeadOrDying();
        swim = Mth.approach(swim, water ? 1 : 0, 0.07F);
        air = Mth.approach(air, up && getY() - yo < -0.2 * size() ? 1 : up && air > 0 ? air : 0, up ? 0.1F : 0.3F);
        warn = Mth.approach(warn, action == WARN ? 1 : 0, action >= SWEEP ? 0.25F : 0.1F);
        red = Mth.approach(red, isDeadOrDying() ? 0 : action == WARN ? 1 : action != NONE ? 0.85F : isAggressive() ? 0.5F : 0, 0.07F);
        if (action >= SWEEP && action < THROW && ticks() > 9 && ticks() < 24 && onGround()) for (String foot : FEET) if (random.nextInt(3) == 0) { Vec3 at = onWorld(new Vec3(random.nextGaussian(), 0, random.nextGaussian() * 1.4)); dust(at, 2, 0.5 * size()); }
    }

    /** Its front gives way, then its rump, and its neck and its tail lie down last. */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide && (deathTime == CHEST_FALLS || deathTime == FALLS)) {
            Vec3 at = onWorld(new Vec3(0, 0, deathTime == FALLS ? -0.6 : 1.8));
            level().playLocalSound(at.x, at.y, at.z, UCDM.STEGAS_FALL.get(), SoundSource.NEUTRAL, (deathTime == FALLS ? 2 : 1.3F) * Math.min(1, size() * 1.2F), getVoicePitch(), false);
            dust(at, (int) (34 * size()), 1.5 * size());
            for (int i = 0; i < 14 * size(); i++) level().addParticle(ParticleTypes.POOF, at.x + random.nextGaussian() * 1.4 * size(), getY() + 0.2, at.z + random.nextGaussian() * 1.4 * size(), random.nextGaussian() * 0.06, 0.03, random.nextGaussian() * 0.06);
        }
        if (deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // --- grazing (EatBlockGoal broadcasts event 10), and the herd ---
    @Override public void ate() { super.ate(); heal(4); }
    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate8.STEGAS.get().create(level); }

    /** Herds: about one in three of a herd is born young. */
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (data == null) data = new AgeableMobGroupData(0.35F);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Plains and meadows, by day, on grass under the open sky. */
    public static boolean canSpawn(EntityType<StegasEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.isSpawner(reason)) return true;
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.canSeeSky(pos) && level.getLevel().isDay();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = new ListTag();
        for (UUID id : trusted) list.add(NbtUtils.createUUID(id));
        tag.put("UcdmTrusted", list);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        trusted.clear();
        for (Tag id : tag.getList("UcdmTrusted", Tag.TAG_INT_ARRAY)) trusted.add(NbtUtils.loadUUID(id));
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.STEGAS_IDLE.get(); }
    @Override public void playAmbientSound() { if (action() == NONE) { super.playAmbientSound(); level().broadcastEntityEvent(this, CALL_EVENT); } }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.STEGAS_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.STEGAS_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }   // see walkTick()
    /** The voice of the young is not so deep yet. */
    @Override public float getVoicePitch() { return (isBaby() ? 1.45F : 1) * (0.94F + random.nextFloat() * 0.12F); }
    @Override protected float getSoundVolume() { return isBaby() ? 1 : 1.8F; }
    /** Its neck and its tail reach far past its body. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(6 * size()); }
}
