package net.megonha.ucdm.entity;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.tags.BiomeTags;
import net.minecraft.core.QuartPos;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.Nullable;

/**
 * Tattletoad: a big toad in tank top and jeans that walks upright and lives in villages of huts on stilts in the swamps. It
 * is neutral: hurt one, and every Tattletoad around takes up arms against the same foe, and word of it goes round: none of
 * them sells to whoever did it for a day, unless it is given fish. It carries its weapon on its back and draws it for a
 * fight: a sword it slashes with, an axe it brings down over its head, a bow, or its fists; what it swings only hurts when
 * it goes by. It leaps on its prey, takes little fall damage and swims like a frog. It trades for fish.
 * <p>Each outfit has a trade: fishers (straw hat and vest) fish at the edge of the water, merchants (mantle, cape and bag)
 * keep a stall, welcome customers and sell maps to places of the mod, and warriors (turtle-shell helmet and pauldrons, iron
 * weapons) patrol the village and keep monsters off. Drops sugar cane, lily pads and slimeballs.
 */
public class TattletoadEntity extends PathfinderMob implements Merchant, RangedAttackMob, Npc {
    public static final int PLAIN = 0, FISHER = 1, MERCHANT = 2, WARRIOR = 3, OUTFITS = 4;
    public static final int RESTOCK_TICKS = 6000;
    public static final double GIVE_UP = 28, BOW_RANGE = 15;
    /** What it does with its whole body, one at a time, and the clip of each. */
    public static final int NONE = 0, SLASH = 1, BACKSLASH = 2, CHOP = 3, PUNCH_R = 4, PUNCH_L = 5, LEAP = 6, LAND = 7, HOP_BACK = 8, AIM = 9, SHOOT = 10, DRAW = 11, STOW = 12,
            CAST = 13, REEL = 14, EAT = 15, WAVE = 16, POINT = 17, REFUSE = 18;
    private static final String[] CLIPS = {null, "slash", "backslash", "chop", "punch_r", "punch_l", "leap", "land", "hop_back", "aim", "shoot", "draw", "stow", "cast", "reel", "eat", "wave", "point", "refuse"};
    /** How long each lasts; the leap and the aim go on until something ends them. */
    private static final int[] TICKS = {0, 16, 16, 23, 12, 12, 60, 15, 12, 80, 10, 15, 17, 20, 18, 24, 28, 30, 32};
    /** When the blade, the axe or the fist goes by, when it leaves the ground, and when the weapon changes hands with its back. */
    public static final int SLASH_HIT = 6, CHOP_HIT = 10, PUNCH_HIT = 5, LEAP_OFF = 6, LAND_HIT = 2, DRAWN_AT = 7, STOWED_AT = 8, FULL_DRAW = 20;
    /** How it whiles away the time. */
    public static final int STANDING = 0, SQUAT = 1, FISHING = 2, GOSSIP = 3, OFFER = 4;
    private static final String[] LOOPS = {null, "squat", "fish", "gossip", "offer"};
    /** How far a grudge travels, how long it lasts and how many fish settle it. */
    public static final int GRUDGE_TICKS = 24000, PEACE_FISH = 3;
    public static final double HEARSAY = 32;
    /** How far from its village it goes. */
    public static final int HOME_RADIUS = 26;
    private static final byte CROAK_EVENT = 70;

    private static final EntityDataAccessor<Integer> OUTFIT = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.INT);
    /** The action, and above it a count that tells two of the same apart. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOP = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ARMED = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.BOOLEAN);
    /** What it shows its customer, or the fish it is about to eat. */
    private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Optional<BlockPos>> HOOK = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    @Nullable private Player tradingPlayer;
    @Nullable private MerchantOffers offers;
    private int restock = RESTOCK_TICKS;
    @Nullable private BlockPos home, post;
    private final Map<UUID, Long> grudges = new HashMap<>();
    private final Map<UUID, Integer> paid = new HashMap<>();
    private int actionTicks, calm, strikeWait, leapWait = 40, hopWait, pointWait, waveWait, ware, chatWait = 200;
    private boolean mapAsked, slashedBack;
    @Nullable private TattletoadEntity gossiping;

    public TattletoadEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 10;
        setPathfindingMalus(PathType.WATER, 0);
        setCanPickUpLoot(true);   // only better swords, axes and bows (see wantsToPickUp)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.JUMP_STRENGTH, 0.72)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(NeoForgeMod.SWIM_SPEED, 2.0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OUTFIT, PLAIN); builder.define(ACTION, NONE); builder.define(LOOP, STANDING); builder.define(ARMED, false); builder.define(SHOWN, ItemStack.EMPTY); builder.define(HOOK, Optional.empty());
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeGoal());
        goalSelector.addGoal(2, new BowGoal());
        goalSelector.addGoal(3, new FightGoal());
        goalSelector.addGoal(4, new GoHomeGoal());
        goalSelector.addGoal(5, new GossipGoal());
        goalSelector.addGoal(6, new FishGoal());
        goalSelector.addGoal(6, new KeepStallGoal());
        goalSelector.addGoal(6, new PatrolGoal());
        goalSelector.addGoal(7, new SquatGoal());
        goalSelector.addGoal(8, new RandomStrollGoal(this, 0.56) { @Override public boolean canUse() { return idle() && super.canUse(); } });
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new StandTogetherGoal());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, TattletoadEntity::intruder) { @Override public boolean canUse() { return outfit() == WARRIOR && !isTrading() && super.canUse(); } });
    }
    /** What a warrior keeps off its village: monsters it stands a chance against, but none that blow up, that mind their own business or that belong to someone. */
    static boolean intruder(LivingEntity mob) {
        return mob instanceof Enemy && !(mob instanceof Creeper) && !(mob instanceof NeutralMob) && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) && mob.getMaxHealth() <= 60;
    }

    public int outfit() { return entityData.get(OUTFIT); }
    public void setOutfit(int outfit) { entityData.set(OUTFIT, Mth.clamp(outfit, 0, OUTFITS - 1)); }
    public boolean holdingBow() { return getMainHandItem().getItem() instanceof BowItem; }

    // --- what it is doing ---
    public int action() { return entityData.get(ACTION) & 0xFF; }
    public int loop() { return entityData.get(LOOP); }
    /** Its weapon is in its hand, not on its back. */
    public boolean armed() { return entityData.get(ARMED); }
    public ItemStack shownItem() { return entityData.get(SHOWN); }
    public Optional<BlockPos> hook() { return entityData.get(HOOK); }
    void loop(int loop) { if (loop != loop()) entityData.set(LOOP, loop); }
    void begin(int action) {
        int was = action();
        if (was == DRAW && actionTicks < DRAWN_AT) entityData.set(ARMED, true);
        if (was == AIM && action != AIM) stopUsingItem();
        entityData.set(ACTION, action | (((entityData.get(ACTION) >> 8) + 1) & 0xFFFF) << 8);
        actionTicks = 0;
        if (action == AIM) startUsingItem(InteractionHand.MAIN_HAND);
    }
    /** Nothing to do, nobody to fight and nobody to serve. */
    boolean idle() { return getTarget() == null && !isTrading() && action() == NONE && loop() == STANDING; }
    /** The same, but for what it does to pass the time. */
    boolean calm() { return getTarget() == null && !isTrading() && !isInWater() && (action() == NONE || action() >= CAST) && getLastHurtByMob() == null; }
    private void act() {
        int action = action();
        if (action == NONE) return;
        actionTicks++;
        LivingEntity target = getTarget();
        switch (action) {
            case SLASH, BACKSLASH -> { if (actionTicks == 4) playSound(UCDM.TATTLETOAD_SWING.get(), 0.9F, 1); if (actionTicks == SLASH_HIT) strike(target, 2.5); }
            case CHOP -> { if (actionTicks == 7) playSound(UCDM.TATTLETOAD_SWING.get(), 1, 0.75F); if (actionTicks == CHOP_HIT) strike(target, 2.4); }
            case PUNCH_R, PUNCH_L -> { if (actionTicks == 4) playSound(UCDM.TATTLETOAD_SWING.get(), 0.6F, 1.3F); if (actionTicks == PUNCH_HIT) strike(target, 1.9); }
            case LEAP -> {
                if (actionTicks == LEAP_OFF) {
                    Vec3 way = target != null ? target.position().add(target.getDeltaMovement().multiply(5, 0, 5)).subtract(position()) : getLookAngle().scale(5);
                    double flat = Math.max(0.1, way.horizontalDistance()), push = Mth.clamp((flat - 0.6) / 8.6, 0.2, 0.95), up = 0.58 + Mth.clamp(way.y, 0, 4) * 0.09;
                    setDeltaMovement(way.x / flat * push, up, way.z / flat * push); hasImpulse = true; setOnGround(false);
                    playSound(UCDM.TATTLETOAD_LEAP.get(), 1, 1);
                } else if (actionTicks > LEAP_OFF + 2 && onGround()) { begin(LAND); return; }
                else if (actionTicks > LEAP_OFF + 2 && isInWater()) { begin(NONE); return; }
            }
            case LAND -> {
                if (actionTicks == 1 && level() instanceof ServerLevel server) {
                    BlockState ground = getBlockStateOn();
                    if (!ground.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 24, 0.7, 0.1, 0.7, 0.12);
                    playSound(UCDM.TATTLETOAD_LAND.get(), 1, 1);
                }
                if (actionTicks == LAND_HIT) strike(target, 2.7);
            }
            case HOP_BACK -> {
                if (actionTicks == 2) {
                    Vec3 away = target == null ? getLookAngle().scale(-1) : position().subtract(target.position()); double flat = Math.max(0.1, away.horizontalDistance());
                    setDeltaMovement(away.x / flat * 0.62, 0.4, away.z / flat * 0.62); hasImpulse = true; setOnGround(false); playSound(UCDM.TATTLETOAD_LEAP.get(), 0.6F, 1.3F);
                }
            }
            case DRAW -> { if (actionTicks == DRAWN_AT) { entityData.set(ARMED, true); playSound(UCDM.TATTLETOAD_DRAW.get(), 0.8F, 1); } }
            case STOW -> { if (actionTicks == STOWED_AT) { entityData.set(ARMED, false); playSound(UCDM.TATTLETOAD_DRAW.get(), 0.6F, 0.8F); } }
            case EAT -> {
                if (actionTicks == 5) playSound(UCDM.TATTLETOAD_TONGUE.get(), 1, 1);
                if (actionTicks == 12) playSound(UCDM.TATTLETOAD_GULP.get(), 1, 1);
                if (actionTicks == TICKS[EAT]) entityData.set(SHOWN, ItemStack.EMPTY);
            }
            default -> { }
        }
        if (actionTicks >= TICKS[action]) begin(NONE);
    }
    /** The blade, the axe or the fist goes by: it hurts its foe if that is there, in front of it and in the open. */
    private void strike(@Nullable LivingEntity target, double reach) {
        if (target == null || !target.isAlive() || gap(target) > reach || !facing(target) || !hasLineOfSight(target)) return;
        doHurtTarget(target);
    }
    private boolean facing(LivingEntity target) {
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        if (dx * dx + dz * dz < 1) return true;
        return Math.abs(Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - yBodyRot)) < 65;
    }
    /** From its middle to the nearest side of the other, as the crow flies; much farther above or below its arms, out of reach. */
    double gap(LivingEntity target) {
        AABB box = target.getBoundingBox();
        double dx = Math.max(0, Math.max(box.minX - getX(), getX() - box.maxX)), dz = Math.max(0, Math.max(box.minZ - getZ(), getZ() - box.maxZ));
        return box.minY > getY() + 3 || box.maxY < getY() - 1 ? 99 : Math.sqrt(dx * dx + dz * dz);
    }

    /** Hurt, it turns on the attacker, and every Tattletoad within 16 blocks goes for the same foe. */
    class StandTogetherGoal extends TargetGoal {
        private int lastHurt = Integer.MIN_VALUE;
        StandTogetherGoal() { super(TattletoadEntity.this, true); setFlags(EnumSet.of(Flag.TARGET)); }
        @Override public boolean canUse() {
            LivingEntity attacker = getLastHurtByMob();
            return attacker != null && getLastHurtByMobTimestamp() != lastHurt && canAttack(attacker, TargetingConditions.DEFAULT.ignoreLineOfSight());
        }
        @Override public void start() {
            LivingEntity attacker = getLastHurtByMob();
            lastHurt = getLastHurtByMobTimestamp();
            setTarget(attacker);
            for (TattletoadEntity other : level().getEntitiesOfClass(TattletoadEntity.class, getBoundingBox().inflate(16), t -> t != TattletoadEntity.this))
                if (other.canAttack(attacker)) other.setTarget(attacker);
            super.start();
        }
    }

    // --- fighting hand to hand ---
    /** Straight at its foe, with no stops and no circling; what it swings depends on what it carries. */
    class FightGoal extends Goal {
        private int repath;
        FightGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && !holdingBow(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { setAggressive(true); repath = 0; loop(STANDING); }
        @Override public void stop() { setAggressive(false); getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 40, 40);
            int action = action();
            if (action == LEAP || action == LAND) { getNavigation().stop(); return; }
            double gap = gap(target), reach = reach();
            boolean sees = getSensing().hasLineOfSight(target), swinging = action >= SLASH && action <= PUNCH_L;
            if (!swinging && action == NONE && strikeWait <= 0 && ready() && sees && gap <= reach - 0.35) { swing(); swinging = true; }
            if (action == NONE && !swinging && leapWait <= 0 && onGround() && sees && ready() && gap > 3.5 && gap < 9 && Math.abs(target.getY() - getY()) < 4.5) { leapWait = 90 + getRandom().nextInt(60); getNavigation().stop(); begin(LEAP); return; }
            if (gap < 0.45) { getNavigation().stop(); return; }
            // close by and in the open there is no path to follow: it just goes, stepping into its blows
            if (sees && gap < 4 && Math.abs(target.getY() - getY()) < 1.2) { getNavigation().stop(); getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), swinging ? 0.75 : 1.15); return; }
            if (--repath <= 0 || getNavigation().isDone()) { repath = 5; getNavigation().moveTo(target, 1.15); }
        }
    }
    private boolean ready() { return armed() || getMainHandItem().isEmpty(); }
    private double reach() { return getMainHandItem().isEmpty() ? 1.9 : getMainHandItem().getItem() instanceof AxeItem ? 2.4 : 2.5; }
    private void swing() {
        if (getMainHandItem().getItem() instanceof AxeItem) { begin(CHOP); strikeWait = 28; }
        else if (getMainHandItem().isEmpty()) { begin(getRandom().nextBoolean() ? PUNCH_R : PUNCH_L); strikeWait = 15; }
        else { begin(slashedBack ? SLASH : BACKSLASH); slashedBack = !slashedBack; strikeWait = 20; }
    }

    // --- the bow ---
    /** With a bow in hand, it keeps its distance and shoots, drawing for a second each time; from close by it hops back first. */
    class BowGoal extends Goal {
        private int seeTime, attackTime;
        BowGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && holdingBow(); }
        @Override public void start() { setAggressive(true); loop(STANDING); attackTime = 0; }
        @Override public void stop() { setAggressive(false); seeTime = 0; if (action() == AIM) begin(NONE); getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            boolean sees = getSensing().hasLineOfSight(target);
            seeTime = sees ? Math.max(1, seeTime + 1) : Math.min(-1, seeTime - 1);
            getLookControl().setLookAt(target, 40, 40);
            double distance = distanceTo(target);
            attackTime--;
            if (distance <= BOW_RANGE && seeTime > 0) getNavigation().stop(); else if (tickCount % 8 == 0 || getNavigation().isDone()) getNavigation().moveTo(target, 1.0);
            if (distance < 4.5 && hopWait <= 0 && onGround() && ready() && (action() == NONE || action() == AIM && actionTicks < FULL_DRAW - 4) && roomBehind(target)) { hopWait = 50; begin(HOP_BACK); return; }
            if (action() == AIM) {
                if (seeTime < -30) begin(NONE);
                else if (sees && actionTicks >= FULL_DRAW) { performRangedAttack(target, 1); begin(SHOOT); attackTime = 20; }
            } else if (action() == NONE && ready() && attackTime <= 0 && sees && distance <= BOW_RANGE + 4) begin(AIM);
        }
    }
    /** There is floor where a hop back would take it. */
    private boolean roomBehind(LivingEntity target) {
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        for (int i = 1; i <= 4; i++) {
            BlockPos spot = BlockPos.containing(position().add(away.scale(i)));
            if (!level().getBlockState(spot.above()).getCollisionShape(level(), spot.above()).isEmpty()) return false;
            if (i >= 2 && level().getBlockState(spot.below()).getCollisionShape(level(), spot.below()).isEmpty() && level().getBlockState(spot.below(2)).getCollisionShape(level(), spot.below(2)).isEmpty()) return false;
        }
        return true;
    }
    /** An arrow as strong as one shot by a skeleton that drew its bow all the way. */
    @Override public void performRangedAttack(LivingEntity target, float power) {
        ItemStack bow = getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), power, bow);
        Vec3 ahead = target.getDeltaMovement().multiply(1, 0, 1).scale(Math.min(8, distanceTo(target) / 2));
        double dx = target.getX() + ahead.x - getX(), dy = target.getY(0.4) - arrow.getY(), dz = target.getZ() + ahead.z - getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + flat * 0.125, dz, 2, 8 - level().getDifficulty().getId() * 2);
        playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (getRandom().nextFloat() * 0.4F + 0.8F));
        level().addFreshEntity(arrow);
    }

    // --- home ---
    public void settle(BlockPos home, @Nullable BlockPos post) { this.home = home; this.post = post; restrictTo(home, HOME_RADIUS); }
    @Nullable public BlockPos home() { return home; }
    @Nullable public BlockPos post() { return post; }
    /** Too far from its village, and with nobody to fight, it goes back. */
    class GoHomeGoal extends Goal {
        private int repath;
        GoHomeGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return home != null && getTarget() == null && !isTrading() && !home.closerToCenterThan(position(), HOME_RADIUS); }
        @Override public boolean canContinueToUse() { return home != null && getTarget() == null && !isTrading() && !home.closerToCenterThan(position(), HOME_RADIUS * 0.5); }
        @Override public void start() { repath = 0; loop(STANDING); }
        @Override public void stop() { getNavigation().stop(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (--repath > 0 && !getNavigation().isDone()) return;
            repath = 40;
            Vec3 there = Vec3.atBottomCenterOf(home).add(2, 1, 0);
            if (distanceToSqr(there) < 24 * 24 && getNavigation().moveTo(there.x, there.y, there.z, 0.85)) return;
            Vec3 step = DefaultRandomPos.getPosTowards(TattletoadEntity.this, 14, 7, there, Mth.HALF_PI);
            if (step != null) getNavigation().moveTo(step.x, step.y, step.z, 0.85);
        }
    }

    // --- the trades ---
    /** Fishers squat at the edge of the water, cast their line, wait for a bite and eat the catch. */
    class FishGoal extends Goal {
        private int wait = 60, left, bite, late;
        private BlockPos spot, water;
        private ItemStack fish = ItemStack.EMPTY;
        FishGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            if (outfit() != FISHER || !idle() || !onGround() || --wait > 0) return false;
            wait = 40;
            return find();
        }
        private boolean find() {
            BlockPos from = home != null && home.closerToCenterThan(position(), HOME_RADIUS) ? home : blockPosition();
            for (int i = 0; i < 40; i++) {
                boolean pier = post != null && i < 20;   // its own pier first
                BlockPos at = pier ? post.offset(getRandom().nextInt(3) - 1, 1, getRandom().nextInt(3) - 1) : from.offset(getRandom().nextInt(29) - 14, 3, getRandom().nextInt(29) - 14);
                for (int down = 0; down < 8 && level().getBlockState(at.below()).getCollisionShape(level(), at.below()).isEmpty() && level().getFluidState(at.below()).isEmpty(); down++) at = at.below();
                if (!level().getBlockState(at.below()).isFaceSturdy(level(), at.below(), Direction.UP) || !level().noCollision(getType().getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)) || level().containsAnyLiquid(new AABB(at))) continue;
                BlockPos found = waterFrom(at);
                if (found != null) { spot = at; water = found; return true; }
            }
            return false;
        }
        /** Open water a few blocks out from there and not far below, with nothing in the way of the line. */
        @Nullable private BlockPos waterFrom(BlockPos at) {
            for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(getRandom())) for (int out = 2; out <= 5; out++) for (int down = 1; down <= 6; down++) {
                BlockPos pos = at.relative(side, out).below(down);
                if (!level().getFluidState(pos).is(FluidTags.WATER) || !level().getBlockState(pos.above()).isAir()) continue;
                Vec3 rod = Vec3.atBottomCenterOf(at).add(side.getStepX() * 1.2, 1.7, side.getStepZ() * 1.2);
                if (level().clip(new ClipContext(rod, Vec3.atCenterOf(pos).add(0, 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, TattletoadEntity.this)).getType() == HitResult.Type.MISS) return pos;
            }
            return null;
        }
        @Override public void start() { left = 2 + getRandom().nextInt(3); bite = 0; late = 0; getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.7); }
        @Override public boolean canContinueToUse() { return left > 0 && getTarget() == null && !isTrading() && getLastHurtByMob() == null; }
        @Override public void stop() { getNavigation().stop(); entityData.set(HOOK, Optional.empty()); if (loop() == FISHING) loop(STANDING); if (action() == CAST || action() == REEL) begin(NONE); wait = 400 + getRandom().nextInt(400); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (loop() != FISHING) {
                if (action() != NONE) return;
                if (spot.closerToCenterThan(position(), 0.9) || getNavigation().isDone() && spot.closerToCenterThan(position(), 1.8)) { getNavigation().stop(); loop(FISHING); begin(CAST); }
                else if (++late > 600) left = 0;   // it walks slowly, and the spot may be across the pond
                else if (getNavigation().isDone() && late % 10 == 0) getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.7);
                return;
            }
            Vec3 at = Vec3.atCenterOf(water);
            getLookControl().setLookAt(at.x, getEyeY() - 0.6, at.z, 30, 30); getNavigation().stop();
            float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 15)); yBodyRot = getYRot();
            if (!level().getFluidState(water).is(FluidTags.WATER)) { left = 0; return; }
            ServerLevel server = (ServerLevel) level();
            if (action() == CAST) {
                if (actionTicks == 9) playSound(SoundEvents.FISHING_BOBBER_THROW, 0.6F, 0.7F);
                if (actionTicks == 12) { entityData.set(HOOK, Optional.of(water)); server.sendParticles(ParticleTypes.SPLASH, at.x, water.getY() + 1, at.z, 8, 0.1, 0, 0.1, 0.05); bite = 90 + getRandom().nextInt(200); }
            } else if (action() == REEL) {
                if (actionTicks == 4) { fish = new ItemStack(fishes(getRandom())); entityData.set(SHOWN, fish); }
                if (actionTicks == TICKS[REEL] - 1) entityData.set(HOOK, Optional.empty());
            } else if (action() == NONE) {
                if (!fish.isEmpty()) { fish = ItemStack.EMPTY; left--; loop(STANDING); begin(EAT); late = 0; return; }
                if (hook().isEmpty()) begin(CAST);
                else if (--bite <= 0) { server.sendParticles(ParticleTypes.FISHING, at.x, water.getY() + 1, at.z, 12, 0.2, 0, 0.2, 0.1); server.sendParticles(ParticleTypes.BUBBLE, at.x, water.getY() + 0.9, at.z, 8, 0.2, 0, 0.2, 0.1); playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.5F, 1); begin(REEL); }
            }
        }
    }
    static Item fishes(RandomSource random) { int roll = random.nextInt(10); return roll < 5 ? Items.COD : roll < 8 ? Items.SALMON : Items.TROPICAL_FISH; }

    /** Merchants spend the day at their stall, looking at whoever comes and waving them over. */
    class KeepStallGoal extends Goal {
        private int wait, time;
        KeepStallGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (outfit() != MERCHANT || home == null || !idle() || !level().isDay() || --wait > 0) return false;
            return home.closerToCenterThan(position(), HOME_RADIUS);
        }
        @Override public void start() { time = 600 + getRandom().nextInt(900); go(); }
        private BlockPos stall() { return post != null ? post : home.above().relative(Direction.NORTH, 2); }
        private void go() { BlockPos at = stall(); getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.7); }
        @Override public boolean canContinueToUse() { return time > 0 && getTarget() == null && !isTrading() && level().isDay() && getLastHurtByMob() == null; }
        @Override public void stop() { getNavigation().stop(); wait = 100 + getRandom().nextInt(200); }
        @Override public void tick() {
            time -= 2;
            if (!stall().closerToCenterThan(position(), 1.6)) { if (getNavigation().isDone()) go(); return; }
            Player customer = level().getNearestPlayer(TattletoadEntity.this, 10);
            if (customer != null) getLookControl().setLookAt(customer, 20, 20);
            else if (post != null) getLookControl().setLookAt(home.getX() + 0.5, getEyeY(), home.getZ() + 0.5, 10, 10);
        }
    }
    /** Warriors do their rounds: the platform, the boardwalks and the huts, one after the other. */
    class PatrolGoal extends Goal {
        private static final int[] STOPS = {3, 8, 13};
        private int wait = 40, late;
        PatrolGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return outfit() == WARRIOR && home != null && idle() && --wait <= 0 && home.closerToCenterThan(position(), HOME_RADIUS); }
        @Override public void start() {
            late = 0;
            BlockPos to = home.relative(Direction.Plane.HORIZONTAL.getRandomDirection(getRandom()), STOPS[getRandom().nextInt(3)]).above();
            getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0.72);
        }
        @Override public boolean canContinueToUse() { return !getNavigation().isDone() && ++late < 150 && getTarget() == null && !isTrading(); }
        @Override public void stop() { getNavigation().stop(); wait = 20 + getRandom().nextInt(50); }
    }
    /** On its heels with its hands on the ground, like any toad; more often at night. */
    class SquatGoal extends Goal {
        private int time;
        SquatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP)); }
        @Override public boolean canUse() { return idle() && onGround() && !isInWater() && getRandom().nextInt(level().isDay() ? 260 : 90) == 0; }
        @Override public void start() { time = 60 + getRandom().nextInt(120); getNavigation().stop(); loop(SQUAT); }
        @Override public boolean canContinueToUse() { return --time > 0 && calm(); }
        @Override public void stop() { if (loop() == SQUAT) loop(STANDING); }
    }

    // --- the grapevine ---
    /** Two of them with nothing better to do put their heads together, and each learns whom the other has a grudge against. */
    class GossipGoal extends Goal {
        private int time, late;
        GossipGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() {
            if (gossiping != null && (!gossiping.isAlive() || gossiping.gossiping != TattletoadEntity.this)) gossiping = null;   // gone before the chat began
            if (gossiping != null) return idle();
            if (!idle() || !onGround() || chatWait > 0) return false;
            chatWait = 60;
            if (getRandom().nextInt(3) != 0) return false;
            for (TattletoadEntity other : level().getEntitiesOfClass(TattletoadEntity.class, getBoundingBox().inflate(9, 2, 9), t -> t != TattletoadEntity.this && t.idle() && t.onGround() && t.gossiping == null && hasLineOfSight(t))) {
                gossiping = other; other.gossiping = TattletoadEntity.this; return true;
            }
            return false;
        }
        @Override public void start() { time = 120; late = 0; }
        @Override public boolean canContinueToUse() { return gossiping != null && gossiping.isAlive() && gossiping.gossiping == TattletoadEntity.this && time > 0 && late < 160 && getTarget() == null && !isTrading() && getLastHurtByMob() == null; }
        @Override public void stop() {
            if (gossiping != null) { if (time <= 0) hear(gossiping); if (gossiping.gossiping == TattletoadEntity.this && time > 0) gossiping.gossiping = null; }
            gossiping = null; chatWait = 900 + getRandom().nextInt(900); getNavigation().stop(); if (loop() == GOSSIP) loop(STANDING);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            if (gossiping == null) { getNavigation().stop(); return; }   // the other one left: every other tick comes without asking whether it goes on
            getLookControl().setLookAt(gossiping, 30, 30);
            double apart = distanceTo(gossiping);
            if (loop() != GOSSIP) {
                late++;
                if (apart < 1.9) { getNavigation().stop(); loop(GOSSIP); }
                else if (late % 10 == 1) getNavigation().moveTo(gossiping, 0.6);
                return;
            }
            getNavigation().stop(); time--;
            float yaw = (float) (Mth.atan2(gossiping.getZ() - getZ(), gossiping.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 12)); yBodyRot = getYRot();
            if (time % 24 == (getId() % 2) * 12) playSound(UCDM.TATTLETOAD_GOSSIP.get(), 0.5F, 0.9F + getRandom().nextFloat() * 0.3F);
        }
    }
    void gossipWith(TattletoadEntity other) { gossiping = other; other.gossiping = this; }
    boolean isGossiping() { return gossiping != null; }
    private void hear(TattletoadEntity other) {
        other.grudges.forEach((who, until) -> grudges.merge(who, until, Math::max));
        grudges.forEach((who, until) -> other.grudges.merge(who, until, Math::max));
    }
    /** Whether that player has a bad name with it. */
    public boolean holdsGrudge(Player player) { Long until = grudges.get(player.getUUID()); return until != null && until > level().getGameTime(); }
    private List<TattletoadEntity> neighbours() { return level().getEntitiesOfClass(TattletoadEntity.class, getBoundingBox().inflate(HEARSAY)); }
    /** It tells on whoever hurt it: everyone within earshot knows at once, and those farther off hear of it later. */
    private void tell(Player culprit) {
        for (TattletoadEntity toad : neighbours()) { toad.grudges.put(culprit.getUUID(), level().getGameTime() + GRUDGE_TICKS); toad.paid.remove(culprit.getUUID()); }
    }
    /** Enough fish and all is forgiven, by every one of them that is near. */
    private void appease(Player player, ItemStack gift) {
        int given = paid.getOrDefault(player.getUUID(), 0) + 1;
        entityData.set(SHOWN, gift.copyWithCount(1)); gift.consume(1, player);
        loop(STANDING); begin(EAT);
        for (TattletoadEntity toad : neighbours()) {
            if (given < PEACE_FISH) { toad.paid.put(player.getUUID(), given); continue; }
            toad.grudges.remove(player.getUUID()); toad.paid.remove(player.getUUID());
            if (toad.getTarget() == player) toad.setTarget(null);
            if (toad.getLastHurtByMob() == player) toad.setLastHurtByMob(null);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, toad.getX(), toad.getY(1.05), toad.getZ(), 6, 0.3, 0.2, 0.3, 0);
        }
        player.displayClientMessage(given < PEACE_FISH ? Component.translatable("message.ucdm.tattletoad.more_fish", PEACE_FISH - given) : Component.translatable("message.ucdm.tattletoad.forgiven"), true);
    }

    // --- jumping and swimming ---
    /** Big legs: falls hurt it only past 5 blocks. */
    @Override protected int calculateFallDamage(float distance, float multiplier) { return super.calculateFallDamage(distance, multiplier) - 3; }
    @Override public void jumpFromGround() { super.jumpFromGround(); playSound(UCDM.TATTLETOAD_LEAP.get(), 0.4F, 1.1F); }
    /** It floats low in the water, its head out and its body under, like a swimming frog (vanilla mobs float at 0.4). */
    @Override public double getFluidJumpThreshold() { return getBbHeight() * 0.6; }
    /** Swimming for real: water up past its waist, not wading through a puddle or stepping along the bottom. */
    public boolean deepInWater() { return isInWater() && getFluidHeight(FluidTags.WATER) > getBbHeight() * 0.5; }

    // --- never fighting each other ---
    /** A stray arrow or swing from another Tattletoad does it no harm, so a fight never breaks out among them. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof TattletoadEntity && source.getEntity() != this) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) { if (source.getEntity() instanceof Player player) tell(player); if (loop() != STANDING) loop(STANDING); if (action() >= CAST) begin(NONE); }
        return hurt;
    }
    @Override public boolean canAttack(LivingEntity target) { return !(target instanceof TattletoadEntity) && super.canAttack(target); }

    // --- picking up better weapons ---
    /** Swords, axes and bows lying around, when they are better than the one it has. */
    @Override public boolean wantsToPickUp(ItemStack stack) { return weaponScore(stack) > 0 && canReplaceCurrentItem(stack, getMainHandItem()); }
    @Override protected boolean canReplaceCurrentItem(ItemStack candidate, ItemStack current) {
        double score = weaponScore(candidate);
        if (score <= 0) return false;
        double now = weaponScore(current);
        if (now <= 0) return true;   // empty-handed, or holding something that is not a weapon
        boolean bow = candidate.getItem() instanceof BowItem, holdsBow = current.getItem() instanceof BowItem;
        return bow == holdsBow && score > now + 1e-3;   // a better bow for a bow, a better blade for a blade
    }
    /**
     * How good a weapon is, 0 for anything that is not a sword, an axe or a bow: a blade by the damage it deals, a bow
     * by its enchantments; each enchantment level adds half a point and wear takes up to one point off.
     */
    public static double weaponScore(ItemStack stack) {
        Item item = stack.getItem();
        boolean blade = item instanceof SwordItem || item instanceof AxeItem;
        if (stack.isEmpty() || !blade && !(item instanceof BowItem)) return 0;
        double[] damage = {0};
        if (blade) stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) damage[0] += modifier.amount();
        });
        double score = blade ? 1 + damage[0] : 5;
        for (var entry : stack.getEnchantments().entrySet()) score += 0.5 * entry.getIntValue();
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) score -= (double) stack.getDamageValue() / stack.getMaxDamage();
        return Math.max(0.01, score);
    }

    // --- outfits and weapons ---
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        RandomSource random = level.getRandom();
        int roll = random.nextInt(10);
        dress(roll < 4 ? PLAIN : roll < 6 ? FISHER : roll < 8 ? MERCHANT : WARRIOR, random, difficulty);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Gives it an outfit and a weapon to go with it. */
    public void dress(int outfit, RandomSource random, DifficultyInstance difficulty) { setOutfit(outfit); populateDefaultEquipmentSlots(random, difficulty); }
    /** A sword, an axe or a bow; warriors always carry iron. */
    @Override protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        boolean iron = outfit() == WARRIOR || random.nextInt(3) == 0;
        Item weapon = switch (random.nextInt(3)) {
            case 0 -> iron ? Items.IRON_SWORD : Items.STONE_SWORD;
            case 1 -> iron ? Items.IRON_AXE : Items.STONE_AXE;
            default -> Items.BOW;
        };
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
    }

    // --- trading ---
    /** A player who is not its foe opens its wares with an empty hand or any item but a spawn egg; one with a bad name is turned away, but may pay in fish. */
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof SpawnEggItem || !isAlive() || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (holdsGrudge(player)) {
            if (isFish(stack)) { if (action() != EAT && action() != LEAP) appease(player, stack); return InteractionResult.CONSUME; }
            player.displayClientMessage(Component.translatable("message.ucdm.tattletoad.grudge", PEACE_FISH), true);
            if (getTarget() != player) turnAway(player);
            return InteractionResult.CONSUME;
        }
        if (isTrading() || getTarget() != null) { turnAway(player); return InteractionResult.CONSUME; }
        getOffers(); askForMap();
        if (getOffers().isEmpty()) return InteractionResult.CONSUME;
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
        return InteractionResult.CONSUME;
    }
    public static boolean isFish(ItemStack stack) { return stack.is(Items.COD) || stack.is(Items.SALMON) || stack.is(Items.TROPICAL_FISH); }
    private void turnAway(Player player) {
        getLookControl().setLookAt(player, 60, 60);
        if (action() == NONE && getTarget() == null) begin(REFUSE);
        playSound(UCDM.TATTLETOAD_ANGRY.get(), 0.8F, 1);
        ((ServerLevel) level()).sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY(1.05), getZ(), 3, 0.3, 0.1, 0.3, 0);
    }
    /** Trading, it stands still, holds its wares out to its customer one after the other; it shuts its stall the moment it has a foe. */
    class TradeGoal extends Goal {
        TradeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return tradingPlayer != null && getTarget() == null; }
        @Override public void start() { getNavigation().stop(); loop(OFFER); ware = 0; }
        @Override public void stop() { if (loop() == OFFER) loop(STANDING); if (action() != EAT) entityData.set(SHOWN, ItemStack.EMPTY); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            getNavigation().stop();
            if (tradingPlayer != null) getLookControl().setLookAt(tradingPlayer, 30, 30);
            if (action() == EAT || offers == null || offers.isEmpty()) return;
            if (ware++ % 50 == 0 || shownItem().isEmpty()) entityData.set(SHOWN, offers.get(ware / 50 % offers.size()).getResult().copyWithCount(1));
        }
    }
    public boolean isTrading() { return tradingPlayer != null; }
    @Override public void setTradingPlayer(@Nullable Player player) { tradingPlayer = player; }
    @Nullable @Override public Player getTradingPlayer() { return tradingPlayer; }
    @Override public MerchantOffers getOffers() {
        if (offers == null) { offers = new MerchantOffers(); stock(offers, random, outfit()); }
        return offers;
    }
    /** How many wares each has: four that any of them may sell and, with a trade, some of its own. */
    public static final int COMMON_WARES = 5, OWN_WARES = 3;
    /**
     * Its wares, all for fish: the common ones (stone and iron blades, bows, arrows and what grows in the swamp) and, for those
     * with a trade, some of that trade's; merchants always have the diamond sword and axe, and a map besides (see {@link #askForMap}).
     */
    public static void stock(MerchantOffers offers, RandomSource random, int outfit) {
        pick(offers, random, COMMON_WARES, List.of(
                offer(Items.COD, 2, Items.STONE_SWORD, 1), offer(Items.SALMON, 2, Items.STONE_AXE, 1),
                offer(Items.COD, 5, Items.IRON_SWORD, 1), offer(Items.SALMON, 4, Items.IRON_AXE, 1),
                offer(Items.COD, 4, Items.BOW, 1), offer(Items.SALMON, 1, Items.ARROW, 8), offer(Items.TROPICAL_FISH, 1, Items.ARROW, 16),
                offer(Items.COD, 1, Items.LILY_PAD, 4), offer(Items.COD, 1, Items.SUGAR_CANE, 4), offer(Items.SALMON, 1, Items.SLIME_BALL, 2),
                offer(Items.COD, 1, Items.CLAY_BALL, 8), offer(Items.COD, 1, Items.MANGROVE_PROPAGULE, 2)));
        switch (outfit) {
            case FISHER -> pick(offers, random, OWN_WARES, List.of(
                    offer(Items.COD, 2, Items.FISHING_ROD, 1), offer(Items.SALMON, 3, Items.BUCKET, 1), offer(Items.COD, 1, Items.DRIED_KELP, 8), offer(Items.SALMON, 1, Items.INK_SAC, 4),
                    offer(Items.TROPICAL_FISH, 3, Items.NAUTILUS_SHELL, 1), offer(Items.SALMON, 6, Items.OAK_CHEST_BOAT, 1), offer(Items.TROPICAL_FISH, 2, Items.PRISMARINE_CRYSTALS, 4)));
            case MERCHANT -> {
                offers.add(offer(Items.SALMON, 13, Items.DIAMOND_SWORD, 1)); offers.add(offer(Items.COD, 15, Items.DIAMOND_AXE, 1));
                pick(offers, random, 2, List.of(
                        offer(Items.TROPICAL_FISH, 3, Items.ENDER_PEARL, 2), offer(Items.SALMON, 2, Items.VERDANT_FROGLIGHT, 2), offer(Items.SALMON, 2, Items.OCHRE_FROGLIGHT, 2), offer(Items.SALMON, 2, Items.PEARLESCENT_FROGLIGHT, 2),
                        offer(Items.COD, 8, Items.SADDLE, 1), offer(Items.TROPICAL_FISH, 4, Items.NAME_TAG, 1), offer(Items.COD, 6, Items.SPYGLASS, 1), offer(Items.SALMON, 3, Items.EXPERIENCE_BOTTLE, 3)));
            }
            case WARRIOR -> pick(offers, random, OWN_WARES, List.of(
                    offer(Items.COD, 3, Items.SHIELD, 1), offer(Items.SALMON, 4, Items.CROSSBOW, 1), offer(Items.COD, 5, Items.IRON_HELMET, 1), offer(Items.SALMON, 7, Items.IRON_CHESTPLATE, 1),
                    offer(Items.COD, 6, Items.IRON_LEGGINGS, 1), offer(Items.COD, 4, Items.IRON_BOOTS, 1), offer(Items.TROPICAL_FISH, 5, Items.TURTLE_HELMET, 1), offer(Items.TROPICAL_FISH, 1, Items.SPECTRAL_ARROW, 8)));
            default -> { }
        }
    }
    private static void pick(MerchantOffers offers, RandomSource random, int count, List<MerchantOffer> from) {
        List<MerchantOffer> wares = new ArrayList<>(from);
        Util.shuffle(wares, random);
        offers.addAll(wares.subList(0, count));
    }
    private static MerchantOffer offer(Item fish, int count, Item ware, int wares) {
        return new MerchantOffer(new ItemCost(fish, count), Optional.empty(), new ItemStack(ware, wares), 6, 2, 0.05F);
    }

    /** The places a merchant has heard of, as {@code /ucdm locate} calls them. */
    public static final List<String> RUMOURS = List.of("mogger_den", "vankyu_cave", "maximus_lab", "vortex_lab", "mothok_cave", "black_fire_cave", "chupacabra_den");
    public static final int MAP_PRICE = 6;
    /** A merchant's map to one of those places: looking for it takes a while, so it is done away from the server's thread and joins its wares when ready. */
    void askForMap() {
        if (mapAsked || outfit() != MERCHANT || !(level() instanceof ServerLevel server) || server.dimension() != Level.OVERWORLD) return;
        mapAsked = true;
        String place = RUMOURS.get(getRandom().nextInt(RUMOURS.size()));
        CaveLocator.find(server, blockPosition(), place).thenApplyAsync(found -> found == null ? null : new Sketch(found, waters(server, found)), Util.backgroundExecutor()).whenCompleteAsync((sketch, error) -> {
            if (error != null || sketch == null || !isAlive()) { mapAsked = false; return; }
            getOffers().add(new MerchantOffer(new ItemCost(Items.SALMON, MAP_PRICE), Optional.empty(), rumourMap(server, sketch.to(), place, sketch.water()), 1, 6, 0.05F));
        }, server.getServer());
    }
    private record Sketch(BlockPos to, boolean[] water) { }
    private static final int MAP_SCALE = 2, MAP_SIDE = 128;
    /** Where there is water on the map around that place. It asks the world generator, not the chunks, so it can be done away from the server's thread. */
    public static boolean[] waters(ServerLevel level, BlockPos to) {
        int block = 1 << MAP_SCALE, side = MAP_SIDE * block;
        int west = Mth.floor((to.getX() + 64.0) / side) * side - 64, north = Mth.floor((to.getZ() + 64.0) / side) * side - 64;
        var biomes = level.getChunkSource().getGenerator().getBiomeSource(); var sampler = level.getChunkSource().randomState().sampler();
        boolean[] water = new boolean[MAP_SIDE * MAP_SIDE];
        for (int z = 0; z < MAP_SIDE; z++) for (int x = 0; x < MAP_SIDE; x++)
            water[z * MAP_SIDE + x] = biomes.getNoiseBiome(QuartPos.fromBlock(west + x * block), 0, QuartPos.fromBlock(north + z * block), sampler).is(BiomeTags.WATER_ON_MAP_OUTLINES);
        return water;
    }
    /** An explorer's map of that place, crossed in red, with its waters sketched in as on the game's own ones. */
    public static ItemStack rumourMap(ServerLevel level, BlockPos to, String place, boolean[] water) {
        ItemStack map = MapItem.create(level, to.getX(), to.getZ(), (byte) MAP_SCALE, true, true);
        MapItemSavedData data = MapItem.getSavedData(map, level);
        for (int x = 1; x < MAP_SIDE - 1; x++) for (int z = 1; z < MAP_SIDE - 1; z++) {
            int around = 0;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if ((i != 0 || j != 0) && water[(z + j) * MAP_SIDE + x + i]) around++;
            MapColor ink = MapColor.NONE; MapColor.Brightness shade = MapColor.Brightness.LOWEST;
            if (water[z * MAP_SIDE + x]) {
                if (around < 8) { ink = MapColor.COLOR_ORANGE; shade = around > 5 ? MapColor.Brightness.NORMAL : around > 1 ? MapColor.Brightness.LOW : MapColor.Brightness.LOWEST; }
                else if (z % 2 == 0) { ink = MapColor.COLOR_ORANGE; int wave = (x + (int) (Mth.sin(z) * 7)) / 8 % 5; shade = wave == 2 ? MapColor.Brightness.HIGH : wave == 1 || wave == 3 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW; }
            } else if (around > 0) { ink = MapColor.COLOR_BROWN; if (around > 3) shade = MapColor.Brightness.NORMAL; }
            if (ink != MapColor.NONE) data.setColor(x, z, ink.getPackedId(shade));
        }
        MapItemSavedData.addTargetDecoration(map, to, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("item.ucdm.rumour_map." + place));
        return map;
    }

    @Override public void overrideOffers(MerchantOffers offers) { }
    /** Sold: its tongue snatches the fish out of the customer's hand. */
    @Override public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        ambientSoundTime = -getAmbientSoundInterval();
        if (level() instanceof ServerLevel server) {
            server.addFreshEntity(new ExperienceOrb(server, getX(), getY() + 0.5, getZ(), offer.getXp()));
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(1.05), getZ(), 5, 0.3, 0.2, 0.3, 0);
            if (action() != EAT) { entityData.set(SHOWN, offer.getBaseCostA().copyWithCount(1)); begin(EAT); }
        }
    }
    /** What the fish on the counter would buy is what it holds out. */
    @Override public void notifyTradeUpdated(ItemStack stack) {
        if (level().isClientSide || stack.isEmpty()) return;
        playSound(UCDM.TATTLETOAD_HAPPY.get(), 0.7F, 1);
        if (action() != EAT) { entityData.set(SHOWN, stack.copyWithCount(1)); ware = 1; }
    }
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) { }
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return UCDM.TATTLETOAD_HAPPY.get(); }
    @Override public boolean isClientSide() { return level().isClientSide; }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator()))) { setTarget(null); target = null; }
        if (tradingPlayer != null && (target != null || !tradingPlayer.isAlive() || distanceToSqr(tradingPlayer) > 64)) {
            Player customer = tradingPlayer;
            setTradingPlayer(null);
            customer.closeContainer();
        }
        if (--restock <= 0) { restock = RESTOCK_TICKS; if (offers != null) offers.forEach(MerchantOffer::resetUses); }
        strikeWait--; leapWait--; hopWait--; pointWait--; waveWait--; chatWait--;
        act();
        // the weapon comes off its back for a fight, and goes back once it has calmed down
        boolean weapon = !getMainHandItem().isEmpty();
        if (target != null) { calm = 0; if (weapon && !armed() && (action() == NONE || action() >= CAST)) { loop(STANDING); begin(DRAW); } }
        else if (++calm > 60 && armed() && action() == NONE) { if (weapon) begin(STOW); else entityData.set(ARMED, false); }
        if (tickCount % 10 == 0) people();
        // at night the whole village croaks, all on the same beat
        if (!level().isDay() && (level().getGameTime() + (getId() % 3) * 7L) % 100 == 0 && getTarget() == null && getRandom().nextInt(4) != 0) { level().broadcastEntityEvent(this, CROAK_EVENT); playSound(UCDM.TATTLETOAD_CHORUS.get(), 0.7F, 0.9F + (getId() % 5) * 0.06F); }
    }
    /** It points out whoever has a bad name with it, and a merchant waves at everyone else. */
    private void people() {
        if (!idle() || isInWater()) return;
        Player player = level().getNearestPlayer(this, 10);
        if (player == null || !hasLineOfSight(player)) return;
        if (holdsGrudge(player)) {
            if (pointWait > 0) return;
            pointWait = 300 + getRandom().nextInt(300); begin(POINT); playSound(UCDM.TATTLETOAD_ANGRY.get(), 1, 1);
        } else if (outfit() == MERCHANT && waveWait <= 0) { askForMap(); waveWait = 1200; begin(WAVE); playSound(UCDM.TATTLETOAD_HAPPY.get(), 0.8F, 1); }
        else return;
        getNavigation().stop(); getLookControl().setLookAt(player, 90, 60);
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        if (tradingPlayer != null) { tradingPlayer.closeContainer(); tradingPlayer = null; }
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    /** Its body turns with its head while it strikes, serves or tells on someone, so that its arms go where it looks. */
    @Override protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override public void clientTick() {
                if (action() != NONE && action() != EAT || isAggressive() || loop() == OFFER) { yBodyRot = Mth.approachDegrees(yBodyRot, yHeadRot, 25); }
                else super.clientTick();
            }
        };
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Outfit", outfit());
        tag.putInt("UcdmRestock", restock);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (post != null) tag.put("Post", NbtUtils.writeBlockPos(post));
        ListTag names = new ListTag();
        grudges.forEach((who, until) -> { if (until > level().getGameTime()) { CompoundTag name = new CompoundTag(); name.putUUID("Who", who); name.putLong("Until", until); names.add(name); } });
        if (!names.isEmpty()) tag.put("Grudges", names);
        if (offers != null && !offers.isEmpty())
            tag.put("Offers", MerchantOffers.CODEC.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), offers).getOrThrow());
        tag.putBoolean("MapSold", mapAsked && offers != null && offers.stream().anyMatch(offer -> offer.getResult().is(Items.FILLED_MAP)));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setOutfit(tag.getInt("Outfit"));
        if (tag.contains("UcdmRestock")) restock = tag.getInt("UcdmRestock");
        post = NbtUtils.readBlockPos(tag, "Post").orElse(null);
        NbtUtils.readBlockPos(tag, "Home").ifPresentOrElse(at -> settle(at, post), () -> { if (isPersistenceRequired()) settle(blockPosition(), null); });   // the villagers from before 0.82.0 never kept theirs
        grudges.clear();
        for (Tag entry : tag.getList("Grudges", Tag.TAG_COMPOUND)) if (entry instanceof CompoundTag name) grudges.put(name.getUUID("Who"), name.getLong("Until"));
        if (tag.contains("Offers"))
            MerchantOffers.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("Offers")).result().ifPresent(loaded -> offers = loaded);
        mapAsked = tag.getBoolean("MapSold");
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.TATTLETOAD_CROAK.get(); }
    @Override public int getAmbientSoundInterval() { return 160; }
    @Override public void playAmbientSound() {
        if (!level().isClientSide) level().broadcastEntityEvent(this, CROAK_EVENT);
        super.playAmbientSound();
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UCDM.TATTLETOAD_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return UCDM.TATTLETOAD_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(UCDM.TATTLETOAD_STEP.get(), 0.5F, 0.9F + getRandom().nextFloat() * 0.2F); }

    // --- how it looks, on the client ---
    /** Blocks it covers in one round of its walk and of its run. */
    public static final float WALK_STRIDE = 0.8F, RUN_STRIDE = 1.813F;
    private int shown, faded, shownAt, fadedFor, croakAt = -100, blinkAt = 40, eyeAt;
    private float fade = 1, fadeO = 1, air, airO, swim, swimO, pace, paceO, gait, gaitO, stride, strideO, loopWeight, loopWeightO;
    private int loopShown, loopAt;
    /** Where each eye looks, on its own: right and left, across and up. */
    private final float[] eyes = new float[4], eyesO = new float[4], eyesTo = new float[4];

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!ACTION.equals(key) || !level().isClientSide) return;
        faded = shown; fadedFor = tickCount - shownAt; shown = action(); shownAt = tickCount; fade = fadeO = 0;
    }
    @Override public void handleEntityEvent(byte id) { if (id == CROAK_EVENT) croakAt = tickCount; else super.handleEntityEvent(id); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        fadeO = fade; airO = air; swimO = swim; paceO = pace; gaitO = gait; strideO = stride; loopWeightO = loopWeight; System.arraycopy(eyes, 0, eyesO, 0, 4);
        double moved = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
        boolean deep = deepInWater();
        fade = Math.min(1, fade + 0.34F);
        air = Mth.approach(air, !onGround() && !isInWater() && Math.abs(getY() - yo) > 0.12 && action() != LEAP && action() != HOP_BACK ? 1 : 0, 0.2F);
        swim = Mth.approach(swim, deep ? 1 : 0, 0.12F);
        pace = Mth.approach(pace, (float) Mth.clamp(moved / 0.05, 0, 1), 0.2F);
        gait = Mth.approach(gait, (float) Mth.clamp((moved - 0.07) / 0.14, 0, 1), 0.15F);
        stride += (float) moved / Mth.lerp(gait, WALK_STRIDE, RUN_STRIDE);
        if (stride > 1000) { stride -= 1000; strideO -= 1000; }
        if (loop() != loopShown && loopWeight <= 0) { loopShown = loop(); loopAt = tickCount; }
        loopWeight = Mth.approach(loopWeight, loop() != STANDING && loop() == loopShown ? 1 : 0, 0.15F);
        if (tickCount > blinkAt + 5) blinkAt = tickCount + 30 + random.nextInt(90);
        if (tickCount >= eyeAt) { eyeAt = tickCount + 15 + random.nextInt(45); int eye = random.nextInt(3); for (int i = 0; i < 2; i++) if (eye == 2 || eye == i) { eyesTo[i * 2] = random.nextFloat() * 2 - 1; eyesTo[i * 2 + 1] = random.nextFloat() * 2 - 1; } }
        for (int i = 0; i < 4; i++) eyes[i] += ((isAggressive() || loop() == OFFER ? 0 : eyesTo[i]) - eyes[i]) * 0.35F;
    }
    @Nullable public String shown() { return CLIPS[shown]; }
    @Nullable public String fading() { return CLIPS[faded]; }
    /** Seconds into the clip on show, and into the one it takes over from. */
    public float clipTime(float partial) { return (tickCount - shownAt + partial) / 20; }
    public float fadingTime(float partial) { return (fadedFor + tickCount - shownAt + partial) / 20; }
    public float fade(float partial) { return Mth.lerp(partial, fadeO, fade); }
    @Nullable public String loopClip() { return LOOPS[loopShown]; }
    public float loopTime(float partial) { return (tickCount - loopAt + partial) / 20; }
    public float loopWeight(float partial) { return Mth.lerp(partial, loopWeightO, loopWeight); }
    public float airborne(float partial) { return Mth.lerp(partial, airO, air); }
    public float swimming(float partial) { return Mth.lerp(partial, swimO, swim); }
    public float pace(float partial) { return Mth.lerp(partial, paceO, pace); }
    public float gait(float partial) { return Mth.lerp(partial, gaitO, gait); }
    public float stride(float partial) { return Mth.lerp(partial, strideO, stride); }
    public float croakTime(float partial) { return (tickCount - croakAt + partial) / 20; }
    public float eye(int side, int axis, float partial) { return Mth.lerp(partial, eyesO[side * 2 + axis], eyes[side * 2 + axis]); }
    /** How shut its eyes are, from 0 to 1. */
    public float lids(float partial) {
        if (hurtTime > 0) return Math.min(1, hurtTime / 5F);
        float t = tickCount + partial - blinkAt;
        return t < 0 || t > 5 ? 0 : t < 2 ? t / 2 : t < 3 ? 1 : (5 - t) / 2;
    }
}
