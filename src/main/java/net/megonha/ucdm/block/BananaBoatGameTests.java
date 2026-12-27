package net.megonha.ucdm.block;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.LairBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The banana boats, and what the green crystals break into. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BananaBoatGameTests {
    private static ItemStack craft(GameTestHelper helper, int w, int h, List<ItemStack> in) {
        CraftingInput input = CraftingInput.of(w, h, in); return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(r -> r.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theBananaBoatIsABoat(GameTestHelper helper) {
        ItemStack p = new ItemStack(BananaWood.PLANKS.get()), no = ItemStack.EMPTY, boat = craft(helper, 3, 2, List.of(p, no, p, p, p, p));
        helper.assertTrue(boat.is(BananaWood.BOAT.get()) && boat.is(ItemTags.BOATS), "Five planks make a boat, got " + boat);
        ItemStack chest = craft(helper, 2, 1, List.of(boat, new ItemStack(Items.CHEST)));
        helper.assertTrue(chest.is(BananaWood.CHEST_BOAT.get()) && chest.is(ItemTags.CHEST_BOATS), "and with a chest, a boat with a chest, got " + chest);
        for (Boat one : new Boat[]{new Boat(EntityType.BOAT, helper.getLevel()), new ChestBoat(EntityType.CHEST_BOAT, helper.getLevel())}) {
            one.setVariant(BananaWood.boat()); CompoundTag tag = new CompoundTag(); one.saveWithoutId(tag);
            Boat loaded = (Boat) one.getType().create(helper.getLevel()); loaded.load(tag);
            helper.assertTrue(loaded.getVariant() == BananaWood.boat() && loaded.getDropItem() == (one instanceof ChestBoat ? BananaWood.CHEST_BOAT : BananaWood.BOAT).get() && loaded.getVariant().getPlanks() == BananaWood.PLANKS.get(), "It is still of banana wood after saving, and gives itself back");
        }
        helper.assertTrue(BananaWood.boat().getName().equals("ucdm:banana"), "Its name"); helper.succeed();
    }
    /** As amethyst does; and there is no way of making more of them out of nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void greenCrystalsBreakIntoShards(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1)); var level = helper.getLevel(); var state = LairBlocks.GREEN_CLUSTER.get().defaultBlockState();
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE), silk = pick.copy(); silk.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        var broken = Block.getDrops(state, level, at, null, null, pick); var whole = Block.getDrops(state, level, at, null, null, silk); var hand = Block.getDrops(state, level, at, null, null, ItemStack.EMPTY);
        helper.assertTrue(broken.size() == 1 && broken.get(0).is(LairBlocks.GREEN_SHARD.get()) && broken.get(0).getCount() == 4, "Four shards with a pickaxe, got " + broken);
        helper.assertTrue(whole.size() == 1 && whole.get(0).is(LairBlocks.GREEN_CLUSTER.asItem()), "Itself with silk touch, got " + whole);
        helper.assertTrue(hand.size() == 1 && hand.get(0).is(LairBlocks.GREEN_SHARD.get()) && hand.get(0).getCount() == 2, "Two by hand, got " + hand);
        ItemStack s = new ItemStack(LairBlocks.GREEN_SHARD.get()), block = craft(helper, 2, 2, List.of(s, s, s, s)), cluster = craft(helper, 1, 1, List.of(new ItemStack(LairBlocks.GREEN_CRYSTAL.get())));
        helper.assertTrue(block.is(LairBlocks.GREEN_CRYSTAL.asItem()) && block.getCount() == 1 && cluster.is(LairBlocks.GREEN_CLUSTER.asItem()) && cluster.getCount() == 1, "Four shards, a block; a block, a cluster: " + block + " " + cluster); helper.succeed();
    }
}
