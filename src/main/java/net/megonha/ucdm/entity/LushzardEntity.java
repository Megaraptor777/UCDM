package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lushzard: an upright lizard of slate-grey hide with a cap of moss and a flower on its chest, from the swamps and the
 * lush caves. It is neutral: it bites back when hurt, and the others around it join in. It climbs walls like a
 * spider, and glow berries tempt it and make two of them breed. Its chest flower glows in the dark. Drops moss, raw
 * meat and cobbled deepslate (bits of its hide).
 */
public class LushzardEntity extends Animal {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "lushzard_biomes"));
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(LushzardEntity.class, EntityDataSerializers.BOOLEAN);

    public LushzardEntity(EntityType<? extends Animal> type, Level level) { super(type, level); xpReward = 3; }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.4)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 16);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(CLIMBING, false); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(2, new BreedGoal(this, 0.7));
        goalSelector.addGoal(3, new TemptGoal(this, 0.75, stack -> stack.is(Items.GLOW_BERRIES), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
    }

    // --- climbing walls, like a spider ---
    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) entityData.set(CLIMBING, horizontalCollision);
    }
    public boolean isClimbing() { return entityData.get(CLIMBING); }
    @Override public boolean onClimbable() { return isClimbing(); }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) playSound(SoundEvents.AXOLOTL_ATTACK, 1, 0.7F);
        return hit;
    }
    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.GLOW_BERRIES); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate11.LUSHZARD.get().create(level); }

    /** Swamps (on grass, mud or clay) and lush caves (on moss or clay), at any light. */
    public static boolean canSpawn(EntityType<LushzardEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.CLAY) || below.is(Blocks.MUD) || below.is(BlockTags.DIRT);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.AXOLOTL_IDLE_AIR; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AXOLOTL_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.AXOLOTL_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.MOSS_STEP, 0.4F, 1.2F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (isBaby() ? 1.3F : 0.75F); }
}
