package net.megonha.ucdm.entity;

import java.util.EnumSet;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Arkarnis: a huge night stalker of plains and meadows. It hunts slowly and calmly, turning translucent (never
 * invisible) so that animals, which run from its face, let it come close. From six to twenty blocks away it can break
 * into a sonic dash at its prey, which drops the translucency for a while. Its bite brings wither and weakness.
 * Immune to poison and wither.
 */
public class ArkarnisEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "arkarnis_biomes"));
    static final double STALK_SPEED = 0.55, CHARGE_SPEED = 1.15, FLEE_RANGE = 14;
    static final int DASH_WINDUP = 12, DASH_TICKS = 9, DASH_COOLDOWN = 140, REVEALED_AFTER_DASH = 120;
    static final byte DASH_WINDUP_EVENT = 70, DASH_EVENT = 71;
    private static final EntityDataAccessor<Boolean> STALKING = SynchedEntityData.defineId(ArkarnisEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState dashAnimation = new AnimationState();
    private int dashCooldown = 60, revealed;
    /** Client: 0 solid to 1 fully stalking, eased so it fades rather than blinks. */
    public float stealth, stealthO;

    public ArkarnisEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 20; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.43).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.ATTACK_KNOCKBACK, 0.8);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(STALKING, false); }
    public boolean stalking() { return entityData.get(STALKING); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.WITHER) && super.canBeAffected(effect);
    }

    /** Its bite withers and weakens. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 1), this);
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1), this);
            if (level() instanceof ServerLevel server)
                server.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6), target.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.2F, 0.6F);
        }
        return hit;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            stealthO = stealth;
            stealth = Mth.approach(stealth, stalking() ? 1 : 0, 0.06F);
            if (stalking() && random.nextInt(6) == 0)   // a faint wisp of shadow trails the stalker
                level().addParticle(ParticleTypes.SMOKE, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0.01, 0);
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (dashCooldown > 0) dashCooldown--;
        if (revealed > 0) revealed--;
        if (tickCount % 10 == 0 && !stalking()) scareAnimals();
    }
    /** Seen plainly, its face sends every animal nearby running. */
    private void scareAnimals() {
        for (Animal animal : level().getEntitiesOfClass(Animal.class, getBoundingBox().inflate(FLEE_RANGE), a -> a.isAlive() && MonsterUpdate.isPrey(a) && a.hasLineOfSight(this))) {
            Vec3 away = DefaultRandomPos.getPosAway(animal, 16, 7, position());
            if (away != null) animal.getNavigation().moveTo(away.x, away.y, away.z, 1.7);
        }
    }
    void setStalking(boolean stalking) { if (stalking() != stalking) entityData.set(STALKING, stalking); }

    @Override public void handleEntityEvent(byte id) {
        if (id == DASH_WINDUP_EVENT) dashAnimation.start(tickCount);
        else if (id == DASH_EVENT) {
            for (int i = 0; i < 12; i++) level().addParticle(ParticleTypes.CLOUD, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0.05, 0);
            level().addParticle(ParticleTypes.SONIC_BOOM, getX(), getY(0.5), getZ(), 0, 0, 0);
        } else super.handleEntityEvent(id);
    }

    /**
     * Stalks the prey slowly and translucent while it is far, closes in openly when near, and from six to twenty
     * blocks may wind up and dash at it; the bite lands when it is in reach.
     */
    class HuntGoal extends Goal {
        private int dashTick = -1, attackCooldown;
        private Vec3 dashDir;
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean canContinueToUse() { return canUse() || dashTick >= 0; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { setStalking(false); dashTick = -1; getNavigation().stop(); }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (attackCooldown > 0) attackCooldown--;
            if (dashTick >= 0) { tickDash(target); return; }
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            double distance = distanceTo(target);
            boolean far = distance > 8;
            setStalking(far && revealed <= 0);
            if (far && distance < 20 && dashCooldown <= 0 && hasLineOfSight(target) && random.nextInt(25) == 0) {
                dashTick = 0; dashCooldown = DASH_COOLDOWN; getNavigation().stop();
                level().broadcastEntityEvent(ArkarnisEntity.this, DASH_WINDUP_EVENT);
                playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.4F);
                return;
            }
            if (tickCount % 5 == 0) getNavigation().moveTo(target, far ? STALK_SPEED : CHARGE_SPEED);
            double reach = getBbWidth() * 0.9 + target.getBbWidth() * 0.5 + 1.2;
            if (distance <= reach && attackCooldown <= 0) {
                attackCooldown = 20;
                swing(InteractionHand.MAIN_HAND);
                doHurtTarget(target);
            }
        }

        private void tickDash(LivingEntity target) {
            dashTick++;
            setStalking(false); revealed = REVEALED_AFTER_DASH;
            if (dashTick < DASH_WINDUP) {   // crouch, then...
                if (target != null) getLookControl().setLookAt(target, 60, 30);
                setDeltaMovement(getDeltaMovement().multiply(0.3, 1, 0.3));
                return;
            }
            if (dashTick == DASH_WINDUP) {   // ...the sonic burst
                Vec3 to = target != null ? target.position().subtract(position()) : getLookAngle();
                dashDir = new Vec3(to.x, 0, to.z).normalize();
                level().broadcastEntityEvent(ArkarnisEntity.this, DASH_EVENT);
                playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.3F);
            }
            setDeltaMovement(dashDir.x * 1.6, Math.min(getDeltaMovement().y, 0.1), dashDir.z * 1.6);
            hasImpulse = true;
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.4), getZ(), 2, 0.3, 0.3, 0.3, 0);
            if (target != null && getBoundingBox().inflate(0.8).intersects(target.getBoundingBox())) {
                swing(InteractionHand.MAIN_HAND);
                doHurtTarget(target);
                target.push(dashDir.x * 1.2, 0.35, dashDir.z * 1.2);
                dashTick = -1;
                return;
            }
            if (dashTick >= DASH_WINDUP + DASH_TICKS) dashTick = -1;
        }
    }

    public static boolean canSpawn(EntityType<ArkarnisEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }

    @Override protected SoundEvent getAmbientSound() { return stalking() ? null : SoundEvents.WARDEN_AMBIENT; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7F; }
}
