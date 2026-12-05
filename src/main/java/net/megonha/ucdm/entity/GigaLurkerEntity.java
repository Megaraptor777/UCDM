package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Giga Lurker: a Grim Lurker grown to monstrous size, out on the plains and meadows at night. It hunts animals,
 * villagers and players, spits huge globs of venom and poisons whatever it bites, and poison cannot touch it. Smaller,
 * weaker monsters are afraid of it and run when they see it coming.
 */
public class GigaLurkerEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "giga_lurker_biomes"));
    public static final float SPIT_DAMAGE = 14;
    static final int SPIT_COOLDOWN = 100, SPIT_WINDUP = 12;
    static final byte SPIT_EVENT = 62;
    public static final double FEAR_RANGE = 20;
    /** Model pixels to blocks at its 2.75 scale. */
    static final double PX = 2.75 / 16;
    public final AnimationState spitAnimation = new AnimationState();
    private int spitCooldown = 60;

    public GigaLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 60; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 28)
                .add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_KNOCKBACK, 1.5);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new SpitGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && spitCooldown > 0) spitCooldown--;
    }

    /** Every bite leaves its venom behind. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 2), this);
        return hit;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }

    /** The mouth, at the tip of its long head. */
    Vec3 mouth() { return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(48 * PX)).add(0, 42 * PX, 0); }
    PoisonSpitEntity spit(LivingEntity target) {
        PoisonSpitEntity spit = new PoisonSpitEntity(level(), this).strength(SPIT_DAMAGE, 2);
        Vec3 mouth = mouth();
        spit.setPos(mouth);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        spit.shoot(aim.x, aim.y + 0.0051 * flat * flat, aim.z, 1.4F, 1);
        level().addFreshEntity(spit);
        playSound(SoundEvents.LLAMA_SPIT, 2.5F, 0.35F);
        return spit;
    }
    @Override public void handleEntityEvent(byte id) { if (id == SPIT_EVENT) spitAnimation.start(tickCount); else super.handleEntityEvent(id); }

    /** Stops, rears its head back and spits venom at prey between 8 and 28 blocks away and in sight. */
    class SpitGoal extends Goal {
        private int ticks;
        SpitGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || spitCooldown > 0) return false;
            double distance = distanceTo(target);
            return distance >= 8 && distance <= 28 && hasLineOfSight(target) && random.nextInt(3) == 0;
        }
        @Override public boolean canContinueToUse() { return ticks < SPIT_WINDUP + 8 && getTarget() != null && getTarget().isAlive(); }
        @Override public void start() { ticks = 0; getNavigation().stop(); level().broadcastEntityEvent(GigaLurkerEntity.this, SPIT_EVENT); }
        @Override public void stop() { spitCooldown = SPIT_COOLDOWN + random.nextInt(60); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget(); if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (++ticks == SPIT_WINDUP) spit(target);
        }
    }

    // --- Fear: smaller, weaker monsters run from it ---
    /** Whether {@code mob} is a monster small and weak enough to fear a Giga Lurker (never a boss, nor another Giga Lurker). */
    public static boolean fears(PathfinderMob mob, LivingEntity giga) {
        return mob instanceof Enemy && !(mob instanceof GigaLurkerEntity) && BossCategory.of(mob) == null && mob.getMaxHealth() < giga.getMaxHealth()
                && mob.getBbWidth() * mob.getBbHeight() < giga.getBbWidth() * giga.getBbHeight();
    }
    /** The fear, as a goal every monster gets when it enters the world (once). */
    static class FleeGoal extends AvoidEntityGoal<GigaLurkerEntity> {
        FleeGoal(PathfinderMob mob) { super(mob, GigaLurkerEntity.class, (float) FEAR_RANGE, 1.1, 1.4, giga -> fears(mob, giga)); }
    }
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob mob) || !(mob instanceof Enemy) || mob instanceof GigaLurkerEntity
                || BossCategory.of(mob) != null) return;
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof FleeGoal)) mob.goalSelector.addGoal(1, new FleeGoal(mob));
    }

    /** Plains and meadows at night, under the open sky. */
    public static boolean canSpawn(EntityType<GigaLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return UCDM.GRIM_LURKER_AMBIENT.get(); }
    @Override public void playAmbientSound() { playSound(getAmbientSound(), 2.5F, 0.55F + random.nextFloat() * 0.05F); }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 1.2F, 0.4F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.5F; }
    @Override protected float getSoundVolume() { return 2.5F; }
}
