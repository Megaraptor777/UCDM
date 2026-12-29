package net.megonha.ucdm.material;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.tech.GeneratorBlockEntity;
import net.megonha.ucdm.tech.ReactorBlock;
import net.megonha.ucdm.tech.ReactorBlockEntity;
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
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Transcendental Ore Update VI: niobium, the Megalomania Reactor and the stronger fusion generator. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class OreUpdateSixGameTests {
    private static Item item(String name) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name)); }
    private static double damage(Item item) {
        double[] total = {1};
        new ItemStack(item).getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) total[0] += modifier.amount();
        });
        return total[0];
    }
    /** Builds the 2x2x2 cube with its lowest corner at origin. */
    private static void cube(GameTestHelper helper, BlockPos origin, int skip) {
        for (int part = 0; part < 8; part++)
            if (part != skip) helper.setBlock(origin.offset(part & 1, part >> 1 & 1, part >> 2 & 1), TechContent.REACTOR.get());
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update6_gear")
    public static void niobiumGearHasItsNumbersAndIsCraftedOnUltracarbon(GameTestHelper helper) {
        double[] damage = {80, 78.5, 78, 82, 1};
        String[] tools = {"sword", "shovel", "pickaxe", "axe", "hoe"};
        for (int i = 0; i < 5; i++) {
            Item tool = item("niobium_" + tools[i]);
            helper.assertTrue(Math.abs(damage(tool) - damage[i]) < 1e-4 && new ItemStack(tool).getMaxDamage() == 80000 && new ItemStack(tool).has(DataComponents.FIRE_RESISTANT),
                    tool + " deals " + damage[i] + " with 80000 uses, got " + damage(tool));
        }
        helper.assertTrue(new ItemStack(Materials.NIOBIUM_PICKAXE.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) == 600, "Efficiency 600");
        int[] defense = {13, 24, 20, 13};
        String[] armor = {"helmet", "chestplate", "leggings", "boots"};
        for (int i = 0; i < 4; i++) {
            ArmorItem piece = (ArmorItem) item("niobium_" + armor[i]);
            helper.assertTrue(piece.getDefense() == defense[i] && piece.getToughness() == 14 && piece.getMaterial().value().knockbackResistance() == 0.25F, piece + " has its numbers");
        }
        helper.assertTrue(item("niobium_nugget") != net.minecraft.world.item.Items.AIR && Materials.NIOBIUM_BLOCK.get() != null, "Niobium has a nugget and a block");
        var level = helper.getLevel();
        var sharpness = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack sword = new ItemStack(Materials.ULTRACARBON_SWORD.get());
        sword.enchant(sharpness, 5);
        ItemStack ingot = new ItemStack(Materials.NIOBIUM_INGOT.get());
        var grid = CraftingInput.of(3, 1, List.of(sword, ingot, ingot));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        helper.assertTrue(recipe.isPresent(), "An ultracarbon sword and two niobium ingots make a niobium sword");
        ItemStack result = recipe.get().value().assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(Materials.NIOBIUM_SWORD.get()) && result.getEnchantmentLevel(sharpness) == 5, "It keeps its enchantments, got " + result);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "update6_form")
    public static void eightReactorBlocksFormOneReactorAndSplitWhenBroken(GameTestHelper helper) {
        BlockPos origin = new BlockPos(3, 2, 3);
        cube(helper, origin, 7);
        helper.assertTrue(!helper.getBlockState(origin).getValue(ReactorBlock.FORMED), "Seven blocks are not a reactor");
        helper.setBlock(origin.offset(1, 1, 1), TechContent.REACTOR.get());
        for (int part = 0; part < 8; part++) {
            var state = helper.getBlockState(origin.offset(part & 1, part >> 1 & 1, part >> 2 & 1));
            helper.assertTrue(state.getValue(ReactorBlock.FORMED) && state.getValue(ReactorBlock.PART) == part, "Block " + part + " joined the reactor");
        }
        var cable = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(origin.offset(1, 1, 0)), Direction.UP);
        helper.assertTrue(cable != null && cable.receiveEnergy(1000, false) == 1000, "Any block takes energy for the core");
        ReactorBlockEntity core = helper.getBlockEntity(origin);
        helper.assertTrue(core.energy().getEnergyStored() == 1000, "The energy went to the core");
        helper.setBlock(origin.offset(1, 0, 1), Blocks.AIR);
        helper.assertTrue(!helper.getBlockState(origin).getValue(ReactorBlock.FORMED) && !helper.getBlockState(origin.offset(1, 1, 1)).getValue(ReactorBlock.FORMED),
                "Breaking one block splits the reactor");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = ReactorBlockEntity.TICKS + 60, batch = "update6_reactor")
    public static void reactorFusesNiobiumAndLeavesWaste(GameTestHelper helper) {
        BlockPos origin = new BlockPos(3, 2, 3);
        cube(helper, origin, -1);
        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(origin.offset(1, 1, 1)), Direction.UP);
        helper.assertTrue(pipe != null && pipe.insertItem(0, new ItemStack(Materials.TUNGSTEN_INGOT.get()), true).getCount() == 1, "Each slot takes only its own ingredient");
        for (int i = 0; i < ReactorBlockEntity.INPUTS; i++) pipe.insertItem(i, new ItemStack(ReactorBlockEntity.INGREDIENTS.get(i).get()), false);
        ReactorBlockEntity core = helper.getBlockEntity(origin);
        core.energy().set(ReactorBlockEntity.CAPACITY);
        helper.succeedWhen(() -> {
            ItemStack out = core.items().getStackInSlot(ReactorBlockEntity.OUTPUT);
            helper.assertTrue(out.is(Materials.NIOBIUM_INGOT.get()) && out.getCount() == 1, "One niobium ingot, got " + out);
            helper.assertTrue(core.waste() == 1, "One nuclear waste");
            helper.assertTrue(pipe.extractItem(ReactorBlockEntity.WASTE, 1, false).is(TechContent.NUCLEAR_WASTE.get()), "Pipes can take the waste out");
        });
    }

    @GameTest(template = "large", timeoutTicks = ReactorBlockEntity.MELTDOWN_TICKS + 60, batch = "update6_meltdown")
    public static void tooMuchWasteMeltsTheReactorDown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(8, 2, 8);
        cube(helper, origin, -1);
        ReactorBlockEntity core = helper.getBlockEntity(origin);
        core.items().setStackInSlot(ReactorBlockEntity.WASTE, new ItemStack(TechContent.NUCLEAR_WASTE.get(), ReactorBlockEntity.WASTE_LIMIT));
        helper.runAfterDelay(20, () -> helper.assertTrue(core.meltdown() > 0, "A full waste container starts a meltdown"));
        helper.succeedWhen(() -> helper.assertBlockNotPresent(TechContent.REACTOR.get(), origin));
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "update6_averted")
    public static void takingTheWasteOutStopsTheMeltdown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(3, 2, 3);
        cube(helper, origin, -1);
        ReactorBlockEntity core = helper.getBlockEntity(origin);
        core.items().setStackInSlot(ReactorBlockEntity.WASTE, new ItemStack(TechContent.NUCLEAR_WASTE.get(), ReactorBlockEntity.WASTE_LIMIT));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(core.meltdown() > 0, "Meltdown started");
            core.items().extractItem(ReactorBlockEntity.WASTE, 4, false);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(core.meltdown() == 0 && helper.getBlockState(origin).is(TechContent.REACTOR.get()), "Emptying the container in time stops the meltdown");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "update6_fusion")
    public static void fusionGeneratorPowersEveryMetalMachine(GameTestHelper helper) {
        int needed = net.megonha.ucdm.tech.PressBlockEntity.Press.TUNGSTEN.usage + net.megonha.ucdm.tech.PressBlockEntity.Press.CALIFORNIUM.usage
                + net.megonha.ucdm.tech.PressBlockEntity.Press.ULTRACARBON.usage + ReactorBlockEntity.USAGE;
        helper.assertTrue(GeneratorBlockEntity.FUSION_RATE >= needed && GeneratorBlockEntity.Tier.FUSION.output >= GeneratorBlockEntity.FUSION_RATE
                && net.megonha.ucdm.tech.CableNetwork.ENERGY_RATE >= GeneratorBlockEntity.FUSION_RATE, "The fusion generator makes " + GeneratorBlockEntity.FUSION_RATE + " of the " + needed + " FE/t needed");
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TechContent.FUSION_GENERATOR.get());
        GeneratorBlockEntity generator = helper.getBlockEntity(pos);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(generator.rate() == GeneratorBlockEntity.FUSION_RATE, "It makes " + GeneratorBlockEntity.FUSION_RATE + " FE/t, got " + generator.rate());
            helper.succeed();
        });
    }

    /** 0.97.0: armour worn past its new, shorter life keeps the share of it that it had left; tools have all of theirs. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "update6_worn_gear")
    public static void gearWornPastItsNewLifeDoesNotBreak(GameTestHelper helper) {
        ItemStack pick = new ItemStack(Materials.NIOBIUM_PICKAXE.get()), chest = new ItemStack(Materials.TITANIUM_CHESTPLATE.get()), fresh = new ItemStack(Materials.NIOBIUM_SWORD.get()), diamond = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        pick.set(DataComponents.DAMAGE, 40000); chest.set(DataComponents.DAMAGE, 1100); fresh.set(DataComponents.DAMAGE, 100); diamond.set(DataComponents.DAMAGE, 5000);
        helper.assertTrue(!WornGear.mend(pick) && pick.getDamageValue() == 40000 && pick.getMaxDamage() == 80000, "Tools last as long as they always did: " + pick.getDamageValue() + "/" + pick.getMaxDamage());
        helper.assertTrue(WornGear.mend(chest) && chest.getDamageValue() == 1100 * (16 * 66) / (16 * 75), "As worn as it was, in proportion: " + chest.getDamageValue());
        helper.assertTrue(!WornGear.mend(fresh) && fresh.getDamageValue() == 100 && !WornGear.mend(diamond) && !WornGear.mend(chest), "Nothing else is touched, nor twice");
        helper.succeed();
    }
}
