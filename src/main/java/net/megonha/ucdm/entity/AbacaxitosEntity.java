package net.megonha.ucdm.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;

/**
 * Abacaxitos: a walking pineapple from plains and savannas. Neutral: it minds its own business until something hurts
 * it or one of its kind nearby, then the whole bunch charges at the offender. Seeds tempt and breed it.
 */
public class AbacaxitosEntity extends Animal implements NeutralMob {
    private static final UniformInt ANGER_TIME = TimeUtil.rangeOfSeconds(20, 39);
    private static final double CALL_RANGE = 16;
    private int angerTime;
    @Nullable private UUID angerTarget;

    public AbacaxitosEntity(EntityType<? extends Animal> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(2, new BreedGoal(this, 0.9));
        goalSelector.addGoal(3, new TemptGoal(this, 0.9, stack -> stack.is(Tags.Items.SEEDS), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isAngryAt));
        targetSelector.addGoal(3, new ResetUniversalAngerTargetGoal<>(this, false));
    }

    /** When one is struck, every adult pineapple within 16 blocks joins the fight against the attacker. */
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof AbacaxitosEntity)
                && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            for (AbacaxitosEntity friend : level().getEntitiesOfClass(AbacaxitosEntity.class, getBoundingBox().inflate(CALL_RANGE), e -> e.isAlive() && !e.isBaby())) {
                friend.setPersistentAngerTarget(attacker.getUUID());
                friend.startPersistentAngerTimer();
                friend.setTarget(attacker);
            }
        }
        return hit;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        updatePersistentAnger((ServerLevel) level(), true);
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) playSound(SoundEvents.WOOD_HIT, 1, 0.8F + random.nextFloat() * 0.3F);
        return hit;
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Tags.Items.SEEDS); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return UCDM.ABACAXITOS.get().create(level); }

    @Override public int getRemainingPersistentAngerTime() { return angerTime; }
    @Override public void setRemainingPersistentAngerTime(int time) { angerTime = time; }
    @Nullable @Override public UUID getPersistentAngerTarget() { return angerTarget; }
    @Override public void setPersistentAngerTarget(@Nullable UUID target) { angerTarget = target; }
    @Override public void startPersistentAngerTimer() { setRemainingPersistentAngerTime(ANGER_TIME.sample(random)); }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); addPersistentAngerSaveData(tag); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); readPersistentAngerSaveData(level(), tag); }

    @Override protected SoundEvent getAmbientSound() { return isAngry() ? SoundEvents.SWEET_BERRY_BUSH_PLACE : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SWEET_BERRY_BUSH_BREAK; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BAMBOO_WOOD_HIT; }
}
