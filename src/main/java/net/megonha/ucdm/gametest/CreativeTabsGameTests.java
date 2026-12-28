package net.megonha.ucdm.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.UCDMTabs;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The creative tabs (UCDMTabs): in the old mods' order, with every item somewhere and the grid lined up. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class CreativeTabsGameTests {
    private static final List<String> ORDER = List.of("blocks", "items", "tools", "combat", "mobs", "bosses", "food", "tech");

    private static List<ItemStack> contents(GameTestHelper helper, CreativeModeTab tab) {
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), true, helper.getLevel().registryAccess()));
        return List.copyOf(tab.getDisplayItems());
    }
    private static List<String> ids(GameTestHelper helper, String tab) {
        CreativeModeTab creative = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, tab));
        helper.assertTrue(creative != null, "The tab " + tab + " exists");
        return contents(helper, creative).stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()).toList();
    }
    private static int at(GameTestHelper helper, List<String> tab, String id) {
        int index = tab.indexOf(id);
        helper.assertTrue(index >= 0, id + " is in its tab");
        return index;
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theTabsComeInTheOldModsOrder(GameTestHelper helper) {
        List<String> ours = CreativeModeTabRegistry.getSortedCreativeModeTabs().stream()
                .map(tab -> BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab))
                .filter(id -> id != null && id.getNamespace().equals(UCDM.MODID)).map(ResourceLocation::getPath).toList();
        helper.assertTrue(ours.equals(ORDER), "The UCDM tabs are Blocks, Items, Tools, Armor and Weapons, Mobs, Bosses, Food, Technology, got " + ours);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everyItemIsInATab(GameTestHelper helper) {
        Map<String, List<String>> where = new HashMap<>();
        for (String tab : ORDER) for (String id : new java.util.LinkedHashSet<>(ids(helper, tab))) where.computeIfAbsent(id, key -> new ArrayList<>()).add(tab);
        List<String> missing = new ArrayList<>(), twice = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(UCDM.MODID)) continue;
            List<String> tabs = where.getOrDefault(id.getPath(), List.of());
            if (tabs.isEmpty() && !UCDMTabs.OUTSIDE_TABS.contains(id.getPath())) missing.add(id.getPath());
            if (tabs.size() > 1 && !UCDMTabs.IN_TWO_TABS.contains(id.getPath())) twice.add(id.getPath() + tabs);
        }
        helper.assertTrue(missing.isEmpty(), "Every item is in a tab, missing " + missing);
        helper.assertTrue(twice.isEmpty(), "Only the expected items are in two tabs, also " + twice);
        for (String id : UCDMTabs.IN_TWO_TABS) helper.assertTrue(where.getOrDefault(id, List.of()).size() == 2, id + " is in two tabs");
        helper.assertTrue(!where.containsKey("photograph"), "Photographs only come from the camera");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eachMetalKeepsItsColumn(GameTestHelper helper) {
        List<String> blocks = ids(helper, "blocks"), items = ids(helper, "items"), tools = ids(helper, "tools"), combat = ids(helper, "combat");
        for (int column = 0; column < 9; column++) {
            String metal = UCDMTabs.METALS.get(column);
            helper.assertTrue(at(helper, blocks, metal + "_block") == column, metal + " block in its column");
            String ingot = metal.equals("meganium") ? "meganium" : metal + "_ingot";
            helper.assertTrue(at(helper, items, ingot) == column, metal + " ingot in its column");
            if (!metal.equals("meganium")) helper.assertTrue(at(helper, items, metal + "_nugget") == 9 + column, metal + " nugget under its ingot");
            List<String> toolRows = List.of("pickaxe", "axe", "shovel", "hoe"), combatRows = List.of("sword", "helmet", "chestplate", "leggings", "boots");
            for (int row = 0; row < toolRows.size(); row++)
                helper.assertTrue(at(helper, tools, metal + "_" + toolRows.get(row)) == row * 9 + column, metal + " " + toolRows.get(row) + " in its row and column");
            for (int row = 0; row < combatRows.size(); row++)
                helper.assertTrue(at(helper, combat, metal + "_" + combatRows.get(row)) == row * 9 + column, metal + " " + combatRows.get(row) + " in its row and column");
            if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, metal + "_bow")))
                helper.assertTrue(at(helper, combat, metal + "_bow") % 9 == column, metal + " bow under its metal's column");
        }
        for (String raw : List.of("adamantite", "platinum", "cobalt", "titanium", "uranium"))
            helper.assertTrue(at(helper, items, "raw_" + raw) == at(helper, items, raw + "_" + (raw.equals("uranium") ? "ingot" : "nugget")) + 9, "raw " + raw + " under its nugget");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eggsAreSplitBetweenMobsAndBosses(GameTestHelper helper) {
        List<String> mobs = ids(helper, "mobs"), bosses = ids(helper, "bosses");
        List<String> bossEggs = UCDMTabs.BOSSES.stream().map(UCDMTabs.Boss::egg).toList();
        helper.assertTrue(mobs.get(0).equals("field_guide") && bosses.get(0).equals("boss_guide"), "Each tab opens with its guide");
        helper.assertTrue(bosses.subList(bosses.size() - bossEggs.size(), bosses.size()).equals(bossEggs), "The boss eggs close the Bosses tab, weakest first");
        List<String> names = UCDMTabs.mobEggs().stream().map(egg -> UCDMTabs.creature((DeferredSpawnEggItem) egg)).toList();
        helper.assertTrue(mobs.size() == names.size() + 1 && names.equals(names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList()), "The mobs' eggs come in alphabetical order: " + names);
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof DeferredSpawnEggItem)) continue;
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(UCDM.MODID)) continue;
            helper.assertTrue(mobs.contains(id) != bossEggs.contains(id), id + " is either a mob's or a boss's egg");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void potionsGoToFoodAndTheirArrowsStayInCombat(GameTestHelper helper) {
        CreativeModeTab food = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "food"));
        List<ItemStack> drinks = contents(helper, food);
        for (var potion : List.of(UCDM.PARALYSIS_POTION, MonsterUpdate8.VENOM_POTION, MonsterUpdate3.LEVITATION_POTION))
            helper.assertTrue(drinks.stream().anyMatch(stack -> stack.is(Items.SPLASH_POTION) && stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion)),
                    potion.getKey().location() + " is in the Food tab");
        // The tipped arrows left the UCDM tabs: Minecraft's own Combat tab lists them for every potion.
        CreativeModeTab combat = BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.withDefaultNamespace("combat")));
        List<ItemStack> vanilla = contents(helper, combat);
        for (var potion : List.of(MonsterUpdate8.VENOM_POTION, MonsterUpdate3.LEVITATION_POTION))
            helper.assertTrue(vanilla.stream().anyMatch(stack -> stack.is(Items.TIPPED_ARROW) && stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion)),
                    "Minecraft's Combat tab has the " + potion.getKey().location() + " arrow");
        helper.succeed();
    }
}
