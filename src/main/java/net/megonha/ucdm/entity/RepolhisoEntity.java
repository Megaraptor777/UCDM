package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * Repolhiso: a tiny, harmless cabbage that hops around plains and forests. Any kind of seed tempts it and makes two
 * of them breed; it drops a cabbage when it dies.
 */
public class RepolhisoEntity extends Animal {
    public RepolhisoEntity(EntityType<? extends Animal> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, 0.4);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.3));
        goalSelector.addGoal(2, new BreedGoal(this, 0.8));
        goalSelector.addGoal(3, new TemptGoal(this, 0.8, stack -> stack.is(Tags.Items.SEEDS), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 0.9));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Tags.Items.SEEDS); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return UCDM.REPOLHISO.get().create(level); }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.AZALEA_LEAVES_STEP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GRASS_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CROP_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.AZALEA_LEAVES_STEP, 0.25F, 1.6F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.5F; }
}
