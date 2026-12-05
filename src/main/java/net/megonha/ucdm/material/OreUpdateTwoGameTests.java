package net.megonha.ucdm.material;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ore Update II: platinum and titanium gear, who mines what, their recipes, dusts and ores in the world. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class OreUpdateTwoGameTests {
    private static double damage(Item item) {
        double[] total = {1};
        new ItemStack(item).getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount();
        });
        return total[0];
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update2_gear")
    public static void platinumAndTitaniumGearHaveTheirNumbers(GameTestHelper helper) {
        double[][] damage = {{20, 18.5, 18, 22, 1}, {30, 27.5, 27, 32, 1}};
        int[] uses = {8000, 12500};
        float[] speed = {40, 80};
        List<List<Item>> tools = List.of(
                List.of(Materials.PLATINUM_SWORD.get(), Materials.PLATINUM_SHOVEL.get(), Materials.PLATINUM_PICKAXE.get(), Materials.PLATINUM_AXE.get(), Materials.PLATINUM_HOE.get()),
                List.of(Materials.TITANIUM_SWORD.get(), Materials.TITANIUM_SHOVEL.get(), Materials.TITANIUM_PICKAXE.get(), Materials.TITANIUM_AXE.get(), Materials.TITANIUM_HOE.get()));
        for (int set = 0; set < 2; set++) {
            for (int i = 0; i < 5; i++) {
                Item item = tools.get(set).get(i);
                helper.assertTrue(Math.abs(damage(item) - damage[set][i]) < 1e-4, item + " deals " + damage[set][i] + ", got " + damage(item));
                helper.assertTrue(new ItemStack(item).getMaxDamage() == uses[set], item + " has " + uses[set] + " uses");
                helper.assertTrue(new ItemStack(item).has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT) == (set == 1),
                        item + (set == 1 ? " survives fire and lava" : " burns, like any platinum (cobalt is the one that does not)"));
            }
            helper.assertTrue(new ItemStack(tools.get(set).get(2)).getDestroySpeed(Blocks.STONE.defaultBlockState()) == speed[set], "Efficiency " + speed[set]);
        }
        int[][] defense = {{9, 15, 13, 9}, {13, 23, 20, 13}};
        float[] toughness = {8, 10}, knockback = {0.2F, 0.25F};
        List<List<Item>> armor = List.of(
                List.of(Materials.PLATINUM_HELMET.get(), Materials.PLATINUM_CHESTPLATE.get(), Materials.PLATINUM_LEGGINGS.get(), Materials.PLATINUM_BOOTS.get()),
                List.of(Materials.TITANIUM_HELMET.get(), Materials.TITANIUM_CHESTPLATE.get(), Materials.TITANIUM_LEGGINGS.get(), Materials.TITANIUM_BOOTS.get()));
        for (int set = 0; set < 2; set++)
            for (int piece = 0; piece < 4; piece++) {
                ArmorItem item = (ArmorItem) armor.get(set).get(piece);
                helper.assertTrue(item.getDefense() == defense[set][piece], item + " gives " + defense[set][piece] + " armor, got " + item.getDefense());
                helper.assertTrue(item.getToughness() == toughness[set], item + " toughness " + toughness[set]);
                helper.assertTrue(item.getMaterial().value().knockbackResistance() == knockback[set], item + " knockback resistance " + knockback[set]);
            }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update2_mining")
    public static void whoMinesPlatinumAndTitanium(GameTestHelper helper) {
        BlockState platinum = Materials.PLATINUM_ORE.get().defaultBlockState(), titanium = Materials.TITANIUM_ORE.get().defaultBlockState();
        for (Item weak : List.of(Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE, Materials.MEGANIUM_PICKAXE.get()))
            helper.assertTrue(!new ItemStack(weak).isCorrectToolForDrops(platinum) && !new ItemStack(weak).isCorrectToolForDrops(titanium), weak + " mines neither");
        ItemStack adamantite = new ItemStack(Materials.ADAMANTITE_PICKAXE.get()), platinumPick = new ItemStack(Materials.PLATINUM_PICKAXE.get()),
                titaniumPick = new ItemStack(Materials.TITANIUM_PICKAXE.get());
        helper.assertTrue(adamantite.isCorrectToolForDrops(platinum) && !adamantite.isCorrectToolForDrops(titanium), "Adamantite mines platinum, not titanium");
        helper.assertTrue(platinumPick.isCorrectToolForDrops(platinum) && platinumPick.isCorrectToolForDrops(titanium), "Platinum mines both");
        helper.assertTrue(titaniumPick.isCorrectToolForDrops(platinum) && titaniumPick.isCorrectToolForDrops(titanium), "Titanium mines both");
        helper.assertTrue(adamantite.isCorrectToolForDrops(Materials.ADAMANTITE_ORE.get().defaultBlockState()) && adamantite.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()),
                "Adamantite still mines everything else");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update2_recipes")
    public static void recipesDustsAndOres(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        record Metal(Item raw, Item ingot, Item ore, Item pickaxe) { }
        for (Metal metal : List.of(new Metal(Materials.RAW_PLATINUM.get(), Materials.PLATINUM_INGOT.get(), Materials.PLATINUM_ORE_ITEM.get(), Materials.PLATINUM_PICKAXE.get()),
                new Metal(Materials.RAW_TITANIUM.get(), Materials.TITANIUM_INGOT.get(), Materials.TITANIUM_ORE_ITEM.get(), Materials.TITANIUM_PICKAXE.get()))) {
            helper.assertTrue(recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(metal.raw())), level)
                    .map(r -> r.value().getResultItem(level.registryAccess()).is(metal.ingot())).orElse(false), metal.raw() + " smelts into " + metal.ingot());
            // The pickaxe: three ingots over two carbon fibre rods, made at the crafting table.
            ItemStack i = new ItemStack(metal.ingot()), rod = new ItemStack(Materials.CARBON_FIBER_ROD.get());
            var grid = CraftingInput.of(3, 3, List.of(i, i, i, ItemStack.EMPTY, rod, ItemStack.EMPTY, ItemStack.EMPTY, rod, ItemStack.EMPTY));
            helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.value().assemble(grid, level.registryAccess()).is(metal.pickaxe())).orElse(false),
                    metal.pickaxe() + " is crafted with carbon fibre rods");
            ItemStack dust = Crushing.result(new ItemStack(metal.raw()));
            helper.assertTrue(dust.getCount() == Crushing.RAW_DUSTS && recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(dust), level).isPresent(),
                    metal.raw() + " crushes into dust that smelts back");
            helper.assertTrue(Crushing.result(new ItemStack(metal.ore())).getCount() == Crushing.METAL_ORE_DUSTS, metal.ore() + " crushes like a metal ore");
        }
        var placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String name : List.of("ore_platinum", "ore_titanium"))
            helper.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name)), name + " is registered");
        helper.succeed();
    }
}
