package net.megonha.ucdm.entity;

import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An Exsanguinated: the black blood of one of Scathrax's victims, standing again in its shape, a dark red silhouette of it with
 * part of its strength. It hunts what he hunts for half a minute, then melts; it leaves nothing for him to drink.
 */
public class BloodHuskEntity extends Monster {
    /** Type, Player (uuid and name), Width, Height: enough for the client to draw whoever died. */
    private static final EntityDataAccessor<CompoundTag> SHAPE = SynchedEntityData.defineId(BloodHuskEntity.class, EntityDataSerializers.COMPOUND_TAG);
    public static final int LIFE = 600, RISE = 16, MELT = 20;
    private UUID master;
    private int age;
    /** Client only: the creature it is drawn as. */
    @Nullable public LivingEntity likeness;

    public BloodHuskEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 0; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(SHAPE, new CompoundTag()); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> tickCount > RISE));
    }

    /** What has to be remembered of someone who died for it to rise again. */
    static CompoundTag describe(LivingEntity victim) {
        CompoundTag tag = new CompoundTag(); var damage = victim.getAttribute(Attributes.ATTACK_DAMAGE);
        tag.putString("Type", BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString());
        tag.putFloat("Width", victim.getBbWidth()); tag.putFloat("Height", victim.getDimensions(Pose.STANDING).height());
        tag.putFloat("Health", Mth.clamp(victim.getMaxHealth() * 0.4F, 10, 120)); tag.putFloat("Damage", Mth.clamp(damage == null ? 4 : (float) damage.getValue(), 4, 20));
        if (victim instanceof Player player) { tag.putUUID("Player", player.getUUID()); tag.putString("PlayerName", player.getGameProfile().getName()); }
        if (victim.isBaby()) tag.putBoolean("Baby", true);
        return tag;
    }
    void setup(ScathraxEntity master, CompoundTag shape) { this.master = master.getUUID(); shape(shape); setHealth(getMaxHealth()); }
    private void shape(CompoundTag shape) {
        entityData.set(SHAPE, shape); refreshDimensions();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(shape.getFloat("Health")); getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(shape.getFloat("Damage"));
    }
    public CompoundTag shape() { return entityData.get(SHAPE); }
    public Optional<EntityType<?>> victimType() { return EntityType.byString(shape().getString("Type")); }
    public boolean serves(Entity boss) { return master != null && boss != null && master.equals(boss.getUUID()); }
    @Nullable public ScathraxEntity master(ServerLevel server) { return master != null && server.getEntity(master) instanceof ScathraxEntity boss ? boss : null; }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        CompoundTag shape = entityData.get(SHAPE); float height = shape.getFloat("Height");
        return height <= 0 ? super.getDefaultDimensions(pose) : EntityDimensions.scalable(shape.getFloat("Width"), height).withEyeHeight(height * 0.85F);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) { super.onSyncedDataUpdated(key); if (SHAPE.equals(key)) { likeness = null; refreshDimensions(); } }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(4) == 0) level().addParticle(ScathraxEntity.BLOOD, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, -0.04, 0);
            return;
        }
        ServerLevel server = (ServerLevel) level(); ScathraxEntity boss = master(server);
        if (!isAlive()) return;
        if (++age > LIFE || boss == null || !boss.isAlive()) { melt(server); return; }
        if (age > LIFE - MELT) server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + 0.3, getZ(), 6, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0);
        if (tickCount % 10 != 0) return;
        LivingEntity target = boss.getTarget();
        if (target == null || !target.isAlive() || !BossTargeting.validVictim(boss, target)) {
            target = null; double nearest = 32 * 32;
            for (LivingEntity candidate : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32), e -> foe(boss, e) && (e instanceof Player || e == getLastHurtByMob()))) if (distanceToSqr(candidate) < nearest) { nearest = distanceToSqr(candidate); target = candidate; }
        }
        setTarget(target);
        if (target != null) getPersistentData().putUUID("UcdmRevealedAggressor", target.getUUID());   // what his master sees, it finds
        if (target == null && distanceToSqr(boss) > 100) getNavigation().moveTo(boss, 1);
    }
    private boolean foe(ScathraxEntity boss, LivingEntity victim) { return victim != this && !(victim instanceof BloodHuskEntity other && other.serves(boss)) && BossTargeting.validVictim(boss, victim); }
    private void melt(ServerLevel server) {
        server.sendParticles(BloodPoolEntity.BLACK_BLOOD, getX(), getY() + getBbHeight() * 0.4, getZ(), 40, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.05);
        playSound(UCDM.SCATHRAX_SPLASH.get(), 1.2F, 0.9F); discard();
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim) || !(level() instanceof ServerLevel server)) return false;
        ScathraxEntity boss = master(server);
        if (boss == null || !foe(boss, victim)) return false;
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }
    @Override public boolean canAttack(LivingEntity target) { return !(target instanceof BloodHuskEntity) && !(level() instanceof ServerLevel server && serves(target)) && super.canAttack(target); }
    @Override public boolean isAlliedTo(Entity other) { return serves(other) || other instanceof BloodHuskEntity husk && master != null && master.equals(husk.master) || super.isAlliedTo(other); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Entity attacker && (serves(attacker) || attacker instanceof BloodHuskEntity)) return false;
        return super.hurt(source, amount);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(UCDM.REGENERATIVE_BOND) && super.canBeAffected(effect); }
    @Override public boolean fireImmune() { return true; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public void die(DamageSource source) { super.die(source); if (level() instanceof ServerLevel server) melt(server); }
    @Override protected boolean isSunBurnTick() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return true; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SCULK_CLICKING_STOP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }
    @Override public float getVoicePitch() { return 0.5F + random.nextFloat() * 0.15F; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.HONEY_BLOCK_STEP, 0.4F, 0.6F); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.put("Shape", shape()); tag.putInt("Age", age); if (master != null) tag.putUUID("Master", master); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Shape")) { float health = getHealth(); shape(tag.getCompound("Shape")); setHealth(health); }
        age = tag.getInt("Age"); master = tag.hasUUID("Master") ? tag.getUUID("Master") : null;
    }
}
