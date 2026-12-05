package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Mogger: a little ice-blue imp of the frozen biomes that flies about on the fins of its head, out at night, usually
 * near igloos and its own snow dens. It pelts animals, villagers and players with snowballs that hurt and freeze
 * (3 damage) and now and then hurls an absurdly big block of ice (8 damage, freezing too). Fragile (8 health), it is
 * immune to freezing and slowness. Drops ice and snowballs.
 */
public class MoggerEntity extends Monster implements RangedAttackMob {
    public static final TagKey<Biome> BIOMES = IceLurkerEntity.BIOMES;
    public static final float SNOWBALL_DAMAGE = 3, ICE_DAMAGE = 8;

    public MoggerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 6;
        moveControl = new FlyingMoveControl(this, 10, true);
        setNoGravity(true);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.45).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false); navigation.setCanFloat(true); navigation.setCanPassDoors(true);
        return navigation;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 25, 40, 14));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, MoggerEntity.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** A snowball most of the time; one in five, a block of ice far too big for it. */
    @Override public void performRangedAttack(LivingEntity target, float power) { throwAt(target, random.nextInt(5) == 0); }
    public ThrowableItemProjectile throwAt(LivingEntity target, boolean ice) {
        ThrowableItemProjectile shot = ice ? new IceChunk(level(), this) : new FrostSnowball(level(), this);
        shot.setPos(getX(), getEyeY() + 0.1, getZ());
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(shot.position());
        double flat = aim.horizontalDistance();
        shot.shoot(aim.x, aim.y + flat * (ice ? 0.2 : 0.12), aim.z, ice ? 1.0F : 1.5F, 3);
        level().addFreshEntity(shot);
        playSound(ice ? SoundEvents.GLASS_PLACE : SoundEvents.SNOWBALL_THROW, 1, 0.5F + random.nextFloat() * 0.3F);
        return shot;
    }

    @Override public boolean canFreeze() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect); }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypeTags.IS_FREEZING) && super.hurt(source, amount); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(8) == 0)
            level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.5), getY(), getRandomZ(0.5), 0, -0.04, 0);
    }

    /** Frozen biomes, at night (and in its dens). */
    public static boolean canSpawn(EntityType<MoggerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos));
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SNOW_GOLEM_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SNOW_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SNOW_GOLEM_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 1.5F; }

    /** The Mogger's snowball: 3 damage, and the victim freezes. */
    public static class FrostSnowball extends ThrowableItemProjectile {
        public FrostSnowball(EntityType<? extends FrostSnowball> type, Level level) { super(type, level); }
        FrostSnowball(Level level, LivingEntity owner) { super(MonsterUpdate7.FROST_SNOWBALL.get(), owner, level); }
        @Override protected Item getDefaultItem() { return Items.SNOWBALL; }
        @Override protected boolean canHitEntity(Entity target) { return !(target instanceof MoggerEntity) && super.canHitEntity(target); }
        @Override protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (result.getEntity() instanceof LivingEntity victim && victim.hurt(damageSources().thrown(this, getOwner()), SNOWBALL_DAMAGE)) Breath.freeze(victim, 60);
        }
        @Override protected void onHit(HitResult result) {
            super.onHit(result);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SNOWBALL)), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.08);
                discard();
            }
        }
    }

    /** The block of ice: 8 damage and freezing, shattering where it lands. */
    public static class IceChunk extends ThrowableItemProjectile {
        public IceChunk(EntityType<? extends IceChunk> type, Level level) { super(type, level); }
        IceChunk(Level level, LivingEntity owner) { super(MonsterUpdate7.ICE_CHUNK.get(), owner, level); }
        @Override protected Item getDefaultItem() { return Items.ICE; }
        @Override protected double getDefaultGravity() { return 0.05; }
        @Override protected boolean canHitEntity(Entity target) { return !(target instanceof MoggerEntity) && super.canHitEntity(target); }
        @Override protected void onHitEntity(EntityHitResult result) {
            super.onHitEntity(result);
            if (result.getEntity() instanceof LivingEntity victim && victim.hurt(damageSources().thrown(this, getOwner()), ICE_DAMAGE)) Breath.freeze(victim, 140);
        }
        @Override protected void onHit(HitResult result) {
            super.onHit(result);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), getX(), getY(), getZ(), 40, 0.5, 0.5, 0.5, 0.2);
                server.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, getSoundSource(), 1.2F, 0.7F);
                discard();
            }
        }
    }
}
