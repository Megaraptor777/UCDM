package net.megonha.ucdm.block;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Cabbages, pineapples, strawberries and peppers planted from the Repolhiso's, Abacaxitos's, Morangoceratops's and Pipimentox's drops. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class CropGameTests {
    @GameTest(template = "empty", timeoutTicks = 20, batch = "crops")
    public static void cabbagesAndPineapplesArePlantedOnFarmland(GameTestHelper helper) {
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos cabbagePos = new BlockPos(3, 1, 3), pineapplePos = new BlockPos(6, 1, 3), strawberryPos = new BlockPos(3, 1, 6), pepperPos = new BlockPos(6, 1, 6);
        helper.setBlock(cabbagePos, Blocks.FARMLAND);
        helper.setBlock(pineapplePos, Blocks.FARMLAND);
        helper.setBlock(strawberryPos, Blocks.FARMLAND);
        helper.setBlock(pepperPos, Blocks.FARMLAND);
        for (var plant : new Object[][]{{cabbagePos, UCDM.CABBAGE.get(), UCDM.CABBAGE_CROP.get()}, {pineapplePos, UCDM.PINEAPPLE.get(), UCDM.PINEAPPLE_BROMELIAD.get()},
                {strawberryPos, net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY.get(), net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY_CROP.get()},
                {pepperPos, net.megonha.ucdm.entity.MonsterUpdate5.PEPPER.get(), net.megonha.ucdm.entity.MonsterUpdate5.PEPPER_CROP.get()}}) {
            BlockPos soil = (BlockPos) plant[0];
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack((net.minecraft.world.item.Item) plant[1], 2));
            var hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(soil)).add(0, 0.5, 0), Direction.UP, helper.absolutePos(soil), false);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            helper.assertTrue(helper.getBlockState(soil.above()).is((Block) plant[2]), "Using " + plant[1] + " on farmland plants it");
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "Planting uses one item");
        }
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 3)).is(Blocks.FARMLAND), "The farmland stays");
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "crops")
    public static void aRipeBromeliadIsPickedAndFruitsAgain(GameTestHelper helper) {
        @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel();
        BlockPos soil = new BlockPos(4, 1, 4), plant = soil.above();
        helper.setBlock(soil, Blocks.FARMLAND);
        PineappleBromeliadBlock bromeliad = UCDM.PINEAPPLE_BROMELIAD.get();
        helper.setBlock(plant, bromeliad.getStateForAge(bromeliad.getMaxAge()));
        var hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(plant)), Direction.UP, helper.absolutePos(plant), false);
        helper.getBlockState(plant).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertTrue(helper.getBlockState(plant).is(bromeliad) && bromeliad.getAge(helper.getBlockState(plant)) == PineappleBromeliadBlock.PICKED_AGE,
                "Picking leaves the bromeliad at stage " + PineappleBromeliadBlock.PICKED_AGE);
        int picked = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(plant)).inflate(2),
                item -> item.getItem().is(UCDM.PINEAPPLE.get())).stream().mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(picked >= 1 && picked <= 2, "A ripe bromeliad gives one or two pineapples, gave " + picked);

        // Breaking a ripe cabbage gives at least the cabbage back, plus the harvest.
        CabbageCropBlock cabbages = UCDM.CABBAGE_CROP.get();
        helper.setBlock(new BlockPos(6, 1, 4), Blocks.FARMLAND);
        helper.setBlock(new BlockPos(6, 2, 4), cabbages.getStateForAge(cabbages.getMaxAge()));
        var drops = Block.getDrops(helper.getBlockState(new BlockPos(6, 2, 4)), helper.getLevel(), helper.absolutePos(new BlockPos(6, 2, 4)), null);
        int count = drops.stream().filter(stack -> stack.is(UCDM.CABBAGE.get())).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(count >= 1, "A ripe cabbage crop drops cabbages, got " + drops);
        // And so do ripe strawberries and peppers.
        for (var crop : new Object[][]{{net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY_CROP.get(), net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY.get()},
                {net.megonha.ucdm.entity.MonsterUpdate5.PEPPER_CROP.get(), net.megonha.ucdm.entity.MonsterUpdate5.PEPPER.get()}}) {
            var block = (net.minecraft.world.level.block.CropBlock) crop[0];
            helper.setBlock(new BlockPos(8, 1, 4), Blocks.FARMLAND);
            helper.setBlock(new BlockPos(8, 2, 4), block.getStateForAge(block.getMaxAge()));
            var ripe = Block.getDrops(helper.getBlockState(new BlockPos(8, 2, 4)), helper.getLevel(), helper.absolutePos(new BlockPos(8, 2, 4)), null);
            int got = ripe.stream().filter(stack -> stack.is((net.minecraft.world.item.Item) crop[1])).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(got >= 1, "A ripe " + block + " drops its fruit, got " + ripe);
        }
        player.discard();
        helper.succeed();
    }

    /** Mods that harvest with a click (FTB Ultimine, among others) replant with one fruit out of every stack that drops: something must be left. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "crops")
    public static void aRipeCropLeavesFruitAfterReplanting(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4); helper.setBlock(at.below(), Blocks.FARMLAND);
        for (var block : new net.minecraft.world.level.block.CropBlock[]{UCDM.PINEAPPLE_BROMELIAD.get(), UCDM.CABBAGE_CROP.get(), net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY_CROP.get(), net.megonha.ucdm.entity.MonsterUpdate5.PEPPER_CROP.get()}) {
            int least = 99, most = 0;
            for (int i = 0; i < 400; i++) {
                var drops = Block.getDrops(block.getStateForAge(block.getMaxAge()), helper.getLevel(), helper.absolutePos(at), null); int left = 0, all = 0;
                for (ItemStack stack : drops) { all += stack.getCount(); left += stack.getCount() - 1; }
                helper.assertTrue(left >= 1, "A ripe " + block + " leaves fruit once replanted, got " + drops); least = Math.min(least, all); most = Math.max(most, all);
            }
            helper.assertTrue(least == 2 && most == (block == UCDM.PINEAPPLE_BROMELIAD.get() ? 3 : 5), block + " gives as much as ever, from " + least + " to " + most);
            var green = Block.getDrops(block.getStateForAge(3), helper.getLevel(), helper.absolutePos(at), null);
            helper.assertTrue(green.size() == 1 && green.getFirst().getCount() == 1, "Unripe, only what it was planted from: " + green);
        }
        helper.succeed();
    }
}
