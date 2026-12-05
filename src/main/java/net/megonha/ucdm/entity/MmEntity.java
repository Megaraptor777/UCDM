package net.megonha.ucdm.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * MM: a wide walking candy of plains, cold and warm lands. It attacks everything that is not an MM, other monsters
 * included. Sometimes it grabs its victim in a deadly hug and squeezes it. After a few kills it is worn out: it sits
 * down and sleeps for a couple of minutes to get its energy back, waking up at once if anything hurts it.
 */
public class MmEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "mm_biomes"));
    public static final int HUG_TICKS = 40, HUG_COOLDOWN = 160;
    static final float HUG_SQUEEZE = 3, HUG_CRUSH = 10;
    static final byte HUG_EVENT = 74, CRUSH_EVENT = 75;
    private static final EntityDataAccessor<Boolean> SLEEPING = SynchedEntityData.defineId(MmEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HUGGING = SynchedEntityData.defineId(MmEntity.class, EntityDataSerializers.BOOLEAN);
    public final AnimationState crushAnimation = new AnimationState();
    private int kills, tiredAfter = 3 + 2, sleepTicks, hugTicks, hugCooldown = 60;
    @Nullable private LivingEntity hugged;
    /** Client: 0..1 weights of the sleeping and hugging poses. */
    public float sleepBlend, sleepBlendO, hugBlend, hugBlendO;

    public MmEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 8; tiredAfter = 3 + random.nextInt(3); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 24);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SLEEPING, false); builder.define(HUGGING, false);
    }
    public boolean sleeping() { return entityData.get(SLEEPING); }
    public boolean hugging() { return entityData.get(HUGGING); }
    public int kills() { return kills; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SleepGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override public boolean canUse() { return !sleeping() && !hugging() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !sleeping() && !hugging() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) { @Override public boolean canUse() { return !sleeping() && super.canUse(); } });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10) { @Override public boolean canUse() { return !sleeping() && super.canUse(); } });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) { @Override public boolean canUse() { return !sleeping() && super.canUse(); } });
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MmEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, MmEntity::victim) {
            @Override public boolean canUse() { return !sleeping() && super.canUse(); }
        });
    }
    /** Anything alive that is not an MM: players, villagers, animals and monsters alike. */
    static boolean victim(LivingEntity entity) {
        if (entity instanceof MmEntity || entity instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        if (entity instanceof Player player) return !player.isCreative() && !player.isSpectator();
        return entity instanceof Mob;
    }

    /** Wins grant a kill; enough of them and it needs a nap. */
    @Override public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean result = super.killedEntity(level, victim);
        if (++kills >= tiredAfter) fallAsleep();
        return result;
    }
    void fallAsleep() {
        kills = 0; tiredAfter = 3 + random.nextInt(3);
        sleepTicks = 2400 + random.nextInt(1200);   // two to three minutes
        releaseHug();
        setTarget(null); getNavigation().stop();
        entityData.set(SLEEPING, true);
        playSound(SoundEvents.PLAYER_BREATH, 1, 0.7F);
    }
    void wakeUp() { entityData.set(SLEEPING, false); sleepTicks = 0; }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && sleeping() && !level().isClientSide) { wakeUp(); playSound(SoundEvents.RAVAGER_STUNNED, 1, 1.6F); }
        return hit;
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && hugCooldown <= 0 && hugged == null && target instanceof LivingEntity living && living.isAlive() && canHug(living) && random.nextFloat() < 0.4F) startHug(living);
        return hit;
    }
    /** Nothing too wide to wrap its arms around, and no boss. */
    boolean canHug(LivingEntity target) { return target.getBbWidth() <= 1.6F && target.getBbHeight() <= 2.6F && BossCategory.of(target) == null; }
    void startHug(LivingEntity target) {
        hugged = target; hugTicks = 0; hugCooldown = HUG_COOLDOWN;
        entityData.set(HUGGING, true);
        getNavigation().stop();
        playSound(SoundEvents.HONEY_BLOCK_SLIDE, 1.2F, 0.8F);
        level().broadcastEntityEvent(this, HUG_EVENT);
    }
    void releaseHug() { hugged = null; hugTicks = 0; if (hugging()) entityData.set(HUGGING, false); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            sleepBlendO = sleepBlend; sleepBlend = Mth.approach(sleepBlend, sleeping() ? 1 : 0, 0.07F);
            hugBlendO = hugBlend; hugBlend = Mth.approach(hugBlend, hugging() ? 1 : 0, 0.2F);
            if (sleeping() && tickCount % 22 == 0)
                level().addParticle(UCDM.SLEEP_Z.get(), getX() + (random.nextDouble() - 0.5) * 0.6, getY() + getBbHeight() * 0.9, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0.03, 0);
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (hugCooldown > 0) hugCooldown--;
        if (sleeping()) {
            if (tickCount % 20 == 0) heal(1);
            if (tickCount % 60 == 0) playSound(UCDM.MOTHOK_SNORE.get(), 0.5F, 1.8F);
            if (--sleepTicks <= 0) { wakeUp(); playSound(SoundEvents.PLAYER_BURP, 1, 0.9F); }
        }
        if (hugged != null) tickHug();
    }
    /** Holds the victim right in front of it, squeezing, and crushes it at the end. */
    private void tickHug() {
        LivingEntity target = hugged;
        if (!target.isAlive() || target.distanceTo(this) > 4 || sleeping()) { releaseHug(); return; }
        hugTicks++;
        Vec3 front = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 0.1));
        target.teleportTo(front.x, getY() + 0.3, front.z);
        target.setDeltaMovement(Vec3.ZERO);
        getLookControl().setLookAt(target, 30, 30);
        if (hugTicks % 10 == 0 && hugTicks < HUG_TICKS) {
            target.hurt(damageSources().mobAttack(this), HUG_SQUEEZE);
            playSound(SoundEvents.HONEY_BLOCK_STEP, 1.2F, 0.7F + random.nextFloat() * 0.2F);
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        }
        if (hugTicks >= HUG_TICKS) {
            target.hurt(damageSources().mobAttack(this), HUG_CRUSH);
            Vec3 push = Vec3.directionFromRotation(0, yBodyRot);
            target.push(push.x * 0.8, 0.4, push.z * 0.8);
            playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, 0.6F);
            playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
            level().broadcastEntityEvent(this, CRUSH_EVENT);
            swing(InteractionHand.MAIN_HAND);
            releaseHug();
        }
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == HUG_EVENT) {
            for (int i = 0; i < 6; i++) level().addParticle(ParticleTypes.HEART, getRandomX(0.8), getY(0.8), getRandomZ(0.8), 0, 0.05, 0);
        } else if (id == CRUSH_EVENT) {
            crushAnimation.start(tickCount);
            for (int i = 0; i < 14; i++) level().addParticle(ParticleTypes.CRIT, getX(), getY(0.6), getZ(), (random.nextDouble() - 0.5) * 0.8, random.nextDouble() * 0.5, (random.nextDouble() - 0.5) * 0.8);
        } else super.handleEntityEvent(id);
    }

    /** Asleep it does nothing at all: no turning, no wandering, no looking around. */
    class SleepGoal extends Goal {
        SleepGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
        @Override public boolean canUse() { return sleeping(); }
        @Override public void start() { getNavigation().stop(); }
        @Override public void tick() { getNavigation().stop(); setDeltaMovement(getDeltaMovement().multiply(0, 1, 0)); }
    }

    @Override protected SoundEvent getAmbientSound() { return sleeping() ? null : SoundEvents.SLIME_SQUISH_SMALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HONEY_BLOCK_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.HONEY_BLOCK_BREAK; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.3F; }

    public static boolean canSpawn(EntityType<MmEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.ignoresLightRequirements(reason) || level.getBiome(pos).is(BIOMES));
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kills", kills); tag.putInt("TiredAfter", tiredAfter); tag.putInt("Sleep", sleeping() ? sleepTicks : 0);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        kills = tag.getInt("Kills"); if (tag.contains("TiredAfter")) tiredAfter = tag.getInt("TiredAfter");
        sleepTicks = tag.getInt("Sleep"); entityData.set(SLEEPING, sleepTicks > 0);
    }
}
