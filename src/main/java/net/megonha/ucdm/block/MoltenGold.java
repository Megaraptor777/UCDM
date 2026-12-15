package net.megonha.ucdm.block;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ouro Derretido (0.34.0): the pool the gold altar melts into when Penasyd is called. A shallow, glowing liquid of
 * 1 to 8 layers (2 pixels each) that does not flow: it is laid out by the ritual, deepest where the gold blocks
 * stood, and cools away a layer at a time, the shallow edges first, until nothing is left. Walking through it slows
 * and burns. It has no item and drops nothing.
 */
public final class MoltenGold {
    private MoltenGold() { }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 8);
    /** Ticks for one layer to cool, plus up to the same again at random, so the pool shrinks unevenly. */
    static final int COOL_TICKS = 60;

    public static final DeferredBlock<MoltenGoldBlock> BLOCK = BLOCKS.register("molten_gold", () -> new MoltenGoldBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.GOLD).noCollission().strength(-1, 3_600_000).noLootTable().replaceable().pushReaction(PushReaction.DESTROY)
            .lightLevel(state -> 9 + state.getValue(LAYERS) / 2).sound(SoundType.EMPTY).isValidSpawn((s, l, p, e) -> false)));

    public static void register(IEventBus bus) { BLOCKS.register(bus); }

    public static BlockState layers(int layers) { return BLOCK.get().defaultBlockState().setValue(LAYERS, Math.max(1, Math.min(8, layers))); }

    public static class MoltenGoldBlock extends Block {
        private static final VoxelShape[] SHAPES = new VoxelShape[9];
        static { for (int i = 1; i <= 8; i++) SHAPES[i] = Block.box(0, 0, 0, 16, i * 2, 16); }

        public MoltenGoldBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(LAYERS, 8)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LAYERS); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[state.getValue(LAYERS)]; }
        @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            if (!old.is(this)) level.scheduleTick(pos, this, COOL_TICKS + level.random.nextInt(COOL_TICKS));
        }
        /** One layer cools away; the last one leaves a puff of smoke and a hiss. */
        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            int layers = state.getValue(LAYERS);
            if (layers > 1) {
                level.setBlock(pos, state.setValue(LAYERS, layers - 1), 2);
                level.scheduleTick(pos, this, COOL_TICKS + random.nextInt(COOL_TICKS));
                if (random.nextInt(3) == 0) level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + layers / 8.0, pos.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.01);
                return;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.01);
            if (random.nextInt(3) == 0) level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F + random.nextFloat() * 0.3F);
        }
        /** Hot: it slows whoever wades in and sets them on fire (fire-immune creatures, like Penasyd, only wade). */
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (entity.getY() > pos.getY() + state.getValue(LAYERS) / 8.0) return;
            entity.makeStuckInBlock(state, new Vec3(0.7, 0.85, 0.7));
            if (level.isClientSide || entity.fireImmune() || !(entity instanceof LivingEntity)) return;
            entity.igniteForSeconds(4);
            entity.hurt(level.damageSources().hotFloor(), 2);
        }
        /** Bubbles and pops, like lava. */
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            double top = pos.getY() + state.getValue(LAYERS) / 8.0;
            if (random.nextInt(6) == 0) level.addParticle(ParticleTypes.LAVA, pos.getX() + random.nextDouble(), top, pos.getZ() + random.nextDouble(), 0, 0, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.FLAME, pos.getX() + random.nextDouble(), top, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
            if (random.nextInt(60) == 0) level.playLocalSound(pos.getX() + 0.5, top, pos.getZ() + 0.5, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.3F, 0.9F + random.nextFloat() * 0.3F, false);
        }
    }
}
