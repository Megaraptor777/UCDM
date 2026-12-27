package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.common.Tags;

/**
 * Harker: a pack hunter of taigas and plains at night. Wild Harkers roam in packs of up to six that follow and respect an
 * alpha (bigger, with a taller and darker mane); loners look for a pack or make one. When the alpha dies, or now and then when
 * a member challenges it, two of them stare each other down and duel for the title while the rest sit around and watch,
 * hunting nothing until it is settled: the loser cowers, the winner howls and the pack howls along.
 * <p>
 * It hunts by going straight at its prey, each of a pack from a side of its own, and by pouncing. Its jaws (or the sword it holds
 * in them) only hurt on the tick they shut. A LOT of raw meat tames one, and the pack stands by while one of them eats.
 * A tamed Harker can be ridden (empty hand), given a task (sneak + empty hand cycles follow, patrol and sit), called with the
 * Alpha's Whistle, handed any sword to carry in its jaws (shears take it back) and bred with raw meat.
 */
public class HarkerEntity extends TamableAnimal implements PlayerRideableJumping {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "harker_biomes"));
    public static final int FOLLOW = 0, PATROL = 1, SIT = 2;
    /** What its whole body does. */
    public static final int NONE = 0, CROUCH = 1, LEAP = 2, LAND = 3, HOWL = 4, SUBMIT = 5, EAT = 6, SNIFF = 7;
    static final String[] CLIPS = {null, "crouch", null, null, "howl", "submit", "eat", "sniff"};   // a leap and its landing are seen in how it moves
    /** How long each lasts, in ticks; a leap, at most. */
    static final int[] LENGTH = {0, 8, 40, 7, 68, 80, 28, 52};
    /** What its jaws do meanwhile: a bite at three heights, or a cut of the sword to either side. */
    public static final int BITE_MID = 1, BITE_LOW = 2, BITE_UP = 3, SLASH_RIGHT = 4, SLASH_LEFT = 5;
    static final String[] STRIKES = {null, "bite_mid", "bite_low", "bite_up", "slash_r", "slash_l"};
    /** From this tick of a strike on it no longer turns after its prey: that is the moment to dodge. */
    static final int COMMIT = 4, BITE_TICKS = 14, SLASH_TICKS = 15, STRIKE_REST = 6;
    static final int FACE_OFF = 60, DEATH_TICKS = 32, PACK_LIMIT = 6;
    static final double POUNCE_MIN = 3.5, POUNCE_MAX = 8, SWORD_REACH = 2.1, JOIN_RANGE = 32;
    private static final ModelPaths PATHS = new ModelPaths("harker");
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ALPHA = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WATCHING = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DUELING = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> THREAT = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.INT);
    /** The strike in the three lowest bits, and above them how many there have been, so that two alike in a row are both seen. */
    private static final EntityDataAccessor<Integer> STRIKE = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.INT);
    private static final ResourceLocation ALPHA_SCALE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "harker_alpha_scale");
    static final double PACK_RANGE = 40, PATROL_RADIUS = 16, WATCH_RADIUS = 6;
    static final int DUEL_LIMIT = 1200, CHALLENGE_ODDS = 3000;
    static final float DUEL_FLOOR = 0.35F;

    @Nullable private UUID packId, duelOpponent;
    @Nullable private Vec3 duelCenter, seat;
    private boolean packInDuel;
    int duelTicks, calmTicks, tameProgress, tameNeeded;
    /** The pack stays seated, and howls, that long after a duel; and that long it stands and watches one of its own being fed. */
    private int ceremony, howlIn, observing, called;
    @Nullable private Player feeder;
    private int actionTicks, strikeTicks, strikeRest, pounceRest = 30, airTicks;
    @Nullable private BlockPos patrolCenter;
    private float jumpPending;
    private final BodyPart head = new Part(this, 0.85F, 0.85F), rump = new Part(this, 1, 1.1F);
    private final BodyPart[] parts = {head, rump};

    /** While somebody rides it they would only be in the way of what its rider aims at. */
    private static final class Part extends BodyPart {
        Part(LivingEntity owner, float width, float height) { super(owner, width, height); }
        @Override public boolean isPickable() { return super.isPickable() && !getParent().isVehicle(); }
    }

    public HarkerEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        tameNeeded = 15 + random.nextInt(11);
        setDropChance(EquipmentSlot.MAINHAND, 2);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // the parts take the ids after its own, as the Ender Dragon's do
    }
    @Override public void setId(int id) { super.setId(id); for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1); }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.37).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, FOLLOW); builder.define(ALPHA, false); builder.define(WATCHING, false); builder.define(DUELING, false); builder.define(THREAT, false); builder.define(ACTION, NONE); builder.define(STRIKE, 0);
    }

    // --- state ---
    public int mode() { return entityData.get(MODE); }
    public boolean isAlpha() { return entityData.get(ALPHA); }
    /** Sitting down around a duel, watching. */
    public boolean isWatching() { return entityData.get(WATCHING); }
    public boolean isDueling() { return entityData.get(DUELING); }
    public boolean hasSword() { return !getMainHandItem().isEmpty(); }
    private boolean wild() { return !isTame(); }
    /** Wild and free to hunt: grown up, not calmed by a recent meal and not caught up in a duel. */
    private boolean canHunt() { return wild() && !isBaby() && calmTicks <= 0 && !packInDuel && ceremony <= 0 && duelOpponent == null; }
    /** Pups stay out of every fight. */
    @Override public void setTarget(@Nullable LivingEntity target) { super.setTarget(isBaby() ? null : target); }

    void setAlpha(boolean alpha) {
        entityData.set(ALPHA, alpha);
        var scale = getAttribute(Attributes.SCALE);
        if (scale == null) return;
        scale.removeModifier(ALPHA_SCALE);
        if (alpha) scale.addPermanentModifier(new AttributeModifier(ALPHA_SCALE, 0.18, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
    public void setMode(int mode) {
        entityData.set(MODE, mode);
        setOrderedToSit(mode == SIT); setInSittingPose(mode == SIT);
        if (mode == SIT) { getNavigation().stop(); setTarget(null); }
        if (mode == PATROL) patrolCenter = blockPosition();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.2) { @Override public boolean canUse() { return isBaby() && super.canUse(); } });
        goalSelector.addGoal(2, new ObserveGoal());
        goalSelector.addGoal(3, new HuntGoal());
        goalSelector.addGoal(4, new ComeGoal());
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 10, 3) {
            @Override public boolean canUse() { return mode() == FOLLOW && !isVehicle() && super.canUse(); }
        });
        goalSelector.addGoal(4, new PatrolGoal());
        goalSelector.addGoal(4, new WatchDuelGoal());
        goalSelector.addGoal(5, new BreedGoal(this, 1.0));
        goalSelector.addGoal(6, new FollowAlphaGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.55) {
            @Override public boolean canUse() { return !(isTame() && mode() == PATROL) && !isWatching() && super.canUse(); }
        });
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(3, new HurtByTargetGoal(this) { @Override public boolean canUse() { return !isBaby() && duelOpponent == null && !packInDuel && super.canUse(); } });
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        // Tamed: on patrol, anything hostile (wild Harkers too) inside the area; following, anything hostile going after the owner.
        targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::guardTarget) {
            @Override public boolean canUse() { return isTame() && mode() != SIT && super.canUse(); }
        });
    }
    private boolean guardTarget(LivingEntity entity) {
        if (entity instanceof HarkerEntity harker ? !harker.wild() || harker.calmTicks > 0 : !(entity instanceof Enemy) || entity instanceof Creeper) return false;
        if (mode() == PATROL) return patrolCenter != null && entity.distanceToSqr(Vec3.atCenterOf(patrolCenter)) <= PATROL_RADIUS * PATROL_RADIUS;
        return entity instanceof Mob mob && getOwner() != null && mob.getTarget() == getOwner();
    }

    /** Never one of its own pack, but in a duel; nor another Harker of its owner. */
    @Override public boolean canAttack(LivingEntity target) {
        if (target instanceof HarkerEntity other && (packId != null && packId.equals(other.packId) && !other.getUUID().equals(duelOpponent) || isTame() && other.isTame() && getOwnerUUID() != null && getOwnerUUID().equals(other.getOwnerUUID()))) return false;
        return super.canAttack(target);
    }
    @Override public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof HarkerEntity other && other.isTame() && other.getOwner() == owner) return false;
        return !(target instanceof Player player && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(player));
    }

    // --- what it is doing ---
    public int action() { return entityData.get(ACTION); }
    public int strike() { return entityData.get(STRIKE) & 7; }
    void begin(int action) { entityData.set(ACTION, action); actionTicks = 0; }
    void beginStrike(int strike) { entityData.set(STRIKE, strike == NONE ? entityData.get(STRIKE) & ~7 : (entityData.get(STRIKE) & ~7) + 8 | strike); strikeTicks = 0; }
    /** It stays where it is, still falling if it is in the air. */
    private void halt() { getNavigation().stop(); setSpeed(0); setZza(0); setXxa(0); }
    private void face(Vec3 at, float most) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most)); yBodyRot = getYRot(); yHeadRot = getYRot();
    }
    private float size() { return getScale() * getAgeScale(); }
    /** The clip its body is in, for its hitboxes. */
    private String clip() { String clip = CLIPS[action()]; return clip != null ? clip : action() == LEAP ? "leap" : isInSittingPose() || isWatching() ? "sit" : "idle"; }
    /** Where a point of its body is: to its right, up and ahead of its feet. */
    Vec3 point(String name) {
        if (isDeadOrDying()) return PATHS.at("death", name, deathTime);
        String clip = clip(); Vec3 at = PATHS.at(clip, name, clip.equals("idle") || clip.equals("sit") ? tickCount : actionTicks);
        return strike() == NONE ? at : at.add(PATHS.at(STRIKES[strike()], name, strikeTicks).subtract(PATHS.at("idle", name, 0)));
    }
    private Vec3 onWorld(Vec3 at) { return position().add(BodyPart.offset(yBodyRot, at.x, at.y, at.z).scale(size())); }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (calmTicks > 0) calmTicks--;
        if (observing > 0) observing--;
        if (called > 0) called--;
        if (strikeRest > 0) strikeRest--;
        if (pounceRest > 0) pounceRest--;
        if (isVehicle()) { setTarget(null); getNavigation().stop(); if (action() != NONE && action() != EAT) begin(NONE); if (strike() != NONE) beginStrike(NONE); }
        if (action() != NONE) act();
        if (strike() != NONE) tickStrike();
        if (action() == NONE && strike() == NONE && getTarget() == null && !isVehicle() && !isOrderedToSit() && !isWatching() && observing <= 0 && onGround() && !isInWater() && getNavigation().isDone() && random.nextInt(400) == 0) {
            begin(SNIFF); playSound(UCDM.HARKER_SNIFF.get(), 0.7F, 1);
        }
        boolean threat = duelOpponent != null && duelTicks < FACE_OFF;
        if (entityData.get(THREAT) != threat) entityData.set(THREAT, threat);
        if (isTame()) { packId = null; duelOpponent = null; packInDuel = false; ceremony = 0; entityData.set(WATCHING, false); entityData.set(DUELING, false); return; }
        if (duelOpponent != null) tickDuel();
        if (ceremony > 0 && --ceremony < howlIn && isWatching() && action() == NONE) { howlIn = 0; begin(HOWL); playSound(UCDM.HARKER_HOWL.get(), 1.6F, voice()); }
        if (packId != null && tickCount % 20 == 0) tickPack();
        if ((tickCount + getId()) % 40 == 0) seekPack();
        if (packInDuel && getTarget() != null && duelOpponent == null) setTarget(null);
    }
    private void act() {
        int action = action(), t = ++actionTicks; LivingEntity target = getTarget();
        switch (action) {
            case CROUCH -> {
                halt();
                if (target != null) face(target.position(), 30);
                if (t < LENGTH[CROUCH]) return;
                Vec3 jump = target == null || !target.isAlive() ? null : pounceAt(target);   // its prey has moved while it crouched
                if (jump == null) { pounceRest = 20; begin(NONE); return; }
                begin(LEAP); halt(); setOnGround(false); setDeltaMovement(jump); hasImpulse = true; hurtMarked = true; airTicks = airTime(jump.y, target.getY() - getY());
                playSound(UCDM.HARKER_POUNCE.get(), 1.2F, voice());
                return;
            }
            case LEAP -> {   // it comes down biting
                setYRot(yBodyRot); getNavigation().stop();
                if (strike() == NONE && t >= airTicks - 6 && strikeRest == 0) beginStrike(hasSword() ? SLASH_RIGHT : BITE_MID);
                if (t > 1 && (onGround() || isInWater())) { begin(onGround() ? LAND : NONE); return; }
            }
            case SNIFF -> { halt(); if (target != null) { begin(NONE); return; } }
            default -> halt();
        }
        if (action() == action && t >= LENGTH[action]) begin(NONE);
    }

    // --- its jaws ---
    /** How far ahead of its feet its jaws, or its sword, reach. */
    double reach() { return (hasSword() ? SWORD_REACH : PATHS.at("bite_mid", "boca", 7).z) * size(); }
    private double gap(Entity other) { return Math.hypot(other.getX() - getX(), other.getZ() - getZ()) - other.getBbWidth() / 2; }
    boolean withinReach(LivingEntity target) { double up = target.getY() - getY(); return gap(target) <= reach() + 0.15 && up < 2.2 * size() && up + target.getBbHeight() > -0.5; }
    private boolean facing(LivingEntity target) { return Vec3.directionFromRotation(0, yBodyRot).dot(target.position().subtract(position()).multiply(1, 0, 1).normalize()) > 0.75; }
    /** The sword takes over from its teeth; a bite is aimed as high as its prey stands. */
    void startStrike(LivingEntity target) {
        double low = target.getY() - getY(), aim = Mth.clamp(0.9 * size(), low + 0.1, Math.max(low + 0.1, low + target.getBbHeight() - 0.15)) / size();
        beginStrike(hasSword() ? random.nextBoolean() ? SLASH_RIGHT : SLASH_LEFT : aim < 0.55 ? BITE_LOW : aim > 1.2 ? BITE_UP : BITE_MID);
    }
    private static boolean cuts(int strike) { return strike >= SLASH_RIGHT; }
    private static int hitTick(int strike) { return strike == SLASH_LEFT ? 6 : 7; }
    private void tickStrike() {
        int strike = strike(), t = ++strikeTicks; LivingEntity target = getTarget(); boolean grounded = action() == NONE;
        if (grounded && target != null && t < COMMIT) face(target.position(), 25);
        if (grounded && target != null && t == COMMIT && onGround()) {   // it lunges, no further than its jaws need
            double lunge = Mth.clamp((gap(target) - reach() * 0.8) * 0.45, 0, 0.35); Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            if (lunge > 0.03 && JumpArc.safeAt(this, position().add(ahead), 1)) { setDeltaMovement(getDeltaMovement().add(ahead.scale(lunge))); hasImpulse = true; }
        }
        if (t == hitTick(strike)) snap(cuts(strike));
        if (t >= (cuts(strike) ? SLASH_TICKS : BITE_TICKS)) { beginStrike(NONE); strikeRest = STRIKE_REST; }
    }
    /** Whether its jaws may shut on whoever got in the way of its prey. */
    private boolean fair(LivingEntity victim) {
        return victim == getTarget() || canHunt() && !(victim instanceof HarkerEntity) && (victim instanceof Player player ? !player.isCreative() && !player.isSpectator() : victim instanceof AbstractVillager || MonsterUpdate.isPrey(victim));
    }
    /** The jaws shut, or the blade goes by: its prey, or else the nearest in front of them, is hurt. */
    private void snap(boolean sword) {
        playSound(sword ? UCDM.HARKER_SLASH.get() : UCDM.HARKER_BITE.get(), 1, voice());
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), right = Vec3.directionFromRotation(0, yBodyRot + 90), mouth = onWorld(new Vec3(0, 1.1, 0.5)); double reach = reach() + 0.4, wide = (sword ? 1.1 : 0.6) * size(), size = size();
        level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach), victim -> {
            Vec3 to = victim.position().subtract(position()); double half = victim.getBbWidth() / 2, along = to.dot(ahead), side = Math.abs(to.dot(right));
            return victim != this && victim.isAlive() && along + half > 0.3 && along - half < reach && side - half < wide && to.y < 2.2 * size && to.y + victim.getBbHeight() > -0.6 && fair(victim) && !Breath.walled(this, mouth, victim);
        }).stream().min(Comparator.comparingDouble(victim -> victim == getTarget() ? -1 : gap(victim))).ifPresent(this::doHurtTarget);
    }
    /** What a wild one brings down it eats there, if nothing else needs its teeth. */
    @Override public boolean killedEntity(ServerLevel server, LivingEntity victim) {
        if (wild() && victim instanceof Animal && action() == NONE && onGround()) { begin(EAT); playSound(UCDM.HARKER_EAT.get(), 1, voice()); }
        return super.killedEntity(server, victim);
    }

    // --- the pounce ---
    /** The push that takes its jaws to its prey with nothing in the way, as flat as it can; null if there is none. */
    @Nullable Vec3 pounceAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position()); double flat = to.horizontalDistance();
        if (flat < 2 || flat > POUNCE_MAX + 2 || to.y > 2 || to.y < -4 || !hasLineOfSight(target) || !JumpArc.safeAt(this, target.position(), 3)) return null;
        Vec3 way = to.multiply(1, 0, 1).scale(1 / flat);
        for (double up = 0.38; up < 0.75; up += 0.1) { Vec3 jump = JumpArc.find(this, way, Math.max(1, flat - reach() * 0.75), to.y, up, 1.4, state -> false); if (jump != null) return jump; }
        return null;
    }
    private int airTime(double up, double rise) { double y = 0; int t = 0; while (t < 50) { y += up; t++; up = (up - getGravity()) * 0.98; if (up < 0 && y <= rise) break; } return t; }
    boolean startPounce(LivingEntity target) {
        if (pounceAt(target) == null) return false;
        begin(CROUCH); pounceRest = 80 + random.nextInt(60); halt(); playSound(UCDM.HARKER_GROWL.get(), 1, voice()); return true;
    }

    // --- the siege ---
    /** Where it should stand so that everyone after the same prey has a side of their own: round it from where they already are; null if it is well placed. */
    @Nullable Vec3 flank(LivingEntity prey) {
        List<HarkerEntity> hunters = level().getEntitiesOfClass(HarkerEntity.class, prey.getBoundingBox().inflate(14, 6, 14), h -> h.isAlive() && h.getTarget() == prey && !h.isDueling() && !h.isVehicle());
        int n = hunters.size();
        if (n < 2 || !hunters.contains(this)) return null;
        hunters.sort(Comparator.comparingDouble((HarkerEntity h) -> h.angleFrom(prey)).thenComparing(Entity::getUUID));
        double sin = 0, cos = 0, slice = Mth.TWO_PI / n;
        for (int i = 0; i < n; i++) { double a = hunters.get(i).angleFrom(prey) - i * slice; sin += Math.sin(a); cos += Math.cos(a); }
        double mine = angleFrom(prey), off = Math.IEEEremainder(Math.atan2(sin, cos) + hunters.indexOf(this) * slice - mine, Mth.TWO_PI);
        if (Math.abs(off) < 0.3) return null;
        double at = mine + Mth.clamp(off, -0.9, 0.9), near = prey.getBbWidth() / 2 + reach() * 0.85, far = Math.max(near, Math.hypot(getX() - prey.getX(), getZ() - prey.getZ()) * 0.7);
        Vec3 spot = prey.position().add(Math.cos(at) * far, 0, Math.sin(at) * far);
        return level().noCollision(this, getBoundingBox().move(spot.subtract(position())).move(0, 0.3, 0).deflate(0.1)) && JumpArc.safeAt(this, spot, 2) ? spot : null;
    }
    private double angleFrom(LivingEntity prey) { return Math.atan2(getZ() - prey.getZ(), getX() - prey.getX()); }

    // --- pack life (wild only) ---
    /** A loner, or the last of its pack, joins the nearest pack with room for it; two loners make a pack, and the one that has been around the longest leads it. */
    private void seekPack() {
        if (duelOpponent != null || pack().size() > 1) return;
        HarkerEntity other = level().getEntitiesOfClass(HarkerEntity.class, getBoundingBox().inflate(JOIN_RANGE), h -> h != this && h.isAlive() && h.wild() && (h.packId == null || !h.packId.equals(packId)) && h.pack().size() < PACK_LIMIT)
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (other != null) joinPack(other);
    }
    void joinPack(HarkerEntity other) {
        if (other.packId == null) {
            other.packId = packId = UUID.randomUUID();
            HarkerEntity leader = isBaby() || !other.isBaby() && !isAlpha() && (other.isAlpha() || other.tickCount >= tickCount) ? other : this;
            other.setAlpha(leader == other); setAlpha(leader == this);
        } else { packId = other.packId; setAlpha(false); }
    }
    List<HarkerEntity> pack() {
        if (packId == null) return List.of(this);
        return level().getEntitiesOfClass(HarkerEntity.class, getBoundingBox().inflate(PACK_RANGE), h -> h.isAlive() && h.wild() && packId.equals(h.packId));
    }
    @Nullable HarkerEntity alpha() { return pack().stream().filter(HarkerEntity::isAlpha).findFirst().orElse(null); }

    private void tickPack() {
        List<HarkerEntity> pack = pack();
        List<HarkerEntity> duelists = pack.stream().filter(h -> h.duelOpponent != null).toList();
        packInDuel = !duelists.isEmpty();
        if (ceremony <= 0 || packInDuel) duelCenter = duelists.size() == 2 ? duelists.get(0).position().add(duelists.get(1).position()).scale(0.5) : duelists.isEmpty() ? null : duelists.get(0).position();
        if (packInDuel) return;
        HarkerEntity alpha = pack.stream().filter(HarkerEntity::isAlpha).findFirst().orElse(null);
        if (alpha == null) {
            if (pack.size() == 1) { setAlpha(!isBaby()); return; }
            // The two healthiest members fight for the empty title; only the healthiest starts it, so it happens once.
            List<HarkerEntity> ranked = pack.stream().filter(h -> !h.isBaby()).sorted(Comparator.comparingDouble((HarkerEntity h) -> -h.getHealth()).thenComparing(Entity::getUUID)).toList();
            if (ranked.size() == 1) { ranked.get(0).setAlpha(true); return; }
            if (!ranked.isEmpty() && ranked.get(0) == this && calmTicks <= 0 && ceremony <= 0) startDuel(this, ranked.get(1));
            return;
        }
        if (alpha != this && alpha.getTarget() == null && getTarget() == null && !isBaby() && calmTicks <= 0 && alpha.calmTicks <= 0 && getHealth() >= getMaxHealth() * 0.9F && random.nextInt(CHALLENGE_ODDS) == 0) {
            startDuel(this, alpha);   // a bold member challenges the leader
            return;
        }
        // Hunting together: the pack takes on whatever the alpha or any member is chasing.
        LivingEntity prey = alpha.getTarget();
        if (prey == null) prey = pack.stream().map(Mob::getTarget).filter(t -> t != null && t.isAlive() && !(t instanceof HarkerEntity)).findFirst().orElse(null);
        if (prey != null && prey.isAlive() && canHunt() && getTarget() == null && !(prey instanceof HarkerEntity)) setTarget(prey);
    }

    static void startDuel(HarkerEntity challenger, HarkerEntity rival) {
        challenger.duelOpponent = rival.getUUID(); rival.duelOpponent = challenger.getUUID();
        challenger.duelTicks = rival.duelTicks = 0;
        for (HarkerEntity h : new HarkerEntity[]{challenger, rival}) { h.entityData.set(DUELING, true); h.packInDuel = true; }
        for (HarkerEntity member : challenger.pack()) { member.packInDuel = true; if (member.duelOpponent == null) member.setTarget(null); }
        challenger.setTarget(rival); rival.setTarget(challenger);
        for (HarkerEntity h : new HarkerEntity[]{challenger, rival}) { h.begin(NONE); h.beginStrike(NONE); h.playSound(UCDM.HARKER_GROWL.get(), 2, h.voice()); }
    }
    private void tickDuel() {
        Entity other = ((ServerLevel) level()).getEntity(duelOpponent);
        if (!(other instanceof HarkerEntity rival) || !rival.isAlive() || !getUUID().equals(rival.duelOpponent)) { endDuel(); return; }
        setTarget(rival);
        if (duelTicks < FACE_OFF && duelTicks % 24 == 23) playSound(UCDM.HARKER_GROWL.get(), 1.6F, voice());
        if (++duelTicks > DUEL_LIMIT && getUUID().compareTo(rival.getUUID()) < 0) {   // too long: the one in better shape wins
            if (getHealth() / getMaxHealth() >= rival.getHealth() / rival.getMaxHealth()) resolveDuel(this, rival); else resolveDuel(rival, this);
        }
    }
    private void endDuel() {
        duelOpponent = null; duelTicks = 0; entityData.set(DUELING, false); setTarget(null); setLastHurtByMob(null);   // no hard feelings
    }
    static void resolveDuel(HarkerEntity winner, HarkerEntity loser) {
        for (HarkerEntity member : winner.pack()) if (member != winner) member.setAlpha(false);
        winner.setAlpha(true);
        winner.endDuel(); loser.endDuel(); loser.setAlpha(false);
        winner.calmTicks = LENGTH[HOWL] + 10; loser.calmTicks = 200;   // the loser cowers, the winner howls and the rest, still seated, howl along
        for (HarkerEntity h : new HarkerEntity[]{winner, loser}) { h.beginStrike(NONE); h.begin(h == winner ? HOWL : SUBMIT); }
        for (HarkerEntity member : winner.pack()) { member.packInDuel = false; if (member != winner && member != loser) { member.ceremony = LENGTH[HOWL] + 30; member.howlIn = LENGTH[HOWL] + 20 - member.random.nextInt(18); } }
        winner.playSound(UCDM.HARKER_HOWL.get(), 3, winner.voice()); loser.playSound(UCDM.HARKER_WHINE.get(), 1.5F, loser.voice());
        if (winner.level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.ANGRY_VILLAGER, winner.getX(), winner.getY() + winner.getBbHeight() + 0.3, winner.getZ(), 5, 0.4, 0.2, 0.4, 0);
    }
    /** An outsider attacking anyone in the pack breaks up a duel at once, and the whole pack turns on it. */
    private void callPack(LivingEntity attacker) {
        for (HarkerEntity member : pack()) {
            if (member.duelOpponent != null) member.endDuel();
            member.packInDuel = false; member.ceremony = 0; member.observing = 0;
            if (attacker instanceof Player) member.calmTicks = 0;   // so much for trust
            if (member.action() == HOWL || member.action() == SUBMIT || member.action() == EAT) member.begin(NONE);
            if (member.calmTicks <= 0) member.setTarget(attacker);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && duelOpponent != null && source.getEntity() instanceof HarkerEntity rival && rival.getUUID().equals(duelOpponent)) {
            // A duel is never to the death: the loser yields once it is beaten down to about a third of its health.
            float floor = getMaxHealth() * DUEL_FLOOR;
            if (getHealth() - amount <= floor) {
                boolean hit = super.hurt(source, Math.max(0, getHealth() - floor));
                resolveDuel(rival, this);
                return hit;
            }
            return super.hurt(source, amount);
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && wild() && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof HarkerEntity h && packId != null && packId.equals(h.packId))
                && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator())))
            callPack(attacker);
        return hit;
    }

    // --- interaction: taming, feeding, swords, tasks and riding ---
    @Override public boolean isFood(ItemStack stack) { return stack.is(Tags.Items.FOODS_RAW_MEAT); }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isTame()) {
            if (!isFood(stack) || isBaby()) return super.mobInteract(player, hand);
            if (level().isClientSide) return InteractionResult.CONSUME;
            stack.consume(1, player);
            for (HarkerEntity member : pack()) member.observe(player);   // and nobody goes for the hand that feeds one of them
            heal(2); eat();
            if (++tameProgress >= tameNeeded && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                tame(player); packId = null; observing = 0; setAlpha(false); duelOpponent = null; setTarget(null); getNavigation().stop(); setMode(FOLLOW);
                level().broadcastEntityEvent(this, (byte) 7);
                player.displayClientMessage(Component.translatable("entity.ucdm.harker.tamed"), true);
            } else {
                level().broadcastEntityEvent(this, (byte) 6);
                player.displayClientMessage(Component.translatable("entity.ucdm.harker.taming", tameProgress, tameNeeded), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (!isOwnedBy(player)) return InteractionResult.PASS;
        if (isFood(stack) && getHealth() < getMaxHealth()) {
            if (!level().isClientSide) { stack.consume(1, player); heal(8); eat(); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (isFood(stack)) return super.mobInteract(player, hand);   // breeding
        if (stack.is(ItemTags.SWORDS) || stack.getItem() instanceof SwordItem) {
            if (!level().isClientSide) {
                giveBack(player, getMainHandItem());
                setItemSlot(EquipmentSlot.MAINHAND, stack.consumeAndReturn(1, player));
                setGuaranteedDrop(EquipmentSlot.MAINHAND);
                playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1, 1.2F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.is(Items.SHEARS) && hasSword()) {
            if (!level().isClientSide) { giveBack(player, getMainHandItem()); setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); playSound(SoundEvents.SHEEP_SHEAR, 1, 1); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.isEmpty()) {
            if (player.isSecondaryUseActive()) {
                if (!level().isClientSide) {
                    setMode((mode() + 1) % 3);
                    player.displayClientMessage(Component.translatable("entity.ucdm.harker.mode." + mode()), true);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (!isBaby() && !isVehicle()) {
                if (!level().isClientSide) {
                    if (mode() == SIT) setMode(FOLLOW);
                    player.setYRot(getYRot()); player.setXRot(getXRot()); player.startRiding(this);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
        }
        return super.mobInteract(player, hand);
    }
    private void eat() { begin(EAT); playSound(UCDM.HARKER_EAT.get(), 1, voice()); }
    private void observe(Player player) {
        feeder = player; observing = calmTicks = 80;
        if (duelOpponent == null) setTarget(null);
        if (strike() != NONE) beginStrike(NONE);
        if (action() == CROUCH) begin(NONE);
    }
    /** The Alpha's Whistle: it drops what it was told to do and goes for {@code prey}, or back to its owner if there is none. */
    public void whistled(@Nullable LivingEntity prey) {
        setMode(FOLLOW); setTarget(prey); called = prey == null ? 200 : 0;
        playSound(UCDM.HARKER_BARK.get(), 1.2F, voice());
    }
    private static void giveBack(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack.copy())) player.drop(stack.copy(), false);
    }

    // --- riding ---
    @Nullable @Override public LivingEntity getControllingPassenger() {
        return isTame() && getFirstPassenger() instanceof Player player ? player : super.getControllingPassenger();
    }
    @Override protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (isControlledByLocalInstance() && onGround()) {
            if (jumpPending > 0) {
                setDeltaMovement(getDeltaMovement().x, 0.55 + 0.45 * jumpPending, getDeltaMovement().z);
                if (input.z > 0) moveRelative(0.6F * jumpPending, new Vec3(0, 0, 1));
                hasImpulse = true;
                playSound(UCDM.HARKER_POUNCE.get(), 0.6F, voice());
            }
            jumpPending = 0;
        }
    }
    @Override protected Vec3 getRiddenInput(Player player, Vec3 input) {
        float strafe = player.xxa * 0.5F, forward = player.zza;
        if (forward <= 0) forward *= 0.3F;
        return new Vec3(strafe, 0, forward);
    }
    @Override protected float getRiddenSpeed(Player player) { return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.75F; }
    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        // On its back, and up and down with it as it gallops.
        Vec3 seat = PATHS.at("idle", "sela", tickCount); String[] gaits = {"walk", "trot", "run"};
        if (level().isClientSide && pace > 0) {
            Vec3 moving = Vec3.ZERO;
            for (int i = 0; i < 3; i++) moving = moving.add(PATHS.at(gaits[i], "sela", Mth.positiveModulo(stride, 1) * 20).scale(share(i, gait)));
            seat = seat.lerp(moving, pace);
        }
        return BodyPart.offset(yBodyRot, seat.x, seat.y, seat.z).scale(size());
    }
    @Override public void onPlayerJump(int power) { jumpPending = power >= 90 ? 1 : 0.4F + 0.4F * Math.max(0, power) / 90F; }
    @Override public boolean canJump() { return isTame() && !isBaby(); }
    @Override public void handleStartJump(int power) { }
    @Override public void handleStopJump() { }
    @Override protected int calculateFallDamage(float distance, float multiplier) { return super.calculateFallDamage(distance - 3, multiplier); }

    // --- breeding ---
    @Nullable @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        HarkerEntity pup = UCDM.HARKER.get().create(level);
        if (pup != null && isTame()) { pup.setOwnerUUID(getOwnerUUID()); pup.setTame(true, true); pup.setMode(FOLLOW); }
        return pup;
    }
    @Override public boolean canMate(Animal other) {
        return other != this && other instanceof HarkerEntity harker && isTame() && harker.isTame() && !isInSittingPose() && !harker.isInSittingPose() && isInLove() && harker.isInLove();
    }

    // --- spawning: a natural spawn brings its whole pack along ---
    /** Shared by a pack's natural spawn; it must be an AgeableMob group (AgeableMob.finalizeSpawn casts to one). */
    static final class PackData extends AgeableMob.AgeableMobGroupData {
        final UUID packId;
        PackData(UUID packId) { super(false); this.packId = packId; }
        UUID packId() { return packId; }
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        if (data instanceof PackData pack) { packId = pack.packId(); return super.finalizeSpawn(level, difficulty, reason, data); }
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION || reason == MobSpawnType.STRUCTURE) {
            packId = UUID.randomUUID(); setAlpha(true); setBaby(false);
            int followers = 3 + random.nextInt(3);   // a pack of four to six
            for (int i = 0; i < followers; i++) {
                HarkerEntity member = UCDM.HARKER.get().create(level.getLevel());
                if (member == null) continue;
                double angle = random.nextDouble() * Math.PI * 2, distance = 1.5 + random.nextDouble() * 2.5;
                int x = Mth.floor(getX() + Math.cos(angle) * distance), z = Mth.floor(getZ() + Math.sin(angle) * distance);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - getY()) > 4) y = Mth.floor(getY());
                member.moveTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360, 0);
                member.finalizeSpawn(level, difficulty, reason, new PackData(packId));
                member.setBaby(false);
                level.addFreshEntityWithPassengers(member);
            }
        }
        return result;
    }
    public static boolean canSpawn(EntityType<HarkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.isSpawner(reason) || pos.getY() >= level.getSeaLevel() - 4 && Monster.isDarkEnoughToSpawn(level, pos, random);
    }
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return !isTame() && !hasCustomName(); }
    @Override public boolean requiresCustomPersistence() { return isTame() || super.requiresCustomPersistence(); }
    @Override protected boolean shouldDespawnInPeaceful() { return !isTame(); }

    // --- sounds ---
    @Override protected SoundEvent getAmbientSound() {
        if (action() == HOWL || action() == SUBMIT) return null;
        if (isTame()) return getHealth() < getMaxHealth() * 0.35F ? UCDM.HARKER_WHINE.get() : UCDM.HARKER_PANT.get();
        return getTarget() != null || isDueling() ? UCDM.HARKER_GROWL.get() : UCDM.HARKER_IDLE.get();
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.HARKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.HARKER_DEATH.get(); }
    /** The alpha's is deeper, a pup's higher. */
    private float voice() { return (isBaby() ? 1.5F : isAlpha() ? 0.82F : 1) * (0.94F + random.nextFloat() * 0.12F); }
    @Override public float getVoicePitch() { return voice(); }
    @Override protected float getSoundVolume() { return 1.2F; }
    /** Its steps are heard when its paws come down (see clientTick). */
    @Override protected void playStepSound(BlockPos pos, BlockState state) { }

    // --- its end ---
    @Override protected void tickDeath() {
        if (++deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // --- each tick, and what the renderer needs ---
    /** Its pose, eased in and out: how far it is sitting, moving, in the air, swimming, bristling, glad and sad; and its gait, from a walk (0) through a trot (1) to a gallop (2). */
    private float sitBlend, sitBlendO, pace, paceO, gait, gaitO, stride, strideO, air, airO, swim, swimO, threat, threatO, glad, gladO, sad, sadO, turn = 1, turnO = 1;
    private int shown, faded, blink = 40, inAir; private float fadedTicks;
    public int actionStarted = -100, strikeStarted = -100, hurtStarted = -100, landStarted = -100, flying;
    private int shownStrike;
    public float sitting(float partial) { return Mth.lerp(partial, sitBlendO, sitBlend); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float air(float partial) { return Mth.lerp(partial, airO, air); }
    public float swim(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float threat(float partial) { return Mth.lerp(partial, threatO, threat); }
    public float glad(float partial) { return Mth.lerp(partial, gladO, glad); }
    public float sad(float partial) { return Mth.lerp(partial, sadO, sad); }
    public boolean blinks() { return blink < 3 || isDeadOrDying() && deathTime > 24; }
    /** What it does now and what it did before, and how far it has gone from one to the other. */
    @Nullable public String shown() { return CLIPS[shown]; }
    @Nullable public String faded() { return CLIPS[faded]; }
    public float fadedTicks() { return fadedTicks + tickCount - actionStarted; }
    public float turned(float partial) { return Mth.lerp(partial, turnO, turn); }
    @Nullable public String struck() { return STRIKES[shownStrike]; }
    /** How much of a walk (0), a trot (1) or a gallop (2) there is in that gait. */
    public static float share(int which, float gait) { return Math.max(0, 1 - Math.abs(gait - which)); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (ACTION.equals(key) && action() != shown) { faded = shown; fadedTicks = tickCount - actionStarted; shown = action(); actionStarted = tickCount; turn = turnO = 0; }
        if (STRIKE.equals(key) && strike() != NONE) { shownStrike = strike(); strikeStarted = tickCount; }
    }
    @Override public void animateHurt(float yaw) { super.animateHurt(yaw); hurtStarted = tickCount; }
    @Override public void handleDamageEvent(DamageSource source) { super.handleDamageEvent(source); if (tickCount - hurtStarted > 6) hurtStarted = tickCount; }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { clientTick(); actionTicks = tickCount - actionStarted; strikeTicks = tickCount - strikeStarted; }
        Vec3 h = point("cabeca"), r = point("garupa"); head.place(h.x, h.y - 0.42, h.z); rump.place(r.x, Math.max(0, r.y - 0.75), r.z);   // (the young are placed half as far)
    }
    private void clientTick() {
        sitBlendO = sitBlend; paceO = pace; gaitO = gait; strideO = stride; airO = air; swimO = swim; threatO = threat; gladO = glad; sadO = sad; turnO = turn;
        boolean wet = isInWater() && !onGround(), sits = isInSittingPose() || isWatching(), up = !onGround() && !wet && !isDeadOrDying();
        if (up) inAir++; else { if (inAir > 5 && !wet) { landStarted = tickCount; level().playLocalSound(getX(), getY(), getZ(), UCDM.HARKER_STEP.get(), SoundSource.HOSTILE, 0.8F, 0.75F, false); } inAir = 0; }
        if (inAir > 0) flying = inAir;
        sitBlend = Mth.approach(sitBlend, sits ? 1 : 0, 0.12F); turn = Mth.approach(turn, 1, 0.25F);
        air = Mth.approach(air, inAir > 1 || action() == LEAP && up ? 1 : 0, up ? 0.3F : 0.34F); swim = Mth.approach(swim, wet ? 1 : 0, 0.15F);
        float moved = (float) Math.hypot(getX() - xo, getZ() - zo) / size();
        if (moved > 3 || up && !wet) moved = 0;
        pace = Mth.approach(pace, Math.min(1, moved / 0.04F), 0.2F);
        if (moved > 0.02F) gait = Mth.approach(gait, Mth.clamp((moved - 0.1F) / 0.05F, 0, 1) + Mth.clamp((moved - 0.23F) / 0.05F, 0, 1), 0.15F);
        float before = stride, length = 0; String[] gaits = {"walk", "trot", "run"};
        for (int i = 0; i < 3; i++) length += PATHS.stride(gaits[i]) * share(i, gait);
        boolean back = Vec3.directionFromRotation(0, yBodyRot).dot(new Vec3(getX() - xo, 0, getZ() - zo)) < 0;
        stride += (back ? -moved : moved) / length;
        if (pace > 0.5F && !wet && !up && Mth.floor(before * 2) != Mth.floor(stride * 2)) level().playLocalSound(getX(), getY(), getZ(), UCDM.HARKER_STEP.get(), SoundSource.HOSTILE, 0.3F + 0.15F * gait, isBaby() ? 1.5F : isAlpha() ? 0.85F : 1, false);
        boolean hurt = getHealth() < getMaxHealth() * 0.35F; Player owner = isTame() && getOwnerUUID() != null ? level().getPlayerByUUID(getOwnerUUID()) : null;
        threat = Mth.approach(threat, entityData.get(THREAT) ? 1 : isAggressive() && pace < 0.5F ? 0.6F : 0, 0.12F);
        sad = Mth.approach(sad, hurt && !isAggressive() ? 1 : 0, 0.05F);
        glad = Mth.approach(glad, owner != null && !hurt && !isAggressive() && owner.distanceToSqr(this) < 49 ? 1 : 0, 0.08F);
        if (--blink < 0) blink = 30 + random.nextInt(90);
    }
    /** In a fight, or in the middle of something, it turns all of itself, not only its head. */
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() { if (isAggressive() || action() != NONE && action() != SNIFF && action() != EAT || strike() != NONE) { yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 25); yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 75); } else super.clientTick(); }
        };
    }

    // --- persistence ---
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Task", mode()); tag.putBoolean("Alpha", isAlpha());
        tag.putInt("TameProgress", tameProgress); tag.putInt("TameNeeded", tameNeeded);
        if (packId != null) tag.putUUID("Pack", packId);
        if (patrolCenter != null) tag.put("PatrolCenter", NbtUtils.writeBlockPos(patrolCenter));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MODE, tag.getInt("Task")); setAlpha(tag.getBoolean("Alpha"));
        tameProgress = tag.getInt("TameProgress"); if (tag.contains("TameNeeded")) tameNeeded = tag.getInt("TameNeeded");
        packId = tag.hasUUID("Pack") ? tag.getUUID("Pack") : null;
        patrolCenter = NbtUtils.readBlockPos(tag, "PatrolCenter").orElse(null);
    }

    // --- goals ---
    /** After its prey: straight at it, or to its own side of it, and into its reach; now and then with a pounce. A duel starts with a long stare. */
    class HuntGoal extends Goal {
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { LivingEntity target = getTarget(); return target != null && target.isAlive() && !isVehicle() && !isOrderedToSit() || strike() != NONE; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { setAggressive(true); }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) return;
            getLookControl().setLookAt(target, 40, 40);
            if (action() != NONE) return;
            double gap = gap(target);
            if (duelOpponent != null && duelTicks < FACE_OFF) {
                if (gap > 3.2) go(target.position(), 0.6); else { halt(); face(target.position(), 12); }
                return;
            }
            if (strike() != NONE) { if (strikeTicks < 7 && gap > reach() * 0.7) { if (strikeTicks < COMMIT) go(target.position(), 1); } else halt(); return; }
            boolean sees = hasLineOfSight(target), near = withinReach(target);
            if (near && strikeRest == 0 && sees) { if (facing(target)) { startStrike(target); return; } face(target.position(), 30); }
            if (!near && onGround() && pounceRest == 0 && gap > POUNCE_MIN && gap < POUNCE_MAX && sees && random.nextInt(8) == 0) { if (startPounce(target)) return; pounceRest = 10; }
            Vec3 side = duelOpponent == null && gap < 10 && CloseIn.straight(HarkerEntity.this, target) ? flank(target) : null;
            if (side != null) go(side, 1.2);
            else if (gap < reach() * 0.75) { halt(); face(target.position(), 20); }
            else if (CloseIn.straight(HarkerEntity.this, target)) go(target.position(), near ? 0.6 : 1.2);
            else if (getNavigation().isDone() || tickCount % 8 == 0) getNavigation().moveTo(target, 1.2);
        }
        private void go(Vec3 to, double speed) { getNavigation().stop(); getMoveControl().setWantedPosition(to.x, to.y, to.z, speed); }
    }

    /** The whole pack stops and looks on while somebody feeds one of them. */
    class ObserveGoal extends Goal {
        ObserveGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return wild() && observing > 0 && feeder != null && getTarget() == null; }
        @Override public void start() { getNavigation().stop(); }
        @Override public void tick() { getNavigation().stop(); if (feeder != null) getLookControl().setLookAt(feeder, 20, 30); }
        @Override public void stop() { feeder = null; }
    }

    /** Called by the whistle it runs all the way to its owner. */
    class ComeGoal extends Goal {
        ComeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return called > 0 && isTame() && !isVehicle() && getTarget() == null && getOwner() != null && getOwner().level() == level() && distanceToSqr(getOwner()) > 9; }
        @Override public void tick() {
            LivingEntity owner = getOwner();
            if (owner == null) return;
            getLookControl().setLookAt(owner, 20, 30);
            if (shouldTryTeleportToOwner()) tryToTeleportToOwner(); else if (tickCount % 8 == 0 || getNavigation().isDone()) getNavigation().moveTo(owner, 1.3);
        }
        @Override public void stop() { getNavigation().stop(); if (getOwner() != null && distanceToSqr(getOwner()) <= 9) called = 0; }
    }

    /** Wild members keep close to their alpha. */
    class FollowAlphaGoal extends Goal {
        private HarkerEntity alpha;
        FollowAlphaGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!wild() || isAlpha() || packId == null || getTarget() != null || packInDuel || random.nextInt(5) != 0) return false;
            alpha = alpha();
            return alpha != null && distanceToSqr(alpha) > 64;
        }
        @Override public boolean canContinueToUse() { return alpha != null && alpha.isAlive() && getTarget() == null && !packInDuel && distanceToSqr(alpha) > 16; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { if (tickCount % 10 == 0) getNavigation().moveTo(alpha, 0.8); }
        @Override public void stop() { alpha = null; getNavigation().stop(); }
    }

    /** The rest of the pack forms a ring around a duel and sits down to watch it. */
    class WatchDuelGoal extends Goal {
        private boolean sent;
        WatchDuelGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        // (or it would only be ticked every other tick, and never on the one in ten it looks for)
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return wild() && (packInDuel || ceremony > 0) && duelOpponent == null && duelCenter != null && action() != SUBMIT; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void start() {
            sent = false;
            Vec3 away = position().subtract(duelCenter).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            away = away.normalize().scale(WATCH_RADIUS); List<HarkerEntity> pack = pack();
            for (int i = 0; i < 12; i++) {   // the nearest place in the ring that nobody has taken
                Vec3 at = duelCenter.add(away.yRot((i + 1) / 2 * (i % 2 == 0 ? 0.45F : -0.45F))); seat = at;
                if (pack.stream().noneMatch(h -> h != HarkerEntity.this && h.seat != null && h.seat.distanceToSqr(at) < 6)) return;
            }
        }
        @Override public void tick() {
            if (duelCenter == null) return;
            getLookControl().setLookAt(duelCenter.x, duelCenter.y + 0.8, duelCenter.z);
            // Hysteresis: once seated it stays down unless pushed well away from its seat.
            // A path ends a block short of its goal, more for something this wide: where it ends nearby is good enough.
            double away = position().distanceToSqr(seat);
            if (away > (isWatching() ? 14 : sent && getNavigation().isDone() ? 9 : 2.5)) { entityData.set(WATCHING, false); if (tickCount % 10 == 0) { getNavigation().moveTo(seat.x, seat.y, seat.z, 0.9); sent = true; } }
            else { getNavigation().stop(); entityData.set(WATCHING, true); }
        }
        @Override public void stop() { entityData.set(WATCHING, false); seat = null; }
    }

    /** Patrolling: roam the area the task was given in and stay inside it. */
    class PatrolGoal extends Goal {
        private int cooldown;
        PatrolGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!isTame() || mode() != PATROL || patrolCenter == null || getTarget() != null || isVehicle()) return false;
            if (position().distanceToSqr(Vec3.atBottomCenterOf(patrolCenter)) > PATROL_RADIUS * PATROL_RADIUS) return true;
            return --cooldown <= 0;
        }
        @Override public boolean canContinueToUse() { return isTame() && mode() == PATROL && getTarget() == null && !getNavigation().isDone(); }
        @Override public void start() {
            cooldown = 60 + random.nextInt(100);
            double angle = random.nextDouble() * Math.PI * 2, distance = random.nextDouble() * (PATROL_RADIUS - 2);
            BlockPos goal = BlockPos.containing(patrolCenter.getX() + 0.5 + Math.cos(angle) * distance, patrolCenter.getY(), patrolCenter.getZ() + 0.5 + Math.sin(angle) * distance);
            getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.65);
        }
    }
}
