package net.megonha.ucdm.material;

import java.util.EnumMap;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Update I: two new ores and their gear.
 * <ul>
 * <li><b>Meganium</b>: a lime-green gem, a little rarer than diamond, from y 10 down to y -55 in stone and deepslate;
 * mined with a diamond pickaxe. Its tools (2500 uses, efficiency 15) can mine adamantite.</li>
 * <li><b>Adamantite</b>: a navy-blue metal, rarer still, from y -12 down to y -55 in deepslate only; mined with a
 * netherite (or meganium) pickaxe. Its ore drops raw adamantite. Its tools (5000 uses, efficiency 25) are made with
 * carbon fibre rods instead of sticks.</li>
 * </ul>
 * Ore Update II: two more metals, deeper and rarer, both in deepslate only, both forged with carbon fibre rods.
 * <ul>
 * <li><b>Platinum</b>: an aqua-green metal, a little rarer than adamantite, from y -15 down to y -55; mined with an
 * adamantite pickaxe or better. Its tools: 8000 uses, efficiency 40.</li>
 * <li><b>Titanium</b>: a hot-pink metal, a little rarer than platinum, from y -20 down to y -55; mined with a platinum
 * pickaxe or better. Its tools: 5000 uses, efficiency 25, but the hardest hitting of all.</li>
 * </ul>
 * Ore &amp; Tech Update: cobalt and tungsten.
 * <ul>
 * <li><b>Cobalt</b>: a deep-blue metal from the Nether, in netherrack from y 32 down to y 0, a little more common than
 * ancient debris; mined with an adamantite pickaxe or better. Its gear has platinum's numbers, but it never burns.</li>
 * <li><b>Tungsten</b>: not mined but made, in the tungsten compressor, from one ingot each of titanium, platinum, cobalt
 * and adamantite. Its gear (20000 uses, efficiency 180) is crafted on top of titanium gear, which keeps its
 * enchantments ({@link GearUpgradeRecipe}).</li>
 * </ul>
 * Ore Update V: lightning, uranium and californium.
 * <ul>
 * <li><b>Lightning</b>: shards dropped by Speedons, crushed into lightning dust and smelted into lightning ingots.</li>
 * <li><b>Uranium</b>: a fluorescent lime-green ore from y 36 down to y -55 (stone and deepslate), a little rarer than
 * iron, mined with a stone pickaxe or better. No gear: it fuels the nuclear generator (as do lightning, californium and
 * other mods' atomic metals) and goes into californium.</li>
 * <li><b>Californium</b>: made in the nuclear combiner from tungsten, a lightning ingot, glowstone dust and uranium.
 * Its gear (35000 uses, efficiency 250) is crafted on top of tungsten gear, keeping its enchantments.</li>
 * </ul>
 * Who mines what is written in block tags: {@code ucdm:needs_adamantite_tool} (platinum and titanium) is out of reach for
 * every vanilla tier and for meganium, {@code ucdm:needs_platinum_tool} (titanium) for adamantite too.
 * Every metal from adamantite on has a storage block of nine ingots; ultracarbon's came in 0.26.0.
 * <p>
 * Transcendental Ore Update VI (0.37.0): <b>niobium</b>, made in the Megalomania Reactor (an eight-block multiblock,
 * {@link net.megonha.ucdm.tech.ReactorBlockEntity}) from titanium, tungsten, californium, ultracarbon and a block of
 * meganium. Its gear (80000 uses, efficiency 600) is crafted on top of ultracarbon gear, keeping its enchantments.
 * The crusher, the dusts and the carbon fibre live in {@link Crushing} and {@code TechContent}.
 */
public final class Materials {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, UCDM.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UCDM.MODID);
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, UCDM.MODID);
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, GearUpgradeRecipe.Serializer> GEAR_UPGRADE =
            RECIPE_SERIALIZERS.register("gear_upgrade", GearUpgradeRecipe.Serializer::new);

    // --- tool tiers: the attack damage of each tool is set on the tool itself (see tools()) ---
    private static net.minecraft.tags.TagKey<Block> blockTag(String name) {
        return net.minecraft.tags.TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name));
    }
    /** What adamantite cannot mine (titanium); what platinum and titanium cannot mine (nothing). */
    public static final net.minecraft.tags.TagKey<Block> INCORRECT_FOR_ADAMANTITE = blockTag("incorrect_for_adamantite_tool"),
            INCORRECT_FOR_PLATINUM = blockTag("incorrect_for_platinum_tool");
    public static final int MEGANIUM_USES = 2500, ADAMANTITE_USES = 5000;
    public static final float MEGANIUM_SPEED = 15, ADAMANTITE_SPEED = 25;
    /** Neither tier has anything it cannot mine, so both break adamantite ore. */
    public static final Tier MEGANIUM_TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, MEGANIUM_USES, MEGANIUM_SPEED, 4, 15,
            () -> Ingredient.of(Materials.MEGANIUM.get()));
    public static final Tier ADAMANTITE_TIER = new SimpleTier(INCORRECT_FOR_ADAMANTITE, ADAMANTITE_USES, ADAMANTITE_SPEED, 5, 18,
            () -> Ingredient.of(Materials.ADAMANTITE_INGOT.get()));
    public static final int PLATINUM_USES = 8000, TITANIUM_USES = 12500, COBALT_USES = 8000, TUNGSTEN_USES = 20000, CALIFORNIUM_USES = 35000;
    public static final float PLATINUM_SPEED = 40, TITANIUM_SPEED = 80, COBALT_SPEED = 40, TUNGSTEN_SPEED = 180, CALIFORNIUM_SPEED = 250;
    /** Platinum and titanium have nothing they cannot mine. */
    public static final Tier PLATINUM_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, PLATINUM_USES, PLATINUM_SPEED, 6, 20,
            () -> Ingredient.of(Materials.PLATINUM_INGOT.get()));
    public static final Tier TITANIUM_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, TITANIUM_USES, TITANIUM_SPEED, 7, 22,
            () -> Ingredient.of(Materials.TITANIUM_INGOT.get()));
    public static final Tier COBALT_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, COBALT_USES, COBALT_SPEED, 6, 20,
            () -> Ingredient.of(Materials.COBALT_INGOT.get()));
    public static final Tier TUNGSTEN_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, TUNGSTEN_USES, TUNGSTEN_SPEED, 8, 25,
            () -> Ingredient.of(Materials.TUNGSTEN_INGOT.get()));
    public static final Tier CALIFORNIUM_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, CALIFORNIUM_USES, CALIFORNIUM_SPEED, 9, 28,
            () -> Ingredient.of(Materials.CALIFORNIUM_INGOT.get()));
    /** Boss Update: ultracarbon, an alloy of californium, carbon, netherite and diamond made in the carbon transformer. */
    public static final int ULTRACARBON_USES = 50000;
    public static final float ULTRACARBON_SPEED = 400;
    public static final Tier ULTRACARBON_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, ULTRACARBON_USES, ULTRACARBON_SPEED, 10, 30,
            () -> Ingredient.of(Materials.ULTRACARBON_INGOT.get()));
    /** Ore Update VI: niobium, from the Megalomania Reactor. */
    public static final int NIOBIUM_USES = 80000;
    public static final float NIOBIUM_SPEED = 600;
    public static final Tier NIOBIUM_TIER = new SimpleTier(INCORRECT_FOR_PLATINUM, NIOBIUM_USES, NIOBIUM_SPEED, 11, 32,
            () -> Ingredient.of(Materials.NIOBIUM_INGOT.get()));

    // --- armour ---
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MEGANIUM_ARMOR = ARMOR_MATERIALS.register("meganium",
            () -> armor("meganium", 4, 9, 7, 4, 15, SoundEvents.ARMOR_EQUIP_DIAMOND, 3, 0, () -> Ingredient.of(Materials.MEGANIUM.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ADAMANTITE_ARMOR = ARMOR_MATERIALS.register("adamantite",
            () -> armor("adamantite", 6, 12, 10, 6, 18, SoundEvents.ARMOR_EQUIP_NETHERITE, 5, 0.15F, () -> Ingredient.of(Materials.ADAMANTITE_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PLATINUM_ARMOR = ARMOR_MATERIALS.register("platinum",
            () -> armor("platinum", 9, 15, 13, 9, 20, SoundEvents.ARMOR_EQUIP_NETHERITE, 8, 0.2F, () -> Ingredient.of(Materials.PLATINUM_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TITANIUM_ARMOR = ARMOR_MATERIALS.register("titanium",
            () -> armor("titanium", 13, 23, 20, 13, 22, SoundEvents.ARMOR_EQUIP_NETHERITE, 10, 0.25F, () -> Ingredient.of(Materials.TITANIUM_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> COBALT_ARMOR = ARMOR_MATERIALS.register("cobalt",
            () -> armor("cobalt", 9, 15, 13, 9, 20, SoundEvents.ARMOR_EQUIP_NETHERITE, 8, 0.2F, () -> Ingredient.of(Materials.COBALT_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TUNGSTEN_ARMOR = ARMOR_MATERIALS.register("tungsten",
            () -> armor("tungsten", 23, 32, 29, 23, 25, SoundEvents.ARMOR_EQUIP_NETHERITE, 20, 0.3F, () -> Ingredient.of(Materials.TUNGSTEN_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CALIFORNIUM_ARMOR = ARMOR_MATERIALS.register("californium",
            () -> armor("californium", 25, 55, 50, 25, 28, SoundEvents.ARMOR_EQUIP_NETHERITE, 25, 0.4F, () -> Ingredient.of(Materials.CALIFORNIUM_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ULTRACARBON_ARMOR = ARMOR_MATERIALS.register("ultracarbon",
            () -> armor("ultracarbon", 35, 75, 67, 35, 30, SoundEvents.ARMOR_EQUIP_NETHERITE, 30, 0.5F, () -> Ingredient.of(Materials.ULTRACARBON_INGOT.get())));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> NIOBIUM_ARMOR = ARMOR_MATERIALS.register("niobium",
            () -> armor("niobium", 50, 120, 110, 50, 32, SoundEvents.ARMOR_EQUIP_NETHERITE, 40, 0.6F, () -> Ingredient.of(Materials.NIOBIUM_INGOT.get())));
    private static ArmorMaterial armor(String name, int helmet, int chestplate, int leggings, int boots, int enchantment, Holder<net.minecraft.sounds.SoundEvent> sound,
                                       float toughness, float knockbackResistance, java.util.function.Supplier<Ingredient> repair) {
        var defense = new EnumMap<ArmorItem.Type, Integer>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.HELMET, helmet); defense.put(ArmorItem.Type.CHESTPLATE, chestplate);
        defense.put(ArmorItem.Type.LEGGINGS, leggings); defense.put(ArmorItem.Type.BOOTS, boots);
        defense.put(ArmorItem.Type.BODY, chestplate);
        return new ArmorMaterial(defense, enchantment, sound, repair, List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name))),
                toughness, knockbackResistance);
    }
    /** Durability multipliers (diamond is 33, netherite 37). */
    static final int MEGANIUM_DURABILITY = 40, ADAMANTITE_DURABILITY = 50, PLATINUM_DURABILITY = 65, TITANIUM_DURABILITY = 75,
            COBALT_DURABILITY = 65, TUNGSTEN_DURABILITY = 100, CALIFORNIUM_DURABILITY = 130, ULTRACARBON_DURABILITY = 200, NIOBIUM_DURABILITY = 300;

    // --- blocks ---
    public static final DeferredBlock<DropExperienceBlock> MEGANIUM_ORE = BLOCKS.register("meganium_ore", () -> new DropExperienceBlock(UniformInt.of(3, 7),
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5F, 3).requiresCorrectToolForDrops()));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_MEGANIUM_ORE = BLOCKS.register("deepslate_meganium_ore", () -> new DropExperienceBlock(UniformInt.of(3, 7),
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(5, 3).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));
    public static final DeferredBlock<Block> MEGANIUM_BLOCK = BLOCKS.registerSimpleBlock("meganium_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(5, 6).requiresCorrectToolForDrops().sound(SoundType.METAL));
    public static final DeferredBlock<Block> ADAMANTITE_ORE = BLOCKS.registerSimpleBlock("adamantite_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(6, 9).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));
    public static final DeferredBlock<Block> ADAMANTITE_BLOCK = BLOCKS.registerSimpleBlock("adamantite_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(25, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));

    public static final DeferredBlock<Block> PLATINUM_ORE = BLOCKS.registerSimpleBlock("platinum_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(7, 10).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));
    public static final DeferredBlock<Block> PLATINUM_BLOCK = BLOCKS.registerSimpleBlock("platinum_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(30, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredBlock<Block> TITANIUM_ORE = BLOCKS.registerSimpleBlock("titanium_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(8, 12).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));
    public static final DeferredBlock<Block> TITANIUM_BLOCK = BLOCKS.registerSimpleBlock("titanium_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(35, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));

    public static final DeferredBlock<DropExperienceBlock> COBALT_ORE = BLOCKS.register("cobalt_ore", () -> new DropExperienceBlock(UniformInt.of(2, 5),
            BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).strength(6, 9).requiresCorrectToolForDrops().sound(SoundType.NETHER_ORE)));
    public static final DeferredBlock<Block> COBALT_BLOCK = BLOCKS.registerSimpleBlock("cobalt_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(30, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredBlock<Block> TUNGSTEN_BLOCK = BLOCKS.registerSimpleBlock("tungsten_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(50, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));

    /** Uranium glows: its ores and block give off a faint light. */
    public static final DeferredBlock<Block> URANIUM_ORE = BLOCKS.registerSimpleBlock("uranium_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3, 3).requiresCorrectToolForDrops().lightLevel(state -> 4));
    public static final DeferredBlock<Block> DEEPSLATE_URANIUM_ORE = BLOCKS.registerSimpleBlock("deepslate_uranium_ore",
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5F, 3).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE).lightLevel(state -> 4));
    public static final DeferredBlock<Block> URANIUM_BLOCK = BLOCKS.registerSimpleBlock("uranium_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(5, 6).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(state -> 7));
    public static final DeferredBlock<Block> CALIFORNIUM_BLOCK = BLOCKS.registerSimpleBlock("californium_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(60, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 10));

    /** Nine ultracarbon ingots; the hardest of the metal blocks. */
    public static final DeferredBlock<Block> ULTRACARBON_BLOCK = BLOCKS.registerSimpleBlock("ultracarbon_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(80, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));
    /** Nine niobium ingots: harder still, with a faint golden gleam. */
    public static final DeferredBlock<Block> NIOBIUM_BLOCK = BLOCKS.registerSimpleBlock("niobium_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(100, 1200).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 6));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> MEGANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(MEGANIUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DEEPSLATE_MEGANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_MEGANIUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MEGANIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(MEGANIUM_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ADAMANTITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(ADAMANTITE_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ADAMANTITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ADAMANTITE_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> PLATINUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(PLATINUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> PLATINUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(PLATINUM_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TITANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(TITANIUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TITANIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(TITANIUM_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COBALT_ORE_ITEM = ITEMS.registerSimpleBlockItem(COBALT_ORE, new Item.Properties().fireResistant());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COBALT_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(COBALT_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TUNGSTEN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(TUNGSTEN_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> URANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(URANIUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DEEPSLATE_URANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_URANIUM_ORE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> URANIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(URANIUM_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CALIFORNIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(CALIFORNIUM_BLOCK,
            new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ULTRACARBON_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ULTRACARBON_BLOCK,
            new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> NIOBIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(NIOBIUM_BLOCK,
            new Item.Properties().fireResistant().rarity(Rarity.EPIC));

    // --- materials ---
    public static final DeferredItem<Item> MEGANIUM = ITEMS.registerSimpleItem("meganium");
    public static final DeferredItem<Item> RAW_ADAMANTITE = ITEMS.registerSimpleItem("raw_adamantite", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> ADAMANTITE_INGOT = ITEMS.registerSimpleItem("adamantite_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> RAW_PLATINUM = ITEMS.registerSimpleItem("raw_platinum");
    public static final DeferredItem<Item> PLATINUM_INGOT = ITEMS.registerSimpleItem("platinum_ingot");
    public static final DeferredItem<Item> RAW_TITANIUM = ITEMS.registerSimpleItem("raw_titanium", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> TITANIUM_INGOT = ITEMS.registerSimpleItem("titanium_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> RAW_COBALT = ITEMS.registerSimpleItem("raw_cobalt", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> COBALT_INGOT = ITEMS.registerSimpleItem("cobalt_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> TUNGSTEN_INGOT = ITEMS.registerSimpleItem("tungsten_ingot", new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> LIGHTNING_SHARD = ITEMS.registerSimpleItem("lightning_shard", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> LIGHTNING_INGOT = ITEMS.registerSimpleItem("lightning_ingot", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RAW_URANIUM = ITEMS.registerSimpleItem("raw_uranium");
    public static final DeferredItem<Item> URANIUM_INGOT = ITEMS.registerSimpleItem("uranium_ingot", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> CALIFORNIUM_INGOT = ITEMS.registerSimpleItem("californium_ingot", new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> CARBON_DUST = ITEMS.registerSimpleItem("carbon_dust");
    public static final DeferredItem<Item> CARBON_FIBER_ROD = ITEMS.registerSimpleItem("carbon_fiber_rod");
    /** Carbon dust smelted into a bar; one of the four parts of ultracarbon. */
    public static final DeferredItem<Item> CARBON_INGOT = ITEMS.registerSimpleItem("carbon_ingot");
    public static final DeferredItem<Item> ULTRACARBON_INGOT = ITEMS.registerSimpleItem("ultracarbon_ingot", new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> NIOBIUM_INGOT = ITEMS.registerSimpleItem("niobium_ingot", new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    /** Nuggets (0.32.0): nine to an ingot, and what tools and armour of these metals melt down to. */
    public static final List<String> NUGGETS = List.of("adamantite", "platinum", "cobalt", "titanium", "tungsten", "californium", "ultracarbon", "niobium");
    public static final List<DeferredItem<Item>> NUGGET_ITEMS = NUGGETS.stream().map(name -> ITEMS.registerSimpleItem(name + "_nugget",
            name.equals("platinum") ? new Item.Properties() : name.equals("tungsten") || name.equals("californium") || name.equals("ultracarbon") || name.equals("niobium")
                    ? new Item.Properties().fireResistant().rarity(Rarity.EPIC) : new Item.Properties().fireResistant())).toList();
    /** Crushed ores: the crusher's output, smelted back into ingots or gems. Coal becomes carbon dust. */
    public static final List<String> DUSTS = List.of("iron", "gold", "copper", "diamond", "emerald", "lapis", "quartz", "netherite_scrap", "meganium", "adamantite",
            "platinum", "titanium", "cobalt", "uranium", "lightning");
    private static final List<String> FIREPROOF_DUSTS = List.of("netherite_scrap", "adamantite", "titanium", "cobalt");
    public static final List<DeferredItem<Item>> DUST_ITEMS = DUSTS.stream().map(name -> ITEMS.registerSimpleItem(name + "_dust",
            FIREPROOF_DUSTS.contains(name) ? new Item.Properties().fireResistant() : new Item.Properties())).toList();

    // --- tools: damage is the total shown in the tooltip (1 from the hand, the tier bonus, the tool's own) ---
    private static Item.Properties tool(boolean fire, net.minecraft.world.item.component.ItemAttributeModifiers attributes) {
        Item.Properties properties = new Item.Properties().attributes(attributes);
        return fire ? properties.fireResistant() : properties;
    }
    private static float bonus(Tier tier, float total) { return total - 1 - tier.getAttackDamageBonus(); }
    public static final DeferredItem<SwordItem> MEGANIUM_SWORD = ITEMS.register("meganium_sword",
            () -> new SwordItem(MEGANIUM_TIER, tool(false, SwordItem.createAttributes(MEGANIUM_TIER, bonus(MEGANIUM_TIER, 10), -2.4F))));
    public static final DeferredItem<ShovelItem> MEGANIUM_SHOVEL = ITEMS.register("meganium_shovel",
            () -> new ShovelItem(MEGANIUM_TIER, tool(false, ShovelItem.createAttributes(MEGANIUM_TIER, bonus(MEGANIUM_TIER, 8.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> MEGANIUM_PICKAXE = ITEMS.register("meganium_pickaxe",
            () -> new PickaxeItem(MEGANIUM_TIER, tool(false, PickaxeItem.createAttributes(MEGANIUM_TIER, bonus(MEGANIUM_TIER, 8), -2.8F))));
    public static final DeferredItem<AxeItem> MEGANIUM_AXE = ITEMS.register("meganium_axe",
            () -> new AxeItem(MEGANIUM_TIER, tool(false, AxeItem.createAttributes(MEGANIUM_TIER, bonus(MEGANIUM_TIER, 12), -3.0F))));
    public static final DeferredItem<HoeItem> MEGANIUM_HOE = ITEMS.register("meganium_hoe",
            () -> new HoeItem(MEGANIUM_TIER, tool(false, HoeItem.createAttributes(MEGANIUM_TIER, bonus(MEGANIUM_TIER, 1), 0.0F))));
    public static final DeferredItem<SwordItem> ADAMANTITE_SWORD = ITEMS.register("adamantite_sword",
            () -> new SwordItem(ADAMANTITE_TIER, tool(true, SwordItem.createAttributes(ADAMANTITE_TIER, bonus(ADAMANTITE_TIER, 15), -2.4F))));
    public static final DeferredItem<ShovelItem> ADAMANTITE_SHOVEL = ITEMS.register("adamantite_shovel",
            () -> new ShovelItem(ADAMANTITE_TIER, tool(true, ShovelItem.createAttributes(ADAMANTITE_TIER, bonus(ADAMANTITE_TIER, 13.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> ADAMANTITE_PICKAXE = ITEMS.register("adamantite_pickaxe",
            () -> new PickaxeItem(ADAMANTITE_TIER, tool(true, PickaxeItem.createAttributes(ADAMANTITE_TIER, bonus(ADAMANTITE_TIER, 13), -2.8F))));
    public static final DeferredItem<AxeItem> ADAMANTITE_AXE = ITEMS.register("adamantite_axe",
            () -> new AxeItem(ADAMANTITE_TIER, tool(true, AxeItem.createAttributes(ADAMANTITE_TIER, bonus(ADAMANTITE_TIER, 17), -3.0F))));
    public static final DeferredItem<HoeItem> ADAMANTITE_HOE = ITEMS.register("adamantite_hoe",
            () -> new HoeItem(ADAMANTITE_TIER, tool(true, HoeItem.createAttributes(ADAMANTITE_TIER, bonus(ADAMANTITE_TIER, 1), 0.0F))));

    public static final DeferredItem<SwordItem> PLATINUM_SWORD = ITEMS.register("platinum_sword",
            () -> new SwordItem(PLATINUM_TIER, tool(false, SwordItem.createAttributes(PLATINUM_TIER, bonus(PLATINUM_TIER, 20), -2.4F))));
    public static final DeferredItem<ShovelItem> PLATINUM_SHOVEL = ITEMS.register("platinum_shovel",
            () -> new ShovelItem(PLATINUM_TIER, tool(false, ShovelItem.createAttributes(PLATINUM_TIER, bonus(PLATINUM_TIER, 18.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> PLATINUM_PICKAXE = ITEMS.register("platinum_pickaxe",
            () -> new PickaxeItem(PLATINUM_TIER, tool(false, PickaxeItem.createAttributes(PLATINUM_TIER, bonus(PLATINUM_TIER, 18), -2.8F))));
    public static final DeferredItem<AxeItem> PLATINUM_AXE = ITEMS.register("platinum_axe",
            () -> new AxeItem(PLATINUM_TIER, tool(false, AxeItem.createAttributes(PLATINUM_TIER, bonus(PLATINUM_TIER, 22), -3.0F))));
    public static final DeferredItem<HoeItem> PLATINUM_HOE = ITEMS.register("platinum_hoe",
            () -> new HoeItem(PLATINUM_TIER, tool(false, HoeItem.createAttributes(PLATINUM_TIER, bonus(PLATINUM_TIER, 1), 0.0F))));
    public static final DeferredItem<SwordItem> TITANIUM_SWORD = ITEMS.register("titanium_sword",
            () -> new SwordItem(TITANIUM_TIER, tool(true, SwordItem.createAttributes(TITANIUM_TIER, bonus(TITANIUM_TIER, 30), -2.4F))));
    public static final DeferredItem<ShovelItem> TITANIUM_SHOVEL = ITEMS.register("titanium_shovel",
            () -> new ShovelItem(TITANIUM_TIER, tool(true, ShovelItem.createAttributes(TITANIUM_TIER, bonus(TITANIUM_TIER, 27.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> TITANIUM_PICKAXE = ITEMS.register("titanium_pickaxe",
            () -> new PickaxeItem(TITANIUM_TIER, tool(true, PickaxeItem.createAttributes(TITANIUM_TIER, bonus(TITANIUM_TIER, 27), -2.8F))));
    public static final DeferredItem<AxeItem> TITANIUM_AXE = ITEMS.register("titanium_axe",
            () -> new AxeItem(TITANIUM_TIER, tool(true, AxeItem.createAttributes(TITANIUM_TIER, bonus(TITANIUM_TIER, 32), -3.0F))));
    public static final DeferredItem<HoeItem> TITANIUM_HOE = ITEMS.register("titanium_hoe",
            () -> new HoeItem(TITANIUM_TIER, tool(true, HoeItem.createAttributes(TITANIUM_TIER, bonus(TITANIUM_TIER, 1), 0.0F))));

    public static final DeferredItem<SwordItem> COBALT_SWORD = ITEMS.register("cobalt_sword",
            () -> new SwordItem(COBALT_TIER, tool(true, SwordItem.createAttributes(COBALT_TIER, bonus(COBALT_TIER, 20), -2.4F))));
    public static final DeferredItem<ShovelItem> COBALT_SHOVEL = ITEMS.register("cobalt_shovel",
            () -> new ShovelItem(COBALT_TIER, tool(true, ShovelItem.createAttributes(COBALT_TIER, bonus(COBALT_TIER, 18.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> COBALT_PICKAXE = ITEMS.register("cobalt_pickaxe",
            () -> new PickaxeItem(COBALT_TIER, tool(true, PickaxeItem.createAttributes(COBALT_TIER, bonus(COBALT_TIER, 18), -2.8F))));
    public static final DeferredItem<AxeItem> COBALT_AXE = ITEMS.register("cobalt_axe",
            () -> new AxeItem(COBALT_TIER, tool(true, AxeItem.createAttributes(COBALT_TIER, bonus(COBALT_TIER, 22), -3.0F))));
    public static final DeferredItem<HoeItem> COBALT_HOE = ITEMS.register("cobalt_hoe",
            () -> new HoeItem(COBALT_TIER, tool(true, HoeItem.createAttributes(COBALT_TIER, bonus(COBALT_TIER, 1), 0.0F))));
    public static final DeferredItem<SwordItem> TUNGSTEN_SWORD = ITEMS.register("tungsten_sword",
            () -> new SwordItem(TUNGSTEN_TIER, tool(true, SwordItem.createAttributes(TUNGSTEN_TIER, bonus(TUNGSTEN_TIER, 40), -2.4F))));
    public static final DeferredItem<ShovelItem> TUNGSTEN_SHOVEL = ITEMS.register("tungsten_shovel",
            () -> new ShovelItem(TUNGSTEN_TIER, tool(true, ShovelItem.createAttributes(TUNGSTEN_TIER, bonus(TUNGSTEN_TIER, 38.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> TUNGSTEN_PICKAXE = ITEMS.register("tungsten_pickaxe",
            () -> new PickaxeItem(TUNGSTEN_TIER, tool(true, PickaxeItem.createAttributes(TUNGSTEN_TIER, bonus(TUNGSTEN_TIER, 38), -2.8F))));
    public static final DeferredItem<AxeItem> TUNGSTEN_AXE = ITEMS.register("tungsten_axe",
            () -> new AxeItem(TUNGSTEN_TIER, tool(true, AxeItem.createAttributes(TUNGSTEN_TIER, bonus(TUNGSTEN_TIER, 42), -3.0F))));
    public static final DeferredItem<HoeItem> TUNGSTEN_HOE = ITEMS.register("tungsten_hoe",
            () -> new HoeItem(TUNGSTEN_TIER, tool(true, HoeItem.createAttributes(TUNGSTEN_TIER, bonus(TUNGSTEN_TIER, 1), 0.0F))));

    public static final DeferredItem<SwordItem> CALIFORNIUM_SWORD = ITEMS.register("californium_sword",
            () -> new SwordItem(CALIFORNIUM_TIER, tool(true, SwordItem.createAttributes(CALIFORNIUM_TIER, bonus(CALIFORNIUM_TIER, 50), -2.4F))));
    public static final DeferredItem<ShovelItem> CALIFORNIUM_SHOVEL = ITEMS.register("californium_shovel",
            () -> new ShovelItem(CALIFORNIUM_TIER, tool(true, ShovelItem.createAttributes(CALIFORNIUM_TIER, bonus(CALIFORNIUM_TIER, 48.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> CALIFORNIUM_PICKAXE = ITEMS.register("californium_pickaxe",
            () -> new PickaxeItem(CALIFORNIUM_TIER, tool(true, PickaxeItem.createAttributes(CALIFORNIUM_TIER, bonus(CALIFORNIUM_TIER, 48), -2.8F))));
    public static final DeferredItem<AxeItem> CALIFORNIUM_AXE = ITEMS.register("californium_axe",
            () -> new AxeItem(CALIFORNIUM_TIER, tool(true, AxeItem.createAttributes(CALIFORNIUM_TIER, bonus(CALIFORNIUM_TIER, 52), -3.0F))));
    public static final DeferredItem<HoeItem> CALIFORNIUM_HOE = ITEMS.register("californium_hoe",
            () -> new HoeItem(CALIFORNIUM_TIER, tool(true, HoeItem.createAttributes(CALIFORNIUM_TIER, bonus(CALIFORNIUM_TIER, 1), 0.0F))));
    public static final DeferredItem<SwordItem> ULTRACARBON_SWORD = ITEMS.register("ultracarbon_sword",
            () -> new SwordItem(ULTRACARBON_TIER, epic(SwordItem.createAttributes(ULTRACARBON_TIER, bonus(ULTRACARBON_TIER, 60), -2.4F))));
    public static final DeferredItem<ShovelItem> ULTRACARBON_SHOVEL = ITEMS.register("ultracarbon_shovel",
            () -> new ShovelItem(ULTRACARBON_TIER, epic(ShovelItem.createAttributes(ULTRACARBON_TIER, bonus(ULTRACARBON_TIER, 58.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> ULTRACARBON_PICKAXE = ITEMS.register("ultracarbon_pickaxe",
            () -> new PickaxeItem(ULTRACARBON_TIER, epic(PickaxeItem.createAttributes(ULTRACARBON_TIER, bonus(ULTRACARBON_TIER, 58), -2.8F))));
    public static final DeferredItem<AxeItem> ULTRACARBON_AXE = ITEMS.register("ultracarbon_axe",
            () -> new AxeItem(ULTRACARBON_TIER, epic(AxeItem.createAttributes(ULTRACARBON_TIER, bonus(ULTRACARBON_TIER, 62), -3.0F))));
    public static final DeferredItem<HoeItem> ULTRACARBON_HOE = ITEMS.register("ultracarbon_hoe",
            () -> new HoeItem(ULTRACARBON_TIER, epic(HoeItem.createAttributes(ULTRACARBON_TIER, bonus(ULTRACARBON_TIER, 1), 0.0F))));
    public static final DeferredItem<SwordItem> NIOBIUM_SWORD = ITEMS.register("niobium_sword",
            () -> new SwordItem(NIOBIUM_TIER, epic(SwordItem.createAttributes(NIOBIUM_TIER, bonus(NIOBIUM_TIER, 80), -2.4F))));
    public static final DeferredItem<ShovelItem> NIOBIUM_SHOVEL = ITEMS.register("niobium_shovel",
            () -> new ShovelItem(NIOBIUM_TIER, epic(ShovelItem.createAttributes(NIOBIUM_TIER, bonus(NIOBIUM_TIER, 78.5F), -3.0F))));
    public static final DeferredItem<PickaxeItem> NIOBIUM_PICKAXE = ITEMS.register("niobium_pickaxe",
            () -> new PickaxeItem(NIOBIUM_TIER, epic(PickaxeItem.createAttributes(NIOBIUM_TIER, bonus(NIOBIUM_TIER, 78), -2.8F))));
    public static final DeferredItem<AxeItem> NIOBIUM_AXE = ITEMS.register("niobium_axe",
            () -> new AxeItem(NIOBIUM_TIER, epic(AxeItem.createAttributes(NIOBIUM_TIER, bonus(NIOBIUM_TIER, 82), -3.0F))));
    public static final DeferredItem<HoeItem> NIOBIUM_HOE = ITEMS.register("niobium_hoe",
            () -> new HoeItem(NIOBIUM_TIER, epic(HoeItem.createAttributes(NIOBIUM_TIER, bonus(NIOBIUM_TIER, 1), 0.0F))));
    private static Item.Properties epic(net.minecraft.world.item.component.ItemAttributeModifiers attributes) { return tool(true, attributes).rarity(Rarity.EPIC); }

    public static final DeferredItem<ArmorItem> MEGANIUM_HELMET = armorItem("meganium_helmet", MEGANIUM_ARMOR, ArmorItem.Type.HELMET, MEGANIUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> MEGANIUM_CHESTPLATE = armorItem("meganium_chestplate", MEGANIUM_ARMOR, ArmorItem.Type.CHESTPLATE, MEGANIUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> MEGANIUM_LEGGINGS = armorItem("meganium_leggings", MEGANIUM_ARMOR, ArmorItem.Type.LEGGINGS, MEGANIUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> MEGANIUM_BOOTS = armorItem("meganium_boots", MEGANIUM_ARMOR, ArmorItem.Type.BOOTS, MEGANIUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> ADAMANTITE_HELMET = armorItem("adamantite_helmet", ADAMANTITE_ARMOR, ArmorItem.Type.HELMET, ADAMANTITE_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ADAMANTITE_CHESTPLATE = armorItem("adamantite_chestplate", ADAMANTITE_ARMOR, ArmorItem.Type.CHESTPLATE, ADAMANTITE_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ADAMANTITE_LEGGINGS = armorItem("adamantite_leggings", ADAMANTITE_ARMOR, ArmorItem.Type.LEGGINGS, ADAMANTITE_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ADAMANTITE_BOOTS = armorItem("adamantite_boots", ADAMANTITE_ARMOR, ArmorItem.Type.BOOTS, ADAMANTITE_DURABILITY, true);
    public static final DeferredItem<ArmorItem> PLATINUM_HELMET = armorItem("platinum_helmet", PLATINUM_ARMOR, ArmorItem.Type.HELMET, PLATINUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> PLATINUM_CHESTPLATE = armorItem("platinum_chestplate", PLATINUM_ARMOR, ArmorItem.Type.CHESTPLATE, PLATINUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> PLATINUM_LEGGINGS = armorItem("platinum_leggings", PLATINUM_ARMOR, ArmorItem.Type.LEGGINGS, PLATINUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> PLATINUM_BOOTS = armorItem("platinum_boots", PLATINUM_ARMOR, ArmorItem.Type.BOOTS, PLATINUM_DURABILITY, false);
    public static final DeferredItem<ArmorItem> TITANIUM_HELMET = armorItem("titanium_helmet", TITANIUM_ARMOR, ArmorItem.Type.HELMET, TITANIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TITANIUM_CHESTPLATE = armorItem("titanium_chestplate", TITANIUM_ARMOR, ArmorItem.Type.CHESTPLATE, TITANIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TITANIUM_LEGGINGS = armorItem("titanium_leggings", TITANIUM_ARMOR, ArmorItem.Type.LEGGINGS, TITANIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TITANIUM_BOOTS = armorItem("titanium_boots", TITANIUM_ARMOR, ArmorItem.Type.BOOTS, TITANIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> COBALT_HELMET = armorItem("cobalt_helmet", COBALT_ARMOR, ArmorItem.Type.HELMET, COBALT_DURABILITY, true);
    public static final DeferredItem<ArmorItem> COBALT_CHESTPLATE = armorItem("cobalt_chestplate", COBALT_ARMOR, ArmorItem.Type.CHESTPLATE, COBALT_DURABILITY, true);
    public static final DeferredItem<ArmorItem> COBALT_LEGGINGS = armorItem("cobalt_leggings", COBALT_ARMOR, ArmorItem.Type.LEGGINGS, COBALT_DURABILITY, true);
    public static final DeferredItem<ArmorItem> COBALT_BOOTS = armorItem("cobalt_boots", COBALT_ARMOR, ArmorItem.Type.BOOTS, COBALT_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TUNGSTEN_HELMET = armorItem("tungsten_helmet", TUNGSTEN_ARMOR, ArmorItem.Type.HELMET, TUNGSTEN_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TUNGSTEN_CHESTPLATE = armorItem("tungsten_chestplate", TUNGSTEN_ARMOR, ArmorItem.Type.CHESTPLATE, TUNGSTEN_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TUNGSTEN_LEGGINGS = armorItem("tungsten_leggings", TUNGSTEN_ARMOR, ArmorItem.Type.LEGGINGS, TUNGSTEN_DURABILITY, true);
    public static final DeferredItem<ArmorItem> TUNGSTEN_BOOTS = armorItem("tungsten_boots", TUNGSTEN_ARMOR, ArmorItem.Type.BOOTS, TUNGSTEN_DURABILITY, true);
    public static final DeferredItem<ArmorItem> CALIFORNIUM_HELMET = armorItem("californium_helmet", CALIFORNIUM_ARMOR, ArmorItem.Type.HELMET, CALIFORNIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> CALIFORNIUM_CHESTPLATE = armorItem("californium_chestplate", CALIFORNIUM_ARMOR, ArmorItem.Type.CHESTPLATE, CALIFORNIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> CALIFORNIUM_LEGGINGS = armorItem("californium_leggings", CALIFORNIUM_ARMOR, ArmorItem.Type.LEGGINGS, CALIFORNIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> CALIFORNIUM_BOOTS = armorItem("californium_boots", CALIFORNIUM_ARMOR, ArmorItem.Type.BOOTS, CALIFORNIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ULTRACARBON_HELMET = armorItem("ultracarbon_helmet", ULTRACARBON_ARMOR, ArmorItem.Type.HELMET, ULTRACARBON_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ULTRACARBON_CHESTPLATE = armorItem("ultracarbon_chestplate", ULTRACARBON_ARMOR, ArmorItem.Type.CHESTPLATE, ULTRACARBON_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ULTRACARBON_LEGGINGS = armorItem("ultracarbon_leggings", ULTRACARBON_ARMOR, ArmorItem.Type.LEGGINGS, ULTRACARBON_DURABILITY, true);
    public static final DeferredItem<ArmorItem> ULTRACARBON_BOOTS = armorItem("ultracarbon_boots", ULTRACARBON_ARMOR, ArmorItem.Type.BOOTS, ULTRACARBON_DURABILITY, true);
    public static final DeferredItem<ArmorItem> NIOBIUM_HELMET = armorItem("niobium_helmet", NIOBIUM_ARMOR, ArmorItem.Type.HELMET, NIOBIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> NIOBIUM_CHESTPLATE = armorItem("niobium_chestplate", NIOBIUM_ARMOR, ArmorItem.Type.CHESTPLATE, NIOBIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> NIOBIUM_LEGGINGS = armorItem("niobium_leggings", NIOBIUM_ARMOR, ArmorItem.Type.LEGGINGS, NIOBIUM_DURABILITY, true);
    public static final DeferredItem<ArmorItem> NIOBIUM_BOOTS = armorItem("niobium_boots", NIOBIUM_ARMOR, ArmorItem.Type.BOOTS, NIOBIUM_DURABILITY, true);
    private static DeferredItem<ArmorItem> armorItem(String name, Holder<ArmorMaterial> material, ArmorItem.Type type, int durability, boolean fire) {
        return ITEMS.register(name, () -> {
            Item.Properties properties = new Item.Properties().durability(type.getDurability(durability));
            return new ArmorItem(material, type, fire ? properties.fireResistant().rarity(Rarity.RARE) : properties.rarity(Rarity.UNCOMMON));
        });
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("materials", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ucdm.materials"))
            .withTabsBefore(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "tech"))
            .icon(() -> MEGANIUM_PICKAXE.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // Laid out on the tab's nine columns: one row of gear per metal, from meganium to ultracarbon (sword,
                // shovel, pickaxe, axe, hoe, then the armour); then the storage blocks, and right under each block its
                // ingot or gem; then the ores, the raw metals and parts, and last the crusher's dusts.
                for (var item : List.of(
                        MEGANIUM_SWORD, MEGANIUM_SHOVEL, MEGANIUM_PICKAXE, MEGANIUM_AXE, MEGANIUM_HOE,
                        MEGANIUM_HELMET, MEGANIUM_CHESTPLATE, MEGANIUM_LEGGINGS, MEGANIUM_BOOTS,
                        ADAMANTITE_SWORD, ADAMANTITE_SHOVEL, ADAMANTITE_PICKAXE, ADAMANTITE_AXE, ADAMANTITE_HOE,
                        ADAMANTITE_HELMET, ADAMANTITE_CHESTPLATE, ADAMANTITE_LEGGINGS, ADAMANTITE_BOOTS,
                        PLATINUM_SWORD, PLATINUM_SHOVEL, PLATINUM_PICKAXE, PLATINUM_AXE, PLATINUM_HOE,
                        PLATINUM_HELMET, PLATINUM_CHESTPLATE, PLATINUM_LEGGINGS, PLATINUM_BOOTS,
                        COBALT_SWORD, COBALT_SHOVEL, COBALT_PICKAXE, COBALT_AXE, COBALT_HOE,
                        COBALT_HELMET, COBALT_CHESTPLATE, COBALT_LEGGINGS, COBALT_BOOTS,
                        TITANIUM_SWORD, TITANIUM_SHOVEL, TITANIUM_PICKAXE, TITANIUM_AXE, TITANIUM_HOE,
                        TITANIUM_HELMET, TITANIUM_CHESTPLATE, TITANIUM_LEGGINGS, TITANIUM_BOOTS,
                        TUNGSTEN_SWORD, TUNGSTEN_SHOVEL, TUNGSTEN_PICKAXE, TUNGSTEN_AXE, TUNGSTEN_HOE,
                        TUNGSTEN_HELMET, TUNGSTEN_CHESTPLATE, TUNGSTEN_LEGGINGS, TUNGSTEN_BOOTS,
                        CALIFORNIUM_SWORD, CALIFORNIUM_SHOVEL, CALIFORNIUM_PICKAXE, CALIFORNIUM_AXE, CALIFORNIUM_HOE,
                        CALIFORNIUM_HELMET, CALIFORNIUM_CHESTPLATE, CALIFORNIUM_LEGGINGS, CALIFORNIUM_BOOTS,
                        ULTRACARBON_SWORD, ULTRACARBON_SHOVEL, ULTRACARBON_PICKAXE, ULTRACARBON_AXE, ULTRACARBON_HOE,
                        ULTRACARBON_HELMET, ULTRACARBON_CHESTPLATE, ULTRACARBON_LEGGINGS, ULTRACARBON_BOOTS,
                        NIOBIUM_SWORD, NIOBIUM_SHOVEL, NIOBIUM_PICKAXE, NIOBIUM_AXE, NIOBIUM_HOE,
                        NIOBIUM_HELMET, NIOBIUM_CHESTPLATE, NIOBIUM_LEGGINGS, NIOBIUM_BOOTS,
                        MEGANIUM_BLOCK_ITEM, ADAMANTITE_BLOCK_ITEM, PLATINUM_BLOCK_ITEM, COBALT_BLOCK_ITEM, TITANIUM_BLOCK_ITEM,
                        TUNGSTEN_BLOCK_ITEM, URANIUM_BLOCK_ITEM, CALIFORNIUM_BLOCK_ITEM, ULTRACARBON_BLOCK_ITEM,
                        MEGANIUM, ADAMANTITE_INGOT, PLATINUM_INGOT, COBALT_INGOT, TITANIUM_INGOT,
                        TUNGSTEN_INGOT, URANIUM_INGOT, CALIFORNIUM_INGOT, ULTRACARBON_INGOT,
                        NIOBIUM_BLOCK_ITEM, NIOBIUM_INGOT,
                        MEGANIUM_ORE_ITEM, DEEPSLATE_MEGANIUM_ORE_ITEM, ADAMANTITE_ORE_ITEM, PLATINUM_ORE_ITEM, COBALT_ORE_ITEM,
                        TITANIUM_ORE_ITEM, URANIUM_ORE_ITEM, DEEPSLATE_URANIUM_ORE_ITEM, LIGHTNING_SHARD,
                        RAW_ADAMANTITE, RAW_PLATINUM, RAW_COBALT, RAW_TITANIUM, RAW_URANIUM,
                        LIGHTNING_INGOT, CARBON_DUST, CARBON_INGOT, CARBON_FIBER_ROD)) output.accept(item.get());
                NUGGET_ITEMS.forEach(nugget -> output.accept(nugget.get()));
                DUST_ITEMS.forEach(dust -> output.accept(dust.get()));
            }).build());

    private Materials() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ARMOR_MATERIALS.register(bus); TABS.register(bus); RECIPE_SERIALIZERS.register(bus);
    }
}
