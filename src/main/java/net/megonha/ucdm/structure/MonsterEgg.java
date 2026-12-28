package net.megonha.ucdm.structure;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.entity.MegaloraptorEntity;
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

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    /** Every egg, by the name of its monster. */
    public static final Map<String, DeferredBlock<MonsterEgg>> EGGS = new LinkedHashMap<>();
    static {
        egg("megaloraptor", () -> MonsterUpdate7.MEGALORAPTOR.get(), 8, 11, MapColor.COLOR_GREEN);
        egg("ultravenator", () -> MonsterUpdate7.ULTRAVENATOR.get(), 10, 14, MapColor.COLOR_RED);
        egg("sauronyx", () -> MonsterUpdate8.SAURONYX.get(), 14, 19, MapColor.COLOR_GREEN);
        egg("rusted", () -> MonsterUpdate8.RUSTED.get(), 14, 19, MapColor.COLOR_BROWN);
        egg("arkarnis", () -> net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS.get(), 11, 15, MapColor.COLOR_BLACK);
        egg("arvoris", () -> net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS.get(), 8, 10, MapColor.PLANT);
        egg("giga_lurker", () -> MonsterUpdate4.GIGA_LURKER.get(), 16, 22, MapColor.QUARTZ);
        egg("grim_lurker", () -> UCDM.GRIM_LURKER.get(), 12, 16, MapColor.COLOR_GREEN);
        egg("jumpy_lurker", () -> UCDM.JUMPY_LURKER.get(), 9, 12, MapColor.COLOR_PURPLE);
        egg("flighter", () -> net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER.get(), 10, 14, MapColor.TERRACOTTA_RED);
        egg("ice_lurker", () -> MonsterUpdate7.ICE_LURKER.get(), 12, 16, MapColor.ICE);
        egg("fire_lurker", () -> MonsterUpdate7.FIRE_LURKER.get(), 12, 16, MapColor.COLOR_ORANGE);
        egg("boongalong", () -> MonsterUpdate7.BOONGALONG.get(), 8, 11, MapColor.COLOR_PINK);
    }
    /** A single block a bit taller than it is wide, as a turtle's, and the bigger the monster the bigger it is. The models are cut to the same sizes: see Recursos/ovos/gerar_ovos_de_bloco.py. */
    private static void egg(String monster, Supplier<EntityType<? extends Mob>> type, int width, int height, MapColor color) {
        DeferredBlock<MonsterEgg> egg = BLOCKS.register(monster + "_egg", () -> new MonsterEgg(type, box(8 - width / 2.0, 0, 8 - width / 2.0, 8 + width / 2.0, height, 8 + width / 2.0), BlockBehaviour.Properties.of()
                .mapColor(color).strength(0.8F).sound(SoundType.METAL).noOcclusion().randomTicks().pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, e) -> false)));
        ITEMS.registerSimpleBlockItem(egg);
        EGGS.put(monster, egg);
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }

    private final Supplier<EntityType<? extends Mob>> monster;
    private final VoxelShape shape;
    public MonsterEgg(Supplier<EntityType<? extends Mob>> monster, VoxelShape shape, Properties properties) {
        super(properties);
        this.monster = monster; this.shape = shape;
        registerDefaultState(stateDefinition.any().setValue(HATCH, 0));
    }
    public EntityType<? extends Mob> monster() { return monster.get(); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HATCH); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape; }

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
            for (Mob parent : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(HEARD), this::parent)) parent.setTarget(player);
        return super.playerWillDestroy(level, pos, state, player);
    }
    /** Its own kind; and the Megaloraptors and the Ultravenators, and the Sauronyxes and the Rusteds, look after each other's; not one that someone has tamed. */
    private boolean parent(Mob mob) { return !(mob instanceof net.minecraft.world.entity.TamableAnimal pet && (pet.isTame() || pet.isBaby())) && (mob.getType() == monster.get() || mob instanceof MegaloraptorEntity && (monster.get() == MonsterUpdate7.MEGALORAPTOR.get() || monster.get() == MonsterUpdate7.ULTRAVENATOR.get())
            || mob instanceof net.megonha.ucdm.entity.SauronyxEntity && (monster.get() == MonsterUpdate8.SAURONYX.get() || monster.get() == MonsterUpdate8.RUSTED.get())); }
    /** Now and then something inside knocks on the shell, more often the closer it is to hatching. */
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(200 / (1 + 2 * state.getValue(HATCH))) != 0) return;
        level.playLocalSound(pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.4F, 0.5F + random.nextFloat() * 0.3F, false);
        double top = shape.max(net.minecraft.core.Direction.Axis.Y);
        for (int i = 0; i < 4; i++) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + top, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0, 0);
    }
}
