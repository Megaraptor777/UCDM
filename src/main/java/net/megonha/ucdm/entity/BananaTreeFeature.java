package net.megonha.ucdm.entity;

import net.megonha.ucdm.block.BananaSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A wild banana tree (0.32.0) on the sand or grass of a beach, the same tree a sapling grows into. It is placed on the
 * surface the placement found, never in water.
 */
public class BananaTreeFeature extends Feature<NoneFeatureConfiguration> {
    public BananaTreeFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level(); BlockPos pos = context.origin();
        var ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.SAND) && !ground.is(BlockTags.DIRT)) return false;
        if (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()) return false;
        return BananaSaplingBlock.build(level, pos, context.random());
    }
}
