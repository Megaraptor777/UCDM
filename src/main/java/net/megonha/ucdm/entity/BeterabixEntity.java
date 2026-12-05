package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * Beterabix: a beetroot on two legs from plains and forests. Neutral: left alone it wanders and eats seeds (any kind
 * makes two of them breed), but hurting one brings every Beterabix around down on the attacker, headbutting in a
 * group. Drops beetroots when it dies.
 */
public class BeterabixEntity extends Animal {
    public static final double GROUP_RANGE = 16;

    public BeterabixEntity(EntityType<? extends Animal> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, 20);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(2, new BreedGoal(this, 0.8));
        goalSelector.addGoal(3, new TemptGoal(this, 0.9, stack -> stack.is(Tags.Items.SEEDS), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Hurt by someone, it turns on the attacker, and so does every Beterabix within 16 blocks. */
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && source.getEntity() instanceof LivingEntity attacker && attacker != this && attacker.isAlive()
                && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator())) && !(attacker instanceof BeterabixEntity)) {
            for (BeterabixEntity member : level().getEntitiesOfClass(BeterabixEntity.class, getBoundingBox().inflate(GROUP_RANGE), b -> b.isAlive() && !b.isBaby()))
                member.setTarget(attacker);
        }
        return hit;
    }
    /** The grudge ends when the attacker dies, gets away, or turns out to be in creative mode. */
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 32 * 32 || target instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
        return hit;
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Tags.Items.SEEDS); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return MonsterUpdate4.BETERABIX.get().create(level); }

    @Override protected SoundEvent getAmbientSound() { return isAggressive() ? SoundEvents.GOAT_SCREAMING_AMBIENT : SoundEvents.ROOTED_DIRT_STEP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ROOTED_DIRT_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CROP_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ROOTED_DIRT_STEP, 0.3F, 1.4F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.3F; }
    @Override protected float getSoundVolume() { return 0.7F; }
}
