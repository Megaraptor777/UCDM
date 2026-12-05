package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Arvoris: the smaller, leaf-green cousin of the Arkarnis, hunting forests and groves at night in packs of up to four.
 * It hides crouched in the undergrowth (camouflage, not translucency) and springs at its prey with a huge leap from its
 * hiding place, or closes the last few blocks with a short dash. It is utterly afraid of the Arkarnis and takes no
 * fall damage.
 * <p>
 * Only the young can be tamed, with raw chicken. Tamed ones follow, sit or patrol (sneak + empty hand) and fight
 * whatever their owner fights or whatever hurts their owner. Arvoris do not breed on food: after a hunt there is a 15%
 * chance a little one is born.
 */
public class ArvorisEntity extends TamableAnimal {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "arvoris_biomes"));
    public static final int FOLLOW = 0, PATROL = 1, SIT = 2;
    public static final float BIRTH_CHANCE = 0.15F, TAME_CHANCE = 0.34F;
    static final double PACK_RANGE = 24, PATROL_RADIUS = 14, AMBUSH_RANGE = 14;
    static final byte LEAP_EVENT = 72, DASH_EVENT = 73;
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HIDING = SynchedEntityData.defineId(ArvorisEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState leapAnimation = new AnimationState();
    @Nullable private UUID packId;
    @Nullable private BlockPos patrolCenter;
    private int dashCooldown, hideCooldown = 100;
    /** Client: 0..1 weight of the crouched hiding pose and of the sitting pose. */
    public float hideBlend, hideBlendO, sitBlend, sitBlendO;

    public ArvorisEntity(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); xpReward = 10; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, FOLLOW); builder.define(HIDING, false);
    }

    public int mode() { return entityData.get(MODE); }
    public boolean hiding() { return entityData.get(HIDING); }
    private boolean wild() { return !isTame(); }
    void setHiding(boolean hiding) { if (hiding() != hiding) entityData.set(HIDING, hiding); }
    public void setMode(int mode) {
        entityData.set(MODE, mode);
        setOrderedToSit(mode == SIT); setInSittingPose(mode == SIT);
        if (mode == SIT) { getNavigation().stop(); setTarget(null); }
        if (mode == PATROL) patrolCenter = blockPosition();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, ArkarnisEntity.class, 24, 1.3, 1.7));
        goalSelector.addGoal(2, new AmbushGoal());
        goalSelector.addGoal(3, new ChaseGoal());
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 10, 3) { @Override public boolean canUse() { return mode() == FOLLOW && super.canUse(); } });
        goalSelector.addGoal(4, new PatrolGoal());
        goalSelector.addGoal(6, new HideGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8) { @Override public boolean canUse() { return !(isTame() && mode() == PATROL) && !hiding() && super.canUse(); } });
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(3, new HurtByTargetGoal(this) { @Override public boolean canUse() { return mode() != SIT && super.canUse(); } });
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true) { @Override public boolean canUse() { return wild() && !isBaby() && super.canUse(); } });
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true) { @Override public boolean canUse() { return wild() && !isBaby() && super.canUse(); } });
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, ArvorisEntity::prey) { @Override public boolean canUse() { return wild() && super.canUse(); } });
        targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::guardTarget) {
            @Override public boolean canUse() { return isTame() && mode() != SIT && super.canUse(); }
        });
    }
    static boolean prey(LivingEntity entity) { return MonsterUpdate.isPrey(entity) && !(entity instanceof ArvorisEntity); }
    private boolean guardTarget(LivingEntity entity) {
        if (!(entity instanceof Enemy) || entity instanceof Creeper || entity instanceof ArkarnisEntity) return false;
        if (mode() == PATROL) return patrolCenter != null && entity.distanceToSqr(Vec3.atCenterOf(patrolCenter)) <= PATROL_RADIUS * PATROL_RADIUS;
        return entity instanceof Mob mob && getOwner() != null && mob.getTarget() == getOwner();
    }
    @Override public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof ArkarnisEntity) return false;
        if (target instanceof ArvorisEntity other && other.isTame() && other.getOwner() == owner) return false;
        return !(target instanceof Player player && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(player));
    }
    /** Never picks a fight with an Arkarnis, and drops one it was given. */
    @Override public void setTarget(@Nullable LivingEntity target) { super.setTarget(target instanceof ArkarnisEntity ? null : target); }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            hideBlendO = hideBlend; hideBlend = Mth.approach(hideBlend, hiding() ? 1 : 0, 0.1F);
            sitBlendO = sitBlend; sitBlend = Mth.approach(sitBlend, isInSittingPose() ? 1 : 0, 0.12F);
        }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (dashCooldown > 0) dashCooldown--;
        if (hideCooldown > 0) hideCooldown--;
        if (getTarget() != null && hiding() && !(getTarget().distanceTo(this) < AMBUSH_RANGE)) setHiding(false);
        if (isTame() || getTarget() != null && !hiding()) setHiding(false);
    }

    /** A wild one that is hurt calls its pack. */
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && wild()) {
            setHiding(false);
            if (source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof ArvorisEntity) && !(attacker instanceof ArkarnisEntity)
                    && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator())))
                for (ArvorisEntity member : level().getEntitiesOfClass(ArvorisEntity.class, getBoundingBox().inflate(PACK_RANGE), a -> a != this && a.wild() && a.isAlive()))
                    member.setTarget(attacker);
        }
        return hit;
    }

    /** After a hunt, one time in seven or so, a little one is born. */
    @Override public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean result = super.killedEntity(level, victim);
        if (!isBaby() && random.nextFloat() < BIRTH_CHANCE) birth(level);
        return result;
    }
    void birth(ServerLevel level) {
        ArvorisEntity baby = MonsterUpdate3.ARVORIS.get().create(level);
        if (baby == null) return;
        baby.setBaby(true);
        baby.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        if (isTame() && getOwnerUUID() != null) { baby.setOwnerUUID(getOwnerUUID()); baby.setTame(true, true); baby.setMode(FOLLOW); }
        baby.packId = packId;
        level.addFreshEntityWithPassengers(baby);
        level.sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 5, 0.5, 0.3, 0.5, 0);
        playSound(SoundEvents.SLIME_SQUISH, 1, 0.7F);
        playSound(SoundEvents.ZOGLIN_AMBIENT, 0.7F, 1.6F);
    }

    // --- taming and orders ---
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isTame()) {
            if (!stack.is(Items.CHICKEN)) return super.mobInteract(player, hand);
            if (!isBaby()) {
                if (!level().isClientSide) player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.too_old"), true);
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (level().isClientSide) return InteractionResult.CONSUME;
            stack.consume(1, player);
            playSound(SoundEvents.GENERIC_EAT, 1, 1.3F);
            if (random.nextFloat() < TAME_CHANCE && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                tame(player); setTarget(null); getNavigation().stop(); setMode(FOLLOW); packId = null;
                level().broadcastEntityEvent(this, (byte) 7);
                player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.tamed"), true);
            } else level().broadcastEntityEvent(this, (byte) 6);
            return InteractionResult.SUCCESS;
        }
        if (!isOwnedBy(player)) return InteractionResult.PASS;
        if (stack.is(Items.CHICKEN) && getHealth() < getMaxHealth()) {
            if (!level().isClientSide) { stack.consume(1, player); heal(8); playSound(SoundEvents.GENERIC_EAT, 1, 1.2F); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.isEmpty() && player.isSecondaryUseActive()) {
            if (!level().isClientSide) {
                setMode((mode() + 1) % 3);
                player.displayClientMessage(Component.translatable("entity.ucdm.arvoris.mode." + mode()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
    @Nullable @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate3.ARVORIS.get().create(level); }
    @Override public boolean canMate(Animal other) { return false; }

    @Override public void handleEntityEvent(byte id) {
        if (id == LEAP_EVENT) {
            leapAnimation.start(tickCount);
            BlockParticleOption leaves = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
            for (int i = 0; i < 24; i++) level().addParticle(leaves, getRandomX(1.2), getRandomY(), getRandomZ(1.2), (random.nextDouble() - 0.5) * 0.4, 0.3, (random.nextDouble() - 0.5) * 0.4);
        } else if (id == DASH_EVENT) {
            for (int i = 0; i < 10; i++) level().addParticle(ParticleTypes.POOF, getRandomX(0.8), getY() + 0.2, getRandomZ(0.8), 0, 0.02, 0);
        } else super.handleEntityEvent(id);
    }

    /** Leaves, grass and flowers close by: good cover. */
    boolean inCover() {
        int cover = 0;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 2, 2))) {
            BlockState state = level().getBlockState(pos);
            if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                    || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(BlockTags.SAPLINGS)) cover++;
            if (cover >= 3) return true;
        }
        return false;
    }

    /** A wild one with nothing to hunt crouches still in the undergrowth and waits. */
    class HideGoal extends Goal {
        private int time;
        HideGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return wild() && !isBaby() && getTarget() == null && hideCooldown <= 0 && onGround() && random.nextInt(40) == 0 && inCover(); }
        @Override public boolean canContinueToUse() { return wild() && time > 0 && (getTarget() == null || hiding()); }
        @Override public void start() { time = 200 + random.nextInt(400); setHiding(true); getNavigation().stop(); }
        @Override public void tick() { time--; getNavigation().stop(); }
        @Override public void stop() { if (getTarget() == null) setHiding(false); hideCooldown = 200; }
    }

    /** From its hiding place it springs at prey within reach in a high leaping arc. */
    class AmbushGoal extends Goal {
        AmbushGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return hiding() && target != null && target.isAlive() && onGround() && distanceTo(target) < AMBUSH_RANGE && hasLineOfSight(target);
        }
        @Override public boolean canContinueToUse() { return false; }
        @Override public void start() {
            LivingEntity target = getTarget();
            Vec3 to = target.position().subtract(position());
            double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
            Vec3 dir = new Vec3(to.x, 0, to.z).normalize().scale(Math.min(1.5, horizontal * 0.105));
            setDeltaMovement(dir.x, 0.95, dir.z);
            hasImpulse = true;
            setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90); yBodyRot = getYRot();
            setHiding(false);
            level().broadcastEntityEvent(ArvorisEntity.this, LEAP_EVENT);
            playSound(SoundEvents.ZOGLIN_ANGRY, 1.6F, 0.6F);
            playSound(SoundEvents.RAVAGER_ROAR, 0.5F, 1.6F);
            playSound(SoundEvents.GRASS_BREAK, 1, 0.8F);
        }
    }

    /** Runs its prey down, with a short dash when it is a few blocks off. */
    class ChaseGoal extends MeleeAttackGoal {
        private int dashTicks;
        private Vec3 dashDir = Vec3.ZERO;
        ChaseGoal() { super(ArvorisEntity.this, 1.25, true); }
        @Override public boolean canUse() { return !hiding() && mode() != SIT && super.canUse(); }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (dashTicks > 0) {
                dashTicks--;
                setDeltaMovement(dashDir.x, getDeltaMovement().y, dashDir.z);
                hasImpulse = true;
            } else if (target != null && dashCooldown <= 0 && onGround()) {
                double distance = distanceTo(target);
                if (distance > 4 && distance < 10 && hasLineOfSight(target) && random.nextInt(15) == 0) {
                    Vec3 to = target.position().subtract(position());
                    dashDir = new Vec3(to.x, 0, to.z).normalize().scale(0.95);
                    dashTicks = 6; dashCooldown = 100;
                    level().broadcastEntityEvent(ArvorisEntity.this, DASH_EVENT);
                    playSound(SoundEvents.ZOGLIN_ATTACK, 1.2F, 0.7F);
                }
            }
            super.tick();
        }
    }

    /** Tamed and told to patrol: keeps to its area, and the guard target goal fights intruders. */
    class PatrolGoal extends Goal {
        PatrolGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            return isTame() && mode() == PATROL && patrolCenter != null && getTarget() == null
                    && (distanceToSqr(Vec3.atCenterOf(patrolCenter)) > PATROL_RADIUS * PATROL_RADIUS || random.nextInt(80) == 0);
        }
        @Override public void start() {
            BlockPos pos = patrolCenter.offset(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
            getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.9);
        }
        @Override public boolean canContinueToUse() { return !getNavigation().isDone() && getTarget() == null && mode() == PATROL; }
    }

    // --- spawning: packs of up to four ---
    static final class PackData extends AgeableMob.AgeableMobGroupData {
        final UUID packId;
        PackData(UUID packId) { super(false); this.packId = packId; }
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        if (data instanceof PackData pack) { packId = pack.packId; return super.finalizeSpawn(level, difficulty, reason, data); }
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            packId = UUID.randomUUID(); setBaby(false);
            int members = random.nextInt(4);   // up to four in all
            for (int i = 0; i < members; i++) {
                ArvorisEntity member = MonsterUpdate3.ARVORIS.get().create(level.getLevel());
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
    public static boolean canSpawn(EntityType<ArvorisEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.ignoresLightRequirements(reason) || Monster.isDarkEnoughToSpawn(level, pos, random) && level.getBiome(pos).is(BIOMES);
    }
    @Override public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return !isTame() && !hasCustomName(); }
    @Override public boolean requiresCustomPersistence() { return isTame() || super.requiresCustomPersistence(); }
    @Override protected boolean shouldDespawnInPeaceful() { return !isTame(); }

    // Grotesque voice: wet, rasping grunts and gurgles; hidden, only a quiet sniffing gives it away.
    @Override protected SoundEvent getAmbientSound() {
        if (hiding()) return random.nextInt(3) == 0 ? SoundEvents.WARDEN_SNIFF : null;
        if (getTarget() != null) return SoundEvents.ZOGLIN_ANGRY;
        return random.nextInt(3) == 0 ? SoundEvents.HOGLIN_AMBIENT : SoundEvents.ZOGLIN_AMBIENT;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOGLIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOGLIN_DEATH; }
    @Override protected float getSoundVolume() { return 0.8F; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.45F : 0.8F); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Task", mode());
        if (packId != null) tag.putUUID("Pack", packId);
        if (patrolCenter != null) tag.put("PatrolCenter", NbtUtils.writeBlockPos(patrolCenter));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MODE, tag.getInt("Task"));
        packId = tag.hasUUID("Pack") ? tag.getUUID("Pack") : null;
        patrolCenter = NbtUtils.readBlockPos(tag, "PatrolCenter").orElse(null);
    }
}
