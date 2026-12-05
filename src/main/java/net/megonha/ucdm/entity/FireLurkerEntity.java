package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Fire Lurker: a two-headed Lurker of the Nether's crimson forests and wastes. It climbs walls, sets its prey alight
 * with every bite, and each of its heads breathes fire on its own (5 damage every 2 ticks, through invulnerability
 * frames), one at a time or both at once; the fire never harms another Fire Lurker. Immune to fire and poison, it
 * swims in lava faster than it walks. Drops leather, blaze powder and cooked beef.
 */
public class FireLurkerEntity extends ElementalLurkerEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "fire_lurker_biomes"));
    public static final float BREATH_DAMAGE = 5;

    public FireLurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.LAVA, 0); setPathfindingMalus(PathType.DANGER_FIRE, 0); setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }
    @Override protected Breath.Kind kind() { return Breath.Kind.FIRE; }
    @Override protected float breathDamage() { return BREATH_DAMAGE; }
    @Override protected int heads() { return 2; }
    /**
     * The two mouths, side by side, up front: the lower edge of each snout, where the jaws part. The first head is on
     * his left (Blockbench -x) and the second on his right, so the first mouth is a negative step to the right.
     */
    @Override protected Vec3 mouth(int index) { return new Vec3(index == 0 ? -0.36 : 0.55, 2.6, 2.75); }

    /** Every bite sets the victim alight. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) target.igniteForSeconds(6);
        return hit;
    }
    @Override public boolean fireImmune() { return true; }
    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isInLava()) Breath.lavaSwim(this, input, 1.4F); else super.travel(input);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(5) == 0)
            level().addParticle(random.nextBoolean() ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, getRandomX(0.8), getY() + getBbHeight() * (0.5 + random.nextDouble() * 0.5), getRandomZ(0.8), 0, 0.03, 0);
    }

    /** Crimson forests and nether wastes. */
    public static boolean canSpawn(EntityType<FireLurkerEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
    }
    @Override protected SoundEvent getAmbientSound() { return UCDM.GRIM_LURKER_AMBIENT.get(); }
    @Override public void playAmbientSound() { playSound(getAmbientSound(), 1.2F, 0.75F + random.nextFloat() * 0.1F); playSound(SoundEvents.BLAZE_BURN, 0.8F, 0.6F); }
}
