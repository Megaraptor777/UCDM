package net.megonha.ucdm.block;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The banana wood set (0.32.0): a stripped stem, wood and stripped wood, planks, stairs, slab, fence, fence gate, door,
 * trapdoor, button, pressure plate, sign and hanging sign. It behaves like oak; there is no banana boat. An axe strips
 * the stem and the wood, and the planks come from any of the four.
 */
public final class BananaWood {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final BlockSetType SET = BlockSetType.register(new BlockSetType(UCDM.MODID + ":banana"));
    public static final WoodType WOOD = WoodType.register(new WoodType(UCDM.MODID + ":banana", SET));

    private static BlockBehaviour.Properties like(Block block) { return BlockBehaviour.Properties.ofFullCopy(block).mapColor(MapColor.COLOR_LIGHT_GREEN); }

    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_STEM = BLOCKS.register("stripped_banana_stem", () -> new RotatedPillarBlock(like(Blocks.STRIPPED_JUNGLE_LOG)));
    public static final DeferredBlock<RotatedPillarBlock> WOOD_BLOCK = BLOCKS.register("banana_wood", () -> new RotatedPillarBlock(like(Blocks.JUNGLE_WOOD)));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_WOOD = BLOCKS.register("stripped_banana_wood", () -> new RotatedPillarBlock(like(Blocks.STRIPPED_JUNGLE_WOOD)));
    public static final DeferredBlock<Block> PLANKS = BLOCKS.register("banana_planks", () -> new Block(like(Blocks.OAK_PLANKS)));
    public static final DeferredBlock<StairBlock> STAIRS = BLOCKS.register("banana_stairs", () -> new StairBlock(PLANKS.get().defaultBlockState(), like(Blocks.OAK_STAIRS)));
    public static final DeferredBlock<SlabBlock> SLAB = BLOCKS.register("banana_slab", () -> new SlabBlock(like(Blocks.OAK_SLAB)));
    public static final DeferredBlock<FenceBlock> FENCE = BLOCKS.register("banana_fence", () -> new FenceBlock(like(Blocks.OAK_FENCE)));
    public static final DeferredBlock<FenceGateBlock> FENCE_GATE = BLOCKS.register("banana_fence_gate", () -> new FenceGateBlock(WOOD, like(Blocks.OAK_FENCE_GATE)));
    public static final DeferredBlock<DoorBlock> DOOR = BLOCKS.register("banana_door", () -> new DoorBlock(SET, like(Blocks.OAK_DOOR)));
    public static final DeferredBlock<TrapDoorBlock> TRAPDOOR = BLOCKS.register("banana_trapdoor", () -> new TrapDoorBlock(SET, like(Blocks.OAK_TRAPDOOR)));
    public static final DeferredBlock<ButtonBlock> BUTTON = BLOCKS.register("banana_button", () -> new ButtonBlock(SET, 30, like(Blocks.OAK_BUTTON)));
    public static final DeferredBlock<PressurePlateBlock> PRESSURE_PLATE = BLOCKS.register("banana_pressure_plate", () -> new PressurePlateBlock(SET, like(Blocks.OAK_PRESSURE_PLATE)));
    public static final DeferredBlock<StandingSignBlock> SIGN = BLOCKS.register("banana_sign", () -> new StandingSignBlock(WOOD, like(Blocks.OAK_SIGN)));
    public static final DeferredBlock<WallSignBlock> WALL_SIGN = BLOCKS.register("banana_wall_sign", () -> new WallSignBlock(WOOD, like(Blocks.OAK_WALL_SIGN).lootFrom(SIGN)));
    public static final DeferredBlock<CeilingHangingSignBlock> HANGING_SIGN = BLOCKS.register("banana_hanging_sign",
            () -> new CeilingHangingSignBlock(WOOD, like(Blocks.OAK_HANGING_SIGN)));
    public static final DeferredBlock<WallHangingSignBlock> WALL_HANGING_SIGN = BLOCKS.register("banana_wall_hanging_sign",
            () -> new WallHangingSignBlock(WOOD, like(Blocks.OAK_WALL_HANGING_SIGN).lootFrom(HANGING_SIGN)));

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = List.of(
            ITEMS.registerSimpleBlockItem(WOOD_BLOCK), ITEMS.registerSimpleBlockItem(STRIPPED_STEM), ITEMS.registerSimpleBlockItem(STRIPPED_WOOD),
            ITEMS.registerSimpleBlockItem(PLANKS), ITEMS.registerSimpleBlockItem(STAIRS), ITEMS.registerSimpleBlockItem(SLAB),
            ITEMS.registerSimpleBlockItem(FENCE), ITEMS.registerSimpleBlockItem(FENCE_GATE),
            ITEMS.register("banana_door", () -> new DoubleHighBlockItem(DOOR.get(), new Item.Properties())),
            ITEMS.registerSimpleBlockItem(TRAPDOOR), ITEMS.registerSimpleBlockItem(PRESSURE_PLATE), ITEMS.registerSimpleBlockItem(BUTTON),
            ITEMS.register("banana_sign", () -> new SignItem(new Item.Properties().stacksTo(16), SIGN.get(), WALL_SIGN.get())),
            ITEMS.register("banana_hanging_sign", () -> new HangingSignItem(HANGING_SIGN.get(), WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16))));

    /** What an axe turns each log into. */
    private static Map<Block, Block> stripped() {
        return Map.of(MonsterUpdate3.BANANA_STEM.get(), STRIPPED_STEM.get(), WOOD_BLOCK.get(), STRIPPED_WOOD.get());
    }

    private BananaWood() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus);
        bus.addListener(BananaWood::signs);
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(BananaWood::flammable));
        NeoForge.EVENT_BUS.addListener(BananaWood::strip);
    }

    /** The vanilla sign block entities only accept the blocks they were told about. */
    private static void signs(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.SIGN, SIGN.get(), WALL_SIGN.get());
        event.modify(BlockEntityType.HANGING_SIGN, HANGING_SIGN.get(), WALL_HANGING_SIGN.get());
    }

    /** Burns like oak (logs 5/5, everything else 5/20). */
    private static void flammable() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        for (Supplier<? extends Block> log : List.<Supplier<? extends Block>>of(MonsterUpdate3.BANANA_STEM, STRIPPED_STEM, WOOD_BLOCK, STRIPPED_WOOD))
            fire.setFlammable(log.get(), 5, 5);
        for (Supplier<? extends Block> block : List.<Supplier<? extends Block>>of(PLANKS, STAIRS, SLAB, FENCE, FENCE_GATE))
            fire.setFlammable(block.get(), 5, 20);
    }

    private static void strip(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != ItemAbilities.AXE_STRIP) return;
        BlockState state = event.getState();
        Block to = stripped().get(state.getBlock());
        if (to != null) event.setFinalState(to.defaultBlockState().setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS)));
    }

    /** For the Monster Update creative tab, after the banana tree's own blocks. */
    public static void tabItems(CreativeModeTab.Output output) {
        for (var item : TAB_ITEMS) output.accept(item.get());
    }
}
