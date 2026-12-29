package net.megonha.ucdm.material;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.tech.CrusherBlock;
import net.megonha.ucdm.tech.CrusherBlockEntity;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Update I: meganium and adamantite gear, who mines what, the crusher and its dusts. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class UpdateOneGameTests {
    /** The attack damage shown in the tooltip: the hand's 1 plus the tool's modifier. */
    private static double damage(Item item) {
        double[] total = {1};
        new ItemStack(item).getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount();
        });
        return total[0];
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update1_gear")
    public static void meganiumAndAdamantiteGearHaveTheirNumbers(GameTestHelper helper) {
        double[] meganium = {10, 8.5, 8, 12, 1}, adamantite = {15, 13.5, 13, 17, 1};
        List<Item> meganiumTools = List.of(Materials.MEGANIUM_SWORD.get(), Materials.MEGANIUM_SHOVEL.get(), Materials.MEGANIUM_PICKAXE.get(), Materials.MEGANIUM_AXE.get(), Materials.MEGANIUM_HOE.get());
        List<Item> adamantiteTools = List.of(Materials.ADAMANTITE_SWORD.get(), Materials.ADAMANTITE_SHOVEL.get(), Materials.ADAMANTITE_PICKAXE.get(), Materials.ADAMANTITE_AXE.get(), Materials.ADAMANTITE_HOE.get());
        for (int i = 0; i < 5; i++) {
            Item m = meganiumTools.get(i), a = adamantiteTools.get(i);
            helper.assertTrue(Math.abs(damage(m) - meganium[i]) < 1e-4, m + " deals " + meganium[i] + ", got " + damage(m));
            helper.assertTrue(Math.abs(damage(a) - adamantite[i]) < 1e-4, a + " deals " + adamantite[i] + ", got " + damage(a));
            helper.assertTrue(new ItemStack(m).getMaxDamage() == 2500 && new ItemStack(a).getMaxDamage() == 5000, "2500 and 5000 uses");
        }
        helper.assertTrue(new ItemStack(Materials.MEGANIUM_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 15
                && new ItemStack(Materials.ADAMANTITE_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 25, "Efficiency 15 and 25");
        int[][] defense = {{4, 9, 7, 4}, {4, 10, 8, 4}};
        List<List<Item>> armor = List.of(
                List.of(Materials.MEGANIUM_HELMET.get(), Materials.MEGANIUM_CHESTPLATE.get(), Materials.MEGANIUM_LEGGINGS.get(), Materials.MEGANIUM_BOOTS.get()),
                List.of(Materials.ADAMANTITE_HELMET.get(), Materials.ADAMANTITE_CHESTPLATE.get(), Materials.ADAMANTITE_LEGGINGS.get(), Materials.ADAMANTITE_BOOTS.get()));
        for (int set = 0; set < 2; set++)
            for (int piece = 0; piece < 4; piece++) {
                ArmorItem item = (ArmorItem) armor.get(set).get(piece);
                helper.assertTrue(item.getDefense() == defense[set][piece], item + " gives " + defense[set][piece] + " armor, got " + item.getDefense());
                helper.assertTrue(item.getToughness() == (set == 0 ? 3 : 3.5F), item + " toughness");
                helper.assertTrue(item.getMaterial().value().knockbackResistance() == (set == 0 ? 0 : 0.1F), item + " knockback resistance");
            }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update1_mining")
    public static void whoMinesWhat(GameTestHelper helper) {
        BlockState meganium = Materials.MEGANIUM_ORE.get().defaultBlockState(), adamantite = Materials.ADAMANTITE_ORE.get().defaultBlockState();
        helper.assertTrue(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(meganium) && !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(meganium),
                "Meganium ore needs a diamond pickaxe");
        helper.assertTrue(!new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(adamantite), "Diamond cannot mine adamantite");
        helper.assertTrue(new ItemStack(Items.NETHERITE_PICKAXE).isCorrectToolForDrops(adamantite) && new ItemStack(Materials.MEGANIUM_PICKAXE.get()).isCorrectToolForDrops(adamantite),
                "Netherite and meganium pickaxes mine adamantite");
        helper.assertTrue(new ItemStack(Materials.ADAMANTITE_PICKAXE.get()).isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Adamantite mines everything");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update1_crushing")
    public static void crushingRules(GameTestHelper helper) {
        check(helper, Items.RAW_IRON, Materials.DUST_ITEMS.get(0).get(), Crushing.RAW_DUSTS);
        check(helper, Items.IRON_ORE, Materials.DUST_ITEMS.get(0).get(), Crushing.METAL_ORE_DUSTS);
        check(helper, Items.DEEPSLATE_GOLD_ORE, Materials.DUST_ITEMS.get(1).get(), Crushing.METAL_ORE_DUSTS);
        check(helper, Items.DIAMOND_ORE, Materials.DUST_ITEMS.get(3).get(), Crushing.GEM_ORE_DUSTS);
        check(helper, Items.ANCIENT_DEBRIS, Materials.DUST_ITEMS.get(7).get(), Crushing.METAL_ORE_DUSTS);
        check(helper, Materials.RAW_ADAMANTITE.get(), Materials.DUST_ITEMS.get(9).get(), Crushing.RAW_DUSTS);
        check(helper, Materials.MEGANIUM_ORE_ITEM.get(), Materials.DUST_ITEMS.get(8).get(), Crushing.GEM_ORE_DUSTS);
        check(helper, Items.COAL, Materials.CARBON_DUST.get(), 1);
        check(helper, Items.REDSTONE_ORE, Items.REDSTONE, Crushing.GEM_ORE_DUSTS);
        check(helper, Materials.ADAMANTITE_ORE_ITEM.get(), Materials.DUST_ITEMS.get(9).get(), Crushing.METAL_ORE_DUSTS);
        helper.assertTrue(Crushing.result(new ItemStack(Items.STONE)).isEmpty() && Crushing.result(new ItemStack(Items.IRON_INGOT)).isEmpty(), "Only ores go in");
        // Every dust smelts back into its material.
        var recipes = helper.getLevel().getRecipeManager();
        for (var dust : Materials.DUST_ITEMS)
            helper.assertTrue(recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(dust.get())), helper.getLevel()).isPresent(), dust.getId() + " smelts");
        helper.assertTrue(recipes.getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(Materials.RAW_ADAMANTITE.get())), helper.getLevel())
                .map(r -> r.value().getResultItem(helper.getLevel().registryAccess()).is(Materials.ADAMANTITE_INGOT.get())).orElse(false), "Raw adamantite smelts into an ingot");
        helper.succeed();
    }
    private static void check(GameTestHelper helper, Item input, Item dust, int count) {
        ItemStack result = Crushing.result(new ItemStack(input));
        helper.assertTrue(result.is(dust) && result.getCount() == count, input + " should give " + count + " " + dust + ", gave " + result);
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "update1_crusher")
    public static void crusherGrindsRawOreWithEnergy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.CRUSHER.get());
        CrusherBlockEntity crusher = helper.getBlockEntity(pos);
        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(pipe != null && pipe.insertItem(CrusherBlockEntity.INPUT, new ItemStack(Items.STONE), true).getCount() == 1, "Pipes cannot push in what is not an ore");
        pipe.insertItem(CrusherBlockEntity.INPUT, new ItemStack(Items.RAW_COPPER, 2), false);
        helper.runAfterDelay(20, () -> helper.assertTrue(crusher.progress() == 0 && !helper.getBlockState(pos).getValue(CrusherBlock.LIT), "Without energy it does nothing"));
        helper.runAfterDelay(21, () -> crusher.energy().set(CrusherBlockEntity.CAPACITY));
        helper.runAfterDelay(22, () -> helper.succeedWhen(() -> {
            ItemStack out = crusher.items().getStackInSlot(CrusherBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Materials.DUST_ITEMS.get(2).get()) && out.getCount() == 2 * Crushing.RAW_DUSTS, "Two raw copper became four copper dust, got " + out);
            helper.assertTrue(crusher.energy().getEnergyStored() <= CrusherBlockEntity.CAPACITY - 2 * CrusherBlockEntity.TICKS * CrusherBlockEntity.USAGE, "It spent its energy");
            helper.assertTrue(pipe.extractItem(CrusherBlockEntity.INPUT, 1, true).isEmpty() && !pipe.extractItem(CrusherBlockEntity.OUTPUT, 1, true).isEmpty(), "Pipes take out only the dust");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update1_worldgen")
    public static void oresAreAddedToTheOverworld(GameTestHelper helper) {
        var placed = helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String name : List.of("ore_meganium", "ore_meganium_large", "ore_adamantite"))
            helper.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name)), name + " is registered");
        helper.succeed();
    }
}
