package net.megonha.ucdm.structure;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the Lurkers leave in their homes: the Ice Lurker's frozen web, and the Fire Lurker's ember web. The Giga Lurker's venom is a liquid ({@link net.megonha.ucdm.fluid.Liquids}). */
public final class NestBlocks {
    private NestBlocks() { }
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredBlock<FrozenWeb> FROZEN_WEB = BLOCKS.register("frozen_web", () -> new FrozenWeb(web(MapColor.ICE).sound(SoundType.GLASS)));
    public static final DeferredBlock<EmberWeb> EMBER_WEB = BLOCKS.register("ember_web", () -> new EmberWeb(web(MapColor.COLOR_ORANGE).sound(SoundType.COBWEB).lightLevel(state -> 6)));
    public static final DeferredItem<BlockItem> FROZEN_WEB_ITEM = ITEMS.registerSimpleBlockItem(FROZEN_WEB);
    public static final DeferredItem<BlockItem> EMBER_WEB_ITEM = ITEMS.registerSimpleBlockItem(EMBER_WEB);

    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }

    /** Brittle next to a cobweb: any tool cuts it. */
    private static BlockBehaviour.Properties web(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().strength(0.8F).pushReaction(PushReaction.DESTROY);
    }
    private static void glitter(Level level, BlockPos pos, RandomSource random, ParticleOptions particle, int rarity) {
        if (random.nextInt(rarity) == 0) level.addParticle(particle, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
    }

    /** Holds like a cobweb, and freezes like powder snow. */
    public static class FrozenWeb extends WebBlock {
        public FrozenWeb(Properties properties) { super(properties); }
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            super.entityInside(state, level, pos, entity);
            // Out of the snow an entity thaws by 2 a tick, so this gains on it.
            if (!level.isClientSide && entity instanceof LivingEntity && entity.canFreeze())
                entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze() + 60, entity.getTicksFrozen() + 4));
        }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) { glitter(level, pos, random, ParticleTypes.SNOWFLAKE, 24); }
    }

    /** Holds like a cobweb, and sets fire to whoever is not used to it. */
    public static class EmberWeb extends WebBlock {
        public EmberWeb(Properties properties) { super(properties); }
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            super.entityInside(state, level, pos, entity);
            if (!level.isClientSide && entity instanceof LivingEntity && !entity.fireImmune()) entity.igniteForSeconds(3);
        }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            glitter(level, pos, random, ParticleTypes.SMALL_FLAME, 24);
            if (random.nextInt(400) == 0) level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F, 0.8F + random.nextFloat() * 0.4F, false);
        }
    }
}
