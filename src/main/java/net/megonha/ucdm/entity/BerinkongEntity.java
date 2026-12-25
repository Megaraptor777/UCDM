package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;

/**
 * Berinkong: a purple gorilla with a tall crest and an open red mouth, the slimmer and taller cousin of the Killer Kazuo, out
 * at night in jungles and plains. It fights as every {@link ApeEntity} does. Drops leather, bananas, raw beef and the purple
 * yeast that grows in its fur, from living in the cellars of old wineries.
 */
public class BerinkongEntity extends ApeEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "berinkong_biomes"));
    private static final ModelPaths PATHS = new ModelPaths("berinkong");

    public BerinkongEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 20; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 130).add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }
    @Override ModelPaths paths() { return PATHS; }
    /** 6 blocks tall on its knuckles. */
    @Override public float drawnScale() { return 2.043F; }

    /** Jungles and plains, at night, on the surface. */
    public static boolean canSpawn(EntityType<BerinkongEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos));
    }
    @Override SoundEvent roarSound() { return SoundEvents.RAVAGER_ROAR; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.POLAR_BEAR_WARNING; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.8F; }
}
