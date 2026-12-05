package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
 * Applenite: a little peaceful apple on two legs that waddles around plains and forests. Any kind of seed tempts it
 * and makes two of them breed (the young are half its size); it runs when hurt and drops apples when it dies.
 */
public class AppleniteEntity extends Animal {
    public AppleniteEntity(EntityType<? extends Animal> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, 0.35);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        goalSelector.addGoal(2, new BreedGoal(this, 0.8));
        goalSelector.addGoal(3, new TemptGoal(this, 0.9, stack -> stack.is(Tags.Items.SEEDS), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Tags.Items.SEEDS); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate4.APPLENITE.get().create(level); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && isInLove() && random.nextInt(8) == 0)   // a happy apple sheds a few petals
            level().addParticle(ParticleTypes.CHERRY_LEAVES, getRandomX(0.5), getY() + getBbHeight(), getRandomZ(0.5), 0, 0, 0);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.CAVE_VINES_PICK_BERRIES; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_SQUISH_SMALL; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CROP_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.AZALEA_LEAVES_STEP, 0.2F, 1.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.4F; }
    @Override protected float getSoundVolume() { return 0.6F; }
}
