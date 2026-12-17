package net.megonha.ucdm.material;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.tech.GeneratorBlockEntity;
import net.megonha.ucdm.tech.PressBlockEntity;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ore Update V: lightning, uranium, californium, the nuclear combiner and the nuclear generator. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class OreUpdateFiveGameTests {
    private static Item item(String name) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name)); }
    private static double damage(Item item) {
        double[] total = {1};
        new ItemStack(item).getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount();
        });
        return total[0];
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update5_lightning")
    public static void lightningShardsCrushAndSmeltIntoIngots(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack dust = Crushing.result(new ItemStack(Materials.LIGHTNING_SHARD.get()));
        helper.assertTrue(dust.is(item("lightning_dust")) && dust.getCount() == Crushing.RAW_DUSTS, "A shard crushes into 2 lightning dust, got " + dust);
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(dust), level)
                .map(r -> r.value().getResultItem(level.registryAccess()).is(Materials.LIGHTNING_INGOT.get())).orElse(false), "Lightning dust smelts into a lightning ingot");
        var file = level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "loot_table/entities/speedon.json"));
        helper.assertTrue(file.isPresent(), "The Speedon has a loot table");
        try (var reader = file.get().openAsReader()) {
            String text = reader.lines().reduce("", String::concat);
            helper.assertTrue(text.contains("ucdm:lightning_shard") && !text.contains("minecraft:redstone"), "Speedons drop lightning shards instead of redstone");
        } catch (java.io.IOException e) { helper.fail("Could not read the Speedon's loot table"); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update5_uranium")
    public static void uraniumIsMinedWithStoneAndHasNoGear(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var ore : List.of(Materials.URANIUM_ORE.get(), Materials.DEEPSLATE_URANIUM_ORE.get())) {
            helper.assertTrue(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(ore.defaultBlockState()) && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(ore.defaultBlockState()),
                    ore + " needs a stone pickaxe or better");
            helper.assertTrue(ore.defaultBlockState().getLightEmission() > 0, ore + " glows");
        }
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(Materials.RAW_URANIUM.get())), level)
                .map(r -> r.value().getResultItem(level.registryAccess()).is(Materials.URANIUM_INGOT.get())).orElse(false), "Raw uranium smelts into an ingot");
        for (String piece : List.of("sword", "pickaxe", "helmet"))
            helper.assertTrue(item("uranium_" + piece) == Items.AIR, "No uranium " + piece);
        var placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        helper.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ore_uranium")), "Uranium ore is placed in the world");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update5_gear")
    public static void californiumGearHasItsNumbersAndIsCraftedOnTungsten(GameTestHelper helper) {
        double[] damage = {50, 48.5, 48, 52, 1};
        String[] tools = {"sword", "shovel", "pickaxe", "axe", "hoe"};
        for (int i = 0; i < 5; i++) {
            Item tool = item("californium_" + tools[i]);
            helper.assertTrue(Math.abs(damage(tool) - damage[i]) < 1e-4 && new ItemStack(tool).getMaxDamage() == 35000 && new ItemStack(tool).has(DataComponents.FIRE_RESISTANT),
                    tool + " deals " + damage[i] + " with 35000 uses, got " + damage(tool));
        }
        helper.assertTrue(new ItemStack(Materials.CALIFORNIUM_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 250, "Efficiency 250");
        int[] defense = {25, 55, 50, 25};
        String[] armor = {"helmet", "chestplate", "leggings", "boots"};
        for (int i = 0; i < 4; i++) {
            ArmorItem piece = (ArmorItem) item("californium_" + armor[i]);
            helper.assertTrue(piece.getDefense() == defense[i] && piece.getToughness() == 25 && piece.getMaterial().value().knockbackResistance() == 0.4F, piece + " has its numbers");
        }
        var level = helper.getLevel();
        var sharpness = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Materials.TUNGSTEN_SWORD.get());
        sword.enchant(sharpness, 4);
        ItemStack ingot = new ItemStack(Materials.CALIFORNIUM_INGOT.get());
        var grid = CraftingInput.of(3, 1, List.of(sword, ingot, ingot));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent(), "A tungsten sword and two californium ingots make a californium sword");
        ItemStack result = recipe.get().value().assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(Materials.CALIFORNIUM_SWORD.get()) && result.getEnchantmentLevel(sharpness) == 4, "It keeps its enchantments, got " + result);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "update5_combiner")
    public static void nuclearCombinerMakesCalifornium(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.NUCLEAR_COMBINER.get());
        PressBlockEntity combiner = helper.getBlockEntity(pos);
        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(pipe != null && pipe.insertItem(1, new ItemStack(Materials.TUNGSTEN_INGOT.get()), true).getCount() == 1, "Each slot takes only its own ingredient");
        List<Item> inputs = List.of(Materials.TUNGSTEN_INGOT.get(), Materials.LIGHTNING_INGOT.get(), Items.GLOWSTONE_DUST, Materials.URANIUM_INGOT.get());
        for (int i = 0; i < 4; i++) pipe.insertItem(i, new ItemStack(inputs.get(i)), false);
        combiner.energy().set(PressBlockEntity.Press.CALIFORNIUM.capacity);
        helper.succeedWhen(() -> {
            ItemStack out = combiner.items().getStackInSlot(PressBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Materials.CALIFORNIUM_INGOT.get()) && out.getCount() == 1, "One californium ingot, got " + out);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "update5_generator")
    public static void nuclearGeneratorBurnsAtomicFuelLikeTheFusionGenerator(GameTestHelper helper) {
        helper.assertTrue(GeneratorBlockEntity.nuclearFuel(new ItemStack(Materials.URANIUM_INGOT.get())) > 0 && GeneratorBlockEntity.nuclearFuel(new ItemStack(Materials.LIGHTNING_INGOT.get())) > 0
                && GeneratorBlockEntity.nuclearFuel(new ItemStack(Materials.CALIFORNIUM_INGOT.get())) > GeneratorBlockEntity.nuclearFuel(new ItemStack(Materials.URANIUM_INGOT.get()))
                && GeneratorBlockEntity.nuclearFuel(new ItemStack(Items.COAL)) == 0, "Uranium, lightning and californium are atomic fuel; coal is not");
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.NUCLEAR_GENERATOR.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);
        helper.assertTrue(generator.items() != null && !generator.items().isItemValid(0, new ItemStack(Items.COAL)), "Coal does not go in");
        generator.items().setStackInSlot(0, new ItemStack(Materials.URANIUM_INGOT.get(), 2));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(generator.rate() == GeneratorBlockEntity.NUCLEAR_RATE && generator.items().getStackInSlot(0).getCount() == 1,
                    "As much as the fusion generator, burning one ingot at a time; rate " + generator.rate());
            helper.succeed();
        });
    }
}
