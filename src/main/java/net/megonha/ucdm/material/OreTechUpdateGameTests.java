package net.megonha.ucdm.material;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.tech.TechContent;
import net.megonha.ucdm.tech.PressBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ore &amp; Tech Update: cobalt, tungsten, the tungsten compressor and the titanium patch. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class OreTechUpdateGameTests {
    private static double damage(Item item) {
        double[] total = {1};
        new ItemStack(item).getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount();
        });
        return total[0];
    }
    private static List<Item> tools(String metal) {
        List<Item> list = new ArrayList<>();
        for (String piece : List.of("sword", "shovel", "pickaxe", "axe", "hoe"))
            list.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, metal + "_" + piece)));
        return list;
    }
    private static List<Item> armor(String metal) {
        List<Item> list = new ArrayList<>();
        for (String piece : List.of("helmet", "chestplate", "leggings", "boots"))
            list.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, metal + "_" + piece)));
        return list;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update3_gear")
    public static void cobaltAndTungstenGearHaveTheirNumbers(GameTestHelper helper) {
        double[][] damage = {{20, 18.5, 18, 22, 1}, {40, 38.5, 38, 42, 1}};
        int[][] defense = {{6, 11, 9, 6}, {8, 15, 12, 8}};
        int[] uses = {8000, 20000};
        float[] speed = {40, 180}, toughness = {5, 7.5F}, knockback = {0.12F, 0.16F};
        String[] metals = {"cobalt", "tungsten"};
        for (int set = 0; set < 2; set++) {
            List<Item> tools = tools(metals[set]), armor = armor(metals[set]);
            for (int i = 0; i < 5; i++) {
                Item item = tools.get(i);
                helper.assertTrue(Math.abs(damage(item) - damage[set][i]) < 1e-4, item + " deals " + damage[set][i] + ", got " + damage(item));
                helper.assertTrue(new ItemStack(item).getMaxDamage() == uses[set] && new ItemStack(item).has(DataComponents.FIRE_RESISTANT), item + ": " + uses[set] + " uses, fireproof");
            }
            helper.assertTrue(new ItemStack(tools.get(2)).getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()) == speed[set], metals[set] + " efficiency " + speed[set]);
            for (int piece = 0; piece < 4; piece++) {
                ArmorItem item = (ArmorItem) armor.get(piece);
                helper.assertTrue(item.getDefense() == defense[set][piece] && item.getToughness() == toughness[set]
                        && item.getMaterial().value().knockbackResistance() == knockback[set] && new ItemStack(item).has(DataComponents.FIRE_RESISTANT), item + " has its numbers");
            }
        }
        // Cobalt's edge over platinum: the same numbers, but it never burns.
        helper.assertTrue(Math.abs(damage(Materials.COBALT_SWORD.get()) - damage(Materials.PLATINUM_SWORD.get())) < 1e-4
                && !new ItemStack(Materials.PLATINUM_SWORD.get()).has(DataComponents.FIRE_RESISTANT) && new ItemStack(Materials.COBALT_INGOT.get()).has(DataComponents.FIRE_RESISTANT),
                "Cobalt matches platinum and does not burn");
        // The titanium patch: tools 12500 uses and efficiency 80, armour lasting longer than platinum's.
        helper.assertTrue(new ItemStack(Materials.TITANIUM_PICKAXE.get()).getMaxDamage() == 12500
                && new ItemStack(Materials.TITANIUM_PICKAXE.get()).getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()) == 80, "Titanium tools: 12500 uses, efficiency 80");
        helper.assertTrue(new ItemStack(Materials.TITANIUM_CHESTPLATE.get()).getMaxDamage() > new ItemStack(Materials.PLATINUM_CHESTPLATE.get()).getMaxDamage(), "Titanium armour outlasts platinum's");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update3_mining")
    public static void whoMinesCobalt(GameTestHelper helper) {
        BlockState cobalt = Materials.COBALT_ORE.get().defaultBlockState();
        for (Item weak : List.of(Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE, Materials.MEGANIUM_PICKAXE.get()))
            helper.assertTrue(!new ItemStack(weak).isCorrectToolForDrops(cobalt), weak + " cannot mine cobalt");
        for (Item strong : List.of(Materials.ADAMANTITE_PICKAXE.get(), Materials.PLATINUM_PICKAXE.get(), Materials.TITANIUM_PICKAXE.get(), Materials.COBALT_PICKAXE.get(), Materials.TUNGSTEN_PICKAXE.get()))
            helper.assertTrue(new ItemStack(strong).isCorrectToolForDrops(cobalt), strong + " mines cobalt");
        helper.assertTrue(new ItemStack(Materials.TUNGSTEN_PICKAXE.get()).isCorrectToolForDrops(Materials.TITANIUM_ORE.get().defaultBlockState()), "Tungsten mines everything");
        var placed = helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        helper.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ore_cobalt")), "Cobalt ore is placed in the world");
        ItemStack dust = Crushing.result(new ItemStack(Materials.RAW_COBALT.get()));
        helper.assertTrue(dust.getCount() == Crushing.RAW_DUSTS, "Raw cobalt crushes into dust, got " + dust);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "update3_compressor")
    public static void compressorPressesTheFourMetalsIntoTungsten(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.TUNGSTEN_COMPRESSOR.get());
        PressBlockEntity compressor = helper.getBlockEntity(pos);
        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(pipe != null && pipe.insertItem(0, new ItemStack(Items.IRON_INGOT), true).getCount() == 1
                && pipe.insertItem(0, new ItemStack(Materials.PLATINUM_INGOT.get()), true).getCount() == 1, "Each slot takes only its own metal");
        pipe.insertItem(0, new ItemStack(Materials.TITANIUM_INGOT.get()), false);
        pipe.insertItem(1, new ItemStack(Materials.PLATINUM_INGOT.get()), false);
        pipe.insertItem(2, new ItemStack(Materials.COBALT_INGOT.get()), false);
        helper.runAfterDelay(10, () -> helper.assertTrue(compressor.progress() == 0, "Missing a metal (and power), it does nothing"));
        helper.runAfterDelay(11, () -> {
            pipe.insertItem(3, new ItemStack(Materials.ADAMANTITE_INGOT.get()), false);
            compressor.energy().set(PressBlockEntity.Press.TUNGSTEN.capacity);
        });
        helper.runAfterDelay(12, () -> helper.succeedWhen(() -> {
            ItemStack out = compressor.items().getStackInSlot(PressBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Materials.TUNGSTEN_INGOT.get()) && out.getCount() == 1, "One tungsten ingot, got " + out);
            for (int slot = 0; slot < PressBlockEntity.OUTPUT; slot++)
                helper.assertTrue(compressor.items().getStackInSlot(slot).isEmpty(), "Each metal was used up");
            helper.assertTrue(!pipe.extractItem(PressBlockEntity.OUTPUT, 1, true).isEmpty(), "Pipes take the tungsten out");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update3_upgrade")
    public static void tungstenGearIsCraftedOnTitaniumKeepingItsEnchantments(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack sword = new ItemStack(Materials.TITANIUM_SWORD.get());
        var sharpness = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        sword.enchant(sharpness, 5);
        sword.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Velha"));
        ItemStack ingot = new ItemStack(Materials.TUNGSTEN_INGOT.get());
        var grid = CraftingInput.of(3, 1, List.of(sword, ingot, ingot));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent(), "A titanium sword and two tungsten ingots make a tungsten sword");
        ItemStack result = recipe.get().value().assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(Materials.TUNGSTEN_SWORD.get()) && result.getEnchantmentLevel(sharpness) == 5 && "Velha".equals(result.getHoverName().getString()),
                "The tungsten sword keeps the enchantments and name, got " + result);
        var plain = CraftingInput.of(3, 1, List.of(new ItemStack(Items.IRON_SWORD), ingot, ingot));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, plain, level).isEmpty(), "Only titanium gear can become tungsten");
        helper.succeed();
    }
}
