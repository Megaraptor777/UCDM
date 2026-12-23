package net.megonha.ucdm.structure;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.entity.MonsterUpdate4;
import net.megonha.ucdm.entity.MonsterUpdate7;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The egg of a monster that breeds in one of the mod's structures, the only places where it is found: monsters cannot be
 * bred. It may be carried away and put down elsewhere. With a player around it cracks twice and then hatches into a small
 * monster (see {@link Hatchling}), in some ten minutes. Taking one turns every monster of its kind that hears it on the thief.
 */
public class MonsterEgg extends Block {
    public static final IntegerProperty HATCH = BlockStateProperties.HATCH;
    public static final double HEARD = 24;
    /** One in this many random ticks (one every 68 seconds or so) brings the egg a stage further. */
    private static final int PATIENCE = 3;

    /** How big an egg is: a hen-sized one would be lost under its mother. The models are cut to the same shapes. */
    enum Size {
        SMALL(Shapes.or(box(4, 0, 4, 12, 8, 12), box(5, 8, 5, 11, 12, 11))),
        MEDIUM(Shapes.or(box(2, 0, 2, 14, 11, 14), box(4, 11, 4, 12, 16, 12))),
        LARGE(Shapes.or(box(0, 0, 0, 16, 14, 16), box(3, 14, 3, 13, 22, 13)));
        final VoxelShape shape;
        Size(VoxelShape shape) { this.shape = shape; }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    /** Every egg, by the name of its monster. */
    public static final Map<String, DeferredBlock<MonsterEgg>> EGGS = new LinkedHashMap<>();
    static {
        egg("megaloraptor", () -> MonsterUpdate7.MEGALORAPTOR.get(), Size.SMALL, MapColor.COLOR_GREEN);
        egg("sauronyx", () -> MonsterUpdate8.SAURONYX.get(), Size.LARGE, MapColor.COLOR_GREEN);
        egg("giga_lurker", () -> MonsterUpdate4.GIGA_LURKER.get(), Size.LARGE, MapColor.QUARTZ);
        egg("ice_lurker", () -> MonsterUpdate7.ICE_LURKER.get(), Size.MEDIUM, MapColor.ICE);
        egg("fire_lurker", () -> MonsterUpdate7.FIRE_LURKER.get(), Size.MEDIUM, MapColor.COLOR_ORANGE);
        egg("boongalong", () -> MonsterUpdate7.BOONGALONG.get(), Size.SMALL, MapColor.COLOR_PINK);
    }
    private static void egg(String monster, Supplier<EntityType<? extends Mob>> type, Size size, MapColor color) {
        DeferredBlock<MonsterEgg> egg = BLOCKS.register(monster + "_egg", () -> new MonsterEgg(type, size, BlockBehaviour.Properties.of()
                .mapColor(color).strength(0.8F).sound(SoundType.METAL).noOcclusion().randomTicks().pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, e) -> false)));
        ITEMS.registerSimpleBlockItem(egg);
        EGGS.put(monster, egg);
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }

    private final Supplier<EntityType<? extends Mob>> monster;
    private final Size size;
    public MonsterEgg(Supplier<EntityType<? extends Mob>> monster, Size size, Properties properties) {
        super(properties);
        this.monster = monster; this.size = size;
        registerDefaultState(stateDefinition.any().setValue(HATCH, 0));
    }
    public EntityType<? extends Mob> monster() { return monster.get(); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HATCH); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return size.shape; }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(PATIENCE) == 0) develop(state, level, pos);
    }
    /** A stage further: a crack, another one, and out it comes. In peaceful it waits. */
    public void develop(BlockState state, ServerLevel level, BlockPos pos) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.25, 0.25, 0.25, 0.05);
        if (state.getValue(HATCH) < 2) {
            level.playSound(null, pos, SoundEvents.SNIFFER_EGG_CRACK, SoundSource.BLOCKS, 0.8F, 0.8F + level.random.nextFloat() * 0.2F);
            level.setBlock(pos, state.cycle(HATCH), 2);
            return;
        }
        level.playSound(null, pos, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.2F);
        level.removeBlock(pos, false);
        Hatchling.hatch(level, monster.get(), pos);
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative() && !player.isSpectator())
            for (Mob parent : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(HEARD), mob -> mob.getType() == monster.get())) parent.setTarget(player);
        return super.playerWillDestroy(level, pos, state, player);
    }
    /** Now and then something inside knocks on the shell, more often the closer it is to hatching. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(200 / (1 + 2 * state.getValue(HATCH))) != 0) return;
        level.playLocalSound(pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.4F, 0.5F + random.nextFloat() * 0.3F, false);
        double top = size.shape.max(net.minecraft.core.Direction.Axis.Y);
        for (int i = 0; i < 4; i++) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + top, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0, 0);
    }
}
