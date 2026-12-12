package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.Nullable;

/**
 * Tattletoad: a big toad in shirt and trousers that walks upright, living in little huts on stilts in the swamps. It
 * is neutral: hurt one, and every Tattletoad around takes up arms against the same foe. It fights with the weapon it
 * carries, a sword, an axe or a bow (its base punch is 7, plus the weapon); it jumps high, takes little fall damage and
 * swims faster than it walks. It trades the weapons and tools it uses (swords, axes, bows and arrows) for fish. Some
 * wear clothes over their main outfit: fishers (straw hat and vest), merchants (mantle, cape and bag, and better
 * wares) and warriors (turtle-shell helmet and pauldrons, and iron weapons). Drops sugar cane, lily pads and slimeballs.
 */
public class TattletoadEntity extends PathfinderMob implements Merchant, RangedAttackMob, Npc {
    public static final int PLAIN = 0, FISHER = 1, MERCHANT = 2, WARRIOR = 3, OUTFITS = 4;
    public static final int RESTOCK_TICKS = 6000;
    public static final double GIVE_UP = 28, BOW_RANGE = 15;
    private static final EntityDataAccessor<Integer> OUTFIT = SynchedEntityData.defineId(TattletoadEntity.class, EntityDataSerializers.INT);
    @Nullable private Player tradingPlayer;
    @Nullable private MerchantOffers offers;
    private int restock = RESTOCK_TICKS;
    /** Client: eased weights of the airborne and swimming poses. */
    private float airBlend, airBlendO, swimBlend, swimBlendO;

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
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(OUTFIT, PLAIN); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeGoal());
        goalSelector.addGoal(2, new BowGoal());
        goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.5F) { @Override public boolean canUse() { return !holdingBow() && super.canUse(); } });
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15, true) { @Override public boolean canUse() { return !holdingBow() && super.canUse(); } });
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new StandTogetherGoal());
    }

    public int outfit() { return entityData.get(OUTFIT); }
    public void setOutfit(int outfit) { entityData.set(OUTFIT, Mth.clamp(outfit, 0, OUTFITS - 1)); }
    public boolean holdingBow() { return getMainHandItem().getItem() instanceof BowItem; }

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
                other.setTarget(attacker);
            super.start();
        }
    }

    // --- the bow ---
    /** With a bow in hand, it keeps its distance and shoots, drawing for a second each time. */
    class BowGoal extends Goal {
        private int seeTime, attackTime = -1;
        BowGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && holdingBow(); }
        @Override public void start() { setAggressive(true); }
        @Override public void stop() { setAggressive(false); seeTime = 0; attackTime = -1; stopUsingItem(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            double distance = distanceToSqr(target);
            boolean sees = getSensing().hasLineOfSight(target);
            if (sees != seeTime > 0) seeTime = 0;
            seeTime += sees ? 1 : -1;
            if (distance <= BOW_RANGE * BOW_RANGE && seeTime >= 20) getNavigation().stop(); else getNavigation().moveTo(target, 1.0);
            getLookControl().setLookAt(target, 30, 30);
            if (isUsingItem()) {
                if (!sees && seeTime < -60) stopUsingItem();
                else if (sees && getTicksUsingItem() >= 20) { stopUsingItem(); performRangedAttack(target, BowItem.getPowerForTime(getTicksUsingItem())); attackTime = 30; }
            } else if (--attackTime <= 0 && seeTime >= -60) startUsingItem(ProjectileUtil.getWeaponHoldingHand(TattletoadEntity.this, Items.BOW));
        }
    }
    @Override public void performRangedAttack(LivingEntity target, float power) {
        ItemStack bow = getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), power, bow);
        double dx = target.getX() - getX(), dy = target.getY(0.3333) - arrow.getY(), dz = target.getZ() - getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + flat * 0.2, dz, 1.6F, 14 - level().getDifficulty().getId() * 4);
        playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (getRandom().nextFloat() * 0.4F + 0.8F));
        level().addFreshEntity(arrow);
    }

    // --- jumping and swimming ---
    /** Big legs: falls hurt it only past 5 blocks. */
    @Override protected int calculateFallDamage(float distance, float multiplier) { return super.calculateFallDamage(distance, multiplier) - 3; }
    @Override public void jumpFromGround() { super.jumpFromGround(); playSound(SoundEvents.FROG_LONG_JUMP, 0.8F, 0.7F); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        airBlendO = airBlend; swimBlendO = swimBlend;
        airBlend = Mth.approach(airBlend, !onGround() && !isInWater() && getDeltaMovement().y > -0.6 ? 1 : 0, 0.2F);
        swimBlend = Mth.approach(swimBlend, deepInWater() ? 1 : 0, 0.12F);
    }
    public float airborne(float partial) { return Mth.lerp(partial, airBlendO, airBlend); }
    public float swimming(float partial) { return Mth.lerp(partial, swimBlendO, swimBlend); }
    /** It floats low in the water, its head out and its body under, like a swimming frog (vanilla mobs float at 0.4). */
    @Override public double getFluidJumpThreshold() { return getBbHeight() * 0.6; }
    /** Swimming for real: water up past its waist, not wading through a puddle or stepping along the bottom. */
    public boolean deepInWater() { return isInWater() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) > getBbHeight() * 0.5; }

    // --- never fighting each other ---
    /** A stray arrow or swing from another Tattletoad does it no harm, so a fight never breaks out among them. */
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (source.getEntity() instanceof TattletoadEntity && source.getEntity() != this) return false;
        return super.hurt(source, amount);
    }
    @Override public boolean canAttack(LivingEntity target) { return !(target instanceof TattletoadEntity) && super.canAttack(target); }

    // --- picking up better weapons ---
    /** Swords, axes and bows lying around, when they are better than the one in its hand. */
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
        boolean blade = item instanceof net.minecraft.world.item.SwordItem || item instanceof net.minecraft.world.item.AxeItem;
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
        setOutfit(roll < 4 ? PLAIN : roll < 6 ? FISHER : roll < 8 ? MERCHANT : WARRIOR);
        populateDefaultEquipmentSlots(random, difficulty);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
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
    /** A player who is not its foe opens its wares with an empty hand or any item but a spawn egg. */
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof net.minecraft.world.item.SpawnEggItem || !isAlive() || isTrading() || getTarget() == player) {
            if (getTarget() == player && !level().isClientSide) playSound(SoundEvents.VILLAGER_NO, 1, 0.5F);
            return super.mobInteract(player, hand);
        }
        if (getOffers().isEmpty()) return InteractionResult.sidedSuccess(level().isClientSide);
        if (!level().isClientSide) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    /** Trading, it stands still and looks at its customer; it shuts its stall the moment it has a foe. */
    class TradeGoal extends Goal {
        TradeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return tradingPlayer != null && getTarget() == null; }
        @Override public void tick() { getNavigation().stop(); if (tradingPlayer != null) getLookControl().setLookAt(tradingPlayer, 30, 30); }
    }
    public boolean isTrading() { return tradingPlayer != null; }
    @Override public void setTradingPlayer(@Nullable Player player) { tradingPlayer = player; }
    @Nullable @Override public Player getTradingPlayer() { return tradingPlayer; }
    @Override public MerchantOffers getOffers() {
        if (offers == null) { offers = new MerchantOffers(); stock(offers, random, outfit()); }
        return offers;
    }
    /**
     * Its wares, all for fish: four of the common ones (stone and iron swords and axes, a bow, arrows), each up to four
     * times before it restocks; merchants add a diamond sword and a diamond axe.
     */
    public static void stock(MerchantOffers offers, RandomSource random, int outfit) {
        List<MerchantOffer> common = new ArrayList<>(List.of(
                offer(Items.COD, 3, Items.STONE_SWORD, 1), offer(Items.SALMON, 3, Items.STONE_AXE, 1),
                offer(Items.COD, 7, Items.IRON_SWORD, 1), offer(Items.SALMON, 6, Items.IRON_AXE, 1),
                offer(Items.COD, 6, Items.BOW, 1), offer(Items.SALMON, 2, Items.ARROW, 8), offer(Items.TROPICAL_FISH, 1, Items.ARROW, 12)));
        Util.shuffle(common, random);
        offers.addAll(common.subList(0, 4));
        if (outfit == MERCHANT) { offers.add(offer(Items.SALMON, 20, Items.DIAMOND_SWORD, 1)); offers.add(offer(Items.COD, 22, Items.DIAMOND_AXE, 1)); }
    }
    private static MerchantOffer offer(Item fish, int count, Item ware, int wares) {
        return new MerchantOffer(new ItemCost(fish, count), Optional.empty(), new ItemStack(ware, wares), 4, 2, 0.05F);
    }
    @Override public void overrideOffers(MerchantOffers offers) { }
    @Override public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        ambientSoundTime = -getAmbientSoundInterval();
        if (level() instanceof ServerLevel server) {
            server.addFreshEntity(new ExperienceOrb(server, getX(), getY() + 0.5, getZ(), offer.getXp()));
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(1.05), getZ(), 5, 0.3, 0.2, 0.3, 0);
        }
    }
    @Override public void notifyTradeUpdated(ItemStack stack) { if (!level().isClientSide && !stack.isEmpty()) playSound(SoundEvents.FROG_AMBIENT, 1, 0.6F); }
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) { }
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.FROG_AMBIENT; }
    @Override public boolean isClientSide() { return level().isClientSide; }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
        if (tradingPlayer != null && (getTarget() != null || !tradingPlayer.isAlive() || distanceToSqr(tradingPlayer) > 64)) {
            Player customer = tradingPlayer;
            setTradingPlayer(null);
            customer.closeContainer();
        }
        if (--restock <= 0) { restock = RESTOCK_TICKS; if (offers != null) offers.forEach(MerchantOffer::resetUses); }
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        if (tradingPlayer != null) { tradingPlayer.closeContainer(); tradingPlayer = null; }
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Outfit", outfit());
        tag.putInt("UcdmRestock", restock);
        if (offers != null && !offers.isEmpty())
            tag.put("Offers", MerchantOffers.CODEC.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), offers).getOrThrow());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setOutfit(tag.getInt("Outfit"));
        if (tag.contains("UcdmRestock")) restock = tag.getInt("UcdmRestock");
        if (tag.contains("Offers"))
            MerchantOffers.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("Offers")).result().ifPresent(loaded -> offers = loaded);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.FROG_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.FROG_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.FROG_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.FROG_STEP, 0.5F, 0.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
}
