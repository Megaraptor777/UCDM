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
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Harker: a pack hunter of taigas and plains at night. Wild Harkers roam in packs of four to six that follow and
 * respect an alpha (drawn a little bigger); when the alpha dies, or now and then when a member challenges it, two of
 * them duel for the title while the rest sit around and watch, hunting nothing until it is settled.
 * <p>
 * A LOT of raw meat tames one. A tamed Harker can be ridden (empty hand), given a task (sneak + empty hand cycles
 * follow, patrol and sit), handed any sword to carry sideways in its jaws (shears take it back) and bred with raw meat.
 */
public class HarkerEntity extends TamableAnimal implements PlayerRideableJumping {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "harker_biomes"));
    public static final int FOLLOW = 0, PATROL = 1, SIT = 2;
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ALPHA = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WATCHING = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DUELING = SynchedEntityData.defineId(HarkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final ResourceLocation ALPHA_SCALE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "harker_alpha_scale");
    static final double PACK_RANGE = 40, PATROL_RADIUS = 16, WATCH_RADIUS = 6;
    static final int DUEL_LIMIT = 1200, CHALLENGE_ODDS = 3000;
    static final float DUEL_FLOOR = 0.35F;

    @Nullable private UUID packId, duelOpponent;
    @Nullable private Vec3 duelCenter;
    private boolean packInDuel;
    private int duelTicks, calmTicks, tameProgress, tameNeeded;
    @Nullable private BlockPos patrolCenter;
    private float jumpPending;
    /** Client: 0..1 weight of the sitting pose, eased in and out instead of snapping. */
    public float sitBlend, sitBlendO;

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { sitBlendO = sitBlend; sitBlend = Mth.approach(sitBlend, isInSittingPose() || isWatching() ? 1 : 0, 0.12F); }
    }

    public HarkerEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        tameNeeded = 15 + random.nextInt(11);
        setDropChance(EquipmentSlot.MAINHAND, 2);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.37).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, FOLLOW); builder.define(ALPHA, false); builder.define(WATCHING, false); builder.define(DUELING, false);
    }

    // --- state ---
    public int mode() { return entityData.get(MODE); }
    public boolean isAlpha() { return entityData.get(ALPHA); }
    /** Sitting down around a duel, watching. */
    public boolean isWatching() { return entityData.get(WATCHING); }
    public boolean isDueling() { return entityData.get(DUELING); }
    public boolean hasSword() { return !getMainHandItem().isEmpty(); }
    private boolean wild() { return !isTame(); }
    /** Wild and free to hunt: not calmed by a recent meal, not ridden and not caught up in a duel. */
    private boolean canHunt() { return wild() && calmTicks <= 0 && !packInDuel && duelOpponent == null; }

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
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 10, 3) {
            @Override public boolean canUse() { return mode() == FOLLOW && !isVehicle() && super.canUse(); }
        });
        goalSelector.addGoal(4, new PatrolGoal());
        goalSelector.addGoal(4, new WatchDuelGoal());
        goalSelector.addGoal(5, new BreedGoal(this, 1.0));
        goalSelector.addGoal(6, new FollowAlphaGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override public boolean canUse() { return !(isTame() && mode() == PATROL) && !isWatching() && super.canUse(); }
        });
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(3, new HurtByTargetGoal(this) { @Override public boolean canUse() { return duelOpponent == null && !packInDuel && super.canUse(); } });
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey) { @Override public boolean canUse() { return canHunt() && super.canUse(); } });
        // Tamed: on patrol, anything hostile inside the area; following, anything hostile going after the owner.
        targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::guardTarget) {
            @Override public boolean canUse() { return isTame() && mode() != SIT && super.canUse(); }
        });
    }
    private boolean guardTarget(LivingEntity entity) {
        if (!(entity instanceof Enemy) || entity instanceof Creeper) return false;
        if (mode() == PATROL) return patrolCenter != null && entity.distanceToSqr(Vec3.atCenterOf(patrolCenter)) <= PATROL_RADIUS * PATROL_RADIUS;
        return entity instanceof Mob mob && getOwner() != null && mob.getTarget() == getOwner();
    }

    @Override public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof HarkerEntity other && other.isTame() && other.getOwner() == owner) return false;
        return !(target instanceof Player player && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(player));
    }

    // --- pack life (wild only) ---
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (calmTicks > 0) calmTicks--;
        if (isVehicle()) { setTarget(null); getNavigation().stop(); }
        if (isTame()) { packId = null; duelOpponent = null; packInDuel = false; entityData.set(WATCHING, false); entityData.set(DUELING, false); return; }
        if (duelOpponent != null) tickDuel();
        if (packId != null && tickCount % 20 == 0) tickPack();
        if (packInDuel && getTarget() != null && duelOpponent == null) setTarget(null);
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
        duelCenter = duelists.size() == 2 ? duelists.get(0).position().add(duelists.get(1).position()).scale(0.5) : duelists.isEmpty() ? null : duelists.get(0).position();
        if (packInDuel) return;
        HarkerEntity alpha = pack.stream().filter(HarkerEntity::isAlpha).findFirst().orElse(null);
        if (alpha == null) {
            if (pack.size() == 1) { setAlpha(true); return; }
            // The two healthiest members fight for the empty title; only the healthiest starts it, so it happens once.
            List<HarkerEntity> ranked = pack.stream().sorted(Comparator.comparingDouble((HarkerEntity h) -> -h.getHealth()).thenComparing(Entity::getUUID)).toList();
            if (ranked.get(0) == this) startDuel(this, ranked.get(1));
            return;
        }
        if (alpha != this && alpha.getTarget() == null && getTarget() == null && getHealth() >= getMaxHealth() * 0.9F && random.nextInt(CHALLENGE_ODDS) == 0) {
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
        challenger.playSound(SoundEvents.WOLF_GROWL, 2, 0.6F); rival.playSound(SoundEvents.WOLF_GROWL, 2, 0.55F);
    }
    private void tickDuel() {
        Entity other = ((ServerLevel) level()).getEntity(duelOpponent);
        if (!(other instanceof HarkerEntity rival) || !rival.isAlive() || !getUUID().equals(rival.duelOpponent)) { endDuel(); return; }
        setTarget(rival);
        if (++duelTicks > DUEL_LIMIT && getUUID().compareTo(rival.getUUID()) < 0) {   // too long: the one in better shape wins
            if (getHealth() / getMaxHealth() >= rival.getHealth() / rival.getMaxHealth()) resolveDuel(this, rival); else resolveDuel(rival, this);
        }
    }
    private void endDuel() {
        duelOpponent = null; duelTicks = 0; entityData.set(DUELING, false); setTarget(null);
    }
    static void resolveDuel(HarkerEntity winner, HarkerEntity loser) {
        for (HarkerEntity member : winner.pack()) if (member != winner) member.setAlpha(false);
        winner.setAlpha(true);
        winner.endDuel(); loser.endDuel(); loser.setAlpha(false);
        loser.calmTicks = 200;
        for (HarkerEntity member : winner.pack()) member.packInDuel = false;
        winner.playSound(SoundEvents.WOLF_HOWL, 3, 0.7F); loser.playSound(SoundEvents.WOLF_WHINE, 1.5F, 0.8F);
        if (winner.level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.ANGRY_VILLAGER, winner.getX(), winner.getY() + winner.getBbHeight() + 0.3, winner.getZ(), 5, 0.4, 0.2, 0.4, 0);
    }
    /** An outsider attacking anyone in the pack breaks up a duel at once, and the whole pack turns on it. */
    private void callPack(LivingEntity attacker) {
        for (HarkerEntity member : pack()) {
            if (member.duelOpponent != null) member.endDuel();
            member.packInDuel = false;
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
            calmTicks = 80; if (getTarget() == player) setTarget(null);
            heal(2);
            playSound(SoundEvents.GENERIC_EAT, 1, 0.8F);
            if (++tameProgress >= tameNeeded && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                tame(player); packId = null; setAlpha(false); duelOpponent = null; setTarget(null); getNavigation().stop(); setMode(FOLLOW);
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
            if (!level().isClientSide) { stack.consume(1, player); heal(8); playSound(SoundEvents.GENERIC_EAT, 1, 0.8F); }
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
                playSound(SoundEvents.WOLF_PANT, 0.6F, 0.8F);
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
        // On top of the back (its top is 23/26 of the height), a little behind the shoulders, so the rider sits on it, not in it.
        return new Vec3(0, dimensions.height() * 0.94, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(-0.15 * getScale()));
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
        return MobSpawnType.ignoresLightRequirements(reason) || pos.getY() >= level.getSeaLevel() - 4 && Monster.isDarkEnoughToSpawn(level, pos, random);
    }
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return !isTame() && !hasCustomName(); }
    @Override public boolean requiresCustomPersistence() { return isTame() || super.requiresCustomPersistence(); }
    @Override protected boolean shouldDespawnInPeaceful() { return !isTame(); }

    // --- sounds ---
    @Override protected SoundEvent getAmbientSound() {
        if (isTame()) return getHealth() < getMaxHealth() * 0.3F ? SoundEvents.WOLF_WHINE : SoundEvents.WOLF_PANT;
        return getTarget() != null || isDueling() ? SoundEvents.WOLF_GROWL : SoundEvents.WOLF_AMBIENT;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOLF_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WOLF_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isAlpha() ? 0.55F : 0.68F); }
    @Override protected float getSoundVolume() { return 1.2F; }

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
    /** Wild members keep close to their alpha. */
    class FollowAlphaGoal extends Goal {
        private HarkerEntity alpha;
        FollowAlphaGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!wild() || isAlpha() || packId == null || getTarget() != null || packInDuel || tickCount % 10 != 0) return false;
            alpha = alpha();
            return alpha != null && distanceToSqr(alpha) > 64;
        }
        @Override public boolean canContinueToUse() { return alpha != null && alpha.isAlive() && getTarget() == null && !packInDuel && distanceToSqr(alpha) > 16; }
        @Override public void tick() { if (tickCount % 10 == 0) getNavigation().moveTo(alpha, 1.0); }
        @Override public void stop() { alpha = null; getNavigation().stop(); }
    }

    /** The rest of the pack forms a ring around a duel and sits down to watch it. */
    class WatchDuelGoal extends Goal {
        private Vec3 seat;
        WatchDuelGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return wild() && packInDuel && duelOpponent == null && duelCenter != null; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void start() {
            Vec3 away = position().subtract(duelCenter).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            seat = duelCenter.add(away.normalize().scale(WATCH_RADIUS));
        }
        @Override public void tick() {
            if (duelCenter == null) return;
            getLookControl().setLookAt(duelCenter.x, duelCenter.y + 0.8, duelCenter.z);
            // Hysteresis: once seated it stays down unless pushed well away from its seat.
            double away = position().distanceToSqr(seat);
            if (away > (isWatching() ? 9 : 2.5)) { entityData.set(WATCHING, false); if (tickCount % 10 == 0) getNavigation().moveTo(seat.x, seat.y, seat.z, 0.9); }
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
            getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.8);
        }
    }
}
