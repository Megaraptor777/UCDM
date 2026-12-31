package net.megonha.ucdm;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.tech.BatteryBlockEntity;
import net.megonha.ucdm.tech.TechContent;
import net.megonha.ucdm.tech.TerminalItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The creative tabs, laid out like the old UCDM mods: Blocks, Items, Tools, Armor and Weapons, Mobs, Bosses, Food and
 * Technology. Each list is written in rows of nine, the width of the creative grid, so what lines up here lines up in
 * game: the metals always come in the same column order (meganium, adamantite, platinum, cobalt, titanium, tungsten,
 * californium, ultracarbon, niobium), creatures from the gentlest to the deadliest, bosses from the weakest to the
 * strongest. Items are named by id; a wrong id fails loudly (and CreativeTabsGameTests checks every one).
 */
public final class UCDMTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UCDM.MODID);

    /** The metals in the order of the columns. */
    public static final List<String> METALS = List.of("meganium", "adamantite", "platinum", "cobalt", "titanium", "tungsten", "californium", "ultracarbon", "niobium");

    /** Bosses from the weakest to the strongest (base health, then damage): what summons each one and what it leaves behind. */
    public record Boss(String egg, List<String> items) { }
    public static final List<Boss> BOSSES = List.of(
            boss("megahorn"),
            boss("amalgam"),
            boss("rocket_tyrant", "sealed_rock", "seal_fragment"),
            boss("kakareko", "nightmare_catcher", "kakareko_plush", "kakareko_totem"),
            boss("penasyd", "penasyd_totem"),
            boss("scathrax", "ritual_dagger", "scathrax_totem"),
            boss("dryoskel", "dryoskel_totem"),
            boss("vankyu", "cold_magma", "cold_fire_totem"),
            boss("zasworder", "rusted_sword", "rust", "rust_gem"),
            boss("mothok", "mothok_heart"),
            boss("lushfiend", "dormant_bloom", "lushfiend_flower"),
            boss("king_lurker", "usurper_crown", "king_lurker_crown"),
            boss("xalthurion", "forbidden_book", "xalthurion_horn"),
            boss("lord_golem", "ideal_core"),
            boss("saurophaganax", "scorching_heart"),
            boss("nexus_drake", "supercomputer", "vortex_computer", "vortex_server_rack", "nexus_processor"),
            boss("made_in_sauron", "maximus_computer", "made_in_sauron_eye", "made_in_sauron_scale", "sauron_ingot"),
            boss("sageki_kyiozaki"),
            boss("aerocolossus", "storm_kite", "steel_feather"),
            boss("gaia", "gaia_gem"),
            boss("pyrotitan", "chaotic_orb"),
            boss("electronite", "electronite_cpu"),
            boss("monochromatic", "colorless_statue", "chromatic_spike"));
    private static Boss boss(String name, String... items) { return new Boss(name + "_spawn_egg", List.of(items)); }

    /** Items that belong to two tabs on purpose: a block or processor that is also a boss's summon or trophy. */
    public static final Set<String> IN_TWO_TABS = Set.of("kakareko_plush", "cold_magma", "nexus_processor", "electronite_cpu");
    /** Items no tab lists: photographs only exist once a camera takes them. */
    public static final Set<String> OUTSIDE_TABS = Set.of("photograph");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BLOCKS_TAB = tab("blocks", null, "meganium_block", (parameters, out) -> {
        add(out, metals("%s_block"));
        add(out, "meganium_ore", "deepslate_meganium_ore", "adamantite_ore", "platinum_ore", "cobalt_ore", "titanium_ore", "uranium_ore", "deepslate_uranium_ore", "uranium_block");
        add(out, "banana_sapling", "banana_leaves", "banana_stem", "banana_wood", "stripped_banana_stem", "stripped_banana_wood", "banana_planks", "banana_stairs", "banana_slab");
        add(out, "banana_fence", "banana_fence_gate", "banana_door", "banana_trapdoor", "banana_pressure_plate", "banana_button", "banana_sign", "banana_hanging_sign", "banana_boat", "banana_chest_boat", "mothok_sand");
        add(out, "mothok_stone", "mothok_stone_slab", "mothok_stone_stairs", "mothok_stone_wall", "mothok_bricks", "mothok_brick_slab", "mothok_brick_stairs", "mothok_brick_wall", "chiseled_mothok_bricks");
        add(out, "cold_magma", "rusted_metal_block", "black_fire_rune_purple", "black_fire_rune_white", "cryo_glass", "kakareko_plush", "gingerbread_block", "icing_block", "candy_cane_block");
        add(out, "frozen_web", "ember_web", "green_crystal_block", "green_crystal_cluster", "green_crystal_shard", "fossil_armor", "grape_vine", "strawberry_block", "electric_coil");
        add(out, "venom_bucket", "neon_bucket", "rusted_neon_bucket", "molten_glass_bucket", "pepper_sauce_bucket", "wine_bucket");
        add(out, "boongalong_egg", "megaloraptor_egg", "ultravenator_egg", "sauronyx_egg", "rusted_egg", "arkarnis_egg", "arvoris_egg", "giga_lurker_egg", "grim_lurker_egg", "jumpy_lurker_egg", "flighter_egg", "ice_lurker_egg", "fire_lurker_egg");
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ITEMS_TAB = tab("items", "blocks", "meganium", (parameters, out) -> {
        // Ingots (and the meganium gem), then each nugget right under its ingot, then each raw metal under its nugget.
        add(out, "meganium", "adamantite_ingot", "platinum_ingot", "cobalt_ingot", "titanium_ingot", "tungsten_ingot", "californium_ingot", "ultracarbon_ingot", "niobium_ingot");
        add(out, "uranium_ingot", "adamantite_nugget", "platinum_nugget", "cobalt_nugget", "titanium_nugget", "tungsten_nugget", "californium_nugget", "ultracarbon_nugget", "niobium_nugget");
        add(out, "raw_uranium", "raw_adamantite", "raw_platinum", "raw_cobalt", "raw_titanium", "lightning_shard", "lightning_ingot", "carbon_ingot", "carbon_fiber_rod");
        // Creature drops, from the gentlest creature to the deadliest, then the crusher's dusts.
        add(out, "fertilizer", "gigahorn_horn", "purple_chitin", "chupacabra_fang", "alpha_fang", "turcrab_carapace", "flighter_wing_fragment", "boongalong_scale", "diamond_fragment", "speedon_plume", "arkarnis_hide", "arkarnis_claw");
        add(out, "lurker_hide", "jumpy_lurker_tendon", "ice_dust", "snakarrot_greens", "frozen_scale", "stonestake_horn_shard", "bogaras_scale", "bogaras_membrane", "anker_club_fragment", "stegas_plate_fragment", "kazuo_tendon", "sail_spine", "purple_yeast", "sauronyx_scale");
        add(out, "sauronyx_tooth", "giga_lurker_horn", "venom_gland", "shogalla_scale", "fire_gland", "propulsion_gland", "ulliemurus_scale", "upscale", "iron_dust", "copper_dust", "gold_dust", "lapis_dust", "quartz_dust", "emerald_dust", "diamond_dust");
        add(out, "netherite_scrap_dust", "meganium_dust", "adamantite_dust", "platinum_dust", "cobalt_dust", "titanium_dust", "uranium_dust", "lightning_dust", "carbon_dust");
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TOOLS_TAB = tab("tools", "items", "meganium_pickaxe", (parameters, out) -> {
        // One row per tool, one column per metal.
        for (String tool : List.of("pickaxe", "axe", "shovel", "hoe")) add(out, metals("%s_" + tool));
        add(out, "pancake_axe", "grappling_hook", "reinforced_grappling_hook", "jungle_king_bracelet", "storm_bottle", "alpha_whistle", "giga_lurker_trumpet", "violet_rocket");
        add(out, "copper_cage_trap", "iron_cage_trap", "gold_cage_trap", "diamond_cage_trap", "titanium_cage_trap", "stegas_stakes");
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> COMBAT_TAB = tab("combat", "tools", "meganium_sword", (parameters, out) -> {
        // Swords and armour, one row per piece and one column per metal; then the creature weapons, with each metal bow
        // under its metal's column; then Made In Sauron's armour and the Extinction Blade.
        for (String piece : List.of("sword", "helmet", "chestplate", "leggings", "boots")) add(out, metals("%s_" + piece));
        add(out, "chupacabra_dagger", "arkarnis_saber", "anker_mace", "sauronyx_saber", "titanium_bow", "tungsten_bow", "californium_bow", "ultracarbon_bow", "niobium_bow");
        add(out, "sauron_helmet", "sauron_chestplate", "sauron_leggings", "sauron_boots", "bogaras_flippers", "lurker_boots", "flighter_wings", "ice_bomb", "venom_flask");
        out.accept(net.megonha.ucdm.item.ExtinctionBladeItem.enchantedStack(parameters.holders()));
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOBS_TAB = tab("mobs", "combat", "chupacabra_spawn_egg", (parameters, out) -> {
        // The field guide, then every creature's egg in the alphabetical order of the creatures' names.
        add(out, "field_guide");
        mobEggs().forEach(egg -> out.accept(egg));
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BOSSES_TAB = tab("bosses", "mobs", "made_in_sauron_eye", (parameters, out) -> {
        // The guide, each boss's summons and trophies, then the eggs: both in the same order, weakest first.
        add(out, "boss_guide");
        for (Boss boss : BOSSES) add(out, boss.items().toArray(String[]::new));
        for (Boss boss : BOSSES) add(out, boss.egg());
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FOOD_TAB = tab("food", "bosses", "pancake", (parameters, out) -> {
        // The crops and fruits (in the order of the creatures that drop them) and the drinks; then one row per kind of
        // potion: paralysis, thermojurassic venom and levitation, each as a potion, a splash potion and a lingering one.
        add(out, "cabbage", "pineapple", "pepper", "strawberry", "banana", "orange", "chewing_gum", "pancake", "ulliemurus_meat", "cooked_ulliemurus_meat", "stegas_meat", "cooked_stegas_meat", "shogalla_steak", "turcrab_meat", "cooked_turcrab_meat", "stuffed_turcrab", "greens_broth", "orange_juice", "banana_shake", "aged_wine", "chemical_u");
        potions(out, UCDM.PARALYSIS_POTION, UCDM.LONG_PARALYSIS_POTION, UCDM.TOXIC_PARALYSIS_POTION);
        potions(out, MonsterUpdate8.VENOM_POTION, MonsterUpdate8.LONG_VENOM_POTION, MonsterUpdate8.STRONG_VENOM_POTION);
        potions(out, MonsterUpdate3.LEVITATION_POTION, MonsterUpdate3.LONG_LEVITATION_POTION);
    });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TECH_TAB = tab("tech", "food", "ucdm_terminal", (parameters, out) -> {
        // Power (generators from the weakest, the battery empty and full, cables, wrench); the machines; then computing.
        add(out, "combustion_generator", "geothermal_generator", "fusion_generator", "nuclear_generator", "battery");
        ItemStack full = TechContent.BATTERY_ITEM.get().getDefaultInstance(); full.set(TechContent.ENERGY.get(), BatteryBlockEntity.CAPACITY); out.accept(full);
        add(out, "energy_cable", "item_cable", "wrench");
        add(out, "crusher", "tungsten_compressor", "nuclear_combiner", "carbon_transformer_blueprint", "carbon_transformer", "megalomania_reactor", "nuclear_waste", "ucdm_computer", "wifi_router");
        add(out, "basic_processor", "advanced_processor", "elite_processor", "nexus_processor", "electronite_cpu", "map_tracker", "camera", "ucdm_terminal");
        ItemStack charged = TechContent.TERMINAL.get().getDefaultInstance(); charged.set(TechContent.ENERGY.get(), TerminalItem.CAPACITY); out.accept(charged);
    });

    /** The tabs in the order they appear. */
    public static final List<DeferredHolder<CreativeModeTab, CreativeModeTab>> ALL = List.of(BLOCKS_TAB, ITEMS_TAB, TOOLS_TAB, COMBAT_TAB, MOBS_TAB, BOSSES_TAB, FOOD_TAB, TECH_TAB);

    private UCDMTabs() { }

    public static void register(IEventBus bus) { TABS.register(bus); }

    private static DeferredHolder<CreativeModeTab, CreativeModeTab> tab(String name, String after, String icon, CreativeModeTab.DisplayItemsGenerator items) {
        return TABS.register(name, () -> {
            var builder = CreativeModeTab.builder().title(Component.translatable("itemGroup.ucdm." + name))
                    .icon(() -> item(icon).getDefaultInstance()).displayItems(items);
            if (after != null) builder.withTabsBefore(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, after));
            return builder.build();
        });
    }

    /** The mod's item with this id; a typo is an error, not an empty slot. */
    public static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, id))
                .orElseThrow(() -> new IllegalStateException("UCDM has no item " + id + " for its creative tabs"));
    }
    private static void add(CreativeModeTab.Output out, String... ids) {
        for (String id : ids) out.accept(item(id));
    }
    private static String[] metals(String pattern) {
        return METALS.stream().map(metal -> pattern.formatted(metal)).toArray(String[]::new);
    }
    @SafeVarargs
    private static void potions(CreativeModeTab.Output out, Holder<Potion>... potions) {
        for (Holder<Potion> potion : potions)
            for (Item bottle : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)) out.accept(PotionContents.createItemStack(bottle, potion));
    }

    /** Every spawn egg of the mod that is not a boss's, by the creature's name (in the player's language), from A to Z whatever its accents. */
    public static List<Item> mobEggs() {
        Set<Item> bosses = new java.util.HashSet<>();
        for (Boss boss : BOSSES) bosses.add(item(boss.egg()));
        List<DeferredSpawnEggItem> eggs = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM)
            if (item instanceof DeferredSpawnEggItem egg && !bosses.contains(item) && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(UCDM.MODID))
                eggs.add(egg);
        return eggs.stream().sorted(java.util.Comparator.comparing(egg -> java.text.Normalizer.normalize(creature(egg), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT))).<Item>map(egg -> egg).toList();
    }
    /** The name of the creature that comes out of this egg. */
    public static String creature(DeferredSpawnEggItem egg) { return egg.getType(egg.getDefaultInstance()).getDescription().getString(); }
}
