package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Snakarrot: a carrot grown into a serpent, reared up like a cobra, that comes out at night on the plains, savannas
 * and meadows. It hunts animals, villagers and players; its bite can poison (half the time, Poison II for 7 s), and
 * no poison harms it. It slithers over steps of a block. Drops carrots.
 */
public class SnakarrotEntity extends Monster {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "snakarrot_biomes"));
    public static final float POISON_CHANCE = 0.5F;
    public static final int POISON_TICKS = 140;
    private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.45F, 0.85F, 0.1F), 1.2F);

    public SnakarrotEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 12; }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, MonsterUpdate::isPrey));
    }

    /** A reared-up serpent strikes from above: its reach is longer than its narrow body suggests. */
    @Override protected net.minecraft.world.phys.AABB getAttackBoundingBox() { return super.getAttackBoundingBox().inflate(1.2, 0, 1.2); }

    /** The bite: half the time it poisons (Poison II for 7 s), with a spray of green venom. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim && level() instanceof ServerLevel server) {
            if (random.nextFloat() < POISON_CHANCE) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1), this);
                server.sendParticles(VENOM, victim.getX(), victim.getY(0.6), victim.getZ(), 16, 0.3, 0.4, 0.3, 0.05);
                server.sendParticles(ParticleTypes.ITEM_SLIME, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
            }
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.7F, 1.6F);
        }
        return hit;
    }

    /** No poison harms it. */
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !effect.is(MobEffects.POISON) && super.canBeAffected(effect); }

    /** Plains, savannas and meadows, at night, on the surface. */
    public static boolean canSpawn(EntityType<SnakarrotEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) return false;
        return MobSpawnType.ignoresLightRequirements(reason) || level.canSeeSky(pos);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.CAT_HISS; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ROOTED_DIRT_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CROP_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ROOTED_DIRT_STEP, 0.4F, 0.7F); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.6F; }
    @Override public int getAmbientSoundInterval() { return 160; }
}
