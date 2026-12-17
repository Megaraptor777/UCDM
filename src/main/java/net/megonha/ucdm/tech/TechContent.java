package net.megonha.ucdm.tech;

import com.mojang.serialization.Codec;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Tech Update: forge-energy generators (three tiers), the UCDM battery, the crusher (Update I), energy and item cables and the wrench, the UCDM Foundation
 * computer and its database, the handheld UCDM terminal, the field camera and its photographs. Everything here has its own creative tab.
 */
public final class TechContent {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, UCDM.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, UCDM.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, UCDM.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UCDM.MODID);

    /** Stored FE: kept by a broken battery and carried by the terminal. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType("energy",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** The computer a terminal is linked to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINK = COMPONENTS.registerComponentType("terminal_link",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));
    /** Species analysed by a terminal (its copy of the database, plus whatever is still waiting to be uploaded). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> DATABASE = COMPONENTS.registerComponentType("database",
            builder -> builder.persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Photo>> PHOTO = COMPONENTS.registerComponentType("photo",
            builder -> builder.persistent(Photo.CODEC).networkSynchronized(Photo.STREAM_CODEC));

    private static BlockBehaviour.Properties machine(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3.5F, 6).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }
    public static final DeferredBlock<GeneratorBlock> COMBUSTION_GENERATOR = BLOCKS.register("combustion_generator",
            () -> new GeneratorBlock(GeneratorBlockEntity.Tier.COMBUSTION, machine(MapColor.METAL).lightLevel(state -> state.getValue(GeneratorBlock.LIT) ? 10 : 0)));
    public static final DeferredBlock<GeneratorBlock> GEOTHERMAL_GENERATOR = BLOCKS.register("geothermal_generator",
            () -> new GeneratorBlock(GeneratorBlockEntity.Tier.GEOTHERMAL, machine(MapColor.COLOR_ORANGE).lightLevel(state -> state.getValue(GeneratorBlock.LIT) ? 12 : 0)));
    public static final DeferredBlock<GeneratorBlock> FUSION_GENERATOR = BLOCKS.register("fusion_generator",
            () -> new GeneratorBlock(GeneratorBlockEntity.Tier.FUSION, machine(MapColor.COLOR_PURPLE).strength(6, 1200).lightLevel(state -> state.getValue(GeneratorBlock.LIT) ? 15 : 4)));
    public static final DeferredBlock<BatteryBlock> BATTERY = BLOCKS.register("battery",
            () -> new BatteryBlock(machine(MapColor.COLOR_CYAN).lightLevel(state -> state.getValue(BatteryBlock.CHARGE) * 2)));
    public static final DeferredBlock<ComputerBlock> COMPUTER = BLOCKS.register("ucdm_computer",
            () -> new ComputerBlock(machine(MapColor.SNOW).lightLevel(state -> state.getValue(ComputerBlock.POWERED) ? 9 : 0)));
    public static final DeferredBlock<CrusherBlock> CRUSHER = BLOCKS.register("crusher",
            () -> new CrusherBlock(machine(MapColor.COLOR_GRAY).lightLevel(state -> state.getValue(CrusherBlock.LIT) ? 7 : 0)));
    /** Ore &amp; Tech Update: the press that makes tungsten. */
    public static final DeferredBlock<PressBlock> TUNGSTEN_COMPRESSOR = BLOCKS.register("tungsten_compressor",
            () -> new PressBlock(PressBlockEntity.Press.TUNGSTEN, machine(MapColor.COLOR_GRAY).strength(6, 1200).lightLevel(state -> state.getValue(PressBlock.LIT) ? 12 : 0)));
    /** Ore Update V: the chamber that makes californium, and the generator that burns atomic fuel. */
    /** Boss Update: the machine after the nuclear combiner, making ultracarbon (built from a blueprint). */
    public static final DeferredBlock<PressBlock> CARBON_TRANSFORMER = BLOCKS.register("carbon_transformer",
            () -> new PressBlock(PressBlockEntity.Press.ULTRACARBON, machine(MapColor.COLOR_BLACK).strength(10, 1200).lightLevel(state -> state.getValue(PressBlock.LIT) ? 13 : 2)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CARBON_TRANSFORMER_ITEM = ITEMS.registerSimpleBlockItem(CARBON_TRANSFORMER,
            new net.minecraft.world.item.Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    /** The carbon transformer's blueprint, found only in the chests of the Black Fire Rock Cave (and on Rocket Tyrant). */
    public static final DeferredItem<net.minecraft.world.item.Item> ULTRACARBON_BLUEPRINT = ITEMS.registerSimpleItem("carbon_transformer_blueprint",
            new net.minecraft.world.item.Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE));
    /** Ore Update VI: the Megalomania Reactor, eight blocks in a 2x2x2 cube that make niobium (and nuclear waste). */
    public static final DeferredBlock<ReactorBlock> REACTOR = BLOCKS.register("megalomania_reactor",
            () -> new ReactorBlock(machine(MapColor.COLOR_GREEN).strength(12, 1200).lightLevel(state -> state.getValue(ReactorBlock.LIT) ? 15 : state.getValue(ReactorBlock.FORMED) ? 5 : 0)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> REACTOR_ITEM = ITEMS.registerSimpleBlockItem(REACTOR,
            new net.minecraft.world.item.Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<NuclearWasteItem> NUCLEAR_WASTE = ITEMS.register("nuclear_waste",
            () -> new NuclearWasteItem(new net.minecraft.world.item.Item.Properties().stacksTo(16)));
    public static final DeferredBlock<PressBlock> NUCLEAR_COMBINER = BLOCKS.register("nuclear_combiner",
            () -> new PressBlock(PressBlockEntity.Press.CALIFORNIUM, machine(MapColor.COLOR_YELLOW).strength(8, 1200).lightLevel(state -> state.getValue(PressBlock.LIT) ? 14 : 3)));
    public static final DeferredBlock<GeneratorBlock> NUCLEAR_GENERATOR = BLOCKS.register("nuclear_generator",
            () -> new GeneratorBlock(GeneratorBlockEntity.Tier.NUCLEAR, machine(MapColor.COLOR_LIGHT_GREEN).strength(8, 1200).lightLevel(state -> state.getValue(GeneratorBlock.LIT) ? 15 : 3)));

    // Tech Update II: the computer's devices.
    public static final DeferredBlock<NetworkDeviceBlock> WIFI_ROUTER = BLOCKS.register("wifi_router",
            () -> new NetworkDeviceBlock(NetworkDeviceBlock.Kind.ROUTER, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 3)));
    public static final DeferredBlock<NetworkDeviceBlock> MAP_TRACKER = BLOCKS.register("map_tracker",
            () -> new NetworkDeviceBlock(NetworkDeviceBlock.Kind.TRACKER, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.METAL).noOcclusion()));
    /** Cables: thin, quick to break by hand, and they let light through. */
    private static BlockBehaviour.Properties cable(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.6F).sound(sound).noOcclusion();
    }
    public static final DeferredBlock<CableBlock> ENERGY_CABLE = BLOCKS.register("energy_cable",
            () -> new CableBlock(CableBlock.Kind.ENERGY, cable(MapColor.COLOR_BLACK, SoundType.COPPER)));
    public static final DeferredBlock<CableBlock> ITEM_CABLE = BLOCKS.register("item_cable", () -> new CableBlock(CableBlock.Kind.ITEM, cable(MapColor.METAL, SoundType.METAL)));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> COMBUSTION_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(COMBUSTION_GENERATOR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> GEOTHERMAL_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(GEOTHERMAL_GENERATOR, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FUSION_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(FUSION_GENERATOR, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BatteryItem> BATTERY_ITEM = ITEMS.register("battery", () -> new BatteryItem(BATTERY.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(COMPUTER, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CRUSHER_ITEM = ITEMS.registerSimpleBlockItem(CRUSHER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TUNGSTEN_COMPRESSOR_ITEM = ITEMS.registerSimpleBlockItem(TUNGSTEN_COMPRESSOR,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> NUCLEAR_COMBINER_ITEM = ITEMS.registerSimpleBlockItem(NUCLEAR_COMBINER,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> NUCLEAR_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(NUCLEAR_GENERATOR,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ENERGY_CABLE_ITEM = ITEMS.registerSimpleBlockItem(ENERGY_CABLE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM_CABLE_ITEM = ITEMS.registerSimpleBlockItem(ITEM_CABLE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> WIFI_ROUTER_ITEM = ITEMS.registerSimpleBlockItem(WIFI_ROUTER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MAP_TRACKER_ITEM = ITEMS.registerSimpleBlockItem(MAP_TRACKER);
    /** The three crafted processors and the one torn out of Nexus Drake (Electronite's CPU, above them all, is a boss drop too). */
    public static final DeferredItem<ProcessorItem> BASIC_PROCESSOR = ITEMS.register("basic_processor", () -> ProcessorItem.create(ProcessorTier.BASIC, new Item.Properties()));
    public static final DeferredItem<ProcessorItem> ADVANCED_PROCESSOR = ITEMS.register("advanced_processor", () -> ProcessorItem.create(ProcessorTier.ADVANCED, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<ProcessorItem> ELITE_PROCESSOR = ITEMS.register("elite_processor", () -> ProcessorItem.create(ProcessorTier.ELITE, new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<ProcessorItem> NEXUS_PROCESSOR = ITEMS.register("nexus_processor",
            () -> ProcessorItem.create(ProcessorTier.NEXUS, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.register("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<CameraItem> CAMERA = ITEMS.register("camera", () -> new CameraItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PhotographItem> PHOTOGRAPH = ITEMS.register("photograph", () -> new PhotographItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<TerminalItem> TERMINAL = ITEMS.register("ucdm_terminal", () -> new TerminalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR_ENTITY = BLOCK_ENTITIES.register("generator",
            () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, COMBUSTION_GENERATOR.get(), GEOTHERMAL_GENERATOR.get(), FUSION_GENERATOR.get(), NUCLEAR_GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBlockEntity>> BATTERY_ENTITY = BLOCK_ENTITIES.register("battery",
            () -> BlockEntityType.Builder.of(BatteryBlockEntity::new, BATTERY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ComputerBlockEntity>> COMPUTER_ENTITY = BLOCK_ENTITIES.register("ucdm_computer",
            () -> BlockEntityType.Builder.of(ComputerBlockEntity::new, COMPUTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrusherBlockEntity>> CRUSHER_ENTITY = BLOCK_ENTITIES.register("crusher",
            () -> BlockEntityType.Builder.of(CrusherBlockEntity::new, CRUSHER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressBlockEntity>> TUNGSTEN_COMPRESSOR_ENTITY = BLOCK_ENTITIES.register("tungsten_compressor",
            () -> BlockEntityType.Builder.of(PressBlockEntity::new, TUNGSTEN_COMPRESSOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressBlockEntity>> NUCLEAR_COMBINER_ENTITY = BLOCK_ENTITIES.register("nuclear_combiner",
            () -> BlockEntityType.Builder.of(PressBlockEntity::new, NUCLEAR_COMBINER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressBlockEntity>> CARBON_TRANSFORMER_ENTITY = BLOCK_ENTITIES.register("carbon_transformer",
            () -> BlockEntityType.Builder.of(PressBlockEntity::new, CARBON_TRANSFORMER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorBlockEntity>> REACTOR_ENTITY = BLOCK_ENTITIES.register("megalomania_reactor",
            () -> BlockEntityType.Builder.of(ReactorBlockEntity::new, REACTOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CableBlockEntity>> CABLE_ENTITY = BLOCK_ENTITIES.register("cable",
            () -> BlockEntityType.Builder.of(CableBlockEntity::new, ENERGY_CABLE.get(), ITEM_CABLE.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE_MENU = MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("tech", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ucdm.tech"))
            .withTabsBefore(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "monsters"))
            .icon(() -> TERMINAL.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // Early game first (guide and camera), then power from the weakest generator up, then the database.
                output.accept(UCDM.FIELD_GUIDE.get()); output.accept(CAMERA.get());
                output.accept(COMBUSTION_GENERATOR_ITEM.get()); output.accept(GEOTHERMAL_GENERATOR_ITEM.get()); output.accept(FUSION_GENERATOR_ITEM.get());
                output.accept(BATTERY_ITEM.get());
                output.accept(NUCLEAR_GENERATOR_ITEM.get());
                output.accept(CRUSHER_ITEM.get()); output.accept(TUNGSTEN_COMPRESSOR_ITEM.get()); output.accept(NUCLEAR_COMBINER_ITEM.get());
                output.accept(ULTRACARBON_BLUEPRINT.get()); output.accept(CARBON_TRANSFORMER_ITEM.get());
                output.accept(REACTOR_ITEM.get()); output.accept(NUCLEAR_WASTE.get());
                output.accept(ENERGY_CABLE_ITEM.get()); output.accept(ITEM_CABLE_ITEM.get()); output.accept(WRENCH.get());
                ItemStack full = BATTERY_ITEM.get().getDefaultInstance(); full.set(ENERGY.get(), BatteryBlockEntity.CAPACITY); output.accept(full);
                output.accept(COMPUTER_ITEM.get());
                output.accept(BASIC_PROCESSOR.get()); output.accept(ADVANCED_PROCESSOR.get()); output.accept(ELITE_PROCESSOR.get());
                output.accept(NEXUS_PROCESSOR.get()); output.accept(UCDM.ELECTRONITE_CPU.get());
                output.accept(WIFI_ROUTER_ITEM.get()); output.accept(MAP_TRACKER_ITEM.get());
                output.accept(TERMINAL.get());
                ItemStack charged = TERMINAL.get().getDefaultInstance(); charged.set(ENERGY.get(), TerminalItem.CAPACITY); output.accept(charged);
            }).build());

    private TechContent() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); BLOCK_ENTITIES.register(bus); MENUS.register(bus); COMPONENTS.register(bus); TABS.register(bus);
        bus.addListener(TechContent::capabilities);
        NeoForge.EVENT_BUS.addListener(TerminalItem::playerTick);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GENERATOR_ENTITY.get(), (generator, side) -> generator.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GENERATOR_ENTITY.get(), (generator, side) -> generator.items());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BATTERY_ENTITY.get(), (battery, side) -> battery.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BATTERY_ENTITY.get(), (battery, side) -> battery.items());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, COMPUTER_ENTITY.get(), (computer, side) -> computer.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CRUSHER_ENTITY.get(), (crusher, side) -> crusher.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRUSHER_ENTITY.get(), (crusher, side) -> crusher.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, TUNGSTEN_COMPRESSOR_ENTITY.get(), (compressor, side) -> compressor.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TUNGSTEN_COMPRESSOR_ENTITY.get(), (compressor, side) -> compressor.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, NUCLEAR_COMBINER_ENTITY.get(), (combiner, side) -> combiner.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, NUCLEAR_COMBINER_ENTITY.get(), (combiner, side) -> combiner.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CARBON_TRANSFORMER_ENTITY.get(), (transformer, side) -> transformer.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CARBON_TRANSFORMER_ENTITY.get(), (transformer, side) -> transformer.automation());
        // Every block of a formed reactor hands cables and pipes over to the core (the master block).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, REACTOR_ENTITY.get(), (reactor, side) -> { var core = reactor.core(); return core == null ? null : core.energy(); });
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, REACTOR_ENTITY.get(), (reactor, side) -> { var core = reactor.core(); return core == null ? null : core.automation(); });
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) -> new CableNetwork.Energy(level, pos, side), ENERGY_CABLE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> new CableNetwork.Items(level, pos, side), ITEM_CABLE.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, ENERGY.get(), TerminalItem.CAPACITY, TerminalItem.CHARGE_RATE, 0), TERMINAL.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, ENERGY.get(), BatteryBlockEntity.CAPACITY, BatteryBlockEntity.TRANSFER), BATTERY_ITEM.get());
    }
}
