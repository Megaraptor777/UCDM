package net.megonha.ucdm.structure;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BogarasEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the great buildings that the beasts took over were made for: the vines of the Berinkong's winery, the giant strawberries of the Morangoceratops's greenhouse and the coils of the
 * Bogaras's power plant. The hot sauce and the wine are liquids ({@link net.megonha.ucdm.fluid.Liquids}). Textures by Recursos/estruturas/gerar_texturas.py.
 */
public final class WorksBlocks {
    private WorksBlocks() { }
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    public static final DeferredBlock<Block> GRAPE_VINE = BLOCKS.registerSimpleBlock("grape_vine", BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
            .strength(0.2F).sound(SoundType.AZALEA_LEAVES).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)
            .isValidSpawn((s, l, p, e) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<Block> STRAWBERRY_BLOCK = BLOCKS.registerSimpleBlock("strawberry_block", BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_RED).strength(1).sound(SoundType.WART_BLOCK).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<Coil> ELECTRIC_COIL = BLOCKS.register("electric_coil", () -> new Coil(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
            .strength(3, 6).sound(SoundType.COPPER).requiresCorrectToolForDrops().lightLevel(state -> 9).isValidSpawn((s, l, p, e) -> false)));
    static {
        for (DeferredBlock<?> block : java.util.List.of(GRAPE_VINE, STRAWBERRY_BLOCK, ELECTRIC_COIL)) ITEMS.registerSimpleBlockItem(block);
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }
    /** Copper still under tension: it crackles, and shocks and throws back whoever touches it, unless they wear Bogaras Flippers. The Bogaras feed on it. */
    public static class Coil extends Block {
        /** A little narrower than it looks, like a cactus, so that leaning on it is touching it. */
        private static final VoxelShape TOUCH = box(1, 0, 1, 15, 15, 15);
        public static final float SHOCK = 4;
        public Coil(Properties properties) { super(properties); }
        @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return TOUCH; }
        @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return box(0, 0, 0, 16, 16, 16); }
        @Override public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) { return PathType.DAMAGE_OTHER; }
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (level.isClientSide || !(entity instanceof LivingEntity living) || living instanceof BogarasEntity) return;
            if (net.megonha.ucdm.item.FlippersItem.worn(living)) {   // rubber-like: it only crackles
                if (level.getGameTime() % 20 == 0 && level instanceof net.minecraft.server.level.ServerLevel server) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, living.getX(), living.getY() + 0.1, living.getZ(), 4, 0.3, 0.05, 0.3, 0.05);
                return;
            }
            if (!living.hurt(level.damageSources().lightningBolt(), SHOCK)) return;
            living.knockback(0.6, pos.getX() + 0.5 - living.getX(), pos.getZ() + 0.5 - living.getZ());
            living.hurtMarked = true;
            level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 0.6F, 1.8F);
        }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(6) == 0) {
                var side = net.minecraft.core.Direction.getRandom(random);
                if (level.getBlockState(pos.relative(side)).isAir())
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + side.getStepX() * 0.6 + (side.getStepX() == 0 ? random.nextDouble() - 0.5 : 0),
                            pos.getY() + 0.5 + side.getStepY() * 0.6 + (side.getStepY() == 0 ? random.nextDouble() - 0.5 : 0),
                            pos.getZ() + 0.5 + side.getStepZ() * 0.6 + (side.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0), side.getStepX(), side.getStepY(), side.getStepZ());
            }
            if (random.nextInt(160) == 0) level.playLocalSound(pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5F, 1.8F, false);
        }
    }
}
