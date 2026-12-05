package net.megonha.ucdm.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
import net.minecraft.world.phys.Vec3;

/**
 * Stegas: a plated dinosaur of the plains and meadows, out by day in herds with its young. It is neutral: it turns on
 * players (and monsters) that come too close, unless a player has fed it hay, which it remembers; it cannot be tamed.
 * It grazes on grass, and hay bales make two of them breed. Its weapon is its tail: it lifts it high and flings red
 * spikes at its foes (25 damage each, never hurting another Stegas), and up close it swings it. Arrows and other
 * projectiles glance off it. Drops raw meat, bones and, sometimes, fragments of the red plates of its back.
 */
public class StegasEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "stegas_biomes"));
    public static final double TOO_CLOSE = 5, GIVE_UP = 28, SPIKE_RANGE = 22;
    public static final float SPIKE_DAMAGE = 25;
    public static final int THROW_TICKS = 24, THROW_RELEASE = 16, THROW_COOLDOWN = 50, SPIKES = 3;
    /** Ticks left in the tail throw (0: none). */
    private static final EntityDataAccessor<Integer> THROW = SynchedEntityData.defineId(StegasEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> trusted = new HashSet<>();
    private int throwCooldown = 30, eatAnimation;

    public StegasEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 15; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 150).add(Attributes.ATTACK_DAMAGE, 20).add(Attributes.ARMOR, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(THROW, 0); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SpikeGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true) { @Override public boolean canUse() { return !isBaby() && super.canUse(); } });
        goalSelector.addGoal(3, new BigBreedGoal(this, 0.8));
        goalSelector.addGoal(4, new TemptGoal(this, 0.9, stack -> stack.is(Items.HAY_BLOCK), false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(6, new EatBlockGoal(this));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendTheHerdGoal());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::tooClose));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false, this::tooClose));
    }

    /** A stranger within 5 blocks of its body: a player who never fed it (not in creative mode), or a monster. */
    public boolean tooClose(LivingEntity entity) {
        if (isBaby() || entity instanceof StegasEntity) return false;
        boolean intruder = entity instanceof Player player ? !player.isCreative() && !player.isSpectator() && !trusts(player) : entity instanceof Enemy;
        double reach = TOO_CLOSE + getBbWidth() / 2;
        return intruder && distanceToSqr(entity) < reach * reach;
    }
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

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (throwCooldown > 0) throwCooldown--;
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > GIVE_UP * GIVE_UP || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    // --- the spikes ---
    /** With a target in sight and out of reach of its tail's swing, it lifts the tail and flings spikes at it. */
    class SpikeGoal extends Goal {
        private int ticks;
        SpikeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || isBaby() || throwCooldown > 0 || !hasLineOfSight(target)) return false;
            double distance = distanceTo(target);
            return distance <= SPIKE_RANGE && (distance > getBbWidth() / 2 + 3 || random.nextInt(3) == 0);
        }
        @Override public boolean canContinueToUse() { return ticks < THROW_TICKS; }
        @Override public void start() { ticks = 0; entityData.set(THROW, THROW_TICKS); getNavigation().stop(); playSound(SoundEvents.ARMOR_EQUIP_TURTLE.value(), 1.4F, 0.6F); }
        @Override public void stop() { entityData.set(THROW, 0); throwCooldown = THROW_COOLDOWN + random.nextInt(30); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks++;
            entityData.set(THROW, THROW_TICKS - ticks);
            LivingEntity target = getTarget();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            if (ticks == THROW_RELEASE) fling(target);
        }
    }
    /** Where the spikes leave from: high over its back, at the tip of the raised tail. */
    public Vec3 tailTip() {
        float s = MonsterUpdate8.STEGAS_SCALE / 16 * (isBaby() ? 0.5F : 1);
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(-30 * s)).add(0, 42 * s, 0);
    }
    /** Three spikes at the target (or ahead), in a slight spread, arcing a little. */
    public java.util.List<StegasSpikeEntity> fling(LivingEntity target) {
        java.util.List<StegasSpikeEntity> spikes = new java.util.ArrayList<>();
        Vec3 from = tailTip();
        Vec3 to = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : from.add(Vec3.directionFromRotation(0, yBodyRot).scale(10));
        for (int i = 0; i < SPIKES; i++) {
            StegasSpikeEntity spike = new StegasSpikeEntity(MonsterUpdate8.STEGAS_SPIKE.get(), this, level());
            spike.setPos(from.x, from.y, from.z);
            double dx = to.x - from.x, dz = to.z - from.z, dy = to.y - from.y, flat = Math.sqrt(dx * dx + dz * dz);
            spike.shoot(dx, dy + flat * 0.12, dz, 1.9F, 4 + i * 3);
            level().addFreshEntity(spike);
            spikes.add(spike);
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 1.6F, 0.6F);
        return spikes;
    }
    /** For the model: how far through the tail throw it is (0 to 1; 0 when not throwing). */
    public float tailThrow(float partial) {
        int left = entityData.get(THROW);
        return left == 0 ? 0 : Mth.clamp((THROW_TICKS - left + partial) / THROW_TICKS, 0, 1);
    }

    /** Up close: a swing of the tail, its base damage and a shove aside. */
    @Override public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
            victim.knockback(1.4, -away.x, -away.z); victim.hurtMarked = true;
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F);
        }
        return hit;
    }

    /** Arrows, tridents and the like glance off its plates. */
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (!level().isClientSide) playSound(SoundEvents.SHIELD_BLOCK, 1, 0.7F);
            return false;
        }
        return super.hurt(source, amount);
    }

    // --- grazing (EatBlockGoal broadcasts event 10) ---
    @Override public void handleEntityEvent(byte id) { if (id == 10) eatAnimation = 40; else super.handleEntityEvent(id); }
    @Override public void aiStep() { if (level().isClientSide) eatAnimation = Math.max(0, eatAnimation - 1); super.aiStep(); }
    public float grazing(float partial) {
        if (eatAnimation <= 0) return 0;
        float t = (40 - eatAnimation + partial) / 40;
        return Mth.clamp(Math.min(t * 5, (1 - t) * 5), 0, 1);
    }
    @Override public void ate() { heal(4); }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.HAY_BLOCK); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate8.STEGAS.get().create(level); }

    /** Herds: about one in three of a herd is born young. */
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (data == null) data = new AgeableMobGroupData(0.35F);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Plains and meadows, by day, on grass under the open sky. */
    public static boolean canSpawn(EntityType<StegasEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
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

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SNIFFER_IDLE; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNIFFER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SNIFFER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SNIFFER_STEP, 0.7F, 0.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.4F : 0.7F); }
    @Override public int getAmbientSoundInterval() { return 240; }
}
