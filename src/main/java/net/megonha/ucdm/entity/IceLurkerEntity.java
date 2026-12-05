package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Ice Lurker: a frost-blue Lurker of the frozen biomes, out at night in packs of up to eight. It climbs walls, its bite
 * freezes, and it breathes a freezing gust (3 freezing damage every 2 ticks, through invulnerability frames) that
 * slows and freezes whatever it touches, never another Ice Lurker. Immune to poison, slowness and freezing. Drops ice,
 * snowballs, frozen scales and rotten flesh.
 */
public class IceLurkerEntity extends ElementalLurkerEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "frozen_biomes"));
    public static final float BREATH_DAMAGE = 3;

    public IceLurkerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.MOVEMENT_SPEED, 0.43)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected Breath.Kind kind() { return Breath.Kind.FROST; }
    @Override protected float breathDamage() { return BREATH_DAMAGE; }
    @Override protected Vec3 mouth(int index) { return new Vec3(0, 2.6, 2.8); }

    /** Every bite freezes. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) Breath.freeze(victim, 80);
        return hit;
    }
    @Override public boolean canFreeze() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect); }
    @Override public boolean hurt(DamageSource source, float amount) { return !source.is(DamageTypeTags.IS_FREEZING) && super.hurt(source, amount); }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(6) == 0)
            level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.8), getY() + getBbHeight() * random.nextDouble(), getRandomZ(0.8), 0, -0.02, 0);
    }

    /** Frozen biomes, at night, on the surface. */
    public static boolean canSpawn(EntityType<IceLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos));
    }
    @Override protected SoundEvent getAmbientSound() { return UCDM.GRIM_LURKER_AMBIENT.get(); }
    @Override public void playAmbientSound() { playSound(getAmbientSound(), 1.2F, 1.1F + random.nextFloat() * 0.1F); playSound(SoundEvents.POWDER_SNOW_BREAK, 0.8F, 0.6F); }
}
