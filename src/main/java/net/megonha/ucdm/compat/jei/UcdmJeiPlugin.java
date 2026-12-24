package net.megonha.ucdm.compat.jei;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.client.MachineScreen;
import net.megonha.ucdm.material.Crushing;
import net.megonha.ucdm.material.Materials;
import net.megonha.ucdm.tech.BatteryBlockEntity;
import net.megonha.ucdm.tech.ComputerBlockEntity;
import net.megonha.ucdm.tech.CrusherBlockEntity;
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.GeneratorBlockEntity;
import net.megonha.ucdm.tech.MachineMenu;
import net.megonha.ucdm.tech.TechContent;
import net.megonha.ucdm.tech.TerminalItem;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * JEI (Just Enough Items), when installed: the crusher's recipes, the tungsten compressor's and the nuclear combiner's, the Chemical U's brewing,
 * a page of energy numbers for every UCDM machine, the fuels of the combustion generator, and clickable areas on the machines' panels that open them. Only JEI loads this
 * class, so the mod runs fine without it.
 */
@JeiPlugin
public class UcdmJeiPlugin implements IModPlugin {
    public static final RecipeType<Crushing.Recipe> CRUSHING = RecipeType.create(UCDM.MODID, "crushing", Crushing.Recipe.class);
    public static final RecipeType<EnergyCategory.Entry> ENERGY = RecipeType.create(UCDM.MODID, "energy", EnergyCategory.Entry.class);
    public static final RecipeType<net.megonha.ucdm.tech.PressBlockEntity.Press> COMPRESSING = RecipeType.create(UCDM.MODID, "tungsten_compressing", net.megonha.ucdm.tech.PressBlockEntity.Press.class);
    public static final RecipeType<net.megonha.ucdm.tech.PressBlockEntity.Press> COMBINING = RecipeType.create(UCDM.MODID, "nuclear_combining", net.megonha.ucdm.tech.PressBlockEntity.Press.class);
    public static final RecipeType<net.megonha.ucdm.tech.PressBlockEntity.Press> TRANSFORMING = RecipeType.create(UCDM.MODID, "carbon_transforming", net.megonha.ucdm.tech.PressBlockEntity.Press.class);
    public static final RecipeType<ReactorCategory.Fusion> REACTOR_FUSING = RecipeType.create(UCDM.MODID, "reactor_fusing", ReactorCategory.Fusion.class);

    @Override public ResourceLocation getPluginUid() { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "jei_plugin"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new CrushingCategory(gui), new EnergyCategory(gui),
                new PressCategory(gui, COMPRESSING, "jei.ucdm.compressing", TechContent.TUNGSTEN_COMPRESSOR_ITEM.get(), net.megonha.ucdm.tech.PressBlockEntity.Press.TUNGSTEN),
                new PressCategory(gui, COMBINING, "jei.ucdm.combining", TechContent.NUCLEAR_COMBINER_ITEM.get(), net.megonha.ucdm.tech.PressBlockEntity.Press.CALIFORNIUM),
                new PressCategory(gui, TRANSFORMING, "jei.ucdm.transforming", TechContent.CARBON_TRANSFORMER_ITEM.get(), net.megonha.ucdm.tech.PressBlockEntity.Press.ULTRACARBON),
                new ReactorCategory(gui));
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CRUSHING, Crushing.all());
        registration.addRecipes(ENERGY, energyEntries());
        registration.addRecipes(COMPRESSING, List.of(net.megonha.ucdm.tech.PressBlockEntity.Press.TUNGSTEN));
        registration.addRecipes(COMBINING, List.of(net.megonha.ucdm.tech.PressBlockEntity.Press.CALIFORNIUM));
        registration.addRecipes(TRANSFORMING, List.of(net.megonha.ucdm.tech.PressBlockEntity.Press.ULTRACARBON));
        registration.addRecipes(REACTOR_FUSING, List.of(new ReactorCategory.Fusion()));
        // Chemical U: the brewing stand turns a Strength II potion into it with an Upscale (a custom brewing recipe, so JEI
        // cannot find it by itself).
        registration.addRecipes(RecipeTypes.BREWING, List.of(registration.getVanillaRecipeFactory().createBrewingRecipe(
                List.of(new ItemStack(UCDM.UPSCALE.get())),
                net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.alchemy.Potions.STRONG_STRENGTH),
                new ItemStack(UCDM.CHEMICAL_U.get()), ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "brewing/chemical_u"))));
        info(registration, List.of(new ItemStack(UCDM.CHEMICAL_U.get()), new ItemStack(UCDM.UPSCALE.get())),
                Component.translatable("jei.ucdm.info.chemical_u", net.megonha.ucdm.item.ChemicalUItem.DURATION / 20 / 60));
        // Where the new ores are found and what the crusher is for.
        info(registration, List.of(new ItemStack(Materials.MEGANIUM_ORE.get()), new ItemStack(Materials.DEEPSLATE_MEGANIUM_ORE.get())),
                Component.translatable("jei.ucdm.info.meganium_ore"));
        info(registration, new ItemStack(UCDM.RUST_GEM.get()), Component.translatable("tooltip.ucdm.rust_gem"));
        info(registration, new ItemStack(UCDM.RUSTED_SWORD.get()), Component.translatable("database.ucdm.zasworder.origin"));
        info(registration, new ItemStack(Materials.ADAMANTITE_ORE.get()), Component.translatable("jei.ucdm.info.adamantite_ore"));
        info(registration, new ItemStack(Materials.PLATINUM_ORE.get()), Component.translatable("jei.ucdm.info.platinum_ore"));
        info(registration, new ItemStack(Materials.TITANIUM_ORE.get()), Component.translatable("jei.ucdm.info.titanium_ore"));
        info(registration, new ItemStack(Materials.COBALT_ORE.get()), Component.translatable("jei.ucdm.info.cobalt_ore"));
        info(registration, List.of(new ItemStack(Materials.URANIUM_ORE.get()), new ItemStack(Materials.DEEPSLATE_URANIUM_ORE.get())),
                Component.translatable("jei.ucdm.info.uranium_ore"));
        info(registration, new ItemStack(Materials.LIGHTNING_SHARD.get()), Component.translatable("jei.ucdm.info.lightning_shard"));
        info(registration, new ItemStack(net.megonha.ucdm.ritual.Summons.FORBIDDEN_BOOK.get()), Component.translatable("jei.ucdm.info.forbidden_book"));
        info(registration, new ItemStack(net.megonha.ucdm.ritual.Summons.COLORLESS_STATUE_ITEM.get()), Component.translatable("jei.ucdm.info.colorless_statue"));
        info(registration, new ItemStack(TechContent.NUCLEAR_GENERATOR_ITEM.get()), Component.translatable("jei.ucdm.info.nuclear_generator",
                EnergyBuffer.format(GeneratorBlockEntity.NUCLEAR_RATE)));
        info(registration, new ItemStack(TechContent.REACTOR_ITEM.get()), Component.translatable("jei.ucdm.info.megalomania_reactor",
                EnergyBuffer.format(net.megonha.ucdm.tech.ReactorBlockEntity.USAGE), net.megonha.ucdm.tech.ReactorBlockEntity.TICKS / 20,
                net.megonha.ucdm.tech.ReactorBlockEntity.WASTE_LIMIT, net.megonha.ucdm.tech.ReactorBlockEntity.MELTDOWN_TICKS / 20));
        info(registration, new ItemStack(TechContent.NUCLEAR_WASTE.get()), Component.translatable("jei.ucdm.info.nuclear_waste"));
        info(registration, new ItemStack(Materials.NIOBIUM_INGOT.get()), Component.translatable("jei.ucdm.info.niobium_ingot"));
        info(registration, new ItemStack(Materials.CARBON_FIBER_ROD.get()), Component.translatable("jei.ucdm.info.carbon_fiber_rod"));
        info(registration, new ItemStack(TechContent.CRUSHER_ITEM.get()),
                Component.translatable("jei.ucdm.info.crusher", Crushing.RAW_DUSTS, Crushing.METAL_ORE_DUSTS, Crushing.GEM_ORE_DUSTS, CrusherBlockEntity.USAGE));
        info(registration, new ItemStack(TechContent.ENERGY_CABLE_ITEM.get()),
                Component.translatable("jei.ucdm.info.energy_cable", EnergyBuffer.format(net.megonha.ucdm.tech.CableNetwork.ENERGY_RATE)));
        info(registration, new ItemStack(TechContent.ITEM_CABLE_ITEM.get()),
                Component.translatable("jei.ucdm.info.item_cable", net.megonha.ucdm.tech.CableBlockEntity.BATCH, net.megonha.ucdm.tech.CableBlockEntity.INTERVAL));
        info(registration, new ItemStack(TechContent.WRENCH.get()), Component.translatable("jei.ucdm.info.wrench"));
    }

    /** An information page that follows the game's language (see {@link LiveInfo}). */
    private static void info(IRecipeRegistration registration, List<ItemStack> stacks, Component text) {
        registration.addRecipes(RecipeTypes.INFORMATION, List.of(LiveInfo.of(registration.getIngredientManager(), stacks, text)));
    }
    private static void info(IRecipeRegistration registration, ItemStack stack, Component text) { info(registration, List.of(stack), text); }

    /** One page per machine that makes, stores or uses energy. */
    static List<EnergyCategory.Entry> energyEntries() {
        List<EnergyCategory.Entry> entries = new ArrayList<>();
        entries.add(entry(TechContent.COMBUSTION_GENERATOR_ITEM.get().getDefaultInstance(), "combustion",
                makes(GeneratorBlockEntity.COMBUSTION_RATE), stores(GeneratorBlockEntity.Tier.COMBUSTION.capacity), output(GeneratorBlockEntity.Tier.COMBUSTION.output)));
        entries.add(entry(TechContent.GEOTHERMAL_GENERATOR_ITEM.get().getDefaultInstance(), "geothermal",
                Component.translatable("jei.ucdm.energy.geothermal_rate", GeneratorBlockEntity.LAVA_RATE, GeneratorBlockEntity.HEAT_RATE),
                stores(GeneratorBlockEntity.Tier.GEOTHERMAL.capacity), output(GeneratorBlockEntity.Tier.GEOTHERMAL.output)));
        entries.add(entry(TechContent.FUSION_GENERATOR_ITEM.get().getDefaultInstance(), "fusion",
                makes(GeneratorBlockEntity.FUSION_RATE), stores(GeneratorBlockEntity.Tier.FUSION.capacity), output(GeneratorBlockEntity.Tier.FUSION.output)));
        entries.add(entry(TechContent.NUCLEAR_GENERATOR_ITEM.get().getDefaultInstance(), "nuclear",
                makes(GeneratorBlockEntity.NUCLEAR_RATE), stores(GeneratorBlockEntity.Tier.NUCLEAR.capacity), output(GeneratorBlockEntity.Tier.NUCLEAR.output)));
        entries.add(entry(TechContent.BATTERY_ITEM.get().getDefaultInstance(), "battery",
                stores(BatteryBlockEntity.CAPACITY), Component.translatable("jei.ucdm.energy.transfer", EnergyBuffer.format(BatteryBlockEntity.TRANSFER))));
        entries.add(entry(TechContent.CRUSHER_ITEM.get().getDefaultInstance(), "crusher",
                uses(CrusherBlockEntity.USAGE), stores(CrusherBlockEntity.CAPACITY)));
        entries.add(entry(TechContent.TUNGSTEN_COMPRESSOR_ITEM.get().getDefaultInstance(), "tungsten_compressor",
                uses(net.megonha.ucdm.tech.PressBlockEntity.Press.TUNGSTEN.usage), stores(net.megonha.ucdm.tech.PressBlockEntity.Press.TUNGSTEN.capacity)));
        entries.add(entry(TechContent.NUCLEAR_COMBINER_ITEM.get().getDefaultInstance(), "nuclear_combiner",
                uses(net.megonha.ucdm.tech.PressBlockEntity.Press.CALIFORNIUM.usage), stores(net.megonha.ucdm.tech.PressBlockEntity.Press.CALIFORNIUM.capacity)));
        entries.add(entry(TechContent.CARBON_TRANSFORMER_ITEM.get().getDefaultInstance(), "carbon_transformer",
                uses(net.megonha.ucdm.tech.PressBlockEntity.Press.ULTRACARBON.usage), stores(net.megonha.ucdm.tech.PressBlockEntity.Press.ULTRACARBON.capacity)));
        entries.add(entry(TechContent.REACTOR_ITEM.get().getDefaultInstance(), "megalomania_reactor",
                uses(net.megonha.ucdm.tech.ReactorBlockEntity.USAGE), stores(net.megonha.ucdm.tech.ReactorBlockEntity.CAPACITY)));
        entries.add(entry(TechContent.ENERGY_CABLE_ITEM.get().getDefaultInstance(), "energy_cable",
                Component.translatable("jei.ucdm.energy.transfer", EnergyBuffer.format(net.megonha.ucdm.tech.CableNetwork.ENERGY_RATE))));
        entries.add(entry(TechContent.COMPUTER_ITEM.get().getDefaultInstance(), "computer",
                Component.translatable("jei.ucdm.energy.uses_range", EnergyBuffer.format(net.megonha.ucdm.tech.ProcessorTier.BASIC.upkeep),
                        EnergyBuffer.format(net.megonha.ucdm.tech.ProcessorTier.NEXUS.upkeep)), stores(ComputerBlockEntity.CAPACITY)));
        entries.add(entry(TechContent.TERMINAL.get().getDefaultInstance(), "terminal", stores(TerminalItem.CAPACITY)));
        return entries;
    }
    private static EnergyCategory.Entry entry(ItemStack machine, String id, Component... numbers) {
        List<Component> lines = new ArrayList<>(List.of(numbers));
        lines.add(Component.translatable("jei.ucdm.energy." + id));
        return new EnergyCategory.Entry(machine, lines);
    }
    private static Component makes(int rate) { return Component.translatable("jei.ucdm.energy.makes", EnergyBuffer.format(rate)); }
    private static Component uses(int rate) { return Component.translatable("jei.ucdm.energy.uses", EnergyBuffer.format(rate)); }
    private static Component stores(int capacity) { return Component.translatable("jei.ucdm.energy.stores", EnergyBuffer.format(capacity)); }
    private static Component output(int rate) { return Component.translatable("jei.ucdm.energy.output", EnergyBuffer.format(rate)); }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(TechContent.CRUSHER_ITEM.get(), CRUSHING, ENERGY);
        registration.addRecipeCatalyst(TechContent.COMBUSTION_GENERATOR_ITEM.get(), RecipeTypes.FUELING, ENERGY);
        registration.addRecipeCatalyst(TechContent.TUNGSTEN_COMPRESSOR_ITEM.get(), COMPRESSING, ENERGY);
        registration.addRecipeCatalyst(TechContent.NUCLEAR_COMBINER_ITEM.get(), COMBINING, ENERGY);
        registration.addRecipeCatalyst(TechContent.CARBON_TRANSFORMER_ITEM.get(), TRANSFORMING, ENERGY);
        registration.addRecipeCatalyst(TechContent.NUCLEAR_GENERATOR_ITEM.get(), ENERGY);
        registration.addRecipeCatalyst(TechContent.REACTOR_ITEM.get(), REACTOR_FUSING, ENERGY);
        for (var machine : List.of(TechContent.GEOTHERMAL_GENERATOR_ITEM.get(), TechContent.FUSION_GENERATOR_ITEM.get(), TechContent.BATTERY_ITEM.get(),
                TechContent.ENERGY_CABLE_ITEM.get(), TechContent.COMPUTER_ITEM.get(), TechContent.TERMINAL.get())) registration.addRecipeCatalyst(machine, ENERGY);
    }

    /** On a machine's panel: the energy gauge opens the energy pages; the crusher's arrow and the generator's flame their recipes. */
    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
            @Override public Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double mouseX, double mouseY) {
                List<IGuiClickableArea> areas = new ArrayList<>();
                areas.add(silent(IGuiClickableArea.createBasic(MachineScreen.GAUGE_X, MachineScreen.GAUGE_Y, MachineScreen.GAUGE_W, MachineScreen.GAUGE_H, ENERGY)));
                switch (screen.getMenu().kind()) {
                    case CRUSHER -> areas.add(IGuiClickableArea.createBasic(MachineMenu.ARROW_X, MachineMenu.SLOT_Y + 3, MachineMenu.ARROW_W + 5, 10, CRUSHING));
                    case COMBUSTION -> areas.add(IGuiClickableArea.createBasic(MachineMenu.SLOT_X - 14, MachineMenu.SLOT_Y, 8, 16, RecipeTypes.FUELING));
                    case COMPRESSOR -> areas.add(IGuiClickableArea.createBasic(MachineMenu.COMPRESSOR_ARROW_X, MachineMenu.SLOT_Y + 3, MachineMenu.COMPRESSOR_ARROW_W + 5, 10, COMPRESSING));
                    case COMBINER -> areas.add(IGuiClickableArea.createBasic(MachineMenu.COMPRESSOR_ARROW_X, MachineMenu.SLOT_Y + 3, MachineMenu.COMPRESSOR_ARROW_W + 5, 10, COMBINING));
                    case TRANSFORMER -> areas.add(IGuiClickableArea.createBasic(MachineMenu.COMPRESSOR_ARROW_X, MachineMenu.SLOT_Y + 3, MachineMenu.COMPRESSOR_ARROW_W + 5, 10, TRANSFORMING));
                    case REACTOR -> areas.add(IGuiClickableArea.createBasic(MachineMenu.REACTOR_ARROW_X, MachineMenu.SLOT_Y + 3, MachineMenu.REACTOR_ARROW_W + 5, 10, REACTOR_FUSING));
                    default -> { }
                }
                return areas;
            }
        });
    }

    /** A clickable area without JEI's "Show Recipes" tooltip, for spots where the panel draws its own (the energy gauge). */
    private static IGuiClickableArea silent(IGuiClickableArea area) {
        return new IGuiClickableArea() {
            @Override public net.minecraft.client.renderer.Rect2i getArea() { return area.getArea(); }
            @Override public boolean isTooltipEnabled() { return false; }
            @Override public void onClick(mezz.jei.api.recipe.IFocusFactory focuses, mezz.jei.api.runtime.IRecipesGui recipes) { area.onClick(focuses, recipes); }
        };
    }

    /** The "+" in JEI moves ores from the inventory into the crusher, and the five ingredients into the reactor. */
    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new IRecipeTransferInfo<MachineMenu, Crushing.Recipe>() {
            @Override public Class<? extends MachineMenu> getContainerClass() { return MachineMenu.class; }
            @Override public Optional<MenuType<MachineMenu>> getMenuType() { return Optional.of(TechContent.MACHINE_MENU.get()); }
            @Override public RecipeType<Crushing.Recipe> getRecipeType() { return CRUSHING; }
            @Override public boolean canHandle(MachineMenu menu, Crushing.Recipe recipe) { return menu.kind() == MachineMenu.Kind.CRUSHER; }
            @Override public List<Slot> getRecipeSlots(MachineMenu menu, Crushing.Recipe recipe) { return List.of(menu.getSlot(CrusherBlockEntity.INPUT)); }
            @Override public List<Slot> getInventorySlots(MachineMenu menu, Crushing.Recipe recipe) { return menu.slots.subList(MachineMenu.Kind.CRUSHER.slots, menu.slots.size()); }
        });
        registration.addRecipeTransferHandler(new IRecipeTransferInfo<MachineMenu, ReactorCategory.Fusion>() {
            @Override public Class<? extends MachineMenu> getContainerClass() { return MachineMenu.class; }
            @Override public Optional<MenuType<MachineMenu>> getMenuType() { return Optional.of(TechContent.MACHINE_MENU.get()); }
            @Override public RecipeType<ReactorCategory.Fusion> getRecipeType() { return REACTOR_FUSING; }
            @Override public boolean canHandle(MachineMenu menu, ReactorCategory.Fusion recipe) { return menu.kind() == MachineMenu.Kind.REACTOR; }
            @Override public List<Slot> getRecipeSlots(MachineMenu menu, ReactorCategory.Fusion recipe) { return menu.slots.subList(0, net.megonha.ucdm.tech.ReactorBlockEntity.INPUTS); }
            @Override public List<Slot> getInventorySlots(MachineMenu menu, ReactorCategory.Fusion recipe) { return menu.slots.subList(MachineMenu.Kind.REACTOR.slots, menu.slots.size()); }
        });
    }
}
