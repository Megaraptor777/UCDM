package net.megonha.ucdm.structure;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the Lurkers leave in their homes: the Ice Lurker's frozen web, the Fire Lurker's ember web and the Giga Lurker's venom. */
public final class NestBlocks {
    private NestBlocks() { }
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredBlock<FrozenWeb> FROZEN_WEB = BLOCKS.register("frozen_web", () -> new FrozenWeb(web(MapColor.ICE).sound(SoundType.GLASS)));
    public static final DeferredBlock<EmberWeb> EMBER_WEB = BLOCKS.register("ember_web", () -> new EmberWeb(web(MapColor.COLOR_ORANGE).sound(SoundType.COBWEB).lightLevel(state -> 6)));
    public static final DeferredBlock<Venom> VENOM = BLOCKS.register("venom", () -> new Venom(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
            .noCollission().noOcclusion().strength(0.5F).sound(SoundType.SLIME_BLOCK).lightLevel(state -> 7).pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, e) -> false)));
    public static final DeferredItem<BlockItem> FROZEN_WEB_ITEM = ITEMS.registerSimpleBlockItem(FROZEN_WEB);
    public static final DeferredItem<BlockItem> EMBER_WEB_ITEM = ITEMS.registerSimpleBlockItem(EMBER_WEB);
    public static final DeferredItem<BlockItem> VENOM_ITEM = ITEMS.registerSimpleBlockItem(VENOM);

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

    /** A shallow, still pool: it drags at the legs and poisons, and the Lurkers, who are immune to poison, only wade in it. */
    public static class Venom extends Block {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);
        public Venom(Properties properties) { super(properties); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
        @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
        @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }
        @Override protected boolean skipRendering(BlockState state, BlockState next, net.minecraft.core.Direction side) { return next.is(this) || super.skipRendering(state, next, side); }
        @Override public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.entity.Mob mob) { return PathType.DAMAGE_OTHER; }
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (!(entity instanceof LivingEntity living)) return;
            var poison = new MobEffectInstance(MobEffects.POISON, 100, 1);
            if (!living.canBeAffected(poison)) return;
            // Only sideways, so that one can still jump out.
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.6, 1, 0.6));
            if (!level.isClientSide && level.getGameTime() % 20 == 0) living.addEffect(poison);
        }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!level.getBlockState(pos.above()).isAir()) return;
            double x = pos.getX() + random.nextDouble(), z = pos.getZ() + random.nextDouble(), top = pos.getY() + 0.9;
            if (random.nextInt(10) == 0) level.addParticle(ParticleTypes.ITEM_SLIME, x, top, z, 0, 0.05, 0);
            if (random.nextInt(40) == 0) level.addParticle(ParticleTypes.SNEEZE, x, top, z, 0, 0.03, 0);
            if (random.nextInt(200) == 0) level.playLocalSound(x, top, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.7F, 0.6F + random.nextFloat() * 0.3F, false);
        }
    }
}
