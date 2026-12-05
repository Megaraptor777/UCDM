package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sauronyx: a wild raptor of jungles and plains, out at night, with a glowing sail on its back (green, or orange on
 * the rusty-brown ones of the plains). It hunts animals, villagers and players aggressively; its bite carries
 * thermojurassic venom, three times as strong as poison, and deadly. When a wall of weak blocks (no stronger than
 * cobblestone, as for every heavyweight: {@link WallBreaking#weak}) stands between it and its prey, it rams it down with
 * its head. Drops Sauronyx scales and teeth (brewed into thermojurassic venom), bones and raw meat.
 */
public class SauronyxEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "sauronyx_biomes"));
    public static final int GREEN = 0, RUSTED = 1;
    public static final int VENOM_TICKS = 140, RAM_TICKS = 16, RAM_HIT = 8, RAM_COOLDOWN = 30, MAX_BLOCKS = 48;
    private static final byte RAM_EVENT = 70;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(SauronyxEntity.class, EntityDataSerializers.INT);
    private int ramTicks, ramCooldown;

    public SauronyxEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 20; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.ATTACK_DAMAGE, 25).add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(VARIANT, GREEN); }
    public int variant() { return entityData.get(VARIANT); }
    public void setVariant(int variant) { entityData.set(VARIANT, variant); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, SauronyxEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** The bite: its damage, and thermojurassic venom for 7 seconds. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) {
            victim.addEffect(new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, VENOM_TICKS, 0), this);
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1, 0.7F);
        }
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MonsterUpdate8.THERMOJURASSIC_VENOM) && super.canBeAffected(effect);
    }

    // --- the ram ---
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (ramCooldown > 0) ramCooldown--;
        LivingEntity target = getTarget();
        if (ramTicks > 0) {
            if (--ramTicks == RAM_TICKS - RAM_HIT && level() instanceof ServerLevel server) smash(server);
            return;
        }
        if (target == null || !target.isAlive()) return;
        // No path to its prey: it heads straight for it anyway, into whatever stands in between.
        if (getNavigation().isDone() && distanceToSqr(target) > Math.pow(getBbWidth() + 2, 2)) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2);
        if (horizontalCollision && ramCooldown == 0 && !wallAhead().isEmpty() && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level(), this)) startRam();
    }
    public void startRam() {
        ramTicks = RAM_TICKS; ramCooldown = RAM_COOLDOWN;
        level().broadcastEntityEvent(this, RAM_EVENT);
        playSound(SoundEvents.RAVAGER_ROAR, 1.4F, 1.3F);
    }
    /** The slab of the world right in front of its head: as wide as it is, as tall as it is, a block and a half deep. */
    AABB front() { return WallBreaking.front(this); }
    /** The weak blocks of the wall in front of it (never one with contents, like a chest). */
    public java.util.List<BlockPos> wallAhead() { return WallBreaking.wallAhead(this, MAX_BLOCKS); }
    /** The headbutt lands: the weak blocks in front of it break, and whatever stands there takes the blow. */
    public int smash(ServerLevel server) {
        int broken = 0;
        if (net.neoforged.neoforge.event.EventHooks.canEntityGrief(server, this))
            for (BlockPos pos : wallAhead()) {
                BlockState state = server.getBlockState(pos);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.1);
                if (server.destroyBlock(pos, true, this)) broken++;
            }
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, front().inflate(0.5), e -> e != this && e.isAlive() && !(e instanceof SauronyxEntity)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))))
            if (victim == getTarget()) doHurtTarget(victim);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.4F, 0.6F);
        return broken;
    }
    /** For the model: how far through the ram it is (0 to 1; 0 when not ramming). */
    public float ram(float partial) { return ramTicks <= 0 ? 0 : Mth.clamp((RAM_TICKS - ramTicks + partial) / RAM_TICKS, 0, 1); }
    @Override public void handleEntityEvent(byte id) { if (id == RAM_EVENT) ramTicks = RAM_TICKS; else super.handleEntityEvent(id); }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && ramTicks > 0) ramTicks--;
    }

    /** Green in the jungles, rusty brown elsewhere (and either, at random, from an egg or a command). */
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        boolean chosen = reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWNER || reason == MobSpawnType.DISPENSER;
        setVariant(chosen ? random.nextInt(2) : level.getBiome(blockPosition()).is(BiomeTags.IS_JUNGLE) ? GREEN : RUSTED);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
    /** Jungles and plains, at night, on the surface. */
    public static boolean canSpawn(EntityType<SauronyxEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && level.canSeeSky(pos);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("Variant", variant()); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); setVariant(Mth.clamp(tag.getInt("Variant"), GREEN, RUSTED)); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HOGLIN_ANGRY; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.5F, 1.2F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.8F; }
    @Override public int getAmbientSoundInterval() { return 160; }
}
